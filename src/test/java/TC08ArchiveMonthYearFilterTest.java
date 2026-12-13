/**
 * TC08. Verify that the November 2026 filter displays dated records from that period.
 * Preconditions and test data: Monthly Archives must expose month, year and Get Archive controls.
 * Navigation, locators and waiting: Use the scoped archive selectors and wait for an update or explicit empty message.
 * Evidence and limits: Save displayed dates and undated rows separately in the record evidence.
 * AauCase records original outcomes and closes the Selenium session.
 */
public class TC08ArchiveMonthYearFilterTest extends AauPublicCases {
    @Override
    protected String caseId() {
        return "TC08";
    }

    @Override
    protected void checkCase() throws Exception {
        desktop(ARCHIVES);
        ArchivePage page = applyArchive(NOVEMBER, "november-2026");
        checkArchivePeriod(page);
        if (page.entries().isEmpty() || page.entries().stream().anyMatch(row -> row.date() != null)) {
            completeAssessment();
        }
    }
}
