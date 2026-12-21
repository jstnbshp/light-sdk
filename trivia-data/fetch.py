"""Downloads every verified multiple-choice question from Open Trivia DB (CC BY-SA 4.0).

Usage: python3 fetch.py raw.json    (about 15 minutes: the API allows one call per 5 seconds)
"""
import json, sys, time, urllib.request
from urllib.parse import unquote

BASE = "https://opentdb.com/"

def call(path):
    for attempt in range(6):
        time.sleep(5.3)
        try:
            with urllib.request.urlopen(BASE + path, timeout=30) as r:
                d = json.load(r)
            if d.get("response_code") != 5:  # 5 = too many requests
                return d
        except Exception as e:
            print("retry", e, flush=True)
            time.sleep(5 * (attempt + 1))
    raise SystemExit("gave up on " + path.split("&token")[0])

# The token makes the API hand out each question once.
token = call("api_token.php?command=request")["token"]
out = []
for c in call("api_category.php")["trivia_categories"]:
    before = len(out)
    counts = call(f"api_count.php?category={c['id']}")["category_question_count"]
    for diff in ("easy", "medium", "hard"):
        # Counts include true/false questions, so fetch both kinds and keep one.
        left = counts[f"total_{diff}_question_count"]
        while left > 0:
            size = min(50, left)
            d = call(f"api.php?amount={size}&category={c['id']}&difficulty={diff}&encode=url3986&token={token}")
            if d["response_code"] != 0:
                print("MISSED", c["name"], diff, left, "code", d["response_code"], flush=True)
                break
            left -= size
            for q in d["results"]:
                if q["type"] == "multiple":
                    out.append({"category": unquote(q["category"]), "difficulty": q["difficulty"],
                                "question": unquote(q["question"]), "correct": unquote(q["correct_answer"]),
                                "wrong": [unquote(x) for x in q["incorrect_answers"]]})
    print(c["name"], len(out) - before, "multiple choice of", counts["total_question_count"], flush=True)
    with open(sys.argv[1], "w") as f:
        json.dump(out, f, ensure_ascii=False)
print("DONE", len(out))
