import contextlib
import os
from pathlib import Path
import tempfile
import unittest
from unittest.mock import patch

import commit_messages
from release_metadata import git, prepare, stable_source, previous_tag


class ReleaseTest(unittest.TestCase):
    def setUp(self):
        folder = self.enterContext(tempfile.TemporaryDirectory())
        self.enterContext(contextlib.chdir(folder))
        self.enterContext(patch.dict(os.environ, {
            "RELEASE_TAG": "", "RELEASE_SHA": "", "GITHUB_SERVER_URL": "https://github.com",
            "GITHUB_REPOSITORY": "example/game", "GITHUB_RUN_NUMBER": "42", "GITHUB_RUN_ATTEMPT": "2",
            "GITHUB_RUN_ID": "123", "GITHUB_OUTPUT": "outputs", "RUNNER_TEMP": folder,
        }))
        git("init", "--quiet", "-b", "main")
        git("config", "user.name", "Fixture")
        git("config", "user.email", "fixture@example.org")
        self.base = self.commit("First release")
        os.environ["GITHUB_SHA"] = self.base

    def commit(self, subject, *args):
        git("commit", "--quiet", "--allow-empty", "-m", subject, *args)
        return git("rev-parse", "HEAD")

    def test_nightly_files_and_notes_share_one_utc_build_id(self):
        prepare()
        fields = dict(line.split("=", 1) for line in Path("outputs").read_text().splitlines())
        self.assertRegex(fields["prefix"], r"^KritzelGuess-nightly-42\.2-\d{8}T\d{6}Z$")
        for abi in ("arm64-v8a", "universal"):
            self.assertIn(f'{fields["prefix"]}-{abi}.apk', Path("release-notes.md").read_text())

    def test_stable_uses_tagged_revision_and_previous_reachable_stable_version(self):
        git("tag", "v1.0.0")
        git("tag", "nightly-42-1")
        self.commit("feat(draw): support rectangles")
        self.commit("fix!: update the pen format")
        tip = self.commit("docs: explain imports", "-m", "BREAKING CHANGE: import a versioned file")
        git("tag", "-a", "v1.1.0", "-m", "Release 1.1.0")
        later = self.commit("chore: prepare a later change")
        os.environ.update(GITHUB_SHA=later, RELEASE_TAG="v1.1.0", RELEASE_SHA=git("rev-parse", "v1.1.0"))
        prepare()
        fields = dict(line.split("=", 1) for line in Path("outputs").read_text().splitlines())
        self.assertEqual((fields["source"], fields["prefix"]), (tip, "KritzelGuess-v1.1.0"))
        notes = Path("release-notes.md").read_text()
        for item in ("Breaking changes", "explain imports", "Features", "support rectangles", "v1.0.0...v1.1.0"):
            self.assertIn(item, notes)
        for omitted in ("First release", "prepare a later change", "nightly-42-1"):
            self.assertNotIn(omitted, notes)

    def test_first_release_includes_legacy_history_and_rejects_mismatched_tags(self):
        git("tag", "v1.0.0")
        self.assertIsNone(previous_tag("v1.0.0", self.base))
        self.assertIn("Other changes", commit_messages.changelog(self.base))
        self.assertEqual(stable_source("v1.0.0", self.base, self.base), self.base)
        later = self.commit("fix: update")
        git("tag", "v1.0.1")
        with self.assertRaises(ValueError):
            stable_source("v1.0.0", later, later)
        with self.assertRaises(ValueError):
            stable_source("v01.0.0", later, "")
        with self.assertRaisesRegex(ValueError, "trusted checkout"):
            stable_source("v1.0.1", self.base, "")

    def test_pr_title_and_each_new_non_merge_commit(self):
        tip = self.commit("ci(release): verify changelog")
        os.environ.update(GITHUB_EVENT_NAME="pull_request", PR_TITLE="fix: publish checksums",
                          BASE_SHA=self.base, HEAD_SHA=tip)
        commit_messages.check()
        os.environ["PR_TITLE"] = "Fix checksums"
        with self.assertRaisesRegex(SystemExit, "PR title"):
            commit_messages.check()
        os.environ["PR_TITLE"] = "fix: publish checksums"
        os.environ["HEAD_SHA"] = self.commit("bad subject")
        with self.assertRaisesRegex(SystemExit, "Commit [a-f0-9]+ needs"):
            commit_messages.check()
