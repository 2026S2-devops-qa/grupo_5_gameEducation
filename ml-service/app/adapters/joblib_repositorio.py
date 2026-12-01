"""Adaptador de saída: guarda o modelo em disco com joblib (volume /models no compose)."""

import os
import tempfile
from pathlib import Path

import joblib

from app.adapters.sklearn_classificador import ClassificadorSklearn
from app.domain.ports import Classificador

ARQUIVO_MODELO = "modelo.joblib"
ARQUIVO_VERSAO = "versao.txt"


class RepositorioJoblib:
    def __init__(self, diretorio: str | Path) -> None:
        self._diretorio = Path(diretorio)
        self._diretorio.mkdir(parents=True, exist_ok=True)

    def carregar(self) -> ClassificadorSklearn | None:
        caminho = self._diretorio / ARQUIVO_MODELO
        if not caminho.exists():
            return None
        dados = joblib.load(caminho)
        return ClassificadorSklearn(dados["estimador"], dados["versao"], dados["acuracia"])

    def salvar(self, classificador: Classificador) -> None:
        if not isinstance(classificador, ClassificadorSklearn):
            raise TypeError("RepositorioJoblib só sabe salvar ClassificadorSklearn")
        dados = {
            "estimador": classificador.estimador,
            "versao": classificador.versao,
            "acuracia": classificador.acuracia,
        }
        # Grava em arquivo temporário e troca de uma vez: outro worker nunca lê um arquivo pela metade.
        self._gravar_atomico(ARQUIVO_MODELO, lambda f: joblib.dump(dados, f))
        self._gravar_atomico(ARQUIVO_VERSAO, lambda f: f.write(str(classificador.versao).encode()))

    def versao_disponivel(self) -> int:
        try:
            return int((self._diretorio / ARQUIVO_VERSAO).read_text().strip())
        except (FileNotFoundError, ValueError):
            return 0

    def _gravar_atomico(self, nome: str, escrever) -> None:
        descritor, temporario = tempfile.mkstemp(dir=self._diretorio, prefix=f".{nome}.")
        try:
            with os.fdopen(descritor, "wb") as arquivo:
                escrever(arquivo)
            os.replace(temporario, self._diretorio / nome)
        except BaseException:
            Path(temporario).unlink(missing_ok=True)
            raise
