import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.Duration;
import java.time.Instant;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.HashSet;
import java.util.Set;

import org.openqa.selenium.By;
import org.openqa.selenium.OutputType;
import org.openqa.selenium.StaleElementReferenceException;
import org.openqa.selenium.TimeoutException;
import org.openqa.selenium.WebElement;
import org.openqa.selenium.chrome.ChromeDriver;
import org.openqa.selenium.chrome.ChromeOptions;
import org.openqa.selenium.support.ui.ExpectedConditions;
import org.openqa.selenium.support.ui.WebDriverWait;
import org.testng.SkipException;
import org.testng.annotations.Test;

public class TC09AdmissionPolicyPdfTest {
    private static final String DOCUMENTS = "https://www.aau.edu.et/documents";
    private static final String DOCUMENT_NAME = "Student Admissions Policy and Guideline.pdf";
    private static final String ENTRY_PATH =
            "//h3[normalize-space(.)='" + DOCUMENT_NAME + "']/ancestor::li[1]";
    private static final By ENTRY = By.xpath(ENTRY_PATH);
    private static final By DOWNLOAD = By.xpath(
            ENTRY_PATH + "//p[normalize-space(.)='Download']");

    private ChromeDriver driver;
    private WebDriverWait wait;
    private Path evidence;
    private String catalogueWindow;
    private Set<String> originalWindows = Set.of();
    private final StringBuilder record = new StringBuilder();
    private String stage = "Preparing evidence";
    private String outcome = "NOT COMPLETED";

