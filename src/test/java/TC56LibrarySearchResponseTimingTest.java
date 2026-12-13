/**
 * TC56 Measure search response time.
 *
 * Purpose. Measure time between search submission and confirmed updated results.
 *
 * Preconditions. Search, timing tools and agreed criteria are available.
 *
 * Data. library and three response-time readings.
 *
 * Steps. 1. Prepare library in the search field. 2. Start timing at submission. 3. Stop when the updated
 * result list is confirmed. 4. Repeat for three separate normal searches. 5. Calculate the median.
 *
 * Expected. Median search response time is at most 3 seconds, subject to approval of the proposed
 * coursework limit.
 *
 * Evidence and cleanup. Record all readings, median, testing conditions and supporting evidence.
 *
 * Limitations. Use a consistent timing method. Mark Blocked if an update cannot be confirmed. No
 * simultaneous requests.
 *
 * AauNonFunctionalCheck records the locators, bounded waits and concrete evidence.
 * AauCase records the actual environment and closes the browser session.
 */
public final class TC56LibrarySearchResponseTimingTest extends AauNonFunctionalCheck {
    @Override
    protected String caseId() {
        return "TC56";
    }

    @Override
    protected void checkCase() throws Exception {
        searchTiming();
    }
}
