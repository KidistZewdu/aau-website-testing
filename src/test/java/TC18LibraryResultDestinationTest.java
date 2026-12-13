/**
 * TC18. Verify that one selected library result opens its corresponding readable content.
 * Preconditions and test data: A public library search with a relevant result link.
 * Navigation, locators and waiting: Select a recorded visible result with a scoped AAU route and wait for navigation and content.
 * Evidence and limits: Save the result label, destination headings, displayed text and any visible page error.
 * AauCase records original outcomes and closes the Selenium session.
 */
public class TC18LibraryResultDestinationTest extends AauPublicCases {
    @Override
    protected String caseId() {
        return "TC18";
    }

    @Override
    protected void checkCase() throws Exception {
        searchFromHome(LIBRARY, "library-list");
        SearchResult selection = awaitPublicLibraryResult();
        if (selection == null) {
            block("A relevant result with a scoped AAU link was not identified");
        }
        scroll(selection.link());
        capturePage("selected-library-result");
        Detail destination = detail("library-destination", clickPublicLink(selection.link()));
        if (!destination.complete() && !destination.visibleError()) {
            block("The selected library destination did not reach an assessable state");
        }
        expect(!destination.visibleError(), "a readable library destination without a visible page error",
            "headings [" + destination.headings() + "]; visible error " + destination.visibleError());
        if (titleMatches(destination, selection.title()) && !destination.text().isBlank()) {
            expect(true, "corresponding readable result content", "matching primary heading and visible body content");
            completeAssessment();
        } else {
            requireEvidenceReview("Compare the recorded result title with the captured destination headings and body. Confirm corresponding readable library content.");
        }
    }
}
