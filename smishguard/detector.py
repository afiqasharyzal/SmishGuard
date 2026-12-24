"""Smishing detector: wraps predict_email.py, with a keyword fallback."""
from __future__ import annotations

import re
import sys

from . import config
from .models import ScanResult

# Make predict_email.py importable from the project root.
if str(config.ROOT) not in sys.path:
    sys.path.insert(0, str(config.ROOT))

_URL = re.compile(r"(https?://|www\.)\S+", re.I)
_ODD_LINK = re.compile(r"(bit\.ly|tinyurl|t\.co|\.xyz|\.top|\.click|\.icu|\.cc)\b", re.I)
_WORDS = (
    "verify", "suspended", "urgent", "claim", "winner", "won", "prize", "password",
    "unpaid", "pay now", "limited time", "confirm", "otp", "parcel", "delivery fee",
    "account", "bank", "locked", "reward", "immediately",
)


def is_malicious_label(label) -> bool:
    text = str(label).lower()
    return any(k in text for k in config.MALICIOUS_KEYWORDS)


class SmishDetector:
    def __init__(self):
        self.ready = False
        self.demo = False
        self.error = ""
        self._predict = None
        self._artifacts = None
        self.n_traditional = 0
        self.n_neural = 0

    def load(self) -> None:
        """Load the trained models. Falls back to demo mode if anything fails."""
        try:
            import predict_email  # imports TensorFlow, so this can take a while

            self._predict = predict_email
            self._artifacts = predict_email.load_artifacts()
            self.n_traditional = len(self._artifacts[4])
            self.n_neural = len(self._artifacts[5])
        except Exception as exc:  # noqa: BLE001 - any failure should degrade gracefully
            self.demo = True
            self.error = str(exc).splitlines()[0] if str(exc) else exc.__class__.__name__
        self.ready = True

    def describe(self) -> str:
        if not self.ready:
            return "Loading AI models…"
        if self.demo:
            return f"Demo mode (keyword rules). Models not loaded: {self.error}"
        return f"AI active: {self.n_traditional} traditional + {self.n_neural} neural models"

    def scan(self, text: str) -> ScanResult:
        if self.demo:
            return self._scan_demo(text)

        raw = self._predict.classify_email(text, self._artifacts)
        per_model, probs = {}, []
        for name, (label, confidence) in raw.items():
            conf = float(confidence) / 100.0
            p_mal = conf if is_malicious_label(label) else 1.0 - conf
            probs.append(p_mal)
            per_model[name] = [str(label), round(float(confidence), 2)]

        risk = sum(probs) / len(probs) if probs else 0.0
        votes = sum(1 for p in probs if p >= 0.5)
        return ScanResult(risk, config.level_for(risk), votes, len(probs), per_model, demo=False)

    def _scan_demo(self, text: str) -> ScanResult:
        lowered = text.lower()
        score = 0.08 + 0.1 * sum(w in lowered for w in _WORDS)
        if _URL.search(text):
            score += 0.25
        if _ODD_LINK.search(text):
            score += 0.2
        risk = min(score, 0.97)
        flagged = risk >= 0.5
        label = "Smishing" if flagged else "Safe"
        conf = risk if flagged else 1 - risk
        return ScanResult(
            risk, config.level_for(risk), int(flagged), 1,
            {"Keyword rules (demo)": [label, round(conf * 100, 2)]}, demo=True,
        )
