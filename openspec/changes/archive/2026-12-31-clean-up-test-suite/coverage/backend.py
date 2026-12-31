"""Usage: python3 backend.py <backend dir>  (after a full `test` run)

Hand-written source = the file exists under src/main/java; everything else is generated.
"""
import sys
import xml.etree.ElementTree as ET
from pathlib import Path

from table import add, print_table, total

backend = Path(sys.argv[1])
report = ET.parse(backend / "build/reports/jacoco/test/jacocoTestReport.xml").getroot()


def module(package):
    parts = package.split("/")
    if parts[:2] != ["com", "klabis"]:
        return ".".join(parts)
    if len(parts) == 2:
        return "(com.klabis root)"
    if parts[2] == "common":
        return f"common.{parts[3]}" if len(parts) > 3 else "common (root)"
    return parts[2]


def counts(element):
    by_type = {c.get("type"): c for c in element.findall("counter")}
    result = []
    for kind in ("LINE", "BRANCH"):
        counter = by_type.get(kind)
        covered = int(counter.get("covered")) if counter is not None else 0
        missed = int(counter.get("missed")) if counter is not None else 0
        result += [covered, covered + missed]
    return result


hand_written, generated = {}, {}
for package in report.findall("package"):
    for source in package.findall("sourcefile"):
        path = backend / "src/main/java" / package.get("name") / source.get("name")
        add(hand_written if path.exists() else generated, module(package.get("name")), counts(source))

print_table("Module", sorted(hand_written.items()))
print()
print_table("Total", [
    ("**hand-written**", total(hand_written)),
    ("generated", total(generated)),
    ("all (JaCoCo report total)", counts(report)),
])
