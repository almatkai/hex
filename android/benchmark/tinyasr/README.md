# TinyASR against Whisper small, Russian and Kazakh

The same 150 recordings per language from [FLEURS](https://huggingface.co/datasets/google/fleurs)' test split (CC BY 4.0; people reading sentences aloud, 13.7 s on average), through the engines as the Android app decodes with them: TinyASR with a beam of 4 for Russian and greedy for Kazakh, Whisper small Q5_1 through `HEX_APP=1`.

| | Russian WER | Russian CER | Kazakh WER | Kazakh CER | Download |
| --- | ---: | ---: | ---: | ---: | ---: |
| TinyASR | **6.70%** | **1.82%** | **7.95%** | **2.26%** | 33 MB, 38 MB |
| Whisper small Q5_1 | 12.15% | 3.41% | 76.01% | 23.15% | 190 MB |

No engine left a recording empty. Text is compared lowercased, without punctuation and with ё as е. Numbers a reference writes as digits count as errors for an engine that writes words, and the other way round.

Median time per recording, 4 threads on an otherwise idle Apple M5 Pro, every 12th recording (13 per language). These are a Mac's times: read the ratios, not what a phone takes. No phone was measured.

| | Russian | Kazakh |
| --- | ---: | ---: |
| TinyASR | **90 ms** | **193 ms** |
| Whisper small Q5_1 | 2,700 ms | 3,488 ms |

FLEURS is read speech in quiet rooms. It says nothing about noise, accents, mixed Russian and Kazakh, or spontaneous speech.

## Reproduce

1. Download `ru_ru` and `kk_kz` from FLEURS at one revision. Put 150 test recordings of each (the table's are whichever 150 were picked once, before any was transcribed) in `FLEURS/<config>/test/` and their names and transcriptions, tab-separated, in `FLEURS/<config>.refs.tsv`. Then `python3 prepare.py FLEURS OUT`.
2. In `android/app/src/main/rust`, `cargo build --release --example clips`. From `OUT`, with the unpacked files that [ModelStore](../../app/src/main/java/ly/anoma/hex/speech/ModelStore.kt) pins: `clips en-ru-uk.tzf silero_vad.onnx ru 4 4 ru.tiny.list > tiny-ru.tsv` and `clips kk-ky.tzf silero_vad.onnx kk 1 4 kk.tiny.list > tiny-kk.tsv`.
3. Build [native.cpp](../native.cpp) as `whisperbench` (see the [benchmark](../README.md)). From `OUT`: `HEX_APP=1 whisperbench ggml-small-q5_1.bin 4 ru.whisper.list > small-ru.tsv`, and the same for `kk`.
4. `python3 score.py OUT/refs.tsv OUT/tiny-ru.tsv OUT/small-ru.tsv`, and the same for `kk`.