/** TC26 / TS08: check that the All Announcements Next control shows the page 2 entries. */
public class TC26AnnouncementNextTest extends AauAnnouncementCases {
    @Override protected String caseId() { return "TC26"; }

    @Override protected void checkCase() throws Exception {
        AnnouncementPage first = firstAnnouncementPage();
        // We use Next on page 1 and save the resulting selection and titles.
        AnnouncementPage second = next(first);
        saveAnnouncements("announcement-after-next", second);
        expect("2".equals(second.number()) && second.allSelected(), "page 2 selected in All Announcements", second.toString());
        expect(!new java.util.HashSet<>(first.titles()).equals(new java.util.HashSet<>(second.titles())),
            "page 2 corresponding earlier entries", second.titles().toString());
        completeAssessment();
    }
}
