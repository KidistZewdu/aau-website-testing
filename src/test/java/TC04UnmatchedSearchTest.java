import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.Duration;
import java.time.Instant;
import java.util.Arrays;
import java.util.List;
import java.util.Locale;

import org.openqa.selenium.By;
import org.openqa.selenium.Keys;
import org.openqa.selenium.NoSuchElementException;
import org.openqa.selenium.OutputType;
import org.openqa.selenium.StaleElementReferenceException;
import org.openqa.selenium.WebElement;
import org.openqa.selenium.chrome.ChromeDriver;
import org.openqa.selenium.chrome.ChromeDriverService;
import org.openqa.selenium.chrome.ChromeOptions;
import org.openqa.selenium.support.ui.ExpectedConditions;
import org.openqa.selenium.support.ui.WebDriverWait;
import org.testng.Assert;
import org.testng.SkipException;
import org.testng.annotations.Test;

public class TC04UnmatchedSearchTest {
    private static final String NEGATIVE = "zzqaunmatched20261126";
    private static final int OBSERVATION_SECONDS = 60;
    private static final By HEADER_ICON = By.cssSelector("img[src='/images/carbon-search.svg']");
    private static final By HEADER_INPUT = By.cssSelector("input[placeholder='Search here....']");
    private static final By MAIN_INPUT = By.cssSelector("input[placeholder='START YOUR SEARCH']");
    private static final By SEARCH = By.xpath(
            "//input[@placeholder='START YOUR SEARCH']/parent::div/button");
    private static final By ALL = By.xpath("//button[normalize-space(.)='All']");
    private static final By SECTION = By.xpath(
            "//input[@placeholder='START YOUR SEARCH']/ancestor::div[5]");
    private static final By REGION = By.cssSelector("div.listOfResult");
    private static final By TITLES = By.cssSelector("div.listOfResult div.announcement a.title");

    private record State(String keyword, List<String> titles, String feedback,
                         String category, String ariaMessages, boolean loadingSignal) {}
    private record Controls(boolean editable, boolean focused, boolean editVerified,
                            boolean searchEnabled) {
        boolean usable() { return editable && focused && editVerified && searchEnabled; }
    }

    private ChromeDriver driver;
    private ChromeDriverService service;
    private WebDriverWait wait;
    private Path evidence;
    private final StringBuilder log = new StringBuilder();
    private boolean categoryAvailable;
    private boolean negativeSubmitted;
    private boolean evidenceIssue;
    private String stage = "Preparing evidence";
    private String outcome = "NOT COMPLETED";
    private String reason = "";
    private State finalState;
    private long lastChangeAt;

