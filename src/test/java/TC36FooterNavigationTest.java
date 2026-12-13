/**
 * TC36 — Verify selected footer links.
 * Precondition: The homepage footer is available.
 * Test data: Two recorded internal footer links.
 * 1. Open the homepage.
 * 2. Scroll to the footer.
 * 3. Choose and record two internal links other than Emergency Services.
 * 4. Open each separately and inspect its destination.
 * Expected result: Both links open their corresponding pages without a navigation error.
 * Scroll to the footer and sample two website links other than Emergency Services.
 * Save the applicable displayed text, images and observed validation or navigation data.
 * The shared test wrapper records the attempt and closes the browser.
 */
public final class TC36FooterNavigationTest extends AauPublicNavigationCase {
    @Override
    protected String caseId() {
        return "TC36";
    }

    @Override
    protected void checkCase() throws Exception {
        internalLinks(true);
    }
}
