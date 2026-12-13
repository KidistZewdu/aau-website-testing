/**
 * TC44 — Verify successful logout.
 * Precondition: Approved test account, permission and logout control are available.
 * Test data: Authorized test account and Logout.
 * 1. Log in using the approved test account.
 * 2. Locate Logout.
 * 3. Select it.
 * 4. Check the resulting page and authentication state.
 * Expected result: The user is logged out and returned to an appropriate public or login page.
 * Use the approved account. Check return to the sign-in page and attempt sign-out cleanup on
 * error.
 * Keep account routes, private page text, credentials and images out of evidence.
 * The shared test wrapper records the attempt and closes the browser.
 */
public final class TC44LogoutTest extends AauPortalAndFormCase {
    @Override
    protected String caseId() {
        return "TC44";
    }

    @Override
    protected boolean sensitiveCase() {
        return true;
    }

    @Override
    protected void checkCase() throws Exception {
        logout(false);
    }
}