    @Test(description = "TC04: Feedback and usable controls after an unmatched search")
    public void tc04_unmatchedSearchFeedback() throws IOException {
        evidence = Files.createDirectories(Path.of(
                "target", "aau-evidence", "TC04-" + System.currentTimeMillis()));
        note("Test case: TC04 / TS04 - Feedback for an Unmatched Search");
        note("Started (UTC): " + Instant.now());
        note("Starting keyword: library");
        note("Required negative keyword: " + NEGATIVE);
        note("Observation allowance: " + OBSERVATION_SECONDS + " seconds after submission");
        note("Java: " + System.getProperty("java.version"));
        note("Operating system: " + System.getProperty("os.name")
                + " " + System.getProperty("os.version"));
        note("Evidence folder: " + evidence.toAbsolutePath());
        saveLog();

        try {
            step("Starting Chrome");
            ChromeOptions options = new ChromeOptions();
            options.addArguments("--window-size=1400,1000");
            options.setExperimentalOption("detach", true);
            service = new ChromeDriverService.Builder().build();
            driver = new ChromeDriver(service, options);
            driver.manage().timeouts().pageLoadTimeout(Duration.ofSeconds(60));
            wait = new WebDriverWait(driver, Duration.ofSeconds(60));
            note("Browser: " + driver.getCapabilities().getBrowserName()
                    + " " + driver.getCapabilities().getBrowserVersion());

            step("Opening the homepage, entering library in header search and submitting");
            driver.get("https://www.aau.edu.et/");
            wait.until(ExpectedConditions.elementToBeClickable(HEADER_ICON)).click();
            WebElement header = wait.until(browser -> firstVisible(HEADER_INPUT));
            header.sendKeys("library", Keys.ENTER);
            wait.until(ExpectedConditions.urlContains("/globalsearch"));
            wait.until(ExpectedConditions.visibilityOfElementLocated(MAIN_INPUT));
            selectAllWhenAvailable();

            step("Establishing library results within TC04");
            replaceKeyword("library");
            wait.until(ExpectedConditions.elementToBeClickable(SEARCH)).click();
            State baseline = waitForBaseline();
            note("Baseline URL: " + driver.getCurrentUrl());
            note("Baseline category: " + baseline.category());
            note("Baseline displayed result count: " + baseline.titles().size());
            writeText("baseline-results.txt", String.join(System.lineSeparator(), baseline.titles()));
            scrollTo(driver.findElement(MAIN_INPUT));
            screenshot("baseline-search.png", null);

            step("Clearing the main field and entering the exact negative keyword");
            replaceKeyword(NEGATIVE);
            screenshot("negative-before-submit.png", null);
            String beforeUrl = driver.getCurrentUrl();
            wait.until(ExpectedConditions.elementToBeClickable(SEARCH)).click();
            negativeSubmitted = true;

            step("Observing the submitted negative search for up to 60 seconds");
            finalState = observeNegative(baseline);
            note("URL before negative submission: " + beforeUrl);
            note("URL after negative submission: " + driver.getCurrentUrl());
            note("URL unchanged: " + beforeUrl.equals(driver.getCurrentUrl()));
            note("An unchanged URL alone is not a failure.");
            note("Final displayed result count: " + finalState.titles().size());
            note("Result-area feedback: [" + finalState.feedback() + "]");
            note("ARIA messages: [" + finalState.ariaMessages() + "]");

            step("Checking input editability and the SEARCH button without submitting again");
            Controls controls = checkControls();
            note("Controls: " + controls);
            State afterControls = readState();
            boolean unchanged = finalState.equals(afterControls);
            note("Search state preserved after the control check: " + unchanged);
            scrollTo(driver.findElement(MAIN_INPUT));
            screenshot("negative-final.png", null);
            screenshot("negative-section.png", driver.findElement(SECTION));
            writeText("negative-page-text.txt", driver.findElement(SECTION).getText());
            writeText("negative-results.txt", "Keyword: " + afterControls.keyword()
                    + "\nCategory: " + afterControls.category()
                    + "\nDisplayed titles: " + afterControls.titles().size()
                    + "\nFeedback: [" + afterControls.feedback() + "]"
                    + "\nARIA messages: [" + afterControls.ariaMessages() + "]"
                    + "\nTitles:\n" + String.join("\n", afterControls.titles()));

            boolean stable = System.nanoTime() - lastChangeAt >= Duration.ofSeconds(3).toNanos();
            boolean queryCorrect = afterControls.keyword().equals(NEGATIVE)
                    && categoryCorrect(afterControls);
            boolean noResultsDeclared = afterControls.titles().isEmpty()
                    && explicitNoResults(afterControls.feedback())
                    && !afterControls.loadingSignal();
            if (!queryCorrect || !unchanged || !stable) {
                outcome = "BLOCKED";
                reason = "The intended negative search state could not be assessed consistently.";
            } else if (noResultsDeclared) {
                outcome = controls.usable() ? "PASS" : "FAIL";
                reason = controls.usable()
                        ? "Visible no-results feedback and usable search controls were confirmed."
                        : "The page declared no results, but the search controls failed the usability check.";
            } else if (afterControls.titles().stream()
                    .anyMatch(title -> title.toLowerCase(Locale.ROOT).contains(NEGATIVE))) {
                outcome = "BLOCKED";
                reason = "A result title contains the negative keyword; the no-match condition "
                        + "was not established. Review the saved result.";
            } else {
                outcome = "PENDING FEEDBACK REVIEW";
                reason = "No unambiguous completed no-results state was established. "
                        + "Review the observations and the search page left open.";
                note("A stable empty area does not independently prove request completion.");
                note("Remaining results need review for stale or unrelated content.");
                note("Record any later review verdict separately; retain this raw execution log.");
            }
        } catch (Exception ex) {
            outcome = "BLOCKED";
            reason = "Execution obstacle at " + stage + ": " + ex;
            note("An execution obstacle alone does not establish a website defect.");
            screenshot("execution-obstacle.png", null);
        } finally {
            if (driver != null) {
                try {
                    note("Final page URL: " + driver.getCurrentUrl());
                } catch (Exception ex) {
                    note("Final page inspection issue: " + ex);
                }
            }
            try {
                if (driver != null && !negativeSubmitted) driver.quit();
                if (service != null) service.stop();
                note(negativeSubmitted
                        ? "Post-condition: Chrome is left on the submitted search page for review. "
                          + "The driver service was stopped with detach enabled. Close Chrome after review."
                        : "Cleanup: Stopped the browser/service after the setup obstacle.");
            } catch (Exception ex) {
                note("Browser/service cleanup issue: " + ex);
            }
            note("Scope: One negative keyword after a library baseline; no result links were opened.");
            note("The 60-second observation allowance is not a performance requirement.");
            note("DOM stability and absent ARIA loading markers are not network-completion proof.");
            note("Finished (UTC): " + Instant.now());
            saveLog();
        }

        if (evidenceIssue && !outcome.equals("FAIL")) {
            outcome = "BLOCKED";
            reason = "Evidence could not be fully saved; see the recorded file issues.";
        }
        note("TC04 status: " + outcome);
        note("Reason: " + reason);
        note("Evidence folder: " + evidence.toAbsolutePath());
        saveLog();
        if (evidenceIssue && !outcome.equals("FAIL") && !outcome.equals("BLOCKED")) {
            outcome = "BLOCKED";
            reason = "Final evidence could not be fully saved.";
            note("TC04 status: " + outcome);
            note("Reason: " + reason);
            saveLog();
        }
        if (outcome.equals("FAIL")) Assert.fail("TC04: " + reason);
        if (!outcome.equals("PASS") || evidenceIssue) {
            throw new SkipException("TC04 " + outcome + ": " + reason);
        }
    }

