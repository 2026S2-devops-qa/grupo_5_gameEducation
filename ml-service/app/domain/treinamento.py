"""Regras puras do treinamento assíncrono (RF05). Sem framework."""

from dataclasses import dataclass
from enum import Enum

from app.domain.avaliacao import DadosInvalidos


class StatusTreinamento(str, Enum):
    EM_ANDAMENTO = "EM_ANDAMENTO"
    CONCLUIDO = "CONCLUIDO"
    FALHOU = "FALHOU"


@dataclass(frozen=True)
class PedidoTreinamento:
    solicitacao_id: int
    amostras: int

    @classmethod
    def de_mensagem(cls, dados: object) -> "PedidoTreinamento":
        """Valida a mensagem da fila (seção 5.5 do planejamento)."""
        if not isinstance(dados, dict):
            raise DadosInvalidos("A mensagem deve ser um objeto JSON")
        valores = []
        for campo in ("solicitacaoId", "amostras"):
            valor = dados.get(campo)
            if not isinstance(valor, int) or isinstance(valor, bool):
                raise DadosInvalidos(f"{campo} deve ser um número inteiro")
            valores.append(valor)
        return cls(*valores)


@dataclass(frozen=True)
class AtualizacaoTreinamento:
    solicitacao_id: int
    status: StatusTreinamento
    acuracia: float | None = None
    versao_modelo: int | None = None
    mensagem: str | None = None
