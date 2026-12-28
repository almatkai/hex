//! TinyASR for Russian, English, Ukrainian, Kazakh and Kyrgyz (Labs ›
//! TinyASR): `third_party/tinyasr`, pure Rust on the CPU, the same on every
//! OS. Its code and models are GPL-3.0-or-later, so a build of Hex that
//! contains it is distributed under the GPL (THIRD_PARTY_NOTICES.md).
//!
//! `transcription::Transcriber::TinyAsr` (macOS) and
//! `local_transcriber::LocalTranscriber::TinyAsr` (Linux, Windows) hold a
//! [`Loaded`]. The phone's half is `android/app/src/main/rust`.

use std::fs::File;
use std::io::Read as _;
use std::panic::{AssertUnwindSafe, catch_unwind};
use std::path::Path;
use std::sync::atomic::AtomicBool;
use std::time::Instant;

use color_eyre::eyre::{Result, WrapErr, bail, eyre};
use tinyasr::{Files, Models, Transcription, Word};

use crate::transcription::models::{self, TranscriptionModelId, TranscriptionSelection};
use crate::transcription::transcript::{Transcript, TranscriptSegment};

/// The names both models' files are stored under, each in its own directory.
pub const WEIGHTS_FILE: &str = "model.tzf.gz";
pub const VAD_FILE: &str = "silero_vad.onnx.gz";

/// Most a model file may inflate to. The largest is 42 MB.
const MAX_INFLATED_BYTES: u64 = 128 * 1024 * 1024;

/// More threads stop helping: a 10 s clip's matrices are small.
const MAX_THREADS: usize = 4;

/// An installed TinyASR model and the selection it serves.
pub struct Loaded {
    models: Models,
    selection: TranscriptionSelection,
}

impl Loaded {
    /// Loads the installed, verified directory. The caller has validated the
    /// selection (and with it Labs › TinyASR).
    pub fn load_selection(selection: &TranscriptionSelection) -> Result<Self> {
        let definition = models::definition(selection.model);
        if !models::is_installed(&definition, &selection.language) {
            bail!("{} is not installed", definition.name);
        }
        let directory = models::verify_installed(&definition, &AtomicBool::new(false))?;
        let started = Instant::now();
        let models = load(&directory)?;
        tracing::info!(
            model = selection.model.as_str(),
            load_ms = started.elapsed().as_millis(),
            "loaded TinyASR"
        );
        Ok(Self {
            models,
            selection: selection.clone(),
        })
    }

    pub fn selection(&self) -> &TranscriptionSelection {
        &self.selection
    }

    #[cfg(target_os = "macos")]
    pub fn matches_selection(&self, selection: &TranscriptionSelection) -> bool {
        &self.selection == selection
    }

    /// A 16 kHz clip of any length, with word times. The recognizer cuts it
    /// at pauses itself, so it wants the audio without a backend's padding.
    pub fn transcribe(&self, samples: &[f32]) -> Result<Transcript> {
        self.transcribe_in(samples, &self.selection.language)
    }

    /// [`Self::transcribe`] in `language` for this run only; the selected
    /// language when the model doesn't have it.
    pub fn transcribe_in(&self, samples: &[f32], language: &str) -> Result<Transcript> {
        let definition = models::definition(self.selection.model);
        let language = if definition.supports_language(language) {
            language
        } else {
            &self.selection.language
        };
        let mut transcript = hear(self.selection.model, language, |language| {
            recognize(&self.models, samples, language)
        })?;
        crate::dictation::vocabulary::correct_spellings_only(&mut transcript);
        Ok(transcript)
    }
}

/// The model in `directory`, inflated as it loads.
fn load(directory: &Path) -> Result<Models> {
    let asr = inflate(&directory.join(WEIGHTS_FILE))?;
    let vad = inflate(&directory.join(VAD_FILE))?;
    let mut models = catch_unwind(|| {
        Models::load(Files {
            asr: &asr,
            vad: &vad,
        })
    })
    .map_err(|_| eyre!("TinyASR could not read {}", directory.display()))?
    .map_err(|error| eyre!("TinyASR could not read {}: {error}", directory.display()))?;
    let cores = std::thread::available_parallelism().map_or(1, usize::from);
    models.set_threads(cores.min(MAX_THREADS));
    Ok(models)
}

fn inflate(path: &Path) -> Result<Vec<u8>> {
    let file = File::open(path).wrap_err_with(|| format!("could not open {}", path.display()))?;
    let mut bytes = Vec::new();
    flate2::read::GzDecoder::new(file)
        .take(MAX_INFLATED_BYTES + 1)
        .read_to_end(&mut bytes)
        .wrap_err_with(|| format!("could not unpack {}", path.display()))?;
    if bytes.len() as u64 > MAX_INFLATED_BYTES {
        bail!("{} is larger than a TinyASR model", path.display());
    }
    Ok(bytes)
}

