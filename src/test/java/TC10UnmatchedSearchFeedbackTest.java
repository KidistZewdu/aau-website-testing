/** TC10. Wait for the unmatched search response before assessing the visible feedback. */
public class TC10UnmatchedSearchFeedbackTest extends AauObservedSearchCases {
    @Override
    protected String caseId() {
        return "TC10";
    }

    @Override
    protected void checkCase() throws Exception {
        requireLibraryBaseline(headerSearch(LIBRARY, "header-library"));
        if (!selectedCategory("All")) {
            chooseAll();
        }
        requireLibraryBaseline(mainSearch(LIBRARY, "library-baseline"));
        // The old result cards disappearing is not evidence that the unmatched query finished.
        assessNoMatchFeedback(mainSearch(UNMATCHED, "unmatched-results"));
    }
}
