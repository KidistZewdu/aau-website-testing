/**
 * TC38 — Verify login with valid credentials.
 * Precondition: The portal login page, approved test account and permission are available.
 * Test data: Valid authorized test account credentials, stored securely outside the report.
 * 1. Open the login page.
 * 2. Enter approved credentials.
 * 3. Select Login.
 * 4. Check the resulting authentication state and permitted account page.
 * Expected result: The authorized user is authenticated and directed to the appropriate account
 * page.
 * Requires an approved account and specific permitted portal landing path.
 * Keep account routes, private page text, credentials and images out of evidence.
 * The shared test wrapper records the attempt and closes the browser.
 */
public final class TC38ValidLoginTest extends AauPortalAndFormCase {
    @Override
    protected String caseId() {
        return "TC38";
    }

    @Override
    protected boolean sensitiveCase() {
        return true;
    }

    @Override
    protected void checkCase() throws Exception {
        validLogin();
    }
}
