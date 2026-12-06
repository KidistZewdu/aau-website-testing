<div align="center">
  <img src="assets/aau-logo.png" alt="Addis Ababa University emblem" width="112" />

  # AAU Website Testing

  **A Java and Selenium testing project for selected public university website workflows**

  `Java 21` · `Selenium WebDriver` · `TestNG` · `Maven`
</div>

## Overview

This software testing and quality assurance group assignment examines selected public pages of the Addis Ababa University website. It combines automated browser checks with manual review of captured evidence. The cases cover navigation, search, contact information, announcements, and document access.

The checks exercise the public website as it appeared during the recorded runs. They do not cover authenticated student or staff functions, and their findings should not be treated as a current assessment of the website.

## What is tested

| Case | Area | Recorded automation | Final report |
| --- | --- | --- | --- |
| TC01 | Emergency services directory | Skipped: content review | Fail after review |
| TC02 | Campus telephone information | Skipped: content review | Fail after review |
| TC03 | Monthly archive links | Fail | Fail |
| TC04 | Unmatched search feedback | Skipped | Blocked |
| TC05 | Public portal programs | Skipped: navigation review | Fail after review |
| TC06 | Library keyword search | Pass | Pass |
| TC07 | Undergraduate program search | Pass | Pass |
| TC08 | Announcement pagination | Pass | Pass |
| TC09 | Admission policy PDF | Skipped: visual review | Pass after review |
| TC10 | News article access | Skipped | Blocked |

### Understanding the results

The saved Maven/TestNG reports contain **3 passed, 1 failed, and 6 skipped** cases. The cases were run individually, so these are the latest saved results for each class, not a single suite run.

The group’s December 2026 report records **4 passed, 4 failed, and 2 blocked** after manual review. The table keeps those final case decisions separate from the automation results. A skipped test is not automatically a pass, and Maven's `BUILD SUCCESS` can occur when a case is skipped.

Execution logs and selected screenshots are available in [`evidence/`](evidence/). The published logs are copies with local paths and contact details redacted; the original evidence remains in the local project. Results describe the observed runs and are not a claim about the website's current state.

## Getting started

### Requirements

- Java 21
- Maven
- Google Chrome and a compatible ChromeDriver (Selenium Manager can resolve the driver when available)
- Network access to the public pages under test

Compile the project without running browser tests:

```sh
mvn -DskipTests test
```

Run one case at a time, for example:

```sh
mvn -Dtest=TC06LibrarySearchTest test
```

On Windows PowerShell, quote the test option if needed:

```powershell
mvn "-Dtest=TC06LibrarySearchTest" test
```

The tests open Chrome and interact with live public pages. Some cases use specific dates or page content, require manual evidence review, or may be affected by website and network changes. Captured evidence is written to `target/aau-evidence/`; Maven reports are written to `target/surefire-reports/`.

## Project structure

```text
src/test/java/   Selenium and TestNG test cases
evidence/        Redacted execution logs and selected screenshots
assets/          University logo used to identify the site under test
pom.xml          Maven dependencies and build configuration
```

## Attribution

This is a student group assignment at Bahir Dar University, testing selected pages of Addis Ababa University's website. The university emblem is sourced from the [AAU website](https://www.aau.edu.et/images/aauLogo.png) and belongs to its respective owner. Its use identifies the website under test; it does not imply university endorsement.
