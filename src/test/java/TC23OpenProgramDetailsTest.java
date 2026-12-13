import java.util.Locale;
import java.util.Optional;

import org.openqa.selenium.By;
import org.openqa.selenium.JavascriptExecutor;
import org.openqa.selenium.WebElement;
import org.openqa.selenium.interactions.Actions;

/** TC23 / TS07: inspect available detail information for a matching Amharic undergraduate program. */
public class TC23OpenProgramDetailsTest extends AauProgramCases {
    @Override protected String caseId() { return "TC23"; }

    @Override protected void checkCase() throws Exception {
        ProgramResult result = searchUndergraduate("Amharic");
        Optional<Program> match = result.matchingAmharic();
        if (match.isEmpty()) {
            block("No matching Amharic undergraduate program was available to open");
        }
        Program program = match.orElseThrow();
        // A control scoped to the matching card avoids assuming every card has a detail action.
        Optional<WebElement> action = displayed(program.card(), By.cssSelector("a[href], button, [role='button']"))
            .stream().filter(AauMiddleCase::available).filter(e -> {
                String label = (e.getText() + " " + e.getAccessibleName()).toLowerCase(Locale.ROOT);
                return label.contains("details") || label.contains(program.title().toLowerCase(Locale.ROOT));
            }).findFirst();
        if (action.isEmpty()) {
            // Some rendered cards attach the observed pointer action to the
            // program title or its wrapper instead of using a link element.
            WebElement titledAction = (WebElement) ((JavascriptExecutor) browser()).executeScript("""
                    const card = arguments[0], title = card.querySelector('h2,h3');
                    for (let e = title; e && card.contains(e); e = e.parentElement) {
                      if (typeof e.onclick === 'function' && getComputedStyle(e).cursor === 'pointer') return e;
                    }
                    return null;
                    """, program.card());
            action = Optional.ofNullable(titledAction);
        }
        if (action.isEmpty()) {
            // The settled Amharic result shows a plus at the end of its row.
            // A contained visible icon at that end is the observed fallback.
            WebElement plus = (WebElement) ((JavascriptExecutor) browser()).executeScript("""
                    const row = arguments[0], bounds = row.getBoundingClientRect();
                    return [...row.querySelectorAll('svg')].find(e => {
                      const r = e.getBoundingClientRect();
                      return r.width >= 10 && r.width <= 45 && r.height >= 10 && r.height <= 45
                        && r.left >= bounds.left + bounds.width * .80 && r.bottom > r.top;
                    }) || null;
                    """, program.card());
            action = Optional.ofNullable(plus);
        }
        if (action.isEmpty()) {
            writeEvidence("program-card-controls.txt", String.valueOf(((JavascriptExecutor) browser()).executeScript(
                    "return arguments[0].outerHTML.slice(0,6000);", program.card())));
            block("No details control could be identified for " + program.title());
        }
        step("Open the details control for " + program.title());
        WebElement control = action.orElseThrow();
        String before = visible(By.tagName("body")).getText();
        new Actions(browser()).moveToElement(control).click().perform();
        String detail = waitFor(d -> first(d, By.tagName("body")).map(WebElement::getText)
            .filter(t -> !t.equals(before) && !t.isBlank()).orElse(null));
        writeEvidence("program-details.txt", "Selected program: " + program.title() + "\n" + detail);
        capturePage("program-details-page");
        expect(detail.contains(program.title()), "details associated with " + program.title(),
            detail.contains(program.title()) ? "selected name visible after opening" : "selected name missing");
        requireEvidenceReview("Confirm the captured expanded details correspond to the selected program and are legible.");
    }
}
