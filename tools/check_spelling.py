#!/usr/bin/env python3
"""Check player-facing strings, drawing labels and store copy locally with LanguageTool."""
from bisect import bisect_right
from pathlib import Path
import argparse
import json
import re
import subprocess
import sys

from check_translations import FORMAT, LOCALES, RES, ROOT, read_resources

LANGUAGES = {"en": "en-US", "de": "de-DE", "es": "es", "fr": "fr", "ja": "ja", "zh-Hans": "zh-CN", "sv": "sv",
             "pt-BR": "pt-BR"}
# LanguageTool 6.6 lacks Korean and Indonesian checkers. Its Tagalog rules reject Filipino loanwords.
UNCHECKED = {"ko", "fil", "id"}
# Japanese conversion/typing mistakes and Chinese word/idiom errors have language-specific categories.
CATEGORIES = {"ja": {"CAT2", "CAT3"}, "zh-Hans": {"CAT1", "CAT2"}}
# The robot's German remarks are Bavarian. Their reviewed dialect words count nowhere else, so a typo still shows up.
DIALECT_LOCALE, DIALECT_PREFIX = "de", "robot_"
DIALECT_WORDS = ROOT / "config/bavarian-words.txt"
CONTACT = re.compile(r"https?://[^\s]+|[\w.+-]+@[\w.-]+")
# An escaped backslash is consumed first, so `\\u0041` stays literal; surrogates stay escaped too.
UNICODE_ESCAPE = re.compile(r"\\\\|\\u([0-9A-Fa-f]{4})")


def decode_escape(escape):
    code = int(escape[1], 16) if escape[1] else None
    return escape[0] if code is None or 0xD800 <= code <= 0xDFFF else chr(code)


def dialect_entry(word, dialect):
    """The list entry that covers a word, which may be capitalized at the start of a sentence."""
    return next((entry for entry in (word, word[:1].lower() + word[1:]) if entry in dialect), None)


def check_language(locale, jar, exceptions, dialect):
    # Android resources store \uXXXX escapes; the store listing is published as plain text.
    resources = read_resources(RES / LOCALES[locale])
    # The release imports the website's policy verbatim. Corrections belong in the website source.
    resources.pop("privacy_policy")
    entries = {key: UNICODE_ESCAPE.sub(decode_escape, value) for key, value in resources.items()}
    store_lang = {"de": "de-DE", "en": "en-US"}.get(locale)
    if store_lang:
        for file in sorted((ROOT / "play-store/listing" / store_lang).glob("*.txt")):
            entries[f"store/{file.name}"] = file.read_text()
    pieces, starts = [], []
    offset = 0
    for value in entries.values():
        text = CONTACT.sub(" ", FORMAT.sub(" ", value)).replace(r"\n", " ").replace(r"\'", "’")
        if text and text[-1] not in ".!?。！？":
            text += "。" if locale in ("ja", "zh-Hans") else "."
        text += "\n\n"
        starts.append(offset)
        pieces.append(text)
        offset += len(text.encode("utf-16-le")) // 2
    body = "".join(pieces)
    encoded = body.encode("utf-16-le")
    process = subprocess.run(
        ["java", "-Xmx1600m", "-jar", str(jar), "-l", LANGUAGES[locale], "--json", "-"],
        input=body, capture_output=True, text=True, check=True,
    )
    keys = list(entries)
    errors = []
    unused = set(dialect) if locale == DIALECT_LOCALE else set()
    for match in json.loads(process.stdout)["matches"]:
        rule = match["rule"]
        if rule["issueType"] != "misspelling" and rule["category"]["id"] not in CATEGORIES.get(locale, set()):
            continue
        pos = match["offset"]
        word = encoded[2 * pos:2 * (pos + match["length"])].decode("utf-16-le")
        key = keys[bisect_right(starts, pos) - 1]
        if locale == DIALECT_LOCALE and key.startswith(DIALECT_PREFIX) and (entry := dialect_entry(word, dialect)):
            unused.discard(entry)
            continue
        if (locale, rule["id"], word, "*") not in exceptions and (locale, rule["id"], word, key) not in exceptions:
            suggestions = ", ".join(r["value"] for r in match["replacements"][:3])
            errors.append(f"{locale}\t{rule['id']}\t{word}\t{key}\t{suggestions}")
    errors.extend(f"{locale}\tunused in {DIALECT_WORDS.name}\t{word}" for word in sorted(unused))
    return errors


def reviewed_lines(path):
    return [line for line in path.read_text().splitlines() if line and not line.startswith("#")]


def main():
    parser = argparse.ArgumentParser(description=__doc__)
    parser.add_argument("jar", type=Path)
    parser.add_argument("--locale", choices=LOCALES)
    args = parser.parse_args()
    exceptions = {tuple(line.split("\t")) for line in reviewed_lines(ROOT / "config/spelling-allowlist.tsv")}
    dialect = set(reviewed_lines(DIALECT_WORDS))
    findings = []
    for locale in ([args.locale] if args.locale else LOCALES):
        if locale in UNCHECKED:
            print(f"{locale}: no LanguageTool spelling check", file=sys.stderr)
            continue
        findings.extend(check_language(locale, args.jar.resolve(), exceptions, dialect))
    for line in findings:
        print(line)
    return bool(findings)


if __name__ == "__main__":
    sys.exit(main())
