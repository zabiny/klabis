"""Markdown table shared by the backend and frontend coverage scripts."""


def cell(covered, total):
    return f"{covered}/{total} ({100 * covered / total:.2f} %)" if total else "-"


def print_table(title, rows):
    """rows: name -> [lines covered, lines total, branches covered, branches total]"""
    print(f"| {title} | Lines before | Lines after | Lines diff "
          "| Branches before | Branches after | Branches diff |")
    print("|---|---:|---:|---:|---:|---:|---:|")
    for name, (lc, lt, bc, bt) in rows:
        print(f"| {name} | {cell(lc, lt)} | | | {cell(bc, bt)} | | |")


def add(rows, name, counts):
    rows[name] = [a + b for a, b in zip(rows.get(name, [0] * 4), counts)]


def total(rows):
    result = {}
    for counts in rows.values():
        add(result, "total", counts)
    return result.get("total", [0] * 4)
