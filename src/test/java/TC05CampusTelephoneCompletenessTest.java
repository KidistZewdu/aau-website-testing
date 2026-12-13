import java.util.Map;

/**
 * TC05. Verify the published telephone fields for Sefereselam Campus and Commerce Campus.
 * Preconditions and test data: The public Contact us directory and both named campus entries.
 * Navigation, locators and waiting: Locate rows by their exact first cell, find Phone Number by its header, and page through visible controls.
 * Evidence and limits: Save each campus row and exact value for content review. No calls are made.
 * AauCase records original outcomes and closes the Selenium session.
 */
public class TC05CampusTelephoneCompletenessTest extends AauPublicCases {
    @Override
    protected String caseId() {
        return "TC05";
    }

    @Override
    protected void checkCase() throws Exception {
        desktop(CONTACT);
        Map<String, String> phones = campusPhones("campus-contact");
        if (!phones.keySet().containsAll(CAMPUS_NAMES)) {
            block("Required campus entries could not both be identified: " + phones.keySet());
        }
        boolean stated = phones.values().stream().allMatch(value -> !value.isBlank()
            && (explicitlyUnavailable(value) || !unexplainedPlaceholder(value)));
        expect(stated, "both campus entries show a phone value or an explicit unavailable-information statement",
            "telephone values " + phones);
        if (phones.values().stream().allMatch(this::explicitlyUnavailable)) {
            completeAssessment();
        } else {
            requireEvidenceReview("For both saved campus rows confirm the visible value is a complete published phone number or clearly states that the information is unavailable.");
        }
    }
}
