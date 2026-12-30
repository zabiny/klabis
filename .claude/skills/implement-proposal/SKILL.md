---
name: implement-proposal
description: This skill should be used when the user runs "/implement-proposal <change>" or asks to implement a prepared OpenSpec change end to end, to take a prepared OpenSpec change all the way to an open pull request — implement it in an isolated worktree through openspec-apply-change, review the whole branch with the developer:code-reviewer agent, fix and commit the findings, archive the change and open the PR.
argument-hint: "<change-name>"
hooks:
    PreToolUse:
        - matcher: "^(Bash|Monitor|Read|Edit|Write|NotebookEdit|Grep|Glob|mcp__jetbrains__.*)$"
          hooks:
              - type: command
                command: "\"$CLAUDE_PROJECT_DIR\"/.claude/hooks/implement-proposal-guard.py"
---

# Implement proposal

Run a prepared OpenSpec change end to end: worktree → implementation → code review → fixes → archive → PR.

The main session is the team leader: it reads and writes only `openspec/**` (a hook enforces this; in Bash it allows only `openspec`, `git`, `gh`, `prepare-worktree.sh` and simple file commands over `openspec/**`) and delegates everything else, including implementation of the tasks, to subagents. It runs here, not in a subagent, because the implementation delegates to subagents and a subagent cannot start further ones.

When a step cannot finish, stop and report. To resume, run the skill again with the same change: the worktree is reused, and each step whose result already exists is skipped (all tasks checked, review-fix commit present, change archived, PR open). Give every subagent the absolute worktree path.

## Steps

### 1. Select the change

Take the change name from the argument. Without one, run `openspec list --json` and ask the user which change to implement.

### 2. Enter the worktree

Skip this step if the session already runs in `.claude/worktrees/<change>`.

From the main checkout run:

```bash
.claude/skills/implement-proposal/scripts/prepare-worktree.sh <change>
```

The script branches `openspec/<change>` from origin/main when the change is there, otherwise from the current branch, installs frontend dependencies and prints `path`, `branch`, `base`, `from` and `resumed`. Keep `base` and `from` for later steps. On a non-zero exit, show its message to the user and wait.

Then call `EnterWorktree` with `path` set to the printed path.

### 3. Implement

Invoke the `openspec-apply-change` skill with the change name. Continue only when `openspec instructions apply --change <change> --json` reports `all_done`.

### 4. Review the whole branch

Spawn `developer:code-reviewer` over `git diff <base>...HEAD`. Give it the change name so it checks alignment with the change's design and specs, and ask for findings with severity and `file:line`.

Triage the findings: fix bugs and every finding of medium severity or higher; fix nits only when trivial; record false positives and deferred findings with a one-line reason for the PR description.

### 5. Fix the findings

Hand the findings to a new `backend-developer` or `frontend-developer` agent per area, run the affected tests and commit the fixes as one follow-up commit, e.g. `fix(<scope>): address code review findings`.

### 6. Verify

Run the tests of every part the branch touched (`run_backend_tests`, `run_frontend_tests`); for the frontend also have a `frontend-developer` agent run the pre-commit checks from `.claude/rules/frontend-ui.md`. Failures go back to the step 5 agent, then commit.

### 7. Archive the change

Invoke the `openspec-archive-change` skill with the change name and let it sync the delta specs. Commit as `docs(openspec): archive <change>`.

### 8. Open the PR

Push with `git push -u origin <branch>`. Write the PR body to `/mnt/ramdisk/klabis/pr-<change>.md`:

- why (from the change's proposal) and what changed;
- review findings left unfixed, with reasons;
- result of the step 6 verification;
- when `from` is not `origin/main`, a note that the PR also contains the commits of `<from>`.

Open it with `gh pr create --base main --head <branch> --title "<type>(<scope>): <summary>" --body-file <file>`.

### 9. Report

Once the PR is open and its work is finished (review fixes committed, verification passed), mark it ready for review and request `dapolach` as reviewer:

```bash
gh api -X POST repos/{owner}/{repo}/pulls/<n>/ccr/ready_for_review   # or `gh pr ready <n>` where porcelain works
gh api -X POST repos/{owner}/{repo}/pulls/<n>/requested_reviewers -f "reviewers[]=dapolach"
```

The same applies when the PR later gets fixes: mark it ready again once they are done.

Then report the PR URL, the worktree path (kept for review fixes; remove it after the merge) and any unfixed findings.
