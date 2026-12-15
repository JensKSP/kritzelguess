from pathlib import Path
import sys
import unittest
from unittest.mock import patch

sys.path.insert(0, str(Path(__file__).resolve().parent))
import pr_approvals as policy


HEAD = "a" * 40


def pull_request(author, kind="User", repo=42, sha=HEAD):
    return {"head": {"repo": {"id": repo}, "sha": sha}, "user": {"id": author, "type": kind}}


def review(number, user, state="APPROVED", sha=HEAD):
    return {"id": number, "user": {"id": user}, "state": state, "commit_id": sha}


def record(number=1, driver="codex", reviewer="claude", decision="APPROVED", sha=HEAD):
    body = f"AI-Review {decision} {sha} driver={driver} reviewer={reviewer}\n\nTest reviewer findings."
    return dict(review(number, policy.OWNER, "COMMENTED", sha), body=body)


class ApprovalPolicyTest(unittest.TestCase):
    def test_owner_and_trusted_bots_can_use_either_approval(self):
        for author, kind in [(policy.OWNER, "User"), (policy.DEPENDABOT, "Bot"), (policy.ACTIONS_BOT, "Bot")]:
            with self.subTest(author=author):
                pr = pull_request(author, kind)
                self.assertEqual(policy.missing_approvals(pr, 42, []), {policy.AI_REVIEW})
                self.assertFalse(policy.missing_approvals(pr, 42, [review(1, policy.CODERABBIT_BOT)]))
                self.assertFalse(policy.missing_approvals(pr, 42, [record()]))

    def test_external_author_unknown_bot_or_fork_requires_both(self):
        for pr in (pull_request(123), pull_request(456, "Bot"), pull_request(policy.ACTIONS_BOT, "Bot", repo=83)):
            with self.subTest(pr=pr):
                self.assertFalse(policy.trusted_author(pr, 42))
                rabbit = review(1, policy.CODERABBIT_BOT)
                self.assertEqual(policy.missing_approvals(pr, 42, [rabbit]), {"JensKSP"})
                self.assertEqual(policy.missing_approvals(pr, 42, [record()]), {"JensKSP"})
                self.assertFalse(policy.missing_approvals(pr, 42, [record(), review(2, policy.OWNER)]))
                self.assertEqual(policy.missing_approvals(pr, 42, [review(2, policy.OWNER)]), {policy.AI_REVIEW})
                self.assertFalse(policy.missing_approvals(pr, 42, [rabbit, review(2, policy.OWNER)]))

    def test_dismissed_stale_or_commented_reviews_do_not_approve(self):
        pr = pull_request(policy.OWNER)
        for state, sha in [("APPROVED", "older"), ("DISMISSED", HEAD),
                           ("COMMENTED", HEAD), ("CHANGES_REQUESTED", HEAD)]:
            with self.subTest(state=state, sha=sha):
                self.assertTrue(policy.missing_approvals(pr, 42, [review(1, policy.CODERABBIT_BOT, state, sha)]))
        reviews = [review(2, policy.CODERABBIT_BOT, "CHANGES_REQUESTED"), review(1, policy.CODERABBIT_BOT)]
        self.assertTrue(policy.missing_approvals(pr, 42, reviews))
        reviews.extend([review(3, policy.CODERABBIT_BOT), review(4, policy.CODERABBIT_BOT, "COMMENTED")])
        self.assertFalse(policy.missing_approvals(pr, 42, reviews))

    def test_independent_review_pairs(self):
        for driver, reviewer in [("codex", "claude"), ("claude", "codex"), ("other", "another")]:
            self.assertTrue(policy.agent_approved([record(driver=driver, reviewer=reviewer)], HEAD))
        for driver, reviewer in [("codex", "codex"), ("claude", "claude"), ("codex", "other"),
                                 ("claude", "other"), ("other", "other"), ("other", "coderabbit")]:
            self.assertFalse(policy.agent_approved([record(driver=driver, reviewer=reviewer)], HEAD))

    def test_untrusted_or_unbound_records_do_not_count(self):
        valid = record()
        body = valid["body"]
        reviews = [dict(valid, user={"id": 123}), dict(valid, user=None), dict(valid, state="DISMISSED"),
                   dict(valid, state="PENDING"), dict(valid, state="APPROVED"), record(sha="b" * 40),
                   dict(valid, commit_id="b" * 40), dict(valid, body=body.replace(HEAD, "b" * 40)),
                   dict(valid, body=body.replace(HEAD, HEAD[:7])), dict(valid, body=None),
                   dict(valid, body=body.splitlines()[0]), dict(valid, body="> " + body),
                   dict(valid, body="This is an example\n" + body)]
        for candidate in reviews:
            with self.subTest(candidate=candidate):
                self.assertFalse(policy.agent_approved([candidate], HEAD))

    def test_latest_ai_record_and_optional_native_review(self):
        pr = pull_request(policy.OWNER)
        records = [record(2, decision="CHANGES_REQUESTED"), record()]
        self.assertEqual(policy.missing_approvals(pr, 42, records), {policy.AI_REVIEW})
        native = review(3, policy.CODERABBIT_BOT)
        self.assertFalse(policy.missing_approvals(pr, 42, records + [native]))
        self.assertFalse(policy.missing_approvals(pr, 42, records + [record(4), review(5, policy.OWNER, "COMMENTED")]))
        self.assertFalse(policy.missing_approvals(pr, 42, [record(), dict(native, state="CHANGES_REQUESTED")]))

    def test_auto_merge_is_pinned_to_the_reviewed_head(self):
        pr = dict(pull_request(policy.OWNER), number=75, draft=False, auto_merge=None, state="open",
                  base={"ref": "main"}, mergeable_state="clean")
        checks = [{"context": n, "app_id": policy.ACTIONS_APP} for n in policy.CI_CHECKS | {policy.GATE}]
        branch = {"protected": True, "protection": {"required_status_checks": {"checks": checks}}}
        repo = {"allow_auto_merge": True, "id": 42}
        for current, eligible in [(pr, True), (dict(pr, draft=True), False),
                                  (dict(pr, mergeable_state="behind"), False),
                                  (dict(pr, head={"sha": "b" * 40}), False)]:
            with self.subTest(current=current), patch.dict(policy.os.environ, GITHUB_REPOSITORY="owner/app"), \
                    patch.object(policy, "api", side_effect=[repo, [pr], branch, [record()], current]), \
                    patch.object(policy, "publish") as publish, patch.object(policy.subprocess, "run") as run:
                run.return_value.returncode = 0
                policy.main()
                publish.assert_called_once_with("repos/owner/app", HEAD, set())
                self.assertEqual(run.called, eligible)
                if eligible:
                    self.assertEqual(run.call_args.args[0][-2:], ["--match-head-commit", HEAD])

    def test_only_pinned_ci_and_policy_checks_are_required(self):
        checks = [{"context": n, "app_id": policy.ACTIONS_APP} for n in policy.CI_CHECKS | {policy.GATE}]
        branch = {"protected": True, "protection": {"required_status_checks": {"checks": checks}}}
        self.assertTrue(policy.branch_protects_merge(branch))
        self.assertFalse(policy.branch_protects_merge(dict(branch, protected=False)))
        for check in checks.copy():
            checks.remove(check)
            self.assertFalse(policy.branch_protects_merge(branch))
            checks.append(dict(check, app_id=1))
            self.assertFalse(policy.branch_protects_merge(branch))
            checks[-1] = check


if __name__ == "__main__":
    unittest.main()
