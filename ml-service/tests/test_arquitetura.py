"""Regra da hexagonal (seção 4 do planejamento): o núcleo não importa framework nem adaptador.

É o equivalente, no Python, à regra do ArchUnit no Core.
"""

import ast
from pathlib import Path

import pytest

APP = Path(__file__).resolve().parents[1] / "app"

# O que cada camada do núcleo pode importar além da biblioteca padrão.
PERMITIDOS = {
    "domain": {"app.domain"},
    "application": {"app.domain", "app.application"},
}
PROIBIDOS = ("fastapi", "pydantic", "sklearn", "numpy", "joblib", "pika", "uvicorn", "app.adapters")


def imports_de(arquivo: Path) -> list[str]:
    arvore = ast.parse(arquivo.read_text(), filename=str(arquivo))
    nomes = []
    for no in ast.walk(arvore):
        if isinstance(no, ast.Import):
            nomes += [a.name for a in no.names]
        elif isinstance(no, ast.ImportFrom) and no.module:
            nomes.append(no.module)
    return nomes


@pytest.mark.parametrize("camada", sorted(PERMITIDOS))
def test_nucleo_nao_depende_de_framework_nem_de_adaptador(camada):
    violacoes = []
    for arquivo in (APP / camada).glob("*.py"):
        for nome in imports_de(arquivo):
            if nome.startswith(PROIBIDOS) or (
                nome.startswith("app.") and not nome.startswith(tuple(PERMITIDOS[camada]))
            ):
                violacoes.append(f"{arquivo.name} importa {nome}")
    assert not violacoes, violacoes
