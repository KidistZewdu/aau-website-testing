import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.Duration;
import java.time.Instant;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import java.util.concurrent.atomic.AtomicReference;

import org.openqa.selenium.By;
import org.openqa.selenium.NoSuchElementException;
import org.openqa.selenium.OutputType;
import org.openqa.selenium.StaleElementReferenceException;
import org.openqa.selenium.TimeoutException;
import org.openqa.selenium.WebDriver;
import org.openqa.selenium.WebElement;
import org.openqa.selenium.chrome.ChromeDriver;
import org.openqa.selenium.chrome.ChromeOptions;
import org.openqa.selenium.interactions.Actions;
import org.openqa.selenium.support.ui.ExpectedConditions;
import org.openqa.selenium.support.ui.WebDriverWait;
import org.testng.Assert;
import org.testng.SkipException;
import org.testng.annotations.Test;

public class TC08AnnouncementPaginationTest {
    private static final By ALL = By.xpath(
            "//button[normalize-space(.)='All Announcements']");
    private static final By NAV = By.cssSelector("nav[aria-label='pagination']");
    private static final By CURRENT = By.cssSelector(
            "nav[aria-label='pagination'] a[aria-current='page']");
    private static final By PREVIOUS = By.cssSelector(
            "nav[aria-label='pagination'] a[aria-label='Go to previous page']");
    // Scope to the main list, excluding the repeated sidebar announcements.
    private static final By TITLES = By.xpath(
            "//nav[@aria-label='pagination']/parent::div//button[.//h3]//h3");

    private ChromeDriver driver;
    private WebDriverWait wait;
    private Path evidence;
    private final StringBuilder record = new StringBuilder();
    private String stage = "Preparing evidence folder";

    @Test(description = "TC08: Navigate from announcements page 1 to page 2 by mouse")
    public void tc08_announcementPagination() throws Exception {
        evidence = Files.createDirectories(Path.of(
                "target", "aau-evidence", "TC08-" + System.currentTimeMillis()));
        Throwable primaryFailure = null;
        boolean passed = false;
        note("Test case: TC08 / TS08 - Announcement Pagination Using the Mouse");
        note("Method: Java + Selenium WebDriver + TestNG");
        note("Started (UTC): " + Instant.now());
        note("Test data: All Announcements; page 1 to page 2; mouse");
        note("Java: " + System.getProperty("java.version"));
        note("Operating system: " + System.getProperty("os.name")
                + " " + System.getProperty("os.version"));
        note("Evidence folder: " + evidence.toAbsolutePath());

        try {
            step("Starting Chrome");
            ChromeOptions options = new ChromeOptions();
            options.addArguments("--window-size=1400,900");
            driver = new ChromeDriver(options);
            driver.manage().timeouts().pageLoadTimeout(Duration.ofSeconds(60));
            wait = new WebDriverWait(driver, Duration.ofSeconds(60));
            wait.ignoring(StaleElementReferenceException.class);
            note("Browser: " + driver.getCapabilities().getBrowserName()
                    + " " + driver.getCapabilities().getBrowserVersion());

            step("Opening Announcements");
            driver.get("https://www.aau.edu.et/announcements");
            List<String> page1;
            try {
                step("Checking All Announcements and page 1 prerequisites");
                wait.until(ExpectedConditions.elementToBeClickable(ALL));
                if (!allSelected(driver)) mouseClick(ALL);
                wait.until(TC08AnnouncementPaginationTest::allSelected);
                wait.until(ExpectedConditions.elementToBeClickable(page(1)));
                if (!selectedPage(driver).equals("1")) mouseClick(page(1));
                page1 = stableTitles("1", null);
                wait.until(ExpectedConditions.elementToBeClickable(page(2)));
            } catch (TimeoutException ex) {
                throw new SkipException(
                        "TC08 prerequisites were not confirmed: All Announcements, "
                        + "a populated page 1, and a page 2 control are required.", ex);
            }

            recordPage("Page 1", page1);
            Set<String> page1Set = new HashSet<>(page1);
            step("Saving page 1 screenshots");
            capturePage("page1");

            step("Clicking numeric 2 once with the mouse");
            mouseClick(page(2));
            step("Waiting for page 2 entries to differ from page 1");
            List<String> page2 = stableTitles("2", page1Set);
            recordPage("Page 2", page2);

            Assert.assertFalse(new HashSet<>(page2).equals(page1Set),
                    "Page 2 contains the same title set as page 1.");
            Assert.assertEquals(selectedPage(driver), "2", "Page 2 is not selected.");
            Assert.assertTrue(allSelected(driver), "All Announcements is not selected.");
            Assert.assertTrue(previousAvailable(driver), "Previous is not available.");
            note("Different title sets: true");

            step("Saving page 2 screenshots");
            capturePage("page2");
            note("Automated check: PASS");
            note("Actual result: Page 2 displayed a different set of announcement "
                    + "titles, page 2 was selected, and Previous was available. "
                    + "All Announcements remained selected.");
            passed = true;
        } catch (SkipException ex) {
            primaryFailure = ex;
            note("Automated check: BLOCKED - reported as Skipped by TestNG");
            note("Stage: " + stage);
            note("Reason: " + ex);
            throw ex;
        } catch (Exception | AssertionError ex) {
            primaryFailure = ex;
            note("Automated check: FAILED OR INTERRUPTED - INVESTIGATE");
            note("Stage: " + stage);
            note("Reason: " + ex);
            note("An execution error alone does not establish a website defect.");
            throw ex;
        } finally {
            if (driver != null) {
                try {
                    note("Final page URL: " + driver.getCurrentUrl());
                    if (!passed) {
                        recordPage("Final observed state", readTitles(driver));
                        Files.write(evidence.resolve("final-state.png"),
                                driver.getScreenshotAs(OutputType.BYTES));
                    }
                } catch (Exception ex) {
                    note("Final evidence issue: " + ex);
                }
                try {
                    driver.quit();
                    note("Cleanup: Closed the automated browser after capture.");
                } catch (Exception ex) {
                    note("Browser cleanup issue: " + ex);
                }
            }
            note("Finished (UTC): " + Instant.now());
            note("Scope: One mouse transition from page 1 to page 2. "
                    + "Previous and announcement details were not opened.");
            note("Wait note: Two seconds of stable titles is a settling heuristic. "
                    + "The 60-second waits are execution safeguards, not performance criteria.");
            note("Screenshot scope: results images show the browser viewport; "
                    + "this log records all displayed main-list titles.");
            try {
                saveRecord();
            } catch (IOException ex) {
                System.out.println("Could not save execution.txt: " + ex);
                if (primaryFailure != null) primaryFailure.addSuppressed(ex);
                else throw ex;
            }
            System.out.println("Evidence folder: " + evidence.toAbsolutePath());
        }
    }

