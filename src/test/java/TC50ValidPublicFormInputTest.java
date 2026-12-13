/**
 * TC50 — Verify valid input format.
 * Precondition: A public form with identifiable requirements is available.
 * Test data: Recorded dummy values appropriate to the selected fields.
 * 1. Select and record the form and its field requirements.
 * 2. Enter non-personal correctly formatted values.
 * 3. Check local validation feedback.
 * 4. Clear the fields without submission.
 * Expected result: Correctly formatted values are accepted without incorrect validation feedback.
 * Use a dummy address on a public email or URL field. Compare native validity and review custom
 * feedback.
 * Save the applicable displayed text, images and observed validation or navigation data.
 * The shared test wrapper records the attempt and closes the browser.
 */
public final class TC50ValidPublicFormInputTest extends AauPortalAndFormCase {
    @Override
    protected String caseId() {
        return "TC50";
    }

    @Override
    protected void checkCase() throws Exception {
        correctlyFormattedInput();
    }
}
