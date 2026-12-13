"""Rebuild AAU's reviewed CSV, JSON and Markdown reports from saved evidence."""

import argparse
from collections import Counter, defaultdict
import csv
from datetime import date
from io import StringIO
import json
import os
from pathlib import Path, PurePosixPath
import re
from statistics import median
from tempfile import TemporaryDirectory
from urllib.parse import quote
import xml.etree.ElementTree as ET


ROOT = Path(__file__).resolve().parent
STATUSES = ("Pass", "Fail", "Blocked", "Not Run")
EXECUTION_FIELDS = (
    "case_id scenario title automation outcome review_state reason attempt evidence started_at website_interaction "
    "planned_owner browser os latest_attempt latest_automation latest_outcome latest_review_state latest_evidence "
    "execution_date selected_website_interaction defect_ids record_date_utc record_kind observation_ids cleanup "
    "supporting_evidence remaining_detail_review executor execution_record post_condition actual_result notes"
).split()


def read_json(path):
    return json.loads(path.read_text(encoding="utf-8-sig"))


def csv_text(rows, columns):
    stream = StringIO(newline="")
    writer = csv.DictWriter(stream, fieldnames=columns, extrasaction="ignore")
    writer.writeheader()
    writer.writerows(rows)
    return stream.getvalue()


def markdown_cell(value):
    return str(value or "—").replace("|", "\\|").replace("\n", "<br>")


def execution_record(result):
    if result.get("record_kind") == "Student-reported manual check":
        date_text = result.get("reported_date", "")
        if not date_text:
            return "Our group did not record the manual execution date."
        day = date.fromisoformat(date_text)
        return f"{day.day} {day:%B %Y} (reported by our group)."
    stamp = result.get("started_at", "")
    if not stamp:
        return "Execution or prerequisite-check time was not recorded."
    day = date.fromisoformat(stamp[:10])
    recorded = f"{day.day} {day:%B %Y} at {stamp[11:19]} UTC"
    if result.get("record_kind") == "Browser prerequisite check":
        return f"Test steps not executed. Prerequisites checked on {recorded}."
    return recorded


def apply_case_record(result, stored):
    result["execution_record"] = execution_record(result)
    result["executor"] = result.get("executor") or "Individual tester not recorded."
    if stored and stored.get("attempt") == result["attempt"]:
        result.update({name: stored[name] for name in ("post_condition", "actual_result", "notes")})
        return
    cleanup = result.get("cleanup")
    post = f"Our attempt record says “{cleanup}”." if cleanup else "Our records do not show a final browser state."
    result.update(post_condition=post, actual_result=result["reason"], notes=f"Raw TestNG {result['automation']}.")


def testng_outcome(attempt):
    report = attempt / "testng/testng-results.xml"
    if not report.is_file():
        return "TestNG report unavailable"
    counts = ET.parse(report).getroot().attrib
    found = [status for key, status in (("passed", "PASS"), ("failed", "FAIL"), ("skipped", "SKIP"))
             if counts.get(key) == "1"]
    if counts.get("total") != "1" or len(found) != 1:
        raise ValueError(f"Expected one raw TestNG result in {report}")
    return found[0]


def verify_suite_map(catalog):
    cases = catalog["cases"]
    by_case = {case["id"]: case["suites"] for case in cases}
    if len(by_case) != len(cases):
        raise ValueError("Our case catalog contains duplicate case IDs.")
    suites = catalog["documentedSuites"]
    by_suite = {suite["fields"]["Test Suite ID"]: suite["case_ids"] for suite in suites}
    if len(by_suite) != len(suites) or len(by_suite) != catalog["expectedSuiteCount"]:
        raise ValueError("Our documented suite count does not match the case catalog.")
    assignments = defaultdict(list)
    for suite, members in by_suite.items():
        for case in members:
            assignments[case].append(suite)
    if dict(assignments) != by_case or any(len(suites) != 1 for suites in by_case.values()):
        raise ValueError("Our suite definitions and case assignments must agree for every case.")
    return len(by_suite)


