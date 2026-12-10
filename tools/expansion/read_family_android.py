"""Extract complete, checksummed recognition reports from connected-test logs."""

import argparse
import hashlib
import json
import re

from family_catalog import DATA, MODEL, ROOT, write_text


def main():
    parser = argparse.ArgumentParser(description=__doc__)
    parser.add_argument("--results", type=type(ROOT), default=ROOT / "KritzelGuess/build/outputs/androidTest-results")
    args = parser.parse_args()
    manifest = json.loads((MODEL / "manifest.json").read_text(encoding="utf-8"))
    expected = json.loads((DATA / "device-fixtures/family/expected.json").read_text(encoding="utf-8"))["inputs"]
    found = 0
    for path in args.results.rglob("*FamilyRecognitionTest-drawingsMatchDesktop.txt"):
        parts, checksum = {}, None
        for line in path.read_text(encoding="utf-8", errors="replace").splitlines():
            part = re.search(r"FamilyEvidence\s*:\s*part:(\d+):(.*)$", line)
            if part:
                parts[int(part[1])] = part[2]
            digest = re.search(r"FamilyEvidence\s*:\s*sha256:([a-f0-9]{64})", line)
            if digest:
                checksum = digest[1]
        if checksum is None:
            continue
        assert sorted(parts) == list(range(len(parts))), path
        raw = "".join(parts[i] for i in range(len(parts)))
        assert hashlib.sha256(raw.encode()).hexdigest() == checksum, path
        report = json.loads(raw)
        assert report["bundle"] == manifest, path
        assert len(report["results"]) == len(expected), path
        for actual, baseline in zip(report["results"], expected):
            assert actual["id"] == baseline["id"] and actual["kind"] == baseline["kind"], path
            assert actual["name"] == baseline["name"], path
            assert actual["rank"] == actual["expected_rank"] == baseline["rank"], (path, actual)
        report["captured_report_sha256"] = checksum
        report["top5_lists_matching_desktop"] = sum(
            actual["top5"] == baseline["top5"].split(" | ")
            for actual, baseline in zip(report["results"], expected)
        )
        name = re.sub(r"[^a-z0-9]+", "-", report["device"].lower()).strip("-")
        destination = DATA / f"android-{name}-api-{report['android_api']}.json"
        write_text(destination, json.dumps(report, indent=2) + "\n")
        print(f"{report['device']} (API {report['android_api']}): {len(expected)} matching ranks; {destination.name}")
        found += 1
    if not found:
        parser.error("No complete FamilyEvidence log was found; run FamilyRecognitionTest first")


if __name__ == "__main__":
    main()
