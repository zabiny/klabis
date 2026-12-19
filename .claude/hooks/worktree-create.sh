#!/bin/bash
# WorktreeCreate hook: replaces Claude Code's own `git worktree add`, so it creates the
# worktree itself (same location, branch name and base as the default), then installs
# frontend dependencies. The last stdout line must be the worktree path; everything else
# goes to stderr.
set -euo pipefail

name=$(jq -r '.name')
repo="$CLAUDE_PROJECT_DIR"
path="$repo/.claude/worktrees/$name"

git -C "$repo" fetch --quiet origin main >&2 || echo "worktree-create: fetch failed, using local origin/main" >&2
git -C "$repo" worktree add -b "worktree-$name" "$path" origin/main >&2

# Dependency install failure must not block the worktree; the agent can rerun npm ci.
(cd "$path/frontend" && npm ci --no-audit --no-fund) >&2 \
  || echo "worktree-create: npm ci failed in $path/frontend" >&2

echo "$path"
