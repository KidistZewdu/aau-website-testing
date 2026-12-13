/**
 * TC40 — Verify an empty username.
 * Precondition: The login form is accessible.
 * Test data: Empty username and non-secret sample password.
 * 1. Open the login form.
 * 2. Leave username empty.
 * 3. Enter non-secret sample text in the password field.
 * 4. Check client-side validation, or submit only in an authorized test environment.
 * Expected result: A missing username is identified and authentication does not occur.
 * Use a nonsecret sample password and native validity. The login form is left unsubmitted.
 * Save the applicable displayed text, images and observed validation or navigation data.
 * The shared test wrapper records the attempt and closes the browser.
 */
public final class TC40EmptyUsernameValidationTest extends AauPortalAndFormCase {
    @Override
    protected String caseId() {
        return "TC40";
    }

    @Override
    protected void checkCase() throws Exception {
        localLoginValidation(true, false);
    }
}
