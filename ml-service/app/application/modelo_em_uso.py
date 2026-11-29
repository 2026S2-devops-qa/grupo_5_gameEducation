"""Guarda o modelo carregado em memória (é isso que mantém a inferência rápida, RNF01)."""

import threading
import time
from collections.abc import Callable

from app.domain.ports import Classificador, RepositorioModelo


class ModeloIndisponivel(RuntimeError):
    """Ainda não existe modelo treinado para responder."""


class ModeloEmUso:
    """Modelo ativo do processo, com troca segura entre threads.

    O uvicorn roda com mais de um worker (processo). Quando um deles treina uma versão nova
    (RF05), os outros percebem pelo repositório: a cada `intervalo` segundos o modelo em uso
    compara a sua versão com a versão salva e recarrega se ficou para trás.
    """

    def __init__(
        self,
        repositorio: RepositorioModelo,
        intervalo: float = 2.0,
        relogio: Callable[[], float] = time.monotonic,
    ) -> None:
        self._repositorio = repositorio
        self._intervalo = intervalo
        self._relogio = relogio
        self._lock = threading.Lock()
        self._classificador: Classificador | None = None
        self._ultima_checagem = float("-inf")

    def atual(self) -> Classificador:
        self._sincronizar()
        classificador = self._classificador
        if classificador is None:
            raise ModeloIndisponivel("Nenhum modelo treinado disponível")
        return classificador

    def versao(self) -> int:
        return self._classificador.versao if self._classificador else 0

    def trocar(self, classificador: Classificador) -> None:
        with self._lock:
            self._classificador = classificador
            self._ultima_checagem = self._relogio()

    def _sincronizar(self) -> None:
        agora = self._relogio()
        if agora - self._ultima_checagem < self._intervalo:
            return
        with self._lock:
            if agora - self._ultima_checagem < self._intervalo:
                return
            self._ultima_checagem = agora
            if self._repositorio.versao_disponivel() > self.versao():
                novo = self._repositorio.carregar()
                if novo is not None:
                    self._classificador = novo
