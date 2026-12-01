"""Caso de uso do RF05: treinar a partir de um pedido da fila e avisar o andamento."""

from app.application.treinar import TreinarModelo
from app.domain.avaliacao import DadosInvalidos
from app.domain.ports import PublicadorStatus
from app.domain.treinamento import AtualizacaoTreinamento, PedidoTreinamento, StatusTreinamento


class TreinamentoFalhou(RuntimeError):
    """O treino falhou e o FALHOU já foi avisado: a mensagem deve ir para a DLQ."""


class ProcessarTreinamento:
    def __init__(self, treinar: TreinarModelo, publicador: PublicadorStatus) -> None:
        self._treinar = treinar
        self._publicador = publicador

    def executar(self, pedido: PedidoTreinamento) -> None:
        # Erro ao publicar (RabbitMQ fora) não é falha do treino: sobe como está, a mensagem
        # não recebe ack e o RabbitMQ entrega de novo quando a conexão voltar.
        self._publicar(pedido, StatusTreinamento.EM_ANDAMENTO)
        try:
            resultado = self._treinar.executar(pedido.amostras)
        except Exception as erro:
            # O detalhe técnico fica no log. Só mensagem de regra nossa vai para a tela.
            mensagem = str(erro) if isinstance(erro, DadosInvalidos) else "Erro interno no treinamento"
            self._publicar(pedido, StatusTreinamento.FALHOU, mensagem=mensagem)
            raise TreinamentoFalhou(mensagem) from erro
        self._publicar(
            pedido,
            StatusTreinamento.CONCLUIDO,
            acuracia=resultado.acuracia,
            versao_modelo=resultado.versao_modelo,
        )

    def _publicar(self, pedido: PedidoTreinamento, status: StatusTreinamento, **dados) -> None:
        self._publicador.publicar(AtualizacaoTreinamento(pedido.solicitacao_id, status, **dados))
