/**
 * TC71 Verify spelling and unintended duplication.
 *
 * Purpose. Check selected content for clear spelling errors and duplicated information.
 *
 * Preconditions. Selected page content is readable.
 *
 * Data. Selected headings, titles and text.
 *
 * Steps. 1. Record the selected pages and headings. 2. Read titles and content. 3. Check for clear
 * spelling errors. 4. Check for unintended duplication. 5. Record each confirmed problem.
 *
 * Expected. The inspected content is understandable and has no clear spelling errors or unintended
 * duplicate entries.
 *
 * Evidence and cleanup. The outcome, testing environment and supporting evidence will be recorded.
 *
 * Limitations. Manual review. Proper names and intentionally repeated navigation are not automatically
 * errors.
 *
 * AauNonFunctionalCheck records the locators, bounded waits and concrete evidence.
 * AauCase records the actual environment and closes the browser session.
 */
public final class TC71SpellingAndDuplicationTest extends AauNonFunctionalCheck {
    @Override
    protected String caseId() {
        return "TC71";
    }

    @Override
    protected void checkCase() throws Exception {
        content("spelling");
    }
}
