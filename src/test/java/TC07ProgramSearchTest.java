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
import org.openqa.selenium.NoSuchElementException;
import org.openqa.selenium.OutputType;
import org.openqa.selenium.StaleElementReferenceException;
import org.openqa.selenium.WebDriver;
import org.openqa.selenium.WebElement;
import org.openqa.selenium.chrome.ChromeDriver;
import org.openqa.selenium.chrome.ChromeOptions;
import org.openqa.selenium.support.ui.ExpectedConditions;
import org.openqa.selenium.support.ui.WebDriverWait;
import org.testng.Assert;
import org.testng.annotations.Test;

public class TC07ProgramSearchTest {

    private static final By TYPE_BUTTON =
            By.xpath("//button[normalize-space(.)='Undergraduate']");

    private static final By SELECTED_TYPE = By.xpath(
            "//p[contains(concat(' ',normalize-space(@class),' '),' bg-blue-100 ')]"
            + "/button[normalize-space(.)='Undergraduate']");

    private static final By INPUT =
            By.cssSelector("input[placeholder='Search...']");

    private static final By SEARCH = By.xpath(
            "//form[input[@placeholder='Search...']]//button[@type='submit']");

    private static final By ROWS =
            By.xpath("//div[./div/p and ./div/div/h2]");

    private record ProgramRow(
            WebElement element,
            String name,
            String type) {
    }