/// What `recognize` writes for a clip on `model` with `language` chosen.
///
/// The Kazakh model writes the Russian and English it hears as they are, asked
/// for Kazakh. The Russian one has to be asked for English, so it is asked for
/// Russian and, unless that came out mostly in Cyrillic, for English: that
/// chose right on all of 150 Russian and 150 English FLEURS clips
/// (`android/benchmark/tinyasr`). The phone does the same (`Tiny.kt`).
fn hear(
    model: TranscriptionModelId,
    language: &str,
    recognize: impl Fn(&str) -> Result<Transcript>,
) -> Result<Transcript> {
    if model == TranscriptionModelId::TinyAsrKazakh {
        return recognize(if language == "ky" { "ky" } else { "kk" });
    }
    if !matches!(language, "ru" | "en") {
        return recognize(language);
    }
    let russian = recognize("ru")?;
    if mostly_cyrillic(&russian.text) {
        return Ok(russian);
    }
    let english = recognize("en")?;
    Ok(if english.text.is_empty() {
        russian
    } else {
        english
    })
}

fn mostly_cyrillic(text: &str) -> bool {
    let cyrillic = text
        .chars()
        .filter(|letter| matches!(letter, '\u{400}'..='\u{4ff}'))
        .count();
    let latin = text.chars().filter(char::is_ascii_alphabetic).count();
    cyrillic > 0 && cyrillic >= latin
}

/// The search width per language. FLEURS Kazakh came out better greedy (7.7%
/// WER against 8.1% with four beams), Russian better with four.
fn beam(language: &str) -> usize {
    match language {
        "kk" | "ky" => 1,
        _ => tinyasr::DEFAULT_BEAM,
    }
}

/// Recognizes the clip, once more with a greedy search when a wider one wrote
/// nothing: on a quiet recording a beam can prefer silence where the greedy
/// search still hears the words.
fn recognize(models: &Models, samples: &[f32], language: &str) -> Result<Transcript> {
    let beam = beam(language);
    let transcript = run(models, samples, language, beam)?;
    if beam > 1 && transcript.text.is_empty() {
        return run(models, samples, language, 1);
    }
    Ok(transcript)
}

/// One pass over the clip. A cancelled engine job stops it before its next
/// piece (at most 20 s of audio).
fn run(models: &Models, samples: &[f32], language: &str, beam: usize) -> Result<Transcript> {
    let cancel = crate::transcription::gguf_session::job_cancel();
    let pieces = catch_unwind(AssertUnwindSafe(|| -> Result<Vec<Vec<Word>>> {
        let mut pass = Transcription::new(models, language, beam).map_err(|error| eyre!(error))?;
        pass.push(samples);
        pass.finish();
        let mut pieces = Vec::new();
        loop {
            if cancel.as_ref().is_some_and(|cancel| cancel.is_cancelled()) {
                bail!("transcription was cancelled");
            }
            let Some(words) = pass.next() else {
                return Ok(pieces);
            };
            pieces.push(words);
        }
    }))
    .map_err(|_| eyre!("transcription failed: TinyASR stopped unexpectedly"))??;
    Ok(transcript(&pieces))
}

/// The pieces' words as one transcript: each piece a segment, and a word the
/// model joined to the one before it part of that word.
fn transcript(pieces: &[Vec<Word>]) -> Transcript {
    let milliseconds = |seconds: f32| (f64::from(seconds) * 1_000.0).round() as i64;
    let mut transcript = Transcript::default();
    for piece in pieces {
        let mut words: Vec<TranscriptSegment> = Vec::new();
        for word in piece {
            match words.last_mut() {
                Some(last) if word.join => {
                    last.text.push_str(&word.text);
                    last.end_ms = milliseconds(word.end);
                }
                _ => words.push(TranscriptSegment {
                    start_ms: milliseconds(word.start),
                    end_ms: milliseconds(word.end),
                    text: word.text.clone(),
                }),
            }
        }
        words.retain(|word| !word.text.trim().is_empty());
        let (Some(first), Some(last)) = (words.first(), words.last()) else {
            continue;
        };
        let text = words
            .iter()
            .map(|word| word.text.trim())
            .collect::<Vec<_>>()
            .join(" ");
        if !transcript.text.is_empty() {
            transcript.text.push(' ');
        }
        transcript.text.push_str(&text);
        transcript.segments.push(TranscriptSegment {
            start_ms: first.start_ms,
            end_ms: last.end_ms,
            text,
        });
        transcript.words.append(&mut words);
    }
    transcript
}

#[cfg(test)]
mod tests {
    use super::*;

    fn word(text: &str, start: f32, end: f32, join: bool) -> Word {
        Word {
            text: text.into(),
            start,
            end,
            join,
        }
    }

