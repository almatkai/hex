//! The catalog's model definitions and the handle readers hold.
//!
//! A catalog entry is a compile-time ModelDefinition in MODELS; an imported
//! or found GGUF gets an owned definition built from its manifest
//! (custom_models). ModelRef carries either, so a reader that took a snapshot
//! keeps it valid after the import is renamed or removed, and the definition
//! drops once the last reader does.

use std::borrow::Cow;
use std::ops::Deref;
use std::sync::Arc;

use super::artifacts::{
    COHERE_2_ARTIFACT, COHERE_2_NANO_ARTIFACT, COHERE_ARTIFACT, COHERE_LANGUAGES,
    FLUID_SPEECH_PRO_ARTIFACT, GIGAAM_DEV_10K_ARTIFACT, GIGAAM_DEV_ARTIFACT,
    GIGAAM_KK_RU_MIX_ARTIFACT, GIGAAM_MULTILINGUAL_ARTIFACT, GIGAAM_MULTILINGUAL_MLX_ARTIFACT,
    GIGAAM_MULTILINGUAL_V2_ARTIFACT, GIGAAM_MULTILINGUAL_V2_LANGUAGES,
    GIGAAM_MULTILINGUAL_V2_RUEN_ARTIFACT, GIGAAM_V3_E2E_RNNT_ARTIFACT, GIGAAM_V4_ARTIFACT,
    GRANITE_SPEECH_5_ARTIFACT, GRANITE_SPEECH_5_LANGUAGES, IVRIT_WHISPER_ARTIFACT,
    K5_KAZAKH_RUSSIAN_ARTIFACT, KB_WHISPER_MEDIUM_ARTIFACT, NB_WHISPER_MEDIUM_ARTIFACT,
    NEMOTRON_3_5_ASR_ARTIFACT, NEMOTRON_3_5_LANGUAGES, NEMOTRON_3_5_LOCALES,
    NEMOTRON_UNIFIED_ARTIFACT, ORUKEET_ARTIFACT, PARAKEET_ULTRA_ARTIFACT,
    PARAKEET_UNIFIED_ENGLISH_ARTIFACT, PARAKEET_V2_ARTIFACT, PARAKEET_V3_ARTIFACT,
    PARAKEET_V3_LANGUAGES, QAZAQ_WHISPER_ARTIFACT, QWEN_1_7B_ARTIFACT, QWEN_ARTIFACT,
    QWEN_LANGUAGES, QWENCLEO_ARTIFACT, TINYASR_KAZAKH_ARTIFACT, TINYASR_RUSSIAN_ARTIFACT,
    UNDERDOG_BARK_3_CLEAN_ARTIFACT, UNDERDOG_BARK_3_PRO_ARTIFACT, WHISPER_ARTIFACT,
    WHISPER_RU_CODESWITCH_ARTIFACT, WHISPER_TULPAR_ARTIFACT,
};
use super::languages::LANGUAGES;
use super::models::{MlxArtifact, TranscriptionModelId};

/// Whether a family that takes a language hint runs a language-agnostic
/// `auto` mode when it gets none, though its runtime reports no detection:
/// GigaAM Multilingual's language table keeps a learned `auto` row (slot 0)
/// ahead of its codes, and a run with no hint conditions on it. The model
/// does not report which language it heard.
pub(crate) fn has_auto_slot(architecture: &str) -> bool {
    architecture == "gigaam"
}

/// A model definition: the catalog's, or one built from an import's manifest.
///
/// Catalog entries keep every string 'static. An import owns the strings its
/// manifest supplies (its name, the file it uses, its digest, and its
/// variant), so a rename or an in-place change builds a new definition and
/// the old one drops with its last reader.
#[derive(Clone)]
pub struct ModelDefinition {
    pub id: TranscriptionModelId,
    pub name: Cow<'static, str>,
    pub realtime: &'static str,
    /// Word error rate on the model's own benchmark, in percent;
    /// `None` when the system manages the model and publishes none.
    pub word_error_rate: Option<f64>,
    /// The pinned artifact advertises streaming, so dictation can transcribe
    /// while the shortcut is held. It still streams only on a GPU device and
    /// after its load probe succeeds; otherwise it transcribes the whole clip.
    pub streams: bool,
    pub runtime: ModelRuntime,
    pub languages: Cow<'static, [&'static str]>,
    pub accepts_language_hint: bool,
    pub supports_language_detection: bool,
}

/// One model definition, borrowed from the catalog or shared with imports.
///
/// Readers hold this rather than a &'static ModelDefinition: a rename,
/// remove, or in-place change replaces the registry's Arc, and the old
/// definition stays valid for whoever still holds it, then is freed.
#[derive(Clone)]
pub enum ModelRef {
    Static(&'static ModelDefinition),
    Custom(Arc<ModelDefinition>),
}

impl Deref for ModelRef {
    type Target = ModelDefinition;

