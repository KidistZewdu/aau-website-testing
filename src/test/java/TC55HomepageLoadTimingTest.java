/**
 * TC55 Measure homepage loading time.
 *
 * Purpose. Measure time until the browser load event completes.
 *
 * Preconditions. Chrome Developer Tools, stable connection and agreed criteria are available.
 *
 * Data. Homepage and three Load timings.
 *
 * Steps. 1. Open the Network tab. 2. Record cache and throttling settings. 3. Visit the homepage and
 * record Load timing. 4. Repeat for three normal visits under similar conditions. 5. Calculate the
 * median.
 *
 * Expected. Median homepage Load timing is at most 5 seconds, subject to approval of the proposed
 * coursework limit.
 *
 * Evidence and cleanup. Record all readings, median, testing conditions and supporting evidence.
 *
 * Limitations. Load event is not a guarantee that all dynamically loaded content is ready. Record
 * conditions.
 *
 * AauNonFunctionalCheck records the locators, bounded waits and concrete evidence.
 * AauCase records the actual environment and closes the browser session.
 */
public final class TC55HomepageLoadTimingTest extends AauNonFunctionalCheck {
    @Override
    protected String caseId() {
        return "TC55";
    }

    @Override
    protected void checkCase() throws Exception {
        navigationTiming("Load", 5000);
    }
}
