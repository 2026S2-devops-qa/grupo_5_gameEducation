"""Casos de uso testados só com fakes das portas (o que a hexagonal permite)."""

import pytest

from app.application.classificar import ClassificarCompetencia
from app.application.modelo_em_uso import ModeloEmUso, ModeloIndisponivel
from app.application.treinar import AMOSTRAS_PADRAO, TreinarModelo
from app.domain.avaliacao import DadosInvalidos
from app.domain.nivel import Nivel
from tests.fakes import ClassificadorFake, RelogioFake, RepositorioFake, TreinadorFake, perfil


def montar(salvo=None):
    repositorio = RepositorioFake(salvo)
    relogio = RelogioFake()
    modelo = ModeloEmUso(repositorio, intervalo=2.0, relogio=relogio)
    treinador = TreinadorFake()
    return repositorio, relogio, modelo, treinador, TreinarModelo(treinador, repositorio, modelo)


# ---- classificar (RF02) ----


def test_classifica_com_o_modelo_em_uso():
    fake = ClassificadorFake(versao=3, nivel=Nivel.AVANCADO, confianca=0.876543)
    _, _, modelo, _, _ = montar()
    modelo.trocar(fake)

    resultado = ClassificarCompetencia(modelo).executar(perfil())

    assert resultado.nivel is Nivel.AVANCADO
    assert resultado.confianca == 0.8765
    assert resultado.versao_modelo == 3
    assert fake.recebidos == [perfil()]


def test_sem_modelo_treinado_a_classificacao_falha_com_erro_claro():
    _, _, modelo, _, _ = montar()
    with pytest.raises(ModeloIndisponivel):
        ClassificarCompetencia(modelo).executar(perfil())


# ---- treinar ----


def test_na_subida_sem_modelo_salvo_treina_a_versao_1():
    repositorio, _, modelo, treinador, treinar = montar()

    treinar.garantir_modelo_inicial()

    assert treinador.chamadas == [(AMOSTRAS_PADRAO, 1)]
    assert repositorio.salvamentos == 1
    assert modelo.atual().versao == 1


def test_na_subida_com_modelo_salvo_reaproveita_sem_treinar():
    repositorio, _, modelo, treinador, treinar = montar(salvo=ClassificadorFake(versao=4))

    treinar.garantir_modelo_inicial()

    assert treinador.chamadas == []
    assert repositorio.salvamentos == 0
    assert modelo.atual().versao == 4


def test_retreino_gera_versao_seguinte_salva_e_troca_o_modelo_em_memoria():
    repositorio, _, modelo, treinador, treinar = montar(salvo=ClassificadorFake(versao=2))
    treinar.garantir_modelo_inicial()

    resultado = treinar.executar(5000)

    assert resultado.versao_modelo == 3
    assert resultado.amostras == 5000
    assert resultado.acuracia == 0.9
    assert treinador.chamadas == [(5000, 3)]
    assert repositorio.salvo.versao == 3
    assert modelo.atual().versao == 3


@pytest.mark.parametrize("amostras", [0, 199, 50_001])
def test_rejeita_quantidade_de_amostras_fora_da_faixa(amostras):
    _, _, _, treinador, treinar = montar()
    with pytest.raises(DadosInvalidos, match="amostras"):
        treinar.executar(amostras)
    assert treinador.chamadas == []


# ---- sincronização entre workers ----


def test_percebe_versao_nova_salva_por_outro_processo_depois_do_intervalo():
    repositorio, relogio, modelo, _, _ = montar()
    modelo.trocar(ClassificadorFake(versao=1))

    repositorio.salvo = ClassificadorFake(versao=2)  # outro worker treinou

    relogio.agora = 1.0
    assert modelo.atual().versao == 1  # ainda dentro do intervalo, não consulta o disco
    assert repositorio.carregamentos == 0

    relogio.agora = 2.5
    assert modelo.atual().versao == 2
    assert repositorio.carregamentos == 1


def test_nao_recarrega_quando_a_versao_salva_e_a_mesma():
    repositorio, relogio, modelo, _, _ = montar(salvo=ClassificadorFake(versao=1))
    modelo.trocar(repositorio.salvo)

    relogio.agora = 10.0
    modelo.atual()

    assert repositorio.carregamentos == 0