    fn deref(&self) -> &ModelDefinition {
        match self {
            Self::Static(definition) => definition,
            Self::Custom(definition) => definition,
        }
    }
}

/// How Labs › Only my languages limits Auto on a model, decided from its
/// definition so Settings needn't load it.
#[derive(Clone, Copy, Debug, Eq, PartialEq)]
pub enum AutoLanguages {
    /// Auto can't be limited: the model has no Auto, or transcribe.cpp
    /// ignores the list for its family.
    None,
    /// The model guesses the language, then transcribes in it: the guess
    /// picks only among the chosen languages, and the model reports it.
    Pick,
    /// The model takes no language: the engine keeps out writing systems
    /// none of the chosen languages use, and reports no language.
    Script,
}

/// How a model's transcription takes the vocabulary.
#[derive(Clone, Copy, Debug, Eq, PartialEq)]
pub enum VocabularyUse {
    /// Parakeet's transducer heads bias their decode toward the terms
    /// (Labs › Vocabulary help).
    Bias,
    /// Whisper and Qwen3-ASR read the terms as their context prompt.
    Prompt,
    None,
}

#[derive(Clone)]
pub enum ModelRuntime {
    /// A GGUF file: the catalog's pinned artifact, or an import's own.
    Gguf(Cow<'static, GgufArtifact>),
    /// A directory of pinned files run by MLX (`gigaam_mlx`); Apple Silicon
    /// builds with the `mlx` feature only.
    Mlx(&'static MlxArtifact),
    /// A directory of pinned files run by TinyASR on the CPU (`tiny_asr`),
    /// on every OS (Labs; GPL-3.0).
    TinyAsr(&'static MlxArtifact),
    AppleSpeech,
}

impl From<transcribe_cpp::AllowedLanguages> for AutoLanguages {
    fn from(engine: transcribe_cpp::AllowedLanguages) -> Self {
        match engine {
            transcribe_cpp::AllowedLanguages::Pick => Self::Pick,
            transcribe_cpp::AllowedLanguages::Script => Self::Script,
            transcribe_cpp::AllowedLanguages::None => Self::None,
        }
    }
}

impl ModelRuntime {
    pub fn is_gguf(&self) -> bool {
        matches!(self, Self::Gguf(_))
    }
}

#[derive(Clone)]
pub struct GgufArtifact {
    /// The file name in its repository, which every download URL uses.
    pub filename: Cow<'static, str>,
    /// The name Hex stores it under in its one flat models folder, when that
    /// must differ from `filename`. `None` keeps `filename`. Only a collision
    /// needs one: KBLab's and NbAiLab's Whisper medium files are both called
    /// `ggml-model-q5_0.bin` and are both 539,212,484 bytes, and the folder's
    /// installed check compares size alone.
    pub stored_as: Option<&'static str>,
    pub revision: &'static str,
    pub repository: &'static str,
    pub bytes: u64,
    pub sha256: Cow<'static, str>,
    /// Every import is checked against `custom_models::ARCHITECTURES` when it
    /// is added, so it is always one of the catalog's names, or "unknown" for
    /// a hand-edited manifest.
    pub architecture: &'static str,
    pub variant: Cow<'static, str>,
}

impl GgufArtifact {
    pub(super) fn download_url(&self) -> String {
        self.download_url_from(super::hf_endpoint::endpoint())
    }

    /// The artifact's pinned URL under `endpoint` (no trailing slash).
    pub(super) fn download_url_from(&self, endpoint: &str) -> String {
        format!(
            "{endpoint}/{}/resolve/{}/{}",
            self.repository, self.revision, self.filename
        )
    }

    /// The name Hex's models folder holds this artifact under.
    pub fn local_name(&self) -> &str {
        self.stored_as.unwrap_or(&self.filename)
    }
}

impl ModelDefinition {
    /// A catalog GGUF model, or an import that is on, present, and unchanged.
    pub fn available(&self) -> bool {
        self.available_where(
            crate::labs::k_quant_models(),
            crate::labs::parakeet_ultra(),
            crate::labs::tinyasr(),
        )
    }

    /// [`available`] against `k_quants`, `parakeet_ultra`, and `tinyasr`
    /// rather than this process's Labs switches (Smaller model files,
    /// Parakeet Ultra, TinyASR), so a test or `hex settings apply` can decide
    /// them from settings.
    pub(crate) fn available_where(
        &self,
        k_quants: bool,
        parakeet_ultra: bool,
        tinyasr: bool,
    ) -> bool {
        match (&self.runtime, self.id) {
            (ModelRuntime::AppleSpeech, _) => false,
            (ModelRuntime::Gguf(_), TranscriptionModelId::Custom(id)) => {
                super::custom_models::usable(id)
                    && (!super::custom_models::uses_k_quants(id) || k_quants)
            }
            (ModelRuntime::Gguf(_), TranscriptionModelId::ParakeetUltra) => parakeet_ultra,
            (ModelRuntime::Gguf(_), _) => true,
            // Off wherever MLX isn't built in, whatever the saved toggle says.
            (ModelRuntime::Mlx(_), _) => crate::labs::gigaam_mlx(),
            (ModelRuntime::TinyAsr(_), _) => tinyasr,
        }
    }

    pub fn supports_language(&self, language: &str) -> bool {
        if language == AUTO_LANGUAGE {
            self.supports_language_detection
        } else {
            self.languages.contains(&"*") || self.languages.contains(&language)
        }
    }

    pub fn runtime_language<'a>(&self, language: &'a str) -> &'a str {
        match self.id {
            TranscriptionModelId::WhisperLargeV3Turbo if language == "fil" => "tl",
            // Whisper knows Bokmål only as Norwegian.
            TranscriptionModelId::WhisperLargeV3Turbo if language == "nb" => "no",
            // Its prompt and advertised languages are locales: `de-DE`.
            TranscriptionModelId::Nemotron35Asr => NEMOTRON_3_5_LOCALES
                .iter()
                .find_map(|(code, locale)| (*code == language).then_some(*locale))
                .unwrap_or(language),
            _ => language,
        }
    }

    pub fn runtime_language_hint<'a>(&self, language: &'a str) -> Option<&'a str> {
        if language == AUTO_LANGUAGE || !self.accepts_language_hint {
            return None;
        }
        // Omit forced `language Chinese` on Qwen3-ASR when Chinese is selected
        // so intra-sentential Mandarin-English code-switching preserves English
        // tokens instead of transliterating them into Hanzi.
        if language == "zh"
            && matches!(
                &self.runtime,
                ModelRuntime::Gguf(artifact) if artifact.architecture == "qwen3_asr"
            )
        {
            return None;
        }
        // Qwen3-ASR's prompt names 30 languages and Kazakh isn't one: the
        // runtime refuses `kk`, which an imported Kazakh fine-tune hears
        // unprompted.
        if language == "kk"
            && matches!(
                &self.runtime,
                ModelRuntime::Gguf(artifact) if artifact.architecture == "qwen3_asr"
            )
        {
            return None;
        }
        Some(self.runtime_language(language))
    }

