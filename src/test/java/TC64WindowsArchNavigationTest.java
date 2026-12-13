/**
 * TC64 Verify navigation on Windows 11 and Arch Linux.
 *
 * Purpose. Check whether selected navigation works consistently on both operating systems.
 *
 * Preconditions. Windows 11 and Arch Linux with Google Chrome are ready.
 *
 * Data. Windows 11, Arch Linux, Google Chrome and the same link.
 *
 * Steps. 1. Open Chrome on Windows 11. 2. Open the homepage and select a recorded internal link. 3.
 * Record the outcome. 4. Repeat using Chrome on Arch Linux. 5. Compare results.
 *
 * Expected. The homepage and selected link work correctly on both operating systems without OS-related
 * loss of functionality.
 *
 * Evidence and cleanup. Record separate environment details, results and supporting evidence for each
 * environment.
 *
 * Limitations. Record OS, browser, viewport and network conditions. Mark Blocked if a required
 * environment is unavailable.
 *
 * We use AauBrowserComparison to save the homepage and Documents page at the same CSS viewport.
 * AauCase records our actual environment and closes the browser session.
 */
public final class TC64WindowsArchNavigationTest extends AauBrowserComparison {
    @Override
    protected String caseId() {
        return "TC64";
    }

    @Override
    protected void checkCase() throws Exception {
        compareOperatingSystems(false);
    }
}
