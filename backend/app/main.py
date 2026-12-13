import hmac
import json
import os
import re
import time
import uuid
from pathlib import Path
from typing import Dict, List, Optional

from fastapi import Depends, FastAPI, File, Form, Header, HTTPException, Request, UploadFile, status
from fastapi.responses import FileResponse, JSONResponse
from pydantic_settings import BaseSettings

from .adapters import AdapterRegistry, detect_compute_device, ffmpeg_available
from .schemas import (
    DeleteResponse,
    HealthResponse,
    LanguageInfo,
    ModelCapability,
    TtsGenerateRequest,
    TtsGenerateResponse,
    VoiceCloneResponse,
    VoiceProfileOut,
)


class ServerSettings(BaseSettings):
    tohid_api_token: str = ""
    hf_token: str = ""
    host: str = "0.0.0.0"
    port: int = 8000
    inference_device: str = "auto"
    max_upload_mb: int = 15
    storage_dir: str = "./storage"
    preset_refs_dir: str = "./preset_refs"

    class Config:
        env_file = ".env"
        extra = "ignore"


ALLOWED_AUDIO_EXTENSIONS = {".wav", ".mp3", ".m4a", ".ogg", ".flac"}
SAFE_ID_PATTERN = re.compile(r"^[a-zA-Z0-9_\-]+$")


