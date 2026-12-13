import java.io.IOException;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.Optional;
import java.util.concurrent.atomic.AtomicBoolean;

import org.openqa.selenium.By;
import org.openqa.selenium.Dimension;
import org.openqa.selenium.JavascriptExecutor;
import org.openqa.selenium.StaleElementReferenceException;
import org.openqa.selenium.WebDriver;
import org.openqa.selenium.WebElement;
import org.openqa.selenium.interactions.Actions;

/** Programs A to Z locators and bounded completion checks for TC20 through TC23. */
abstract class AauProgramCases extends AauMiddleCase {
    private static final By UNDERGRADUATE = By.xpath("//*[self::button or self::label or self::li or self::span"
        + " or self::p or @role='option' or @role='radio'][normalize-space(.)='Undergraduate']");
    private static final By KEYWORD = By.cssSelector("input[placeholder='Search...']");
    private static final By SEARCH = By.xpath("./ancestor::div[.//button[@type='submit']][1]//button[@type='submit']");
    private static final By PROGRAM_CARD = By.xpath("//div[./div/p and ./div/div/h2]");
    // The rendered row puts its name in the paragraph and its level badge in
    // the compact heading. Keep the values attached to the same program row.
    private static final By PROGRAM_TITLE = By.xpath("./div/p");
    private static final By PROGRAM_TYPE = By.xpath("./div/div/h2");
    private static final By SPINNER = By.cssSelector("[aria-busy='true'], [role='progressbar'], .animate-spin");
    private static final By EMPTY_NOTICE = By.xpath("//*[self::p or self::div or self::h2 or self::span]"
        + "[not(*) and (contains(translate(normalize-space(.), 'ABCDEFGHIJKLMNOPQRSTUVWXYZ',"
        + " 'abcdefghijklmnopqrstuvwxyz'), 'no program') or contains(translate(normalize-space(.),"
        + " 'ABCDEFGHIJKLMNOPQRSTUVWXYZ', 'abcdefghijklmnopqrstuvwxyz'), 'no result'))]");

    protected record Program(WebElement card, String title, String type) {
        boolean undergraduate() {
            return "UG".equalsIgnoreCase(type) || "Undergraduate".equalsIgnoreCase(type);
        }
    }

    protected record ProgramResult(List<Program> programs, String empty, boolean loading,
            boolean undergraduateSelected, String keyword) {
        List<String> rows() {
            return programs.stream().map(p -> p.title() + " | " + p.type()).toList();
        }

        Optional<Program> matchingAmharic() {
            return programs.stream()
                .filter(p -> p.undergraduate() && p.title().toLowerCase(Locale.ROOT).contains("amharic"))
                .findFirst();
        }
    }

    protected final ProgramResult searchUndergraduate(String term) throws IOException {
        step("Open Programs A to Z in a fresh browser with no saved keyword or letter selection");
        browser().manage().window().setSize(new Dimension(1440, 900));
        open(MAIN_SITE + "/A-to-Z_listing");
        environmentDetail("viewport", javascript(browser(), "return innerWidth + ' × ' + innerHeight + ' CSS px';"));
        visible(KEYWORD);
        ProgramResult before = waitFor(driver -> {
            ProgramResult state = snapshot(driver);
            return !state.loading() && (!state.programs().isEmpty() || !state.empty().isBlank()) ? state : null;
        });
        step("Select Undergraduate and enter keyword '" + term + "'");
        revealProgramTypes("initial");
        WebElement option = clickable(UNDERGRADUATE);
        WebElement action = (WebElement) javascript(browser(), """
                return arguments[0].closest('button,label,[role=option],[role=radio]') ||
                  (typeof arguments[0].onclick === 'function' ? arguments[0] :
                   typeof arguments[0].parentElement.onclick === 'function' ? arguments[0].parentElement : arguments[0]);
                """, option);
        action.click();
        WebElement keyword = visible(KEYWORD);
        keyword.clear();
        if (!term.isBlank()) {
            keyword.sendKeys(term);
        }

        kickOffSearch(keyword, !term.isBlank());
        AtomicBoolean observedLoading = new AtomicBoolean();
        String[] priorState = {null};
        long[] firstSeen = {0};
        ProgramResult result = waitFor(driver -> {
            ProgramResult candidate;
            try {
                candidate = snapshot(driver);
            } catch (StaleElementReferenceException replacedCards) {
                observedLoading.set(true);
                return null;
            }
            if (candidate.loading()) {
                observedLoading.set(true);
                priorState[0] = null;
                return null;
            }
            boolean different = !candidate.rows().equals(before.rows()) || !candidate.empty().equals(before.empty());
            boolean completion = observedLoading.get() || different;
            if (term.isBlank() && candidate.undergraduateSelected() && !candidate.programs().isEmpty()
                    && candidate.programs().stream().allMatch(Program::undergraduate)) {
                completion = true;
            }
            // A completed response must show a list or a clear empty state. Confirm it stays unchanged between polls.
            if (!completion || (!observedLoading.get() && candidate.programs().isEmpty() && candidate.empty().isBlank())) {
                return null;
            }
            String fingerprint = candidate.rows() + "\n" + candidate.empty() + "\n" + candidate.keyword();
            long now = System.nanoTime();
            if (!fingerprint.equals(priorState[0])) {
                priorState[0] = fingerprint;
                firstSeen[0] = now;
                return null;
            }
            return now - firstSeen[0] >= 600_000_000L ? candidate : null;
        });
        if (!result.undergraduateSelected()) {
            // Inspect the saved selection if the dropdown hides its choices after applying.
            revealProgramTypes("after-search");
            if (!selectedUndergraduate(browser())) {
                block("The settled result was visible, but the filter control did not expose an identifiable Undergraduate selection");
            }
            result = new ProgramResult(result.programs(), result.empty(), result.loading(), true, result.keyword());
        }
        writeEvidence("program-results.txt", "Undergraduate selected: " + result.undergraduateSelected()
            + "\nKeyword: " + result.keyword() + "\nCount: " + result.programs().size()
            + "\nEmpty feedback: " + result.empty() + "\n" + String.join("\n", result.rows()));
        capturePage("program-results-page");
        return result;
    }