def evidence_path(cycle, reference):
    """Keep saved logical references portable and inside the supplied cycle."""
    logical = PurePosixPath(reference)
    if logical.parts[:2] != ("evidence", cycle.name) or ".." in logical.parts:
        raise ValueError(f"Evidence reference is outside this cycle: {reference}")
    target = cycle.joinpath(*logical.parts[2:]).resolve()
    if not target.is_relative_to(cycle) or not target.exists():
        raise ValueError(f"Saved evidence reference is missing or outside this cycle: {reference}")
    return target


def link(label, target, reports):
    try:
        relative = Path(os.path.relpath(target, reports)).as_posix()
        url = quote(relative, safe="/.")
    except ValueError:
        url = target.as_uri()
    return f"[{label}]({url}{'/' if target.is_dir() else ''})"


def read_attempt(cycle, case_id, attempt, review):
    result = attempt / "result.json"
    sources = [path for path in (result, attempt / "browser-record.json", attempt / "manual-record.json") if path.is_file()]
    if len(sources) != 1:
        raise ValueError(f"Expected one primary evidence record for {case_id}/{attempt.name}.")
    source = sources[0]
    raw = read_json(source)
    manual = source.name == "manual-record.json"
    browser_check = source.name == "browser-record.json"
    if manual or browser_check:
        if not review or (attempt / "testng/testng-results.xml").exists():
            raise ValueError(f"{source.name} requires an explicit saved decision and has no raw TestNG result: {attempt}")
        automated = "Not applicable"
    else:
        automated = testng_outcome(attempt)
    if raw and raw.get("caseId") != case_id:
        raise ValueError(f"Case ID does not match the attempt folder: {source}")
    if raw and "automationOutcome" in raw and automated != raw["automationOutcome"]:
        raise ValueError(f"Raw TestNG and result.json disagree for {case_id}/{attempt.name}.")
    if review and review.get("raw_automation", automated) != automated:
        raise ValueError(f"Saved review and raw TestNG disagree for {case_id}/{attempt.name}.")

    outcome = review.get("outcome", raw.get("reviewedOutcome")) or "Blocked"
    state = review.get("review_state", raw.get("reviewState") or "Pending Review")
    if outcome == "—" and state == "Pending Review":
        outcome = "Blocked"
    reason = review.get("reason", raw.get("reason") or "Our attempt has no completed result record.")
    stamp = raw.get("startedAt", "")
    reported_date = raw.get("executionDate", "") if manual else ""
    day_text = reported_date if manual else stamp[:10]
    day = date.fromisoformat(day_text) if day_text else None
    environment = raw.get("environment") or {}
    visited = bool(raw.get("websiteInteractionStarted"))
    cleanup = raw.get("cleanup", "")
    prerequisite = not manual and cleanup == "Browser not started" and not visited and bool(day)
    execution_day = f"{day.day} {day:%B %Y}" if day and (visited or outcome in {"Pass", "Fail"}) else ""
    if manual:
        kind = "Student-reported manual check"
    elif prerequisite:
        kind = "Browser prerequisite check"
    elif browser_check:
        kind = "Direct browser check"
    else:
        kind = "Recorded test attempt"
    executor = (raw.get("executor") or "").strip()
    if not executor and prerequisite:
        executor = "Prerequisite check. Individual checker not recorded."
    elif not executor and manual:
        executor = "Our group's manual check. Individual tester not recorded."
    elif not executor and browser_check:
        executor = "Browser-assisted check. Individual student tester not recorded."

    return dict(
        attempt=attempt.name, automation=automated, outcome=outcome, review_state=state, reason=reason,
        evidence=f"evidence/{cycle.name}/{case_id}/{attempt.name}", started_at=stamp,
        selected_website_interaction=visited, execution_date=execution_day, cleanup=cleanup,
        record_date_utc=day.isoformat() if day and not manual else "",
        record_kind=kind, executor=executor, reported_date=reported_date,
        browser=f"{environment.get('browser', '')} {environment.get('browserVersion', '')}".strip(),
        os=environment.get("os", ""), driver=environment.get("driverVersion", ""), viewport=environment.get("viewport", ""),
        review=review,
    )