    private static By page(int number) {
        return By.xpath("//nav[@aria-label='pagination']//a[normalize-space(.)='"
                + number + "']");
    }

    private void mouseClick(By locator) {
        WebElement target = wait.until(ExpectedConditions.elementToBeClickable(locator));
        new Actions(driver).scrollToElement(target).perform();
        target = wait.until(ExpectedConditions.elementToBeClickable(locator));
        new Actions(driver).moveToElement(target).click().perform();
    }

    private static boolean allSelected(WebDriver browser) {
        for (WebElement button : browser.findElements(ALL)) {
            String classes = button.getDomAttribute("class");
            if (button.isDisplayed() && classes != null
                    && Arrays.asList(classes.split("\\s+")).contains("border-b-2")) {
                return true;
            }
        }
        return false;
    }

    private static String selectedPage(WebDriver browser) {
        List<String> selected = new ArrayList<>();
        for (WebElement element : browser.findElements(CURRENT)) {
            if (element.isDisplayed()) selected.add(element.getText().trim());
        }
        return String.join(",", selected);
    }

    private static boolean previousAvailable(WebDriver browser) {
        return browser.findElements(PREVIOUS).stream().anyMatch(element ->
                element.isDisplayed() && element.isEnabled()
                && "false".equals(element.getDomAttribute("aria-disabled")));
    }

    private static List<String> readTitles(WebDriver browser) {
        List<String> titles = new ArrayList<>();
        for (WebElement element : browser.findElements(TITLES)) {
            if (element.isDisplayed()) {
                String title = element.getText().replaceAll("(?U)\\s+", " ").trim();
                if (title.isEmpty()) return List.of();
                titles.add(title);
            }
        }
        return titles;
    }

    private List<String> stableTitles(String expectedPage, Set<String> baseline) {
        AtomicReference<List<String>> previous = new AtomicReference<>(List.of());
        long[] changedAt = {System.nanoTime()};
        return wait.until(browser -> {
            try {
                List<String> titles = readTitles(browser);
                boolean ready = !titles.isEmpty() && allSelected(browser)
                        && selectedPage(browser).equals(expectedPage)
                        && (baseline == null || (!new HashSet<>(titles).equals(baseline)
                        && previousAvailable(browser)));
                if (!ready) {
                    previous.set(List.of());
                    changedAt[0] = System.nanoTime();
                    return null;
                }
                if (!titles.equals(previous.get())) {
                    previous.set(titles);
                    changedAt[0] = System.nanoTime();
                    return null;
                }
                return System.nanoTime() - changedAt[0] >= Duration.ofSeconds(2).toNanos()
                        ? titles : null;
            } catch (StaleElementReferenceException | NoSuchElementException ex) {
                previous.set(List.of());
                changedAt[0] = System.nanoTime();
                return null;
            }
        });
    }

    private void recordPage(String label, List<String> titles) {
        note(label + " recorded (UTC): " + Instant.now());
        note(label + " URL: " + driver.getCurrentUrl());
        note(label + " selected page: " + selectedPage(driver));
        note(label + " All Announcements selected: " + allSelected(driver));
        note(label + " Previous available: " + previousAvailable(driver));
        note(label + " displayed title count: " + titles.size());
        note(label + " unique title count: " + new HashSet<>(titles).size());
        for (int i = 0; i < titles.size(); i++) {
            note(label + " title " + (i + 1) + ": " + titles.get(i));
        }
    }

    private void capturePage(String prefix) throws IOException {
        new Actions(driver).scrollToElement(driver.findElement(TITLES)).perform();
        Files.write(evidence.resolve(prefix + "-results.png"),
                driver.getScreenshotAs(OutputType.BYTES));
        WebElement navigation = driver.findElement(NAV);
        new Actions(driver).scrollToElement(navigation).perform();
        Files.write(evidence.resolve(prefix + "-pagination.png"),
                navigation.getScreenshotAs(OutputType.BYTES));
    }

    private void note(String message) {
        record.append(message).append('\n');
        System.out.println(message);
    }

    private void step(String message) throws IOException {
        stage = message;
        note("STEP: " + message);
        saveRecord();
    }

    private void saveRecord() throws IOException {
        Files.writeString(evidence.resolve("execution.txt"), record, StandardCharsets.UTF_8);
    }
}