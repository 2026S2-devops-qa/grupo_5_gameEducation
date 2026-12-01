"""Fakes das portas: os testes do núcleo rodam sem scikit-learn, sem disco e sem rede."""

from app.domain.avaliacao import PerfilAvaliado
from app.domain.nivel import Nivel


class ClassificadorFake:
    def __init__(self, versao: int = 1, nivel: Nivel = Nivel.INTERMEDIARIO, confianca: float = 0.8) -> None:
        self.versao = versao
        self.acuracia = 0.9
        self._nivel = nivel
        self._confianca = confianca
        self.recebidos: list[PerfilAvaliado] = []

    def prever(self, perfil: PerfilAvaliado) -> tuple[Nivel, float]:
        self.recebidos.append(perfil)
        return self._nivel, self._confianca


class TreinadorFake:
    def __init__(self) -> None:
        self.chamadas: list[tuple[int, int]] = []

    def treinar(self, amostras: int, versao: int) -> ClassificadorFake:
        self.chamadas.append((amostras, versao))
        return ClassificadorFake(versao=versao)


class RepositorioFake:
    def __init__(self, salvo: ClassificadorFake | None = None) -> None:
        self.salvo = salvo
        self.salvamentos = 0
        self.carregamentos = 0

    def carregar(self) -> ClassificadorFake | None:
        self.carregamentos += 1
        return self.salvo

    def salvar(self, classificador: ClassificadorFake) -> None:
        self.salvamentos += 1
        self.salvo = classificador

    def versao_disponivel(self) -> int:
        return self.salvo.versao if self.salvo else 0


class RelogioFake:
    def __init__(self) -> None:
        self.agora = 0.0

    def __call__(self) -> float:
        return self.agora


def perfil(**alteracoes) -> PerfilAvaliado:
    dados = dict(anos_experiencia=3, cursos_concluidos=4, media_notas=8.1, nota_avaliacao=78)
    dados.update(alteracoes)
    return PerfilAvaliado(**dados)