def summarize(catalog, cycle, reviews, case_records=None):
    results, evidence = [], {}
    for case in catalog["cases"]:
        cid = case["id"]
        attempts = sorted(
            (p for p in (cycle / cid).glob("attempt-*") if p.is_dir() and re.fullmatch(r"attempt-[1-9]\d*", p.name)),
            key=lambda path: int(path.name.removeprefix("attempt-")),
        )
        records = [read_attempt(cycle, cid, p, reviews.get(f"{cid}/{p.name}", {})) for p in attempts]
        evidence[cid] = records
        case_info = {
            "case_id": cid, "scenario": case["scenario"], "title": case["title"], "planned_owner": case["fields"]["Test Executed by"],
            "website_interaction": any(record["selected_website_interaction"] for record in records),
        }
        if not records:
            results.append(dict(case_info, outcome="Not Run", automation="—", review_state="—",
                                reason="Our records contain no attempt for this case.", attempt="", evidence="", review={}))
            continue
        latest = records[-1]
        # An unsuccessful retry remains visible alongside the previous completed assessment.
        verdict = next((r for r in reversed(records) if r["outcome"] in {"Pass", "Fail"} and r["review_state"] == "Complete"), latest)
        saved_attempt = (case_records or {}).get(cid, {}).get("attempt")
        if verdict["outcome"] == "Blocked" and saved_attempt and saved_attempt != latest["attempt"]:
            # A later blocked retry can stop before reaching the steps documented in the selected record.
            selected = next((r for r in records if r["attempt"] == saved_attempt), None)
            if selected and selected["outcome"] == "Blocked" and selected["review_state"] == "Complete":
                verdict = selected
        result = dict(case_info, **verdict)
        result.update({f"latest_{field}": latest[field] for field in ("attempt", "automation", "outcome", "review_state", "evidence")})
        if verdict is not latest:
            result["reason"] += f" A later {latest['attempt']} did not establish a new verdict. {latest['reason']}"
        results.append(result)

    known = {f"{cid}/{r['attempt']}" for cid, attempts in evidence.items() for r in attempts}
    if unknown := reviews.keys() - known:
        raise ValueError(f"Saved review refers to a missing attempt in this cycle: {min(unknown)}")
    return results, evidence


def validate_decisions(decisions):
    if not isinstance(decisions, dict) or not isinstance(decisions.get("reviews"), dict) or not decisions["reviews"]:
        raise ValueError("The saved reviewed decisions file must contain a nonempty 'reviews' object.")
    for attempt, review in decisions["reviews"].items():
        pending = isinstance(review, dict) and review.get("outcome") == "—" and review.get("review_state") == "Pending Review"
        if (not re.fullmatch(r"TC\d+/attempt-[1-9]\d*", attempt) or not isinstance(review, dict)
                or not (review.get("outcome") in STATUSES or pending) or not review.get("review_state") or not review.get("reason")):
            raise ValueError(f"Saved decision must include a valid outcome, review state and reason for {attempt}.")


