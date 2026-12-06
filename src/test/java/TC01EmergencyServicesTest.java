import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.Duration;
import java.time.Instant;
import java.util.ArrayList;
import java.util.List;

import org.openqa.selenium.By;
import org.openqa.selenium.OutputType;
import org.openqa.selenium.StaleElementReferenceException;
import org.openqa.selenium.WebElement;
import org.openqa.selenium.chrome.ChromeDriver;
import org.openqa.selenium.chrome.ChromeDriverService;
import org.openqa.selenium.chrome.ChromeOptions;
import org.openqa.selenium.support.ui.ExpectedConditions;
import org.openqa.selenium.support.ui.WebDriverWait;
import org.testng.SkipException;
import org.testng.annotations.Test;

public class TC01EmergencyServicesTest {
    private static final String SECTION =
            "//h2[normalize-space(.)='Emergency Services']/parent::div/parent::div";
    private static final By FOOTER_LINK = By.xpath(
            "//h3[normalize-space(.)='Essentials']/parent::div"
            + "//a[normalize-space(.)='Emergency Services']");
    private static final By HEADING = By.xpath(
            "//h2[normalize-space(.)='Emergency Services']");
    private static final By DIRECTORY = By.xpath(SECTION);
    private static final By TABLE = By.xpath(SECTION + "//table");
    private static final By PAGINATION = By.xpath(
            SECTION + "//nav[@aria-label='pagination']");
    private static final List<String> HEADERS =
            List.of("Office", "Service", "Phone Number");

    private ChromeDriver driver;
    private ChromeDriverService service;
    private WebDriverWait wait;
    private Path evidence;
    private final StringBuilder record = new StringBuilder();
    private String stage = "Preparing evidence";
    private String outcome = "NOT COMPLETED";
    private boolean captureComplete;

