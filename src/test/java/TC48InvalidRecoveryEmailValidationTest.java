/**
 * TC48 — Verify invalid recovery email format.
 * Precondition: A recovery form with an email field is available.
 * Test data: invalid-email.
 * 1. Open the recovery form.
 * 2. Enter invalid-email.
 * 3. Check local validation or use an authorized test environment.
 * 4. Record the feedback and clear the field.
 * Expected result: The incorrect email format is rejected with appropriate feedback.
 * Use the documented invalid-email sample and native type-mismatch feedback. Leave the form
 * unsubmitted.
 * Save the applicable displayed text, images and observed validation or navigation data.
 * The shared test wrapper records the attempt and closes the browser.
 */
public final class TC48InvalidRecoveryEmailValidationTest extends AauPortalAndFormCase {
    @Override
    protected String caseId() {
        return "TC48";
    }

    @Override
    protected void checkCase() throws Exception {
        localRecoveryValidation(true);
    }
}
