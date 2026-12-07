from pathlib import Path
import sys
import unittest

sys.path.insert(0, str(Path(__file__).resolve().parent))
import pr_approvals as policy


def pull_request(author, kind="User", repo=42, sha="current"):
    return {"head": {"repo": {"id": repo}, "sha": sha}, "user": {"id": author, "type": kind}}


def review(number, user, state="APPROVED", sha="current"):
    return {"id": number, "user": {"id": user}, "state": state, "commit_id": sha}


class ApprovalPolicyTest(unittest.TestCase):
    def test_owner_and_named_bots_only_need_coderabbit_on_internal_branches(self):
        for author, kind in [(policy.OWNER, "User"), (policy.DEPENDABOT, "Bot"), (policy.ACTIONS_BOT, "Bot")]:
            with self.subTest(author=author):
                pr = pull_request(author, kind)
                self.assertEqual(policy.missing_approvals(pr, 42, []), {policy.CODERABBIT_BOT})
                self.assertFalse(policy.missing_approvals(pr, 42, [review(1, policy.CODERABBIT_BOT)]))

    def test_external_author_unknown_bot_or_fork_requires_both(self):
        for pr in (pull_request(123), pull_request(456, "Bot"), pull_request(policy.ACTIONS_BOT, "Bot", repo=83)):
            with self.subTest(pr=pr):
                self.assertFalse(policy.trusted_author(pr, 42))
                rabbit = review(1, policy.CODERABBIT_BOT)
                self.assertEqual(policy.missing_approvals(pr, 42, [rabbit]), {policy.OWNER})
                self.assertEqual(policy.missing_approvals(pr, 42, [review(2, policy.OWNER)]), {policy.CODERABBIT_BOT})
                self.assertFalse(policy.missing_approvals(pr, 42, [rabbit, review(2, policy.OWNER)]))

    def test_dismissed_stale_or_commented_reviews_do_not_approve(self):
        pr = pull_request(policy.OWNER)
        for state, sha in [("APPROVED", "older"), ("DISMISSED", "current"),
                           ("COMMENTED", "current"), ("CHANGES_REQUESTED", "current")]:
            with self.subTest(state=state, sha=sha):
                self.assertTrue(policy.missing_approvals(pr, 42, [review(1, policy.CODERABBIT_BOT, state, sha)]))
        reviews = [review(2, policy.CODERABBIT_BOT, "CHANGES_REQUESTED"), review(1, policy.CODERABBIT_BOT)]
        self.assertTrue(policy.missing_approvals(pr, 42, reviews))
        reviews.extend([review(3, policy.CODERABBIT_BOT), review(4, policy.CODERABBIT_BOT, "COMMENTED")])
        self.assertFalse(policy.missing_approvals(pr, 42, reviews))

    def test_missing_or_unpinned_required_checks_disable_auto_merge(self):
        checks = [{"context": n, "app_id": policy.ACTIONS_APP} for n in policy.ANDROID_CHECKS | {policy.GATE}]
        branch = {"protected": True, "protection": {"required_status_checks": {"checks": checks}}}
        self.assertFalse(policy.branch_protects_merge(branch))
        checks.append({"context": "CodeRabbit", "app_id": policy.ACTIONS_APP})
        self.assertFalse(policy.branch_protects_merge(branch))
        checks[-1]["app_id"] = policy.CODERABBIT_APP
        self.assertTrue(policy.branch_protects_merge(branch))


if __name__ == "__main__":
    unittest.main()
