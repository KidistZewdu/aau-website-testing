import java.io.IOException;
import java.net.URI;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.Duration;
import java.time.Instant;
import java.util.ArrayList;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Locale;
import java.util.Set;

import org.openqa.selenium.By;
import org.openqa.selenium.OutputType;
import org.openqa.selenium.PageLoadStrategy;
import org.openqa.selenium.StaleElementReferenceException;
import org.openqa.selenium.TimeoutException;
import org.openqa.selenium.WebElement;
import org.openqa.selenium.chrome.ChromeDriver;
import org.openqa.selenium.chrome.ChromeOptions;
import org.openqa.selenium.support.ui.WebDriverWait;
import org.testng.SkipException;
import org.testng.annotations.Test;

public class TC05PortalProgramsTest {
    private static final String PORTAL = "https://portal.aau.edu.et/";
    private static final int WAIT_SECONDS = 45;
    private static final By PROGRAMS = By.xpath(
            "//div[@id='navbarNav']//a[normalize-space(.)='Programs']");
    private static final By LANDING_CONTENT = By.xpath(
            "//h3[normalize-space(.)='Online Exams' or "
            + "normalize-space(.)='Apply for Admission' or "
            + "normalize-space(.)='Alumni Services'] | "
            + "//h2[normalize-space(.)='Login to your account']");

    private record Result(String status, String detail) {}
    private final List<Result> results = new ArrayList<>();
    private final StringBuilder log = new StringBuilder();
    private ChromeDriver driver;
    private Path evidence;
    private String homeWindow;
    private String selectedMenuLabel;
    private String firstRoute;
    private int programsClicks;
    private int menuOptionClicks;
    private boolean recoveryReloadUsed;
    private boolean evidenceIssue;

    @Test(description = "TC05: Capture two public Programs navigation attempts")
    public void tc05_publicPortalPrograms() throws IOException {
        evidence = Files.createDirectories(Path.of(
                "target", "aau-evidence", "TC05-" + System.currentTimeMillis()));
        note("Test case: TC05 / TS05 - Public Portal Programs Navigation");
        note("Script revision: TC05-menu-scope-fix-1");
        note("Started (UTC): " + Instant.now());
        note("Java: " + System.getProperty("java.version"));
        note("Operating system: " + System.getProperty("os.name")
                + " " + System.getProperty("os.version"));
        note("Evidence folder: " + evidence.toAbsolutePath());
        note("Method: automated navigation and evidence capture, followed by content review.");
        note("Scope: public Programs only; no credentials or application forms submitted.");
        saveLog();

        try {
            step("Starting Chrome");
            ChromeOptions options = new ChromeOptions();
            options.addArguments("--window-size=1400,1000");
            options.setPageLoadStrategy(PageLoadStrategy.EAGER);
            driver = new ChromeDriver(options);
            driver.manage().timeouts().pageLoadTimeout(Duration.ofSeconds(60));
            homeWindow = driver.getWindowHandle();
            note("Browser: " + driver.getCapabilities().getBrowserName()
                    + " " + driver.getCapabilities().getBrowserVersion());

            for (int attempt = 1; attempt <= 2; attempt++) {
                String prefix = String.format("attempt-%02d", attempt);
                step("Preparing Programs attempt " + attempt + " from the public landing page");
                if (!openLanding(prefix)) {
                    results.add(new Result("BLOCKED", "Landing page or Programs control "
                            + "could not be established. No Programs click for this attempt."));
                    break;
                }
                try {
                    results.add(runAttempt(attempt, prefix));
                } catch (Exception ex) {
                    note("Attempt " + attempt + " obstacle: " + ex);
                    capture(prefix + "-obstacle");
                    results.add(new Result("BLOCKED", "Execution obstacle: " + ex));
                }
                saveLog();
            }
        } catch (Exception ex) {
            note("Setup/access obstacle: " + ex);
            capture("execution-obstacle");
            results.add(new Result("BLOCKED", "Setup/access obstacle: " + ex));
        } finally {
            if (driver != null) {
                try {
                    driver.quit();
                    note("Cleanup: Closed the automated browser after evidence capture.");
                } catch (Exception ex) {
                    note("Browser cleanup issue: " + ex);
                }
            }
            while (results.size() < 2) {
                results.add(new Result("NOT ATTEMPTED", "Stopped after the access/setup obstacle."));
            }
            for (int i = 0; i < results.size(); i++) {
                note("Attempt " + (i + 1) + ": " + results.get(i).status()
                        + " - " + results.get(i).detail());
            }
            note("Primary Programs click commands issued: " + programsClicks);
            note("Menu-option click commands issued: " + menuOptionClicks);
            note("Blank-page recovery reload used: " + recoveryReloadUsed);
            note("A recovery reload is setup, not a Programs interaction.");
            note("A # target or unchanged URL alone is not a failure.");
            note("Wait allowances are not performance requirements.");
            note("DOM stability does not independently prove request completion.");
            note("Review both attempts for usable program information or a visible error.");
            note("Preserve this raw log; record any later review verdict separately.");
            note("Finished (UTC): " + Instant.now());
            saveLog();
        }

        boolean blocked = evidenceIssue || programsClicks != 2 || results.size() != 2
                || results.stream().anyMatch(r -> !r.status().equals("PENDING NAVIGATION REVIEW"));
        String overall = blocked ? "BLOCKED" : "PENDING NAVIGATION REVIEW";
        note("TC05 status: " + overall);
        note("Evidence folder: " + evidence.toAbsolutePath());
        saveLog();
        if (evidenceIssue && !overall.equals("BLOCKED")) {
            overall = "BLOCKED";
            note("TC05 status: BLOCKED - evidence could not be fully saved.");
            saveLog();
        }
        throw new SkipException("TC05 " + overall + ". Review execution.txt and both "
                + "attempts' screenshots. Evidence: " + evidence.toAbsolutePath());
    }

