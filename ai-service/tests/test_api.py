"""HTTP tests for the FastAPI app, in mock mode (no API key)."""
import os

os.environ["AI_MODE"] = "mock"

from fastapi.testclient import TestClient  # noqa: E402

from app import main  # noqa: E402
from app.assistant import Assistant  # noqa: E402

client = TestClient(main.app)


def test_health():
    r = client.get("/health")
    assert r.status_code == 200
    assert r.json() == {"status": "ok", "mode": "mock", "model": "mock"}


def test_summarize_accepts_java_payload():
    payload = {"tasks": [
        {"title": "A", "description": None, "status": "TODO", "dueDate": "2000-01-01"},
        {"title": "B", "description": "x", "status": "DONE", "dueDate": None},
    ]}
    r = client.post("/summarize", json=payload)
    assert r.status_code == 200
    body = r.json()
    assert body["model"] == "mock"
    assert "2 tasks" in body["summary"] and "1 overdue: A." in body["summary"]


def test_summarize_validation():
    assert client.post("/summarize", json={"tasks": [{"title": ""}]}).status_code == 422
    assert client.post("/summarize", json={"tasks": [{"title": "a", "status": "NOPE"}]}).status_code == 422
    assert client.post("/summarize", json={"tasks": [{"title": "a"}] * 101}).status_code == 422


def test_subtasks():
    r = client.post("/subtasks", json={"title": "Plan trip", "description": None})
    assert r.status_code == 200
    assert len(r.json()["subtasks"]) == 5
    assert client.post("/subtasks", json={"title": ""}).status_code == 422


def test_llm_failure_returns_502(monkeypatch):
    class Boom:
        name = "boom"

        def complete(self, *a, **k):
            raise RuntimeError("upstream down")

    monkeypatch.setattr(main, "assistant", Assistant(Boom()))
    assert client.post("/subtasks", json={"title": "x"}).status_code == 502
    r = client.post("/summarize", json={"tasks": [{"title": "x"}]})
    assert r.status_code == 502 and "upstream" not in r.text
