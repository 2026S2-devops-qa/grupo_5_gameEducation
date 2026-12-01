"""Caso de uso de treino. Usado na subida (versão 1) e, no RF05, pelo consumidor do RabbitMQ."""

from app.application.modelo_em_uso import ModeloEmUso
from app.domain.avaliacao import DadosInvalidos, ResultadoTreino
from app.domain.ports import RepositorioModelo, Treinador

AMOSTRAS_MINIMAS = 200
AMOSTRAS_MAXIMAS = 50_000
AMOSTRAS_PADRAO = 2_000


class TreinarModelo:
    def __init__(
        self,
        treinador: Treinador,
        repositorio: RepositorioModelo,
        modelo: ModeloEmUso,
    ) -> None:
        self._treinador = treinador
        self._repositorio = repositorio
        self._modelo = modelo

    def executar(self, amostras: int = AMOSTRAS_PADRAO) -> ResultadoTreino:
        if not AMOSTRAS_MINIMAS <= amostras <= AMOSTRAS_MAXIMAS:
            raise DadosInvalidos(
                f"amostras deve estar entre {AMOSTRAS_MINIMAS} e {AMOSTRAS_MAXIMAS}"
            )
        versao = max(self._repositorio.versao_disponivel(), self._modelo.versao()) + 1
        classificador = self._treinador.treinar(amostras, versao)
        self._repositorio.salvar(classificador)
        self._modelo.trocar(classificador)
        return ResultadoTreino(
            versao_modelo=classificador.versao,
            acuracia=classificador.acuracia,
            amostras=amostras,
        )

    def garantir_modelo_inicial(self) -> None:
        """Na subida: usa o modelo salvo no volume, ou treina a versão 1 se não houver."""
        salvo = self._repositorio.carregar()
        if salvo is not None:
            self._modelo.trocar(salvo)
        else:
            self.executar(AMOSTRAS_PADRAO)