    /// The languages Settings offers for this model, in [`LANGUAGES`] order,
    /// Auto first when the model detects the language, then the other
    /// languages the model declares (an import's Norwegian, #1148).
    pub fn language_choices(&self) -> Vec<&'static str> {
        LANGUAGES
            .iter()
            .map(|(code, _)| *code)
            .filter(|code| self.supports_language(code))
            .chain(
                self.languages
                    .iter()
                    .copied()
                    .filter(|code| *code != "*" && !super::languages::is_listed(code)),
            )
            .collect()
    }

    /// The language a switch to this model falls back to when it does not
    /// support the selected one: English when it can, else its first.
    pub fn default_language(&self) -> &'static str {
        if self.supports_language("en") {
            "en"
        } else {
            self.languages[0]
        }
    }

    /// `language` when this model supports it, else its default language, so
    /// a model switch always yields a valid selection.
    pub fn language_for<'a>(&self, language: &'a str) -> &'a str {
        if self.supports_language(language) {
            language
        } else {
            self.default_language()
        }
    }

    pub fn presentation_languages(&self) -> Vec<&'static str> {
        self.languages
            .iter()
            .copied()
            .chain(self.supports_language_detection.then_some(AUTO_LANGUAGE))
            .collect()
    }

    /// How Labs › Only my languages limits this model's Auto, as Settings
    /// shows it before the model loads: Whisper, Qwen3-ASR, and Cohere
    /// Transcribe 2 pick among the chosen languages; everything transcribe.cpp
    /// decodes through Parakeet (v3 and its kin, Nemotron 3.5) and Granite's
    /// CTC head block other writing systems. Imports follow their
    /// architecture. A loaded model's own capability decides each run
    /// (`auto_languages::ModelLanguages`).
    pub fn auto_languages(&self) -> AutoLanguages {
        if !self.supports_language_detection {
            return AutoLanguages::None;
        }
        match self.architecture() {
            Some("whisper" | "qwen3_asr" | "cohere_v2") => AutoLanguages::Pick,
            Some("parakeet" | "granite_speech5_ctc") => AutoLanguages::Script,
            _ => AutoLanguages::None,
        }
    }

    /// The languages Labs › Only my languages offers for this model: every
    /// language it supports, without Auto.
    pub fn auto_language_choices(&self) -> Vec<&'static str> {
        match self.auto_languages() {
            AutoLanguages::None => Vec::new(),
            _ => self
                .language_choices()
                .into_iter()
                .filter(|code| *code != AUTO_LANGUAGE)
                .collect(),
        }
    }

    pub fn size_label(&self) -> String {
        match self.download_bytes() {
            None => "Managed".into(),
            Some(bytes) if bytes >= 1_000_000_000 => {
                format!("{:.1} GB", bytes as f64 / 1_000_000_000.0)
            }
            Some(bytes) => format!("{} MB", bytes / 1_000_000),
        }
    }

    /// How transcription feeds this model the vocabulary (`gguf_session`
    /// checks the model itself before it adds the list to a run). Rewriting
    /// and search use the vocabulary with every model.
    pub fn vocabulary_use(&self) -> VocabularyUse {
        match &self.runtime {
            ModelRuntime::Gguf(artifact) => {
                super::readiness::vocabulary_use_for_architecture(artifact.architecture)
            }
            ModelRuntime::Mlx(_) | ModelRuntime::TinyAsr(_) | ModelRuntime::AppleSpeech => {
                VocabularyUse::None
            }
        }
    }

    /// How many of `entries`, first in list order, this model's
    /// transcription reads (`dictation::vocabulary::terms_read`).
    pub fn vocabulary_terms_read(
        &self,
        entries: &[crate::dictation::vocabulary::VocabularyEntry],
    ) -> usize {
        match &self.runtime {
            ModelRuntime::Gguf(artifact) => {
                crate::dictation::vocabulary::terms_read(entries, artifact.architecture)
            }
            _ => 0,
        }
    }

    pub fn uses_vocabulary(&self) -> bool {
        self.vocabulary_use() != VocabularyUse::None
    }

    /// The `realtime` figure as a factor (`~33x` → 33): how many seconds of
    /// speech one second of transcription covers. `None` where Hex has no
    /// figure (an import, or a model the system manages).
    pub fn realtime_factor(&self) -> Option<f32> {
        let factor: f32 = self
            .realtime
            .trim_start_matches('~')
            .strip_suffix('x')?
            .parse()
            .ok()?;
        (factor > 0.0).then_some(factor)
    }

    /// The GGUF file's architecture (`parakeet`, `whisper`, `qwen3_asr`, …);
    /// `None` for a model the system manages, or an import whose manifest
    /// names no architecture Hex knows.
    pub fn architecture(&self) -> Option<&'static str> {
        match &self.runtime {
            ModelRuntime::Gguf(artifact) if artifact.architecture != "unknown" => {
                Some(artifact.architecture)
            }
            _ => None,
        }
    }

    /// Whether a run with no language asked for reports the language the
    /// model heard, so Clean up what I say can run on its Auto dictations
    /// heard as English. Whisper, Qwen3-ASR, Cohere Transcribe 2, and
    /// SenseVoice do; Parakeet (with the models built on it), Cohere
    /// Transcribe 1, GigaAM, Granite, and Apple Speech detect the language
    /// without saying which.
    pub fn reports_language(&self) -> bool {
        self.architecture()
            .is_some_and(super::readiness::reports_language_for_architecture)
    }

    pub fn download_bytes(&self) -> Option<u64> {
        match &self.runtime {
            ModelRuntime::Gguf(artifact) => Some(artifact.bytes),
            ModelRuntime::Mlx(artifact) | ModelRuntime::TinyAsr(artifact) => Some(artifact.bytes()),
            ModelRuntime::AppleSpeech => None,
        }
    }
}

