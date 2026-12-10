"""Integration check with two independent clients and a temporary database."""
import base64
import io
import json
import os
import tempfile
import threading
import unittest
import uuid
import urllib.request
from urllib.error import HTTPError
from wsgiref.simple_server import make_server
from unittest.mock import patch
from PIL import Image

class CampusFlow(unittest.TestCase):
    def test_shared_posts(self):
        with tempfile.TemporaryDirectory() as directory, patch.dict(os.environ,DATA_DIR=directory):
            from app import application
            server=make_server('127.0.0.1',0,application)
            thread=threading.Thread(target=server.serve_forever,daemon=True)
            thread.start()
            self.addCleanup(server.server_close)
            self.addCleanup(server.shutdown)
            def request(path,data=None,token=''):
                req=urllib.request.Request('http://127.0.0.1:'+str(server.server_port)+path,
                    data=None if data is None else json.dumps(data).encode(),
                    headers={'Content-Type':'application/json','Authorization':'Bearer '+token} if token else {})
                with urllib.request.urlopen(req,timeout=10) as resp:
                    return resp.read() if path.startswith(('/photo/', '/avatar/')) else json.load(resp)
            initial = request('/state')
            self.assertEqual(len(initial['shops']), 13)
            self.assertTrue(initial['dishes'])
            self.assertEqual(initial['posts'], [])
            with self.assertRaises(HTTPError) as err: request('/post',{})
            self.assertEqual(err.exception.code,401)
            user=lambda label:request('/register',dict(email=label+'@example.org',password='local-pass-123',name=label))['token']
            alice,bob=user('alpha'),user('beta')
            def post(**payload):
                data=dict(id=str(uuid.uuid4()),body='午餐記錄',**payload)
                for _ in range(2): request('/post',data,alice)
                return data['id']
            pid=post()
            sid=post(shop='bbq')
            tagged=post(tag='推薦')
            file=io.BytesIO();Image.new('RGB',(80,60),'red').save(file,'JPEG')
            did=post(shop='noodle',newDish='測試菜',price=42,paidPrice=48,tag='避雷',image=base64.b64encode(file.getvalue()).decode())
            other=post(shop='noodle',newDish='測試菜')
            for _ in range(2): request('/like',dict(post=pid,liked=True),bob)
            for _ in range(2): request('/bookmark',dict(post=pid,saved=True),bob)
            self.assertTrue(next(p for p in request('/state',token=bob)['posts'] if p['id']==pid)['saved'])
            self.assertFalse(next(p for p in request('/state',token=alice)['posts'] if p['id']==pid)['saved'])
            request('/bookmark',dict(post=pid,saved=False),bob)
            request('/bookmark',dict(post=did,saved=True),bob)
            owner_id = next(p['uid'] for p in request('/state')['posts'] if p['id']==pid)
            image = io.BytesIO()
            Image.new('RGB',(80,80),'blue').save(image,'JPEG')
            avatar = base64.b64encode(image.getvalue()).decode()
            with self.assertRaises(HTTPError): request('/profile/edit',dict(name='test',avatar=avatar))
            request('/profile/edit',dict(name='頭像測試',avatar=avatar),alice)
            path = request('/state',token=bob)['avatars'][owner_id]
            self.assertEqual(Image.open(io.BytesIO(request(path))).size,(80,80))
            with self.assertRaises(HTTPError):
                request('/profile/edit',dict(name='錯誤',avatar='bad jpeg'),alice)
            self.assertEqual(request('/state',token=alice)['viewerName'],'頭像測試')
            self.assertEqual(request('/state',token=alice)['avatars'][owner_id],path)
            request('/profile/edit',dict(name='頭像測試',avatar=''),alice)
            self.assertNotIn(owner_id,request('/state',token=bob)['avatars'])
            with self.assertRaises(HTTPError): request(path)
            request('/profile',dict(name='新名字'),alice)
            self.assertEqual(request('/state',token=alice)['viewerName'],'新名字')
            self.assertEqual(next(p for p in request('/state')['posts'] if p['id']==pid)['author'],'新名字')
            cid=str(uuid.uuid4())
            for _ in range(2): request('/comment',dict(id=cid,post=pid,body='我都想試'),bob)
            data=request('/state',token=bob); posts={x['id']:x for x in data['posts']}
            self.assertEqual(len(posts),5)
            self.assertEqual(posts[pid]['likes'],1)
            self.assertTrue(posts[pid]['liked'])
            self.assertEqual(len(posts[pid]['comments']),1)
            comment = posts[pid]['comments'][0]
            self.assertTrue(comment['uid'])
            self.assertGreater(comment['created'], 0)
            target = dict(post=pid, id=cid)
            for path, payload in [('/delete', dict(post=pid)), ('/delete-comment', target)]:
                with self.assertRaises(HTTPError) as guest:
                    request(path, payload)
                self.assertEqual(guest.exception.code, 401)
            with self.assertRaises(HTTPError) as denied:
                request('/delete-comment', target, alice)  # post owner is not the comment author
            self.assertEqual(denied.exception.code, 403)
            with self.assertRaises(HTTPError) as wrong_post:
                request('/delete-comment', dict(post=sid, id=cid), bob)
            self.assertEqual(wrong_post.exception.code, 404)
            sibling = str(uuid.uuid4())
            request('/comment', dict(post=pid, id=sibling, body='另一則留言'), alice)
            for _ in range(2):
                request('/delete-comment', target, bob)
            refreshed = next(p for p in request('/state', token=alice)['posts'] if p['id'] == pid)
            self.assertEqual([c['id'] for c in refreshed['comments']], [sibling])
            self.assertEqual(refreshed['likes'], 1)
            self.assertFalse(posts[sid]['dish'])
            self.assertEqual(posts[tagged]['tag'],'推薦')
            self.assertEqual(posts[did]['dish'],posts[other]['dish'])
            self.assertEqual(posts[did]['paidPrice'],48)
            self.assertEqual(next(d for d in data['dishes'] if d['id']==posts[did]['dish'])['price'],42)
            with self.assertRaises(HTTPError): post(paidPrice=35)
            with self.assertRaises(HTTPError): post(shop='noodle',dish=posts[did]['dish'],paidPrice=-1)
            self.assertEqual(Image.open(io.BytesIO(request(posts[did]['photo']))).size,(80,60))
            with self.assertRaises(HTTPError): post(shop='bbq',dish=posts[did]['dish'])
            self.assertFalse(next(i for i in request('/state',token=alice)['posts'] if i['id']==pid)['liked'])
            request('/like',dict(post=pid,liked=False),bob)
            self.assertEqual(next(i for i in request('/state')['posts'] if i['id']==pid)['likes'],0)
            with self.assertRaises(HTTPError) as denied:
                request('/delete', dict(post=did), bob)
            self.assertEqual(denied.exception.code, 403)
            self.assertIn(did, [item['id'] for item in request('/state')['posts']])
            request('/like', dict(post=did, liked=True), bob)
            request('/comment', dict(post=did, id=str(uuid.uuid4()), body='留言'), bob)
            for _ in range(2):
                request('/delete', dict(post=did), alice)
            self.assertNotIn(did, [item['id'] for item in request('/state')['posts']])
            with self.assertRaises(HTTPError) as missing:
                request(posts[did]['photo'])
            self.assertEqual(missing.exception.code, 404)
            credentials = dict(email='alpha@example.org',password='local-pass-123')
            other_session = request('/login',credentials)['token']
            with self.assertRaises(HTTPError): request('/password',dict(old='wrong-pass',new='updated-pass'),alice)
            request('/password',dict(old=credentials['password'],new='updated-pass'),alice)
            with self.assertRaises(HTTPError): request('/state',token=other_session)
            with self.assertRaises(HTTPError): request('/login',credentials)
            request('/logout',{},alice)
            with self.assertRaises(HTTPError): request('/state',token=alice)
            self.assertTrue(request('/login',dict(email='alpha@example.org',password='updated-pass'))['token'])
if __name__=='__main__': unittest.main()
