/**
 * TC03. Verify displayed emergency telephone values for format and completeness.
 * Preconditions and test data: The public Emergency Services directory and the telephone column on the displayed page.
 * Navigation, locators and waiting: Read values by header location with a bounded wait for directory data.
 * Evidence and limits: Preserve exact visible values for review. No telephone calls are made.
 * AauCase records original outcomes and closes the Selenium session.
 */
public class TC03EmergencyTelephoneFormatTest extends AauEmergencyCases {
    @Override
    protected String caseId() {
        return "TC03";
    }

    @Override
    protected void assessDirectory() throws Exception {
        Directory page = observedEmergencyDirectory();
        saveDirectory("emergency-phone-formats", page);
        int phone = page.headers().indexOf("Phone Number");
        if (phone < 0 || page.rows().isEmpty()) {
            block("A Phone Number field with visible entries is required for telephone format assessment");
        }
        boolean stated = page.rows().stream().allMatch(row -> row.size() > phone
            && !row.get(phone).isBlank() && (!unexplainedPlaceholder(row.get(phone)) || explicitlyUnavailable(row.get(phone))));
        expect(stated, "each telephone format is stated or unavailability clearly indicated",
            "no blank or unexplained placeholder values: " + stated);
        if (page.rows().stream().allMatch(row -> explicitlyUnavailable(row.get(phone)))) {
            completeAssessment();
        } else {
            requireEvidenceReview("Inspect the saved telephone fields for an intelligible, complete published number or a clear unavailable-information statement. Allow legitimate emergency short codes.");
        }
    }
}
