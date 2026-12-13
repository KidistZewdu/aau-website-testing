"""Run a documented AAU selection in one serial Maven invocation. Requires Python 3.10+."""

import argparse
import importlib
import json
import os
from pathlib import Path
import re
import shutil
import subprocess
import sys
from datetime import datetime, timezone
from uuid import uuid4
import xml.etree.ElementTree as ET

ROOT = Path(__file__).resolve().parent
MANIFEST = ROOT / "aau-ordered-cases.json"
ID = re.compile(r"AAU-\d{8}T\d{6}Z-[a-f0-9]{8}\Z")
SECRET_KEYS = ("AAU_TEST_USERNAME", "AAU_TEST_PASSWORD", "AAU_TEST_RECOVERED_PASSWORD",
               "AAU_RECOVERY_EMAIL", "AAU_RECOVERY_INBOX", "AAU_RECOVERY_INBOX_PASSWORD")


def timestamp():
    return datetime.now().astimezone().isoformat()


def write_json(path, value):
    temporary = path.with_suffix(".next.json")
    temporary.write_text(json.dumps(value, indent=2, ensure_ascii=False) + "\n", encoding="utf-8")
    temporary.replace(path)


def read_json(path):
    return json.loads(path.read_text(encoding="utf-8"))


def maven_call(maven, options, directory, label):
    log = directory / f"{label}.log"
    started = timestamp()
    code = None
    secrets = sorted((os.environ[key] for key in SECRET_KEYS if os.environ.get(key)), key=len, reverse=True)
    with log.open("x", encoding="utf-8", newline="\n") as output:
        output.write(f"{started} Started Maven {label}\n")
        output.flush()
        try:
            with subprocess.Popen([maven, *options], cwd=ROOT, stdout=subprocess.PIPE,
                                  stderr=subprocess.STDOUT, text=True, encoding="utf-8", errors="replace") as child:
                try:
                    for line in child.stdout:
                        for secret in secrets:
                            line = line.replace(secret, "[redacted]")
                        output.write(line)
                        output.flush()
                        if line.startswith("[AAU "):
                            print(line.rstrip(), flush=True)
                    code = child.wait()
                except KeyboardInterrupt:
                    child.terminate()
                    child.wait()
                    raise
        finally:
            output.write(f"\n{timestamp()} Maven {label} exit {code}\n")
    return code


def attempt_folders(cycle, case_id):
    case_dir = cycle / case_id
    if not case_dir.exists():
        return []
    return sorted((path for path in case_dir.glob("attempt-*") if path.is_dir()
                   and path.name.removeprefix("attempt-").isdigit()),
                  key=lambda path: int(path.name.removeprefix("attempt-")))


def lock_cycle(path):
    lock = path.open("a+b")
    try:
        if os.name == "nt":
            msvcrt = importlib.import_module("msvcrt")
            lock.seek(0)
            msvcrt.locking(lock.fileno(), msvcrt.LK_NBLCK, 1)
        else:
            fcntl = importlib.import_module("fcntl")
            fcntl.flock(lock, fcntl.LOCK_EX | fcntl.LOCK_NB)
    except OSError:
        lock.close()
        raise SystemExit("This cycle already has an active runner.") from None
    return lock


def copy_console(cycle, invocation):
    console = invocation / "maven-console.log"
    if not console.exists():
        return
    current = None
    try:
        for line in console.read_text(encoding="utf-8").splitlines(keepends=True):
            start = re.match(r"\[AAU START\] (TC\d{2})/(attempt-\d+)\s*$", line)
            if start:
                if current:
                    current.close()
                path = cycle / start.group(1) / start.group(2) / "maven-console.log"
                current = path.open("x", encoding="utf-8") if not path.exists() else None
            if current:
                current.write(line)
                if line.startswith("[AAU END]"):
                    current.close()
                    current = None
    finally:
        if current:
            current.close()


