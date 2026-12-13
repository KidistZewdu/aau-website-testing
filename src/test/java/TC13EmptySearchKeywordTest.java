/** TC13. Check visible guidance and usability after an empty submission in the same category. */
public class TC13EmptySearchKeywordTest extends AauObservedSearchCases {
    @Override
    protected String caseId() {
        return "TC13";
    }

    @Override
    protected void checkCase() throws Exception {
        requireLibraryBaseline(headerSearch(LIBRARY, "keyword-baseline"));
        String category = "";
        for (String label : categoryLabels()) {
            if (selectedCategory(label)) {
                category = label;
                break;
            }
        }
        if (category.isEmpty()) {
            block("The original category was not identifiable");
        }
        SearchResultState empty = mainSearch("", "empty-search-settled");
        if (!empty.emptySubmissionFinished() || !selectedCategory(category)) {
            block("The empty submission did not establish a stable result state in the same category");
        }
        // Typing again tests control recovery without issuing another search.
        expect(draftTextWorksAfterEmpty(), "usable input and Search control after an empty submission", empty.visualSummary());
        requireEvidenceReview("Inspect the settled visible guidance or default state and the correlated browser request, if present.");
    }
}
