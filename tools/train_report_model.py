"""Trains the model that reads a typed report and suggests the problem type.

    pip install numpy
    python tools/train_report_model.py

Method: words, word pairs and 3-4 letter pieces -> TF-IDF -> softmax (multinomial logistic) regression,
trained by gradient descent. Letter pieces let it cope with typos and with Malay word endings.

Data: tools/report_text/phrases.txt is SYNTHETIC. The phrases were written for training, then repeated
with random campus places, greetings and typos. They are not real student reports.
Each result below is measured on phrases the model did not train on:
  - 5-fold cross-validation, keeping every copy of a phrase in the same fold
  - tools/report_text/exam.txt, separate sentences that are only used for scoring

Writes app/src/main/assets/report_model.json and tools/report_text/results.txt.
"""
import json
import math
import random
import re
from pathlib import Path

import numpy as np

HERE = Path(__file__).parent
DATA = HERE / "report_text"
MODEL = HERE.parent / "app/src/main/assets/report_model.json"
COPIES = 12
THRESHOLD = 0.5  # below this the app says "No suggestion yet"

PLACES = ["library", "faculty", "DK1", "level 2", "block A", "KK12", "the cafe", "FSKTM", "the lab", "the hall",
          "tutorial room", "main building", "surau", "the office", "my class", "bus stop", "corridor", "perpustakaan",
          "kolej", "fakulti", "bilik kuliah", "engineering", "lecture hall", "the gym"]
STARTS = ["", "", "", "", "hi, ", "please help, ", "hello ", "tolong, ", "urgent: ", "i think ", "excuse me "]
ENDS = ["", "", "", "", " please fix", " since yesterday", " again", " today", " tolong baiki", " pls", " for a week"]


def features(text):
    """Must stay identical to ReportTextClassifier.features in the app."""
    words = re.findall(r"[a-z0-9]+", text.lower().replace("'", ""))
    found = {"w:" + w for w in words}
    found |= {f"p:{a} {b}" for a, b in zip(words, words[1:])}
    for w in words:
        padded = f"<{w}>"
        for n in (3, 4):
            found |= {"c:" + padded[i:i + n] for i in range(len(padded) - n + 1)}
    return found


def read_phrases():
    label, rows = None, []
    for line in (DATA / "phrases.txt").read_text(encoding="utf-8").splitlines():
        line = line.strip()
        if line.startswith("["):
            label = line[1:-1]
        elif line and not line.startswith("#"):
            rows.append((line, label))
    return rows


def read_exam():
    lines = (DATA / "exam.txt").read_text(encoding="utf-8").splitlines()
    return [tuple(reversed(x.split("|", 1))) for x in lines if "|" in x and not x.startswith("#")]


def typo(text, rng):
    i = rng.randrange(1, max(2, len(text) - 1))
    if rng.random() < 0.5:
        return text[:i] + text[i + 1:]
    return text[:i] + text[i:i + 2][::-1] + text[i + 2:]


def expand(phrase, rng):
    copies = [phrase]
    for _ in range(COPIES - 1):
        text = phrase
        if rng.random() < 0.5:
            text += rng.choice([" in ", " at ", " di ", " near "]) + rng.choice(PLACES)
        text = rng.choice(STARTS) + text + rng.choice(ENDS)
        copies.append(typo(text, rng) if rng.random() < 0.25 else text)
    return copies


