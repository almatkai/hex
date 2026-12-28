"""score.py refs.tsv OUTPUT.tsv...: WER, CER, empty clips and median decode time per engine and language.

Text is lowercased, punctuation is dropped and ё counts as е. Reads clips.rs's output (id, audio s, decode s, text) and
native.cpp's (id, wall ms, CPU ms, load ms, RSS, text). Every engine must have recognized the same clips."""
import re, statistics, sys, unicodedata


def words(text):
    text = unicodedata.normalize("NFC", text).lower().replace("ё", "е")
    return re.sub(r"[^\w\s]|_", " ", text).split()


def edits(a, b):
    prev = list(range(len(b) + 1))
    for i, x in enumerate(a, 1):
        cur = [i]
        for j, y in enumerate(b, 1):
            cur.append(min(prev[j] + 1, cur[j - 1] + 1, prev[j - 1] + (x != y)))
        prev = cur
    return prev[-1]


refs = {}
for line in open(sys.argv[1], encoding="utf-8"):
    name, lang, text = line.rstrip("\n").split("\t")
    refs[name] = (lang, text)
sets = {}
for path in sys.argv[2:]:
    rows = [line.rstrip("\n").split("\t") for line in open(path, encoding="utf-8")]
    rows = [row for row in rows if row[0] in refs]
    lang = refs[rows[0][0]][0]
    ids = [row[0] for row in rows]
    assert len(set(ids)) == len(ids) and sets.setdefault(lang, set(ids)) == set(ids), f"{path}: other clips"
    we = wn = ce = cn = empty = 0
    times = []
    for row in rows:
        ref, hyp = words(refs[row[0]][1]), words(row[-1])
        we, wn = we + edits(ref, hyp), wn + len(ref)
        ce, cn = ce + edits(" ".join(ref), " ".join(hyp)), cn + len(" ".join(ref))
        empty += not hyp
        times.append(float(row[2]) * 1000 if len(row) == 4 else float(row[1]))
    print(f"{path}\t{lang}\t{len(rows)} clips\tWER {100 * we / wn:.2f}%\tCER {100 * ce / cn:.2f}%\tempty {empty}\tmedian {statistics.median(times):.0f} ms")