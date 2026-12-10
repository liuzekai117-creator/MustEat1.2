FROM python:3.12-slim
WORKDIR /app
RUN pip install --no-cache-dir pillow gunicorn
COPY app.py catalog.json ./
ENV DATA_DIR=/data PORT=8080
VOLUME /data
EXPOSE 8080
CMD ["sh","-c","exec gunicorn --workers 1 --threads 4 --bind 0.0.0.0:$PORT app:application"]
