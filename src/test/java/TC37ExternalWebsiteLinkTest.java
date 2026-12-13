/**
 * TC37 — Verify an external website link.
 * Precondition: An official public external link is available.
 * Test data: One recorded official external link.
 * 1. Open the AAU website.
 * 2. Choose and record an official external link.
 * 3. Click it.
 * 4. Check the destination website and URL.
 * 5. Record any error.
 * Expected result: The link directs the visitor to the intended external destination without
 * incorrect redirection.
 * Use an official public HTTPS anchor shown on AAU. Inspect only its landing page.
 * Save the applicable displayed text, images and observed validation or navigation data.
 * The shared test wrapper records the attempt and closes the browser.
 */
public final class TC37ExternalWebsiteLinkTest extends AauPublicNavigationCase {
    @Override
    protected String caseId() {
        return "TC37";
    }

    @Override
    protected void checkCase() throws Exception {
        externalLink();
    }
}
