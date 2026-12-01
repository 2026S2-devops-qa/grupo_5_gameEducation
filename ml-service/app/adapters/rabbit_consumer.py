"""Adaptadores do RabbitMQ (RF05): consumidor dos pedidos e publicador dos status."""

import fcntl
import json
import logging
import threading
from collections.abc import Callable
from pathlib import Path

import pika
from pika.adapters.blocking_connection import BlockingChannel

from app.application.processar_treinamento import ProcessarTreinamento, TreinamentoFalhou
from app.domain.avaliacao import DadosInvalidos
from app.domain.ports import PublicadorStatus
from app.domain.treinamento import AtualizacaoTreinamento, PedidoTreinamento

log = logging.getLogger("ml-service.rabbit")

# Contrato da seção 5.5 do planejamento. O Core declara exatamente o mesmo (RabbitConfig).
EXCHANGE = "ml.treinamento"
FILA_PEDIDOS = "ml.treinamento.solicitado"
FILA_DLQ = "ml.treinamento.solicitado.dlq"
FILA_STATUS = "ml.treinamento.status"
ROTA_PEDIDO = "solicitado"
ROTA_STATUS = "status"


def declarar(canal: BlockingChannel) -> None:
    """Idempotente: tanto faz se o Core ou o ml-service sobe primeiro."""
    canal.exchange_declare(EXCHANGE, exchange_type="direct", durable=True)
    canal.queue_declare(FILA_DLQ, durable=True)
    canal.queue_declare(
        FILA_PEDIDOS,
        durable=True,
        arguments={"x-dead-letter-exchange": "", "x-dead-letter-routing-key": FILA_DLQ},
    )
    canal.queue_declare(FILA_STATUS, durable=True)
    canal.queue_bind(FILA_PEDIDOS, EXCHANGE, ROTA_PEDIDO)
    canal.queue_bind(FILA_STATUS, EXCHANGE, ROTA_STATUS)


class PublicadorStatusRabbit:
    def __init__(self, canal: BlockingChannel) -> None:
        self._canal = canal

    def publicar(self, atualizacao: AtualizacaoTreinamento) -> None:
        corpo = {
            "solicitacaoId": atualizacao.solicitacao_id,
            "status": atualizacao.status.value,
            "acuracia": atualizacao.acuracia,
            "versaoModelo": atualizacao.versao_modelo,
            "mensagem": atualizacao.mensagem,
        }
        # Com confirm_delivery no canal, levanta exceção se o RabbitMQ não aceitar a mensagem.
        self._canal.basic_publish(
            EXCHANGE,
            ROTA_STATUS,
            json.dumps(corpo).encode(),
            pika.BasicProperties(
                content_type="application/json",
                content_encoding="utf-8",
                delivery_mode=pika.DeliveryMode.Persistent,
            ),
            mandatory=True,
        )


def tratar_mensagem(
    canal: BlockingChannel, tag: int, corpo: bytes, processar: ProcessarTreinamento
) -> None:
    """Ack só depois de terminar. Pedido inválido ou treino com falha vai para a DLQ (sem requeue)."""
    try:
        pedido = PedidoTreinamento.de_mensagem(json.loads(corpo))
    except (ValueError, DadosInvalidos) as erro:  # JSON inválido é um ValueError
        log.warning("Pedido inválido enviado para a DLQ: %s", erro)
        canal.basic_nack(tag, requeue=False)
        return
    log.info("Treinamento %s recebido (%s amostras)", pedido.solicitacao_id, pedido.amostras)
    try:
        processar.executar(pedido)
    except TreinamentoFalhou:
        log.exception("Treinamento %s falhou, mensagem enviada para a DLQ", pedido.solicitacao_id)
        canal.basic_nack(tag, requeue=False)
        return
    canal.basic_ack(tag)
    log.info("Treinamento %s concluído", pedido.solicitacao_id)


class ConsumidorTreinamento:
    """Roda numa thread de fundo. Só um processo do uvicorn consome por vez (trava de arquivo),
    para dois treinos nunca gerarem a mesma versão. Se ele cair, outro assume."""

    ESPERA_SEGUNDOS = 5

    def __init__(
        self,
        url: str,
        criar_processador: Callable[[PublicadorStatus], ProcessarTreinamento],
        trava: Path,
        parar: threading.Event,
    ) -> None:
        self._url = url
        self._criar_processador = criar_processador
        self._trava = trava
        self._parar = parar

    def rodar(self) -> None:
        with open(self._trava, "w") as arquivo:
            while not self._parar.is_set():
                try:
                    fcntl.flock(arquivo, fcntl.LOCK_EX | fcntl.LOCK_NB)
                    break
                except BlockingIOError:
                    self._parar.wait(self.ESPERA_SEGUNDOS)
            while not self._parar.is_set():
                try:
                    self._consumir()
                except Exception as erro:  # RabbitMQ fora não pode derrubar a classificação
                    log.warning(
                        "RabbitMQ indisponível (%s). Nova tentativa em %s s",
                        type(erro).__name__,
                        self.ESPERA_SEGUNDOS,
                    )
                    self._parar.wait(self.ESPERA_SEGUNDOS)

    def _consumir(self) -> None:
        parametros = pika.URLParameters(self._url)
        # O treino ocupa esta thread: o heartbeat precisa ser maior que o treino mais longo.
        parametros.heartbeat = 600
        with pika.BlockingConnection(parametros) as conexao:
            canal = conexao.channel()
            canal.confirm_delivery()
            declarar(canal)
            canal.basic_qos(prefetch_count=1)
            processar = self._criar_processador(PublicadorStatusRabbit(canal))
            log.info("Consumindo %s", FILA_PEDIDOS)
            for metodo, _, corpo in canal.consume(FILA_PEDIDOS, inactivity_timeout=1):
                if self._parar.is_set():
                    return  # sem ack, a mensagem volta para a fila
                if metodo is not None:
                    tratar_mensagem(canal, metodo.delivery_tag, corpo, processar)