    private void revealProgramTypes(String label) throws IOException {
        if (first(browser(), UNDERGRADUATE).isEmpty()) {
            step("Expand the Program Type choices with the displayed right-hand chevron");
            WebElement toggle = waitFor(driver -> (WebElement) javascript(driver, """
                    const labels = [...document.querySelectorAll('button,summary,div,p,span')]
                      .filter(e => e.innerText?.trim() === 'Program Type' && e.getBoundingClientRect().height > 0);
                    return labels.find(e => {
                      const r = e.getBoundingClientRect();
                      return r.width >= 240 && r.height >= 20 && r.height <= 100;
                    }) || null;
                    """));
            int offset = toggle.getSize().width / 2 - 18;
            new Actions(browser()).moveToElement(toggle, offset, 0).click().perform();
            try {
                visible(UNDERGRADUATE);
            } catch (org.openqa.selenium.TimeoutException timeout) {
                writeEvidence("program-toggle-" + label + ".txt", String.valueOf(javascript(browser(),
                    "return arguments[0].outerHTML.slice(0,4500);", toggle)));
                capturePage("program-choices-unavailable-" + label);
                throw timeout;
            }
        }
        capturePage("program-choices-" + label);
    }

    private void kickOffSearch(WebElement keyword, boolean required) throws IOException {
        Optional<WebElement> search = first(keyword, SEARCH);
        if (search.isEmpty() || !available(search.get())) {
            if (required) {
                block("Could not confirm the search button paired with the program keyword input");
            }
            step("No enabled search submission for a blank keyword. Inspect the immediate category filter result.");
            return;
        }
        step("Click the search submit icon paired with the program input");
        search.orElseThrow().click();
    }

    private ProgramResult snapshot(WebDriver driver) {
        List<Program> programs = new ArrayList<>();
        for (WebElement card : displayed(driver, PROGRAM_CARD)) {
            String title = first(card, PROGRAM_TITLE).map(WebElement::getText).map(AauMiddleCase::text).orElse("");
            String type = first(card, PROGRAM_TYPE).map(WebElement::getText).map(AauMiddleCase::text).orElse("");
            if (!title.isBlank()) {
                programs.add(new Program(card, title, type));
            }
        }
        boolean selected = selectedUndergraduate(driver);
        String empty = first(driver, EMPTY_NOTICE).map(WebElement::getText).map(AauMiddleCase::text).orElse("");
        String keyword = first(driver, KEYWORD).map(i -> i.getDomProperty("value")).orElse("");
        return new ProgramResult(programs, empty, first(driver, SPINNER).isPresent(), selected, keyword);
    }

    private boolean selectedUndergraduate(WebDriver driver) {
        return Boolean.TRUE.equals(javascript(driver, """
                const labels = [...document.querySelectorAll('button,label,li,p,span,[role=option],[role=radio]')];
                return labels.some(e => {
                  if (e.textContent.trim() !== 'Undergraduate') return false;
                  for (const owner of [e, e.parentElement]) {
                    if (owner && (['true','checked','on','selected','active'].some(
                        v => ['aria-selected','aria-pressed','aria-checked','data-state'].some(a => owner.getAttribute(a) === v))
                        || owner.querySelector('input:checked')
                        || owner.classList.contains('bg-blue-100'))) return true;
                  }
                  return false;
                });
                """));
    }

    private static Object javascript(WebDriver driver, String script, Object... args) {
        return ((JavascriptExecutor) driver).executeScript(script, args);
    }
}
