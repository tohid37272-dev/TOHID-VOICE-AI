from abc import ABC, abstractmethod
from pathlib import Path
import importlib.util
import shutil
from typing import List, Optional, Tuple

from .schemas import ModelCapability


def detect_compute_device(preferred: str = "auto") -> str:
    if preferred != "auto":
        return preferred
    try:
        import torch

        if torch.cuda.is_available():
            return "cuda"
        if hasattr(torch.backends, "mps") and torch.backends.mps.is_available():
            return "mps"
    except ImportError:
        pass
    return "cpu"


def ffmpeg_available() -> bool:
    return shutil.which("ffmpeg") is not None


class BaseTtsAdapter(ABC):
    model_id: str

    @abstractmethod
    def capability(self) -> ModelCapability:
        raise NotImplementedError

    @abstractmethod
    def is_ready(self) -> Tuple[bool, str]:
        raise NotImplementedError

    @abstractmethod
    def synthesize_wav(
        self,
        text: str,
        ref_audio_path: Optional[Path],
        ref_text: Optional[str],
        output_wav_path: Path,
        speed: float = 1.0,
    ) -> Tuple[int, int]:
        """Returns (duration_ms, sample_rate). Must raise RuntimeError if unsupported/unavailable."""
        raise NotImplementedError


class IndicF5Adapter(BaseTtsAdapter):
    """
    Adapter for AI4Bharat IndicF5 (Bengali & 10 other Indian languages).
    License: MIT License (Hugging Face gated model terms apply).
    """

    model_id = "indicf5"

    def __init__(self, device: str):
        self.device = device
        self._model = None

    def _package_installed(self) -> bool:
        return (
            importlib.util.find_spec("transformers") is not None
            and importlib.util.find_spec("torch") is not None
        )

    def is_ready(self) -> Tuple[bool, str]:
        if not self._package_installed():
            return (
                False,
                "IndicF5 dependencies (torch, transformers, git+https://github.com/ai4bharat/IndicF5.git) are not installed.",
            )
        return True, f"IndicF5 adapter ready on {self.device}"

    def capability(self) -> ModelCapability:
        ready, reason = self.is_ready()
        formats = ["wav", "mp3"] if ffmpeg_available() else ["wav"]
        return ModelCapability(
            model_id=self.model_id,
            display_name="AI4Bharat IndicF5",
            description="Open-source zero-shot TTS for Bengali and 10 other Indian languages.",
            supported_languages=["bn"],
            supports_voice_cloning=True,
            supports_speed_control=True,
            supported_emotions=[],
            supports_style_instructions=False,
            supported_formats=formats,
            license_name="MIT License (Gated HuggingFace Terms)",
            commercial_allowed=True,
            license_note="Accept terms on huggingface.co/ai4bharat/IndicF5 and set HF_TOKEN before downloading weights.",
            is_available=ready,
            status_reason=reason,
        )

    def _ensure_loaded(self):
        if self._model is not None:
            return self._model
        ready, reason = self.is_ready()
        if not ready:
            raise RuntimeError(reason)
        from transformers import AutoModel

        self._model = AutoModel.from_pretrained(
            "ai4bharat/IndicF5",
            trust_remote_code=True,
        ).to(self.device)
        return self._model

    def synthesize_wav(
        self,
        text: str,
        ref_audio_path: Optional[Path],
        ref_text: Optional[str],
        output_wav_path: Path,
        speed: float = 1.0,
    ) -> Tuple[int, int]:
        if ref_audio_path is None or not ref_audio_path.exists():
            raise RuntimeError(
                "IndicF5 requires a valid reference audio prompt (.wav) for the selected voice. "
                "Upload a reference audio via /api/v1/voices/clone or add preset WAVs to PRESET_REFS_DIR."
            )
        if not ref_text:
            raise RuntimeError("IndicF5 requires ref_text matching the reference audio clip.")

        import numpy as np
        import soundfile as sf

        model = self._ensure_loaded()
        audio = model(
            text,
            ref_audio_path=str(ref_audio_path),
            ref_text=ref_text,
        )
        sample_rate = 24000
        if getattr(audio, "dtype", None) == np.int16:
            audio = audio.astype(np.float32) / 32768.0
        output_wav_path.parent.mkdir(parents=True, exist_ok=True)
        sf.write(str(output_wav_path), audio, sample_rate)
        duration_ms = int((len(audio) / sample_rate) * 1000)
        return duration_ms, sample_rate


