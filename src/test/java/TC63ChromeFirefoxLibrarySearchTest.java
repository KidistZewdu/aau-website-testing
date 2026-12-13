/**
 * TC63 Verify search on Chrome and Firefox.
 *
 * Purpose. Check whether a selected keyword search works on both browsers.
 *
 * Preconditions. Chrome and Firefox are available on Windows 11.
 *
 * Data. library and the same category, Chrome and Firefox.
 *
 * Steps. 1. Search for library in Chrome using the selected category. 2. Record the result. 3. Repeat in
 * Firefox with the same data and similar conditions. 4. Compare outcomes.
 *
 * Expected. Both browsers complete the search and display relevant results when matching content exists.
 *
 * Evidence and cleanup. Record separate environment details, results and supporting evidence for each
 * environment.
 *
 * Limitations. Record separate outcomes and versions. Exact counts may change with live content.
 *
 * AauNonFunctionalCheck records the locators, bounded waits and concrete evidence.
 * AauCase records the actual environment and closes the browser session.
 */
public final class TC63ChromeFirefoxLibrarySearchTest extends AauWindowsBrowserComparison {
    @Override
    protected String caseId() {
        return "TC63";
    }

    @Override
    protected void checkCase() throws Exception {
        compareWindowsBrowsers(true);
    }
}
