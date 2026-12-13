/**
 * TC52 — Verify incorrect input format.
 * Precondition: A public form with an identifiable input format is available.
 * Test data: An invalid value suitable for the field, e.g. invalid-email for email.
 * 1. Record the selected form and field.
 * 2. Enter a harmless value with incorrect format.
 * 3. Check local validation.
 * 4. Record feedback and clear the input.
 * Expected result: The incorrect format is identified and understandable validation feedback is
 * provided.
 * Select a visible email or URL field and use a harmless invalid format without submission.
 * Save the applicable displayed text, images and observed validation or navigation data.
 * The shared test wrapper records the attempt and closes the browser.
 */
public final class TC52InvalidPublicFormInputFormatTest extends AauPortalAndFormCase {
    @Override
    protected String caseId() {
        return "TC52";
    }

    @Override
    protected void checkCase() throws Exception {
        invalidPublicInput(true);
    }
}