def attach_findings(results, decisions, cycle):
    confirmed, observations = [], []
    ids = defaultdict(lambda: {"defect_ids": [], "observation_ids": []})
    case_lookup = {r["case_id"]: r for r in results}
    registered = [*decisions.get("defects", []), *decisions.get("observations", [])]
    for item in registered:
        observation = item.get("classification") == "Observation" or not item.get("id")
        (observations if observation else confirmed).append(item)
        key = "observation_ids" if observation else "defect_ids"
        for cid in [item["case_id"], *item.get("related_case_ids", [])]:
            if cid not in case_lookup:
                raise ValueError(f"Finding refers to an unknown case: {cid}")
            if item.get("id"):
                ids[cid][key].append(item["id"])
        for reference in [item.get("evidence"), *item.get("related_evidence", [])]:
            if reference:
                evidence_path(cycle, reference)
    for result in results:
        cid = result["case_id"]
        for key, value in ids[cid].items():
            result[key] = ", ".join(dict.fromkeys(value))
        review = result["review"]
        supporting = list(review.get("supporting_evidence", []))
        # The lead case of an observation also carries its recorded corroborating attempts.
        for item in observations:
            if item.get("id") and item["case_id"] == cid:
                supporting.extend(item.get("related_evidence", []))
        for reference in supporting:
            evidence_path(cycle, reference)
        result["supporting_evidence"] = ", ".join(dict.fromkeys(supporting))
        result["remaining_detail_review"] = review.get("remaining_detail_review", "")
    return confirmed, observations


def observation_history(decisions, current, confirmed, results, cycle, review_file):
    saved = decisions.get("observation_history")
    if saved is None:
        companion = review_file.with_name("observations.json")
        saved = read_json(companion) if companion.is_file() else []
    if not isinstance(saved, list):
        raise ValueError("Saved observation history must be a list of records.")
    active_ids = {item["id"] for item in current if item.get("id")}
    confirmed_ids = {item["id"] for item in confirmed}
    retained = []
    for item in saved:
        identifier = item.get("id")
        if identifier not in active_ids:
            if identifier in confirmed_ids:
                item = dict(item, historical=True, current_classification="Confirmed defect")
            retained.append(item)
    reasons = {result["case_id"]: result["reason"] for result in results}
    for item in current:
        if identifier := item.get("id"):
            historical = next((old for old in saved if old.get("id") == identifier), {})
            retained.append(dict({**historical, **item}, reason=reasons[item["case_id"]]))
        elif item not in retained:
            retained.append(item)
    for item in retained:
        if reference := item.get("evidence"):
            evidence_path(cycle, reference)
    return retained


def render_timing(lines, results, decisions, cycle, reports, review_file):
    timing_approval = decisions.get("timing_approval", {})
    if timing_approval.get("approved_before_execution"):
        lines += ["\n## Our agreed coursework timing checks\n",
                  f"Our saved agreement was recorded at {timing_approval['confirmed_at_utc']} before execution."]
        approval_record = review_file.parent / timing_approval["record"]
        if not approval_record.is_file():
            approval_record = cycle.parent.parent / "reports" / timing_approval["record"]
        if approval_record.is_file():
            lines.append(link("Timing agreement record", approval_record, reports))
    else:
        lines += ["\n## Our coursework timing measurements\n"]
    for result in results:
        if not result["evidence"]:
            continue
        timing = evidence_path(cycle, result["evidence"]) / "timing.csv"
        if not timing.is_file():
            continue
        groups = defaultdict(list)
        with timing.open(encoding="utf-8", newline="") as samples:
            for sample in csv.DictReader(samples):
                key = sample.get("page", "Library"), sample["metric"], float(sample["limit_ms"])
                groups[key].append(float(sample["milliseconds"]))
        for (page, metric, limit), readings in groups.items():
            lines.append(f"- {result['case_id']} {page} {metric}. Median {median(readings):.1f} ms across {len(readings)} visits. "
                         f"Coursework limit {limit:g} ms. {link('Raw readings', timing, reports)}.")


