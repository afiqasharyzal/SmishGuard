r"""SmishGuard scan server: lets the Android app use your trained models.

Run from this folder (next to predict_email.py and model_artifacts/):
    .\venv\Scripts\pip.exe install flask        (first time only)
    .\venv\Scripts\python.exe server.py

It also keeps running totals (data/global_stats.json) that the app's Home tab
shows as "community" statistics for every phone using this server.
"""
import json
import socket
import threading
from dataclasses import asdict
from datetime import date, timedelta
from pathlib import Path

from flask import Flask, jsonify, request

from smishguard.detector import SmishDetector
from smishguard.virustotal import link_api

app = Flask(__name__)
app.register_blueprint(link_api)
detector = SmishDetector()
detector.load()
_lock = threading.Lock()  # Keras models are not guaranteed thread-safe

STATS_FILE = Path(__file__).resolve().parent / "data" / "global_stats.json"


def _load_stats() -> dict:
    try:
        return json.loads(STATS_FILE.read_text(encoding="utf-8"))
    except (OSError, ValueError):
        return {"scanned": 0, "flagged": 0, "danger": 0, "days": {}}


_stats = _load_stats()


def _record(level: str) -> None:
    """Count one scan. Call while holding _lock."""
    flagged = level in ("danger", "suspicious")
    day = _stats["days"].setdefault(date.today().isoformat(), {"scanned": 0, "flagged": 0})
    _stats["scanned"] += 1
    day["scanned"] += 1
    if flagged:
        _stats["flagged"] += 1
        day["flagged"] += 1
    if level == "danger":
        _stats["danger"] += 1
    STATS_FILE.parent.mkdir(parents=True, exist_ok=True)
    STATS_FILE.write_text(json.dumps(_stats), encoding="utf-8")


@app.get("/health")
def health():
    return jsonify(status="ok", detail=detector.describe())


@app.post("/scan")
def scan():
    data = request.get_json(silent=True) or {}
    text = str(data.get("text", "")).strip()
    if not text:
        return jsonify(error="Field 'text' is required"), 400
    with _lock:
        result = detector.scan(text)
        _record(result.level)
    return jsonify(asdict(result))


@app.get("/stats")
def stats():
    with _lock:
        last7 = []
        for k in range(6, -1, -1):
            d = (date.today() - timedelta(days=k)).isoformat()
            counts = _stats["days"].get(d, {"scanned": 0, "flagged": 0})
            last7.append({"date": d, "scanned": counts["scanned"], "flagged": counts["flagged"]})
        return jsonify(
            scanned=_stats["scanned"], flagged=_stats["flagged"], danger=_stats["danger"], last7=last7,
        )


def _lan_ip() -> str:
    try:
        with socket.socket(socket.AF_INET, socket.SOCK_DGRAM) as s:
            s.connect(("8.8.8.8", 80))
            return s.getsockname()[0]
    except OSError:
        return "your-pc-ip"


if __name__ == "__main__":
    print(f"\n{detector.describe()}")
    print("Emulator address:   http://10.0.2.2:5000")
    print(f"Real phone address: http://{_lan_ip()}:5000  (phone and PC on the same Wi-Fi)\n")
    app.run(host="0.0.0.0", port=5000, threaded=True)
