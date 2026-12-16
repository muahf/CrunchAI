"""
Локальный тестовый сервер для CrunchAi:
- Дневник приёмов пищи (GET/POST /api/v1/meals, POST /api/v1/food-analyses) с сохранением в meals_state.json
- Станция и Наблюдатель: вход с ролью station/observer, привязка, загрузка/отправка аудио и событий
- ИИ-анализ звука/приёма пищи и прослушивание сохранённых записей на наблюдателе

Запуск:
    python mock_server.py
"""

from datetime import datetime, timedelta, timezone
from http.server import HTTPServer, BaseHTTPRequestHandler
import hashlib
import json
import os
import re
import struct
import time
import uuid
from urllib.parse import urlparse, parse_qs

BASE_DIR = os.path.dirname(os.path.abspath(__file__))
STATE_FILE = os.path.join(BASE_DIR, "meals_state.json")
USERS_STATE_FILE = os.path.join(BASE_DIR, "users_state.json")
AUDIO_DIR = os.path.join(BASE_DIR, "audio_clips")
os.makedirs(AUDIO_DIR, exist_ok=True)


def now_iso_utc() -> str:
    return datetime.now(timezone.utc).strftime("%Y-%m-%dT%H:%M:%SZ")


def load_users() -> dict[str, str]:
    if os.path.exists(USERS_STATE_FILE):
        try:
            with open(USERS_STATE_FILE, "r", encoding="utf-8") as f:
                data = json.load(f)
                if isinstance(data, dict):
                    return data
        except (OSError, json.JSONDecodeError):
            pass
    return {"owner@example.com": "12345678"}


def save_users(users: dict[str, str]) -> None:
    try:
        with open(USERS_STATE_FILE, "w", encoding="utf-8") as f:
            json.dump(users, f, ensure_ascii=False, indent=2)
    except OSError as e:
        print(f"[WARN] Не удалось сохранить {USERS_STATE_FILE}: {e}")


DEFAULT_MEALS = []

DEFAULT_EVENTS = []


def _make_sample_wav(path: str, freq_hz: float = 440.0, seconds: float = 1.5) -> None:
    if os.path.exists(path):
        return
    import math
    import wave

    sample_rate = 16000
    n_samples = int(sample_rate * seconds)
    with wave.open(path, "w") as wf:
        wf.setnchannels(1)
        wf.setsampwidth(2)
        wf.setframerate(sample_rate)
        frames = bytearray()
        for i in range(n_samples):
            t = i / sample_rate
            env = 0.5 * (1.0 - math.cos(2.0 * math.pi * min(t / seconds, 1.0)))
            val = int(12000 * env * math.sin(2.0 * math.pi * freq_hz * t))
            frames.extend(struct.pack("<h", val))
        wf.writeframes(bytes(frames))


_make_sample_wav(os.path.join(AUDIO_DIR, "sample-chew.wav"), freq_hz=330.0, seconds=1.5)
_make_sample_wav(os.path.join(AUDIO_DIR, "sample-cough.wav"), freq_hz=520.0, seconds=1.0)


def load_meals() -> list[dict]:
    if os.path.exists(STATE_FILE):
        try:
            with open(STATE_FILE, "r", encoding="utf-8") as f:
                data = json.load(f)
                if isinstance(data, list) and data:
                    return data
        except (OSError, json.JSONDecodeError):
            pass
    return [dict(m) for m in DEFAULT_MEALS]


def save_meals(meals: list[dict]) -> None:
    try:
        with open(STATE_FILE, "w", encoding="utf-8") as f:
            json.dump(meals, f, ensure_ascii=False, indent=2)
    except OSError as e:
        print(f"[WARN] Не удалось сохранить {STATE_FILE}: {e}")


