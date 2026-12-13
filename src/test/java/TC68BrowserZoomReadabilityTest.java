/**
 * TC68 Verify readability at 200% zoom.
 *
 * Purpose. Check whether users can enlarge content without losing important information or
 * functionality.
 *
 * Preconditions. Chrome and selected public pages are available.
 *
 * Data. 100% and 200% browser zoom.
 *
 * Steps. 1. Inspect the selected page at 100% zoom. 2. Increase zoom to 200%. 3. Check text, menus and
 * controls for loss of content or functionality. 4. Restore 100% zoom.
 *
 * Expected. Text remains readable and important content and functionality remain available at 200% zoom.
 *
 * Evidence and cleanup. The outcome, testing environment and supporting evidence will be recorded.
 *
 * Limitations. Coursework accessibility check, not a full standards compliance assessment.
 *
 * AauNonFunctionalCheck records the locators, bounded waits and concrete evidence.
 * AauCase records the actual environment and closes the browser session.
 */
public final class TC68BrowserZoomReadabilityTest extends AauNonFunctionalCheck {
    @Override
    protected String caseId() {
        return "TC68";
    }

    @Override
    protected void checkCase() throws Exception {
        zoom();
    }
}
