import pytest

from app.domain.avaliacao import DadosInvalidos
from app.domain.nivel import Nivel
from tests.fakes import perfil


def test_niveis_seguem_a_ordem_da_escala():
    assert [n.indice for n in Nivel] == [0, 1, 2, 3]
    assert Nivel.do_indice(3) is Nivel.ESPECIALISTA


def test_perfil_valido_vira_vetor_na_ordem_das_features():
    assert perfil().como_vetor() == [3.0, 4.0, 8.1, 78.0]


def test_aceita_os_limites_das_faixas():
    perfil(anos_experiencia=0, cursos_concluidos=0, media_notas=0, nota_avaliacao=0)
    perfil(media_notas=10, nota_avaliacao=100)


@pytest.mark.parametrize(
    ("campo", "valor", "mensagem"),
    [
        ("anos_experiencia", -1, "anosExperiencia"),
        ("cursos_concluidos", -1, "cursosConcluidos"),
        ("media_notas", 10.5, "mediaNotas"),
        ("nota_avaliacao", 101, "notaAvaliacao"),
        ("nota_avaliacao", -0.1, "notaAvaliacao"),
    ],
)
def test_rejeita_valores_fora_da_faixa(campo, valor, mensagem):
    with pytest.raises(DadosInvalidos, match=mensagem):
        perfil(**{campo: valor})
