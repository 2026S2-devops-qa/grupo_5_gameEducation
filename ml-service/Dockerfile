FROM python:3.12-slim

ENV PYTHONDONTWRITEBYTECODE=1 \
    PYTHONUNBUFFERED=1 \
    MODELS_DIR=/models

WORKDIR /srv

COPY requirements.txt .
RUN pip install --no-cache-dir -r requirements.txt

COPY app ./app

# Usuario sem root. O /models ja nasce com dono certo, e o volume nomeado herda essa permissao.
RUN useradd --create-home --uid 1000 ml \
    && mkdir -p /models \
    && chown ml:ml /models
USER ml

EXPOSE 8000

# Quantidade de processos do uvicorn: ele le o WEB_CONCURRENCY sozinho (padrao 4, ajustavel no compose).
# Medido com k6 (300 VUs sem pausa, direto no ML): 2 workers deram p95 de 1,05 s, e 4 deram 0,38 s (RNF01).
ENV WEB_CONCURRENCY=4
CMD ["uvicorn", "app.main:app", "--host", "0.0.0.0", "--port", "8000"]
