import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.Duration;
import java.time.Instant;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

import org.openqa.selenium.By;
import org.openqa.selenium.Keys;
import org.openqa.selenium.OutputType;
import org.openqa.selenium.StaleElementReferenceException;
import org.openqa.selenium.WebDriver;
import org.openqa.selenium.WebElement;
import org.openqa.selenium.chrome.ChromeDriver;
import org.openqa.selenium.chrome.ChromeOptions;
import org.openqa.selenium.support.ui.ExpectedConditions;
import org.openqa.selenium.support.ui.WebDriverWait;
import org.testng.Assert;
import org.testng.SkipException;
import org.testng.annotations.Test;

/**
 * TC06 / TS06: Library Keyword Search.
 *
 * This test checks the library search described in the AAU report.
 * A stable result display is a waiting heuristic, not proof that
 * all network activity has finished.
 *
 * If no result title contains "library", manual relevance review
 * is required before assigning the report's test-case status.
 *
 * The automated browser closes after evidence is saved.
 */
public class TC06LibrarySearchTest {

    private static final By HEADER_ICON =
            By.cssSelector("img[src='/images/carbon-search.svg']");

    private static final By HEADER_INPUT =
            By.cssSelector("input[placeholder='Search here....']");

    private static final By MAIN_INPUT =
            By.cssSelector("input[placeholder='START YOUR SEARCH']");

    private static final By ALL_FILTER =
            By.xpath("//button[normalize-space(.)='All']");

    private static final By SEARCH_BUTTON =
            By.xpath("//button[.//span[normalize-space(.)='SEARCH']]");

    private static final By RESULT_TITLES =
            By.cssSelector("div.listOfResult div.announcement a.title");

