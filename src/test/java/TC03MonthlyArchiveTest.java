import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.Duration;
import java.time.Instant;
import java.time.LocalDate;
import java.time.format.DateTimeFormatter;
import java.time.format.DateTimeParseException;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;

import org.openqa.selenium.By;
import org.openqa.selenium.NoSuchElementException;
import org.openqa.selenium.OutputType;
import org.openqa.selenium.StaleElementReferenceException;
import org.openqa.selenium.TimeoutException;
import org.openqa.selenium.WebElement;
import org.openqa.selenium.chrome.ChromeDriver;
import org.openqa.selenium.chrome.ChromeOptions;
import org.openqa.selenium.support.ui.ExpectedConditions;
import org.openqa.selenium.support.ui.Select;
import org.openqa.selenium.support.ui.WebDriverWait;
import org.testng.Assert;
import org.testng.SkipException;
import org.testng.annotations.Test;

public class TC03MonthlyArchiveTest {
    private static final String ARCHIVES = "https://www.aau.edu.et/archives";
    private static final By MONTH = By.cssSelector("select#month");
    private static final By YEAR = By.cssSelector("select#year");
    private static final By GET_ARCHIVE = By.xpath(
            "//button[normalize-space(.)='Get Archive']");
    private static final By ARCHIVE_HEADING = By.xpath(
            "//h2[normalize-space(.)='Monthly Archives']");
    private static final By LINKS = By.cssSelector("div.announcement a.title");
    private static final By BODY = By.cssSelector("div[class*='TextEditor_myTextEditor__']");
    private static final List<Sample> SAMPLES = List.of(
            new Sample("W01", "Addis Ababa University and Martin Luther University "
                    + "Open International Workshop on Just Transitions and Climate Governance",
                    LocalDate.of(2026, 11, 27), By.cssSelector("h2.text-white")),
            new Sample("A01", "External Vaccancy Announcement",
                    LocalDate.of(2026, 11, 20), By.cssSelector("main h2.text-3xl")));

    private record Sample(String id, String title, LocalDate date, By heading) {}
    private record Source(WebElement link, String title, String date, String href) {}
    private record Result(String status, String reason) {}
    private record Observation(String status, String reason, String url,
                               String title, String body) {}

    private ChromeDriver driver;
    private WebDriverWait wait;
    private Path evidence;
    private String archiveWindow;
    private final StringBuilder log = new StringBuilder();
    private final Map<String, Result> results = new LinkedHashMap<>();
    private boolean evidenceIssue;
    private boolean returnedToArchives;

