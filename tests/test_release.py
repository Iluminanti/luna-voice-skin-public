"""Simulate the GitHub boundary without credentials, network or a real release."""
import json
import os
from pathlib import Path
import runpy
import subprocess
import sys
import tempfile
import unittest
from unittest.mock import patch


class ReleaseTest(unittest.TestCase):
    def setUp(self):
        tmp = tempfile.TemporaryDirectory()
        self.addCleanup(tmp.cleanup)
        self.directory = Path(tmp.name)
        self.draft = dict(id=9, draft=True, prerelease=False, target_commitish="abc",
                          tag_name="v1.2.3", assets=[])
        self.env = dict(GITHUB_REPOSITORY="Iluminanti/luna-voice-skin-public",
                        GITHUB_SHA="abc", GITHUB_REF="refs/heads/main",
                        GITHUB_EVENT_NAME="workflow_dispatch", RELEASE_TAG="v1.2.3",
                        GITHUB_OUTPUT=str(self.directory / "result"), DRAFT_ID="9")
        self.corrupt = False
        self.existing = False

    def fake(self, args, **kwargs):
        if args[0] == "git":
            return "abc"
        if args[1] == "release":
            self.assertEqual(args[2:4], ["upload", "v1.2.3"])
            for index, name in enumerate(args[4:]):
                self.draft["assets"].append(dict(id=index, name=Path(name).name))
            return ""
        path = next(a.split(self.env["GITHUB_REPOSITORY"] + "/")[1] for a in args if a.startswith("repos/"))
        if path.startswith("commits/"):
            return '{"sha":"abc"}'
        if path.startswith("tags?"):
            return '[[{"name":"v1.2.3"}]]' if self.existing else "[[]]"
        if path == "releases/latest":
            return '{"tag_name":"v1.2.2"}'
        if path.startswith("releases?"):
            return "[[]]"
        if path.startswith("releases/assets/"):
            return b"bad" if self.corrupt else b"ok"
        if path == "releases":
            self.assertIn("draft=true", args)
        elif path == "releases/9":
            if "PATCH" in args:
                self.assertIn("draft=false", args)
                self.draft.update(draft=False, html_url="simulated")
        else:
            self.fail(path)
        return json.dumps(self.draft)

    def invoke(self, mode):
        script = Path(__file__).resolve().parents[1] / "scripts/release.py"
        with patch.dict(os.environ, self.env, clear=True), patch.object(sys, "argv", [str(script), mode]), \
             patch.object(subprocess, "check_output", self.fake), patch.object(subprocess, "run") as verify, \
             patch.object(Path, "read_bytes", return_value=b"ok"):
            runpy.run_path(str(script))
            return verify.call_count

    def test_release(self):
        self.invoke("draft")
        self.assertEqual((self.directory / "result").read_text(), "id=9\n")
        self.assertEqual(self.invoke("publish"), 3)
        self.assertFalse(self.draft["draft"])

    def test_corrupt_download(self):
        self.corrupt = True
        with self.assertRaisesRegex(SystemExit, "bytes differ"):
            self.invoke("publish")
        self.assertTrue(self.draft["draft"])

    def test_existing_tag(self):
        self.existing = True
        with self.assertRaisesRegex(SystemExit, "Tag already"):
            self.invoke("draft")

    def test_existing_assets(self):
        self.draft["assets"] = [dict(id=1, name="existing.zip")]
        with self.assertRaisesRegex(SystemExit, "overwrite"):
            self.invoke("publish")
        self.assertTrue(self.draft["draft"])

    def test_wrong_commit(self):
        self.draft["target_commitish"] = "other"
        with self.assertRaisesRegex(SystemExit, "Unexpected draft"):
            self.invoke("publish")

    def test_invalid_version(self):
        self.env["RELEASE_TAG"] = "v1.2.3-beta"
        with self.assertRaisesRegex(SystemExit, "MAJOR"):
            self.invoke("draft")

    def test_push_cannot_publish(self):
        self.env["GITHUB_EVENT_NAME"] = "push"
        with self.assertRaisesRegex(SystemExit, "Dispatch"):
            self.invoke("publish")


if __name__ == "__main__":
    unittest.main()
