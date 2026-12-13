/**
 * TC43 — Verify password masking.
 * Precondition: The password field is available.
 * Test data: Non-secret sample password text.
 * 1. Open the login form.
 * 2. Enter non-secret sample text.
 * 3. Check that characters are masked by default.
 * 4. If a visibility control is offered, check that it shows and hides the sample text.
 * 5. Clear the field.
 * Expected result: Password characters are hidden by default. An offered visibility control works
 * as indicated.
 * Type a nonsecret sample and check type changes if an identifiable visibility control is offered.
 * Save the applicable displayed text, images and observed validation or navigation data.
 * The shared test wrapper records the attempt and closes the browser.
 */
public final class TC43PasswordMaskingTest extends AauPortalAndFormCase {
    @Override
    protected String caseId() {
        return "TC43";
    }

    @Override
    protected void checkCase() throws Exception {
        passwordMasking();
    }
}
