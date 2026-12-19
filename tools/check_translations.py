#!/usr/bin/env python3
"""Check Android translations without Android's fallback to the default language."""
from collections import Counter
from pathlib import Path
import re
import sys
import unicodedata
import xml.etree.ElementTree as ET

ROOT = Path(__file__).resolve().parents[1]
RES = ROOT / "KritzelGuess/src/main/res"
LOCALES = {"en": "values", "de": "values-de", "es": "values-es", "fr": "values-fr",
           "ja": "values-ja", "zh-Hans": "values-zh", "ko": "values-ko", "fil": "values-fil",
           "sv": "values-sv", "pt-BR": "values-pt-rBR", "id": "values-in"}
FORMAT = re.compile(r"%(?:(\d+)\$)?[-#+ 0,(<]*\d*(?:\.\d+)?([tT][a-zA-Z]|[a-zA-Z%])")

# An escaped backslash is consumed first, so `\\u0041` stays literal; surrogates stay escaped too.
UNICODE_ESCAPE = re.compile(r"\\\\|\\u([0-9A-Fa-f]{4})")


def decode_escape(escape):
    code = int(escape[1], 16) if escape[1] else None
    return escape[0] if code is None or 0xD800 <= code <= 0xDFFF else chr(code)


def fold(text):
    """Drop case and accents, so that "bávaro" and "Bavaro" compare equal."""
    return "".join(c for c in unicodedata.normalize("NFKD", text.casefold()) if not unicodedata.combining(c))


# The robot can guess any drawing name, so none of them may mention Bavaria.
# The Latin stems cover Bavarian, bávaro, bávara, bavarois, Baviera, Bavière, bayerisch, Bayern, bayrisch and bayersk.
# They leave out the French "bavard", which means chatty.
BAVARIA = tuple(map(fold, ("bavari", "bavaro", "bavara", "bavier", "bayer", "bayr", "bajuwar",
                           "バイエルン", "ババリア", "バヴァリア", "바이에른", "바바리아", "巴伐利亚", "巴伐利亞", "拜恩", "拜仁")))


def mentions_bavaria(name):
    displayed = fold(UNICODE_ESCAPE.sub(decode_escape, name))
    return any(word in displayed for word in BAVARIA)


def read_resources(directory):
    resources = {}
    for path in sorted(directory.glob("*.xml")):
        for node in ET.parse(path).getroot():
            if node.tag not in ("string", "string-array", "plurals") or node.get("translatable") == "false":
                continue
            name = node.attrib["name"]
            if node.tag == "string-array":
                items = [(f"{name}[{n}]", item) for n, item in enumerate(node)]
            elif node.tag == "plurals":
                items = [(f"{name}.{item.attrib['quantity']}", item) for item in node]
            else:
                items = [(name, node)]
            if not items:
                raise ValueError(f"{path}: empty {name}")
            for key, item in items:
                if key in resources:
                    raise ValueError(f"{path}: duplicate {key}")
                resources[key] = "".join(item.itertext()).strip()
                if not resources[key]:
                    raise ValueError(f"{path}: empty {key}")
    return resources


def arguments(text):
    implicit = 0
    args = Counter()
    for match in FORMAT.finditer(text):
        position, kind = match.groups()
        if kind in ("n", "%"):
            continue
        if not position:
            implicit += 1
        args[int(position) if position else implicit, kind] += 1
    return args


def check():
    declared = {e.attrib["{http://schemas.android.com/apk/res/android}name"]
                for e in ET.parse(RES / "xml/locales_config.xml").getroot()}
    # Match the BCP 47 tag exposed by Android for its legacy Indonesian resource code.
    declared = {"id" if tag == "in" else tag for tag in declared}
    selectable = ET.parse(RES / "values/languages.xml").find(".//string-array[@name='supported_language_tags']")
    if declared != set(LOCALES) or {e.text for e in selectable} != declared:
        raise ValueError("Locale declarations, language selector and checked locales must agree")
    reference = read_resources(RES / LOCALES["en"])
    ids = (RES.parent / "assets/ml/ids.txt").read_text().splitlines()
    if [v.text for v in ET.parse(RES / "values/doodle_ids.xml").find(".//string-array")] != ids:
        raise ValueError("Drawing label IDs must match the shipped model")
    if len([k for k in reference if k.startswith("doodle_names[")]) != len(ids):
        raise ValueError("The English drawing names must cover the model vocabulary")
    errors = []
    for locale, folder in LOCALES.items():
        local = read_resources(RES / folder)
        errors.extend(f"{locale}: missing {k}" for k in sorted(reference.keys() - local.keys()))
        errors.extend(f"{locale}: unexpected {k}" for k in sorted(local.keys() - reference.keys()))
        for key in sorted(reference.keys() & local.keys()):
            if arguments(local[key]) != arguments(reference[key]):
                errors.append(f"{locale}: incompatible format arguments in {key}")
        errors.extend(f"{locale}: {key} mentions Bavaria: {name}" for key, name in local.items()
                      if key.startswith("doodle_names[") and mentions_bavaria(name))
        print(f"{locale}: {len(local)} resource values, including {len(ids)} drawing names expected")
    if errors:
        raise ValueError("\n".join(errors))


if __name__ == "__main__":
    try:
        check()
    except ValueError as error:
        sys.exit(str(error))
