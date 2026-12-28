# TinyASR against Whisper small, Russian and Kazakh

The same 150 recordings per language from [FLEURS](https://huggingface.co/datasets/google/fleurs)' test split (CC BY 4.0; people reading sentences aloud, 13.7 s on average), through the engines as the Android app decodes with them: TinyASR with a beam of 4 for Russian and greedy for Kazakh, Whisper small Q5_1 through `HEX_APP=1`.

| | Russian WER | Russian CER | Kazakh WER | Kazakh CER | Download |
| --- | ---: | ---: | ---: | ---: | ---: |
| TinyASR | **6.70%** | **1.82%** | **7.95%** | **2.26%** | 33 MB, 38 MB |
| Whisper small Q5_1 | 12.15% | 3.41% | 76.01% | 23.15% | 190 MB |

No engine left a recording empty. Text is compared lowercased, without punctuation and with ё as е. Numbers a reference writes as digits count as errors for an engine that writes words, and the other way round.

Each model on the languages it isn't named for, since **Model on this phone** gives a picked one every dictation. 150 English test recordings of the same FLEURS split (`en_us`), and the 150 Russian ones above:

| Asked for | Russian WER | English WER | Empty, Russian and English |
| --- | ---: | ---: | ---: |
| KK-KY, Kazakh, greedy (as the app does) | 13.47% | 26.50% | 0, 4 |
| EN-RU-UK, Russian | 6.70% | 46.91% | 0, 50 |
| EN-RU-UK, English | 99.90% | 7.99% | 59, 0 |
| EN-RU-UK, Russian, then English unless that came out mostly in Cyrillic (as the app does) | **6.70%** | **7.99%** | 0, 0 |

The last row chose the right language for all 300. KK-KY kept Kazakh, Russian and English apart in one of two recordings joined from the three; in the other it dropped the English end. Two are too few to say how often.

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