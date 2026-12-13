import java.net.URI;

/**
 * TC02. Verify that the Emergency Services footer link opens the correct directory fields.
 * Preconditions and test data: The AAU public homepage and its Essentials footer link.
 * Navigation, locators and waiting: Click the visible footer link and wait for the Emergency Services heading and scoped table.
 * Evidence and limits: Save both source and destination evidence, then close the browser.
 * AauCase records original outcomes and closes the Selenium session.
 */
public class TC02EmergencyServicesLinkTest extends AauPublicCases {
    @Override
    protected String caseId() {
        return "TC02";
    }

    @Override
    protected void checkCase() throws Exception {
        enterEmergencyDirectory();
        Directory page = directory("Emergency Services", false);
        saveDirectory("emergency-link-destination", page);
        expect(URI.create(browser().getCurrentUrl()).getPath().matches("/emergencyservices/?")
            && text(page.heading()).equals("Emergency Services"), "link to the Emergency Services directory",
            "path " + URI.create(browser().getCurrentUrl()).getPath() + " and heading " + text(page.heading()));
        expect(page.headers().containsAll(EMERGENCY_HEADERS), "Office, Service and Phone Number fields",
            "headers " + page.headers());
        completeAssessment();
    }
}
