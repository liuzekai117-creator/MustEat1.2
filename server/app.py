"""MUST EAT shared API. Start with gunicorn app:application."""
import base64
import hashlib
import hmac
import io
import json
import os
import re
import secrets
import sqlite3
import time
import uuid
from contextlib import closing
from pathlib import Path
from wsgiref.simple_server import make_server
from PIL import Image, UnidentifiedImageError

ROOT = Path(__file__).resolve().parent
CATALOG = json.loads((ROOT / 'catalog.json').read_text())
SHOPS = {s['id'] for s in CATALOG['shops']}
DATA = Path(os.environ.get('DATA_DIR', ROOT / 'data'))
DATA.mkdir(parents=True, exist_ok=True)
DB = DATA / 'must-eat.sqlite'
def connect():
    db = sqlite3.connect(DB, timeout=15)
    db.row_factory = sqlite3.Row
    db.execute('pragma foreign_keys=on')
    return db

with closing(connect()) as db, db:
    db.executescript("""
    pragma journal_mode=WAL;
    create table if not exists users(id text primary key,email text unique,name text,salt blob,hash blob);
    create table if not exists sessions(key text primary key,uid text references users(id),expires integer);
    create table if not exists dishes(id text primary key,shop text,name text,price real,unique(shop,name));
    create table if not exists avatars(uid text primary key references users(id), key text unique not null, data blob not null);
    create table if not exists photos(id text primary key,data blob);
    create table if not exists posts(id text primary key,uid text references users(id),shop text,dish text references dishes(id),tag text,body text,photo text,created integer);
    create table if not exists paid_reports(post text primary key references posts(id) on delete cascade, amount real not null, reported integer not null);
    create table if not exists bookmarks(post text references posts(id) on delete cascade,uid text references users(id),primary key(post,uid));
    create table if not exists hearts(post text references posts(id),uid text references users(id),primary key(post,uid));
    create table if not exists comments(id text primary key,post text references posts(id),uid text references users(id),body text,created integer);
    create table if not exists attempts(bucket text primary key,window integer,n integer);
    """)
    db.executemany('insert or ignore into dishes values(:id,:shop,:name,:price)', CATALOG['dishes'])

class Problem(Exception):
    def __init__(self, message,status='400 Bad Request'):
        super().__init__(message)
        self.status=status

def string(data,key,limit,required=False):
    value=data.get(key,'')
    if not isinstance(value,str) or len(value)>limit or (required and not value.strip()):
        raise Problem('請檢查輸入內容：'+key)
    return value.strip()

def password_hash(password,salt):
    return hashlib.pbkdf2_hmac('sha256',password.encode(),salt,450000)

def limit_login(bucket):
    now=int(time.time())
    with closing(connect()) as db, db:
        db.execute('delete from attempts where window < ?', (now-600,))
        db.execute('insert into attempts values(?,?,1) on conflict(bucket) do update set n=n+1',(bucket,now))
        n=db.execute('select n from attempts where bucket=?',(bucket,)).fetchone()[0]
    if n>40:
        raise Problem('請稍後再試','429 Too Many Requests')

def snapshot(db,uid):
    posts={r['id']:dict(r,liked=False,saved=False,likes=0,comments=[]) for r in db.execute("""
        select p.id,p.uid,u.name author,coalesce(shop,'') shop,coalesce(dish,'') dish,tag,body,photo,created
        from posts p join users u on p.uid=u.id order by created desc,p.rowid desc""")}
    for row in db.execute('select post from bookmarks where uid=?', (uid,)):
        posts[row['post']]['saved'] = True
    for report in db.execute('select post,amount,reported from paid_reports'):
        posts[report['post']].update(paidPrice=report['amount'], paidAt=report['reported'])
    for r in db.execute('select post,count(*) total,max(uid=?) mine from hearts group by post',(uid,)):
        posts[r['post']].update(likes=r['total'],liked=bool(r['mine']))
    for r in db.execute('select post,c.id,c.uid,name author,body,created from comments c join users u on u.id=c.uid order by created,c.rowid'):
        posts[r['post']]['comments'].append(dict(r))
    viewer = db.execute('select name from users where id=?', (uid,)).fetchone()
    authors = {uid} | {p['uid'] for p in posts.values()}
    authors.update(c['uid'] for p in posts.values() for c in p['comments'])
    avatars = {r['uid']: '/avatar/'+r['key'] for r in db.execute('select uid,key from avatars') if r['uid'] in authors}
    return dict(avatars=avatars, viewerName=viewer['name'] if viewer else '', shops=CATALOG['shops'],dishes=[dict(r,photo='') for r in db.execute('select * from dishes')],posts=list(posts.values()))