def run_ai_sound_analysis(event_type: str, duration: int, confidence: float, byte_len: int = 0) -> dict:
    et = (event_type or "other").lower()
    if et == "chew":
        calm = 9 if duration >= 10 else 8
        summary = f"ИИ-анализ: ритмичное жевание ({duration} сек, уверенность {confidence:.0%}). Пищевое поведение в норме."
        risk = "none"
    elif et == "lap":
        calm = 9
        summary = f"ИИ-анализ: спокойное лакание воды/корма ({duration} сек). Гидратация и аппетит стабильны."
        risk = "none"
    elif et == "cough":
        calm = 5
        summary = f"ИИ-анализ: зафиксирован кашель ({duration} сек). Рекомендуется отследить повторения за сутки."
        risk = "watch"
    elif et == "bark":
        calm = 7
        summary = f"ИИ-анализ: вокализация/лай ({duration} сек). Возможна реакция на внешние стимулы."
        risk = "low"
    elif et == "purr":
        calm = 9
        summary = (
            f"ИИ-анализ: мурлыканье ({duration} сек). "
            "Если при этом ест быстро, корм нравится и питомец не напряжён."
        )
        risk = "none"
    elif et == "meow":
        calm = 8
        summary = f"ИИ-анализ: мяуканье ({duration} сек). Обычная вокализация, не лай."
        risk = "none"
    else:
        calm = 8
        summary = f"ИИ-анализ: звуковое событие «{et}» ({duration} сек, аудио {byte_len} Б) обработано."
        risk = "none"

    return {
        "calm_index": calm,
        "summary": summary,
        "risk_level": risk,
        "analyzed_at": now_iso_utc(),
    }


if os.path.exists(STATE_FILE):
    try:
        os.remove(STATE_FILE)
    except OSError:
        pass

MEALS_STORE: list[dict] = []
EVENTS_STORE: list[dict] = []
USERS_STORE: dict[str, str] = load_users()
ACTIVE_SESSION: dict = {
    "station_online": False,
    "station_name": "Станция Кухня",
    "pairing_key": None,
    "latest_event": None,
}

# Последние ~1 с PCM (два фрагмента по 0,5 с). Сырой multipart в live.wav не пишем: без RIFF это шипение.
LIVE_TTL_S = 8
LIVE_MAX_PARTS = 2
LIVE_BUFFER: dict = {"seq": 0, "parts": [], "updated": 0.0}


def _wav_data_chunk(data: bytes) -> bytes:
    if len(data) < 12 or data[:4] != b"RIFF" or data[8:12] != b"WAVE":
        return b""
    offset = 12
    while offset + 8 <= len(data):
        chunk_id = data[offset:offset + 4]
        chunk_size = int.from_bytes(data[offset + 4:offset + 8], "little")
        offset += 8
        available = data[offset:offset + chunk_size]
        if chunk_id == b"data":
            if len(available) % 2 == 1:
                available = available[:-1]
            return available
        offset += chunk_size + (chunk_size & 1)
    return b""


def _pcm_from_upload(data: bytes) -> bytes | None:
    """WAV, сырой PCM s16le, либо WAV, спрятанный в сыром multipart."""
    if not data:
        return None
    if data[:4] == b"RIFF":
        pcm = _wav_data_chunk(data)
        return pcm if len(pcm) >= 2 else None
    looks_like_multipart = data.startswith(b"--") or b"Content-Disposition" in data[:500]
    if looks_like_multipart:
        riff_at = data.find(b"RIFF")
        if riff_at == -1:
            return None
        pcm = _wav_data_chunk(data[riff_at:])
        return pcm if len(pcm) >= 2 else None
    if len(data) < 2:
        return None
    if len(data) % 2 == 1:
        data = data[:-1]
    return data


def _pcm_to_wav(pcm: bytes, rate: int = 16000) -> bytes:
    if len(pcm) % 2 == 1:
        pcm = pcm[:-1]
    header = struct.pack(
        "<4sI4s4sIHHIIHH4sI",
        b"RIFF", 36 + len(pcm), b"WAVE", b"fmt ", 16, 1, 1,
        rate, rate * 2, 2, 16, b"data", len(pcm),
    )
    return header + pcm


