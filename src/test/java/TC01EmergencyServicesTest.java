/**
 * TC01. Verify that the displayed Emergency Services directory contains meaningful, complete entries.
 * Preconditions and test data: Desktop Chrome, public homepage, Office/Service/Phone Number on the displayed page.
 * Navigation and waiting: Follow the Essentials link and wait for stable contact rows or a confirmed empty state.
 * Evidence and limits: Retain page image, displayed rows and optional pagination. Never call listed numbers.
 * AauCase records original outcomes and closes the Selenium session.
 */
public class TC01EmergencyServicesTest extends AauEmergencyCases {
    @Override
    protected String caseId() {
        return "TC01";
    }

    @Override
    protected void assessDirectory() throws Exception {
        Directory page = observedEmergencyDirectory();
        saveDirectory("emergency-entries", page);
        expect(page.headers().containsAll(EMERGENCY_HEADERS), "Office, Service and Phone Number directory fields",
            "headers " + page.headers());
        expect(!page.rows().isEmpty(), "one or more displayed emergency contact entries",
            "visible rows " + page.rows().size() + "; pagination " + pagination(page).selected());
        int office = page.headers().indexOf("Office");
        int service = page.headers().indexOf("Service");
        int phone = page.headers().indexOf("Phone Number");
        int highest = Math.max(office, Math.max(service, phone));
        boolean populated = page.rows().stream().allMatch(row -> row.size() > highest
            && !row.get(office).isBlank() && !unexplainedPlaceholder(row.get(office))
            && !row.get(service).isBlank() && !unexplainedPlaceholder(row.get(service))
            && !row.get(phone).isBlank() && !explicitlyUnavailable(row.get(phone))
            && !unexplainedPlaceholder(row.get(phone)));
        expect(populated, "every displayed emergency entry has identified office/service and published contact information",
            "populated non-placeholder Office/Service/Phone Number fields in every row: " + populated);
        requireEvidenceReview("Read every captured row. Confirm office and service are meaningful, each published number is complete, and no unexplained test label appears. Pagination is recorded only.");
    }
}
