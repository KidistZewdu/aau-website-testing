/** TC24 / TS08: compare page 1 and page 2 after clicking the number 2 in All Announcements. */
public class TC24AnnouncementPageTwoMouseTest extends AauAnnouncementCases {
    @Override protected String caseId() { return "TC24"; }

    @Override protected void checkCase() throws Exception {
        AnnouncementPage first = firstAnnouncementPage();
        // We click the displayed page number 2, then wait for the new page and its titles.
        AnnouncementPage second = numberTwo(first);
        saveAnnouncements("announcement-page-after-number-2", second);
        expect("2".equals(second.number()) && second.allSelected(), "page 2 selected in All Announcements", second.toString());
        expect(!new java.util.HashSet<>(first.titles()).equals(new java.util.HashSet<>(second.titles())),
            "a different set of displayed announcement titles", second.titles().toString());
        expect(second.previousAvailable(), "Previous available on page 2", String.valueOf(second.previousAvailable()));
        completeAssessment();
    }
}
