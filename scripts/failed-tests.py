#!/usr/bin/env python3
"""Print the failed tests in JUnit XML results: class, method and failure message.

    scripts/failed-tests.py <results dir>

CI's emulator job runs it when the job fails (.github/workflows/ci.yml). It only reports, and exits 0
whatever it finds: the step that failed is what fails the job. With GITHUB_STEP_SUMMARY set, the list
also goes to the job summary. Test output is untrusted text: in the log, workflow commands are off
while it prints; in the summary, it's escaped.
"""
import html
import os
import re
import secrets
import sys
import xml.etree.ElementTree as ET
from pathlib import Path

MAX_TESTS = 50
MAX_LINES = 20
MAX_LINE_LENGTH = 500
# GitHub drops a step's summary whole when it's over 1 MiB.
MAX_SUMMARY_BYTES = 900_000

STACK_FRAME = re.compile(r"\s+at \S+\(.*\)\s*$")


def clean(text):
    """One line of printable text: no control characters, escape codes or bidi overrides."""
    text = "".join(c if c.isprintable() else " " for c in text).rstrip()
    return text if len(text) <= MAX_LINE_LENGTH else text[:MAX_LINE_LENGTH] + "…"


def message(problem):
    """The failure message: what comes before the stack trace."""
    # AGP puts the whole trace in the element's text; other writers add a message attribute.
    lines = []
    for line in (problem.text or "").strip().splitlines():
        if STACK_FRAME.match(line):
            break
        lines.append(clean(line))
    if not lines:
        lines = [clean(line) for line in problem.get("message", "").splitlines()]
    if len(lines) > MAX_LINES:
        lines = lines[:MAX_LINES] + ["…"]
    return lines or ["(no message)"]


def read(results):
    """The failed tests as (name, message lines), and notes on what couldn't be read."""
    failed, notes = [], []
    files = sorted(results.rglob("*.xml"))
    if not files:
        notes.append(f"No test results in {results}: the job failed before the tests finished.")
    for file in files:
        try:
            cases = list(ET.parse(file).getroot().iter("testcase"))
        except (ET.ParseError, LookupError, OSError, ValueError) as error:
            notes.append(clean(f"Couldn't read {file}: {error}"))
            continue
        for case in cases:
            name = clean(f"{case.get('classname', '?')}.{case.get('name', '?')}")
            failed += [(name, message(p)) for p in case if p.tag in ("failure", "error")]
    if files and not failed and not notes:
        notes.append("The test results list no failed test: see the log of the step that failed.")
    if len(failed) > MAX_TESTS:
        notes.append(f"Showing the first {MAX_TESTS} of {len(failed)} failures.")
    return failed, notes


def main():
    if len(sys.argv) != 2:
        sys.exit("usage: failed-tests.py <results dir>")
    failed, notes = read(Path(sys.argv[1]))
    title = f"Failed tests: {len(failed) or 'none listed'}"
    shown = failed[:MAX_TESTS]

    # Nothing between these two lines is read as a workflow command; the token can't be guessed.
    token = secrets.token_hex(16)
    print(f"::stop-commands::{token}")
    print(title)
    for name, lines in shown:
        print(f"\n✗ {name}")
        for line in lines:
            print(f"    {line}")
    for note in notes:
        print(f"\n{note}")
    print(f"::{token}::")

    summary = os.environ.get("GITHUB_STEP_SUMMARY")
    if summary:
        blocks = ["\n".join([name, *(f"    {line}" for line in lines)]) for name, lines in shown]
        text = f"### {title}\n\n"
        for block in notes + blocks:
            block = f"<pre>{html.escape(block)}</pre>\n\n"
            if len((text + block).encode()) > MAX_SUMMARY_BYTES:
                text += "The rest is in the job log.\n"
                break
            text += block
        with open(summary, "a", encoding="utf-8") as out:
            out.write(text)


if __name__ == "__main__":
    main()
