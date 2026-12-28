# TinyASR (vendored)

The library source of [dkaraush/tinyasr](https://github.com/dkaraush/tinyasr) at
commit `39021c5372df3d311c9968583c60331e03ab097b` (23 December 2026):
`src/`, `include/` and `LICENSE` unmodified, and `Cargo.toml` with the lint
tables at its end added (28 December 2026). `rustfmt.toml` is Hex's. It is vendored because the
upstream repository carries every model (over 1 GB), and the version on
crates.io (0.1.0) is older than the code Hex was tested with.

**Licence: GPL-3.0-or-later** (`LICENSE`), unlike Hex's own MIT source. A Hex
binary that contains it is distributed under GPL-3.0; see
[`THIRD_PARTY_NOTICES.md`](../../THIRD_PARTY_NOTICES.md).

The models are not here. Hex downloads them from TinyASR's own Hugging Face
repository, [TelegramMessenger/TinyASR](https://huggingface.co/TelegramMessenger/TinyASR),
pinned by revision, size and SHA-256.

To update: replace those four from a newer commit, add the lint tables back, change the commit
here and in `THIRD_PARTY_NOTICES.md`, and rerun `android/benchmark/tinyasr`.