def run(args, catalog, cycle, selection):
    invocation = cycle / "invocations" / ("invocation-" + uuid4().hex[:8])
    invocation.mkdir(parents=True)
    current = []
    for case in selection:
        folders = attempt_folders(cycle, case["id"])
        if args.resume and not args.retry_case and any((p / "result.json").is_file() for p in folders):
            continue
        number = int(folders[-1].name.removeprefix("attempt-")) + 1 if folders else 1
        current.append({**case, "attempt": f"attempt-{number}", "browser": args.browser})
    state = {"invocation": invocation.name, "startedAt": timestamp(), "cases": current,
             "performanceLimitsApproved": args.approve_performance, "browser": args.browser,
             "portabilityVariant": args.portability_variant}
    plan = invocation / "plan.json"
    write_json(plan, state)
    if not current:
        print("No selected cases remain. Use --retry-case to record a deliberate rerun.")
        return 0
    maven = shutil.which("mvn.cmd" if os.name == "nt" else "mvn")
    if not maven:
        state.update(endedAt=timestamp(), phase="Maven unavailable", buildExit=None)
        write_json(invocation / "status.json", state)
        print("Maven was not found. No website case started.", file=sys.stderr)
        return 2
    build_options = ["-B", "-ntp", "-Dstyle.color=never"]
    if not args.online:
        build_options.append("-o")
    if args.maven_repo:
        build_options.append(f"-Dmaven.repo.local={args.maven_repo}")
    print(f"Cycle {cycle.name}. Compiling before website execution.", flush=True)
    maven_call(maven, ["-version"], invocation, "maven-version")
    version_log = (invocation / "maven-version.log").read_text(encoding="utf-8")
    maven_version = re.search(r"Apache Maven ([^\s\x1b]+)", version_log)
    state["buildExit"] = maven_call(maven, [*build_options, "test-compile"], invocation, "build")
    if state["buildExit"]:
        state.update(endedAt=timestamp(), phase="Compilation failed")
        write_json(invocation / "status.json", state)
        print(f"Compilation failed. See {invocation / 'build.log'}")
        return 2
    properties = [f"-Daau.invocation={plan}", f"-Daau.headless={str(not args.headed).lower()}",
                  f"-Daau.performance.approved={str(args.approve_performance).lower()}",
                  f"-Daau.portability.variant={args.portability_variant}",
                  f"-Dsurefire.reportsDirectory={invocation / 'surefire'}", "-Dtest=AauOrderedExecutionTest"]
    if maven_version:
        properties.append(f"-Daau.mavenVersion={maven_version.group(1)}")
    for variable, property_name in (("AAU_CHROMEDRIVER", "webdriver.chrome.driver"),
                                   ("AAU_GECKODRIVER", "webdriver.gecko.driver")):
        if os.environ.get(variable):
            properties.append(f"-D{property_name}={os.environ[variable]}")
    state.update(phase="Running", buildExit=0)
    write_json(invocation / "status.json", state)
    try:
        state["mavenExit"] = maven_call(maven, [*build_options, *properties, "surefire:test"], invocation, "maven-console")
        state["phase"] = "Maven finished"
    except KeyboardInterrupt:
        state["phase"] = "Interrupted"
        raise
    finally:
        state["endedAt"] = timestamp()
        write_json(invocation / "status.json", state)
        copy_console(cycle, invocation)
    return state["mavenExit"]


def main():
    parser = argparse.ArgumentParser(description=__doc__)
    select = parser.add_mutually_exclusive_group()
    select.add_argument("--case", type=str.upper)
    select.add_argument("--suite", type=str.upper)
    select.add_argument("--resume", metavar="CYCLE")
    parser.add_argument("--retry-case", action="append", type=str.upper, help="rerun a case within --resume CYCLE, repeat for several")
    parser.add_argument("--browser", choices=("chrome", "firefox"), default="chrome")
    parser.add_argument("--headed", action="store_true")
    parser.add_argument("--online", action="store_true", help="allow Maven dependency downloads")
    parser.add_argument("--maven-repo", type=Path)
    parser.add_argument("--approve-performance", action="store_true", help="use the approved coursework limits")
    parser.add_argument("--portability-variant", choices=("comparison", "windows11", "arch"), default="comparison")
    parser.add_argument("--evidence-root", type=Path, default=ROOT / "evidence")
    args = parser.parse_args()
    catalog = read_json(MANIFEST)
    classes = [node.attrib["name"] for node in ET.parse(ROOT / "aau-ordered-suite.xml").findall("./test/classes/class")]
    if classes != [case["className"] for case in catalog["cases"]]:
        parser.error("The ordered suite and documented case catalog disagree")
    if args.retry_case and not args.resume:
        parser.error("--retry-case requires --resume CYCLE")
    selection = catalog["cases"]
    if args.case or args.retry_case:
        requested = {args.case} if args.case else set(args.retry_case)
        selection = [case for case in selection if case["id"] in requested]
        if {case["id"] for case in selection} != requested:
            parser.error("One or more requested cases are missing from the catalog")
    if args.suite:
        selection = [case for case in selection if args.suite in case["suites"]]
    if not selection:
        parser.error("The requested case or documented suite is not in the current manifest")
    evidence_root = args.evidence_root.resolve()
    if args.resume:
        if not ID.fullmatch(args.resume):
            parser.error("Invalid cycle ID")
        cycle = evidence_root / args.resume
        preserved = read_json(cycle / "cycle.json")
        if preserved["sourceSha256"] != catalog["sourceSha256"]:
            parser.error("The case specification changed. Start a new cycle.")
        if not args.retry_case:
            selection = [case for case in selection if case["id"] in preserved["selected"]]
            args.approve_performance = preserved["performanceLimitsApproved"]
            args.browser = preserved["browser"]
            args.portability_variant = preserved["portabilityVariant"]
    else:
        cycle = evidence_root / (datetime.now(timezone.utc).strftime("AAU-%Y%m%dT%H%M%SZ-") + uuid4().hex[:8])
        cycle.mkdir(parents=True)
        write_json(cycle / "cycle.json", {"cycleId": cycle.name, "createdAt": timestamp(), "sourceSha256": catalog["sourceSha256"],
                   "selected": [case["id"] for case in selection], "performanceLimitsApproved": args.approve_performance,
                   "browser": args.browser, "portabilityVariant": args.portability_variant})
    with lock_cycle(cycle / "active.lock"):
        return run(args, catalog, cycle, selection)


if __name__ == "__main__":
    sys.exit(main())
