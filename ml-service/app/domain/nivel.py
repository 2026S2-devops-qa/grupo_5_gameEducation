"""Nível de competência. Mesmo enum usado pelo Core (seção 5.4 do planejamento)."""

from enum import Enum


class Nivel(str, Enum):
    INICIANTE = "INICIANTE"
    INTERMEDIARIO = "INTERMEDIARIO"
    AVANCADO = "AVANCADO"
    ESPECIALISTA = "ESPECIALISTA"

    @property
    def indice(self) -> int:
        """Posição na escala (0 = INICIANTE). É o rótulo numérico usado no treino."""
        return list(Nivel).index(self)

    @classmethod
    def do_indice(cls, indice: int) -> "Nivel":
        return list(cls)[indice]
