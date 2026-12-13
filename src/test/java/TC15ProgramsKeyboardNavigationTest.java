import java.util.List;
import org.openqa.selenium.WebElement;

/**
 * TC15. Verify Tab reachability and keyboard activation of the public Programs navigation.
 * Preconditions and test data: Public portal landing page and visible Programs control. No credentials are required.
 * Navigation, locators and waiting: Use actual Tab presses and Enter or Space. For a menu, focus and activate a public information option.
 * Evidence and limits: Record the focus sequence and destination for accessibility review.
 * AauCase records original outcomes and closes the Selenium session.
 */
public class TC15ProgramsKeyboardNavigationTest extends AauPublicCases {
    @Override
    protected String caseId() {
        return "TC15";
    }

    @Override
    protected void checkCase() throws Exception {
        WebElement programs = publicPrograms("programs-keyboard", false);
        if (programs == null) {
            block("The documented Programs control is not visible on the public portal landing page");
        }
        boolean reachable = tabTo(programs, "programs-keyboard");
        capturePage("programs-focus");
        expect(reachable, "Programs reachable using Tab", "Programs received sequential keyboard focus " + reachable);
        ProgramsResult interaction = usePrograms(programs, null, "programs-keyboard", true);
        programsAssessment(List.of(interaction));
    }
}
