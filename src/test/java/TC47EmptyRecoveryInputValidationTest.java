/**
 * TC47 — Verify recovery with empty input.
 * Precondition: A recovery form is available.
 * Test data: Empty required input.
 * 1. Open the recovery form.
 * 2. Leave the required field empty.
 * 3. Check local validation, or submit only in an authorized test environment.
 * Expected result: The missing information is identified and recovery is not initiated.
 * Check the browser’s native empty-field feedback on the recovery form, leaving it unsubmitted.
 * Save the applicable displayed text, images and observed validation or navigation data.
 * The shared test wrapper records the attempt and closes the browser.
 */
public final class TC47EmptyRecoveryInputValidationTest extends AauPortalAndFormCase {
    @Override
    protected String caseId() {
        return "TC47";
    }

    @Override
    protected void checkCase() throws Exception {
        localRecoveryValidation(false);
    }
}
