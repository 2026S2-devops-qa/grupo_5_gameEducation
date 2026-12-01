"""Portas de saída do núcleo (hexagonal). Os adaptadores em app/adapters implementam estas interfaces.

O núcleo só conhece estes Protocols: trocar o scikit-learn ou o joblib por outra tecnologia
é escrever outro adaptador, sem mexer em domain/ nem em application/.
"""

from typing import Protocol

from app.domain.avaliacao import PerfilAvaliado
from app.domain.nivel import Nivel
from app.domain.treinamento import AtualizacaoTreinamento


class Classificador(Protocol):
    """Um modelo treinado, pronto para inferência."""

    @property
    def versao(self) -> int: ...

    @property
    def acuracia(self) -> float: ...

    def prever(self, perfil: PerfilAvaliado) -> tuple[Nivel, float]:
        """Devolve o nível previsto e a confiança (probabilidade da classe)."""
        ...


class Treinador(Protocol):
    """Gera dados, treina e mede um modelo novo."""

    def treinar(self, amostras: int, versao: int) -> Classificador: ...


class RepositorioModelo(Protocol):
    """Onde o modelo treinado fica guardado entre reinícios do container."""

    def carregar(self) -> Classificador | None: ...

    def salvar(self, classificador: Classificador) -> None: ...

    def versao_disponivel(self) -> int:
        """Versão salva no armazenamento (0 se não houver). Leitura barata, usada para
        perceber que outro processo treinou uma versão nova."""
        ...


class PublicadorStatus(Protocol):
    """Avisa o andamento de um treinamento para quem pediu (RF05)."""

    def publicar(self, atualizacao: AtualizacaoTreinamento) -> None: ...