class F5TtsAdapter(BaseTtsAdapter):
    """
    Adapter for SWivid F5-TTS (English zero-shot flow-matching TTS).
    Code License: MIT.
    Official Pretrained Weights License: CC-BY-NC-4.0 (Non-Commercial ONLY).
    """

    model_id = "f5-tts"

    def __init__(self, device: str):
        self.device = device
        self._engine = None

    def _package_installed(self) -> bool:
        return importlib.util.find_spec("f5_tts") is not None

    def is_ready(self) -> Tuple[bool, str]:
        if not self._package_installed():
            return (
                False,
                "f5-tts package is not installed. Run `pip install f5-tts` on your Python inference host.",
            )
        return True, f"F5-TTS adapter ready on {self.device}"

    def capability(self) -> ModelCapability:
        ready, reason = self.is_ready()
        formats = ["wav", "mp3"] if ffmpeg_available() else ["wav"]
        return ModelCapability(
            model_id=self.model_id,
            display_name="F5-TTS (SWivid)",
            description="Flow-matching DiT English TTS with zero-shot voice cloning.",
            supported_languages=["en"],
            supports_voice_cloning=True,
            supports_speed_control=True,
            supported_emotions=[],
            supports_style_instructions=False,
            supported_formats=formats,
            license_name="Code: MIT | Pretrained Weights: CC-BY-NC-4.0",
            commercial_allowed=False,
            license_note="Official SWivid checkpoints are CC-BY-NC-4.0 (non-commercial). Train from scratch or swap Kokoro (Apache 2.0) for commercial use.",
            is_available=ready,
            status_reason=reason,
        )

    def _ensure_loaded(self):
        if self._engine is not None:
            return self._engine
        ready, reason = self.is_ready()
        if not ready:
            raise RuntimeError(reason)
        from f5_tts.api import F5TTS

        self._engine = F5TTS(device=self.device)
        return self._engine

    def synthesize_wav(
        self,
        text: str,
        ref_audio_path: Optional[Path],
        ref_text: Optional[str],
        output_wav_path: Path,
        speed: float = 1.0,
    ) -> Tuple[int, int]:
        if ref_audio_path is None or not ref_audio_path.exists():
            raise RuntimeError(
                "F5-TTS requires a valid reference audio prompt (.wav) for the selected voice. "
                "Upload a reference audio via /api/v1/voices/clone or place preset WAVs in PRESET_REFS_DIR."
            )
        import soundfile as sf

        engine = self._ensure_loaded()
        output_wav_path.parent.mkdir(parents=True, exist_ok=True)
        wav, sr, _ = engine.infer(
            ref_file=str(ref_audio_path),
            ref_text=ref_text or "",
            gen_text=text,
            speed=speed,
            file_wave=str(output_wav_path),
        )
        info = sf.info(str(output_wav_path))
        duration_ms = int(info.duration * 1000)
        return duration_ms, int(sr or info.samplerate)


class AdapterRegistry:
    def __init__(self, device: str):
        self.adapters = {
            "indicf5": IndicF5Adapter(device),
            "f5-tts": F5TtsAdapter(device),
        }

    def get(self, model_id: str) -> Optional[BaseTtsAdapter]:
        return self.adapters.get(model_id.lower())

    def all_capabilities(self) -> List[ModelCapability]:
        return [adapter.capability() for adapter in self.adapters.values()]

    def ready_model_ids(self) -> List[str]:
        return [mid for mid, ad in self.adapters.items() if ad.is_ready()[0]]
