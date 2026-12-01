"""Raiz de composição: liga os adaptadores às portas. É o único lugar que conhece tudo.

Rodar: uvicorn app.main:app --host 0.0.0.0 --port 8000 (processos em WEB_CONCURRENCY)
"""

import fcntl
import logging
import os
import threading
from contextlib import asynccontextmanager
from pathlib import Path

from fastapi import FastAPI

from app.adapters.http_api import criar_app
from app.adapters.joblib_repositorio import RepositorioJoblib
from app.adapters.rabbit_consumer import ConsumidorTreinamento
from app.adapters.sklearn_classificador import TreinadorSklearn
from app.application.classificar import ClassificarCompetencia
from app.application.modelo_em_uso import ModeloEmUso
from app.application.processar_treinamento import ProcessarTreinamento
from app.application.treinar import TreinarModelo

logging.basicConfig(level=logging.INFO, format="%(asctime)s %(levelname)s [%(name)s] %(message)s")
log = logging.getLogger("ml-service")

DIRETORIO_MODELOS = Path(os.getenv("MODELS_DIR", "/models"))
SEMENTE = int(os.environ["ML_SEMENTE"]) if os.getenv("ML_SEMENTE") else None

repositorio = RepositorioJoblib(DIRETORIO_MODELOS)
modelo = ModeloEmUso(repositorio)
treinar = TreinarModelo(TreinadorSklearn(SEMENTE), repositorio, modelo)
classificar = ClassificarCompetencia(modelo)

# Sem RABBITMQ_URL (ex.: rodando só o ml-service) o serviço classifica normalmente e não consome fila.
RABBITMQ_URL = os.getenv("RABBITMQ_URL")


@asynccontextmanager
async def lifespan(_: FastAPI):
    # Os processos do uvicorn sobem juntos. O lock de arquivo garante que só um treina a
    # versão 1; os outros esperam e carregam o modelo que o primeiro salvou.
    with open(DIRETORIO_MODELOS / ".startup.lock", "w") as trava:
        fcntl.flock(trava, fcntl.LOCK_EX)
        try:
            treinar.garantir_modelo_inicial()
        finally:
            fcntl.flock(trava, fcntl.LOCK_UN)
    atual = modelo.atual()
    log.info("Modelo versão %s carregado (acurácia %.4f)", atual.versao, atual.acuracia)

    parar = threading.Event()
    if RABBITMQ_URL:
        consumidor = ConsumidorTreinamento(
            RABBITMQ_URL,
            lambda publicador: ProcessarTreinamento(treinar, publicador),
            DIRETORIO_MODELOS / ".consumidor.lock",
            parar,
        )
        threading.Thread(target=consumidor.rodar, name="consumidor-treinamento", daemon=True).start()
    yield
    parar.set()


app = criar_app(modelo, classificar, lifespan)