def render_index(results, evidence, headline, cycle, reports):
    lines = ["# Our AAU evidence index", "", headline, ""]
    for result in results:
        cid = result["case_id"]
        lines += [f"## {cid} {result['title']}", ""]
        records = evidence[cid]
        if not records:
            lines += ["Our records contain no attempt.", ""]
        for record in records:
            folder = evidence_path(cycle, record["evidence"])
            marker = "Selected verdict" if record["attempt"] == result["attempt"] else "Other recorded attempt"
            lines.append(f"- {link(cid + ' ' + record['attempt'], folder, reports)}. Raw TestNG {record['automation']}. "
                         f"Reviewed {record['outcome']} ({record['review_state']}). {marker}. "
                         f"{record['started_at'] + '. ' if record['started_at'] else ''}"
                         f"{record['record_kind']}. {record['browser'] + '. ' if record['browser'] else ''}"
                         f"{record['executor'] or 'Individual tester not recorded.'}")
            if record["record_kind"] == "Student-reported manual check":
                lines.append(f"  - {execution_record(record)} {record['os'] + '.' if record['os'] else ''}")
            if record["driver"] or record["viewport"]:
                lines.append(f"  - Driver {record['driver'] or 'unrecorded'}. Viewport {record['viewport'] or 'unrecorded'}.")
            if record["record_kind"] == "Browser prerequisite check":
                lines.append(f"  - Prerequisite check on {record['record_date_utc']}. Browser not started.")
            saved = ["result.json", "browser-record.json", "manual-record.json", "execution.log",
                     "testng/testng-results.xml", "review-notes.md", "continuation-review.md"]
            local = [link(name, folder / name, reports) for name in saved if (folder / name).is_file()]
            if local:
                lines.append("  - " + ", ".join(local))
        if result["supporting_evidence"]:
            lines.append("Our supporting attempts. " + ", ".join(
                link(ref, evidence_path(cycle, ref), reports) for ref in result["supporting_evidence"].split(", ")))
        if result["evidence"]:
            folder = evidence_path(cycle, result["evidence"])
            for name in dict.fromkeys(result["review"].get("key_files", []) + result["review"].get("evidence", [])):
                parts = PurePosixPath(name)
                if parts.is_absolute() or ".." in parts.parts:
                    raise ValueError(f"Invalid saved supporting filename: {name}")
                if re.match(r"^TC\d+/attempt-\d+/", name):
                    saved_path = cycle / name
                else:
                    saved_path = folder / name
                if saved_path.is_file() and saved_path.resolve().is_relative_to(cycle):
                    lines.append(f"- {link(name, saved_path, reports)}")
        if result["remaining_detail_review"]:
            lines.append(result["remaining_detail_review"])
        lines.append("")
    return "\n".join(lines) + "\n"


