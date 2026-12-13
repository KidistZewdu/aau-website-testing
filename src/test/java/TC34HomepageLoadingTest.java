/**
 * TC34 — Verify homepage loading.
 * Precondition: Chrome and internet access are available.
 * Test data: https://www.aau.edu.et/.
 * 1. Open the AAU homepage.
 * 2. Wait for the main content.
 * 3. Inspect header, navigation, main content, images, banners if present, and footer.
 * Expected result: The page opens without a page-level error and its expected main components are
 * visible and usable.
 * Semantic landmark locators and loaded-image metadata guide the screenshot and displayed-text
 * review.
 * Save the applicable displayed text, images and observed validation or navigation data.
 * The shared test wrapper records the attempt and closes the browser.
 */
public final class TC34HomepageLoadingTest extends AauPublicNavigationCase {
    @Override
    protected String caseId() {
        return "TC34";
    }

    @Override
    protected void checkCase() throws Exception {
        homepage();
    }
}
