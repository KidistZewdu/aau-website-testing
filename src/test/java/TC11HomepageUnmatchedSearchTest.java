/** TC11. Submit the documented harmless unmatched keyword once through the homepage box. */
public class TC11HomepageUnmatchedSearchTest extends AauObservedSearchCases {
    @Override
    protected String caseId() {
        return "TC11";
    }

    @Override
    protected void checkCase() throws Exception {
        // Keep the header submission separate from the main-search interaction in TC10.
        assessNoMatchFeedback(headerSearch(UNMATCHED, "homepage-unmatched"));
    }
}