    @Test(description = "TC03: Check both November 2026 archive destinations")
    public void tc03_monthlyArchiveDestinations() throws IOException {
        evidence = Files.createDirectories(Path.of(
                "target", "aau-evidence", "TC03-" + System.currentTimeMillis()));
        boolean prerequisitesConfirmed = false;
        note("Test case: TC03 / TS03 - Monthly Archive Destinations");
        note("Method: Java + Selenium WebDriver + TestNG");
        note("Started (UTC): " + Instant.now());
        note("Java: " + System.getProperty("java.version"));
        note("Operating system: " + System.getProperty("os.name")
                + " " + System.getProperty("os.version"));
        note("Evidence folder: " + evidence.toAbsolutePath());
        note("Required filter: November 2026");
        for (Sample sample : SAMPLES) {
            note(sample.id() + " required title: " + sample.title());
            note(sample.id() + " required date: " + sample.date());
        }
        saveLog();

        try {
            note("STEP: Starting Chrome");
            ChromeOptions options = new ChromeOptions();
            options.addArguments("--window-size=1400,1000");
            driver = new ChromeDriver(options);
            driver.manage().timeouts().pageLoadTimeout(Duration.ofSeconds(60));
            wait = new WebDriverWait(driver, Duration.ofSeconds(60));
            archiveWindow = driver.getWindowHandle();
            note("Browser: " + driver.getCapabilities().getBrowserName()
                    + " " + driver.getCapabilities().getBrowserVersion());

            List<Source> sources = openArchive(SAMPLES);
            prerequisitesConfirmed = true;
            note("Both exact title/date prerequisites were established before testing destinations.");
            scrollTo(driver.findElement(ARCHIVE_HEADING));
            screenshot("archive-filters.png", null);
            StringBuilder sourceText = new StringBuilder("November 2026 archive\n");
            for (Sample sample : SAMPLES) {
                Source source = uniqueSource(sources, sample);
                sourceText.append(sample.id()).append(" | ").append(source.title())
                        .append(" | ").append(source.date()).append(" | ")
                        .append(source.href()).append('\n');
                screenshot(sample.id() + "-source.png",
                        source.link().findElement(By.xpath("../..")));
            }
            writeText("source-results.txt", sourceText.toString());
            saveLog();

            for (int index = 0; index < SAMPLES.size(); index++) {
                Sample sample = SAMPLES.get(index);
                results.put(sample.id(), testDestination(sample, index > 0));
                saveLog();
            }
        } catch (Exception ex) {
            note("Execution obstacle: " + ex);
            note("An execution obstacle alone does not establish a website defect.");
            screenshot("execution-obstacle.png", null);
        } finally {
            for (Sample sample : SAMPLES) {
                results.putIfAbsent(sample.id(), new Result("BLOCKED",
                        "Destination not assessed; see the prerequisite/execution notes."));
            }
            if (driver != null) {
                if (prerequisitesConfirmed) {
                    try {
                        note("STEP: Returning to Monthly Archives after both attempts");
                        openArchive(List.of());
                        returnedToArchives = true;
                        scrollTo(driver.findElement(ARCHIVE_HEADING));
                        screenshot("returned-to-archives.png", null);
                    } catch (Exception ex) {
                        note("Return-to-archive obstacle: " + ex);
                        screenshot("return-obstacle.png", null);
                    }
                }
                try {
                    driver.quit();
                    note("Cleanup: Closed the automated browser after evidence capture.");
                } catch (Exception ex) {
                    note("Browser cleanup issue: " + ex);
                }
            }
            for (Sample sample : SAMPLES) {
                Result result = results.get(sample.id());
                note(sample.id() + " result: " + result.status() + " - " + result.reason());
            }
            note("Both source prerequisites confirmed: " + prerequisitesConfirmed);
            note("Returned to November 2026 Archives: " + returnedToArchives);
            note("Required route: Click each source record through Monthly Archives.");
            note("A visible 404 screen is an observed page error, not a measured HTTP status.");
            note("Body check: visible, nonempty article paragraphs; factual accuracy and "
                    + "attachment contents are outside this case.");
            note("Wait durations are loading safeguards, not performance requirements.");
            note("Finished (UTC): " + Instant.now());
            saveLog();
        }

        boolean failed = results.values().stream().anyMatch(r -> r.status().equals("FAIL"));
        boolean allPassed = results.values().stream().allMatch(r -> r.status().equals("PASS"));
        String overall = failed ? "FAIL"
                : allPassed && returnedToArchives && !evidenceIssue ? "PASS" : "BLOCKED";
        note("TC03 overall result: " + overall);
        note("Evidence folder: " + evidence.toAbsolutePath());
        saveLog();
        if (overall.equals("PASS") && evidenceIssue) {
            overall = "BLOCKED";
            note("TC03 overall result: BLOCKED - final evidence could not be fully saved.");
            saveLog();
        }
        if (failed) {
            Assert.fail("TC03: At least one archive destination failed. See execution.txt "
                    + "for both separate outcomes: " + evidence.toAbsolutePath());
        }
        if (!overall.equals("PASS") || evidenceIssue) {
            throw new SkipException("TC03 assessment/evidence is incomplete. See execution.txt: "
                    + evidence.toAbsolutePath());
        }
    }