    private boolean openLanding(String prefix) {
        for (String handle : new ArrayList<>(driver.getWindowHandles())) {
            if (!handle.equals(homeWindow)) {
                driver.switchTo().window(handle);
                driver.close();
            }
        }
        driver.switchTo().window(homeWindow);
        navigate(false);
        if (waitForLanding()) return true;
        capture(prefix + "-landing-initial");

        if (bodyText().isBlank() && !recoveryReloadUsed) {
            recoveryReloadUsed = true;
            step("Landing page remains blank; using the one permitted recovery reload");
            navigate(true);
            if (waitForLanding()) return true;
            capture(prefix + "-landing-after-reload");
        }
        note("Access/locator obstacle: public landing content and one usable Programs "
                + "control could not be confirmed. Current URL: " + driver.getCurrentUrl());
        capture(prefix + "-access-blocker");
        return false;
    }

    private void navigate(boolean reload) {
        try {
            if (reload) driver.navigate().refresh();
            else driver.get(PORTAL);
        } catch (TimeoutException ex) {
            note("Navigation command timed out; inspecting the current page before judging access.");
        }
    }

    private boolean waitForLanding() {
        long start = System.nanoTime();
        long[] lastLog = {-5};
        try {
            return new WebDriverWait(driver, Duration.ofSeconds(WAIT_SECONDS))
                    .pollingEvery(Duration.ofSeconds(1)).until(browser -> {
                        try {
                            long elapsed = Duration.ofNanos(System.nanoTime() - start).toSeconds();
                            List<WebElement> controls = visible(PROGRAMS);
                            if (controls.size() == 1 && controls.get(0).isEnabled()
                                    && !visible(LANDING_CONTENT).isEmpty()) return true;
                            if (elapsed - lastLog[0] >= 5) {
                                note("Landing observation +" + elapsed + "s | Programs controls="
                                        + controls.size() + " | body characters=" + bodyText().length());
                                lastLog[0] = elapsed;
                                saveLog();
                            }
                            return false;
                        } catch (StaleElementReferenceException ex) {
                            return false;
                        }
                    });
        } catch (TimeoutException ex) {
            return false;
        }
    }

