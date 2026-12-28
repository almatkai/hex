//! Recognizes WAV clips the way a dictation does, for android/benchmark/tinyasr:
//!
//!   clips MODEL.tzf silero_vad.onnx LANG BEAM THREADS LIST.tsv [HINT...] > out.tsv
//!
//! LIST.tsv has "id<TAB>path" lines, 16 kHz mono PCM16. Prints "id<TAB>audio s<TAB>decode s<TAB>text".
use std::time::Instant;

/// A PCM16 mono 16 kHz WAV's samples.
fn samples(path: &str) -> Vec<f32> {
    let bytes = std::fs::read(path).expect(path);
    assert!(bytes.starts_with(b"RIFF") && &bytes[8..12] == b"WAVE", "{path}: not a WAV");
    let mut at = 12;
    while at + 8 <= bytes.len() {
        let size = u32::from_le_bytes(bytes[at + 4..at + 8].try_into().unwrap()) as usize;
        let body = &bytes[at + 8..(at + 8 + size).min(bytes.len())];
        if &bytes[at..at + 4] == b"fmt " {
            assert_eq!((body[0], body[2], &body[4..8], body[14]), (1, 1, &16_000u32.to_le_bytes()[..], 16), "{path}: not PCM16 mono 16 kHz");
        } else if &bytes[at..at + 4] == b"data" {
            return body.chunks_exact(2).map(|s| f32::from(i16::from_le_bytes([s[0], s[1]])) / 32768.0).collect();
        }
        at += 8 + size + (size & 1);
    }
    panic!("{path}: no audio");
}

fn main() {
    let args: Vec<String> = std::env::args().skip(1).collect();
    let [model, vad, lang, beam, threads, list, hints @ ..] = args.as_slice() else {
        panic!("clips MODEL VAD LANG BEAM THREADS LIST [HINT...]");
    };
    let mut models = tinyasr::Models::load_file(model, vad).expect("model");
    models.set_threads(threads.parse().unwrap());
    let hints: Vec<&str> = hints.iter().map(String::as_str).collect();
    for line in std::fs::read_to_string(list).unwrap().lines() {
        let (id, path) = line.split_once('\t').expect("id<TAB>path");
        let pcm = samples(path);
        let started = Instant::now();
        let text = hextiny::dictate(&models, lang, &pcm, beam.parse().unwrap(), &hints, &|| false).expect("recognized");
        println!("{id}\t{:.2}\t{:.3}\t{}", pcm.len() as f32 / 16_000.0, started.elapsed().as_secs_f32(), text.replace('\n', " "));
    }
}
