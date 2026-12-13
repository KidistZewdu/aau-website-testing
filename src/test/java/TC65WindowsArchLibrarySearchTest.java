/**
 * TC65 Verify search on Windows 11 and Arch Linux.
 *
 * Purpose. Check the selected search on both operating systems.
 *
 * Preconditions. Google Chrome and internet access are available on both operating systems.
 *
 * Data. library, same category, Windows 11 and Arch Linux.
 *
 * Steps. 1. Search for library using Chrome on Windows 11. 2. Record the result and category. 3. Repeat
 * in Chrome on Arch Linux with the same keyword and category. 4. Compare outcomes.
 *
 * Expected. Both environments complete the search and display relevant library information when
 * available.
 *
 * Evidence and cleanup. Record separate environment details, results and supporting evidence for each
 * environment.
 *
 * Limitations. Portability test. Use comparable browser versions and record environment differences.
 *
 * We use AauBrowserComparison to save the library query, All category and displayed results.
 * AauCase records our actual environment and closes the browser session.
 */
public final class TC65WindowsArchLibrarySearchTest extends AauBrowserComparison {
    @Override
    protected String caseId() {
        return "TC65";
    }

    @Override
    protected void checkCase() throws Exception {
        compareOperatingSystems(true);
    }
}
