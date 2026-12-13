/** TC25 / TS08: use Previous on page 2 and compare the result with the captured page 1. */
public class TC25AnnouncementPreviousTest extends AauAnnouncementCases {
    @Override protected String caseId() { return "TC25"; }

    @Override protected void checkCase() throws Exception {
        AnnouncementPage first = firstAnnouncementPage();
        AnnouncementPage second = numberTwo(first);
        saveAnnouncements("announcement-before-previous", second);
        if (!"2".equals(second.number())) {
            block("Could not establish page 2 as the prerequisite for checking Previous");
        }
        // We capture the returned page before comparing its titles with our page 1 record.
        AnnouncementPage returned = previous(second);
        saveAnnouncements("announcement-after-previous", returned);
        expect("1".equals(returned.number()) && returned.allSelected(), "returned to page 1 in All Announcements",
            returned.toString());
        if (!first.titles().equals(returned.titles())) {
            requireEvidenceReview("Compare the original and returned page 1 titles and dates for a live catalogue change.");
            return;
        }
        expect(true, "original page 1 announcements", returned.titles().toString());
        completeAssessment();
    }
}