    private List<Source> openArchive(List<Sample> required) {
        note("STEP: Opening Archives, selecting November 2026 and clicking Get Archive");
        for (String handle : new ArrayList<>(driver.getWindowHandles())) {
            if (!handle.equals(archiveWindow)) {
                driver.switchTo().window(handle);
                driver.close();
            }
        }
        driver.switchTo().window(archiveWindow);
        driver.get(ARCHIVES);
        wait.until(ExpectedConditions.visibilityOfElementLocated(ARCHIVE_HEADING));
        new Select(wait.until(ExpectedConditions.elementToBeClickable(MONTH)))
                .selectByVisibleText("November");
        new Select(wait.until(ExpectedConditions.elementToBeClickable(YEAR)))
                .selectByVisibleText("2026");
        wait.until(ExpectedConditions.elementToBeClickable(GET_ARCHIVE)).click();
        String[] previous = { "" };
        long[] stableSince = { System.nanoTime() };
        try {
            List<Source> sources = wait.until(browser -> {
                try {
                    List<Source> current = readSources();
                    boolean ready = clean(new Select(driver.findElement(MONTH))
                            .getFirstSelectedOption().getText()).equals("November")
                            && clean(new Select(driver.findElement(YEAR))
                            .getFirstSelectedOption().getText()).equals("2026")
                            && required.stream().allMatch(sample -> matches(current, sample).size() == 1);
                    String signature = current.stream().map(source -> source.title()
                            + " | " + source.date() + " | " + source.href()).toList().toString();
                    if (!ready || !signature.equals(previous[0])) {
                        previous[0] = ready ? signature : "";
                        stableSince[0] = System.nanoTime();
                        return null;
                    }
                    return System.nanoTime() - stableSince[0] >= Duration.ofSeconds(2).toNanos()
                            ? current : null;
                } catch (NoSuchElementException | StaleElementReferenceException ex) {
                    previous[0] = "";
                    stableSince[0] = System.nanoTime();
                    return null;
                }
            });
            note("Archive filter confirmed: November 2026; displayed records: " + sources.size());
            return sources;
        } catch (TimeoutException ex) {
            note("Archive filters/results could not be established within the loading allowance.");
            note("Required title/date pairs for this step: "
                    + required.stream().map(Sample::id).toList());
            try {
                for (Source source : readSources()) {
                    note("Observed source: " + source.title() + " | " + source.date());
                }
            } catch (Exception readError) {
                note("Source inspection obstacle: " + readError);
            }
            throw ex;
        }
    }

    private Result testDestination(Sample sample, boolean reloadArchive) {
        Result result;
        Observation observed = null;
        try {
            if (reloadArchive) openArchive(List.of(sample));
            Source source = uniqueSource(readSources(), sample);
            note("STEP: Clicking " + sample.id() + " through Monthly Archives");
            note(sample.id() + " source title: " + source.title());
            note(sample.id() + " source date: " + source.date());
            note(sample.id() + " source href: " + source.href());
            screenshot(sample.id() + "-source.png",
                    source.link().findElement(By.xpath("../..")));
            String sourceUrl = driver.getCurrentUrl();
            Set<String> before = new HashSet<>(driver.getWindowHandles());
            scrollTo(source.link());
            try {
                source.link().click();
            } catch (TimeoutException ex) {
                note(sample.id() + " click/navigation timed out; checking the resulting visible page.");
            }
            String destinationWindow = wait.until(browser -> {
                List<String> added = browser.getWindowHandles().stream()
                        .filter(handle -> !before.contains(handle)).toList();
                if (added.size() > 1) throw new IllegalStateException("Multiple new windows require review.");
                if (added.size() == 1) return added.get(0);
                return !browser.getCurrentUrl().equals(sourceUrl) ? browser.getWindowHandle() : null;
            });
            driver.switchTo().window(destinationWindow);
            Observation[] previous = { null };
            long[] stableSince = { System.nanoTime() };
            observed = wait.until(browser -> {
                try {
                    Observation current = readDestination(sample);
                    if (current == null || !current.equals(previous[0])) {
                        previous[0] = current;
                        stableSince[0] = System.nanoTime();
                        return null;
                    }
                    return System.nanoTime() - stableSince[0] >= Duration.ofSeconds(2).toNanos()
                            ? current : null;
                } catch (NoSuchElementException | StaleElementReferenceException ex) {
                    previous[0] = null;
                    stableSince[0] = System.nanoTime();
                    return null;
                }
            });
            note(sample.id() + " destination URL: " + observed.url());
            note(sample.id() + " displayed primary title/error: " + observed.title());
            note(sample.id() + " body/error excerpt (up to 20 words): " + observed.body());
            result = new Result(observed.status(), observed.reason());
        } catch (Exception ex) {
            result = new Result("BLOCKED", "Reliable destination assessment was prevented: " + ex);
            note(sample.id() + ": A timeout or missing selector alone is not proof of a website defect.");
            try {
                note(sample.id() + " current URL: " + driver.getCurrentUrl());
            } catch (Exception ignored) { }
        }
        note(sample.id() + " result: " + result.status() + " - " + result.reason());
        try {
            if (observed != null) {
                By titleLocator = observed.title().equals("404 - Page Not Found")
                        ? By.xpath("//h1[normalize-space(.)='404']") : sample.heading();
                scrollTo(driver.findElement(titleLocator));
            }
        } catch (Exception ex) {
            evidenceIssue = true;
            note(sample.id() + " screenshot framing issue: " + ex);
        }
        screenshot(sample.id() + "-destination.png", null);
        if (observed != null && !observed.title().equals("404 - Page Not Found")) {
            try {
                screenshot(sample.id() + "-body.png", driver.findElement(BODY));
            } catch (Exception ex) {
                evidenceIssue = true;
                note(sample.id() + " body evidence issue: " + ex);
            }
        }
        return result;
    }

