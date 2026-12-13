/**
 * TC62 Verify navigation on Chrome and Firefox.
 *
 * Purpose. Compare selected navigation across the two browsers on Windows 11.
 *
 * Preconditions. Chrome and Firefox are installed on Windows 11.
 *
 * Data. Chrome, Firefox and the same selected link.
 *
 * Steps. 1. Open the homepage in Chrome. 2. Select and record an internal link and result. 3. Repeat in
 * Firefox with similar viewport and network conditions. 4. Compare functionality and layout.
 *
 * Expected. Both browsers display the homepage and open the intended destination without browser-
 * specific functional or major layout problems.
 *
 * Evidence and cleanup. Record separate environment details, results and supporting evidence for each
 * environment.
 *
 * Limitations. Browser compatibility only. Record browser versions separately.
 *
 * AauNonFunctionalCheck records the locators, bounded waits and concrete evidence.
 * AauCase records the actual environment and closes the browser session.
 */
public final class TC62ChromeFirefoxNavigationTest extends AauWindowsBrowserComparison {
    @Override
    protected String caseId() {
        return "TC62";
    }

    @Override
    protected void checkCase() throws Exception {
        compareWindowsBrowsers(false);
    }
}
