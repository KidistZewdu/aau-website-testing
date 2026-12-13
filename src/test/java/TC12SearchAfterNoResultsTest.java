/** TC12. Establish the completed unmatched state before checking a second search in the same interface. */
public class TC12SearchAfterNoResultsTest extends AauObservedSearchCases {
    @Override
    protected String caseId() {
        return "TC12";
    }

    @Override
    protected void checkCase() throws Exception {
        SearchResultState first = headerSearch(UNMATCHED, "unmatched-first");
        if (!first.completedNoMatch()) {
            block("The first unmatched query did not provide a confirmed empty starting state");
        }
        expect(first.controlsUsable(), "usable controls after the first completed search", first.visualSummary());
        // Reuse the same field and Search button. A changed URL is unnecessary.
        SearchResultState recovered = mainSearch(LIBRARY, "recovered-library");
        if (!recovered.relatedLibraryCards() && !recovered.completedNoMatch()) {
            block("The second query did not provide a confirmed result state");
        }
        expect(recovered.relatedLibraryCards(), "a confirmed relevant library result after recovery", recovered.visualSummary());
        completeAssessment();
    }
}