    private void selectAllWhenAvailable() {
        WebElement search = driver.findElement(SEARCH);
        WebElement controls = driver.findElement(MAIN_INPUT).findElement(By.xpath("../.."));
        List<WebElement> categoryButtons = controls.findElements(By.tagName("button")).stream()
                .filter(WebElement::isDisplayed).filter(button -> !button.equals(search)).toList();
        categoryAvailable = !categoryButtons.isEmpty();
        if (categoryAvailable) {
            wait.until(ExpectedConditions.elementToBeClickable(ALL)).click();
            note("Category action: Clicked All.");
        } else {
            note("Category controls are not displayed; the All step is not applicable.");
        }
    }

    private void replaceKeyword(String text) {
        WebElement input = wait.until(ExpectedConditions.elementToBeClickable(MAIN_INPUT));
        input.sendKeys(Keys.chord(Keys.CONTROL, "a"), Keys.BACK_SPACE, text);
        wait.until(browser -> text.equals(driver.findElement(MAIN_INPUT).getDomProperty("value")));
    }

    private State waitForBaseline() {
        State[] previous = { null };
        long[] since = { System.nanoTime() };
        return wait.until(browser -> {
            try {
                State state = readState();
                boolean ready = state.keyword().equals("library") && categoryCorrect(state)
                        && state.titles().stream().anyMatch(title -> title.toLowerCase(Locale.ROOT)
                        .contains("library")) && !state.loadingSignal();
                if (!ready || !state.equals(previous[0])) {
                    previous[0] = state;
                    since[0] = System.nanoTime();
                    return null;
                }
                return System.nanoTime() - since[0] >= Duration.ofSeconds(2).toNanos() ? state : null;
            } catch (NoSuchElementException | StaleElementReferenceException ex) {
                previous[0] = null;
                since[0] = System.nanoTime();
                return null;
            }
        });
    }

    private State observeNegative(State baseline) {
        long started = System.nanoTime();
        long[] lastLogged = { -5 };
        boolean[] earlyCaptured = { false };
        State[] previous = { null };
        lastChangeAt = started;
        return new WebDriverWait(driver, Duration.ofSeconds(OBSERVATION_SECONDS + 15)).until(browser -> {
            try {
                State state = readState();
                long elapsed = Duration.ofNanos(System.nanoTime() - started).toSeconds();
                if (!state.equals(previous[0])) {
                    previous[0] = state;
                    lastChangeAt = System.nanoTime();
                }
                if (elapsed - lastLogged[0] >= 5) {
                    note("Observation +" + elapsed + "s | value=" + state.keyword()
                            + " | category=" + state.category() + " | displayed titles=" + state.titles().size()
                            + " | same titles as library=" + state.titles().equals(baseline.titles())
                            + " | loading marker/text=" + state.loadingSignal()
                            + " | feedback=[" + state.feedback() + "] | ARIA=[" + state.ariaMessages() + "]");
                    lastLogged[0] = elapsed;
                    saveLog();
                }
                if (elapsed >= 10 && !earlyCaptured[0]) {
                    screenshot("negative-early.png", null);
                    earlyCaptured[0] = true;
                }
                return elapsed >= OBSERVATION_SECONDS ? state : null;
            } catch (NoSuchElementException | StaleElementReferenceException ex) {
                previous[0] = null;
                lastChangeAt = System.nanoTime();
                return null;
            }
        });
    }