pub const AUTO_LANGUAGE: &str = "auto";

/// The catalog's one shared Cow::Borrowed constructors, so its entries stay
/// compile-time constants.
const fn text(value: &'static str) -> Cow<'static, str> {
    Cow::Borrowed(value)
}

const fn languages(value: &'static [&'static str]) -> Cow<'static, [&'static str]> {
    Cow::Borrowed(value)
}

const fn gguf(artifact: &'static GgufArtifact) -> ModelRuntime {
    ModelRuntime::Gguf(Cow::Borrowed(artifact))
}

pub const MODELS: &[ModelDefinition] = &[
    ModelDefinition {
        id: TranscriptionModelId::ParakeetUnifiedEnglish,
        name: text("Parakeet Unified English"),
        realtime: "~163x",
        word_error_rate: Some(1.60),
        streams: true,
        runtime: gguf(&PARAKEET_UNIFIED_ENGLISH_ARTIFACT),
        languages: languages(&["en"]),
        accepts_language_hint: true,
        supports_language_detection: false,
    },
    ModelDefinition {
        id: TranscriptionModelId::ParakeetV2,
        name: text("Parakeet v2"),
        realtime: "~55x",
        word_error_rate: Some(1.69),
        streams: false,
        runtime: gguf(&PARAKEET_V2_ARTIFACT),
        languages: languages(&["en"]),
        accepts_language_hint: true,
        supports_language_detection: false,
    },
    ModelDefinition {
        id: TranscriptionModelId::ParakeetV3,
        name: text("Parakeet v3"),
        realtime: "~33x",
        word_error_rate: Some(1.94),
        streams: false,
        runtime: gguf(&PARAKEET_V3_ARTIFACT),
        languages: languages(PARAKEET_V3_LANGUAGES),
        // The pinned v3 artifact detects the language from audio and has no
        // prompt input, so it is offered under Auto.
        accepts_language_hint: false,
        supports_language_detection: true,
    },
    ModelDefinition {
        id: TranscriptionModelId::Orukeet,
        name: text("Orukeet"),
        // The card says it runs as fast as Parakeet v3, and transcribe.cpp's
        // catalog puts its Q8_0 file beside v3's on the same machines, so it
        // keeps v3's figure.
        realtime: "~33x",
        // LibriSpeech test-clean, transcribe.cpp's published conversion
        // benchmark (`catalog/orukeet.json`); not measured in Hex.
        word_error_rate: Some(1.86),
        streams: false,
        runtime: gguf(&ORUKEET_ARTIFACT),
        languages: languages(PARAKEET_V3_LANGUAGES),
        // Like v3, its base: it detects the language from the audio and has
        // no language input, so it is offered under Auto.
        accepts_language_hint: false,
        supports_language_detection: true,
    },
    ModelDefinition {
        id: TranscriptionModelId::FluidSpeechPro,
        name: text("Fluid Speech Pro"),
        // The same FastConformer-TDT 0.6B as Parakeet v3, plus one small
        // pre-Conformer block, so it keeps v3's figure. The card's ~3,700x is
        // one GPU's throughput, not this single-clip figure.
        realtime: "~33x",
        // The card publishes Open ASR Leaderboard and FLEURS figures, never a
        // LibriSpeech test-clean one, so the picker's single comparable number
        // stays unset; its per-language rates are in its details.
        word_error_rate: None,
        streams: false,
        runtime: gguf(&FLUID_SPEECH_PRO_ARTIFACT),
        languages: languages(PARAKEET_V3_LANGUAGES),
        // Like v3, its base: it detects the language from the audio and has
        // no language input, so it is offered under Auto.
        accepts_language_hint: false,
        supports_language_detection: true,
    },
    ModelDefinition {
        id: TranscriptionModelId::WhisperLargeV3Turbo,
        name: text("Whisper large-v3-turbo"),
        realtime: "~19x",
        word_error_rate: Some(2.01),
        streams: false,
        runtime: gguf(&WHISPER_ARTIFACT),
        languages: languages(&["*"]),
        accepts_language_hint: true,
        supports_language_detection: true,
    },
    ModelDefinition {
        id: TranscriptionModelId::Qwen3Asr06B,
        name: text("Qwen3-ASR 0.6B"),
        realtime: "~16x",
        word_error_rate: Some(7.64),
        streams: false,
        runtime: gguf(&QWEN_ARTIFACT),
        languages: languages(QWEN_LANGUAGES),
        accepts_language_hint: true,
        supports_language_detection: true,
    },
    ModelDefinition {
        id: TranscriptionModelId::Qwen3Asr17B,
        name: text("Qwen3-ASR 1.7B"),
        realtime: "~9x",
        word_error_rate: Some(7.14),
        streams: false,
        runtime: gguf(&QWEN_1_7B_ARTIFACT),
        languages: languages(QWEN_LANGUAGES),
        accepts_language_hint: true,
        supports_language_detection: true,
    },
    ModelDefinition {
        id: TranscriptionModelId::QwenCleoAsr17B,
        name: text("QwenCleo-ASR 1.7B"),
        // Half Qwen3-ASR 0.6B's speed on apollo's Vulkan GPU (22x against 41x).
        realtime: "~9x",
        // The author's own 3,699-utterance evaluation, not a public test set.
        word_error_rate: Some(19.85),
        streams: false,
        runtime: gguf(&QWENCLEO_ARTIFACT),
        languages: languages(&["ar"]),
        accepts_language_hint: true,
        supports_language_detection: false,
    },
    ModelDefinition {
        id: TranscriptionModelId::IvritWhisperLargeV3Turbo,
        name: text("ivrit.ai Whisper large-v3-turbo"),
        // The same architecture and size as Whisper large-v3-turbo; on apollo
        // it ran a 9.8 s Hebrew clip as fast as the stock model (38x and 36x).
        realtime: "~19x",
        word_error_rate: Some(18.45),
        streams: false,
        runtime: gguf(&IVRIT_WHISPER_ARTIFACT),
        // ivrit.ai: the fine-tune lost language detection and translation, so
        // it always runs with the Hebrew hint.
        languages: languages(&["he"]),
        accepts_language_hint: true,
        supports_language_detection: false,
    },
    ModelDefinition {
        id: TranscriptionModelId::CohereTranscribe,
        name: text("Cohere Transcribe"),
        realtime: "73x",
        word_error_rate: Some(1.27),
        streams: false,
        runtime: gguf(&COHERE_ARTIFACT),
        languages: languages(COHERE_LANGUAGES),
        accepts_language_hint: true,
        supports_language_detection: false,
    },
    ModelDefinition {
        id: TranscriptionModelId::CohereTranscribe2,
        name: text("Cohere Transcribe 2"),
        // Measured at 93x on Apple M5 Ultra Metal (Q8_0, word timestamps, 8.6 s
        // English clip). Upstream reports 9.41x on Ryzen 7 PRO 4750U Vulkan
        // (~1.17x Cohere v1's 7.58-8.46x on the same rig).
        realtime: "~93x",
        // LibriSpeech test-clean Q8_0, transcribe.cpp's published conversion
        // benchmark (`model_benchmarks`; FLEURS 14-language mean 4.31%, en 3.27%).
        word_error_rate: Some(1.37),
        streams: false,
        runtime: gguf(&COHERE_2_ARTIFACT),
        languages: languages(COHERE_LANGUAGES),
        accepts_language_hint: true,
        supports_language_detection: true,
    },
    ModelDefinition {
        id: TranscriptionModelId::CohereTranscribe2Nano,
        name: text("Cohere Transcribe 2 Nano"),
        // Measured at 110x on Apple M5 Ultra Metal (Q8_0, word timestamps, 8.6 s
        // English clip). Upstream reports 31.34x on Ryzen 7 PRO 4750U Vulkan
        // (~3.3x Cohere 2.0's 9.41x on the same rig).
        realtime: "~110x",
        // LibriSpeech test-clean Q8_0, transcribe.cpp's published conversion
        // benchmark (`model_benchmarks`; FLEURS 14-language mean 5.67%, en 4.05%).
        word_error_rate: Some(1.59),
        streams: false,
        runtime: gguf(&COHERE_2_NANO_ARTIFACT),
        languages: languages(COHERE_LANGUAGES),
        accepts_language_hint: true,
        supports_language_detection: true,
    },
    ModelDefinition {
        id: TranscriptionModelId::UnderdogBark3Pro,
        name: text("Underdog Bark 3.0 Pro"),
        realtime: "~33x",
        word_error_rate: Some(1.38),
        streams: false,
        runtime: gguf(&UNDERDOG_BARK_3_PRO_ARTIFACT),
        languages: languages(&["en"]),
        // Like Parakeet v3, its base, the artifact has no language input.
        accepts_language_hint: false,
        supports_language_detection: false,
    },
    ModelDefinition {
        id: TranscriptionModelId::UnderdogBark3Clean,
        name: text("Underdog Bark 3.0 Clean"),
        realtime: "~33x",
        word_error_rate: Some(1.71),
        streams: false,
        runtime: gguf(&UNDERDOG_BARK_3_CLEAN_ARTIFACT),
        languages: languages(&["en"]),
        accepts_language_hint: false,
        supports_language_detection: false,
    },
    ModelDefinition {
        id: TranscriptionModelId::ParakeetUltra,
        name: text("Parakeet Ultra"),
        // As fast as Parakeet v3 on apollo's Vulkan GPU (191x against 211x
        // on a FLEURS English clip), so it keeps v3's figure.
        realtime: "~33x",
        // LibriSpeech test-clean, transcribe.cpp's published conversion
        // benchmark (`model_benchmarks`); not measured in Hex.
        word_error_rate: Some(1.80),
        streams: false,
        runtime: gguf(&PARAKEET_ULTRA_ARTIFACT),
        languages: languages(PARAKEET_V3_LANGUAGES),
        // Like v3, its base: it detects the language from the audio and has
        // no language input, so it is offered under Auto.
        accepts_language_hint: false,
        supports_language_detection: true,
    },
    ModelDefinition {
        id: TranscriptionModelId::Nemotron35Asr,
        name: text("Nemotron 3.5 ASR"),
        // On apollo's Vulkan GPU it ran 0.55 to 0.97 times as fast as
        // Parakeet v3 (17.9 s and 54.6 s German clips), against v3's ~33x.
        realtime: "~25x",
        // LibriSpeech test-clean, Hex's run (`model_benchmarks`). On the same
        // runs Parakeet v3 made fewer errors: 1.95% here, and on FLEURS 4.88%
        // English and 5.17% German against 7.91% and 10.39% (8.77% and
        // 10.46% with Auto). It is here to stream with the language set.
        word_error_rate: Some(3.05),
        streams: true,
        runtime: gguf(&NEMOTRON_3_5_ASR_ARTIFACT),
        languages: languages(NEMOTRON_3_5_LANGUAGES),
        // Its prompt takes the language (`runtime_language`), and Auto leaves
        // it to the model.
        accepts_language_hint: true,
        supports_language_detection: true,
    },
    ModelDefinition {
        id: TranscriptionModelId::NemotronUnified,
        name: text("Nemotron Labs Unified ASR"),
        // Measured on an Apple M5 Pro (Metal, Q8_0, 85 s over seven clips).
        realtime: "~80x",
        // LibriSpeech test-clean Q8_0, transcribe.cpp's published conversion
        // benchmark (`model_benchmarks`; FLEURS English 4.74%, German 5.32%,
        // against Nemotron 3.5's 7.91% and 10.39% in Hex's run).
        word_error_rate: Some(1.69),
        streams: true,
        runtime: gguf(&NEMOTRON_UNIFIED_ARTIFACT),
        languages: languages(PARAKEET_V3_LANGUAGES),
        // Its prompt takes the language, and Auto leaves it to the model.
        accepts_language_hint: true,
        supports_language_detection: true,
    },
    ModelDefinition {
        id: TranscriptionModelId::GigaAmV4,
        name: text("GigaAM v4"),
        // Measured on an Apple M5 Pro (Metal, Q8_0, 85 s over seven clips);
        // GigaAM v3 ran at 214x on the same run.
        realtime: "~260x",
        // FLEURS Russian test, transcribe.cpp's published conversion benchmark
        // (`model_benchmarks`; English 4.92%). Hex has not measured it.
        word_error_rate: Some(4.36),
        streams: false,
        runtime: gguf(&GIGAAM_V4_ARTIFACT),
        languages: languages(&["ru", "en"]),
        // No language input: it transcribes whichever of its two languages it
        // hears, so Auto is offered though it reports no detection.
        accepts_language_hint: false,
        supports_language_detection: true,
    },
    ModelDefinition {
        id: TranscriptionModelId::GigaAmMultilingualV2,
        name: text("GigaAM Multilingual v2"),
        // Measured on an Apple M5 Pro (Metal, Q8_0, 85 s over seven clips);
        // the first GigaAM Multilingual ran at 116x on the same run.
        realtime: "~77x",
        // FLEURS Kazakh test, transcribe.cpp's published conversion benchmark
        // (`model_benchmarks`; Russian 4.03%, English 4.52%).
        word_error_rate: Some(4.79),
        streams: false,
        runtime: gguf(&GIGAAM_MULTILINGUAL_V2_ARTIFACT),
        languages: languages(GIGAAM_MULTILINGUAL_V2_LANGUAGES),
        // Its language table has an `auto` row, which a run with no hint uses
        // (`has_auto_slot`).
        accepts_language_hint: true,
        supports_language_detection: true,
    },
    ModelDefinition {
        id: TranscriptionModelId::GigaAmMultilingualV2RuEn,
        name: text("GigaAM Multilingual v2 ru+en"),
        // The same graph as Multilingual v2, and as fast beside it on an RTX
        // 3050 (Vulkan), so it keeps that figure.
        realtime: "~77x",
        // Hex's run covered 100 FLEURS clips a language, not the full test the
        // other figures use: 2.6% WER in Russian, as the original. Of 55 IT
        // terms in synthetic Russian speech it wrote 31 in Latin letters with
        // the `ru` hint, against the original's 5, and 19 with Auto.
        word_error_rate: None,
        streams: false,
        runtime: gguf(&GIGAAM_MULTILINGUAL_V2_RUEN_ARTIFACT),
        languages: languages(GIGAAM_MULTILINGUAL_V2_LANGUAGES),
        accepts_language_hint: true,
        supports_language_detection: true,
    },
    ModelDefinition {
        id: TranscriptionModelId::GigaAmDev,
        name: text("GigaAM-Dev"),
        // GigaAM v4's graph, and as fast beside it on an RTX 3050 (Vulkan).
        realtime: "~260x",
        // On the same 100 clips it matched GigaAM v4 in Russian (3.1% WER) and
        // was a little worse in English (6.2% against 5.4%). It wrote 22 of the
        // 55 IT terms in Latin letters, against v4's 4.
        word_error_rate: None,
        streams: false,
        runtime: gguf(&GIGAAM_DEV_ARTIFACT),
        languages: languages(&["ru", "en"]),
        // No language input, like GigaAM v4.
        accepts_language_hint: false,
        supports_language_detection: true,
    },
    ModelDefinition {
        id: TranscriptionModelId::GigaAmDev10K,
        name: text("GigaAM-Dev-10K"),
        // GigaAM v4's graph, and as fast beside it on an RTX 3050 (Vulkan).
        realtime: "~260x",
        // On the same clips it wrote IT terms as GigaAM-Dev does (23 of 55),
        // but dropped words in English (12.2% WER against 6.2%).
        word_error_rate: None,
        streams: false,
        runtime: gguf(&GIGAAM_DEV_10K_ARTIFACT),
        languages: languages(&["ru", "en"]),
        accepts_language_hint: false,
        supports_language_detection: true,
    },
    ModelDefinition {
        id: TranscriptionModelId::GigaAmKkRuMix,
        name: text("GigaAM kk-ru mix"),
        // The same graph as Multilingual v2, and as fast beside it on an RTX
        // 3050 (Vulkan).
        realtime: "~77x",
        // On the same 100 clips it was within the noise of Multilingual v2 in
        // Kazakh (6.1% WER against 4.8%) and on 31 clips of mixed speech (8.3%
        // against 9.5%), and worse in English (13.0% against 5.2%).
        word_error_rate: None,
        streams: false,
        runtime: gguf(&GIGAAM_KK_RU_MIX_ARTIFACT),
        languages: languages(&["kk", "ru", "en"]),
        // The header keeps Multilingual v2's 21 languages; these are the ones
        // Hex tried.
        accepts_language_hint: true,
        supports_language_detection: true,
    },
    ModelDefinition {
        id: TranscriptionModelId::GigaAmV3,
        name: text("GigaAM v3"),
        // Measured beside GigaAM v4 on an Apple M5 Pro (Metal, Q8_0). On
        // apollo's Vulkan GPU it ran at ~40x, 1.2 to 1.4 times as fast as
        // Parakeet v3 (the FLEURS Russian test split, and a 10 s clip of it).
        realtime: "~214x",
        // FLEURS Russian test, Hex's run (`model_benchmarks`): Parakeet v3
        // scored 6.52% on the same run and Whisper large-v3-turbo 5.36%.
        word_error_rate: Some(5.37),
        streams: false,
        runtime: gguf(&GIGAAM_V3_E2E_RNNT_ARTIFACT),
        languages: languages(&["ru"]),
        // Russian only: it has no language input.
        accepts_language_hint: false,
        supports_language_detection: false,
    },
    ModelDefinition {
        id: TranscriptionModelId::GigaAmMultilingual,
        name: text("GigaAM Multilingual Large CTC"),
        // Measured beside GigaAM Multilingual v2 on an Apple M5 Pro (Metal,
        // Q8_0). Hex has not measured its error rate.
        realtime: "~116x",
        word_error_rate: None,
        streams: false,
        runtime: gguf(&GIGAAM_MULTILINGUAL_ARTIFACT),
        languages: languages(&["ru", "kk", "ky", "uz", "en"]),
        // A CTC head with no language input.
        accepts_language_hint: false,
        supports_language_detection: false,
    },
    ModelDefinition {
        id: TranscriptionModelId::K5KazakhRussian,
        name: text("K5 Kazakh-Russian"),
        // GigaAM Multilingual Large CTC's graph and size, so it keeps that
        // model's figure.
        realtime: "~116x",
        // Hex's run covered 100 FLEURS clips a language: 7.8% WER in
        // Kazakh, 6.7% in Russian and 13.3% in English, within noise of the
        // original's.
        word_error_rate: None,
        streams: false,
        runtime: gguf(&K5_KAZAKH_RUSSIAN_ARTIFACT),
        languages: languages(&["kk", "ru", "en"]),
        // A CTC head with no language input.
        accepts_language_hint: false,
        supports_language_detection: false,
    },
    ModelDefinition {
        id: TranscriptionModelId::GigaAmMultilingualMlx,
        // The same weights as the GGUF entry above, run by MLX on Apple
        // Silicon (Labs; docs/plans/gigaam-mlx.md), so the two compare
        // side by side. Never recommended.
        name: text("GigaAM Multilingual (MLX)"),
        // Hex has not measured this model's speed or error rate.
        realtime: "",
        word_error_rate: None,
        streams: false,
        runtime: ModelRuntime::Mlx(&GIGAAM_MULTILINGUAL_MLX_ARTIFACT),
        languages: languages(&["ru", "kk", "ky", "uz", "en"]),
        accepts_language_hint: false,
        supports_language_detection: false,
    },
    ModelDefinition {
        id: TranscriptionModelId::TinyAsrRussian,
        // TinyASR (Labs; GPL-3.0), a 33 MB download that runs on the CPU.
        // Never recommended: GigaAM makes fewer mistakes in Russian.
        name: text("TinyASR EN-RU-UK"),
        realtime: "",
        // Hex's run covered 150 FLEURS clips: 6.7% WER in Russian
        // and 8.0% in English.
        word_error_rate: None,
        streams: false,
        runtime: ModelRuntime::TinyAsr(&TINYASR_RUSSIAN_ARTIFACT),
        // Russian and English are told apart by what was said (`tiny_asr`),
        // so either choice writes both.
        languages: languages(&["ru", "en", "uk"]),
        // It recognizes in exactly one language, always given.
        accepts_language_hint: true,
        supports_language_detection: false,
    },
    ModelDefinition {
        id: TranscriptionModelId::TinyAsrKazakh,
        name: text("TinyASR KK-KY"),
        realtime: "",
        // Hex's run covered 150 FLEURS clips a language: 8.0% WER in Kazakh,
        // 13.5% in Russian and 26.5% in English.
        word_error_rate: None,
        streams: false,
        runtime: ModelRuntime::TinyAsr(&TINYASR_KAZAKH_ARTIFACT),
        // Whichever is chosen, it writes the first three, also mixed.
        languages: languages(&["kk", "ru", "en", "ky"]),
        accepts_language_hint: true,
        supports_language_detection: false,
    },
    ModelDefinition {
        id: TranscriptionModelId::NbWhisperMedium,
        name: text("NB-Whisper Medium"),
        // On apollo's Vulkan GPU it ran FLEURS Norwegian at 0.89 times
        // Whisper large-v3-turbo's speed (37x and 41x real time).
        realtime: "~17x",
        // FLEURS Norwegian test, Hex's run (`model_benchmarks`): Whisper
        // large-v3-turbo scored 8.94% on the same run.
        word_error_rate: Some(6.68),
        streams: false,
        runtime: gguf(&NB_WHISPER_MEDIUM_ARTIFACT),
        // Measured only for Bokmål with the `no` hint, which it always gets.
        languages: languages(&["no"]),
        accepts_language_hint: true,
        supports_language_detection: false,
    },
    ModelDefinition {
        id: TranscriptionModelId::KbWhisperMedium,
        name: text("KB-Whisper Medium"),
        // Not timed in Hex. It is the same whisper-medium graph at the same
        // Q5_0 quantization as NB-Whisper Medium, which ran FLEURS Norwegian
        // at ~17x on apollo's Vulkan GPU.
        realtime: "~17x",
        // KBLab's model card for its default (standard) checkpoint on the
        // FLEURS Swedish test (`model_benchmarks`); Hex has not measured it.
        word_error_rate: Some(6.6),
        streams: false,
        runtime: gguf(&KB_WHISPER_MEDIUM_ARTIFACT),
        // The card's only language; the pinned file takes the `sv` hint.
        languages: languages(&["sv"]),
        accepts_language_hint: true,
        supports_language_detection: false,
    },
    ModelDefinition {
        id: TranscriptionModelId::WhisperRuCodeswitch,
        name: text("Whisper Turbo ru code-switch"),
        // Whisper large-v3-turbo's architecture and size, so it keeps that
        // model's figure.
        realtime: "~19x",
        // Hex's run covered 100 FLEURS clips a language with Auto: 7.0% WER in
        // Russian and 5.6% in English, against GigaAM-Dev's 5.2% and 6.6%. Of
        // 24 IT terms in synthetic Russian speech it wrote 19 in Latin letters,
        // against GigaAM-Dev's 11.
        word_error_rate: None,
        streams: false,
        runtime: gguf(&WHISPER_RU_CODESWITCH_ARTIFACT),
        languages: languages(&["ru", "en"]),
        accepts_language_hint: true,
        supports_language_detection: true,
    },
    ModelDefinition {
        id: TranscriptionModelId::QazaqWhisper,
        name: text("Qazaq-Whisper-ASR"),
        // Whisper large-v3-turbo's architecture and size, so it keeps that
        // model's figure.
        realtime: "~19x",
        // Hex's run covered 100 FLEURS clips a language: 11.2% WER in
        // Kazakh and 7.2% in Russian with Auto, and 5.9% in English with its
        // language set (12.3% with Auto).
        word_error_rate: None,
        streams: false,
        runtime: gguf(&QAZAQ_WHISPER_ARTIFACT),
        languages: languages(&["kk", "ru", "en"]),
        accepts_language_hint: true,
        supports_language_detection: true,
    },
    ModelDefinition {
        id: TranscriptionModelId::WhisperTulpar,
        name: text("Whisper large-v3 Tulpar"),
        // On an RTX 3050 (Vulkan) it ran at 0.58 times the speed of a Whisper
        // large-v3-turbo fine-tune (15x and 26x real time).
        realtime: "~11x",
        // Hex's run covered 100 FLEURS clips a language: 11.5% WER in
        // Kazakh, 6.5% in Russian and 4.2% in English with the language set.
        word_error_rate: None,
        streams: false,
        runtime: gguf(&WHISPER_TULPAR_ARTIFACT),
        languages: languages(&["kk", "ru", "en"]),
        accepts_language_hint: true,
        supports_language_detection: true,
    },
    ModelDefinition {
        id: TranscriptionModelId::GraniteSpeech5,
        name: text("Granite Speech 5.0"),
        // On apollo's Vulkan GPU it ran 2.1 to 2.4 times as fast as Whisper
        // large-v3-turbo and 0.4 to 0.64 times Parakeet v3's speed (an 11 s
        // clip, and the FLEURS English and Japanese test splits).
        realtime: "~25x",
        // FLEURS English test, Hex's run (`model_benchmarks`).
        word_error_rate: Some(4.77),
        streams: false,
        runtime: gguf(&GRANITE_SPEECH_5_ARTIFACT),
        languages: languages(GRANITE_SPEECH_5_LANGUAGES),
        // A CTC head with no language input: it transcribes whichever of
        // its seven languages it hears, so it is offered under Auto even
        // though its pinned file leaves stt.capability.lang_detect off.
        accepts_language_hint: false,
        supports_language_detection: true,
    },
    ModelDefinition {
        id: TranscriptionModelId::AppleSpeech,
        name: text("Apple Speech"),
        realtime: "On device",
        word_error_rate: None,
        streams: false,
        runtime: ModelRuntime::AppleSpeech,
        languages: languages(&["*"]),
        accepts_language_hint: true,
        supports_language_detection: false,
    },
];
