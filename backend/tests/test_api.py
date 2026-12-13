from pathlib import Path
from fastapi.testclient import TestClient

from app.main import ServerSettings, create_app


def _make_client(tmp_path: Path, token: str = "test-secret") -> TestClient:
    settings = ServerSettings(
        tohid_api_token=token,
        storage_dir=str(tmp_path / "storage"),
        preset_refs_dir=str(tmp_path / "presets"),
        max_upload_mb=1,
    )
    app = create_app(settings)
    return TestClient(app)


def test_health_no_auth_required(tmp_path: Path):
    client = _make_client(tmp_path)
    res = client.get("/api/v1/health")
    assert res.status_code == 200
    body = res.json()
    assert body["status"] == "ok"
    assert body["auth_required"] is True


def test_protected_endpoint_requires_bearer_token(tmp_path: Path):
    client = _make_client(tmp_path, token="secret-123")
    res = client.get("/api/v1/models")
    assert res.status_code == 401

    res_ok = client.get(
        "/api/v1/models",
        headers={"Authorization": "Bearer secret-123"},
    )
    assert res_ok.status_code == 200
    models = res_ok.json()
    assert {m["model_id"] for m in models} == {"indicf5", "f5-tts"}


def test_clone_requires_consent_and_valid_extension(tmp_path: Path):
    client = _make_client(tmp_path, token="secret-123")
    headers = {"Authorization": "Bearer secret-123"}

    # Missing consent -> 403
    res_no_consent = client.post(
        "/api/v1/voices/clone",
        headers=headers,
        files={"audio_file": ("voice.wav", b"RIFF0000WAVEfmt ", "audio/wav")},
        data={
            "name": "Test Voice",
            "language": "bn",
            "ref_text": "আমার নাম তোহিদ",
            "consent_confirmed": "false",
        },
    )
    assert res_no_consent.status_code == 403

    # Unsupported extension -> 422
    res_bad_ext = client.post(
        "/api/v1/voices/clone",
        headers=headers,
        files={"audio_file": ("voice.exe", b"MZ", "application/octet-stream")},
        data={
            "name": "Test Voice",
            "language": "bn",
            "ref_text": "আমার নাম তোহিদ",
            "consent_confirmed": "true",
        },
    )
    assert res_bad_ext.status_code == 422


def test_clone_and_delete_roundtrip(tmp_path: Path):
    client = _make_client(tmp_path, token="secret-123")
    headers = {"Authorization": "Bearer secret-123"}

    fake_wav = b"RIFF\x24\x00\x00\x00WAVEfmt " + b"\x00" * 32
    res_create = client.post(
        "/api/v1/voices/clone",
        headers=headers,
        files={"audio_file": ("sample.wav", fake_wav, "audio/wav")},
        data={
            "name": "Tohid BN",
            "language": "bn",
            "ref_text": "তোহিদ ভয়েস এআই স্টুডিও",
            "consent_confirmed": "true",
            "gender": "Male",
            "style_notes": "Studio",
        },
    )
    assert res_create.status_code == 201
    voice_id = res_create.json()["voice"]["id"]

    res_del = client.delete(f"/api/v1/voices/{voice_id}", headers=headers)
    assert res_del.status_code == 200
    assert res_del.json()["deleted"] is True


def test_tts_returns_honest_501_when_model_weights_unavailable(tmp_path: Path):
    client = _make_client(tmp_path, token="secret-123")
    headers = {"Authorization": "Bearer secret-123"}

    res = client.post(
        "/api/v1/tts/generate",
        headers=headers,
        json={
            "text": "আসসালামু আলাইকুম",
            "language": "bn",
            "voice_id": "indicf5_bn_tariq",
            "model_id": "indicf5",
            "speed": 1.0,
            "format": "wav",
        },
    )
    assert res.status_code == 501
