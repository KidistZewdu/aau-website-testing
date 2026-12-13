/**
 * TC57 Measure selected page loading times.
 *
 * Purpose. Compare loading time of Announcements and Documents with the agreed limit.
 *
 * Preconditions. Both pages, Chrome Developer Tools and agreed criteria are available.
 *
 * Data. Announcements and Documents, three readings per page.
 *
 * Steps. 1. Record browser, network and cache settings. 2. Measure the Load event for Announcements on
 * three separate visits. 3. Repeat for Documents. 4. Calculate the median for each page separately.
 *
 * Expected. Each page has a median Load timing of at most 5 seconds, subject to approval of the proposed
 * coursework limit.
 *
 * Evidence and cleanup. Record all readings, median, testing conditions and supporting evidence.
 *
 * Limitations. Normal usage only. Report separate results and investigate external connection issues.
 *
 * AauNonFunctionalCheck records the locators, bounded waits and concrete evidence.
 * AauCase records the actual environment and closes the browser session.
 */
public final class TC57AnnouncementsDocumentsLoadTimingTest extends AauNonFunctionalCheck {
    @Override
    protected String caseId() {
        return "TC57";
    }

    @Override
    protected void checkCase() throws Exception {
        navigationTiming("Load", 5000, "Announcements", "Documents");
    }
}
