/**
 * TC17. Compare relevant results for library and Library under the same category.
 * Preconditions and test data: Public search and one unchanged category with lower-case and capitalized keywords.
 * Navigation, locators and waiting: Submit both spellings through the main form and wait separately for their result states.
 * Evidence and limits: Save both result sets. Relevance is assessed independently of result counts.
 * AauCase records original outcomes and closes the Selenium session.
 */
public class TC17CapitalizedLibrarySearchTest extends AauPublicCases {
    @Override
    protected String caseId() {
        return "TC17";
    }

    @Override
    protected void checkCase() throws Exception {
        searchFromHome(LIBRARY, "header-library");
        chooseAll();
        SearchPage lower = submitSearch(LIBRARY, "lowercase-library");
        SearchPage upper = submitSearch("Library", "capitalized-library");
        checkLibrary(lower);
        checkLibrary(upper);
        completeAssessment();
    }
}
