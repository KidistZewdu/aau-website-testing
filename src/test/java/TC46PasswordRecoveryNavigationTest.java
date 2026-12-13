/**
 * TC46 — Verify password recovery navigation.
 * Precondition: The portal login page and a recovery option are available.
 * Test data: Password recovery control if available.
 * 1. Open the login page.
 * 2. Locate the offered recovery option.
 * 3. Select it.
 * 4. Inspect the displayed recovery interface and instructions.
 * Expected result: The recovery control opens the corresponding interface and displays
 * understandable instructions.
 * Click only the verified public portal recovery-navigation control and capture its instructions.
 * Save the applicable displayed text, images and observed validation or navigation data.
 * The shared test wrapper records the attempt and closes the browser.
 */
public final class TC46PasswordRecoveryNavigationTest extends AauPortalAndFormCase {
    @Override
    protected String caseId() {
        return "TC46";
    }

    @Override
    protected void checkCase() throws Exception {
        recoveryNavigation();
    }
}
