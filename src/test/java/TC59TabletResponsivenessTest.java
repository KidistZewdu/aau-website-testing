/**
 * TC59 Verify tablet responsiveness.
 *
 * Purpose. Check layout and controls at the selected tablet viewport.
 *
 * Preconditions. Chrome Developer Tools are available.
 *
 * Data. 768 × 1024 CSS pixels.
 *
 * Steps. 1. Open the homepage and the selected additional page. 2. Set the viewport to 768 × 1024 CSS
 * pixels. 3. Inspect layout, text, images and menus. 4. Check key controls.
 *
 * Expected. Content and important controls remain readable and usable without unintended overlap or
 * clipping.
 *
 * Evidence and cleanup. The outcome, testing environment and supporting evidence will be recorded.
 *
 * Limitations. Browser viewport test, not a physical tablet test.
 *
 * AauNonFunctionalCheck records the locators, bounded waits and concrete evidence.
 * AauCase records the actual environment and closes the browser session.
 */
public final class TC59TabletResponsivenessTest extends AauNonFunctionalCheck {
    @Override
    protected String caseId() {
        return "TC59";
    }

    @Override
    protected void checkCase() throws Exception {
        viewportCase(768, 1024, false);
    }
}
