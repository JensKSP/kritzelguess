#!/usr/bin/env python3
"""Fail the build for high or critical CodeQL findings (security-severity >= 7)."""
import json
from pathlib import Path
import sys


def check(directory):
    files = sorted(directory.rglob("*.sarif"))
    if not files:
        raise ValueError(f"No CodeQL SARIF files in {directory}")
    blocked = []
    for path in files:
        for run in json.loads(path.read_text())["runs"]:
            tool = run["tool"]
            rules = {rule["id"]: rule for component in [tool["driver"], *tool.get("extensions", [])]
                     for rule in component.get("rules", [])}
            for result in run.get("results", []):
                rule = rules[result["ruleId"]]
                if float(rule.get("properties", {}).get("security-severity", 0)) >= 7:
                    location = result["locations"][0]["physicalLocation"]
                    blocked.append(f"{rule['id']} in {location['artifactLocation']['uri']}")
    if blocked:
        raise ValueError("\n".join(blocked))
    print(f"Checked {len(files)} SARIF file(s) for high and critical findings.")


if __name__ == "__main__":
    try:
        check(Path(sys.argv[1]))
    except ValueError as error:
        sys.exit(str(error))