    private State readState() {
        WebElement section = driver.findElement(SECTION);
        if (section.findElements(REGION).size() != 1) {
            throw new IllegalStateException("The expected scoped search-result region was not identified.");
        }
        WebElement wrapper = section.findElement(REGION).findElement(By.xpath(".."));
        List<String> titles = section.findElements(TITLES).stream().filter(WebElement::isDisplayed)
                .map(element -> clean(element.getText())).filter(text -> !text.isEmpty()).toList();
        String feedback = clean(wrapper.getText());
        String messages = String.join(" | ", section.findElements(By.cssSelector(
                "[role='status'],[aria-live]")).stream().filter(WebElement::isDisplayed)
                .map(element -> clean(element.getText())).filter(text -> !text.isEmpty()).toList());
        boolean busy = section.findElements(By.cssSelector("[aria-busy='true'],[role='progressbar']"))
                .stream().anyMatch(WebElement::isDisplayed);
        busy |= (feedback + " " + messages).toLowerCase(Locale.ROOT)
                .matches("(?s).*\\b(?:loading|searching|please wait)\\b.*");
        String category = "Not available";
        if (categoryAvailable) {
            String classes = driver.findElement(ALL).getDomAttribute("class");
            List<String> tokens = Arrays.asList((classes == null ? "" : classes).split("\\s+"));
            category = tokens.contains("border-black") && tokens.contains("border-b-4")
                    ? "All" : "All selection not confirmed";
        }
        return new State(driver.findElement(MAIN_INPUT).getDomProperty("value"), titles,
                feedback, category, messages, busy);
    }

    private Controls checkControls() {
        WebElement input = driver.findElement(MAIN_INPUT);
        boolean editable = input.isDisplayed() && input.isEnabled()
                && !"true".equals(input.getDomProperty("readOnly"));
        boolean focused = false;
        boolean edited = false;
        if (editable) {
            scrollTo(input);
            input.click();
            focused = input.equals(driver.switchTo().activeElement());
            String probe = NEGATIVE.substring(0, NEGATIVE.length() - 1) + "x";
            input.sendKeys(Keys.END, Keys.BACK_SPACE, "x");
            edited = probe.equals(input.getDomProperty("value"));
            if (!NEGATIVE.equals(input.getDomProperty("value"))) replaceKeyword(NEGATIVE);
            edited &= NEGATIVE.equals(driver.findElement(MAIN_INPUT).getDomProperty("value"));
        }
        WebElement button = driver.findElement(SEARCH);
        return new Controls(editable, focused, edited, button.isDisplayed() && button.isEnabled());
    }

    private boolean explicitNoResults(String text) {
        return text.toLowerCase(Locale.ROOT).matches(
                "(?s).*\\b(?:no (?:matching |search )?(?:results?|matches)|nothing found)\\b.*");
    }

    private boolean categoryCorrect(State state) {
        return !categoryAvailable || state.category().equals("All");
    }

    private WebElement firstVisible(By locator) {
        return driver.findElements(locator).stream()
                .filter(element -> element.isDisplayed() && element.isEnabled()).findFirst().orElse(null);
    }

    private String clean(String text) {
        return text == null ? "" : text.replaceAll("(?U)\\s+", " ").strip();
    }

    private void scrollTo(WebElement element) {
        driver.executeScript("arguments[0].scrollIntoView({block:'center'});", element);
    }

    private void screenshot(String name, WebElement element) {
        if (driver == null) return;
        try {
            if (element != null) scrollTo(element);
            Files.write(evidence.resolve(name), element == null
                    ? driver.getScreenshotAs(OutputType.BYTES) : element.getScreenshotAs(OutputType.BYTES));
        } catch (Exception ex) {
            evidenceIssue = true;
            note("Evidence issue for " + name + ": " + ex);
        }
    }

    private void writeText(String name, String text) {
        try {
            Files.writeString(evidence.resolve(name), text, StandardCharsets.UTF_8);
        } catch (IOException ex) {
            evidenceIssue = true;
            note("Evidence issue for " + name + ": " + ex);
        }
    }

    private void step(String text) {
        stage = text;
        note("STEP: " + text);
        saveLog();
    }

    private void note(String text) {
        log.append(text).append(System.lineSeparator());
        System.out.println(text);
    }

    private void saveLog() {
        writeText("execution.txt", log.toString());
    }
}