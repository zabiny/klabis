#!/usr/bin/env bash
# Creates, or reuses, the git worktree for an OpenSpec change and prints key=value lines:
#   path, branch, base (commit the branch started from), from (origin/main or the local
#   branch it was cut from), resumed (true when the worktree already existed).
# The branch starts at origin/main when the change is already there, otherwise at the
# current HEAD, so a proposal not yet merged can still be implemented.
set -euo pipefail

change="${1:?usage: prepare-worktree.sh <change-name>}"
repo=$(dirname "$(git rev-parse --path-format=absolute --git-common-dir)")
dir="openspec/changes/$change"
path="$repo/.claude/worktrees/$change"
branch="openspec/$change"

fail() { echo "prepare-worktree: $*" >&2; exit 1; }

if git -C "$repo" worktree list --porcelain | grep -qx "worktree $path"; then
  base=$(git -C "$repo" config --get "branch.$branch.implementBase" || true)
  from=$(git -C "$repo" config --get "branch.$branch.implementFrom" || true)
  printf 'path=%s\nbranch=%s\nbase=%s\nfrom=%s\nresumed=true\n' "$path" "$branch" "$base" "$from"
  exit 0
fi

[ -z "$(git -C "$repo" status --porcelain -- "$dir")" ] \
  || fail "$dir has uncommitted changes; commit the proposal first"

git -C "$repo" fetch --quiet origin main >&2 \
  || echo "prepare-worktree: fetch failed, using local origin/main" >&2

has_change() { git -C "$repo" rev-parse -q --verify "$1:$dir" >/dev/null; }

if has_change origin/main; then
  if has_change HEAD && ! git -C "$repo" diff --quiet origin/main HEAD -- "$dir"; then
    fail "$dir differs between HEAD and origin/main; decide which version to implement"
  fi
  from=origin/main
  base=$(git -C "$repo" rev-parse origin/main)
elif has_change HEAD; then
  from=$(git -C "$repo" symbolic-ref --short -q HEAD || git -C "$repo" rev-parse --short HEAD)
  base=$(git -C "$repo" rev-parse HEAD)
else
  fail "$dir is neither on origin/main nor committed on the current branch"
fi

git -C "$repo" worktree add -b "$branch" "$path" "$base" >&2
git -C "$repo" config "branch.$branch.implementBase" "$base"
git -C "$repo" config "branch.$branch.implementFrom" "$from"

# A failed install must not block the worktree; the frontend agent can rerun npm ci.
(cd "$path/frontend" && npm ci --no-audit --no-fund) >&2 \
  || echo "prepare-worktree: npm ci failed in $path/frontend" >&2

printf 'path=%s\nbranch=%s\nbase=%s\nfrom=%s\nresumed=false\n' "$path" "$branch" "$base" "$from"
