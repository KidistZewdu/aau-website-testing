import java.time.LocalDate;
import org.openqa.selenium.WebDriverException;
import org.testng.SkipException;

/**
 * TC07. Verify both documented November 2026 archive records open corresponding readable details.
 * Preconditions and test data: November 2026 selectors, the documented workshop on 27 November and vacancy announcement on 20 November.
 * Navigation, locators and waiting: Apply the filters with a bounded result wait and select each exact title/date link through its result.
 * Evidence and limits: Save each source and destination independently. A visible error is recorded as displayed text.
 * AauCase records original outcomes and closes the Selenium session.
 */
public class TC07NovemberArchiveDestinationsTest extends AauPublicCases {
    @Override
    protected String caseId() {
        return "TC07";
    }

    @Override
    protected void checkCase() throws Exception {
        Detail workshop = inspect(WORKSHOP, LocalDate.of(2026, 11, 27), "workshop");
        Detail announcement = inspect(ANNOUNCEMENT, LocalDate.of(2026, 11, 20), "announcement");
        Boolean workshopMatches = destinationMatches(workshop, WORKSHOP);
        Boolean announcementMatches = destinationMatches(announcement, ANNOUNCEMENT);
        String observations = "Workshop " + assessed(workshopMatches) + "; announcement " + assessed(announcementMatches);
        boolean mismatch = Boolean.FALSE.equals(workshopMatches) || Boolean.FALSE.equals(announcementMatches);
        if (mismatch) {
            expect(false, "both samples open matching and readable detail pages", observations);
        }
        if (workshopMatches == null || announcementMatches == null) {
            block("Both destinations could not be assessed. " + observations);
        }
        expect(true, "both samples open matching and readable detail pages", observations);
        completeAssessment();
    }

    private Detail inspect(String title, LocalDate date, String label) throws Exception {
        try {
            desktop(ARCHIVES);
            ArchivePage archive = applyArchive(NOVEMBER, label + "-archives");
            return archiveDestination(archive, title, date, label);
        } catch (WebDriverException | SkipException obstacle) {
            step("Archive sample could not be assessed for " + title + ": " + obstacle.getClass().getSimpleName());
            capturePage(label + "-obstacle");
            return null;
        }
    }

    private Boolean destinationMatches(Detail detail, String requiredTitle) throws Exception {
        if (detail == null || !detail.complete() && !detail.visibleError()) {
            step("Destination for [" + requiredTitle + "] was not assessed");
            return null;
        }
        boolean matches = !detail.visibleError() && titleMatches(detail, requiredTitle) && !detail.text().isBlank();
        step("Destination for [" + requiredTitle + "] " + assessed(matches) + ": headings [" + detail.headings()
            + "]; visible page error " + detail.visibleError() + "; visible body present " + !detail.text().isBlank());
        return matches;
    }

    private String assessed(Boolean result) {
        return result == null ? "Blocked" : result ? "Pass" : "Fail";
    }
}
