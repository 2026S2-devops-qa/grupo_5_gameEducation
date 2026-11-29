"""Regras puras da classificação de competência (RF02). Sem framework."""

from dataclasses import dataclass

from app.domain.nivel import Nivel


class DadosInvalidos(ValueError):
    """Entrada fora das faixas aceitas pelo modelo."""


@dataclass(frozen=True)
class PerfilAvaliado:
    """O que o modelo usa para classificar: histórico do colaborador + nota da avaliação."""

    anos_experiencia: int
    cursos_concluidos: int
    media_notas: float  # 0 a 10, média dos cursos concluídos
    nota_avaliacao: float  # 0 a 100, nota da avaliação de competência

    def __post_init__(self) -> None:
        if self.anos_experiencia < 0:
            raise DadosInvalidos("anosExperiencia não pode ser negativo")
        if self.cursos_concluidos < 0:
            raise DadosInvalidos("cursosConcluidos não pode ser negativo")
        if not 0 <= self.media_notas <= 10:
            raise DadosInvalidos("mediaNotas deve estar entre 0 e 10")
        if not 0 <= self.nota_avaliacao <= 100:
            raise DadosInvalidos("notaAvaliacao deve estar entre 0 e 100")

    def como_vetor(self) -> list[float]:
        """Ordem fixa das features. O treino e a inferência usam sempre esta ordem."""
        return [
            float(self.anos_experiencia),
            float(self.cursos_concluidos),
            float(self.media_notas),
            float(self.nota_avaliacao),
        ]


@dataclass(frozen=True)
class Classificacao:
    nivel: Nivel
    confianca: float  # probabilidade da classe escolhida, de 0 a 1
    versao_modelo: int


@dataclass(frozen=True)
class ResultadoTreino:
    versao_modelo: int
    acuracia: float  # medida em um conjunto de teste separado do treino
    amostras: int
