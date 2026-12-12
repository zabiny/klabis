#!/usr/bin/env bash
cmd=$(jq -r '.tool_input.command // empty')
echo "$cmd" | grep -qE '(^|[;&|[:space:]])git[[:space:]]+(-[^[:space:]]+[[:space:]]+[^[:space:]]+[[:space:]]+)*push([[:space:]]|$)' || exit 0

cd "${CLAUDE_PROJECT_DIR:-.}" || exit 0
base=$(git rev-parse --verify -q '@{u}' || git rev-parse --verify -q origin/main) || exit 0
range="$base..HEAD"
static=backend/src/main/resources/static

f=$(git log -1 --format=%H "$range" -- frontend/src)
[ -z "$f" ] && exit 0

s=$(git log -1 --format=%H "$range" -- "$static")
if [ -n "$s" ] && { [ "$s" = "$f" ] || git merge-base --is-ancestor "$f" "$s"; }; then
  exit 0
fi

{
  echo "Push zablokován: poslední změna frontend/src ($(git log -1 --format='%h %s' "$f")) nemá v pushovaných commitech stejný nebo novější commit s bundlem v $static."
  echo "Spusť 'cd frontend && npm run publish-frontend-resources', zkontroluj git status (vč. index.html) a bundle zacommituj, pak push zopakuj."
} >&2
exit 2