def create_app(custom_settings: Optional[ServerSettings] = None) -> FastAPI:
    settings = custom_settings or ServerSettings()
    storage_root = Path(settings.storage_dir).resolve()
    voices_dir = storage_root / "voices"
    audio_dir = storage_root / "audio"
    preset_refs_dir = Path(settings.preset_refs_dir).resolve()
    voices_db_file = storage_root / "voices.json"

    voices_dir.mkdir(parents=True, exist_ok=True)
    audio_dir.mkdir(parents=True, exist_ok=True)

    device = detect_compute_device(settings.inference_device)
    registry = AdapterRegistry(device=device)
    max_upload_bytes = settings.max_upload_mb * 1024 * 1024

    app = FastAPI(
        title="TOHID VOICE AI Inference Server",
        version="1.0.0",
        description="Pluggable FastAPI server for AI4Bharat IndicF5 (Bengali) and SWivid F5-TTS (English).",
    )

    def _preset_voices() -> List[VoiceProfileOut]:
        presets = [
            VoiceProfileOut(
                id="indicf5_bn_tariq",
                name="Tariq (তারেক)",
                language="bn",
                gender="Male",
                style="Warm Studio • IndicF5",
                model_id="indicf5",
                is_cloned=False,
                sample_available=(preset_refs_dir / "indicf5_bn_tariq.wav").exists(),
                reference_transcript="আসসালামু আলাইকুম, আমি তারেক। তোহিদ ভয়েস এআই স্টুডিওতে আপনাকে স্বাগতম।",
                created_at=1700000000000,
            ),
            VoiceProfileOut(
                id="indicf5_bn_ayesha",
                name="Ayesha (আয়েশা)",
                language="bn",
                gender="Female",
                style="Gentle Narration • IndicF5",
                model_id="indicf5",
                is_cloned=False,
                sample_available=(preset_refs_dir / "indicf5_bn_ayesha.wav").exists(),
                reference_transcript="আসসালামু আলাইকুম, আমি আয়েশা। আজকে আমরা সুন্দর একটি গল্প শুনব।",
                created_at=1700000000000,
            ),
            VoiceProfileOut(
                id="indicf5_bn_rafiq",
                name="Rafiq (রফিক)",
                language="bn",
                gender="Male",
                style="Crisp News • IndicF5",
                model_id="indicf5",
                is_cloned=False,
                sample_available=(preset_refs_dir / "indicf5_bn_rafiq.wav").exists(),
                reference_transcript="আসসালামু আলাইকুম, আজকের প্রধান সংবাদে আপনাদের সবাইকে স্বাগতম।",
                created_at=1700000000000,
            ),
            VoiceProfileOut(
                id="indicf5_bn_zainab",
                name="Zainab (যায়নাব)",
                language="bn",
                gender="Female",
                style="Calm Reminder • IndicF5",
                model_id="indicf5",
                is_cloned=False,
                sample_available=(preset_refs_dir / "indicf5_bn_zainab.wav").exists(),
                reference_transcript="বিসমিল্লাহির রাহমানির রাহিম। ধৈর্য ও কৃতজ্ঞতায় হৃদয়ে প্রশান্তি আসে।",
                created_at=1700000000000,
            ),
            VoiceProfileOut(
                id="indicf5_bn_yusuf",
                name="Yusuf (ইউসুফ)",
                language="bn",
                gender="Male",
                style="Deep Documentary • IndicF5",
                model_id="indicf5",
                is_cloned=False,
                sample_available=(preset_refs_dir / "indicf5_bn_yusuf.wav").exists(),
                reference_transcript="ইসলামের সোনালী ইতিহাস ও জ্ঞান-বিজ্ঞানের গল্প নিয়ে আজকের আয়োজন।",
                created_at=1700000000000,
            ),
            VoiceProfileOut(
                id="indicf5_bn_maryam",
                name="Maryam (মরিয়ম)",
                language="bn",
                gender="Female",
                style="Bright Conversational • IndicF5",
                model_id="indicf5",
                is_cloned=False,
                sample_available=(preset_refs_dir / "indicf5_bn_maryam.wav").exists(),
                reference_transcript="কেমন আছেন সবাই? চলুন আজ বাংলায় নতুন কিছু শেখা যাক।",
                created_at=1700000000000,
            ),
            VoiceProfileOut(
                id="f5_en_bilal",
                name="Bilal (Studio)",
                language="en",
                gender="Male",
                style="Warm Podcast • F5-TTS",
                model_id="f5-tts",
                is_cloned=False,
                sample_available=(preset_refs_dir / "f5_en_bilal.wav").exists(),
                reference_transcript="Assalamu Alaikum, welcome to Tohid Voice AI studio.",
                created_at=1700000000000,
            ),
            VoiceProfileOut(
                id="f5_en_amina",
                name="Amina (Calm)",
                language="en",
                gender="Female",
                style="Serene Reflection • F5-TTS",
                model_id="f5-tts",
                is_cloned=False,
                sample_available=(preset_refs_dir / "f5_en_amina.wav").exists(),
                reference_transcript="Peace be upon you. Let us begin with clarity and calm.",
                created_at=1700000000000,
            ),
            VoiceProfileOut(
                id="f5_en_omar",
                name="Omar (Deep)",
                language="en",
                gender="Male",
                style="Documentary Deep • F5-TTS",
                model_id="f5-tts",
                is_cloned=False,
                sample_available=(preset_refs_dir / "f5_en_omar.wav").exists(),
                reference_transcript="Precision acoustic synthesis powered by open-source voice models.",
                created_at=1700000000000,
            ),
            VoiceProfileOut(
                id="f5_en_hana",
                name="Hana (Crisp)",
                language="en",
                gender="Female",
                style="Clear Explainer • F5-TTS",
                model_id="f5-tts",
                is_cloned=False,
                sample_available=(preset_refs_dir / "f5_en_hana.wav").exists(),
                reference_transcript="Welcome! Today we explore natural bilingual speech synthesis.",
                created_at=1700000000000,
            ),
            VoiceProfileOut(
                id="f5_en_farhan",
                name="Farhan (Dynamic)",
                language="en",
                gender="Male",
                style="Youthful Narration • F5-TTS",
                model_id="f5-tts",
                is_cloned=False,
                sample_available=(preset_refs_dir / "f5_en_farhan.wav").exists(),
                reference_transcript="Hey everyone, welcome back to a brand new episode!",
                created_at=1700000000000,
            ),
            VoiceProfileOut(
                id="f5_en_aria",
                name="Aria (Natural)",
                language="en",
                gender="Female",
                style="Conversational • F5-TTS",
                model_id="f5-tts",
                is_cloned=False,
                sample_available=(preset_refs_dir / "f5_en_aria.wav").exists(),
                reference_transcript="Hello, welcome to Tohid Voice AI studio.",
                created_at=1700000000000,
            ),
        ]
        return presets

    def _load_cloned_voices() -> Dict[str, dict]:
        if not voices_db_file.exists():
            return {}
        try:
            return json.loads(voices_db_file.read_text(encoding="utf-8"))
        except Exception:
            return {}

    def _save_cloned_voices(data: Dict[str, dict]) -> None:
        voices_db_file.write_text(json.dumps(data, indent=2, ensure_ascii=False), encoding="utf-8")

    def require_auth(authorization: Optional[str] = Header(default=None)) -> None:
        expected = settings.tohid_api_token.strip()
        if not expected:
            return
        if not authorization or not authorization.startswith("Bearer "):
            raise HTTPException(
                status_code=status.HTTP_401_UNAUTHORIZED,
                detail="Missing Bearer authorization token.",
            )
        provided = authorization.removeprefix("Bearer ").strip()
        if not hmac.compare_digest(provided, expected):
            raise HTTPException(
                status_code=status.HTTP_401_UNAUTHORIZED,
                detail="Invalid API Bearer token.",
            )

    @app.middleware("http")
    async def limit_request_size(request: Request, call_next):
        content_length = request.headers.get("content-length")
        if content_length is not None:
            try:
                if int(content_length) > max_upload_bytes + 1024 * 1024:
                    return JSONResponse(
                        status_code=status.HTTP_413_REQUEST_ENTITY_TOO_LARGE,
                        content={"detail": f"Request exceeds {settings.max_upload_mb} MB limit."},
                    )
            except ValueError:
                pass
        return await call_next(request)

    @app.get("/api/v1/health", response_model=HealthResponse)
    def health():
        return HealthResponse(
            status="ok",
            device=device,
            models_ready=registry.ready_model_ids(),
            auth_required=bool(settings.tohid_api_token.strip()),
        )

    @app.get("/api/v1/languages", response_model=List[LanguageInfo], dependencies=[Depends(require_auth)])
    def list_languages():
        return [
            LanguageInfo(
                code="bn",
                name="Bengali",
                native_name="বাংলা",
                recommended_model="indicf5",
            ),
            LanguageInfo(
                code="en",
                name="English",
                native_name="English",
                recommended_model="f5-tts",
            ),
        ]

    @app.get("/api/v1/models", response_model=List[ModelCapability], dependencies=[Depends(require_auth)])
    def list_models():
        return registry.all_capabilities()

    @app.get("/api/v1/voices", response_model=List[VoiceProfileOut], dependencies=[Depends(require_auth)])
    def list_voices():
        cloned = [
            VoiceProfileOut(**{k: v for k, v in item.items() if k != "ref_file_path"})
            for item in _load_cloned_voices().values()
        ]
        return cloned + _preset_voices()

    @app.post("/api/v1/voices/clone", response_model=VoiceCloneResponse, status_code=status.HTTP_201_CREATED, dependencies=[Depends(require_auth)])
    async def clone_voice(
        audio_file: UploadFile = File(...),
        name: str = Form(..., min_length=1, max_length=80),
        language: str = Form(..., pattern="^(bn|en)$"),
        ref_text: str = Form(..., min_length=2, max_length=600),
        consent_confirmed: str = Form(...),
        gender: str = Form(default="Neutral"),
        style_notes: str = Form(default="Personal Clone"),
    ):
        if consent_confirmed.strip().lower() != "true":
            raise HTTPException(
                status_code=status.HTTP_403_FORBIDDEN,
                detail="Explicit voice ownership & speaker consent confirmation is required.",
            )

        filename = audio_file.filename or "reference.wav"
        ext = Path(filename).suffix.lower()
        if ext not in ALLOWED_AUDIO_EXTENSIONS:
            raise HTTPException(
                status_code=status.HTTP_422_UNPROCESSABLE_ENTITY,
                detail=f"Unsupported audio format '{ext}'. Allowed: {', '.join(sorted(ALLOWED_AUDIO_EXTENSIONS))}.",
            )

        raw_bytes = await audio_file.read()
        if len(raw_bytes) == 0:
            raise HTTPException(
                status_code=status.HTTP_422_UNPROCESSABLE_ENTITY,
                detail="Uploaded audio file is empty.",
            )
        if len(raw_bytes) > max_upload_bytes:
            raise HTTPException(
                status_code=status.HTTP_413_REQUEST_ENTITY_TOO_LARGE,
                detail=f"Audio file exceeds {settings.max_upload_mb} MB maximum size.",
            )

        voice_id = f"clone_{language}_{uuid.uuid4().hex[:10]}"
        raw_path = voices_dir / f"{voice_id}_raw{ext}"
        wav_path = voices_dir / f"{voice_id}.wav"
        raw_path.write_bytes(raw_bytes)

        # Normalize to WAV if uploaded as MP3/M4A/OGG/FLAC using pydub + ffmpeg
        if ext == ".wav":
            raw_path.rename(wav_path)
        else:
            if not ffmpeg_available():
                raw_path.unlink(missing_ok=True)
                raise HTTPException(
                    status_code=status.HTTP_422_UNPROCESSABLE_ENTITY,
                    detail="Server requires ffmpeg to transcode non-WAV uploads. Upload a 16kHz/24kHz .wav file or install ffmpeg.",
                )
            from pydub import AudioSegment

            segment = AudioSegment.from_file(str(raw_path))
            segment.set_channels(1).set_frame_rate(24000).export(str(wav_path), format="wav")
            raw_path.unlink(missing_ok=True)

        model_id = "indicf5" if language == "bn" else "f5-tts"
        created_ms = int(time.time() * 1000)
        voice_record = VoiceProfileOut(
            id=voice_id,
            name=name.strip(),
            language=language,
            gender=gender.strip() or "Neutral",
            style=style_notes.strip() or "Personal Clone",
            model_id=model_id,
            is_cloned=True,
            sample_available=True,
            reference_transcript=ref_text.strip(),
            created_at=created_ms,
        )

        db = _load_cloned_voices()
        db[voice_id] = {**voice_record.model_dump(), "ref_file_path": str(wav_path)}
        _save_cloned_voices(db)

        return VoiceCloneResponse(
            voice=voice_record,
            message="Voice reference verified and saved for zero-shot synthesis.",
        )

    @app.delete("/api/v1/voices/{voice_id}", response_model=DeleteResponse, dependencies=[Depends(require_auth)])
    def delete_voice(voice_id: str):
        if not SAFE_ID_PATTERN.match(voice_id):
            raise HTTPException(status_code=status.HTTP_422_UNPROCESSABLE_ENTITY, detail="Invalid voice_id.")

        db = _load_cloned_voices()
        if voice_id not in db:
            raise HTTPException(
                status_code=status.HTTP_404_NOT_FOUND,
                detail="Cloned voice profile not found (built-in presets cannot be deleted).",
            )

        entry = db.pop(voice_id)
        _save_cloned_voices(db)
        ref_path = entry.get("ref_file_path")
        if ref_path:
            Path(ref_path).unlink(missing_ok=True)

        return DeleteResponse(deleted=True, id=voice_id, message="Voice profile and reference audio deleted.")

    @app.post("/api/v1/tts/generate", response_model=TtsGenerateResponse, dependencies=[Depends(require_auth)])
    def generate_tts(req: TtsGenerateRequest):
        adapter = registry.get(req.model_id)
        if adapter is None:
            raise HTTPException(
                status_code=status.HTTP_422_UNPROCESSABLE_ENTITY,
                detail=f"Unknown model_id '{req.model_id}'. Supported: indicf5, f5-tts.",
            )

        cap = adapter.capability()
        if req.language not in cap.supported_languages:
            raise HTTPException(
                status_code=status.HTTP_422_UNPROCESSABLE_ENTITY,
                detail=f"Model '{req.model_id}' does not support language '{req.language}'.",
            )

        ready, reason = adapter.is_ready()
        if not ready:
            raise HTTPException(
                status_code=status.HTTP_501_NOT_IMPLEMENTED,
                detail=reason,
            )

        # Resolve reference audio & transcript for the chosen voice
        cloned_db = _load_cloned_voices()
        ref_audio_path: Optional[Path] = None
        ref_text: Optional[str] = None

        if req.voice_id in cloned_db:
            entry = cloned_db[req.voice_id]
            ref_audio_path = Path(entry["ref_file_path"])
            ref_text = entry.get("reference_transcript")
        else:
            preset = next((v for v in _preset_voices() if v.id == req.voice_id), None)
            if preset is None:
                raise HTTPException(status_code=status.HTTP_404_NOT_FOUND, detail=f"Voice '{req.voice_id}' not found.")
            candidate = preset_refs_dir / f"{preset.id}.wav"
            if candidate.exists():
                ref_audio_path = candidate
                ref_text = preset.reference_transcript

        audio_id = uuid.uuid4().hex[:16]
        wav_out = audio_dir / f"{audio_id}.wav"
        try:
            duration_ms, sample_rate = adapter.synthesize_wav(
                text=req.text,
                ref_audio_path=ref_audio_path,
                ref_text=ref_text,
                output_wav_path=wav_out,
                speed=req.speed,
            )
        except RuntimeError as exc:
            raise HTTPException(status_code=status.HTTP_501_NOT_IMPLEMENTED, detail=str(exc))

        final_format = req.format.lower()
        if final_format == "mp3":
            if not ffmpeg_available():
                raise HTTPException(
                    status_code=status.HTTP_501_NOT_IMPLEMENTED,
                    detail="MP3 conversion requires ffmpeg on the server. Request format='wav' or install ffmpeg.",
                )
            from pydub import AudioSegment

            mp3_out = audio_dir / f"{audio_id}.mp3"
            AudioSegment.from_wav(str(wav_out)).export(str(mp3_out), format="mp3", bitrate="192k")
            wav_out.unlink(missing_ok=True)

        return TtsGenerateResponse(
            audio_id=audio_id,
            download_url=f"/api/v1/audio/{audio_id}",
            format=final_format,
            duration_ms=duration_ms,
            sample_rate=sample_rate,
            model_id=req.model_id,
            voice_id=req.voice_id,
        )

    @app.get("/api/v1/audio/{audio_id}", dependencies=[Depends(require_auth)])
    def download_audio(audio_id: str):
        if not SAFE_ID_PATTERN.match(audio_id):
            raise HTTPException(status_code=status.HTTP_422_UNPROCESSABLE_ENTITY, detail="Invalid audio_id.")
        wav_file = audio_dir / f"{audio_id}.wav"
        mp3_file = audio_dir / f"{audio_id}.mp3"
        if wav_file.exists():
            return FileResponse(path=str(wav_file), media_type="audio/wav", filename=f"{audio_id}.wav")
        if mp3_file.exists():
            return FileResponse(path=str(mp3_file), media_type="audio/mpeg", filename=f"{audio_id}.mp3")
        raise HTTPException(status_code=status.HTTP_404_NOT_FOUND, detail="Generated audio file not found.")

    @app.get("/api/v1/voices/{voice_id}/sample", dependencies=[Depends(require_auth)])
    def download_voice_sample(voice_id: str):
        if not SAFE_ID_PATTERN.match(voice_id):
            raise HTTPException(status_code=status.HTTP_422_UNPROCESSABLE_ENTITY, detail="Invalid voice_id.")
        cloned_db = _load_cloned_voices()
        if voice_id in cloned_db:
            path = Path(cloned_db[voice_id]["ref_file_path"])
            if path.exists():
                return FileResponse(path=str(path), media_type="audio/wav", filename=path.name)
        preset_path = preset_refs_dir / f"{voice_id}.wav"
        if preset_path.exists():
            return FileResponse(path=str(preset_path), media_type="audio/wav", filename=preset_path.name)
        raise HTTPException(
            status_code=status.HTTP_404_NOT_FOUND,
            detail="Reference sample audio not found for this voice on the server.",
        )

    return app


app = create_app()
