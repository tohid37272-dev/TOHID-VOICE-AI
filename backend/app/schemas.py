from pydantic import BaseModel, Field
from typing import List, Optional


class HealthResponse(BaseModel):
    status: str
    service: str = "TOHID VOICE AI Inference Server"
    version: str = "1.0.0"
    device: str
    models_ready: List[str]
    auth_required: bool


class LanguageInfo(BaseModel):
    code: str
    name: str
    native_name: str
    recommended_model: str


class ModelCapability(BaseModel):
    model_id: str
    display_name: str
    description: str
    supported_languages: List[str]
    supports_voice_cloning: bool
    supports_speed_control: bool
    supported_emotions: List[str] = Field(default_factory=list)
    supports_style_instructions: bool = False
    supported_formats: List[str] = Field(default_factory=lambda: ["wav"])
    license_name: str
    commercial_allowed: bool
    license_note: str
    is_available: bool
    status_reason: str


class VoiceProfileOut(BaseModel):
    id: str
    name: str
    language: str
    gender: str
    style: str
    model_id: str
    is_cloned: bool = False
    sample_available: bool = False
    reference_transcript: Optional[str] = None
    created_at: int


class TtsGenerateRequest(BaseModel):
    text: str = Field(..., min_length=1, max_length=1500)
    language: str = Field(..., pattern="^(bn|en)$")
    voice_id: str = Field(..., min_length=1, max_length=100)
    model_id: str = Field(..., min_length=1, max_length=64)
    speed: float = Field(default=1.0, ge=0.5, le=2.0)
    emotion: Optional[str] = Field(default=None, max_length=64)
    instructions: Optional[str] = Field(default=None, max_length=300)
    format: str = Field(default="wav", pattern="^(wav|mp3)$")


class TtsGenerateResponse(BaseModel):
    audio_id: str
    download_url: str
    format: str
    duration_ms: int
    sample_rate: int
    model_id: str
    voice_id: str


class VoiceCloneResponse(BaseModel):
    voice: VoiceProfileOut
    message: str


class DeleteResponse(BaseModel):
    deleted: bool
    id: str
    message: str
