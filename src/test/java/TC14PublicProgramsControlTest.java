import java.util.ArrayList;
import java.util.List;
import org.openqa.selenium.WebDriverException;
import org.openqa.selenium.WebElement;

/**
 * TC14. We check whether two pointer clicks from the public landing page open program information.
 * Preconditions and test data: Public portal landing page and a visible Programs control. No account is required.
 * We locate the visible Programs control in the portal navigation and wait for a visible menu, page or tab.
 * If a program menu opens, we choose the same public option on each visit.
 * We save each interaction separately and leave portal account fields untouched.
 * Our shared AauCase records the automation outcome and closes the Selenium session.
 */
public class TC14PublicProgramsControlTest extends AauPublicCases {
    @Override
    protected String caseId() {
        return "TC14";
    }

    @Override
    protected void checkCase() throws Exception {
        List<ProgramsResult> observations = new ArrayList<>();
        ProgramsResult first = interact("programs-first", null, true);
        observations.add(first);
        if (first == null) {
            block("The accessible landing page and Programs control could not be established for this case");
        }
        observations.add(interact("programs-second", first.menuChoice(), false));
        // We check that every completed interaction reaches usable program information or a route to it.
        programsAssessment(observations);
    }

    private ProgramsResult interact(String label, String sameOption, boolean mayReloadBlank) throws Exception {
        try {
            WebElement programs = publicPrograms(label, mayReloadBlank);
            return programs == null ? null : usePrograms(programs, sameOption, label, false);
        } catch (WebDriverException obstacle) {
            step("Public Programs interaction obstacle: " + obstacle.getClass().getSimpleName());
            capturePage(label + "-obstacle");
            return null;
        }
    }
}