    @Test(description = "TC06: Search for library and check a relevant result")
    public void tc06_libraryKeywordSearch() throws Exception {

        Path evidence = Files.createDirectories(Path.of(
                "target",
                "aau-evidence",
                "TC06-" + System.currentTimeMillis()
        ));

        StringBuilder record = new StringBuilder()
                .append("Test case: TC06 / TS06 - Library Keyword Search\n")
                .append("Method: Java + Selenium WebDriver + TestNG\n")
                .append("Started (UTC): ").append(Instant.now()).append('\n')
                .append("Keyword: library\n")
                .append("Java: ")
                .append(System.getProperty("java.version")).append('\n')
                .append("Operating system: ")
                .append(System.getProperty("os.name")).append(' ')
                .append(System.getProperty("os.version")).append('\n');

        ChromeDriver driver = null;
        String stage = "Starting Chrome";
        Throwable primaryFailure = null;

        try {
            ChromeOptions options = new ChromeOptions();
            options.addArguments("--window-size=1400,900");

            driver = new ChromeDriver(options);

            driver.manage().timeouts()
                    .pageLoadTimeout(Duration.ofSeconds(60));

            record.append("Browser: ")
                    .append(driver.getCapabilities().getBrowserName())
                    .append(' ')
                    .append(driver.getCapabilities().getBrowserVersion())
                    .append('\n');

            WebDriverWait wait =
                    new WebDriverWait(driver, Duration.ofSeconds(45));

            wait.ignoring(StaleElementReferenceException.class);

            // Open the homepage and use its header search.
            stage = "Opening the homepage and its header search";

            driver.get("https://www.aau.edu.et/");

            wait.until(
                    ExpectedConditions.elementToBeClickable(HEADER_ICON)
            ).click();

            WebElement header =
                    wait.until(d -> displayedInput(d, HEADER_INPUT));

            header.sendKeys("library", Keys.ENTER);

            // Wait for the main search page.
            stage = "Opening the main search page";

            wait.until(
                    ExpectedConditions.urlContains("/globalsearch")
            );

            wait.until(
                    ExpectedConditions.visibilityOfElementLocated(MAIN_INPUT)
            );

            // The inspected desktop page has an All filter.
            wait.until(
                    ExpectedConditions.elementToBeClickable(ALL_FILTER)
            ).click();

            record.append("Category: All selected\n");

            // Clear the main field and search again.
            stage = "Entering library and clicking SEARCH";

            WebElement input = wait.until(
                    ExpectedConditions.elementToBeClickable(MAIN_INPUT)
            );

            input.sendKeys(
                    Keys.chord(Keys.CONTROL, "a"),
                    Keys.BACK_SPACE,
                    "library"
            );

            Assert.assertEquals(
                    input.getDomProperty("value"),
                    "library",
                    "The main search field did not contain the intended keyword."
            );

            wait.until(
                    ExpectedConditions.elementToBeClickable(SEARCH_BUTTON)
            ).click();

            // Wait for a nonempty, stable list of displayed titles.
            stage = "Waiting for stable displayed results";

            List<String> titles = stableNonemptyTitles(wait);

            record.append("Displayed result count: ")
                    .append(titles.size()).append('\n')
                    .append("Result titles:\n- ")
                    .append(String.join("\n- ", titles)).append('\n');

            Assert.assertFalse(
                    titles.isEmpty(),
                    "No result titles were displayed."
            );

            // Find a positive witness of library-related content.
            stage = "Checking a library-related title";

            String matchingTitle = titles.stream()
                    .filter(title ->
                            title.toLowerCase(Locale.ROOT).contains("library"))
                    .findFirst()
                    .orElse(null);

            if (matchingTitle == null) {
                throw new SkipException(
                        "Results exist, but no title contains 'library'. "
                        + "Review relevance manually before assigning "
                        + "the report's TC06 status."
                );
            }

            record.append("Matching result title: ")
                    .append(matchingTitle).append('\n');

            stage = "Saving evidence";

            Files.write(
                    evidence.resolve("search.png"),
                    driver.getScreenshotAs(OutputType.BYTES)
            );

            record.append("Automated check: PASS\n")
                    .append("Actual result: A nonempty list contained ")
                    .append("a library-related title.\n");

        } catch (SkipException ex) {
            primaryFailure = ex;

            record.append(
                    "Automated check: SKIPPED - MANUAL RELEVANCE REVIEW NEEDED\n"
            ).append("Reason: ").append(ex.getMessage()).append('\n');

            throw ex;

        } catch (Exception | AssertionError ex) {
            primaryFailure = ex;

            record.append(
                    "Automated check: FAILED OR INTERRUPTED - INVESTIGATE\n"
            ).append("Stage: ").append(stage).append('\n')
                    .append("Reason: ").append(ex).append('\n')
                    .append(
                            "This alone does not establish a website defect.\n"
                    );

            throw ex;

        } finally {
            if (driver != null) {
                try {
                    record.append("Final page URL: ")
                            .append(driver.getCurrentUrl()).append('\n');

                    if (!Files.exists(evidence.resolve("search.png"))) {
                        Files.write(
                                evidence.resolve("search.png"),
                                driver.getScreenshotAs(OutputType.BYTES)
                        );
                    }

                } catch (Exception captureError) {
                    record.append("Evidence capture issue: ")
                            .append(captureError).append('\n');
                }

                try {
                    driver.quit();

                    record.append(
                            "Cleanup: Closed the automated browser "
                            + "after saving evidence.\n"
                    );

                } catch (Exception cleanupError) {
                    record.append("Browser cleanup issue: ")
                            .append(cleanupError).append('\n');
                }
            }

            record.append("Finished (UTC): ")
                    .append(Instant.now()).append('\n')
                    .append(
                            "Wait note: Stable displayed results "
                            + "do not prove network completion.\n"
                    )
                    .append(
                            "Scope: One keyword; result destinations "
                            + "were not opened.\n"
                    );

            try {
                Files.writeString(
                        evidence.resolve("execution.txt"),
                        record,
                        StandardCharsets.UTF_8
                );

            } catch (IOException saveError) {
                record.append("Execution record could not be saved: ")
                        .append(saveError).append('\n')
                        .append(
                                "Evidence is incomplete; "
                                + "preserve this terminal output.\n"
                        );

                if (primaryFailure != null) {
                    primaryFailure.addSuppressed(saveError);
                } else {
                    throw saveError;
                }

            } finally {
                System.out.println(record);
                System.out.println(
                        "Evidence folder: " + evidence.toAbsolutePath()
                );
            }
        }
    }

    private static WebElement displayedInput(
            WebDriver driver, By locator) {

        for (WebElement element : driver.findElements(locator)) {
            if (element.isDisplayed() && element.isEnabled()) {
                return element;
            }
        }

        return null;
    }

    private static List<String> stableNonemptyTitles(WebDriverWait wait) {

        String[] lastSignature = {""};
        long[] changedAt = {System.nanoTime()};

        return wait.until(driver -> {
            try {
                List<String> titles = new ArrayList<>();

                for (WebElement link : driver.findElements(RESULT_TITLES)) {
                    if (link.isDisplayed()) {
                        String title = link.getText().trim();

                        if (!title.isEmpty()) {
                            titles.add(title);
                        }
                    }
                }

                String signature = String.join("\n", titles);

                if (titles.isEmpty()
                        || !signature.equals(lastSignature[0])) {

                    lastSignature[0] = signature;
                    changedAt[0] = System.nanoTime();
                    return null;
                }

                boolean stableForTwoSeconds =
                        System.nanoTime() - changedAt[0]
                        >= Duration.ofSeconds(2).toNanos();

                return stableForTwoSeconds ? titles : null;

            } catch (StaleElementReferenceException ex) {
                lastSignature[0] = "";
                changedAt[0] = System.nanoTime();
                return null;
            }
        });
    }
}