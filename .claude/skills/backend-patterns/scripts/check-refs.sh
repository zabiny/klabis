#!/usr/bin/env bash
# Detects skill references that drifted from the code:
#   1. `ClassName` in backticks that occurs nowhere in backend/src or docs/openapi/spec
#   2. `ClassName.method` / `ClassName#method` where ClassName.java exists but has no such member
#   3. `some-file.md` links that do not resolve inside the skill
# Names that are intentionally absent (framework types, placeholders) go into check-refs.allow.
# Exit code 1 when anything is reported.
set -euo pipefail
export LC_ALL=C

skill_dir="$(cd "$(dirname "${BASH_SOURCE[0]}")/.." && pwd)"
repo_root="$(cd "$skill_dir/../../.." && pwd)"
allow_file="$skill_dir/scripts/check-refs.allow"
docs=("$skill_dir/SKILL.md" "$skill_dir"/references/*.md)
src_dirs=("$repo_root/backend/src" "$repo_root/docs/openapi/spec")

tmp="$(mktemp -d)"
trap 'rm -rf "$tmp"' EXIT

grep -v '^\s*\(#\|$\)' "$allow_file" > "$tmp/allow" || true
grep -ohE '`[^`]+`' "${docs[@]}" | grep -v '<' > "$tmp/code_spans" || true

findings="$tmp/findings"
: > "$findings"
report() { echo "$1" >> "$findings"; }

grep -rIhoE '\b[A-Z][A-Za-z0-9]+\b' "${src_dirs[@]}" | sort -u > "$tmp/known"
grep -oE '(^|[^*A-Za-z0-9])@?[A-Z][a-z0-9]+([A-Z][A-Za-z0-9]*)+\b' "$tmp/code_spans" \
    | sed -E 's/^[^A-Z]*//' | sort -u > "$tmp/classes"
comm -23 "$tmp/classes" "$tmp/known" | grep -vxEf "$tmp/allow" \
    | while read -r c; do report "unknown class: $c"; done || true

grep -oP '\b[A-Z][A-Za-z0-9]+[.#][a-z][A-Za-z0-9]*\b(?!\*)' "$tmp/code_spans" | sort -u \
    | while IFS='.#' read -r cls member; do
        files="$(find "$repo_root/backend/src" -name "$cls.java")"
        [ -n "$files" ] || continue
        # shellcheck disable=SC2086
        grep -qw "$member" $files || report "unknown member: $cls.$member"
    done || true

grep -ohE '`[a-z0-9-]+\.md`' "${docs[@]}" | tr -d '`' | sort -u \
    | while read -r md; do
        [ -f "$skill_dir/references/$md" ] || [ -f "$skill_dir/$md" ] || report "missing reference: $md"
    done || true

if [ -s "$findings" ]; then
    cat "$findings"
    exit 1
fi
echo "check-refs: OK"