def add_post(db,uid,data):
    pid=string(data,'id',36,True)
    try: uuid.UUID(pid)
    except ValueError: raise Problem('無效的貼文識別碼')
    old=db.execute('select uid from posts where id=?',(pid,)).fetchone()
    if old:
        if old[0]!=uid: raise Problem('識別碼衝突')
        return {'id':pid}
    body=string(data,'body',2000)
    tag=string(data,'tag',10)
    shop=string(data,'shop',64)
    dish=string(data,'dish',64)
    new=string(data,'newDish',60)
    if tag not in ('','推薦','一般','避雷') or (shop and shop not in SHOPS): raise Problem('無效的標籤')
    if new:
        if not shop or dish: raise Problem('請先選檔口')
        price=data.get('price')
        if price is not None and (type(price) not in (int,float) or not 0<price<=10000): raise Problem('請檢查價格')
        db.execute('insert or ignore into dishes values(?,?,?,?)',(str(uuid.uuid4()),shop,new,price))
        dish=db.execute('select id from dishes where shop=? and name=?',(shop,new)).fetchone()[0]
    if dish and not db.execute('select 1 from dishes where id=? and shop=?',(dish,shop)).fetchone():
        raise Problem('菜品與檔口不符')
    photo=''
    if data.get('image'):
        try:
            raw=base64.b64decode(data['image'],validate=True)
            with Image.open(io.BytesIO(raw)) as im:
                if im.width*im.height>14000000: raise ValueError()
                im.thumbnail((1280,1280))
                encoded=io.BytesIO()
                im.convert('RGB').save(encoded,'JPEG',quality=82)
        except (ValueError,TypeError,OSError,UnidentifiedImageError,Image.DecompressionBombError):
            raise Problem('相片格式或大小不適用')
        db.execute('insert into photos values(?,?)',(pid,encoded.getvalue()))
        photo='/photo/'+pid
    if not body and not photo: raise Problem('請寫一句話或加入相片')
    db.execute('insert into posts values(?,?,?,?,?,?,?,?)',(pid,uid,shop or None,dish or None,tag,body,photo,int(time.time())))
    paid = data.get('paidPrice')
    if paid is not None:
        if not dish or type(paid) not in (int, float) or not 0 < paid <= 10000:
            raise Problem('請檢查實付價格及菜品')
        db.execute('insert into paid_reports values(?,?,?)', (pid, paid, time.time_ns() // 1000000))
    return {'id':pid}

def dispatch(db,env):
    path=env['PATH_INFO']; method=env['REQUEST_METHOD']
    token=env.get('HTTP_AUTHORIZATION','').removeprefix('Bearer ')
    key=hashlib.sha256(token.encode()).hexdigest()
    session=db.execute('select uid from sessions where key=? and expires>?',(key,int(time.time()))).fetchone() if token else None
    if token and not session: raise Problem('請重新登入','401 Unauthorized')
    uid=session[0] if session else ''
    if method=='GET' and path=='/state':
        db.execute('begin')
        return snapshot(db,uid)
    if method=='GET' and path.startswith('/avatar/'):
        row = db.execute('select data from avatars where key=?',(path[8:],)).fetchone()
        if row: return row[0]
        raise Problem('找不到頭像','404 Not Found')
    if method=='GET' and path.startswith('/photo/'):
        row=db.execute('select data from photos where id=?',(path[7:],)).fetchone()
        if row: return row[0]
        raise Problem('找不到相片','404 Not Found')
    if method!='POST': raise Problem('找不到頁面','404 Not Found')
    length=int(env.get('CONTENT_LENGTH') or 0)
    if not 0<length<=4_000_000: raise Problem('請縮小相片再試')
    data=json.loads(env['wsgi.input'].read(length))
    if not isinstance(data,dict): raise Problem('格式不符')
    if path in ('/login','/register'):
        email=string(data,'email',254,True).lower()
        pwd=data.get('password')
        if not re.fullmatch(r'[^\s@]+@[^\s@]+\.[^\s@]+',email) or not isinstance(pwd,str) or not 8<=len(pwd)<=128:
            raise Problem('請輸入電郵及 8 至 128 位密碼')
        limit_login(hashlib.sha256((env.get('REMOTE_ADDR','')+'|'+email).encode()).hexdigest())
        db.execute('begin immediate')
        if path=='/register':
            salt=secrets.token_bytes(16)
            try: db.execute('insert into users values(?,?,?,?,?)',(str(uuid.uuid4()),email,string(data,'name',30,True),salt,password_hash(pwd,salt)))
            except sqlite3.IntegrityError: raise Problem('此電郵已註冊')
        user=db.execute('select * from users where email=?',(email,)).fetchone()
        if not user or not hmac.compare_digest(user['hash'],password_hash(pwd,user['salt'])):
            raise Problem('電郵或密碼不正確')
        session_token=secrets.token_urlsafe(32)
        db.execute('insert into sessions values(?,?,?)',(hashlib.sha256(session_token.encode()).hexdigest(),user['id'],int(time.time())+2592000))
        return dict(token=session_token,uid=user['id'],name=user['name'])
    if not uid: raise Problem('請先登入','401 Unauthorized')
    db.execute('begin immediate')
    if not db.execute('select 1 from sessions where key=? and expires>?', (key,int(time.time()))).fetchone():
        raise Problem('請重新登入','401 Unauthorized')
    if path in ('/profile','/profile/edit'):
        name = string(data, 'name', 30, True)
        if 'avatar' in data:
            encoded = string(data,'avatar',350000)
            if encoded:
                try:
                    with Image.open(io.BytesIO(base64.b64decode(encoded,validate=True))) as im:
                        if im.width != im.height or not 1 <= im.width <= 512:
                            raise ValueError()
                        output = io.BytesIO()
                        im.convert('RGB').save(output,'JPEG',quality=88)
                except (OSError,ValueError,Image.DecompressionBombError):
                    raise Problem('頭像格式或大小不適用')
                db.execute('insert or replace into avatars values(?,?,?)',
                           (uid,uuid.uuid4().hex,output.getvalue()))
            else:
                db.execute('delete from avatars where uid=?',(uid,))
        db.execute('update users set name=? where id=?', (name,uid))
        return {}
    if path == '/password':
        old, new = data.get('old'), data.get('new')
        if not all(isinstance(p,str) and 8 <= len(p) <= 128 for p in (old,new)):
            raise Problem('密碼長度應為 8 至 128 位')
        record = db.execute('select salt,hash from users where id=?',(uid,)).fetchone()
        if not hmac.compare_digest(record['hash'], password_hash(old,record['salt'])):
            raise Problem('原密碼不正確')
        salt = secrets.token_bytes(16)
        db.execute('update users set salt=?,hash=? where id=?', (salt,password_hash(new,salt),uid))
        db.execute('delete from sessions where uid=? and key<>?', (uid,key))
        return {}
    if path=='/logout':
        db.execute('delete from sessions where key=?',(key,)); return {}
    if path=='/post': return add_post(db,uid,data)
    pid=string(data,'post',64,True)
    owner = db.execute('select uid from posts where id=?', (pid,)).fetchone()
    if path == '/delete':
        if owner is None:
            return {}
        if owner['uid'] != uid:
            raise Problem('只可刪除自己的食評', '403 Forbidden')
        db.execute('delete from comments where post=?', (pid,))
        db.execute('delete from hearts where post=?', (pid,))
        db.execute('delete from posts where id=?', (pid,))
        db.execute('delete from photos where id=?', (pid,))
        return {}
    if path == '/delete-comment':
        cid = string(data, 'id', 64, True)
        comment = db.execute('select post,uid from comments where id=?', (cid,)).fetchone()
        if comment is None:
            return {}
        if comment['uid'] != uid:
            raise Problem('只可刪除自己的留言', '403 Forbidden')
        if comment['post'] != pid:
            raise Problem('找不到這篇食評的留言', '404 Not Found')
        db.execute('delete from comments where id=? and post=? and uid=?', (cid, pid, uid))
        return {}
    if owner is None: raise Problem('找不到食評')
    if path=='/like':
        if data.get('liked') is True: db.execute('insert or ignore into hearts values(?,?)',(pid,uid))
        else: db.execute('delete from hearts where post=? and uid=?',(pid,uid))
    elif path == '/bookmark':
        if not isinstance(data.get('saved'),bool): raise Problem('請確認收藏狀態')
        if data['saved']:
            db.execute('insert or ignore into bookmarks values(?,?)',(pid,uid))
        else:
            db.execute('delete from bookmarks where post=? and uid=?',(pid,uid))
    elif path=='/comment':
        cid=string(data,'id',64,True)
        db.execute('insert or ignore into comments values(?,?,?,?,?)',(cid,pid,uid,string(data,'body',500,True),int(time.time())))
    else: raise Problem('找不到操作','404 Not Found')
    return {}

def application(env,start):
    status='200 OK'
    try:
        with closing(connect()) as db, db: result=dispatch(db,env)
    except Problem as e: status=e.status; result={'error':str(e)}
    except (ValueError,UnicodeError): status='400 Bad Request'; result={'error':'格式不符'}
    except Exception:
        import traceback
        traceback.print_exc()
        status='500 Internal Server Error'; result={'error':'服務暫時未能處理'}
    is_image=isinstance(result,bytes)
    raw=result if is_image else json.dumps(result,ensure_ascii=False).encode()
    start(status,[('Content-Type','image/jpeg' if is_image else 'application/json; charset=utf-8'),('Content-Length',str(len(raw))),('Cache-Control','public, max-age=86400' if is_image else 'no-store')])
    return [raw]

if __name__=='__main__':
    make_server('127.0.0.1',int(os.environ.get('PORT','8080')),application).serve_forever()
