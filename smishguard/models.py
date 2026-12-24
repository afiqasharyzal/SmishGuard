"""Data classes and the JSON-backed message store."""
from __future__ import annotations

import json
import uuid
from dataclasses import asdict, dataclass, field
from datetime import datetime
from pathlib import Path
from typing import Optional


@dataclass
class ScanResult:
    risk: float                 # 0..1, mean malicious probability across models
    level: str                  # "safe" | "suspicious" | "danger" | "error"
    votes: int                  # models that flagged the message
    total: int                  # models that voted
    per_model: dict = field(default_factory=dict)  # name -> [label, confidence %]
    demo: bool = False          # True when the keyword fallback was used


@dataclass
class Message:
    sender: str
    text: str
    direction: str              # "in" | "out"
    id: str = field(default_factory=lambda: uuid.uuid4().hex)
    timestamp: str = field(default_factory=lambda: datetime.now().isoformat(timespec="seconds"))
    scan: Optional[dict] = None  # ScanResult as dict; None = not scanned yet


class MessageStore:
    def __init__(self, path: Path):
        self.path = Path(path)
        self.messages: list[Message] = []
        self.load()

    # -- persistence
    def load(self) -> None:
        if not self.path.is_file():
            return
        try:
            raw = json.loads(self.path.read_text(encoding="utf-8"))
            self.messages = [Message(**m) for m in raw]
        except (json.JSONDecodeError, TypeError):
            self.messages = []

    def save(self) -> None:
        self.path.parent.mkdir(parents=True, exist_ok=True)
        data = [asdict(m) for m in self.messages]
        self.path.write_text(json.dumps(data, indent=2, ensure_ascii=False), encoding="utf-8")

    # -- queries
    def thread(self, sender: str) -> list[Message]:
        return [m for m in self.messages if m.sender == sender]

    def senders(self) -> list[str]:
        """Senders ordered by most recent activity."""
        latest: dict[str, str] = {}
        for m in self.messages:
            latest[m.sender] = max(latest.get(m.sender, ""), m.timestamp)
        return sorted(latest, key=lambda s: latest[s], reverse=True)

    def pending(self) -> list[Message]:
        return [m for m in self.messages if m.direction == "in" and m.scan is None]

    # -- changes
    def add(self, msg: Message) -> Message:
        self.messages.append(msg)
        self.save()
        return msg

    def set_scan(self, message_id: str, scan: dict) -> None:
        for m in self.messages:
            if m.id == message_id:
                m.scan = scan
                break
        self.save()

    def clear(self) -> None:
        self.messages = []
        self.save()
