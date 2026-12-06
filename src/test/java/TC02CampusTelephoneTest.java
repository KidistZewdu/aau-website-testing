import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.Duration;
import java.time.Instant;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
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

public class TC02CampusTelephoneTest {
    private static final String URL = "https://www.aau.edu.et/contactus";
    private static final List<String> CAMPUSES =
            List.of("Sefereselam Campus", "Commerce Campus");
    private static final List<String> HEADERS =
            List.of("Office", "Email", "Phone Number");
    private static final int MAX_PAGES = 40;
    private static final String SECTION =
            "//h2[normalize-space(.)='Contact us']/parent::div/parent::div";
    private static final By HEADING = By.xpath("//h2[normalize-space(.)='Contact us']");
    private static final By DIRECTORY = By.xpath(SECTION);
    private static final By TABLE = By.xpath(SECTION + "//table");
    private static final By PAGINATION = By.xpath(
            SECTION + "//nav[@aria-label='pagination']");

    private record CampusEntry(int page, String phone) {}

    private ChromeDriver driver;
    private WebDriverWait wait;
    private Path evidence;
    private final StringBuilder record = new StringBuilder();
    private final Map<String, CampusEntry> captured = new LinkedHashMap<>();
    private String outcome = "NOT COMPLETED";
    private String stage = "Preparing evidence";
    private int pagesInspected;