    private Result runAttempt(int attempt, String prefix) {
        WebElement control = visible(PROGRAMS).get(0);
        String beforeUrl = driver.getCurrentUrl();
        String beforeText = bodyText();
        note("Attempt " + attempt + " starting URL: " + beforeUrl);
        note("Programs href: " + control.getDomAttribute("href"));
        note("Programs target: " + control.getDomAttribute("target"));
        writeText(prefix + "-programs-control.html", control.getDomProperty("outerHTML"));
        capture(prefix + "-before-programs");

        Set<String> handles = new LinkedHashSet<>(driver.getWindowHandles());
        step("Attempt " + attempt + ": clicking Programs once");
        programsClicks++;
        click(control);
        observe(prefix + "-programs", handles, true);
        capture(prefix + "-after-programs");
        List<WebElement> menu = menuLinks();

        if (!menu.isEmpty()) {
            capture(prefix + "-menu");
            note("Visible Programs-menu choices: " + menu.stream()
                    .map(item -> clean(item.getText())).toList());
            List<WebElement> relevant = menu.stream().filter(this::publicProgramOption).toList();
            if (attempt == 1) {
                if (relevant.isEmpty()) return new Result("BLOCKED",
                        "A menu appeared, but a public program-information option was not identified.");
                selectedMenuLabel = clean(relevant.get(0).getText());
                firstRoute = "MENU";
            } else if (!"MENU".equals(firstRoute)) {
                return new Result("BLOCKED", "A menu appeared only on the second attempt; "
                        + "the same menu route could not be repeated.");
            }
            List<WebElement> matches = relevant.stream()
                    .filter(item -> clean(item.getText()).equals(selectedMenuLabel)).toList();
            if (matches.size() != 1) return new Result("BLOCKED",
                    "The same unique menu option was unavailable: " + selectedMenuLabel);
            WebElement option = matches.get(0);
            if (visible(PROGRAMS).contains(option)) throw new IllegalStateException(
                    "The Programs trigger must not be selected as its own menu option.");
            note("Selected menu option: " + selectedMenuLabel);
            note("Selected menu href: " + option.getDomAttribute("href"));
            handles = new LinkedHashSet<>(driver.getWindowHandles());
            step("Following the public program-information option: " + selectedMenuLabel);
            menuOptionClicks++;
            click(option);
            observe(prefix + "-destination", handles, false);
        } else {
            note("No visible menu links associated with Programs were identified.");
            if (attempt == 1) firstRoute = "DIRECT_OR_INLINE";
            else if ("MENU".equals(firstRoute)) return new Result("BLOCKED",
                    "The first attempt's Programs menu option was not available on the second.");
        }

        capture(prefix + "-result");
        note("Attempt " + attempt + " final URL: " + driver.getCurrentUrl());
        note("Attempt " + attempt + " URL unchanged: " + beforeUrl.equals(driver.getCurrentUrl()));
        note("Attempt " + attempt + " visible body text unchanged: " + beforeText.equals(bodyText()));
        if (authenticationDestination()) return new Result("BLOCKED",
                "A sign-in destination was encountered; no credentials were entered.");
        return new Result("PENDING NAVIGATION REVIEW",
                "Navigation evidence saved. Review program content, any error, and both attempts; "
                + "a generic Programs heading or # target is not a verdict.");
    }

    private void click(WebElement element) {
        try {
            element.click();
        } catch (TimeoutException ex) {
            note("Click command timed out; capturing its resulting page instead of assuming failure.");
        }
    }

    private void observe(String prefix, Set<String> beforeHandles, boolean stopForMenu) {
        long start = System.nanoTime();
        long[] lastLog = {-5};
        boolean[] earlySaved = {false};
        new WebDriverWait(driver, Duration.ofSeconds(WAIT_SECONDS + 10))
                .pollingEvery(Duration.ofSeconds(1)).until(browser -> {
                    List<String> added = driver.getWindowHandles().stream()
                            .filter(handle -> !beforeHandles.contains(handle)).toList();
                    if (added.size() > 1) throw new IllegalStateException(
                            "Multiple new tabs appeared; destination selection needs review.");
                    if (added.size() == 1) driver.switchTo().window(added.get(0));
                    try {
                        long elapsed = Duration.ofNanos(System.nanoTime() - start).toSeconds();
                        List<WebElement> menu = menuLinks();
                        if (elapsed - lastLog[0] >= 5) {
                            note(prefix + " +" + elapsed + "s | URL=" + driver.getCurrentUrl()
                                    + " | tabs=" + driver.getWindowHandles().size()
                                    + " | body characters=" + bodyText().length()
                                    + " | Programs-menu links=" + menu.size()
                                    + " | readyState=" + driver.executeScript("return document.readyState"));
                            lastLog[0] = elapsed;
                            saveLog();
                        }
                        if (elapsed >= 5 && !earlySaved[0]) {
                            capture(prefix + "-early");
                            earlySaved[0] = true;
                        }
                        return (stopForMenu && !menu.isEmpty()) || elapsed >= WAIT_SECONDS;
                    } catch (StaleElementReferenceException ex) {
                        return false;
                    }
                });
    }