def render(catalog, cycle, reports, review_file, decisions):
    suite_count = verify_suite_map(catalog)
    scenario_count = len({case["scenario"] for case in catalog["cases"]})
    results, evidence = summarize(catalog, cycle, decisions["reviews"], decisions.get("case_records"))
    defects, observations = attach_findings(results, decisions, cycle)
    history = observation_history(decisions, observations, defects, results, cycle, review_file)
    for result in results:
        apply_case_record(result, decisions.get("case_records", {}).get(result["case_id"]))
    counts = Counter(result["outcome"] for result in results)
    attempt_count = sum(len(attempts) for attempts in evidence.values())
    headline = (f"Our {len(results)} unique cases cover {scenario_count} scenarios in {suite_count} suites and total "
                + ", ".join(f"{counts[s]} {s}" for s in STATUSES)
                + f". We recorded {attempt_count} attempts.")
    summary = ["# Our AAU execution summary", "", headline, "",
               "We keep raw TestNG results separate from our reviewed outcomes. "
               "The selected attempt supports our verdict. We record later attempts separately.", ""]
    for invocation in sorted((cycle / "invocations").glob("*/status.json")):
        run = read_json(invocation)
        build = invocation.with_name("build.log")
        suffix = " " + link("Build console", build, reports) if build.is_file() else ""
        summary.append(f"- Maven {run.get('invocation', invocation.parent.name)}. "
                       f"Compile exit {run.get('buildExit')}. Execution exit {run.get('mavenExit', 'unavailable')}.{suffix}")
    render_timing(summary, results, decisions, cycle, reports, review_file)
    details = ["# Our detailed test records", "", headline]
    notes = ["# Our case presentation notes", "",
             "We use these steps to explain our test design. The reviewed result below each procedure gives what our evidence shows."]
    trace = []
    for case, result in zip(catalog["cases"], results, strict=True):
        selected = result["evidence"]
        review = result["review"]
        summary += [f"\n### {result['case_id']} {result['title']}\n",
                    f"**{result['outcome']}**. {result['actual_result']}",
                    result["execution_record"], result["executor"],
                    f"Raw TestNG {result['automation']}."]
        if selected:
            summary.append(link("Selected attempt", evidence_path(cycle, selected), reports))
        if result["attempt"] != result.get("latest_attempt") and result.get("latest_evidence"):
            summary.append(link(f"Later attempt {result['latest_attempt']} ({result['latest_outcome']})",
                                evidence_path(cycle, result["latest_evidence"]), reports))
        for key, label in (("defect_ids", "Defect"), ("observation_ids", "Observation")):
            if result[key]:
                summary += [f"{label} [{finding}](defects-and-observations.md#{finding.lower()})." for finding in result[key].split(", ")]
        if result["remaining_detail_review"]:
            summary.append(result["remaining_detail_review"])

        trace.append({"case_id": result["case_id"], "scenario": result["scenario"], "title": result["title"],
                      "suite": ", ".join(case["suites"]), "implementation": f"src/test/java/{case['className']}.java",
                      "source": f"{catalog['sourceFile']} §§3.2–3.3. {catalog['suiteSourceFile']} §3.4.",
                      "follow_up_reviewed_outcome": result["outcome"] if "key_files" in review else "",
                      "follow_up_evidence": selected if "key_files" in review else "",
                      "reviewed_outcome": result["outcome"], "verdict_evidence": selected,
                      "executor": result["executor"], "execution_record": result["execution_record"],
                      "defect_ids": result["defect_ids"], "supporting_evidence": result["supporting_evidence"],
                      "observation_ids": result["observation_ids"]})
        fields = dict(case["fields"])
        fields["Test Executed by"] = result["executor"]
        fields["Date of the Test Execution"] = result["execution_record"]
        fields["Post-Condition"] = result["post_condition"]
        fields["Actual Result"] = result["actual_result"]
        fields["Status"] = result["outcome"]
        fields["Notes"] = result["notes"]
        details += [f"\n## {case['id']} {case['title']}\n", "| Field | Value |", "| --- | --- |"]
        details += [f"| {key} | {markdown_cell(value)} |" for key, value in fields.items()]
        java = cycle.parent.parent / trace[-1]["implementation"]
        presentation = case["presentation"].replace("# ", "## ", 1)
        for previous, revised in (("**Purpose**", "**Our test purpose**"),
                                  ("**Preconditions and test data**", "**Our preconditions and test data**"),
                                  ("**Demonstration steps**", "**Steps we demonstrate**"),
                                  ("**Expected result**", "**Our expected result**"),
                                  ("**Evidence and limitations**", "**Our evidence and limitations**")):
            presentation = presentation.replace(previous, revised)
        notes += ["\n" + presentation]
        if java.is_file():
            notes.append(link("Java implementation", java, reports))
        notes += [f"\nOur reviewed outcome is {result['outcome']}. {result['actual_result']}",
                  result["execution_record"], result["executor"], result["notes"] + "\n"]

    findings = ["# Our defects and observations", "", f"We recorded {len(defects)} confirmed defects.", ""]
    for section, items in (("Confirmed defects", defects), ("Observations", observations)):
        findings += [f"## {section}", ""]
        for item in items:
            if item.get("id"):
                findings += [f'<a id="{item["id"].lower()}"></a>', f"### {item['id']} {item['title']}", "",
                             item["description"], "", item["steps"], "", item["status"] + ".", ""]
            else:
                findings += [f"### {item['case_id']}", "", item["reason"], ""]
            evidence_refs = [item.get("evidence"), *item.get("related_evidence", [])]
            findings += [link(ref, evidence_path(cycle, ref), reports) for ref in evidence_refs if ref] + [""]
    findings += ["Our complete observation records, including older observations, are in [observations.json](observations.json).", ""]
    checkpoint = {
        "cycleId": cycle.name, "uniqueCases": len(results), "executionAttempts": attempt_count,
        "scenarios": scenario_count, "suites": suite_count, "counts": {status: counts[status] for status in STATUSES},
        "completedCaseAttempts": [result["case_id"] for result in results if result["attempt"]],
        "blocked": {r["case_id"]: r["actual_result"] + " " + r["notes"] for r in results if r["outcome"] == "Blocked"},
        "pendingReviews": {r["case_id"]: r["reason"] for r in results if r["review_state"] == "Pending Review"},
        "remainingDetails": {r["case_id"]: r["remaining_detail_review"] for r in results if r["remaining_detail_review"]},
        "remainingUnattempted": [r["case_id"] for r in results if r["outcome"] == "Not Run"],
        "prerequisiteChecks": {r["case_id"]: {"record_date_utc": r["record_date_utc"], "browser_started": False,
                                             "checked_at_utc": r["started_at"]}
                               for r in results if r.get("record_kind") == "Browser prerequisite check"},
    }
    return {
        "execution-summary.csv": csv_text(results, EXECUTION_FIELDS),
        "traceability.csv": csv_text(trace, list(trace[0])),
        "execution-summary.md": "\n".join(summary) + "\n",
        "evidence-index.md": render_index(results, evidence, headline, cycle, reports),
        "detailed-case-records.md": "\n".join(details) + "\n",
        "presentation-notes.md": "\n".join(notes) + "\n",
        "defects-and-observations.md": "\n".join(findings) + "\n",
        **{name: json.dumps(data, ensure_ascii=False, indent=2) + "\n" for name, data in (
            ("review-checkpoint.json", checkpoint), ("defects.json", defects), ("observations.json", history)
        )},
    }


