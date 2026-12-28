"""prepare.py FLEURS_DIR OUT: FLEURS test WAVs (32-bit float) as the PCM16 files native.cpp and clips.rs read.

FLEURS_DIR holds <config>/test/*.wav and <config>.refs.tsv (file name, reference). OUT gets wavs/<lang>-<name>.wav,
<lang>.list for each and refs.tsv."""
import array, pathlib, struct, sys

src, out = map(pathlib.Path, sys.argv[1:3])
(out / "wavs").mkdir(parents=True, exist_ok=True)
with open(out / "refs.tsv", "w", encoding="utf-8") as refs:
    for config, lang in (("ru_ru", "ru"), ("kk_kz", "kk")):
        text = dict(l.rstrip("\n").split("\t")[:2] for l in open(src / f"{config}.refs.tsv", encoding="utf-8-sig"))
        ids = []
        for path in sorted((src / config / "test").glob("*.wav")):
            data = path.read_bytes()
            at, fmt, body = 12, None, None
            while at + 8 <= len(data):
                size = struct.unpack_from("<I", data, at + 4)[0]
                chunk = data[at + 8:at + 8 + size]
                if data[at:at + 4] == b"fmt ":
                    fmt = struct.unpack_from("<HHIIHH", chunk)
                elif data[at:at + 4] == b"data":
                    body = chunk
                at += 8 + size + size % 2
            assert fmt and body and fmt[:3] == (3, 1, 16000) and fmt[5] == 32, path
            pcm = array.array("h", (max(-32768, min(32767, round(x * 32768))) for x in array.array("f", body)))
            name = f"{lang}-{path.stem}"
            head = struct.pack("<4sI4s4sIHHIIHH4sI", b"RIFF", 36 + 2 * len(pcm), b"WAVE", b"fmt ", 16, 1, 1, 16000, 32000, 2, 16, b"data", 2 * len(pcm))
            (out / "wavs" / f"{name}.wav").write_bytes(head + pcm.tobytes())
            refs.write(f"{name}\t{lang}\t{text.get(path.name) or text[path.stem]}\n")
            ids.append(name)
        (out / f"{lang}.whisper.list").write_text("".join(f"{i} {lang}\n" for i in ids))
        (out / f"{lang}.tiny.list").write_text("".join(f"{i}\twavs/{i}.wav\n" for i in ids))
        print(lang, len(ids))