    private List<WebElement> menuLinks() {
        List<WebElement> controls = visible(PROGRAMS);
        if (controls.size() != 1) return List.of();
        WebElement control = controls.get(0);
        Set<WebElement> menus = new LinkedHashSet<>();
        Set<WebElement> links = new LinkedHashSet<>();
        for (WebElement parent : control.findElements(By.xpath("./ancestor::li[1]"))) {
            menus.addAll(parent.findElements(By.cssSelector(".dropdown-menu, [role='menu'], ul")));
        }
        String controlled = control.getDomAttribute("aria-controls");
        if (controlled != null) {
            for (String id : controlled.trim().split("\\s+")) {
                if (id.isBlank()) continue;
                menus.addAll(driver.findElements(By.id(id)));
            }
        }
        for (WebElement menu : menus) {
            if (menu.isDisplayed()) {
                links.addAll(menu.findElements(By.cssSelector("a, button, [role='menuitem']")));
            }
        }
        return links.stream().filter(item -> !item.equals(control))
                .filter(WebElement::isDisplayed).toList();
    }

    private boolean publicProgramOption(WebElement element) {
        String text = clean(element.getText()).toLowerCase(Locale.ROOT);
        return element.isEnabled()
                && text.matches(".*\\b(programs?|programmes?|undergraduate|graduate|postgraduate|bachelor|master|phd|diploma)\\b.*")
                && !text.matches(".*\\b(apply|application|login|register|payment|enroll)\\b.*");
    }

    private boolean authenticationDestination() {
        String path = URI.create(driver.getCurrentUrl()).getPath();
        return path != null && path.toLowerCase(Locale.ROOT)
                .matches(".*/(login|logon|signin|sign-in)(/.*)?")
                && !visible(By.cssSelector("input[type='password']")).isEmpty();
    }

    private List<WebElement> visible(By locator) {
        return driver.findElements(locator).stream().filter(WebElement::isDisplayed).toList();
    }

    private String bodyText() {
        List<WebElement> bodies = driver.findElements(By.tagName("body"));
        return bodies.isEmpty() ? "" : bodies.get(0).getText();
    }

    private void capture(String name) {
        if (driver == null) return;
        try {
            Files.write(evidence.resolve(name + ".png"), driver.getScreenshotAs(OutputType.BYTES));
            writeText(name + ".txt", "Captured (UTC): " + Instant.now()
                    + "\nURL: " + driver.getCurrentUrl() + "\nPage title: " + driver.getTitle()
                    + "\nOpen tabs: " + driver.getWindowHandles().size()
                    + "\nDocument readyState: " + driver.executeScript("return document.readyState")
                    + "\nScroll Y: " + driver.executeScript("return window.scrollY")
                    + "\nVisible headings:\n" + String.join("\n", visible(By.cssSelector("h1,h2,h3"))
                            .stream().map(WebElement::getText).toList())
                    + "\n\nVisible body text:\n" + bodyText());
        } catch (Exception ex) {
            evidenceIssue = true;
            note("Evidence issue for " + name + ": " + ex);
        }
    }

    private String clean(String text) {
        return text == null ? "" : text.replaceAll("(?U)\\s+", " ").strip();
    }

    private void writeText(String name, String text) {
        try {
            Files.writeString(evidence.resolve(name), text == null ? "" : text, StandardCharsets.UTF_8);
        } catch (IOException ex) {
            evidenceIssue = true;
            note("Evidence issue for " + name + ": " + ex);
        }
    }

    private void step(String text) {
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