"""FastAPI service used by the Java Task API for task summaries and subtask suggestions."""
import logging

from fastapi import FastAPI, HTTPException

from . import assistant as ai
from .schemas import (SubtasksRequest, SubtasksResponse, SummarizeRequest,
                      SummarizeResponse)

log = logging.getLogger("ai-service")
app = FastAPI(title="Task Manager AI service", version="0.1.0")
assistant = ai.from_env()


@app.get("/health")
def health() -> dict:
    return {"status": "ok", "mode": assistant.mode, "model": assistant.model_name}


@app.post("/summarize", response_model=SummarizeResponse)
def summarize(req: SummarizeRequest) -> SummarizeResponse:
    tasks = [ai.Task(t.title, t.description, t.status, t.due_date) for t in req.tasks]
    try:
        text = assistant.summarize(tasks)
    except Exception:  # upstream LLM failure: tell the caller, do not leak details
        log.exception("summarize failed")
        raise HTTPException(status_code=502, detail="LLM request failed")
    return SummarizeResponse(summary=text, model=assistant.model_name)


@app.post("/subtasks", response_model=SubtasksResponse)
def subtasks(req: SubtasksRequest) -> SubtasksResponse:
    try:
        items = assistant.subtasks(req.title, req.description)
    except Exception:
        log.exception("subtasks failed")
        raise HTTPException(status_code=502, detail="LLM request failed")
    return SubtasksResponse(subtasks=items, model=assistant.model_name)
