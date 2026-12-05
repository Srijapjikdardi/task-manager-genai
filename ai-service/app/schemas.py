"""Request/response models. JSON field names match the Java Task API (camelCase dueDate)."""
from datetime import date
from typing import Literal

from pydantic import BaseModel, ConfigDict, Field

Status = Literal["TODO", "IN_PROGRESS", "DONE"]


class TaskIn(BaseModel):
    model_config = ConfigDict(populate_by_name=True)

    title: str = Field(min_length=1, max_length=200)
    description: str | None = Field(default=None, max_length=2000)
    status: Status = "TODO"
    due_date: date | None = Field(default=None, alias="dueDate")


class SummarizeRequest(BaseModel):
    tasks: list[TaskIn] = Field(max_length=100)


class SummarizeResponse(BaseModel):
    summary: str
    model: str


class SubtasksRequest(BaseModel):
    title: str = Field(min_length=1, max_length=200)
    description: str | None = Field(default=None, max_length=2000)


class SubtasksResponse(BaseModel):
    subtasks: list[str]
    model: str
