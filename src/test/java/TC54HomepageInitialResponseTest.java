/**
 * TC54 Measure homepage initial response time.
 *
 * Purpose. Measure the main document waiting time using Chrome Developer Tools.
 *
 * Preconditions. Chrome Developer Tools, stable connection and agreed timing criteria are available.
 *
 * Data. Homepage URL and three TTFB readings.
 *
 * Steps. 1. Open the Network tab. 2. Record cache and throttling settings. 3. Visit the homepage. 4.
 * Record Waiting for server response (TTFB) for the main document. 5. Repeat for three normal visits and
 * calculate the median.
 *
 * Expected. Median TTFB is at most 1 second, subject to approval of the proposed coursework limit.
 *
 * Evidence and cleanup. Record all readings, median, testing conditions and supporting evidence.
 *
 * Limitations. TTFB includes network and server delays, not pure network latency. No artificial load.
 * Confirm limit before execution.
 *
 * AauNonFunctionalCheck records the locators, bounded waits and concrete evidence.
 * AauCase records the actual environment and closes the browser session.
 */
public final class TC54HomepageInitialResponseTest extends AauNonFunctionalCheck {
    @Override
    protected String caseId() {
        return "TC54";
    }

    @Override
    protected void checkCase() throws Exception {
        navigationTiming("TTFB", 1000);
    }
}