    @Test(description = "TC02: Capture both campus telephone entries for review")
    public void tc02_campusTelephoneInformation() throws Exception {
        evidence = Files.createDirectories(Path.of(
                "target", "aau-evidence", "TC02-" + System.currentTimeMillis()));
        Throwable primaryProblem = null;
        note("Test case: TC02 / TS02 - Campus Telephone Information");
        note("Method: Selenium evidence capture, followed by content review");
        note("Started (UTC): " + Instant.now());
        note("Java: " + System.getProperty("java.version"));
        note("Operating system: " + System.getProperty("os.name")
                + " " + System.getProperty("os.version"));
        note("Evidence folder: " + evidence.toAbsolutePath());
        note("Required entries: " + String.join("; ", CAMPUSES));
        note("Search limit: " + MAX_PAGES + " directory pages");
        saveLog();

        try {
            step("Starting Chrome");
            ChromeOptions options = new ChromeOptions();
            options.addArguments("--window-size=1400,1000");
            driver = new ChromeDriver(options);
            driver.manage().timeouts().pageLoadTimeout(Duration.ofSeconds(60));
            wait = new WebDriverWait(driver, Duration.ofSeconds(60));
            wait.ignoring(StaleElementReferenceException.class);
            note("Browser: " + driver.getCapabilities().getBrowserName()
                    + " " + driver.getCapabilities().getBrowserVersion());

            step("Opening Contact us and waiting for the directory");
            driver.get(URL);
            wait.until(ExpectedConditions.visibilityOfElementLocated(HEADING));
            captureCampusEntries();

            outcome = "PENDING CONTENT REVIEW";
            note("Both named campus entries and their evidence were captured.");
            note("Review EACH campus separately: complete published telephone number "
                    + "OR a clear statement that telephone information is unavailable.");
            note("Both campus entries must meet the expectation for TC02 to pass.");
            note("A partial value without an unavailable-information explanation fails "
                    + "the content requirement after review.");
            note("Record the content-review verdict separately; keep this raw log unchanged.");
            throw new SkipException("TC02 evidence saved; content review is pending.");
        } catch (SkipException ex) {
            primaryProblem = ex;
            note("Runner result: Skipped. Reason: " + ex.getMessage());
            throw ex;
        } catch (Exception | AssertionError ex) {
            primaryProblem = ex;
            outcome = "EXECUTION ERROR - INVESTIGATE";
            note("Stage: " + stage);
            note("Reason: " + ex);
            note("An automation error alone does not establish a website defect.");
            throw ex;
        } finally {
            note("TC02 status: " + outcome);
            note("Settled directory pages inspected: " + pagesInspected);
            for (String campus : CAMPUSES) {
                CampusEntry entry = captured.get(campus);
                note(campus + ": " + (entry == null
                        ? "NOT CAPTURED - see the execution reason"
                        : "Captured on page " + entry.page()
                          + "; content verdict PENDING REVIEW"));
            }
            if (driver != null) {
                try {
                    note("Final browser URL: " + driver.getCurrentUrl());
                    if (!outcome.equals("PENDING CONTENT REVIEW")) {
                        capture("final-state.png");
                    }
                } catch (Exception ex) {
                    note("Final evidence issue: " + ex);
                }
                try {
                    driver.quit();
                    note("Cleanup: Closed the automated browser after evidence capture.");
                } catch (Exception ex) {
                    note("Browser cleanup issue: " + ex);
                }
            }
            note("Finished (UTC): " + Instant.now());
            note("Scope: Published telephone information for the two named campuses.");
            note("No calls were made. Telephone ownership and connectivity were not tested.");
            note("No automatic phone-length or phone-validity rule was applied.");
            note("Wait durations and the search limit are safeguards, not performance criteria.");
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

    private void captureCampusEntries() throws IOException {
        Set<String> seen = new HashSet<>();
        String previousSignature = null;
        for (int page = 1; page <= MAX_PAGES; page++) {
            step("Reading directory page " + page);
            List<List<String>> rows;
            try {
                rows = settledRows(page, previousSignature);
            } catch (TimeoutException ex) {
                throw blocked("Page " + page + " did not produce a settled, identifiable "
                        + "directory. Check loading, pagination and selectors.");
            }
            pagesInspected++;
            String signature = rows.toString();
            if (!seen.add(signature)) {
                throw blocked("A repeated directory page prevented a reliable search.");
            }
            note("Directory page: " + page + " | URL: " + driver.getCurrentUrl());
            note("Displayed row count: " + rows.size());
            note("Columns: " + String.join(" | ", HEADERS));
            note("Office names on this page: "
                    + rows.stream().map(row -> clean(row.get(0))).toList());
            note("Pagination: " + clean(driver.findElement(PAGINATION).getText()));
            note("Previous aria-disabled: " + navigationState("Go to previous page"));
            note("Next aria-disabled: " + navigationState("Go to next page"));

            String pageFile = String.format("contact-page-%02d", page);
            WebElement section = driver.findElement(DIRECTORY);
            Files.writeString(evidence.resolve(pageFile + ".txt"),
                    section.getText(), StandardCharsets.UTF_8);
            saveElement(pageFile + ".png", section);
            saveElement(String.format("pagination-page-%02d.png", page),
                    driver.findElement(PAGINATION));

            for (String campus : CAMPUSES) {
                List<List<String>> matches = rows.stream()
                        .filter(row -> clean(row.get(0)).equals(campus)).toList();
                if (matches.size() > 1 || (matches.size() == 1 && captured.containsKey(campus))) {
                    throw blocked("Multiple entries named " + campus
                            + " require review before selecting one.");
                }
                if (matches.isEmpty()) continue;
                WebElement rowElement = driver.findElement(TABLE).findElement(By.xpath(
                        ".//tbody/tr[td[1][normalize-space(.)='" + campus + "']]"));
                if (!cellValues(rowElement).equals(matches.get(0))) {
                    throw blocked("The " + campus + " row changed during capture.");
                }
                String phone = matches.get(0).get(2);
                note("Campus: " + campus);
                note("Source page: " + page);
                note("Phone Number (exact displayed text): [" + phone + "]");
                note("Campus content verdict: PENDING REVIEW");
                if (clean(phone).equals("+1") || phone.isBlank()) {
                    note("REVIEW FLAG: Check this value and its surrounding context "
                            + "against the completeness/unavailable-information requirement.");
                }
                scrollTo(rowElement);
                saveElement(fileStem(campus) + ".png", rowElement);
                captured.put(campus, new CampusEntry(page, phone));
            }
            if (!rows.equals(readRows()) || !currentPage().equals(String.valueOf(page))) {
                throw blocked("The directory changed while evidence was being captured.");
            }
            saveLog();
            if (captured.size() == CAMPUSES.size()) {
                scrollTo(driver.findElement(HEADING));
                capture("contact-overview.png");
                return;
            }

            String nextState = navigationState("Go to next page");
            if ("true".equals(nextState)) {
                throw blocked("Reached the listing end. Required entries not located: "
                        + missingCampuses());
            }
            if (!"false".equals(nextState)) {
                throw blocked("Next-page availability could not be determined.");
            }
            if (page == MAX_PAGES) {
                throw blocked("Search limit reached. Required entries not located: "
                        + missingCampuses());
            }
            step("Clicking Next to directory page " + (page + 1));
            WebElement next = driver.findElement(PAGINATION).findElement(By.cssSelector(
                    "a[aria-label='Go to next page']"));
            scrollTo(next);
            next.click();
            previousSignature = signature;
        }
    }

    private List<List<String>> settledRows(int expectedPage, String previousPage) {
        String[] previousPoll = { "" };
        long[] since = { System.nanoTime() };
        return wait.until(browser -> {
            List<String> headers = driver.findElement(TABLE)
                    .findElements(By.cssSelector("thead th")).stream()
                    .map(element -> clean(element.getText())).toList();
            if (!headers.equals(HEADERS)
                    || !currentPage().equals(String.valueOf(expectedPage))) return null;
            List<List<String>> rows = readRows();
            if (rows.isEmpty() || rows.stream().anyMatch(row -> row.size() != 3)) return null;
            String signature = rows.toString();
            if (signature.equals(previousPage)) return null;
            if (!signature.equals(previousPoll[0])) {
                previousPoll[0] = signature;
                since[0] = System.nanoTime();
                return null;
            }
            return System.nanoTime() - since[0] >= Duration.ofSeconds(2).toNanos()
                    ? rows : null;
        });
    }

    private List<List<String>> readRows() {
        List<List<String>> rows = new ArrayList<>();
        for (WebElement row : driver.findElement(TABLE).findElements(By.cssSelector("tbody tr"))) {
            if (row.isDisplayed()) rows.add(cellValues(row));
        }
        return rows;
    }

    private List<String> cellValues(WebElement row) {
        return row.findElements(By.cssSelector("td")).stream()
                .map(WebElement::getText).toList();
    }

    private String currentPage() {
        return clean(driver.findElement(PAGINATION)
                .findElement(By.cssSelector("a[aria-current='page']")).getText());
    }

    private String navigationState(String label) {
        return driver.findElement(PAGINATION)
                .findElement(By.cssSelector("a[aria-label='" + label + "']"))
                .getDomAttribute("aria-disabled");
    }

    private String missingCampuses() {
        return String.join("; ", CAMPUSES.stream()
                .filter(campus -> !captured.containsKey(campus)).toList());
    }

    private SkipException blocked(String reason) {
        outcome = "BLOCKED - campus information could not be fully captured";
        return new SkipException(reason);
    }

    private String fileStem(String campus) {
        return campus.equals("Sefereselam Campus") ? "sefereselam-campus" : "commerce-campus";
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