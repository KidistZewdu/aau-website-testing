/**
 * TC41 — Verify an empty password.
 * Precondition: The login form is accessible.
 * Test data: Approved test username and empty password.
 * 1. Open the login form.
 * 2. Enter a permitted test username.
 * 3. Leave password empty.
 * 4. Check client-side validation, or submit only in an authorized test environment.
 * Expected result: A missing password is identified and authentication does not occur.
 * We use the permitted username only. Without one, we inspect the empty public
 * fields locally and keep the documented case blocked. We never submit this form.
 * Keep account routes, private page text, credentials and images out of evidence.
 * The shared test wrapper records the attempt and closes the browser.
 */
public final class TC41EmptyPasswordValidationTest extends AauPortalAndFormCase {
    @Override
    protected String caseId() {
        return "TC41";
    }

    @Override
    protected boolean sensitiveCase() {
        return true;
    }

    @Override
    protected void checkCase() throws Exception {
        emptyPasswordValidation();
    }
}
