"""Publish the protected review check and enable native auto-merge for trusted authors."""
from collections import defaultdict
import json
import os
import re
import subprocess
import sys

OWNER = 56653986  # JensKSP
DEPENDABOT = 49699333
ACTIONS_BOT = 41898282
CODERABBIT_BOT = 136622811
ACTIONS_APP = 15368
AI_REVIEW = "independent AI review"
REVIEW_PAIR = {"codex": "claude", "claude": "codex"}
# Only a maintainer can attest a local CLI review. Match a complete first line, never quoted prose.
AGENT_DECISION = re.compile(
    r"AI-Review (APPROVED|CHANGES_REQUESTED) ([0-9a-f]{40}) "
    r"driver=([a-z][a-z0-9-]{0,31}) reviewer=([a-z][a-z0-9-]{0,31})"
)
GATE = "PR approval policy"
CI_CHECKS = {
    "Commit messages", "Android PR check", "Gitleaks PR scan", "quality / Translations and spelling",
    "quality / CodeQL (java-kotlin)", "quality / CodeQL (python)", "quality / CodeQL (actions)",
}


def api(path, payload=None, pages=False):
    args = ["gh", "api", path]
    if pages:
        args.extend(["--paginate", "--jq", ".[] | @json"])
    if payload is not None:
        args.extend(["--method", "POST", "--input", "-"])
    result = subprocess.run(args, input=json.dumps(payload) if payload is not None else None,
                            capture_output=True, text=True, check=True)
    if pages:
        return [json.loads(row) for row in result.stdout.splitlines()]
    return json.loads(result.stdout)


def trusted_author(pr, repo_id):
    author = pr["user"]
    if author["type"] == "User":
        return author["id"] == OWNER
    return (author["type"] == "Bot" and author["id"] in {DEPENDABOT, ACTIONS_BOT}
            and (pr["head"]["repo"] or {}).get("id") == repo_id)


def latest_decisions(reviews, head):
    decisions = {}
    for review in sorted(reviews, key=lambda r: r["id"]):
        state = review["state"]
        if state in {"APPROVED", "DISMISSED", "CHANGES_REQUESTED"} and review["user"]:
            decisions[review["user"]["id"]] = (state, review["commit_id"])
    return {user for user, decision in decisions.items() if decision == ("APPROVED", head)}


def agent_approved(reviews, head):
    """JensKSP records the independent CLI decision as a commit-bound GitHub review."""
    for review in sorted(reviews, key=lambda r: r["id"], reverse=True):
        if (review.get("user") or {}).get("id") != OWNER or review.get("commit_id") != head:
            continue
        if review["state"] != "COMMENTED":
            continue
        header, _, evidence = (review.get("body") or "").partition("\n")
        match = AGENT_DECISION.fullmatch(header.removesuffix("\r"))
        if not match:
            continue
        decision, commit, driver, reviewer = match.groups()
        # CodeRabbit must submit its own native review. Its name cannot be used in a CLI record.
        independent = driver != reviewer and reviewer not in {"coderabbit", "coderabbitai"}
        expected = REVIEW_PAIR.get(driver, reviewer)
        return (decision == "APPROVED" and commit == head and independent and reviewer == expected
                and bool(evidence.strip()))
    return False


def missing_approvals(pr, repo_id, reviews):
    head = pr["head"]["sha"]
    approvals = latest_decisions(reviews, head)
    waiting = set()
    if CODERABBIT_BOT not in approvals and not agent_approved(reviews, head):
        waiting.add(AI_REVIEW)
    if not trusted_author(pr, repo_id) and OWNER not in approvals:
        waiting.add("JensKSP")
    return waiting


def branch_protects_merge(branch):
    checks = branch.get("protection", {}).get("required_status_checks", {}).get("checks", [])
    required = {(name, ACTIONS_APP) for name in CI_CHECKS | {GATE}}
    return branch.get("protected", False) and required <= {(c["context"], c["app_id"]) for c in checks}


def publish(repo, sha, waiting):
    state = "pending" if waiting else "success"
    description = "Waiting for " + ", ".join(sorted(waiting)) if waiting else "Required reviews approved this revision"
    previous = api(f"{repo}/commits/{sha}/statuses?per_page=100", pages=True)
    last = next((s for s in previous if s["context"] == GATE), None)
    if last and last["creator"]["id"] == ACTIONS_BOT and (last["state"], last["description"]) == (state, description):
        return
    api(f"{repo}/statuses/{sha}", {"state": state, "context": GATE, "description": description,
                                  "target_url": f"{os.environ['GITHUB_SERVER_URL']}/{os.environ['GITHUB_REPOSITORY']}"
                                                f"/actions/runs/{os.environ['GITHUB_RUN_ID']}"})


def main():
    name = os.environ["GITHUB_REPOSITORY"]
    repo = "repos/" + name
    repository = api(repo)
    prs = api(f"{repo}/pulls?state=open&base=main&per_page=100", pages=True)
    groups = defaultdict(list)
    for pr in prs:
        groups[pr["head"]["sha"]].append(pr)
    protected = repository.get("allow_auto_merge", False) and branch_protects_merge(api(repo + "/branches/main"))
    merge_errors = []
    for sha, group in groups.items():
        waiting = set()
        for pr in group:
            number = pr["number"]
            reviews = api(f"{repo}/pulls/{number}/reviews?per_page=100", pages=True)
            waiting.update(missing_approvals(pr, repository["id"], reviews))
        # A commit status is shared across PRs with the same SHA. Apply their combined requirements.
        publish(repo, sha, waiting)
        if waiting or not protected:
            continue
        for pr in group:
            if pr["draft"] or pr["auto_merge"] or not trusted_author(pr, repository["id"]):
                continue
            current = api(f"{repo}/pulls/{pr['number']}")
            if (current["state"] != "open" or current["base"]["ref"] != "main" or current["draft"]
                    or current["head"]["sha"] != sha or current["mergeable_state"] in {"dirty", "behind"}):
                continue
            # GitHub enforces all branch protection. Pin the operation to the exact approved commit.
            result = subprocess.run(["gh", "pr", "merge", str(pr["number"]), "--repo", name, "--squash", "--auto",
                                     "--match-head-commit", sha], capture_output=True, text=True)
            if result.returncode:
                merge_errors.append(f"PR #{pr['number']}: {result.stderr.strip()}")
    if merge_errors:
        sys.exit("\n".join(merge_errors))


if __name__ == "__main__":
    try:
        main()
    except subprocess.CalledProcessError as error:
        sys.exit(error.stderr or str(error))
