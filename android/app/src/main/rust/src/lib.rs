//! TinyASR for Hex's Russian and Kazakh dictation, as a C interface for cpp/hextiny.cpp.
//!
//! A panic in the recognizer is caught here: the call reports a failure and the dictation goes to the standard model.

use std::ffi::{CStr, c_char, c_void};
use std::panic::{AssertUnwindSafe, catch_unwind};

use tinyasr::{Models, Transcription};

/// Recognizes `pcm` (16 kHz mono) in `lang`, piece by piece; `stop` is asked before each piece (at most 20 s of audio).
/// `None` when stopped or when the model doesn't have the language.
pub fn recognize(models: &Models, lang: &str, pcm: &[f32], beam: usize, hints: &[&str], stop: &dyn Fn() -> bool) -> Option<String> {
    let mut run = Transcription::new(models, lang, beam).ok()?;
    if !hints.is_empty() {
        run.set_context_phrases(hints, 0.0);
    }
    run.push(pcm);
    run.finish();
    let mut text = String::new();
    loop {
        if stop() {
            return None;
        }
        let Some(words) = run.next() else { break };
        for word in words {
            if !text.is_empty() && !word.join {
                text.push(' ');
            }
            text.push_str(&word.text);
        }
    }
    Some(text)
}

/// [`recognize`], once more with a greedy search when a beam search wrote nothing: on a quiet recording a beam can
/// prefer silence where the greedy search still hears the words.
pub fn dictate(models: &Models, lang: &str, pcm: &[f32], beam: usize, hints: &[&str], stop: &dyn Fn() -> bool) -> Option<String> {
    let text = recognize(models, lang, pcm, beam, hints, stop)?;
    if beam > 1 && text.trim().is_empty() {
        return recognize(models, lang, pcm, 1, &[], stop);
    }
    Some(text)
}

/// # Safety
/// `p` is null or a NUL-terminated string that outlives the result.
unsafe fn text<'a>(p: *const c_char) -> Option<&'a str> {
    // SAFETY: the caller's contract.
    if p.is_null() { None } else { unsafe { CStr::from_ptr(p) }.to_str().ok() }
}

/// The models at `asr` (.tzf) and `vad` (silero_vad.onnx), or null.
///
/// # Safety
/// Both are NUL-terminated paths.
#[unsafe(no_mangle)]
pub unsafe extern "C" fn hextiny_load(asr: *const c_char, vad: *const c_char, threads: u32) -> *mut Models {
    // SAFETY: the caller's contract.
    let (Some(asr), Some(vad)) = (unsafe { text(asr) }, unsafe { text(vad) }) else {
        return std::ptr::null_mut();
    };
    catch_unwind(|| {
        let mut models = Models::load_file(asr, vad).ok()?;
        models.set_threads(threads as usize);
        Some(Box::into_raw(Box::new(models)))
    })
    .ok()
    .flatten()
    .unwrap_or(std::ptr::null_mut())
}

/// # Safety
/// `models` is null or came from [`hextiny_load`], and nothing uses it any more.
#[unsafe(no_mangle)]
pub unsafe extern "C" fn hextiny_free(models: *mut Models) {
    if !models.is_null() {
        // SAFETY: the caller's contract.
        let models = unsafe { Box::from_raw(models) };
        let _ = catch_unwind(AssertUnwindSafe(|| drop(models)));
    }
}

/// Recognizes `count` samples and hands the UTF-8 text to `write`. Returns whether it finished: false when `stop` said
/// so, or when it failed.
///
/// # Safety
/// `models` came from [`hextiny_load`]; `lang` and the `hint_count` strings at `hints` are NUL-terminated; `pcm` has
/// `count` samples; `stop` and `write` may be called with `user` until this returns.
#[unsafe(no_mangle)]
pub unsafe extern "C" fn hextiny_decode(
    models: *const Models,
    lang: *const c_char,
    pcm: *const f32,
    count: usize,
    beam: u32,
    hints: *const *const c_char,
    hint_count: usize,
    stop: extern "C" fn(*mut c_void) -> bool,
    write: extern "C" fn(*mut c_void, *const u8, usize),
    user: *mut c_void,
) -> bool {
    // SAFETY: the caller's contract.
    let (Some(models), Some(lang)) = (unsafe { models.as_ref() }, unsafe { text(lang) }) else {
        return false;
    };
    if pcm.is_null() || count == 0 {
        return false;
    }
    // SAFETY: the caller's contract.
    let pcm = unsafe { std::slice::from_raw_parts(pcm, count) };
    let hints: Vec<&str> = if hints.is_null() {
        Vec::new()
    } else {
        // SAFETY: the caller's contract.
        unsafe { std::slice::from_raw_parts(hints, hint_count) }.iter().filter_map(|&hint| unsafe { text(hint) }).collect()
    };
    let result = catch_unwind(AssertUnwindSafe(|| dictate(models, lang, pcm, beam.max(1) as usize, &hints, &|| stop(user))));
    let Ok(Some(text)) = result else { return false };
    write(user, text.as_ptr(), text.len());
    true
}
