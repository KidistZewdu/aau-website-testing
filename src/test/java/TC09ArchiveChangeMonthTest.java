import java.time.Month;
import java.time.YearMonth;

/**
 * TC09. Verify that applying a second month updates Monthly Archives to the correct period.
 * Preconditions and test data: November 2026 and October 2026, or one available alternate month in 2026.
 * Navigation, locators and waiting: Use the same scoped selectors and inspect completion and dates for the new period.
 * Evidence and limits: Save the first results, selected second month and its observed state.
 * AauCase records original outcomes and closes the Selenium session.
 */
public class TC09ArchiveChangeMonthTest extends AauPublicCases {
    @Override
    protected String caseId() {
        return "TC09";
    }

    @Override
    protected void checkCase() throws Exception {
        desktop(ARCHIVES);
        ArchivePage first = applyArchive(NOVEMBER, "first-month");
        if (!first.complete()) {
            block("The November 2026 baseline could not be confirmed");
        }
        Month month = anotherMonth(NOVEMBER, OCTOBER);
        if (month == null) {
            block("No second selectable month could be identified");
        }
        YearMonth secondPeriod = YearMonth.of(NOVEMBER.getYear(), month);
        step("Second month selected for this attempt: " + secondPeriod);
        ArchivePage second = applyArchive(secondPeriod, "second-month");
        checkArchivePeriod(second);
        if (second.entries().isEmpty() || second.entries().stream().anyMatch(row -> row.date() != null)) {
            completeAssessment();
        }
    }
}
