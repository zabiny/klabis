#!/usr/bin/env python3
"""PreToolUse guard for the implement-proposal skill: the team leader works only with openspec files
and delegates everything else. Subagents (agent_id present) are not restricted.

The Bash part is a guardrail against drifting into the code, not a security boundary.
"""
import glob
import json
import os
import re
import shlex
import subprocess
import sys

FREE_COMMANDS = {"openspec", "git", "gh", "echo", "printf", "pwd", "date", "true", "export"}
FILE_COMMANDS = {"cat", "head", "tail", "grep", "jq", "wc", "sort", "ls", "test", "[", "mkdir", "mv"}
CREATING_COMMANDS = {"mkdir", "mv"}
PREPARE_WORKTREE = ".claude/skills/implement-proposal/scripts/prepare-worktree.sh"
HEREDOC = re.compile(r"<<-?\s*(['\"])(\w+)\1([^\n]*)\n.*?^\s*\2[ \t]*$", re.S | re.M)
SUBSTITUTION = re.compile(r"\$\(([^()]*)\)")


def deny(what):
    print(
        f"implement-proposal: the main session may not use {what}. Only openspec/** is accessible; in Bash only "
        "openspec, git, gh, prepare-worktree.sh and simple file commands over openspec/**. Delegate the work to a "
        "subagent (backend-developer, frontend-developer, developer:code-reviewer).",
        file=sys.stderr,
    )
    sys.exit(2)


def relative(path, cwd):
    """Path relative to its checkout: the main one or .claude/worktrees/<change>."""
    path = os.path.realpath(os.path.join(cwd, os.path.expanduser(path)))
    if path.startswith(REPO + "/"):
        path = path[len(REPO) + 1:]
        path = re.sub(r"^\.claude/worktrees/[^/]+/", "", path)
    return path


def is_open(path, cwd):
    rel = relative(path, cwd)
    return rel == "openspec" or rel.startswith(("openspec/", "/mnt/ramdisk/"))


def check_file_command(name, args, cwd):
    paths = []
    for arg in args:
        if arg.startswith("-") and name != "[":
            continue
        if re.search(r"\$\{?\w", arg) and name not in ("jq", "grep"):
            deny(f"`{name}` with a variable in a path ({arg})")
        full = os.path.join(cwd, os.path.expanduser(arg))
        if name in CREATING_COMMANDS or glob.glob(full):
            paths.append(arg)
    for path in paths:
        if not is_open(path, cwd):
            deny(f"`{name}` on {path}")
    recursive = any(re.match(r"-(-recursive|-dereference-recursive|[a-zA-Z]*[rR])", a) for a in args)
    if name == "grep" and recursive and not paths:
        deny("recursive `grep` outside openspec/")


def check_simple(words, cwd):
    """Checks one simple command and returns the working directory for the next one."""
    while words and re.match(r"\w+=", words[0]):
        words = words[1:]
    if not words or words[0].startswith("#"):
        return cwd
    name, args = words[0], words[1:]
    if name == "cd":
        target = args[0] if args else "~"
        if "$" in target:
            deny(f"`cd` with a variable ({target})")
        return os.path.join(cwd, os.path.expanduser(target))
    if name in FREE_COMMANDS or name.endswith("/bin/openspec"):
        return cwd
    if relative(name, cwd) == PREPARE_WORKTREE:
        return cwd
    if name in FILE_COMMANDS:
        check_file_command(name, args, cwd)
        return cwd
    deny(f"`{name}` in Bash")


def check_command(command, cwd):
    command = HEREDOC.sub(r"\3", command).replace("\\\n", " ")
    if "`" in command:
        deny("backticks in Bash (pass text containing them through a quoted heredoc or a file)")
    while match := SUBSTITUTION.search(command):
        check_command(match[1], cwd)
        command = command[:match.start()] + "SUBSTITUTED" + command[match.end():]

    lexer = shlex.shlex(command, posix=True, punctuation_chars="();<>|&\n")
    lexer.whitespace, lexer.whitespace_split, lexer.commenters = " \t\r", True, ""
    try:
        tokens = list(lexer)
    except ValueError as error:
        deny(f"a Bash command that cannot be parsed ({error})")

    words, redirect = [], None
    for token in tokens:
        if redirect:
            if not (token.isdigit() and "&" in redirect) and token != "/dev/null" and not is_open(token, cwd):
                deny(f"a redirection to or from {token}")
            redirect = None
        elif token and set(token) <= set("();<>|&\n"):
            if "<" in token or ">" in token:
                redirect = token
            else:
                cwd = check_simple(words, cwd)
                words = []
        else:
            words.append(token)
    check_simple(words, cwd)


def check_file_tool(tool, args, cwd):
    path = args.get("file_path") or args.get("notebook_path") or args.get("path") or cwd
    if tool.startswith("mcp__jetbrains__"):
        deny(tool)
    if is_open(path, cwd):
        return
    # Instructions the workflow itself refers to, and tool outputs Claude Code stores on disk.
    readable = (".claude/skills/", ".claude/rules/", os.path.expanduser("~/.claude/"))
    if tool == "Read" and relative(path, cwd).startswith(readable):
        return
    deny(f"{tool} on {path}")


event = json.load(sys.stdin)
if event.get("agent_id"):
    sys.exit(0)
CWD = event["cwd"]
REPO = os.path.dirname(subprocess.check_output(
    ["git", "-C", CWD, "rev-parse", "--path-format=absolute", "--git-common-dir"], text=True).strip())
tool_input = event["tool_input"]
if "command" in tool_input:
    check_command(tool_input["command"], CWD)
else:
    check_file_tool(event["tool_name"], tool_input, CWD)
