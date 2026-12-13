/**
 * TC04. Verify first and last boundary controls and one Next transition.
 * Preconditions and test data: The public emergency directory and identified Previous and Next controls.
 * Navigation, locators and waiting: Locate scoped pagination by ARIA label and advance one page at a time within a finite cap.
 * Evidence and limits: Save the first, following and last page evidence, then close the browser.
 * AauCase records original outcomes and closes the Selenium session.
 */
public class TC04EmergencyDirectoryPaginationTest extends AauEmergencyCases {
    @Override
    protected String caseId() {
        return "TC04";
    }

    @Override
    protected void assessDirectory() throws Exception {
        Directory page = observedEmergencyDirectory();
        Pagination initial = pagination(page);
        saveDirectory("pagination-first", page);
        if (initial.previous() == null || initial.next() == null) {
            block("The displayed directory has no identifiable Previous and Next controls");
        }
        if (!initial.selected().equals("1")) {
            block("The first selected pagination page could not be confirmed");
        }
        expect(disabled(initial.previous()), "Previous disabled on the first page", initial.controls().toString());
        if (disabled(initial.next())) {
            expect(true, "Next disabled on a single-page last page", initial.controls().toString());
            completeAssessment();
            return;
        }
        page = nextDirectory(page, "Emergency Services");
        saveDirectory("pagination-following", page);
        expect(pagination(page).selected().equals("2"), "active Next opens page 2", "selected page " + pagination(page).selected());
        for (int transitions = 0; transitions < 30; transitions++) {
            Pagination current = pagination(page);
            if (current.next() == null) {
                block("The Next boundary disappeared after a page change");
            }
            if (disabled(current.next())) {
                saveDirectory("pagination-last", page);
                expect(true, "Next disabled at the last page", current.controls().toString());
                completeAssessment();
                return;
            }
            page = nextDirectory(page, "Emergency Services");
        }
        block("The last directory page could not be reached within the bounded navigation scope");
    }
}
