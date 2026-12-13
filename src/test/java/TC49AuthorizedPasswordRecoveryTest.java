/**
 * TC49 — Verify authorized password recovery.
 * Precondition: An authorized test account, approved recovery channel and permission to reset its
 * password are available.
 * Test data: Approved test account and recovery channel.
 * 1. Open the recovery interface.
 * 2. Enter approved test account information.
 * 3. Follow the permitted recovery instructions.
 * 4. Check that the authorized test user can sign in afterward.
 * Expected result: The supported recovery process completes and the test user regains access.
 * Requires permission to reset the authorized test account, a controlled inbox, and a present
 * operator.
 * Keep account routes, private page text, credentials and images out of evidence.
 * The shared test wrapper records the attempt and closes the browser.
 */
public final class TC49AuthorizedPasswordRecoveryTest extends AauPortalAndFormCase {
    @Override
    protected String caseId() {
        return "TC49";
    }

    @Override
    protected boolean sensitiveCase() {
        return true;
    }

    @Override
    protected void checkCase() throws Exception {
        authorizedRecovery();
    }
}
