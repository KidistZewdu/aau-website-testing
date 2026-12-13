/**
 * TC39 — Verify login with an incorrect password.
 * Precondition: A designated test account and permission for one negative check are available.
 * Test data: Approved test username and one incorrect test password.
 * 1. Open the login page.
 * 2. Enter the approved test username and one incorrect test password.
 * 3. Submit once.
 * 4. Check the response.
 * Expected result: Login is rejected with understandable feedback and the user remains
 * unauthenticated.
 * Require separate approval for a single negative sign-in against the designated test account.
 * Keep account routes, private page text, credentials and images out of evidence.
 * The shared test wrapper records the attempt and closes the browser.
 */
public final class TC39IncorrectPasswordLoginTest extends AauPortalAndFormCase {
    @Override
    protected String caseId() {
        return "TC39";
    }

    @Override
    protected boolean sensitiveCase() {
        return true;
    }

    @Override
    protected void checkCase() throws Exception {
        invalidLogin();
    }
}
