"""Submit only individually selected URLs and reuse recent analyses."""
import os
import threading
import time
from collections import deque
from hashlib import sha256
from pathlib import Path
from urllib.parse import quote, urlsplit

import requests
from flask import Blueprint, jsonify, request

link_api = Blueprint("links", __name__)
BASE = "https://www.virustotal.com/api/v3"
_lock = threading.Lock()
_recent = deque()
_cache = {}


def _api_key(path):
    name = "VIRUSTOTAL_API_KEY"
    override = os.getenv(name, "").strip()
    if override:
        return override
    try:
        lines = path.read_text(encoding="utf-8-sig").splitlines()
    except (OSError, UnicodeError):
        return ""
    for line in lines:
        field, separator, value = line.partition("=")
        if separator and field.strip() == name:
            return value.strip().strip("'\"").strip()
    return ""


_key = _api_key(Path(__file__).resolve().parents[1] / ".env")


def _check(url, key):
    now = time.monotonic()
    for digest, (expires, _) in list(_cache.items()):
        if expires <= now:
            del _cache[digest]
    digest = sha256(url.encode()).digest()
    _, cached = _cache.get(digest, (0, None))
    if isinstance(cached, dict):
        return cached
    while _recent and now - _recent[0] >= 60:
        _recent.popleft()
    if len(_recent) >= 4:
        return {"status": "limited"}
    _recent.append(now)
    options = dict(headers={"x-apikey": key}, timeout=(3, 7), allow_redirects=False)
    if cached:
        response = requests.get(f"{BASE}/analyses/{quote(cached, safe='')}", **options)
    else:
        response = requests.post(f"{BASE}/urls", data={"url": url}, **options)
    if response.status_code in (401, 403):
        return {"status": "denied"}
    if response.status_code == 429:
        return {"status": "limited"}
    if response.status_code != 200:
        if response.status_code == 404:
            _cache.pop(digest, None)
        return {"status": "unavailable"}
    data = response.json()["data"]
    if not cached:
        analysis_id = data["id"]
        if not isinstance(analysis_id, str) or not analysis_id:
            raise ValueError("Missing analysis ID")
        _cache[digest] = (now + 1800, analysis_id)
        return {"status": "pending"}
    attributes = data["attributes"]
    if attributes["status"] in ("queued", "in-progress"):
        return {"status": "pending"}
    if attributes["status"] != "completed":
        return {"status": "unavailable"}
    stats = attributes["stats"]
    counts = {name: int(stats[name]) for name in
              ("malicious", "suspicious", "harmless", "undetected")}
    report = {"status": "complete", **counts}
    _cache[digest] = (now + 900, report)
    return report


@link_api.post("/scan-link")
def scan_link():
    body = request.get_json(silent=True)
    url = body.get("url") if isinstance(body, dict) else None
    try:
        if not isinstance(url, str) or len(url) > 4096 or any(c.isspace() for c in url):
            raise ValueError
        parts = urlsplit(url)
        if parts.scheme not in ("https", "http") or not parts.hostname or parts.username is not None:
            raise ValueError
    except ValueError:
        return jsonify(status="invalid"), 400
    if not _key:
        return jsonify(status="unconfigured")
    if not _lock.acquire(blocking=False):
        return jsonify(status="busy")
    try:
        return jsonify(_check(url, _key))
    except (requests.RequestException, KeyError, TypeError, ValueError):
        return jsonify(status="unavailable")
    finally:
        _lock.release()