def publish(reports, files):
    reports.parent.mkdir(parents=True, exist_ok=True)
    with TemporaryDirectory(prefix=".aau-report-", dir=reports.parent) as temp:
        staged = Path(temp)
        for name, data in files.items():
            (staged / name).write_text(data, encoding="utf-8-sig" if name.endswith(".csv") else "utf-8", newline="")
        reports.mkdir(exist_ok=True)
        for name in files:
            os.replace(staged / name, reports / name)


def main():
    parser = argparse.ArgumentParser(description=__doc__)
    parser.add_argument("cycle", type=Path, help="Evidence cycle folder")
    parser.add_argument("--catalog", type=Path, default=ROOT / "aau-ordered-cases.json")
    parser.add_argument("--reviews", required=True, type=Path, help="Saved reviewed decisions JSON")
    parser.add_argument("--reports", required=True, type=Path, help="Separate output folder for generated reports")
    args = parser.parse_args()
    reviews, reports, cycle, catalog = (path.resolve() for path in (args.reviews, args.reports, args.cycle, args.catalog))
    try:
        if not reviews.is_file():
            raise ValueError(f"Saved reviewed decisions are required. File not found: {reviews}")
        decisions = read_json(reviews)
        validate_decisions(decisions)
        if not cycle.is_dir():
            raise ValueError(f"Evidence cycle folder not found: {cycle}")
        if (reports.is_relative_to(ROOT / "reports") or reports.is_relative_to(catalog.parent / "reports")
                or reviews.is_relative_to(reports) or catalog.is_relative_to(reports)
                or reports.is_relative_to(cycle) or cycle.is_relative_to(reports)):
            raise ValueError("Choose a separate --reports folder outside our reviewed reports and evidence.")
        files = render(read_json(catalog), cycle, reports, reviews, decisions)
        publish(reports, files)
    except (ValueError, OSError, KeyError, TypeError, ET.ParseError) as exc:
        parser.exit(2, f"AAU report generation stopped: {exc}\n")
    print(f"Generated {len(files)} CSV, JSON and Markdown reports in {reports}.")


if __name__ == "__main__":
    main()
