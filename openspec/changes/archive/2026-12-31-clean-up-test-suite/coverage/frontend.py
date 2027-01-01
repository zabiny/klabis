"""Usage: python3 frontend.py <coverage-summary.json>

Test files are dropped here because the coverage config of the project does not exclude them.
"""
import json
import re
import sys

from table import add, print_table, total

TEST_FILE = re.compile(r"\.(test|spec)\.tsx?$")
GENERATED = {"api/halTypes.ts"}

with open(sys.argv[1]) as file:
    report = json.load(file)

hand_written, generated, tests = {}, {}, {}
for path, data in report.items():
    if path == "total":
        continue
    relative = path.split("/frontend/src/", 1)[1]
    directory = relative.split("/")[0] if "/" in relative else "(files in src)"
    counts = [data["lines"]["covered"], data["lines"]["total"],
              data["branches"]["covered"], data["branches"]["total"]]
    target = tests if TEST_FILE.search(relative) else generated if relative in GENERATED else hand_written
    add(target, directory, counts)

everything = report["total"]
print_table("Directory of `src`", sorted(hand_written.items()))
print()
print_table("Total", [
    ("**hand-written**", total(hand_written)),
    ("generated (`api/halTypes.ts`)", total(generated)),
    ("test files", total(tests)),
    ("all (Vitest total)", [everything["lines"]["covered"], everything["lines"]["total"],
                            everything["branches"]["covered"], everything["branches"]["total"]]),
])
