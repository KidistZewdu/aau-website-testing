/**
 * TC45 — Verify session termination after logout.
 * Precondition: Authorized test account and permitted account page are available.
 * Test data: Authorized test account and its permitted account page.
 * 1. Log in using the approved test account.
 * 2. Open a permitted account page.
 * 3. Log out.
 * 4. Return to the same page using normal browser navigation and refresh.
 * 5. Check whether sign-in is required.
 * Expected result: After logout and refresh, the protected page requires authentication and does
 * not display account information.
 * Use normal navigation and refresh on the previously accessed permitted path in the approved
 * session.
 * Keep account routes, private page text, credentials and images out of evidence.
 * The shared test wrapper records the attempt and closes the browser.
 */
public final class TC45SessionTerminationAfterLogoutTest extends AauPortalAndFormCase {
    @Override
    protected String caseId() {
        return "TC45";
    }

    @Override
    protected boolean sensitiveCase() {
        return true;
    }

    @Override
    protected void checkCase() throws Exception {
        logout(true);
    }
}
