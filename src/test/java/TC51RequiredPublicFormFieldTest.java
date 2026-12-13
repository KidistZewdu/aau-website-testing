/**
 * TC51 — Verify empty required fields.
 * Precondition: A form with a required field is available.
 * Test data: Empty required field.
 * 1. Select and record the required field.
 * 2. Leave it empty.
 * 3. Check local validation without creating records.
 * 4. Record the displayed feedback.
 * Expected result: The missing information is identified with appropriate validation feedback.
 * Select a visible required form field and present browser feedback without submission.
 * Save the applicable displayed text, images and observed validation or navigation data.
 * The shared test wrapper records the attempt and closes the browser.
 */
public final class TC51RequiredPublicFormFieldTest extends AauPortalAndFormCase {
    @Override
    protected String caseId() {
        return "TC51";
    }

    @Override
    protected void checkCase() throws Exception {
        invalidPublicInput(false);
    }
}
