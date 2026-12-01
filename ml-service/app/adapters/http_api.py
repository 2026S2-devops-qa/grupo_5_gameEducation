"""Adaptador de entrada: API REST (FastAPI). Só traduz HTTP para os casos de uso e de volta."""

from collections.abc import Callable
from contextlib import AbstractAsyncContextManager

from fastapi import FastAPI, Request
from fastapi.exceptions import RequestValidationError
from fastapi.responses import JSONResponse
from pydantic import BaseModel, ConfigDict, Field
from pydantic.alias_generators import to_camel

from app.application.classificar import ClassificarCompetencia
from app.application.modelo_em_uso import ModeloEmUso, ModeloIndisponivel
from app.domain.avaliacao import DadosInvalidos, PerfilAvaliado
from app.domain.nivel import Nivel


class _Camel(BaseModel):
    # O Core (Java) manda e recebe camelCase, como no contrato da seção 5.4.
    model_config = ConfigDict(alias_generator=to_camel, populate_by_name=True)


class ClassificarRequest(_Camel):
    anos_experiencia: int = Field(ge=0, examples=[3])
    cursos_concluidos: int = Field(ge=0, examples=[4])
    media_notas: float = Field(ge=0, le=10, examples=[8.1])
    nota_avaliacao: float = Field(ge=0, le=100, examples=[78])


class ClassificarResponse(_Camel):
    nivel: Nivel
    confianca: float
    versao_modelo: int


class ModeloResponse(_Camel):
    versao_modelo: int
    acuracia: float


def criar_app(
    modelo: ModeloEmUso,
    classificar: ClassificarCompetencia,
    lifespan: Callable[[FastAPI], AbstractAsyncContextManager[None]] | None = None,
) -> FastAPI:
    app = FastAPI(
        title="ml-service",
        description="Classificação de nível de competência (RF02) e treino do modelo (RF05).",
        version="1.0.0",
        lifespan=lifespan,
    )

    @app.exception_handler(RequestValidationError)
    async def _validacao(_: Request, erro: RequestValidationError) -> JSONResponse:
        detalhes = "; ".join(
            f"{'.'.join(str(p) for p in e['loc'] if p != 'body')}: {e['msg']}" for e in erro.errors()
        )
        return JSONResponse(status_code=422, content={"erro": f"Dados inválidos: {detalhes}"})

    @app.exception_handler(DadosInvalidos)
    async def _dados_invalidos(_: Request, erro: DadosInvalidos) -> JSONResponse:
        return JSONResponse(status_code=422, content={"erro": str(erro)})

    @app.exception_handler(ModeloIndisponivel)
    async def _sem_modelo(_: Request, erro: ModeloIndisponivel) -> JSONResponse:
        return JSONResponse(status_code=503, content={"erro": str(erro)})

    # Rotas "def" (sem async): o FastAPI roda em thread pool, e o predict do sklearn é CPU.
    @app.post("/classificar", response_model=ClassificarResponse, response_model_by_alias=True)
    def classificar_competencia(req: ClassificarRequest) -> ClassificarResponse:
        perfil = PerfilAvaliado(
            anos_experiencia=req.anos_experiencia,
            cursos_concluidos=req.cursos_concluidos,
            media_notas=req.media_notas,
            nota_avaliacao=req.nota_avaliacao,
        )
        resultado = classificar.executar(perfil)
        return ClassificarResponse(
            nivel=resultado.nivel,
            confianca=resultado.confianca,
            versao_modelo=resultado.versao_modelo,
        )

    @app.get("/modelo", response_model=ModeloResponse, response_model_by_alias=True)
    def modelo_atual() -> ModeloResponse:
        atual = modelo.atual()
        return ModeloResponse(versao_modelo=atual.versao, acuracia=atual.acuracia)

    @app.get("/health")
    def health() -> JSONResponse:
        try:
            versao = modelo.atual().versao
        except ModeloIndisponivel:
            return JSONResponse(status_code=503, content={"status": "DOWN"})
        return JSONResponse(content={"status": "UP", "versaoModelo": versao})

    return app
