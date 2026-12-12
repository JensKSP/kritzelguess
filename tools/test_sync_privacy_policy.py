"""Regression tests for the website-to-Android privacy snapshot."""

from pathlib import Path
from tempfile import TemporaryDirectory
import unittest
from unittest.mock import patch
import xml.etree.ElementTree as ET

import sync_privacy_policy as policy


ARTICLE = """<html lang="id"><body><nav>Menu</nav><main>
<h1>Kebijakan privasi KritzelGuess</h1><p class="meta">Edisi 2026</p>
<p>Fred's Games: <span>nama<span class="x-at"></span>example<span class="x-dot"></span>org</span>.
<a href="/privacy/">Situs</a></p><address>Jalan<br>Kota</address>
<dl><dt>Data</dt><dd>A &amp; B</dd></dl></main><footer>Footer</footer></body></html>"""


class PrivacySnapshotTest(unittest.TestCase):
    def test_release_uses_newly_published_translation_and_its_url(self):
        with patch.object(policy, "published_page", return_value=ARTICLE):
            xml = ET.fromstring(policy.snapshot("id", "values-in"))
        self.assertEqual(xml.findtext("string[@name='privacy_web_url']"),
                         "https://koehler-speyer.de/id/fredsgames/kritzelguess/privacy/")
        self.assertEqual(xml.findtext("string[@name='privacy_policy']"),
                         r"Edisi 2026\n\nFred\'s Games: nama@example.org. Situs (https://koehler-speyer.de/privacy/)"
                         r"\n\nJalan\nKota\n\nData\n\nA & B")

    def test_unpublished_translation_round_trips_without_double_escaping(self):
        with patch.object(policy, "published_page", return_value=ARTICLE):
            bundled = policy.snapshot("id", "values-in")
        with TemporaryDirectory() as work, patch.object(policy, "published_page", return_value=None):
            resource = Path(work) / "values-in" / policy.FILENAME
            resource.parent.mkdir()
            resource.write_text(bundled, encoding="utf-8")
            with patch.object(policy, "RES", Path(work)):
                fallback = ET.fromstring(policy.snapshot("id", "values-in"))
        self.assertEqual(fallback.findtext("string[@name='privacy_policy']"),
                         ET.fromstring(bundled).findtext("string[@name='privacy_policy']"))
        self.assertEqual(fallback.findtext("string[@name='privacy_web_url']"), policy.DEFAULT_URL)

    def test_rejects_wrong_language_or_missing_date(self):
        for html in (ARTICLE.replace('lang="id"', 'lang="en"'), ARTICLE.replace('class="meta"', "")):
            with self.subTest(html=html), patch.object(policy, "published_page", return_value=html):
                with self.assertRaises(ValueError):
                    policy.snapshot("id", "values-in")

    def test_rejects_unfinished_final_paragraph(self):
        incomplete = ARTICLE.replace("</main>", "<p>Ketentuan terakhir</main>")
        with patch.object(policy, "published_page", return_value=incomplete):
            with self.assertRaisesRegex(ValueError, "unclosed p"):
                policy.snapshot("id", "values-in")


if __name__ == "__main__":
    unittest.main()
