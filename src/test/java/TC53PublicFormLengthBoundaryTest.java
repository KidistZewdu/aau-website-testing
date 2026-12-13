import java.util.List;
import java.util.Map;

import org.openqa.selenium.By;
import org.openqa.selenium.Dimension;
import org.openqa.selenium.JavascriptExecutor;
import org.openqa.selenium.TimeoutException;
import org.openqa.selenium.WebElement;

/** We test TC53 by typing harmless sample text only in a public field with a declared maximum. */
public final class TC53PublicFormLengthBoundaryTest extends AauCase {
    private static final String HOME = "https://www.aau.edu.et/";
    private static final By FIELD = By.cssSelector(
            "input[type=email], input[type=search], input[type=text], input:not([type]), textarea");
    private static final By HEADER_SEARCH = By.cssSelector("img[src='/images/carbon-search.svg']");

    private final StringBuilder audit = new StringBuilder();

    @Override
    protected String caseId() {
        return "TC53";
    }

    @Override
    protected void checkCase() throws Exception {
        browser().manage().window().setSize(new Dimension(1440, 900));
        try {
            environmentDetail("viewport", js("return innerWidth + ' × ' + innerHeight + ' CSS px';"));
            WebElement field = inspectPublicPage(HOME, "Homepage public fields");
            if (field == null) {
                try {
                    clickable(HEADER_SEARCH).click();
                    visible(By.cssSelector("input[placeholder='Search here....']"));
                    field = inspectFields("Homepage expanded search");
                } catch (TimeoutException obstacle) {
                    audit.append("Homepage search control or field did not become visible.\n");
                }
            }
            if (field == null) {
                field = inspectPublicPage(HOME + "A-to-Z_listing", "A-to-Z Listing public fields");
            }
            if (field == null) {
                field = inspectPublicPage(HOME + "contactus", "Contact us public fields");
            }
            if (field == null) {
                block("Our public field checks did not establish a suitable declared maximum. "
                        + "We need a reachable public field with a documented or client-declared limit for N−1, N and N+1.");
            }
            exercise(field);
        } finally {
            writeEvidence("public-field-constraints.txt", audit.toString());
        }
    }

    private WebElement inspectPublicPage(String url, String label) throws Exception {
        try {
            open(url);
            visible(By.tagName("main"));
        } catch (TimeoutException obstacle) {
            // We record the loading limitation and still inspect any controls that did become visible.
            audit.append(label).append(": the browser or main content wait timed out.\n");
        }
        if (!browser().getCurrentUrl().startsWith(HOME)) {
            audit.append(label).append(": the browser did not reach the AAU public site.\n");
            return null;
        }
        return inspectFields(label);
    }

    private WebElement inspectFields(String label) throws Exception {
        step("Inspect declared input length constraints on " + label);
        audit.append(label).append(" | ").append(browser().getCurrentUrl()).append('\n');
        WebElement candidate = null;
        int checked = 0;
        for (WebElement field : browser().findElements(FIELD)) {
            if (!field.isDisplayed() || !field.isEnabled() || field.getDomAttribute("readonly") != null) continue;
            if (Boolean.TRUE.equals(js("return !!arguments[0].closest('form')?.querySelector('input[type=password]');",
                    field))) continue;
            String attribute = field.getDomAttribute("maxlength");
            String type = field.getDomProperty("type");
            Object fieldHint = js("""
                    const f = arguments[0];
                    return (f.getAttribute('aria-describedby') || '').trim().split(/ +/).filter(Boolean)
                        .map(id => document.getElementById(id)?.innerText || '').join(' | ');
                    """, field);
            audit.append("Name=").append(field.getAccessibleName()).append(" | type=").append(type)
                .append(" | maxlength=").append(attribute == null ? "[undeclared]" : attribute)
                .append(" | pattern=").append(field.getDomAttribute("pattern"))
                .append(" | field hint=").append(fieldHint).append('\n');
            checked++;
            if (attribute == null || !attribute.matches("[0-9]{1,3}") || field.getDomAttribute("pattern") != null) continue;
            int limit = Integer.parseInt(attribute);
            int minimum = "email".equals(type) ? 16 : 2;
            if (candidate == null && limit >= minimum && limit <= 500) candidate = field;
        }
        audit.append("Visible editable text fields inspected: ").append(checked).append('\n');
        return candidate;
    }

    private void exercise(WebElement field) throws Exception {
        int limit = Integer.parseInt(field.getDomAttribute("maxlength"));
        String type = field.getDomProperty("type");
        audit.append("Selected ").append(field.getAccessibleName()).append(" with N=").append(limit).append('\n');
        try {
            for (int length : List.of(limit - 1, limit, limit + 1)) {
                // sendKeys exercises normal typing. We never press Enter or click a submit control.
                field.clear();
                field.sendKeys("email".equals(type) ? sampleEmail(length) : "a".repeat(length));
                Map<?, ?> result = (Map<?, ?>) js("""
                        const e = arguments[0];
                        return { retained:e.value.length, valid:e.validity.valid, tooLong:e.validity.tooLong,
                            message:e.validationMessage };
                        """, field);
                int retained = ((Number) result.get("retained")).intValue();
                audit.append("Typed ").append(length).append(" | retained ").append(retained)
                    .append(" | native validation ").append(result).append('\n');
                captureViewport("local-length-" + length);
                if (length <= limit) {
                    expect(retained == length && Boolean.TRUE.equals(result.get("valid")),
                            "the correctly formatted value retains every character at " + length,
                            retained + " retained | valid=" + result.get("valid"));
                } else {
                    expect(retained <= limit || Boolean.TRUE.equals(result.get("tooLong")),
                            "the above-limit value is rejected or flagged",
                            retained + " retained | tooLong=" + result.get("tooLong"));
                }
            }
            completeAssessment();
        } finally {
            field.clear();
            step("Cleared the tested public field without submission");
        }
    }

    private static String sampleEmail(int length) {
        String base = "@qa.example";
        int local = Math.min(60, length - base.length());
        StringBuilder address = new StringBuilder("a".repeat(local)).append('@');
        int remaining = length - address.length() - ".example".length();
        while (remaining > 63) {
            address.append("b".repeat(56)).append('.');
            remaining -= 57;
        }
        return address.append("b".repeat(remaining)).append(".example").toString();
    }

    private Object js(String script, Object... args) throws Exception {
        return ((JavascriptExecutor) browser()).executeScript(script, args);
    }
}