def train(rows, labels, seed=0):
    rng = random.Random(seed)
    texts, y = [], []
    for phrase, label in rows:
        for text in expand(phrase, rng):
            texts.append(features(text))
            y.append(labels.index(label))
    counts = {}
    for found in texts:
        for f in found:
            counts[f] = counts.get(f, 0) + 1
    vocabulary = {f: i for i, f in enumerate(sorted(f for f, c in counts.items() if c >= 4))}
    idf = np.array([math.log((1 + len(texts)) / (1 + counts[f])) + 1 for f in vocabulary])
    x = np.stack([vector(t, vocabulary, idf) for t in texts])
    target = np.eye(len(labels))[y]
    target /= target.sum(axis=0) * len(labels)  # every problem type counts equally
    w, b = np.zeros((x.shape[1], len(labels))), np.zeros(len(labels))
    mw, vw, mb, vb = np.zeros_like(w), np.zeros_like(w), np.zeros_like(b), np.zeros_like(b)
    weight = target.sum(axis=1, keepdims=True)
    for step in range(1, 401):  # Adam
        error = softmax(x @ w + b) * weight - target
        gw, gb = x.T @ error + 2e-5 * w, error.sum(axis=0)
        mw, vw = 0.9 * mw + 0.1 * gw, 0.999 * vw + 0.001 * gw ** 2
        mb, vb = 0.9 * mb + 0.1 * gb, 0.999 * vb + 0.001 * gb ** 2
        fix1, fix2 = 1 - 0.9 ** step, 1 - 0.999 ** step
        w -= 0.05 * (mw / fix1) / (np.sqrt(vw / fix2) + 1e-8)
        b -= 0.05 * (mb / fix1) / (np.sqrt(vb / fix2) + 1e-8)
    return vocabulary, idf, w, b


def vector(found, vocabulary, idf):
    v = np.zeros(len(vocabulary))
    for f in found:
        if f in vocabulary:
            v[vocabulary[f]] = idf[vocabulary[f]]
    return v / (np.linalg.norm(v) or 1)


def softmax(z):
    e = np.exp(z - z.max(axis=1, keepdims=True))
    return e / e.sum(axis=1, keepdims=True)


def predict(model, texts):
    vocabulary, idf, w, b = model
    return softmax(np.stack([vector(features(t), vocabulary, idf) for t in texts]) @ w + b)


def main():
    rows = read_phrases()
    labels = list(dict.fromkeys(label for _, label in rows))
    out = [f"{len(rows)} phrases, {len(rows) * COPIES} training sentences, {len(labels)} classes"]

    order = list(range(len(rows)))
    random.Random(1).shuffle(order)
    right = 0
    for fold in range(5):
        held = set(order[fold::5])
        model = train([r for i, r in enumerate(rows) if i not in held], labels, fold)
        tests = [rows[i] for i in sorted(held)]
        best = predict(model, [t for t, _ in tests]).argmax(axis=1)
        right += sum(labels[k] == label for k, (_, label) in zip(best, tests))
    out.append(f"Cross-validation accuracy: {right}/{len(rows)} = {right / len(rows):.1%}")

    model = train(rows, labels)
    exam = read_exam()
    p = predict(model, [t for t, _ in exam])
    best = p.argmax(axis=1)
    good = sum(labels[k] == label for k, (_, label) in zip(best, exam))
    out.append(f"Exam accuracy: {good}/{len(exam)} = {good / len(exam):.1%}")
    # What the student sees: no suggestion when the model is unsure or says OTHER.
    shown = [labels[k] if q[k] >= THRESHOLD and labels[k] != "OTHER" else None for k, q in zip(best, p)]
    correct = sum(s == label for s, (_, label) in zip(shown, exam) if s)
    out.append(f"Suggestions shown on exam: {sum(s is not None for s in shown)}, of which correct: {correct}")
    out.append("\nPer class on exam (correct/total):")
    for i, label in enumerate(labels):
        mine = [k for k, (_, l) in zip(best, exam) if l == label]
        out.append(f"  {label}: {mine.count(i)}/{len(mine)}")
    out.append("\nMistakes and unsure answers on exam:")
    for (text, label), k, q in zip(exam, best, p):
        if labels[k] != label or q[k] < THRESHOLD:
            out.append(f"  '{text}' is {label}, model said {labels[k]} ({q[k]:.0%})")

    vocabulary, idf, w, b = model
    MODEL.write_text(json.dumps({
        "labels": labels, "threshold": THRESHOLD, "bias": [round(float(v), 3) for v in b],
        "terms": {f: [round(float(idf[i]), 3)] + [round(float(v), 2) for v in w[i]] for f, i in vocabulary.items()},
    }, separators=(",", ":")), encoding="utf-8")
    out.append(f"\nModel: {len(vocabulary)} terms, {MODEL.stat().st_size / 1000:.0f} KB")
    text = "\n".join(out)
    (DATA / "results.txt").write_text(text + "\n", encoding="utf-8")
    print(text)


if __name__ == "__main__":
    main()
