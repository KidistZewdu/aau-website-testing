/**
 * TC16. Verify a nonempty result list with a library-related item.
 * Preconditions and test data: Public search, keyword library, category All when available.
 * Navigation, locators and waiting: Open from the header, use the scoped main field and Search control, and wait for a confirmed result signal.
 * Evidence and limits: Save result titles and supporting evidence before browser cleanup.
 * AauCase records original outcomes and closes the Selenium session.
 */
public class TC16LibraryKeywordResultsTest extends AauPublicCases {
    @Override
    protected String caseId() {
        return "TC16";
    }

    @Override
    protected void checkCase() throws Exception {
        searchFromHome(LIBRARY, "header-library");
        chooseAll();
        SearchPage results = submitSearch(LIBRARY, "library-results");
        checkLibrary(results);
        completeAssessment();
    }
}
