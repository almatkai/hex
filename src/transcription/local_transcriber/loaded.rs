//! The loaded speech model on Linux and Windows, whichever engine runs it:
//! what macOS's `transcription::Transcriber` is there.

use std::sync::atomic::AtomicBool;

use color_eyre::eyre::Result;

use super::{GgufTranscriber, TimedSpan, check_canceled, device};
use crate::app_settings::TranscriptionDevice;
use crate::transcription::models::{
    ModelRuntime, TranscriptionModelId, TranscriptionSelection, validate,
};
use crate::transcription::{gpu_health, requires_closing_mark, trailing_silence_samples};

/// The loaded speech model on Linux and Windows.
pub enum LocalTranscriber {
    Gguf(Box<GgufTranscriber>),
    /// TinyASR, always on the CPU (Labs).
    TinyAsr(Box<TinyTranscriber>),
}

/// A TinyASR model with what `hex status` and Settings say about it.
pub struct TinyTranscriber {
    model: crate::tiny_asr::Loaded,
    /// Settings › Speech engine when it loaded, so a model swap knows this
    /// load answers that setting. The model itself stays on the CPU.
    preference: TranscriptionDevice,
    backend: crate::transcription::SpeechBackend,
}

impl LocalTranscriber {
    /// Loads `selection`, a GGUF model where Settings › Speech engine says
    /// ([`GgufTranscriber::load_cancellable`]) and TinyASR on the CPU.
    pub fn load(selection: &TranscriptionSelection) -> Result<Self> {
        Self::load_cancellable(selection, &AtomicBool::new(false))
    }

    pub(crate) fn load_cancellable(
        selection: &TranscriptionSelection,
        canceled: &AtomicBool,
    ) -> Result<Self> {
        check_canceled(canceled)?;
        if !matches!(validate(selection)?.runtime, ModelRuntime::TinyAsr(_)) {
            return GgufTranscriber::load_cancellable(selection, canceled)
                .map(Box::new)
                .map(Self::Gguf);
        }
        let preference = device();
        let model = crate::tiny_asr::Loaded::load_selection(selection)?;
        // It is on the CPU by design, not because a GPU failed.
        gpu_health::set_auto_on_cpu(false);
        Ok(Self::TinyAsr(Box::new(TinyTranscriber {
            model,
            preference,
            backend: crate::transcription::SpeechBackend {
                kind: "cpu".into(),
                device: "TinyASR".into(),
                crash_fallback: false,
            },
        })))
    }

    pub(crate) fn stream_options(&self) -> Option<&transcribe_cpp::StreamOptions> {
        match self {
            Self::Gguf(model) => model.stream_options(),
            Self::TinyAsr(_) => None,
        }
    }

    /// Whether this model's family can stream on some device.
    pub(crate) fn supports_streaming(&self) -> bool {
        match self {
            Self::Gguf(model) => model.supports_streaming(),
            Self::TinyAsr(_) => false,
        }
    }

    /// Re-probes the live stream when Labs › Faster live text or an env
    /// override changed, so the next capture streams with it.
    pub(crate) fn refresh_stream(&mut self) {
        if let Self::Gguf(model) = self {
            model.refresh_stream();
        }
    }

    /// Silence a live stream of this model hears before it finalizes, the
    /// same trailing silence its whole-clip runs get.
    pub(crate) fn stream_trailing_silence(&self) -> usize {
        trailing_silence_samples(Some(self.model_id()))
    }

    /// Whether a live stream of this model must end its text with closing
    /// sentence punctuation before it is trusted, as Unified English's does
    /// (issue 1933).
    pub(crate) fn stream_requires_closing_mark(&self) -> bool {
        requires_closing_mark(Some(self.model_id()))
    }

    /// Whether this model streams with Parakeet's buffered chunk menus, whose
    /// first-word timestamp lags its audio.
    pub(crate) fn streams_buffered_parakeet(&mut self) -> bool {
        match self {
            Self::Gguf(model) => model.streams_buffered_parakeet(),
            Self::TinyAsr(_) => false,
        }
    }

    /// Settings › Speech engine as this model was loaded for it.
    pub(super) fn preference(&self) -> TranscriptionDevice {
        match self {
            Self::Gguf(model) => model.preference,
            Self::TinyAsr(tiny) => tiny.preference,
        }
    }

    fn selection(&self) -> &TranscriptionSelection {
        match self {
            Self::Gguf(model) => &model.selection,
            Self::TinyAsr(tiny) => tiny.model.selection(),
        }
    }

    /// The model this transcriber was loaded for.
    pub(crate) fn model_id(&self) -> TranscriptionModelId {
        self.selection().model
    }

