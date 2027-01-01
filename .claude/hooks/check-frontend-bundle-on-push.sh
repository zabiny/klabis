#!/usr/bin/env bash
input=$(cat)
cmd=$(jq -r '.tool_input.command // empty' <<<"$input")
echo "$cmd" | grep -qE '(^|[;&|[:space:]])git[[:space:]]+(-[^[:space:]]+[[:space:]]+[^[:space:]]+[[:space:]]+)*push([[:space:]]|$)' || exit 0

# Check the checkout the push runs in (a worktree pushes its own branch), not the project root.
dir=$(jq -r '.cwd // empty' <<<"$input")
dir=${dir:-${CLAUDE_PROJECT_DIR:-.}}
c=$(echo "$cmd" | grep -oE 'git[[:space:]]+-C[[:space:]]+[^[:space:];&|]+' | head -1 | awk '{print $3}')
[ -n "$c" ] && { [[ $c = /* ]] && dir=$c || dir=$dir/$c; }
cd "$dir" || exit 0
base=$(git rev-parse --verify -q '@{u}' || git rev-parse --verify -q origin/main) || exit 0
range="$base..HEAD"
static=backend/src/main/resources/static

# No production code imports these, so a commit touching only them needs no new bundle.
tests=(
  ':(exclude,glob)frontend/src/**/*.test.ts'
  ':(exclude,glob)frontend/src/**/*.test.tsx'
  ':(exclude,glob)frontend/src/**/__mocks__/**'
  ':(exclude)frontend/src/setupTests.ts'
)
f=$(git log -1 --format=%H "$range" -- frontend/src "${tests[@]}")
[ -z "$f" ] && exit 0

s=$(git log -1 --format=%H "$range" -- "$static")
if [ -n "$s" ] && { [ "$s" = "$f" ] || git merge-base --is-ancestor "$f" "$s"; }; then
  exit 0
fi

{
  echo "Push zablokován: poslední netestová změna frontend/src ($(git log -1 --format='%h %s' "$f")) nemá v pushovaných commitech stejný nebo novější commit s bundlem v $static."
  echo "Spusť 'cd frontend && npm run publish-frontend-resources', zkontroluj git status (vč. index.html) a bundle zacommituj, pak push zopakuj."
} >&2
exit 2
