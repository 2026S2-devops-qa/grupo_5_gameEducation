"""Adaptadores reais: scikit-learn, joblib e o dataset sintético."""

import numpy as np
import pytest

from app import dataset
from app.adapters.joblib_repositorio import RepositorioJoblib
from app.adapters.sklearn_classificador import TreinadorSklearn
from app.domain.nivel import Nivel
from tests.fakes import ClassificadorFake, perfil


@pytest.fixture(scope="module")
def treinado():
    return TreinadorSklearn(semente=42).treinar(amostras=3000, versao=1)


def test_dataset_e_deterministico_com_semente_e_tem_os_4_niveis():
    X1, y1 = dataset.gerar(2000, semente=7)
    X2, y2 = dataset.gerar(2000, semente=7)

    assert X1.shape == (2000, len(dataset.FEATURES))
    assert np.array_equal(X1, X2) and np.array_equal(y1, y2)
    assert set(np.unique(y1)) == {0, 1, 2, 3}


def test_dataset_nao_e_dominado_por_um_nivel_so():
    _, y = dataset.gerar(5000, semente=1)
    proporcoes = np.bincount(y, minlength=4) / len(y)
    assert proporcoes.min() > 0.05, proporcoes


def test_modelo_treinado_tem_acuracia_razoavel(treinado):
    assert treinado.versao == 1
    assert treinado.acuracia >= 0.75


def test_prever_devolve_nivel_valido_e_confianca_entre_0_e_1(treinado):
    nivel, confianca = treinado.prever(perfil())
    assert isinstance(nivel, Nivel)
    assert 0 < confianca <= 1


def test_previsao_e_igual_ao_predict_proba_da_floresta(treinado):
    X, _ = dataset.gerar(200, semente=3)
    esperado = treinado.estimador.predict_proba(X)
    for linha, probabilidades in zip(X, esperado):
        nivel, confianca = treinado.prever(
            perfil(
                anos_experiencia=int(linha[0]),
                cursos_concluidos=int(linha[1]),
                media_notas=float(linha[2]),
                nota_avaliacao=float(linha[3]),
            )
        )
        assert nivel.indice == treinado.estimador.classes_[np.argmax(probabilidades)]
        assert confianca == pytest.approx(probabilidades.max())


def test_perfis_extremos_caem_nas_pontas_da_escala(treinado):
    iniciante, _ = treinado.prever(perfil(anos_experiencia=0, cursos_concluidos=0, media_notas=4, nota_avaliacao=20))
    especialista, _ = treinado.prever(
        perfil(anos_experiencia=15, cursos_concluidos=25, media_notas=9.8, nota_avaliacao=98)
    )
    assert iniciante is Nivel.INICIANTE
    assert especialista is Nivel.ESPECIALISTA


def test_repositorio_vazio(tmp_path):
    repositorio = RepositorioJoblib(tmp_path)
    assert repositorio.carregar() is None
    assert repositorio.versao_disponivel() == 0


def test_repositorio_salva_e_carrega_o_mesmo_modelo(tmp_path, treinado):
    repositorio = RepositorioJoblib(tmp_path)

    repositorio.salvar(treinado)
    carregado = repositorio.carregar()

    assert repositorio.versao_disponivel() == 1
    assert carregado.versao == 1
    assert carregado.acuracia == treinado.acuracia
    assert carregado.prever(perfil()) == treinado.prever(perfil())
    assert not list(tmp_path.glob(".*"))  # nenhum temporário ficou para trás


def test_repositorio_recusa_classificador_que_nao_sabe_serializar(tmp_path):
    with pytest.raises(TypeError):
        RepositorioJoblib(tmp_path).salvar(ClassificadorFake())