    @Test(description = "TC09: Capture admission PDF access; visual review required")
    public void tc09_admissionPolicyPdfAccess() throws Exception {
        evidence = Files.createDirectories(Path.of(
                "target", "aau-evidence", "TC09-" + System.currentTimeMillis()));
        Throwable primaryFailure = null;
        note("Test case: TC09 / TS09 - Admission Policy PDF Access");
        note("Method: Hybrid - Selenium navigation and evidence, then manual cover review");
        note("Started (UTC): " + Instant.now());
        note("Selected document: " + DOCUMENT_NAME);
        note("Java: " + System.getProperty("java.version"));
        note("Operating system: " + System.getProperty("os.name")
                + " " + System.getProperty("os.version"));
        note("Evidence folder: " + evidence.toAbsolutePath());

        try {
            step("Starting Chrome");
            ChromeOptions options = new ChromeOptions();
            options.addArguments("--window-size=1400,1100");
            driver = new ChromeDriver(options);
            driver.manage().timeouts().pageLoadTimeout(Duration.ofSeconds(60));
            wait = new WebDriverWait(driver, Duration.ofSeconds(60));
            wait.ignoring(StaleElementReferenceException.class);
            note("Browser: " + driver.getCapabilities().getBrowserName()
                    + " " + driver.getCapabilities().getBrowserVersion());

            step("Opening Documents and locating the exact admission policy entry");
            driver.get(DOCUMENTS);
            catalogueWindow = driver.getWindowHandle();
            originalWindows = new HashSet<>(driver.getWindowHandles());
            WebElement entry;
            try {
                entry = wait.until(ExpectedConditions.visibilityOfElementLocated(ENTRY));
            } catch (TimeoutException ex) {
                outcome = "BLOCKED - catalogue entry was not confirmed";
                throw new SkipException(
                        "The named document could not be located. Check catalogue loading "
                        + "and its category before deciding whether there is a website defect.", ex);
            }
            note("Catalogue URL: " + driver.getCurrentUrl());
            note("Catalogue entry text: " + entry.getText().replaceAll("\\s+", " "));
            Files.write(evidence.resolve("catalogue-entry.png"),
                    entry.getScreenshotAs(OutputType.BYTES));

            step("Clicking Download for the selected document");
            String sourceUrl = driver.getCurrentUrl();
            wait.until(ExpectedConditions.elementToBeClickable(DOWNLOAD)).click();

            step("Waiting for the document tab or destination");
            String destinationWindow = wait.until(browser -> {
                for (String handle : browser.getWindowHandles()) {
                    if (!originalWindows.contains(handle)) return handle;
                }
                String currentUrl = browser.getCurrentUrl();
                return !currentUrl.equals(sourceUrl) && !currentUrl.equals("about:blank")
                        ? browser.getWindowHandle() : null;
            });
            driver.switchTo().window(destinationWindow);
            wait.until(browser -> {
                String url = browser.getCurrentUrl();
                return !url.isBlank() && !url.equals("about:blank")
                        && !url.equals("chrome://newtab/");
            });
            note("Opened in a new tab: " + !destinationWindow.equals(catalogueWindow));
            note("Destination URL: " + driver.getCurrentUrl());
            note("Browser tab title (not the cover title): " + driver.getTitle());

            step("Capturing the PDF viewer; allow up to 30 seconds for this stage");
            captureViewer();
            note("Captured destination URL: " + driver.getCurrentUrl());
            note("Displayed page count: Not read automatically; inspect pdf-viewer.png.");
            note("Cover title and readability: Visual review required.");
            note("Visible PDF/viewer error: Visual review required.");

            step("Closing the document tab and returning to Documents");
            returnToDocuments();
            Files.write(evidence.resolve("returned-to-documents.png"),
                    driver.getScreenshotAs(OutputType.BYTES));
            note("Returned to Documents: true");
            note("Returned URL: " + driver.getCurrentUrl());

            outcome = "PENDING VISUAL REVIEW";
            note("Automated navigation and evidence capture: COMPLETED");
            note("TC09 is not yet marked Pass. Review the saved PDF cover, "
                    + "its title, page count and any error.");
            throw new SkipException(
                    "TC09 evidence saved. Manual PDF cover review is required. "
                    + "Skipped here means the full result is still pending.");
        } catch (SkipException ex) {
            primaryFailure = ex;
            note("TC09 status: " + outcome);
            note("Reason: " + ex.getMessage());
            throw ex;
        } catch (Exception | AssertionError ex) {
            primaryFailure = ex;
            outcome = "EXECUTION ERROR - INVESTIGATE";
            note("TC09 status: " + outcome);
            note("Stage: " + stage);
            note("Reason: " + ex);
            note("An automation error alone does not establish a website defect.");
            if (ex instanceof InterruptedException) Thread.currentThread().interrupt();
            throw ex;
        } finally {
            if (driver != null) {
                try {
                    note("Final browser URL: " + driver.getCurrentUrl());
                    if (!outcome.equals("PENDING VISUAL REVIEW")) {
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
            note("Scope: Selected document access and cover identification only.");
            note("A URL, tab title or stable screenshot does not prove a readable PDF cover.");
            note("Capture waits are execution safeguards, not response-time requirements.");
            note("The displayed page count is an observation, not a fixed expected value.");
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

    private void captureViewer() throws IOException, InterruptedException {
        long started = System.nanoTime();
        long changedAt = started;
        byte[] previous = null;
        byte[] current = null;
        boolean settled = false;
        while (System.nanoTime() - started < Duration.ofSeconds(30).toNanos()) {
            current = driver.getScreenshotAs(OutputType.BYTES);
            if (!Arrays.equals(current, previous)) {
                changedAt = System.nanoTime();
                previous = current;
            }
            if (System.nanoTime() - started >= Duration.ofSeconds(10).toNanos()
                    && System.nanoTime() - changedAt >= Duration.ofSeconds(3).toNanos()) {
                settled = true;
                break;
            }
            Thread.sleep(1000);
        }
        if (current == null) throw new IOException("No viewer screenshot was captured.");
        Files.write(evidence.resolve("pdf-viewer.png"), current);
        note("PDF viewer screenshot captured (UTC): " + Instant.now());
        note("Screenshot remained unchanged for three seconds: " + settled);
        note("Screenshot stability is only a capture aid; manual review is still required.");
    }

    private void returnToDocuments() {
        for (String handle : new ArrayList<>(driver.getWindowHandles())) {
            if (!originalWindows.contains(handle)) {
                driver.switchTo().window(handle);
                driver.close();
            }
        }
        driver.switchTo().window(catalogueWindow);
        if (!driver.getCurrentUrl().equals(DOCUMENTS)
                && !driver.getCurrentUrl().equals(DOCUMENTS + "/")) {
            driver.navigate().back();
        }
        wait.until(ExpectedConditions.visibilityOfElementLocated(ENTRY));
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