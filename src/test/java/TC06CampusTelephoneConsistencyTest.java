import java.util.Map;

/**
 * TC06. Compare the selected campus-to-telephone associations after one reload.
 * Preconditions and test data: Contact us and the same two named campus records as TC05.
 * Navigation, locators and waiting: Use the scoped directory locator, capture both entries, refresh once and locate them again.
 * Evidence and limits: Keep both snapshots. Investigate unexplained differences before a verdict.
 * AauCase records original outcomes and closes the Selenium session.
 */
public class TC06CampusTelephoneConsistencyTest extends AauPublicCases {
    @Override
    protected String caseId() {
        return "TC06";
    }

    @Override
    protected void checkCase() throws Exception {
        desktop(CONTACT);
        Map<String, String> before = campusPhones("before-reload");
        if (!before.keySet().containsAll(CAMPUS_NAMES)) {
            block("Both campus entries must be identified before the reload");
        }
        step("Refreshing the Contact us directory once");
        browser().navigate().refresh();
        Map<String, String> after = campusPhones("after-reload");
        if (!after.keySet().containsAll(CAMPUS_NAMES)) {
            block("Both campus entries could not be identified after the reload");
        }
        if (!before.equals(after)) {
            requireEvidenceReview("Compare both campus-to-telephone associations before and after reload. Investigate changes without assuming every published value must remain static.");
        } else {
            expect(true, "the same campus-to-telephone associations after reload", "before " + before + "; after " + after);
            completeAssessment();
        }
    }
}
