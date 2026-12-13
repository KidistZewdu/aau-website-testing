/** TC27 / TS08: inspect the disabled Next and available Previous boundary on the final page. */
public class TC27LastAnnouncementPageTest extends AauAnnouncementCases {
    @Override protected String caseId() { return "TC27"; }

    @Override protected void checkCase() throws Exception {
        // We reach the last page through the visible controls before checking its navigation limits.
        AnnouncementPage finalPage = last(firstAnnouncementPage());
        saveAnnouncements("announcement-last-page", finalPage);
        expect(finalPage.nextAvailable().filter(available -> !available).isPresent(), "Next disabled on the last page",
            finalPage.nextAvailable().map(String::valueOf).orElse("control absent"));
        if (!"1".equals(finalPage.number())) {
            expect(finalPage.previousAvailable(), "Previous available when an earlier page exists",
                String.valueOf(finalPage.previousAvailable()));
        }
        completeAssessment();
    }
}
