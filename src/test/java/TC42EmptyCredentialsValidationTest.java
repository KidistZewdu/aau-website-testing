/**
 * TC42 — Verify both login fields empty.
 * Precondition: The login form is available.
 * Test data: Empty username and password.
 * 1. Open the login form.
 * 2. Clear both fields.
 * 3. Check required-field validation, or select Login only in an authorized test environment.
 * Expected result: Missing required credentials are identified, and the user remains
 * unauthenticated.
 * Check both required fields using browser validity with an unsubmitted form.
 * Save the applicable displayed text, images and observed validation or navigation data.
 * The shared test wrapper records the attempt and closes the browser.
 */
public final class TC42EmptyCredentialsValidationTest extends AauPortalAndFormCase {
    @Override
    protected String caseId() {
        return "TC42";
    }

    @Override
    protected void checkCase() throws Exception {
        localLoginValidation(true, true);
    }
}
