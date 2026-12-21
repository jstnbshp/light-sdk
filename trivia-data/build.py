"""Turns fetch.py's raw download into the question file the tool ships.

Usage: python3 build.py raw.json ../tool/src/main/assets/questions.json
"""
import collections, hashlib, json, re, sys

NAMES = {
    "Entertainment: Japanese Anime & Manga": "Anime & Manga",
    "Entertainment: Cartoon & Animations": "Cartoons",
    "Entertainment: Musicals & Theatres": "Musicals & Theatre",
    "Science: Mathematics": "Math",
}
# Answers that change over time go stale on a phone that never updates them.
DATED = re.compile(r"\b(currently|current|as of|to date|so far|most recent|latest|this year|upcoming)\b", re.I)
# "None of the above" makes no sense once the options are shuffled.
ABOVE = re.compile(r"\b(all|none|both) of the above\b", re.I)
MAX_QUESTION, MAX_ANSWER = 220, 70  # longer ones don't fit the small screen well
STOP = set("the a an of in on is was are were what which who whom whose how when where to for and by did does do name this that these following from with it its as at".split())

def tidy(s): return re.sub(r"\s+", " ", s).strip()
def squash(s): return re.sub(r"[\W_]+", "", s.lower())
def words(s): return {w for w in re.findall(r"\w+", s.lower()) if w not in STOP}

raw = json.load(open(sys.argv[1]))
dropped, seen, by_answer = collections.Counter(), set(), collections.defaultdict(list)
cats = collections.defaultdict(list)
for q in raw:
    text = tidy(q["question"])
    answers = [tidy(a) for a in [q["correct"], *q["wrong"]]]
    key = squash(text)
    if len(answers) != 4 or len(set(answers)) != 4 or not all(answers) or not key:
        dropped["malformed"] += 1
    elif any(map(ABOVE.search, answers)):
        dropped["none of the above"] += 1
    elif DATED.search(text):
        dropped["goes stale"] += 1
    elif len(text) > MAX_QUESTION or max(map(len, answers)) > MAX_ANSWER:
        dropped["too long"] += 1
    elif key in seen:
        dropped["exact repeat"] += 1
    else:
        # The same fact asked twice: same right answer, nearly the same words.
        w, answer = words(text), squash(answers[0])
        if any(len(w & o) >= 0.75 * len(w | o) for o in by_answer[answer]):
            dropped["reworded repeat"] += 1
            continue
        seen.add(key)
        by_answer[answer].append(w)
        name = NAMES.get(q["category"]) or q["category"].split(": ")[-1]
        cats[name].append({"id": hashlib.sha256(key.encode()).hexdigest()[:8], "level": q["difficulty"],
                           "text": text, "answers": answers})

out = {"source": "Open Trivia DB, https://opentdb.com", "license": "CC BY-SA 4.0",
       "changes": "Multiple-choice only; dated, overlong and repeated questions removed; categories renamed.",
       "categories": {k: sorted(v, key=lambda q: q["id"]) for k, v in sorted(cats.items())}}
with open(sys.argv[2], "w") as f:
    json.dump(out, f, ensure_ascii=False, separators=(",", ":"))
for k, v in out["categories"].items():
    print(f"{len(v):5}  {k}")
print(sum(map(len, cats.values())), "kept;", dict(dropped))