    @Test(description = "TC01: Capture Emergency Services for content review")
    public void tc01_emergencyServices() throws Exception {
        evidence = Files.createDirectories(Path.of(
                "target", "aau-evidence", "TC01-" + System.currentTimeMillis()));
        Throwable primaryProblem = null;
        note("Test case: TC01 / TS01 - Emergency Services Contact Information");
        note("Method: Selenium evidence capture, followed by manual content review");
        note("Started (UTC): " + Instant.now());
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
            wait.ignoring(StaleElementReferenceException.class);
            note("Browser: " + driver.getCapabilities().getBrowserName()
                    + " " + driver.getCapabilities().getBrowserVersion());

            step("Opening the homepage and finding Essentials in the footer");
            driver.get("https://www.aau.edu.et/");
            WebElement link = wait.until(
                    ExpectedConditions.visibilityOfElementLocated(FOOTER_LINK));
            scrollTo(link);
            note("Homepage URL: " + driver.getCurrentUrl());
            note("Footer link text: " + link.getText());
            note("Footer link destination: " + link.getAttribute("href"));
            capture("homepage-footer.png");

            step("Clicking Emergency Services and waiting for the loaded directory");
            wait.until(ExpectedConditions.elementToBeClickable(FOOTER_LINK)).click();
            wait.until(ExpectedConditions.urlContains("/emergencyservices"));
            wait.until(ExpectedConditions.visibilityOfElementLocated(HEADING));
            List<List<String>> rows = settledRows();
            String selectedPage = selectedPage();
            note("Directory URL: " + driver.getCurrentUrl());
            note("Heading: " + driver.findElement(HEADING).getText());
            note("Columns: " + String.join(" | ", HEADERS));
            note("Selected page: " + selectedPage);
            note("Pages inspected: 1 (the initially displayed directory page)");
            note("Rows inspected on this page: " + rows.size());
            note("Pagination text: " + clean(driver.findElement(PAGINATION).getText()));
            note("Previous aria-disabled: " + paginationAttribute("Go to previous page"));
            note("Next aria-disabled: " + paginationAttribute("Go to next page"));
            note("No pagination control was activated.");

            step("Recording every displayed row and its screenshot");
            for (int i = 0; i < rows.size(); i++) {
                List<String> row = rows.get(i);
                note("Row " + (i + 1) + " | Office: " + row.get(0)
                        + " | Service: " + row.get(1)
                        + " | Phone Number: " + row.get(2));
                for (int column = 0; column < HEADERS.size(); column++) {
                    if (row.get(column).isBlank()) {
                        note("REVIEW FLAG: Row " + (i + 1) + " has a blank "
                                + HEADERS.get(column) + " cell; inspect its context.");
                    }
                }
                WebElement currentRow = visibleRows().get(i);
                if (!cellValues(currentRow).equals(row)) {
                    throw new IllegalStateException("Directory changed during capture.");
                }
                scrollTo(currentRow);
                saveElement(String.format("row-%02d.png", i + 1), currentRow);
            }

            WebElement section = driver.findElement(DIRECTORY);
            Files.writeString(evidence.resolve("directory-text.txt"),
                    section.getText(), StandardCharsets.UTF_8);
            saveElement("directory.png", section);
            saveElement("pagination.png", driver.findElement(PAGINATION));
            scrollTo(driver.findElement(HEADING));
            capture("directory-overview.png");
            if (!rows.equals(readRows()) || !selectedPage.equals(selectedPage())) {
                throw new IllegalStateException("Directory changed during evidence capture.");
            }
            captureComplete = true;
            outcome = "PENDING CONTENT REVIEW";
            note("Capture completed. Review the saved directory text and screenshots.");
            note("Review: Are offices/services clearly identified and contacts complete?");
            note("Review: Are any test labels unexplained in the directory context?");
            note("No phone-length rule was applied; legitimate short numbers are allowed.");
            note("Telephone ownership and connectivity were not tested; no calls were made.");
            note("Record the final content-review decision separately; retain this raw log.");
            throw new SkipException("TC01 evidence saved; manual content review is pending.");
        } catch (SkipException ex) {
            primaryProblem = ex;
            note("Runner result: Intentional skip while the content review is pending.");
            throw ex;
        } catch (Exception | AssertionError ex) {
            primaryProblem = ex;
            outcome = "EXECUTION ERROR - INVESTIGATE";
            note("Stage: " + stage);
            note("Reason: " + ex);
            note("An automation error alone does not establish a website defect.");
            throw ex;
        } finally {
            note("TC01 status: " + outcome);
            if (driver != null) {
                try {
                    note("Final browser URL: " + driver.getCurrentUrl());
                    if (!captureComplete) capture("execution-error.png");
                } catch (Exception ex) {
                    note("Final evidence issue: " + ex);
                }
            }
            try {
                if (driver != null && !captureComplete) driver.quit();
                if (service != null) service.stop();
                note(captureComplete
                        ? "Post-condition: Chrome is left on the directory for review; "
                          + "the driver service was stopped with detach enabled. "
                          + "Close the Chrome window after review."
                        : "Cleanup: Stopped the automated browser/service after the error.");
            } catch (Exception ex) {
                note("Cleanup issue: " + ex);
            }
            note("Finished (UTC): " + Instant.now());
            note("Scope: Initial directory page only; content and usability review.");
            note("Wait durations are execution safeguards, not performance requirements.");
            try {
                saveLog();
            } catch (IOException ex) {
                System.out.println("Could not save execution.txt: " + ex);
                if (primaryProblem != null) primaryProblem.addSuppressed(ex);
                else throw ex;
            }
            System.out.println("Evidence folder: " + evidence.toAbsolutePath());
        }
    }

    private List<List<String>> settledRows() {
        String[] previous = { "" };
        long[] since = { System.nanoTime() };
        return wait.until(browser -> {
            List<String> headers = driver.findElement(TABLE)
                    .findElements(By.cssSelector("thead th")).stream()
                    .map(element -> clean(element.getText())).toList();
            if (!headers.equals(HEADERS) || selectedPage().isBlank()) return null;
            List<List<String>> rows = readRows();
            if (rows.isEmpty() || rows.stream().anyMatch(row -> row.size() != 3)) {
                return null;
            }
            String signature = selectedPage() + rows.toString();
            if (!signature.equals(previous[0])) {
                previous[0] = signature;
                since[0] = System.nanoTime();
                return null;
            }
            return System.nanoTime() - since[0] >= Duration.ofSeconds(2).toNanos()
                    ? rows : null;
        });
    }

    private List<WebElement> visibleRows() {
        return driver.findElement(TABLE).findElements(By.cssSelector("tbody tr"))
                .stream().filter(WebElement::isDisplayed).toList();
    }

    private List<String> cellValues(WebElement row) {
        return row.findElements(By.cssSelector("td")).stream()
                .map(element -> clean(element.getText())).toList();
    }

    private List<List<String>> readRows() {
        List<List<String>> values = new ArrayList<>();
        for (WebElement row : visibleRows()) values.add(cellValues(row));
        return values;
    }

    private String selectedPage() {
        return clean(driver.findElement(PAGINATION)
                .findElement(By.cssSelector("a[aria-current='page']")).getText());
    }

    private String paginationAttribute(String label) {
        return driver.findElement(PAGINATION)
                .findElement(By.cssSelector("a[aria-label='" + label + "']"))
                .getDomAttribute("aria-disabled");
    }

    private void scrollTo(WebElement element) {
        driver.executeScript("arguments[0].scrollIntoView({block:'center'});", element);
    }

    private void capture(String filename) throws IOException {
        Files.write(evidence.resolve(filename), driver.getScreenshotAs(OutputType.BYTES));
    }

    private void saveElement(String filename, WebElement element) throws IOException {
        Files.write(evidence.resolve(filename), element.getScreenshotAs(OutputType.BYTES));
    }

    private String clean(String text) {
        return text == null ? "" : text.replaceAll("(?U)\\s+", " ").strip();
    }

    private void step(String text) throws IOException {
        stage = text;
        note("STEP: " + text);
        saveLog();
    }

    private void note(String text) {
        record.append(text).append(System.lineSeparator());
        System.out.println(text);
    }

    private void saveLog() throws IOException {
        Files.writeString(evidence.resolve("execution.txt"), record, StandardCharsets.UTF_8);
    }
}