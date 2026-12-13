import java.io.IOException;
import java.util.Map;

import org.openqa.selenium.By;
import org.openqa.selenium.Dimension;
import org.openqa.selenium.JavascriptExecutor;
import org.openqa.selenium.Keys;
import org.openqa.selenium.WebElement;
import org.openqa.selenium.interactions.Actions;
import org.openqa.selenium.json.Json;

/**
 * TC67 Verify visible keyboard focus.
 *
 * Purpose. Check that the focused control can be identified.
 *
 * Preconditions. Selected public pages contain interactive controls.
 *
 * Data. Selected links, fields and buttons.
 *
 * Steps. 1. Open a selected page. 2. Use Tab to move between links, fields and buttons. 3. Observe the
 * focus indication for each selected control.
 *
 * Expected. Each selected focused control has a visible focus indicator.
 *
 * Evidence and cleanup. The outcome, testing environment and supporting evidence will be recorded.
 *
 * Limitations. Manual visual accessibility testing. Capture any missing focus indication.
 *
 * AauNonFunctionalCheck records the locators, bounded waits and concrete evidence.
 * AauCase records the actual environment and closes the browser session.
 */
public final class TC67VisibleKeyboardFocusTest extends AauNonFunctionalCheck {
    @Override
    protected String caseId() {
        return "TC67";
    }

    @Override
    protected void checkCase() throws Exception {
        browser().manage().window().setSize(new Dimension(1440, 900));
        open("https://www.aau.edu.et/");
        visible(By.xpath("//button[normalize-space(.)='Latest']"));
        environmentDetail("viewport", ((JavascriptExecutor) browser()).executeScript("return innerWidth + 'x' + innerHeight"));
        Actions keys = new Actions(browser());
        Json json = new Json();
        StringBuilder trace = new StringBuilder();
        boolean linkChecked = false;
        boolean inputChecked = false;

        // Tab through the original selected path. Capture the omitted field and icon link precisely.
        for (int number = 1; number <= 16 && !(linkChecked && inputChecked); number++) {
            keys.sendKeys(Keys.TAB).perform();
            Thread.sleep(240);
            WebElement selected = browser().switchTo().activeElement();
            Map<String, Object> details = describe(selected);
            trace.append(number).append(' ').append(json.toJson(details)).append('\n');
            String tag = selected.getTagName();
            if (!linkChecked && tag.equals("a") && selected.getText().isBlank()) {
                captureComparison("header-icon-link", selected, keys, number);
                linkChecked = true;
            }
            if (!inputChecked && tag.equals("input")) {
                captureComparison("header-input", selected, keys, number);
                inputChecked = true;
            }
        }
        writeEvidence("targeted-focus-order.txt", trace.toString());
        if (!linkChecked || !inputChecked) {
            block("Could not identify both original focus gap controls in the recorded Tab path");
        }
        requireEvidenceReview("Compare the captured focused and blurred states at the recorded control positions. Combine these with the earlier header button and Portal observations.");
    }

    private void captureComparison(String label, WebElement selected, Actions keys, int number)
            throws IOException, InterruptedException {
        Json json = new Json();
        writeEvidence(label + "-focused.json", json.toJson(describe(selected)));
        captureViewport(label + "-focused");
        // Move away and return with real key presses. The saved images do not add a focus ring.
        keys.keyDown(Keys.SHIFT).sendKeys(Keys.TAB).keyUp(Keys.SHIFT).perform();
        Thread.sleep(240);
        writeEvidence(label + "-blurred.json", json.toJson(describe(selected)));
        captureViewport(label + "-blurred");
        keys.sendKeys(Keys.TAB).perform();
        if (!selected.equals(browser().switchTo().activeElement())) {
            block("The original control could not be refocused after the comparison at Tab " + number);
        }
        step("Captured focused and unfocused states for " + label + " at Tab " + number);
    }

    @SuppressWarnings("unchecked")
    private Map<String, Object> describe(WebElement control) throws IOException {
        return (Map<String, Object>) ((JavascriptExecutor) browser()).executeScript("""
                const e = arguments[0];
                const r = e.getBoundingClientRect();
                const s = getComputedStyle(e);
                const descendants = Array.from(e.children).slice(0, 5).map(child => {
                    const c = getComputedStyle(child);
                    return {tag: child.tagName, outline: c.outline, background: c.backgroundColor,
                        boxShadow: c.boxShadow};
                });
                return {tag: e.tagName, href: e.getAttribute('href'), type: e.getAttribute('type'),
                    ariaLabel: e.getAttribute('aria-label'), placeholder: e.getAttribute('placeholder'),
                    text: e.innerText?.trim().slice(0, 120) || '',
                    focused: e === document.activeElement, focusVisible: e.matches(':focus-visible'),
                    x: r.x, y: r.y, width: r.width, height: r.height,
                    viewportWidth: innerWidth, viewportHeight: innerHeight, scrollY,
                    outline: s.outline, outlineOffset: s.outlineOffset, boxShadow: s.boxShadow,
                    background: s.backgroundColor, border: s.border, opacity: s.opacity,
                    caretColor: s.caretColor, descendants};
                """, control);
    }
}
