"""Version allocation for GitHub APKs and matching Google Play bundles."""
import json
from pathlib import Path
import re
import subprocess
import sys

from commit_messages import BREAKING, commits, header

VERSION = re.compile(r"v(0|[1-9][0-9]*)\.(0|[1-9][0-9]*)\.(0|[1-9][0-9]*)")
PLAY_MAX = 2_100_000_000
# The last legacy nightly used 29,944,809. Both channels share one workflow's run counter.
CODE_BASE = 30_000_000


def git(*args):
    return subprocess.check_output(["git", *args], text=True).strip()


def build_code(run, attempt):
    # GitHub allows at most 50 re-runs. Reserve two decimal digits for attempts.
    code = CODE_BASE + 100 * run + attempt
    if run < 1 or not 1 <= attempt < 100 or code > PLAY_MAX:
        raise ValueError("Build identity exceeds the Android versionCode allocation.")
    return code


def previous_tag(sha, *, before=None):
    upper = tuple(map(int, VERSION.fullmatch(before).groups())) if before else None
    eligible = []
    for name in git("tag", "--merged", sha, "--list", "v*").splitlines():
        match = VERSION.fullmatch(name)
        if match:
            number = tuple(map(int, match.groups()))
            if upper is None or number < upper:
                eligible.append((number, name))
    return max(eligible)[1] if eligible else None


def next_version(sha):
    tag = previous_tag(sha)
    if not tag:
        props = Path("gradle.properties").read_text()
        return re.search(r"^initialReleaseVersion=(\d+\.\d+\.\d+)$", props, re.MULTILINE)[1]
    major, minor, patch = map(int, VERSION.fullmatch(tag).groups())
    feature = False
    for _, subject, body in commits(f"{tag}..{sha}"):
        match = header(subject)
        if (match and match["breaking"]) or BREAKING.search(body):
            return f"{major + 1}.0.0"
        if match and match["type"] == "feat":
            feature = True
    return f"{major}.{minor + 1}.0" if feature else f"{major}.{minor}.{patch + 1}"


def play_tag():
    tags = [t for t in git("tag", "--points-at", "HEAD").splitlines() if VERSION.fullmatch(t)]
    if len(tags) != 1:
        raise ValueError("Check out one published stable tag, or supply its version.json explicitly.")
    return tags[0]


def play_version(path):
    record = json.loads(Path(path).read_text())
    name, code = record["versionName"], record["versionCode"]
    tag = record["tag"]
    if (not VERSION.fullmatch(tag) or name != tag[1:] or type(code) is not int or not 1 <= code <= PLAY_MAX
            or record["source"] != git("rev-parse", "HEAD")
            or record["source"] != git("rev-parse", "--verify", f"refs/tags/{tag}^{{commit}}")):
        raise ValueError("The release version record must match this checkout and its stable tag.")
    return name, code


if __name__ == "__main__":
    if sys.argv[1:] == ["next-tag"]:
        print("v" + next_version("HEAD"))
    elif sys.argv[1:] == ["play-tag"]:
        print(play_tag())
    elif len(sys.argv) == 3 and sys.argv[1] == "play-version":
        print(*play_version(sys.argv[2]))
    else:
        sys.exit("Use next-tag, play-tag, or play-version <release version.json>.")
