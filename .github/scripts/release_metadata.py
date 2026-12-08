"""Prepare validated source, package names and release notes before the build."""
from datetime import datetime, timezone
import json
import os
from pathlib import Path
import re
import subprocess
import sys

from android_version import VERSION, build_code, git, next_version, previous_tag
from commit_messages import changelog


def stable_source(tag, main, expected):
    if not VERSION.fullmatch(tag):
        raise ValueError("A stable release tag must match vMAJOR.MINOR.PATCH.")
    sha = git("rev-parse", "--verify", f"refs/tags/{tag}^{{commit}}")
    if expected:
        if not re.fullmatch(r"[a-fA-F0-9]{40}", expected) or git("rev-parse", f"{expected}^{{commit}}") != sha:
            raise ValueError("The tag no longer points to the object from the push event.")
    verify_ancestor(sha, main)
    return sha


def verify_ancestor(sha, tip):
    if not re.fullmatch(r"[a-f0-9]{40}", sha):
        raise ValueError("Expected a full Git commit SHA.")
    if subprocess.run(["git", "merge-base", "--is-ancestor", sha, tip]).returncode:
        raise ValueError("Release source must be in the trusted checkout's history.")


def prepare():
    env = os.environ
    tag = env["RELEASE_TAG"]
    sha = env["GITHUB_SHA"]
    number = env["GITHUB_RUN_NUMBER"]
    attempt = env["GITHUB_RUN_ATTEMPT"]
    now = datetime.now(timezone.utc)
    build = f"{number}.{attempt}"
    repo_url = f'{env["GITHUB_SERVER_URL"]}/{env["GITHUB_REPOSITORY"]}'
    changes = ""
    if tag:
        sha = stable_source(tag, sha, env.get("RELEASE_SHA", ""))
        previous = previous_tag(sha, before=tag)
        revision = f"{previous}..{sha}" if previous else sha
        changes = changelog(revision)
        if previous:
            changes += f"\n\n[Full changelog]({repo_url}/compare/{previous}...{tag})"
        prefix = f"KritzelGuess-{tag}"
        title = f"KritzelGuess {tag}"
        name = tag[1:]
    else:
        prefix = f"KritzelGuess-nightly-{build}-{now:%Y%m%dT%H%M%SZ}"
        title = f"Nightly {now:%Y-%m-%d} (#{build})"
        name = f"{next_version(sha)}-nightly.{build}"
        tag = f"nightly-{number}-{attempt}"

    code = build_code(int(number), int(attempt))
    record = {"tag": tag, "source": sha, "versionName": name, "versionCode": code}
    Path(env["RUNNER_TEMP"], "version.json").write_text(json.dumps(record, indent=2) + "\n")
    outputs = {"source": sha, "prefix": prefix, "tag": tag, "version_name": name, "version_code": code, "title": title}
    with Path(env["GITHUB_OUTPUT"]).open("a") as out:
        for key, value in outputs.items():
            print(f"{key}={value}", file=out)
    notes = (f"Android 12+. For a Galaxy S25 or another ARM64 device, download \x60{prefix}-arm64-v8a.apk\x60. "
             f"\x60{prefix}-universal.apk\x60 supports all four architectures. "
             f"[Build and tests]({repo_url}/actions/runs/{env['GITHUB_RUN_ID']}) · [Source]({repo_url}/commit/{sha})")
    Path(env["RUNNER_TEMP"], "release-notes.md").write_text((changes + "\n\n" + notes).lstrip() + "\n")


if __name__ == "__main__":
    if sys.argv[1:] == ["source"]:
        tag = os.environ["RELEASE_TAG"]
        main = os.environ["GITHUB_SHA"]
        source = stable_source(tag, main, os.environ.get("RELEASE_SHA", "")) if tag else main
        with Path(os.environ["GITHUB_OUTPUT"]).open("a") as out:
            print(f"source={source}", file=out)
    elif sys.argv[1:] == ["checkout"]:
        source = os.environ["SOURCE_SHA"]
        verify_ancestor(source, "HEAD")
        git("checkout", "--detach", source)
    else:
        prepare()
