"""Check Conventional Commit headers and group Git history into release notes."""
from collections import defaultdict
import os
import re
import subprocess
import sys

SECTIONS = {
    "feat": "Features", "fix": "Fixes", "perf": "Performance", "revert": "Reverts",
    "docs": "Documentation", "refactor": "Maintenance", "style": "Maintenance",
    "test": "Maintenance", "build": "Maintenance", "ci": "Maintenance", "chore": "Maintenance",
}
HEADER = re.compile(r"(?P<type>[a-z]+)(?:\((?P<scope>[^()\r\n]+)\))?(?P<breaking>!)?: (?P<subject>\S[^\r\n]*)")
BREAKING = re.compile(r"^BREAKING[ -]CHANGE: (\S[^\r\n]*)", re.MULTILINE)


def header(subject):
    match = HEADER.fullmatch(subject)
    return match if match and match["type"] in SECTIONS else None


def commits(revision):
    data = subprocess.check_output(
        ["git", "log", "--no-merges", "-z", "--format=%H%x00%s%x00%b", revision, "--"]
    ).decode(errors="replace").removesuffix("\0")
    fields = iter(data.split("\0") if data else [])
    return list(zip(fields, fields, fields, strict=True))


def check():
    errors = []
    if os.environ["GITHUB_EVENT_NAME"] == "pull_request" and not header(os.environ["PR_TITLE"]):
        errors.append("The PR title must follow Conventional Commits.")
    for sha, subject, _ in commits(f'{os.environ["BASE_SHA"]}..{os.environ["HEAD_SHA"]}'):
        if not header(subject):
            errors.append(f"Commit {sha[:12]} needs a Conventional Commit subject.")
    if errors:
        sys.exit("\n".join(errors) + "\nExample: fix(game): keep guesses unique. See CONTRIBUTING.md.")


def changelog(revision):
    groups = defaultdict(list)
    for sha, subject, body in commits(revision):
        match = header(subject)
        section = SECTIONS[match["type"]] if match else "Other changes"
        text = match["subject"] if match else subject
        footer = BREAKING.search(body)
        if (match and match["breaking"]) or footer:
            section = "Breaking changes"
            if footer and footer[1] != text:
                text += f" — {footer[1]}"
        # Treat commit subjects as plain Markdown text, including in older history.
        text = re.sub(r"([\\\x60*_[\]<>#~!|&])", r"\\\1", text)
        groups[section].append(f"- {text} ({sha[:12]})")
    sections = dict.fromkeys(["Breaking changes", *SECTIONS.values(), "Other changes"])
    return "\n\n".join(f"## {name}\n\n" + "\n".join(groups[name]) for name in sections if groups[name])


if __name__ == "__main__":
    check()
