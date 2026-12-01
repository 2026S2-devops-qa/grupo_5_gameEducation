"""RF05: caso de uso com fakes e adaptador do RabbitMQ com canal falso (sem broker)."""

import json

import pytest

from app.adapters.rabbit_consumer import (
    EXCHANGE,
    FILA_DLQ,
    FILA_PEDIDOS,
    FILA_STATUS,
    PublicadorStatusRabbit,
    declarar,
    tratar_mensagem,
)
from app.application.modelo_em_uso import ModeloEmUso
from app.application.processar_treinamento import ProcessarTreinamento, TreinamentoFalhou
from app.application.treinar import TreinarModelo
from app.domain.avaliacao import DadosInvalidos
from app.domain.treinamento import AtualizacaoTreinamento, PedidoTreinamento, StatusTreinamento
from tests.fakes import ClassificadorFake, RepositorioFake, TreinadorFake


class PublicadorFake:
    def __init__(self, erro_no: StatusTreinamento | None = None) -> None:
        self.publicados: list[AtualizacaoTreinamento] = []
        self._erro_no = erro_no

    def publicar(self, atualizacao: AtualizacaoTreinamento) -> None:
        if atualizacao.status is self._erro_no:
            raise ConnectionError("rabbit fora")
        self.publicados.append(atualizacao)


class TreinadorQuebrado:
    def treinar(self, amostras, versao):
        raise RuntimeError("detalhe interno: /models sem espaço")


class CanalFake:
    def __init__(self) -> None:
        self.eventos: list[tuple] = []
        self.filas: dict[str, dict] = {}
        self.binds: list[tuple] = []
        self.publicado: tuple | None = None

    def basic_ack(self, tag):
        self.eventos.append(("ack", tag))

    def basic_nack(self, tag, requeue):
        self.eventos.append(("nack", tag, requeue))

    def basic_publish(self, exchange, rota, corpo, propriedades, mandatory):
        self.publicado = (exchange, rota, json.loads(corpo), propriedades)

    def exchange_declare(self, exchange, exchange_type, durable):
        self.eventos.append(("exchange", exchange, exchange_type, durable))

    def queue_declare(self, fila, durable, arguments=None):
        self.filas[fila] = {"durable": durable, "arguments": arguments}

    def queue_bind(self, fila, exchange, rota):
        self.binds.append((fila, exchange, rota))


def montar(treinador=None, publicador=None):
    repositorio = RepositorioFake(ClassificadorFake(versao=3))
    modelo = ModeloEmUso(repositorio)
    modelo.trocar(repositorio.salvo)
    publicador = publicador or PublicadorFake()
    return ProcessarTreinamento(
        TreinarModelo(treinador or TreinadorFake(), repositorio, modelo), publicador
    ), publicador, modelo


PEDIDO = PedidoTreinamento(solicitacao_id=7, amostras=2000)
MENSAGEM = json.dumps({"solicitacaoId": 7, "amostras": 2000, "solicitadoPor": "admin"}).encode()


# ---- caso de uso ----


def test_treino_publica_em_andamento_e_concluido_e_troca_o_modelo():
    processar, publicador, modelo = montar()

    processar.executar(PEDIDO)

    assert publicador.publicados == [
        AtualizacaoTreinamento(7, StatusTreinamento.EM_ANDAMENTO),
        AtualizacaoTreinamento(7, StatusTreinamento.CONCLUIDO, acuracia=0.9, versao_modelo=4),
    ]
    assert modelo.atual().versao == 4


def test_falha_no_treino_publica_falhou_sem_vazar_detalhe_e_mantem_o_modelo():
    processar, publicador, modelo = montar(treinador=TreinadorQuebrado())

    with pytest.raises(TreinamentoFalhou):
        processar.executar(PEDIDO)

    assert publicador.publicados[-1] == AtualizacaoTreinamento(
        7, StatusTreinamento.FALHOU, mensagem="Erro interno no treinamento"
    )
    assert modelo.atual().versao == 3


def test_amostras_fora_da_faixa_explica_o_motivo():
    processar, publicador, _ = montar()
    with pytest.raises(TreinamentoFalhou):
        processar.executar(PedidoTreinamento(7, 10))
    assert "amostras" in publicador.publicados[-1].mensagem


def test_rabbit_fora_ao_avisar_nao_vira_falha_do_treino():
    publicador = PublicadorFake(erro_no=StatusTreinamento.CONCLUIDO)
    processar, _, _ = montar(publicador=publicador)
    with pytest.raises(ConnectionError):
        processar.executar(PEDIDO)
    assert [p.status for p in publicador.publicados] == [StatusTreinamento.EM_ANDAMENTO]


@pytest.mark.parametrize(
    "dados", [[], {}, {"solicitacaoId": 1}, {"solicitacaoId": "1", "amostras": 2000}, {"solicitacaoId": 1, "amostras": True}]
)
def test_mensagem_fora_do_contrato_e_rejeitada(dados):
    with pytest.raises(DadosInvalidos):
        PedidoTreinamento.de_mensagem(dados)


# ---- adaptador RabbitMQ ----


def test_ack_so_depois_de_terminar():
    canal = CanalFake()
    processar, publicador, _ = montar()
    tratar_mensagem(canal, 1, MENSAGEM, processar)
    assert publicador.publicados[-1].status is StatusTreinamento.CONCLUIDO
    assert canal.eventos == [("ack", 1)]


def test_treino_com_falha_vai_para_a_dlq():
    canal = CanalFake()
    tratar_mensagem(canal, 2, MENSAGEM, montar(treinador=TreinadorQuebrado())[0])
    assert canal.eventos == [("nack", 2, False)]


@pytest.mark.parametrize("corpo", [b"nao e json", b"\xff\xfe", b"{}"])
def test_mensagem_invalida_vai_para_a_dlq_sem_derrubar_o_consumidor(corpo):
    canal = CanalFake()
    tratar_mensagem(canal, 3, corpo, montar()[0])
    assert canal.eventos == [("nack", 3, False)]


def test_queda_do_rabbit_nao_da_ack_nem_nack():
    canal = CanalFake()
    processar, _, _ = montar(publicador=PublicadorFake(erro_no=StatusTreinamento.CONCLUIDO))
    with pytest.raises(ConnectionError):
        tratar_mensagem(canal, 4, MENSAGEM, processar)
    assert canal.eventos == []


def test_publica_status_no_formato_do_contrato_e_persistente():
    canal = CanalFake()
    PublicadorStatusRabbit(canal).publicar(
        AtualizacaoTreinamento(7, StatusTreinamento.CONCLUIDO, acuracia=0.91, versao_modelo=4)
    )
    exchange, rota, corpo, propriedades = canal.publicado
    assert (exchange, rota) == (EXCHANGE, "status")
    assert corpo == {
        "solicitacaoId": 7, "status": "CONCLUIDO", "acuracia": 0.91, "versaoModelo": 4, "mensagem": None,
    }
    assert propriedades.delivery_mode == 2
    assert propriedades.content_type == "application/json"


def test_filas_duraveis_com_dlq():
    canal = CanalFake()
    declarar(canal)
    assert ("exchange", EXCHANGE, "direct", True) in canal.eventos
    assert all(f["durable"] for f in canal.filas.values())
    assert set(canal.filas) == {FILA_PEDIDOS, FILA_STATUS, FILA_DLQ}
    assert canal.filas[FILA_PEDIDOS]["arguments"]["x-dead-letter-routing-key"] == FILA_DLQ
    assert (FILA_PEDIDOS, EXCHANGE, "solicitado") in canal.binds