    #[test]
    fn pieces_become_segments_and_joined_words_one_word() {
        let heard = transcript(&[
            vec![
                word("Привет,", 0.1, 0.5, false),
                word("мир.", 0.6, 0.9, false),
            ],
            Vec::new(),
            vec![word("Қа", 2.0, 2.2, false), word("зақ", 2.2, 2.5, true)],
        ]);
        assert_eq!(heard.text, "Привет, мир. Қазақ");
        assert_eq!(heard.segments.len(), 2);
        assert_eq!(heard.words.len(), 3);
        assert_eq!(
            (heard.words[2].start_ms, heard.words[2].end_ms),
            (2000, 2500)
        );
        assert_eq!(
            (heard.segments[0].start_ms, heard.segments[0].end_ms),
            (100, 900)
        );
        assert_eq!(transcript(&[]).text, "");
    }

    #[test]
    fn each_model_is_asked_for_the_language_that_was_said() {
        use TranscriptionModelId::{TinyAsrKazakh, TinyAsrRussian};
        let heard = |model, language: &str, russian: &str, english: &str| {
            let asked = std::cell::RefCell::new(Vec::new());
            let transcript = hear(model, language, |language| {
                asked.borrow_mut().push(language.to_owned());
                let text = if language == "en" { english } else { russian };
                Ok(Transcript {
                    text: text.into(),
                    ..Default::default()
                })
            })
            .unwrap();
            (transcript.text, asked.into_inner().join(" "))
        };
        let is = |text: &str, asked: &str| (text.to_owned(), asked.to_owned());
        for language in ["ru", "en"] {
            let heard = |russian, english| heard(TinyAsrRussian, language, russian, english);
            assert_eq!(heard("Привет, Hex", "Privet"), is("Привет, Hex", "ru"));
            assert_eq!(heard("", "Hello there"), is("Hello there", "ru en"));
            assert_eq!(heard("Hello", "Hello there"), is("Hello there", "ru en"));
            assert_eq!(heard("Hello", ""), is("Hello", "ru en"));
        }
        assert_eq!(heard(TinyAsrRussian, "uk", "Привіт", "x").1, "uk");
        for language in ["kk", "ru", "en"] {
            assert_eq!(heard(TinyAsrKazakh, language, "Hello", "x").1, "kk");
        }
        assert_eq!(heard(TinyAsrKazakh, "ky", "Салам", "x").1, "ky");
    }

    #[test]
    fn kazakh_and_kyrgyz_are_searched_greedily() {
        assert_eq!([beam("kk"), beam("ky")], [1, 1]);
        assert_eq!(beam("ru"), 4);
    }

    #[test]
    fn a_damaged_model_is_an_error_not_a_crash() {
        use std::io::Write as _;
        let directory =
            std::env::temp_dir().join(format!("hex-tiny-asr-damaged-{}", std::process::id()));
        std::fs::create_dir_all(&directory).unwrap();
        assert!(load(&directory).is_err(), "nothing there");
        for file in [WEIGHTS_FILE, VAD_FILE] {
            let mut gzip = flate2::write::GzEncoder::new(
                File::create(directory.join(file)).unwrap(),
                flate2::Compression::fast(),
            );
            gzip.write_all(&[7; 4_096]).unwrap();
            gzip.finish().unwrap();
        }
        assert!(load(&directory).is_err());
        std::fs::remove_dir_all(directory).unwrap();
    }

    /// Reads real clips with an installed model:
    /// HEX_TINYASR_MODEL=<directory> HEX_TINYASR_LANGUAGE=ru \
    /// HEX_TINYASR_CLIPS=<folder of 16 kHz WAVs> \
    /// cargo test --release --bin hex tiny_asr -- --ignored --nocapture
    #[test]
    #[ignore = "needs a downloaded model and recordings"]
    fn reads_recordings() {
        let var = |name: &str| std::env::var(name).unwrap_or_else(|_| panic!("set {name}"));
        let models = load(Path::new(&var("HEX_TINYASR_MODEL"))).unwrap();
        let language = var("HEX_TINYASR_LANGUAGE");
        for entry in std::fs::read_dir(var("HEX_TINYASR_CLIPS")).unwrap() {
            let path = entry.unwrap().path();
            let mut reader = hound::WavReader::open(&path).unwrap();
            let samples: Vec<f32> = reader
                .samples::<i16>()
                .map(|sample| f32::from(sample.unwrap()) / 32_768.0)
                .collect();
            let started = Instant::now();
            let heard = recognize(&models, &samples, &language).unwrap();
            println!(
                "{}\t{} ms\t{}",
                path.file_stem().unwrap().to_string_lossy(),
                started.elapsed().as_millis(),
                heard.text
            );
            assert!(!heard.text.is_empty(), "{}", path.display());
            assert!(heard.words.is_sorted_by_key(|word| word.start_ms));
        }
    }
}
