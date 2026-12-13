/**
 * TC66 Verify keyboard navigation.
 *
 * Purpose. Check whether important controls can be reached and used without a mouse.
 *
 * Preconditions. Homepage and selected public pages are accessible.
 *
 * Data. Tab, Shift+Tab, Enter and Space where appropriate.
 *
 * Steps. 1. Open the homepage. 2. Use Tab and Shift+Tab to reach selected controls. 3. Activate links
 * using Enter and buttons using the appropriate keyboard key. 4. Check the order and resulting
 * navigation.
 *
 * Expected. Selected controls are reachable and usable in a logical focus order, without keyboard traps.
 *
 * Evidence and cleanup. The outcome, testing environment and supporting evidence will be recorded.
 *
 * Limitations. Manual accessibility check. This is not a full accessibility audit.
 *
 * AauNonFunctionalCheck records the locators, bounded waits and concrete evidence.
 * AauCase records the actual environment and closes the browser session.
 */
public final class TC66KeyboardNavigationTest extends AauNonFunctionalCheck {
    @Override
    protected String caseId() {
        return "TC66";
    }

    @Override
    protected void checkCase() throws Exception {
        keyboard(false);
    }
}
