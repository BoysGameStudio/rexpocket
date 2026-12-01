#!/usr/bin/env python3
"""Fail CI if the multi-host regression classes did not actually execute."""
import sys
from pathlib import Path
import xml.etree.ElementTree as ET

REPORTS = {
    "core": (Path("core/build/test-results/test"), {
        "me.leaver.rexpocket.core.CloseOwnedPaneTest": 24,
        "me.leaver.rexpocket.core.AttentionLedgerTest": 8,
    }),
    "app": (Path("app/build/test-results/testDebugUnitTest"), {
        "me.leaver.rexpocket.ActivityOwnerGateTest": 2,
        "me.leaver.rexpocket.ui.HostConnectionManagerTest": 2,
        "me.leaver.rexpocket.ui.TerminalCoordinatorTest": 5,
        "me.leaver.rexpocket.ui.HomeKeysTest": 4,
    }),
}


def verify(kind):
    directory, expected = REPORTS[kind]
    problems = []
    for class_name, minimum in expected.items():
        report = directory / f"TEST-{class_name}.xml"
        if not report.is_file():
            problems.append(f"{class_name}: missing report")
            continue
        suite = ET.parse(report).getroot()
        cases = suite.findall("testcase")
        passed = sum(
            case.get("name") != "initializationError"
            and all(case.find(tag) is None for tag in ("failure", "error", "skipped"))
            for case in cases
        )
        print(f"{class_name}: {passed}/{len(cases)} passing; expected at least {minimum}")
        if len(cases) < minimum or passed != len(cases):
            problems.append(f"{class_name}: regression class did not fully pass")
    if problems:
        sys.exit("\n".join(problems))


def print_failures():
    for directory, _ in REPORTS.values():
        for report in sorted(directory.glob("TEST-*.xml")):
            for case in ET.parse(report).getroot().findall("testcase"):
                for tag in ("failure", "error"):
                    failure = case.find(tag)
                    if failure is not None:
                        print(f"{case.get('classname')}.{case.get('name')}: {failure.get('message')}")
                        if failure.text:
                            print(failure.text)


if __name__ == "__main__":
    if len(sys.argv) != 2 or sys.argv[1] not in (*REPORTS, "failures"):
        sys.exit("Usage: check-multi-host-test-reports.py core|app|failures")
    if sys.argv[1] == "failures":
        print_failures()
    else:
        verify(sys.argv[1])