    pub(crate) fn with_stream<R>(
        &mut self,
        stream_options: &transcribe_cpp::StreamOptions,
        cancel: &transcribe_cpp::CancelToken,
        drive: impl FnOnce(&mut transcribe_cpp::Stream<'_>) -> R,
    ) -> transcribe_cpp::Result<R> {
        match self {
            Self::Gguf(model) => model.with_stream(stream_options, cancel, drive),
            Self::TinyAsr(_) => Err(transcribe_cpp::Error::NotImplemented(
                "TinyASR transcribes whole clips here".into(),
            )),
        }
    }

    /// The selection this model was loaded for, so the transcription engine
    /// can say which model it holds.
    pub(crate) fn gguf_selection(&self) -> Option<&TranscriptionSelection> {
        Some(self.selection())
    }

    pub(crate) fn matches_selection(&self, selection: &TranscriptionSelection) -> bool {
        self.selection() == selection
    }

    /// The out-of-memory fallback this model took, for the dictation engine
    /// to publish in Settings (#1984). `None` on a GPU.
    pub(crate) fn out_of_memory(&self) -> Option<&gpu_health::Failure> {
        match self {
            Self::Gguf(model) => model.out_of_memory.as_ref(),
            Self::TinyAsr(_) => None,
        }
    }

    /// Brings an idle GGUF model's weights back before audio arrives
    /// ([`GgufTranscriber::prewarm`]); TinyASR has nothing to warm.
    pub(crate) fn prewarm(&mut self) -> Result<()> {
        match self {
            Self::Gguf(model) => model.prewarm(),
            Self::TinyAsr(_) => Ok(()),
        }
    }

    /// Transcribes a complete 16 kHz clip, padded as its backend needs.
    pub(crate) fn transcribe_clip(&mut self, samples: Vec<f32>) -> Result<String> {
        match self {
            Self::Gguf(model) => model.transcribe_clip(samples),
            Self::TinyAsr(tiny) => tiny.model.transcribe(&samples).map(|heard| heard.text),
        }
    }

    /// [`Self::transcribe_clip`] with the model's own segment and word times.
    pub(crate) fn transcribe_timed(
        &mut self,
        samples: Vec<f32>,
    ) -> Result<crate::transcription::transcript::Transcript> {
        match self {
            Self::Gguf(model) => model.transcribe_timed(samples),
            Self::TinyAsr(tiny) => tiny.model.transcribe(&samples),
        }
    }

    /// The finest native timings this model gives, as a timed request needs
    /// them. Never the level a caller asked for.
    pub(crate) fn timestamps(&self) -> crate::transcription::transcript::TimestampLevel {
        match self {
            Self::Gguf(model) => model.timestamps(),
            Self::TinyAsr(_) => crate::transcription::transcript::TimestampLevel::Word,
        }
    }

    pub fn device_label(&self) -> &str {
        match self {
            Self::Gguf(model) => &model.device_label,
            Self::TinyAsr(_) => "TinyASR (cpu)",
        }
    }

    /// Where this model runs, for `hex status` and Settings.
    pub(crate) fn backend(&self) -> &crate::transcription::SpeechBackend {
        match self {
            Self::Gguf(model) => &model.backend,
            Self::TinyAsr(tiny) => &tiny.backend,
        }
    }

    /// Text and word times (ms from the clip's start) for a capture. A model
    /// without word times gives its segments instead.
    pub fn transcribe_words(&mut self, samples: &[f32]) -> Result<(String, Vec<TimedSpan>)> {
        let transcript = match self {
            Self::Gguf(model) => model.timed(samples)?,
            Self::TinyAsr(tiny) => tiny.model.transcribe(samples)?,
        };
        let spans = if transcript.words.is_empty() {
            transcript.segments
        } else {
            transcript.words
        };
        let words = spans
            .into_iter()
            .map(|word| (word.start_ms, word.end_ms, word.text))
            .collect();
        Ok((transcript.text, words))
    }

    /// One meeting chunk with segment and word timings, padded as dictation
    /// pads a clip.
    pub(crate) fn transcribe_segments(
        &mut self,
        samples: Vec<f32>,
    ) -> Result<crate::transcription::transcript::Transcript> {
        match self {
            Self::Gguf(model) => model.transcribe_segments(samples),
            Self::TinyAsr(tiny) => tiny.model.transcribe(&samples),
        }
    }

    /// [`Self::transcribe_segments`] in `language` for this run only, on the
    /// weights already loaded (Labs › Transcribe meetings again).
    pub(crate) fn transcribe_segments_in(
        &mut self,
        samples: Vec<f32>,
        language: &str,
    ) -> Result<crate::transcription::transcript::Transcript> {
        match self {
            Self::Gguf(model) => model.transcribe_segments_in(samples, language),
            Self::TinyAsr(tiny) => tiny.model.transcribe_in(&samples, language),
        }
    }

    pub fn transcribe(&mut self, samples: &[f32]) -> Result<String> {
        self.transcribe_with_language(samples)
            .map(|heard| heard.text)
    }

    /// [`Self::transcribe`] with the language the model reported hearing;
    /// TinyASR reports none.
    pub fn transcribe_with_language(
        &mut self,
        samples: &[f32],
    ) -> Result<crate::transcription::Heard> {
        match self {
            Self::Gguf(model) => model.transcribe_with_language(samples),
            Self::TinyAsr(tiny) => tiny
                .model
                .transcribe(samples)
                .map(|heard| heard.text.into()),
        }
    }
}
