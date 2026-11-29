"""Adaptador de entrada (FastAPI) com o núcleo ligado a fakes."""

import pytest
from fastapi.testclient import TestClient

from app.adapters.http_api import criar_app
from app.application.classificar import ClassificarCompetencia
from app.application.modelo_em_uso import ModeloEmUso
from app.domain.nivel import Nivel
from tests.fakes import ClassificadorFake, RepositorioFake

CORPO = {"anosExperiencia": 3, "cursosConcluidos": 4, "mediaNotas": 8.1, "notaAvaliacao": 78}


def cliente(classificador=None) -> TestClient:
    modelo = ModeloEmUso(RepositorioFake())
    if classificador:
        modelo.trocar(classificador)
    return TestClient(criar_app(modelo, ClassificarCompetencia(modelo)))


def test_classificar_responde_no_formato_do_contrato():
    resposta = cliente(ClassificadorFake(versao=2, nivel=Nivel.INTERMEDIARIO, confianca=0.82)).post(
        "/classificar", json=CORPO
    )

    assert resposta.status_code == 200
    assert resposta.json() == {"nivel": "INTERMEDIARIO", "confianca": 0.82, "versaoModelo": 2}


@pytest.mark.parametrize(
    ("campo", "valor"),
    [("notaAvaliacao", 150), ("mediaNotas", -1), ("anosExperiencia", -2), ("notaAvaliacao", "abc")],
)
def test_entrada_invalida_da_422_com_erro_legivel(campo, valor):
    resposta = cliente(ClassificadorFake()).post("/classificar", json={**CORPO, campo: valor})

    assert resposta.status_code == 422
    assert campo in resposta.json()["erro"]


def test_campo_faltando_da_422():
    corpo = {k: v for k, v in CORPO.items() if k != "mediaNotas"}
    resposta = cliente(ClassificadorFake()).post("/classificar", json=corpo)
    assert resposta.status_code == 422
    assert "mediaNotas" in resposta.json()["erro"]


def test_sem_modelo_classificar_e_health_dao_503():
    api = cliente()
    assert api.post("/classificar", json=CORPO).status_code == 503
    assert api.get("/health").status_code == 503


def test_health_e_modelo_mostram_a_versao_em_uso():
    api = cliente(ClassificadorFake(versao=5))

    assert api.get("/health").json() == {"status": "UP", "versaoModelo": 5}
    assert api.get("/modelo").json() == {"versaoModelo": 5, "acuracia": 0.9}
