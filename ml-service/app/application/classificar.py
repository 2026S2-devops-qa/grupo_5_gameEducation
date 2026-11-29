"""Caso de uso do RF02: classificar o nível de competência de um colaborador."""

from app.application.modelo_em_uso import ModeloEmUso
from app.domain.avaliacao import Classificacao, PerfilAvaliado


class ClassificarCompetencia:
    def __init__(self, modelo: ModeloEmUso) -> None:
        self._modelo = modelo

    def executar(self, perfil: PerfilAvaliado) -> Classificacao:
        classificador = self._modelo.atual()
        nivel, confianca = classificador.prever(perfil)
        return Classificacao(
            nivel=nivel,
            confianca=round(confianca, 4),
            versao_modelo=classificador.versao,
        )
