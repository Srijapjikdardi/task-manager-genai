"""Unit tests for the AI logic. No network, no FastAPI needed."""
from datetime import date

from app.assistant import (Assistant, Task, mock_subtasks, mock_summary,
                           parse_subtasks)

TODAY = date(2026, 12, 6)


class FakeLLM:
    name = "fake-model"

    def __init__(self, reply: str):
        self.reply = reply
        self.calls = []

    def complete(self, system, prompt, max_tokens):
        self.calls.append((system, prompt, max_tokens))
        return self.reply


def test_parse_json_array():
    assert parse_subtasks('["a", "b", "c"]') == ["a", "b", "c"]


def test_parse_json_inside_prose_and_dedupes():
    assert parse_subtasks('Sure! ["Draft", "draft", " Review "] hope it helps') == ["Draft", "Review"]


def test_parse_numbered_and_bulleted_lists():
    assert parse_subtasks("1. one\n2) two\n- three\n* four\n\n") == ["one", "two", "three", "four"]


def test_parse_caps_at_six_and_trims_length():
    items = parse_subtasks(str([f"step {i}" for i in range(10)]).replace("'", '"'))
    assert len(items) == 6
    assert len(parse_subtasks('["' + "x" * 500 + '"]')[0]) == 200


def test_mock_summary_counts_overdue_and_next_due():
    tasks = [
        Task("Old", status="TODO", due_date=date(2026, 12, 1)),
        Task("Soon", status="IN_PROGRESS", due_date=date(2026, 12, 9)),
        Task("Later", status="TODO", due_date=date(2026, 12, 30)),
        Task("Finished", status="DONE", due_date=date(2026, 11, 1)),
    ]
    s = mock_summary(tasks, TODAY)
    assert "4 tasks: 2 to do, 1 in progress, 1 done." in s
    assert "1 overdue: Old." in s          # DONE tasks are never overdue
    assert "Next due: Soon on 2026-12-09." in s


def test_mock_summary_edge_cases():
    assert mock_summary([], TODAY) == "You have no tasks yet."
    assert "Everything is done." in mock_summary([Task("a", status="DONE")], TODAY)
    assert "1 task:" in mock_summary([Task("a")], TODAY)


def test_mock_mode_never_calls_llm():
    a = Assistant(None)
    assert a.mode == "mock" and a.model_name == "mock"
    assert a.subtasks("Plan trip", None) == mock_subtasks("Plan trip")


def test_llm_mode_summary_prompt_contains_tasks_and_date():
    llm = FakeLLM("  All good.  ")
    a = Assistant(llm)
    out = a.summarize([Task("Write report", "for class", "TODO", date(2026, 12, 8))], TODAY)
    assert out == "All good."
    _, prompt, _ = llm.calls[0]
    assert "Today is 2026-12-06" in prompt
    assert "[TODO] Write report, due 2026-12-08 - for class" in prompt


def test_llm_mode_empty_list_skips_llm():
    llm = FakeLLM("should not be used")
    assert Assistant(llm).summarize([], TODAY) == "You have no tasks yet."
    assert llm.calls == []


def test_llm_subtasks_parsed_and_fallback_when_unusable():
    assert Assistant(FakeLLM('["a", "b", "c"]')).subtasks("T", None) == ["a", "b", "c"]
    assert Assistant(FakeLLM("   ")).subtasks("T", None) == mock_subtasks("T")


def test_due_today_is_not_overdue():
    s = mock_summary([Task("Today", due_date=TODAY)], TODAY)
    assert "overdue" not in s
    assert "Next due: Today on 2026-12-06." in s
