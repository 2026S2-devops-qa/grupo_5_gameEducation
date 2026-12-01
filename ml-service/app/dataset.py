"""Dataset sintético rotulado para o RF02.

Não há dados reais de colaboradores, então o rótulo vem de uma regra de negócio com ruído:
um score ponderado das 4 features, cortado em 4 faixas (uma por nível). O ruído faz o
modelo ter que generalizar, em vez de decorar a regra. Isso está nas Limitações do README.
"""

import numpy as np

FEATURES = ("anos_experiencia", "cursos_concluidos", "media_notas", "nota_avaliacao")

# Peso de cada feature no score (somam 1). A avaliação atual pesa mais que o histórico.
PESOS = (0.20, 0.15, 0.25, 0.40)
# Cortes do score (0 a 1) entre os níveis: abaixo de 0,53 é INICIANTE, e assim por diante.
# Escolhidos para os 4 níveis ficarem perto de 20%, 30%, 30% e 20% dos exemplos.
CORTES = (0.53, 0.68, 0.80)
RUIDO = 0.025


def score(anos: np.ndarray, cursos: np.ndarray, media: np.ndarray, nota: np.ndarray) -> np.ndarray:
    return (
        PESOS[0] * np.minimum(anos / 10, 1)
        + PESOS[1] * np.minimum(cursos / 20, 1)
        + PESOS[2] * (media / 10)
        + PESOS[3] * (nota / 100)
    )


def gerar(amostras: int, semente: int | None = None) -> tuple[np.ndarray, np.ndarray]:
    """Devolve (X, y): X com as features na ordem de FEATURES, y com o índice do Nivel (0 = INICIANTE)."""
    rng = np.random.default_rng(semente)
    anos = rng.integers(0, 21, amostras)
    # Quem tem mais tempo de casa tende a ter feito mais cursos.
    cursos = np.clip(anos * 1.2 + rng.normal(0, 4, amostras), 0, 40).round()
    media = np.clip(rng.normal(7.2, 1.4, amostras), 0, 10).round(1)
    nota = np.clip(rng.normal(65, 18, amostras), 0, 100).round()

    ruidoso = score(anos, cursos, media, nota) + rng.normal(0, RUIDO, amostras)
    y = np.digitize(ruidoso, CORTES)

    X = np.column_stack([anos, cursos, media, nota]).astype(float)
    return X, y