def _live_wav_bytes() -> bytes | None:
    parts = LIVE_BUFFER["parts"]
    if not parts or time.time() - float(LIVE_BUFFER["updated"]) >= LIVE_TTL_S:
        return None
    return _pcm_to_wav(b"".join(parts))


def _live_status_body() -> dict:
    if _live_wav_bytes() is None:
        return {"online": False, "audio_url": None, "seq": 0}
    seq = LIVE_BUFFER["seq"]
    return {"online": True, "audio_url": f"/api/v1/audio/live.wav?v={seq}", "seq": seq}


def _append_live_pcm(pcm: bytes) -> dict:
    LIVE_BUFFER["seq"] = int(LIVE_BUFFER["seq"]) + 1
    parts = LIVE_BUFFER["parts"]
    parts.append(pcm)
    del parts[:-LIVE_MAX_PARTS]
    LIVE_BUFFER["updated"] = time.time()
    return _live_status_body()


class MockApiHandler(BaseHTTPRequestHandler):
    def log_message(self, format, *args):
        print(f"[{now_iso_utc()}] {self.client_address[0]} - {format % args}")

    def _read_raw_body(self) -> bytes:
        length = int(self.headers.get("Content-Length", 0))
        if length <= 0:
            return b""
        return self.rfile.read(length)

    def _read_json_body(self) -> dict:
        raw_bytes = self._read_raw_body()
        if not raw_bytes:
            return {}
        try:
            data = json.loads(raw_bytes.decode("utf-8"))
            return data if isinstance(data, dict) else {}
        except (UnicodeDecodeError, json.JSONDecodeError):
            return {}

    def _extract_multipart_field(self, raw_bytes: bytes, field_name: str) -> str | None:
        content_type = self.headers.get("Content-Type", "")
        match = re.search(r"boundary=([^;\s]+)", content_type)
        if not match:
            return None
        boundary = match.group(1).strip('"').encode("utf-8")
        marker = f'name="{field_name}"'.encode("utf-8")
        for part in raw_bytes.split(b"--" + boundary):
            if marker in part and b"\r\n\r\n" in part:
                _, value = part.split(b"\r\n\r\n", 1)
                value = value.rstrip(b"\r\n")
                if value.endswith(b"--"):
                    value = value[:-2].rstrip(b"\r\n")
                return value.decode("utf-8", errors="ignore").strip()
        return None

    def _extract_multipart_file(self, raw_bytes: bytes, field_name: str = "file") -> bytes:
        content_type = self.headers.get("Content-Type", "")
        match = re.search(r"boundary=([^;\s]+)", content_type)
        if not match:
            return raw_bytes
        boundary = match.group(1).strip('"').encode("utf-8")
        marker = f'name="{field_name}"'.encode("utf-8")
        for part in raw_bytes.split(b"--" + boundary):
            if marker in part and b"\r\n\r\n" in part:
                _, data = part.split(b"\r\n\r\n", 1)
                data = data.rstrip(b"\r\n")
                if data.endswith(b"--"):
                    data = data[:-2].rstrip(b"\r\n")
                return data
        return raw_bytes

    def _save_upload(self, raw_bytes: bytes, content_type: str, field: str, filename: str) -> str | None:
        data = self._extract_multipart_file(raw_bytes, field) if "multipart/form-data" in content_type else raw_bytes
        if not data:
            print(f"[FILE] пустая загрузка, файл {filename} не записан")
            return None
        dest = os.path.join(AUDIO_DIR, filename)
        with open(dest, "wb") as f:
            f.write(data)
        print(f"[FILE] сохранён {dest} ({len(data)} байт)")
        return dest

    def _send_json(self, data, code=200, extra_headers=None):
        self.send_response(code)
        self.send_header("Content-Type", "application/json; charset=utf-8")
        self.send_header("Access-Control-Allow-Origin", "*")
        if extra_headers:
            for key, value in extra_headers.items():
                self.send_header(key, value)
        self.end_headers()
        self.wfile.write(json.dumps(data, ensure_ascii=False).encode("utf-8"))

    def _send_wav_bytes(self, content: bytes):
        self.send_response(200)
        self.send_header("Content-Type", "audio/wav")
        self.send_header("Content-Length", str(len(content)))
        self.send_header("Cache-Control", "no-store, no-cache, must-revalidate")
        self.send_header("Pragma", "no-cache")
        self.send_header("Accept-Ranges", "bytes")
        self.send_header("Access-Control-Allow-Origin", "*")
        self.end_headers()
        self.wfile.write(content)

    def _send_audio_file(self, file_path: str):
        if not os.path.exists(file_path):
            self._send_json({"code": "NOT_FOUND", "message": "Audio not found"}, 404)
            return
        with open(file_path, "rb") as f:
            content = f.read()
        self.send_response(200)
        lower = file_path.lower()
        if lower.endswith(".jpg") or lower.endswith(".jpeg"):
            mime = "image/jpeg"
        elif lower.endswith(".png"):
            mime = "image/png"
        elif lower.endswith(".mp3"):
            mime = "audio/mpeg"
        else:
            mime = "audio/wav"
        self.send_header("Content-Type", mime)
        self.send_header("Content-Length", str(len(content)))
        self.send_header("Cache-Control", "no-store")
        self.send_header("Accept-Ranges", "bytes")
        self.send_header("Access-Control-Allow-Origin", "*")
        self.end_headers()
        self.wfile.write(content)

    def do_OPTIONS(self):
        self.send_response(200)
        self.send_header("Access-Control-Allow-Origin", "*")
        self.send_header("Access-Control-Allow-Methods", "GET, POST, PUT, PATCH, DELETE, OPTIONS")
        self.send_header("Access-Control-Allow-Headers", "Content-Type, Authorization")
        self.end_headers()

    def do_GET(self):
        parsed = urlparse(self.path)
        path = parsed.path.rstrip("/")
        _ = parse_qs(parsed.query)

        if path.startswith("/api/v1/audio/"):
            filename = os.path.basename(path)
            if filename == "live.wav":
                wav = _live_wav_bytes()
                if not wav:
                    self._send_json({"code": "NOT_FOUND", "message": "Станция сейчас не передаёт звук"}, 404)
                    return
                self._send_wav_bytes(wav)
                return
            target = os.path.join(AUDIO_DIR, filename)
            self._send_audio_file(target)
        elif path.endswith("/api/v1/meals"):
            self._send_json({
                "items": list(reversed(MEALS_STORE)),
                "next_cursor": None,
                "has_more": False,
            })
        elif path.endswith("/api/v1/anomalies"):
            anomalies = [
                {
                    "id": ev["id"],
                    "type": ev["type"],
                    "started_at": ev["started_at"],
                    "duration": ev["duration"],
                }
                for ev in reversed(EVENTS_STORE)
                if ev.get("type") in ("cough", "bark", "other")
            ]
            self._send_json({
                "items": anomalies,
                "next_cursor": None,
                "has_more": False,
            })
        elif path.endswith("/api/v1/events") or path.endswith("/api/v1/station/stream"):
            self._send_json({
                "station": {
                    "online": ACTIVE_SESSION["station_online"],
                    "name": ACTIVE_SESSION["station_name"],
                    "pairing_key": ACTIVE_SESSION["pairing_key"],
                },
                "latest_event": ACTIVE_SESSION["latest_event"],
                "items": list(reversed(EVENTS_STORE)),
            })
        elif path.endswith("/api/v1/sounds"):
            items = [
                {
                    "id": ev["id"],
                    "type": ev["type"],
                    "confidence": ev["confidence"],
                    "started_at": ev["started_at"],
                    "duration": ev["duration"],
                    "audio_url": ev.get("audio_url"),
                    "ai_summary": ev.get("ai_summary"),
                }
                for ev in reversed(EVENTS_STORE)
            ]
            self._send_json({
                "items": items[:30],
                "next_cursor": None,
                "has_more": len(items) > 30,
            })
        elif path.endswith("/api/v1/live/status"):
            self._send_json(_live_status_body(), extra_headers={"Cache-Control": "no-store"})
        elif path.endswith("/api/v1/pet"):
            self._send_json({
                "name": "Барсик",
                "species": "cat",
                "age_month": 24,
                "weight_kg": 4.5,
                "body_score": 5,
            })
        else:
            self._send_json({
                "code": "NOT_FOUND",
                "message": "Not Found",
                "request_id": None,
            }, 404)

    def do_POST(self):
        parsed = urlparse(self.path)
        path = parsed.path.rstrip("/")
        content_type = self.headers.get("Content-Type", "").lower()

        if "multipart/form-data" in content_type or "image/" in content_type or "audio/" in content_type or "application/octet-stream" in content_type:
            raw_bytes = self._read_raw_body()
            body = {}
            if "multipart/form-data" in content_type:
                for key in ("kind", "type", "duration", "confidence", "station_name"):
                    val = self._extract_multipart_field(raw_bytes, key)
                    if val is not None:
                        body[key] = val
            print(f"[POST {path}] Бинарное тело: {len(raw_bytes)} байт, поля={body}")
        else:
            raw_bytes = b""
            body = self._read_json_body()

        if path.endswith("/api/v1/auth/signup"):
            email = (body.get("email") or "").strip().lower()
            password = body.get("password") or ""
            role = (body.get("role") or "observer").lower()
            if role not in ("station", "observer"):
                role = "observer"
            device_name = body.get("device_name") or ("Станция Кухня" if role == "station" else "Наблюдатель")

            if not email or not password:
                self._send_json({"error": {"code": "validation_error", "message": "Введите email и пароль"}}, 400)
                return

            if email in USERS_STORE:
                self._send_json({"error": {"code": "conflict", "message": "Аккаунт с таким email уже существует. Войдите"}}, 409)
                return

            USERS_STORE[email] = password
            save_users(USERS_STORE)
            MEALS_STORE.clear()
            EVENTS_STORE.clear()
            if os.path.exists(STATE_FILE):
                try:
                    os.remove(STATE_FILE)
                except OSError:
                    pass

            user_id = f"user-{uuid.uuid4().hex[:6]}"
            device_id = f"dev-{uuid.uuid4().hex[:6]}"
            if role == "station":
                ACTIVE_SESSION["station_online"] = True
                ACTIVE_SESSION["station_name"] = device_name

            self._send_json({
                "user": {"id": user_id, "email": email},
                "device": {"id": device_id, "role": role, "name": device_name},
                "token": f"mock-token-{user_id}",
                "expires_in": 3600,
            }, 201)

        elif path.endswith("/api/v1/auth/login"):
            email = (body.get("email") or "").strip().lower()
            password = body.get("password") or ""
            role = (body.get("role") or "observer").lower()
            if role not in ("station", "observer"):
                role = "observer"
            device_name = body.get("device_name") or ("Станция Кухня" if role == "station" else "Наблюдатель")

            if email not in USERS_STORE or USERS_STORE[email] != password:
                self._send_json({"error": {"code": "invalid_credentials", "message": "Неверный email или пароль"}}, 401)
                return

            user_id = f"user-{hashlib.md5(email.encode()).hexdigest()[:6]}"
            device_id = f"dev-{uuid.uuid4().hex[:6]}"
            if role == "station":
                ACTIVE_SESSION["station_online"] = True
                ACTIVE_SESSION["station_name"] = device_name

            self._send_json({
                "user": {"id": user_id, "email": email},
                "device": {"id": device_id, "role": role, "name": device_name},
                "token": f"mock-token-{user_id}",
                "expires_in": 3600,
            })
        elif path.endswith("/api/v1/meals"):
            meal = {
                "id": body.get("id") or f"m-{uuid.uuid4().hex[:8]}",
                "started_at": body.get("started_at") or now_iso_utc(),
                "duration": int(body.get("duration") or 180),
                "calm_index": int(body.get("calm_index") or 8),
            }
            MEALS_STORE.append(meal)
            save_meals(MEALS_STORE)
            self._send_json(meal, 201)
        elif path.endswith("/api/v1/pairing/sessions"):
            ACTIVE_SESSION["station_online"] = True
            key = f"{uuid.uuid4().hex[:3].upper()}-{uuid.uuid4().hex[3:6].upper()}"
            ACTIVE_SESSION["pairing_key"] = key
            expires = (datetime.now(timezone.utc) + timedelta(minutes=10)).strftime("%Y-%m-%dT%H:%M:%SZ")
            self._send_json({
                "key": key,
                "expires_at": expires,
            })
        elif path.endswith("/api/v1/pairing/confirm"):
            ACTIVE_SESSION["station_online"] = True
            self._send_json({
                "connection_id": "conn-001",
                "station_name": ACTIVE_SESSION["station_name"],
            })
        elif path.endswith("/api/v1/events/batch"):
            events = body.get("events")
            accepted = 0
            if isinstance(events, list):
                for ev in events:
                    if not isinstance(ev, dict):
                        continue
                    ev_id = ev.get("id") or f"ev-{uuid.uuid4().hex[:8]}"
                    ev_type = str(ev.get("type") or "other").lower()
                    confidence = float(ev.get("confidence") or 0.9)
                    started_at = ev.get("started_at") or now_iso_utc()
                    duration = int(ev.get("duration") or 8)
                    ai = run_ai_sound_analysis(ev_type, duration, confidence)
                    record = {
                        "id": ev_id,
                        "type": ev_type,
                        "confidence": confidence,
                        "started_at": started_at,
                        "duration": duration,
                        "ai_summary": ai["summary"],
                        "calm_index": ai["calm_index"],
                        "audio_url": "https://s-ul.eu/files/crunchai/sample-chew.wav" if ev_type in ("chew", "lap") else "https://s-ul.eu/files/crunchai/sample-cough.wav",
                    }
                    EVENTS_STORE.append(record)
                    ACTIVE_SESSION["latest_event"] = record
                    if ev_type in ("chew", "lap"):
                        meal_entry = {
                            "id": f"m-{ev_id}",
                            "started_at": started_at,
                            "duration": duration,
                            "calm_index": ai["calm_index"],
                            "ai_summary": ai["summary"],
                        }
                        MEALS_STORE.append(meal_entry)
                        save_meals(MEALS_STORE)
                    accepted += 1
            self._send_json({
                "accepted": accepted,
                "duplicates": [],
            })
        elif path.endswith("/api/v1/live/chunk"):
            extracted = self._extract_multipart_file(raw_bytes, "file") if "multipart/form-data" in content_type else raw_bytes
            pcm = _pcm_from_upload(extracted)
            if pcm is None and extracted is not raw_bytes:
                pcm = _pcm_from_upload(raw_bytes)
            if pcm is None:
                print(f"[LIVE] фрагмент отклонён ({len(raw_bytes)} байт), это не PCM/WAV")
                payload = _live_status_body()
                payload["saved"] = False
                self._send_json(payload, extra_headers={"Cache-Control": "no-store"})
            else:
                payload = _append_live_pcm(pcm)
                payload["saved"] = True
                print(f"[LIVE] seq={payload['seq']} pcm={len(pcm)} байт")
                self._send_json(payload, extra_headers={"Cache-Control": "no-store"})
        elif path.endswith("/api/v1/pet/photo"):
            name = f"pet-{uuid.uuid4().hex[:8]}.jpg"
            saved = self._save_upload(raw_bytes, content_type, "photo", name)
            if saved is None:
                saved = self._save_upload(raw_bytes, content_type, "file", name)
            self._send_json({
                "photo_url": f"/api/v1/audio/{name}" if saved else "",
            })
        elif path.endswith("/api/v1/station/audio") or path.endswith("/api/v1/audio/upload") or path.endswith("/api/v1/events/audio"):
            clip_name = f"clip-{uuid.uuid4().hex[:8]}.wav"
            saved = self._save_upload(raw_bytes, content_type, "file", clip_name)
            clip_path = os.path.join(AUDIO_DIR, clip_name)
            if saved is None:
                _make_sample_wav(clip_path, freq_hz=400.0, seconds=1.2)
            audio_bytes = open(clip_path, "rb").read() if os.path.exists(clip_path) else b""

            ev_type = str(body.get("type") or "chew").lower()
            duration = int(body.get("duration") or 12)
            confidence = float(body.get("confidence") or 0.91)
            ai = run_ai_sound_analysis(ev_type, duration, confidence, len(audio_bytes))

            record = {
                "id": f"ev-{uuid.uuid4().hex[:8]}",
                "type": ev_type,
                "confidence": confidence,
                "started_at": now_iso_utc(),
                "duration": duration,
                "ai_summary": ai["summary"],
                "calm_index": ai["calm_index"],
                "audio_url": f"/api/v1/audio/{clip_name}",
            }
            EVENTS_STORE.append(record)
            ACTIVE_SESSION["latest_event"] = record
            ACTIVE_SESSION["station_online"] = True

            self._send_json({
                "event": record,
                "ai_analysis": ai,
                "audio_url": record["audio_url"],
            }, 201)
        elif path.endswith("/api/v1/food-analyses"):
            photo_name = f"food-{uuid.uuid4().hex[:8]}.jpg"
            self._save_upload(raw_bytes, content_type, "photo", photo_name)
            kind = body.get("kind") or "bowl_after"
            eaten_percent = 75 if kind == "bowl_after" else None
            created_at = now_iso_utc()
            calm_index = 9 if (eaten_percent or 0) >= 50 else 7
            ai_comment = (
                "ИИ-анализ фото: миска после кормления, съедено ~75%. "
                "Состав: курица, рис, витамины E и D3; признаки переедания или тревожных рисков не выявлены."
            )

            new_meal = {
                "id": f"m-{uuid.uuid4().hex[:8]}",
                "started_at": created_at,
                "duration": 240,
                "calm_index": calm_index,
                "ai_summary": ai_comment,
            }
            MEALS_STORE.append(new_meal)
            save_meals(MEALS_STORE)

            self._send_json({
                "id": f"fa-{uuid.uuid4().hex[:8]}",
                "kind": kind,
                "eaten_percent": eaten_percent,
                "comment": ai_comment,
                "created_at": created_at,
            })
        else:
            self._send_json({
                "code": "NOT_FOUND",
                "message": "Not Found",
                "request_id": None,
            }, 404)

    def do_PUT(self):
        parsed = urlparse(self.path)
        path = parsed.path.rstrip("/")
        body = self._read_json_body()

        if path.endswith("/api/v1/pet"):
            self._send_json({
                "name": body.get("name") or "Барсик",
                "species": body.get("species") or "cat",
                "age_month": body.get("age_month"),
                "weight_kg": body.get("weight_kg"),
                "body_score": body.get("body_score"),
            })
        else:
            self._send_json({
                "code": "NOT_FOUND",
                "message": "Not Found",
                "request_id": None,
            }, 404)


def run():
    server_address = ("0.0.0.0", 8000)
    httpd = HTTPServer(server_address, MockApiHandler)
    print(f"CrunchAi Mock Server запущен на http://localhost:8000")
    print(f"Дневник сохраняется в: {STATE_FILE}")
    print(f"Аудиозаписи хранятся в: {AUDIO_DIR}")
    print("Для физического телефона через adb reverse: http://127.0.0.1:8000/api/v1/")
    httpd.serve_forever()


if __name__ == "__main__":
    run()