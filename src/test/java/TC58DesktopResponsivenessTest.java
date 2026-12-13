/**
 * TC58 Verify desktop responsiveness.
 *
 * Purpose. Check the layout and usability at the selected desktop viewport.
 *
 * Preconditions. Chrome Developer Tools are available.
 *
 * Data. 1366 × 768 CSS pixels.
 *
 * Steps. 1. Open the homepage and record the selected additional page. 2. Set the viewport to 1366 × 768
 * CSS pixels. 3. Inspect text, images, menus and buttons. 4. Check selected navigation controls.
 *
 * Expected. Main components are readable and usable without unintended overlap or cut-off controls.
 *
 * Evidence and cleanup. The outcome, testing environment and supporting evidence will be recorded.
 *
 * Limitations. Visual responsiveness test. Record pages and viewport.
 *
 * AauNonFunctionalCheck records the locators, bounded waits and concrete evidence.
 * AauCase records the actual environment and closes the browser session.
 */
public final class TC58DesktopResponsivenessTest extends AauNonFunctionalCheck {
    @Override
    protected String caseId() {
        return "TC58";
    }

    @Override
    protected void checkCase() throws Exception {
        viewportCase(1366, 768, false);
    }
}