    private Observation readDestination(Sample sample) {
        String url = driver.getCurrentUrl();
        if (url.equals("about:blank") || url.split("[?#]", 2)[0].matches(
                "https://(www\\.)?aau\\.edu\\.et/archives/?")) return null;
        if (visible(By.xpath("//h1[normalize-space(.)='404']")).size() == 1
                && visible(By.xpath("//h2[normalize-space(.)='Page Not Found']")).size() == 1
                && visible(By.xpath("//p[normalize-space(.)="
                + "'Oops! The page you are looking for does not exist.']")).size() == 1) {
            return new Observation("FAIL", "The archive link opened a visible 404 / Page Not Found screen.",
                    url, "404 - Page Not Found", "Oops! The page you are looking for does not exist.");
        }
        List<WebElement> headings = visible(sample.heading());
        List<WebElement> bodies = visible(BODY);
        if (headings.size() != 1 || bodies.size() != 1) return null;
        String title = clean(headings.get(0).getText());
        List<String> paragraphs = bodies.get(0).findElements(By.cssSelector(
                "p.PlaygroundEditorTheme__paragraph")).stream().filter(WebElement::isDisplayed)
                .map(element -> clean(element.getText())).filter(text -> !text.isEmpty()).toList();
        if (title.isEmpty() || paragraphs.isEmpty()) return null;
        String excerpt = String.join(" ", List.of(String.join(" ", paragraphs).split(" "))
                .stream().limit(20).toList());
        boolean matching = title.equalsIgnoreCase(sample.title());
        return new Observation(matching ? "PASS" : "FAIL",
                matching ? "Matching primary title and visible, nonempty article-body paragraphs."
                        : "A loaded detail page has a primary title different from the selected record.",
                url, title, excerpt);
    }

    private List<Source> readSources() {
        List<Source> sources = new ArrayList<>();
        for (WebElement link : visible(LINKS)) {
            sources.add(new Source(link, clean(link.getText()),
                    clean(link.findElement(By.xpath("../div/div[2]")).getText()),
                    link.getDomProperty("href")));
        }
        return sources;
    }

    private List<Source> matches(List<Source> sources, Sample sample) {
        return sources.stream().filter(source -> source.title().equals(sample.title())
                && correctDate(source.date(), sample.date())).toList();
    }

    private Source uniqueSource(List<Source> sources, Sample sample) {
        List<Source> matching = matches(sources, sample);
        if (matching.size() != 1) throw new IllegalStateException(
                sample.id() + " requires exactly one matching title/date record; found " + matching.size());
        return matching.get(0);
    }

    private boolean correctDate(String text, LocalDate expected) {
        for (String format : List.of("MMM d, uuuu", "d MMM uuuu", "d MMMM uuuu")) {
            try {
                return LocalDate.parse(text, DateTimeFormatter.ofPattern(format, Locale.ENGLISH))
                        .equals(expected);
            } catch (DateTimeParseException ignored) { }
        }
        return false;
    }

    private List<WebElement> visible(By locator) {
        return driver.findElements(locator).stream().filter(WebElement::isDisplayed).toList();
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

    private void note(String text) {
        log.append(text).append(System.lineSeparator());
        System.out.println(text);
    }

    private void saveLog() {
        writeText("execution.txt", log.toString());
    }
}