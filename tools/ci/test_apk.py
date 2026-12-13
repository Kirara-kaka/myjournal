import unittest
from pathlib import Path
from unittest.mock import patch

from apk import check_releases, inspect, manifest, positive_code


def apk(package="com.myjournal", code="19", version="0.6.1"):
    return f"package: name='{package}' versionCode='{code}' versionName='{version}' platformBuildVersionName='17'\n"


def release(tag, code, *, draft=False):
    return dict(tag_name=tag, draft=draft, body=f"<!-- myjournal-version-code: {code} -->",
                assets=[dict(name=f"MyJournal-{tag}.apk")])


class APKTest(unittest.TestCase):
    @patch("apk.subprocess.check_output")
    def test_official_tag_and_package(self, output):
        output.return_value = apk()
        self.assertEqual(inspect(Path("unsigned.apk"), "aapt", "official", "v0.6.1"), (19, "0.6.1"))
        for tag in ("v0.6.0", "0.6.1", "v0.6.1-rc1"):
            with self.subTest(tag=tag), self.assertRaises(ValueError):
                inspect(Path("unsigned.apk"), "aapt", "official", tag)
        output.return_value = apk(package="com.myjournal.preview")
        with self.assertRaises(ValueError):
            inspect(Path("unsigned.apk"), "aapt", "official", "v0.6.1")

    @patch("apk.subprocess.check_output")
    def test_preview_requires_distinct_package(self, output):
        output.return_value = apk("com.myjournal.preview", "100001", "0.6.1-preview")
        self.assertEqual(inspect(Path("preview.apk"), "aapt", "preview"), (100001, "0.6.1-preview"))
        output.return_value = apk()
        with self.assertRaises(ValueError):
            inspect(Path("preview.apk"), "aapt", "preview")

    def test_version_code_input(self):
        for v in ("", "0", "-1", "017", "2100000001", "1\n2"):
            with self.subTest(v=v), self.assertRaises(ValueError):
                positive_code(v)
        with self.assertRaises(ValueError):
            manifest("not an APK")

    def test_installed_floor_and_prior_release(self):
        check_releases([release("v0.6.0", 18)], "17", "v0.6.1", 19)
        for code in (16, 17, 18):
            with self.subTest(code=code), self.assertRaises(ValueError):
                check_releases([release("v0.6.0", 18)], "17", "v0.6.1", code)
        with self.assertRaises(ValueError):
            check_releases([], "", "v0.6.1", 19)

    def test_duplicate_unfinished_draft_and_unknown_history(self):
        with self.assertRaises(ValueError):
            check_releases([release("v0.6.1", 18, draft=True)], "17", "v0.6.1", 19)
        with self.assertRaises(ValueError):
            check_releases([release("v0.6.0", 18, draft=True)], "17", "v0.6.1", 19)
        bad = release("v0.6.0", 18)
        bad["body"] = "Old text without a version code"
        with self.assertRaises(ValueError):
            check_releases([bad], "17", "v0.6.1", 19)


if __name__ == "__main__":
    unittest.main()
