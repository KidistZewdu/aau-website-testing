<p align="center">
  <img src="assets/aau-logo.png" alt="Addis Ababa University logo" width="112" />
</p>

# AAU Website Testing

This student group project uses Java, Selenium WebDriver and TestNG to evaluate selected Addis Ababa University website workflows. The revised catalog has **72 test cases across 20 scenarios**. Each case keeps its original TC01–TC72 number and belongs to one or more of the 15 documented suites.

## Reviewed results

The [12 December 2026 results snapshot](reports/reviewed-results.csv) records **48 passed, 13 failed, and 11 blocked** cases. The recorded automation result and reviewed outcome are listed separately. A blocked result identifies a prerequisite or evidence limit that prevented a verdict. These results describe the recorded coursework cycle.

Cases cover site navigation, search, programme listings, announcements, documents, responsive layouts, browser and operating-system comparisons, accessibility, and selected form checks. Account and recovery checks require authorized test access. The public input checks validate fields in the browser without submitting the forms.

## Setup

Use Java 21, Maven, and Python 3.10 or later. Run the following from the project root to compile the suite:

```sh
mvn test-compile
python run_aau.py --help
```

For an approved test run, choose a case or suite explicitly:

```sh
python run_aau.py --case TC01
python run_aau.py --suite TSU01
```

The runner uses Chrome by default and supports Firefox. Use `--headed` for a visible browser, `--online` if Maven is allowed to download dependencies, and `--evidence-root` to choose a local evidence folder. Set the appropriate browser binary or driver path through the process environment when needed. Supply any authorized test-account settings through the process environment.

## Files

- [Case catalog](aau-ordered-cases.json) contains the definitions and suite assignments.
- [Ordered TestNG suite](aau-ordered-suite.xml) lists the classes in case order.
- [Python runner](run_aau.py) compiles the project before launching selected cases.
- [Report generator](report_aau.py) builds reports offline from a local evidence cycle and its reviewed decisions.
- [Reviewed results](reports/reviewed-results.csv) contains the public case-level record. Raw execution logs, screenshots and group documents are kept with the coursework records.

The first Git commit contains the earlier ten-case version.

Logo from the [Addis Ababa University website](https://www.aau.edu.et/images/aauLogo.png).
