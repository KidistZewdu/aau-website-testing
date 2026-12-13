/**
 * TC72 Verify information completeness and consistency.
 *
 * Purpose. Check whether selected published information is complete and consistent where it can be
 * verified.
 *
 * Preconditions. Selected content and reliable comparison information are available.
 *
 * Data. Selected published information and available official comparison sources.
 *
 * Steps. 1. Record the selected pages. 2. Inspect titles, dates and details. 3. Compare related
 * information across available official pages. 4. Investigate missing, inconsistent or outdated
 * information. 5. Record confirmed issues separately from observations.
 *
 * Expected. Inspected information is complete for its stated purpose and consistent with available
 * official evidence.
 *
 * Evidence and cleanup. The outcome, testing environment and supporting evidence will be recorded.
 *
 * Limitations. Do not claim outdated or inaccurate content without sufficient evidence.
 *
 * AauNonFunctionalCheck records the locators, bounded waits and concrete evidence.
 * AauCase records the actual environment and closes the browser session.
 */
public final class TC72PublishedInformationConsistencyTest extends AauNonFunctionalCheck {
    @Override
    protected String caseId() {
        return "TC72";
    }

    @Override
    protected void checkCase() throws Exception {
        content("consistency");
    }
}
