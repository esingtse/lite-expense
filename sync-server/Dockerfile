FROM python:3.12-alpine

WORKDIR /app
COPY server.py /app/server.py

ENV PORT=8787 \
    DATA_DIR=/data \
    UPDATE_DIR=/update \
    KEEP_FILES=7

EXPOSE 8787

HEALTHCHECK --interval=30s --timeout=5s --retries=3 \
    CMD python -c "import urllib.request; r=urllib.request.urlopen('http://127.0.0.1:8787/health', timeout=3); r.read(); r.close()"

CMD ["python", "-u", "/app/server.py"]
