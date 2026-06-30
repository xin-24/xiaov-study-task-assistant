"""Validate uploaded audio and normalize it to vivo ASR PCM bytes."""

import io
import wave

PCM_SAMPLE_RATE_HZ = 16_000
PCM_SAMPLE_WIDTH_BYTES = 2
PCM_CHANNELS = 1
MAX_AUDIO_SECONDS = 60
MAX_PCM_BYTES = (
    PCM_SAMPLE_RATE_HZ
    * PCM_SAMPLE_WIDTH_BYTES
    * PCM_CHANNELS
    * MAX_AUDIO_SECONDS
)

WAV_CONTENT_TYPES = frozenset(
    {
        "audio/wav",
        "audio/wave",
        "audio/x-wav",
        "audio/vnd.wave",
    }
)
PCM_CONTENT_TYPES = frozenset(
    {
        "audio/pcm",
        "audio/x-pcm",
        "audio/l16",
    }
)


class UnsupportedAudioTypeError(ValueError):
    """Raised when the upload isn't PCM or PCM WAV audio."""


class InvalidAudioError(ValueError):
    """Raised when audio bytes don't match the required format."""


class AudioTooLongError(ValueError):
    """Raised when one recognition request exceeds 60 seconds."""


def normalize_audio_to_pcm(audio_bytes: bytes, content_type: str) -> bytes:
    """Return 16 kHz / 16-bit / mono little-endian PCM bytes."""
    normalized_type = content_type.split(";", 1)[0].strip().lower()
    if normalized_type in WAV_CONTENT_TYPES:
        pcm_audio = _read_pcm_wav(audio_bytes)
    elif normalized_type in PCM_CONTENT_TYPES:
        pcm_audio = audio_bytes
    else:
        raise UnsupportedAudioTypeError("仅支持16kHz、16bit、单声道的PCM或WAV音频")
    _validate_pcm_length(pcm_audio)
    return pcm_audio


def _read_pcm_wav(audio_bytes: bytes) -> bytes:
    try:
        with wave.open(io.BytesIO(audio_bytes), "rb") as wav_file:
            _validate_wav_header(wav_file)
            pcm_audio = wav_file.readframes(wav_file.getnframes())
    except (EOFError, wave.Error) as error:
        raise InvalidAudioError("WAV文件损坏或格式无法解析") from error
    return pcm_audio


def _validate_wav_header(wav_file: wave.Wave_read) -> None:
    if wav_file.getcomptype() != "NONE":
        raise InvalidAudioError("WAV必须使用未压缩PCM编码")
    if wav_file.getframerate() != PCM_SAMPLE_RATE_HZ:
        raise InvalidAudioError("音频采样率必须为16kHz")
    if wav_file.getsampwidth() != PCM_SAMPLE_WIDTH_BYTES:
        raise InvalidAudioError("音频位深必须为16bit")
    if wav_file.getnchannels() != PCM_CHANNELS:
        raise InvalidAudioError("音频必须为单声道")


def _validate_pcm_length(pcm_audio: bytes) -> None:
    if not pcm_audio:
        raise InvalidAudioError("音频内容为空")
    if len(pcm_audio) % PCM_SAMPLE_WIDTH_BYTES != 0:
        raise InvalidAudioError("PCM音频字节数不完整")
    if len(pcm_audio) > MAX_PCM_BYTES:
        raise AudioTooLongError("单次语音识别时长不能超过60秒")