    @Test(description = "TC07: Search Undergraduate programs for Amharic")
    public void tc07_undergraduateAmharicSearch() throws Exception {

        Path evidence = Files.createDirectories(Path.of(
                "target",
                "aau-evidence",
                "TC07-" + System.currentTimeMillis()));

        StringBuilder record = new StringBuilder()
                .append("Test case: TC07 / TS07 - Undergraduate Program Search\n")
                .append("Method: Java + Selenium WebDriver + TestNG\n")
                .append("Started (UTC): ")
                .append(Instant.now())
                .append('\n')
                .append("Test data: Undergraduate; Amharic\n")
                .append("Java: ")
                .append(System.getProperty("java.version"))
                .append('\n')
                .append("Operating system: ")
                .append(System.getProperty("os.name"))
                .append(' ')
                .append(System.getProperty("os.version"))
                .append('\n');

        ChromeDriver driver = null;
        Throwable primaryFailure = null;
        String stage = "Starting a fresh Chrome session";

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

            stage = "Opening Programs A to Z with no previous search";

            driver.get("https://www.aau.edu.et/A-to-Z_listing");

            WebElement input = wait.until(
                    ExpectedConditions.elementToBeClickable(INPUT));

            Assert.assertEquals(
                    input.getDomProperty("value"),
                    "",
                    "The fresh program search was not empty.");

            stage = "Selecting Undergraduate";

            wait.until(
                    ExpectedConditions.elementToBeClickable(TYPE_BUTTON))
                    .click();

            wait.until(
                    ExpectedConditions.visibilityOfElementLocated(
                            SELECTED_TYPE));

            stage = "Entering Amharic and clicking the program search icon";

            input = wait.until(
                    ExpectedConditions.elementToBeClickable(INPUT));

            input.sendKeys(
                    Keys.chord(Keys.CONTROL, "a"),
                    Keys.BACK_SPACE,
                    "Amharic");

            Assert.assertEquals(
                    input.getDomProperty("value"),
                    "Amharic");

            wait.until(
                    ExpectedConditions.elementToBeClickable(SEARCH))
                    .click();

            stage = "Waiting for stable displayed program rows";

            List<ProgramRow> rows = stableRows(wait);

            record.append("Displayed result count: ")
                    .append(rows.size())
                    .append('\n');

            for (ProgramRow row : rows) {
                record.append("Result: ")
                        .append(row.name())
                        .append(" | Type: ")
                        .append(row.type())
                        .append('\n');
            }

            stage = "Checking the selected filter, keyword, and matching program";

            boolean selected = driver.findElements(SELECTED_TYPE)
                    .stream()
                    .anyMatch(WebElement::isDisplayed);

            String keyword =
                    driver.findElement(INPUT).getDomProperty("value");

            record.append("Undergraduate selected: ")
                    .append(selected)
                    .append('\n')
                    .append("Entered keyword: ")
                    .append(keyword)
                    .append('\n');

            Assert.assertTrue(
                    selected,
                    "Undergraduate was not visibly selected.");

            Assert.assertEquals(keyword, "Amharic");

            ProgramRow match = rows.stream()
                    .filter(row ->
                            row.name()
                                    .toLowerCase(Locale.ROOT)
                                    .contains("amharic")
                            && (row.type().equalsIgnoreCase("UG")
                            || row.type()
                                    .equalsIgnoreCase("Undergraduate")))
                    .findFirst()
                    .orElse(null);

            Assert.assertNotNull(
                    match,
                    "No single program row matched Amharic AND UG/Undergraduate.");

            record.append("Matching program: ")
                    .append(match.name())
                    .append('\n')
                    .append("Matching program type: ")
                    .append(match.type())
                    .append('\n');

            stage = "Saving search and matching-program screenshots";

            Files.write(
                    evidence.resolve("search.png"),
                    driver.getScreenshotAs(OutputType.BYTES));

            Files.write(
                    evidence.resolve("matching-program.png"),
                    match.element().getScreenshotAs(OutputType.BYTES));

            record.append("Automated check: PASS\n")
                    .append("Actual result: At least one program matched Amharic ")
                    .append("and showed UG/Undergraduate in the same row.\n");

        } catch (Exception | AssertionError ex) {
            primaryFailure = ex;

            record.append("Automated check: FAILED OR INTERRUPTED - INVESTIGATE\n")
                    .append("Stage: ")
                    .append(stage)
                    .append('\n')
                    .append("Reason: ")
                    .append(ex)
                    .append('\n')
                    .append("An execution error alone does not establish a website defect.\n");

            throw ex;

        } finally {
            if (driver != null) {
                try {
                    record.append("Final page URL: ")
                            .append(driver.getCurrentUrl())
                            .append('\n');

                    if (!Files.exists(evidence.resolve("search.png"))) {
                        Files.write(
                                evidence.resolve("search.png"),
                                driver.getScreenshotAs(OutputType.BYTES));
                    }

                } catch (Exception captureError) {
                    record.append("Evidence capture issue: ")
                            .append(captureError)
                            .append('\n');
                }

                try {
                    driver.quit();

                    record.append(
                            "Cleanup: Closed the automated browser after capture.\n");

                } catch (Exception cleanupError) {
                    record.append("Browser cleanup issue: ")
                            .append(cleanupError)
                            .append('\n');
                }
            }

            record.append("Finished (UTC): ")
                    .append(Instant.now())
                    .append('\n')
                    .append("Scope: One filter-and-keyword combination; ")
                    .append("program details were not expanded.\n")
                    .append("Wait note: Two seconds of stable displayed rows ")
                    .append("is a settling heuristic, not proof of network completion.\n");

            try {
                Files.writeString(
                        evidence.resolve("execution.txt"),
                        record,
                        StandardCharsets.UTF_8);

            } catch (IOException saveError) {
                record.append("Execution record could not be saved: ")
                        .append(saveError)
                        .append('\n');

                if (primaryFailure != null) {
                    primaryFailure.addSuppressed(saveError);
                } else {
                    throw saveError;
                }

            } finally {
                System.out.println(record);

                System.out.println(
                        "Evidence folder: " + evidence.toAbsolutePath());
            }
        }
    }

    private static List<ProgramRow> readRows(WebDriver driver) {
        List<ProgramRow> rows = new ArrayList<>();

        for (WebElement element : driver.findElements(ROWS)) {
            if (element.isDisplayed()) {
                String name = element.findElement(
                        By.xpath("./div/p"))
                        .getText()
                        .trim();

                String type = element.findElement(
                        By.xpath("./div/div/h2"))
                        .getText()
                        .trim();

                if (!name.isEmpty() && !type.isEmpty()) {
                    rows.add(new ProgramRow(element, name, type));
                }
            }
        }

        return rows;
    }

    private static List<ProgramRow> stableRows(WebDriverWait wait) {
        String[] previous = {""};
        long[] changedAt = {System.nanoTime()};

        return wait.until(driver -> {
            try {
                List<ProgramRow> rows = readRows(driver);

                String signature = rows.stream()
                        .map(row -> row.name() + " | " + row.type())
                        .toList()
                        .toString();

                if (rows.isEmpty() || !signature.equals(previous[0])) {
                    previous[0] = signature;
                    changedAt[0] = System.nanoTime();
                    return null;
                }

                return System.nanoTime() - changedAt[0]
                        >= Duration.ofSeconds(2).toNanos()
                        ? rows : null;

            } catch (StaleElementReferenceException
                    | NoSuchElementException ex) {

                previous[0] = "";
                changedAt[0] = System.nanoTime();
                return null;
            }
        });
    }
}