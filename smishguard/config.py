"""Central settings: paths, theme, and detection thresholds."""
from pathlib import Path

APP_NAME = "SmishGuard"

# Project root = the folder that holds sms_app.py and predict_email.py
ROOT = Path(__file__).resolve().parent.parent
DATA_FILE = ROOT / "data" / "messages.json"

# ---- Detection ---------------------------------------------------------
# A model label counts as "malicious" if it contains any of these words.
# Check your label_encoder classes and edit this if yours are named differently
# (e.g. "Phishing Email" / "Safe Email" already match "phish").
MALICIOUS_KEYWORDS = ("phish", "spam", "smish", "malicious", "fraud", "scam", "unsafe")

# Average malicious probability across all models.
DANGER_THRESHOLD = 0.75      # >= this: "Likely smishing"
SUSPICIOUS_THRESHOLD = 0.50  # >= this: "Suspicious"


def level_for(risk: float) -> str:
    if risk >= DANGER_THRESHOLD:
        return "danger"
    if risk >= SUSPICIOUS_THRESHOLD:
        return "suspicious"
    return "safe"


# ---- Theme (white + blue) ---------------------------------------------
FONT = "Segoe UI"
COLORS = {
    "primary": "#1D5FD1",
    "primary_dark": "#154AA8",
    "primary_soft": "#E6F0FF",
    "white": "#FFFFFF",
    "chat_bg": "#F5F8FE",
    "in_bubble": "#FFFFFF",
    "in_border": "#D6E3FA",
    "out_bubble": "#1D5FD1",
    "text": "#12233F",
    "muted": "#6B7C99",
    "line": "#E3EBF8",
    "danger_bg": "#FDECEC",
    "danger_fg": "#B42318",
    "warn_bg": "#FFF4E0",
    "warn_fg": "#B54708",
    "safe_bg": "#E6F0FF",
    "safe_fg": "#1D5FD1",
}
