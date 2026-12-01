"""Adaptador de saída: implementa as portas Classificador e Treinador com scikit-learn."""

import numpy as np
from sklearn.ensemble import RandomForestClassifier
from sklearn.metrics import accuracy_score
from sklearn.model_selection import train_test_split

from app import dataset
from app.domain.avaliacao import PerfilAvaliado
from app.domain.nivel import Nivel


class ClassificadorSklearn:
    def __init__(self, estimador: RandomForestClassifier, versao: int, acuracia: float) -> None:
        self._estimador = estimador
        self._versao = versao
        self._acuracia = acuracia

    @property
    def versao(self) -> int:
        return self._versao

    @property
    def acuracia(self) -> float:
        return self._acuracia

    @property
    def estimador(self) -> RandomForestClassifier:
        return self._estimador

    def prever(self, perfil: PerfilAvaliado) -> tuple[Nivel, float]:
        probabilidades = self._probabilidades(perfil.como_vetor())
        posicao = int(np.argmax(probabilidades))
        indice_nivel = int(self._estimador.classes_[posicao])
        return Nivel.do_indice(indice_nivel), float(probabilidades[posicao])

    def _probabilidades(self, vetor: list[float]) -> np.ndarray:
        # Media das arvores, igual ao predict_proba da floresta. O predict_proba monta um executor
        # paralelo a cada chamada, o que custa muita CPU para classificar 1 perfil so (RNF01).
        # float32 e o tipo interno das arvores do scikit-learn.
        amostra = np.array([vetor], dtype=np.float32)
        soma = sum(a.predict_proba(amostra, check_input=False)[0] for a in self._estimador.estimators_)
        return soma / len(self._estimador.estimators_)


class TreinadorSklearn:
    """Treina uma RandomForest com o dataset sintético e mede a acurácia em 20% separados."""

    def __init__(self, semente: int | None = None) -> None:
        self._semente = semente

    def treinar(self, amostras: int, versao: int) -> ClassificadorSklearn:
        X, y = dataset.gerar(amostras, self._semente)
        X_treino, X_teste, y_treino, y_teste = train_test_split(
            X, y, test_size=0.2, random_state=self._semente, stratify=y
        )
        # Árvores rasas e n_jobs=1: a inferência de 1 amostra fica em poucos ms (RNF01).
        estimador = RandomForestClassifier(
            n_estimators=60, max_depth=10, random_state=self._semente, n_jobs=1
        )
        estimador.fit(X_treino, y_treino)
        acuracia = float(accuracy_score(y_teste, estimador.predict(X_teste)))
        return ClassificadorSklearn(estimador, versao, round(acuracia, 4))
