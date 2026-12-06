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
import java.util.Arrays;
import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.Set;
import java.util.TreeSet;

import org.openqa.selenium.By;
import org.openqa.selenium.NoSuchElementException;
import org.openqa.selenium.OutputType;
import org.openqa.selenium.StaleElementReferenceException;
import org.openqa.selenium.TimeoutException;
import org.openqa.selenium.WebElement;
import org.openqa.selenium.chrome.ChromeDriver;
import org.openqa.selenium.chrome.ChromeOptions;
import org.openqa.selenium.support.ui.ExpectedConditions;
import org.openqa.selenium.support.ui.WebDriverWait;
import org.testng.Assert;
import org.testng.SkipException;
import org.testng.annotations.Test;

public class TC10NewsArticleTest {
    private static final String NEWS = "https://www.aau.edu.et/news";
    private static final String W01 = "Addis Ababa University and Martin Luther University "
            + "Open International Workshop on Just Transitions and Climate Governance";
    private static final LocalDate W01_DATE = LocalDate.of(2026, 11, 27);
    private static final int MAX_PAGES = 40;
    private static final By CARDS = By.xpath(
            "//nav[@aria-label='pagination']/parent::div/parent::div"
            + "//div[contains(concat(' ',normalize-space(@class),' '),' cursor-pointer ')]");
    private static final By CARD_TITLE = By.xpath("(./p | ./div/p)[1]");
    private static final By CARD_DATE = By.xpath("(./p | ./div/p)[last()]");
    private static final By CURRENT = By.cssSelector(
            "nav[aria-label='pagination'] a[aria-current='page']");
    private static final By NEXT = By.cssSelector(
            "nav[aria-label='pagination'] a[aria-label='Go to next page']");
    private static final By ARTICLE_TITLE = By.cssSelector("h2.text-white");
    private static final By PARAGRAPHS = By.cssSelector(
            "div[class*='TextEditor_myTextEditor__'] > p.PlaygroundEditorTheme__paragraph");

    private record NewsCard(WebElement element, String title, String date) {}

    private ChromeDriver driver;
    private WebDriverWait wait;
    private Path evidence;
    private String sourceWindow;
    private Set<String> originalWindows = Set.of();
    private final StringBuilder record = new StringBuilder();
    private String stage = "Preparing evidence";
    private String outcome = "NOT COMPLETED";
    private int pagesInspected;

    @Test(description = "TC10: Open the exact W01 article through the News listing")
    public void tc10_newsArticleAccess() throws Exception {
        evidence = Files.createDirectories(Path.of(
                "target", "aau-evidence", "TC10-" + System.currentTimeMillis()));
        Throwable primaryFailure = null;
        note("Test case: TC10 / TS10 - News Article Access Using the Mouse");
        note("Method: Java + Selenium WebDriver + TestNG");
        note("Started (UTC): " + Instant.now());
        note("Required W01 title: " + W01);
        note("Required W01 date: 27 November 2026");
        note("Search limit: " + MAX_PAGES + " News pages");
        note("Java: " + System.getProperty("java.version"));
        note("Operating system: " + System.getProperty("os.name")
                + " " + System.getProperty("os.version"));
        note("Evidence folder: " + evidence.toAbsolutePath());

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

            step("Opening News and searching for the exact W01 title and date");
            driver.get(NEWS);
            sourceWindow = driver.getWindowHandle();
            originalWindows = new HashSet<>(driver.getWindowHandles());
            NewsCard selected = findWorkshop();
            note("Selected source title: " + selected.title());
            note("Selected source date: " + selected.date());
            note("Selected source page: " + currentPage());
            note("Source URL: " + driver.getCurrentUrl());
            Files.write(evidence.resolve("news-source.png"),
                    selected.element().getScreenshotAs(OutputType.BYTES));
            String sourceUrl = driver.getCurrentUrl();

            step("Clicking the W01 card using the mouse");
            selected = wait.until(browser -> readCards().stream()
                    .filter(card -> sameTitle(card.title()) && correctDate(card.date()))
                    .findFirst().orElse(null));
            selected.element().click();

            step("Waiting for the article destination");
            String destinationWindow = wait.until(browser -> {
                for (String handle : browser.getWindowHandles()) {
                    if (!originalWindows.contains(handle)) return handle;
                }
                return !browser.getCurrentUrl().equals(sourceUrl)
                        ? browser.getWindowHandle() : null;
            });
            driver.switchTo().window(destinationWindow);
            wait.until(browser -> !browser.getCurrentUrl().equals("about:blank"));
            note("Destination URL: " + driver.getCurrentUrl());

            WebElement heading = wait.until(browser -> {
                WebElement element = browser.findElement(ARTICLE_TITLE);
                return element.isDisplayed() && !normalize(element.getText()).isBlank()
                        ? element : null;
            });
            String actualTitle = normalize(heading.getText());
            note("Article title: " + actualTitle);
            Files.write(evidence.resolve("article-title.png"),
                    heading.getScreenshotAs(OutputType.BYTES));
            Assert.assertTrue(sameTitle(actualTitle),
                    "The opened article title does not match W01. Actual: " + actualTitle);

            step("Checking visible article-body paragraphs");
            List<WebElement> paragraphs = wait.until(browser -> {
                List<WebElement> visible = new ArrayList<>();
                for (WebElement element : browser.findElements(PARAGRAPHS)) {
                    if (element.isDisplayed() && !normalize(element.getText()).isBlank()) {
                        visible.add(element);
                    }
                }
                return visible.isEmpty() ? null : visible;
            });
            note("Visible nonempty article-body paragraphs: " + paragraphs.size());
            String firstParagraph = normalize(paragraphs.get(0).getText());
            note("First body paragraph excerpt (up to 20 words): "
                    + String.join(" ", Arrays.stream(firstParagraph.split(" "))
                    .limit(20).toList()));
            Files.write(evidence.resolve("article-page.png"),
                    driver.getScreenshotAs(OutputType.BYTES));
            Files.write(evidence.resolve("article-body.png"),
                    paragraphs.get(0).getScreenshotAs(OutputType.BYTES));
            note("Matching title: true");
            note("Visible nonempty article body: true");

            step("Returning to the News listing");
            returnToNews();
            capture("returned-to-news.png");
            note("Returned to News: true");
            outcome = "PASS";
            note("Actual result: Clicking W01 from News opened an article with the "
                    + "matching title and visible, nonempty article-body text.");
        } catch (SkipException ex) {
            primaryFailure = ex;
            note("Reason: " + ex.getMessage());
            throw ex;
        } catch (Exception | AssertionError ex) {
            primaryFailure = ex;
            outcome = ex instanceof AssertionError
                    ? "FAILED CHECK - REVIEW EVIDENCE" : "EXECUTION ERROR - INVESTIGATE";
            note("Stage: " + stage);
            note("Reason: " + ex);
            note("An automation error alone does not establish a website defect.");
            throw ex;
        } finally {
            note("TC10 status: " + outcome);
            note("Settled News pages inspected: " + pagesInspected);
            if (driver != null) {
                try {
                    note("Final browser URL: " + driver.getCurrentUrl());
                    if (!outcome.equals("PASS")) capture("final-state.png");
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
            note("Scope: Exact W01 through News; no archive, keyboard or breadcrumb test.");
            if (Files.exists(evidence.resolve("article-body.png"))) {
                note("Body check scope: visible nonempty article paragraphs; "
                        + "writing quality and factual accuracy were not assessed.");
                note("article-body.png records the first textual paragraph.");
            }
            note("Waits and the page-search limit are execution safeguards, not performance criteria.");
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

    private NewsCard findWorkshop() throws IOException {
        Set<String> seen = new HashSet<>();
        String previousSignature = null;
        for (int page = 1; page <= MAX_PAGES; page++) {
            step("Reading News page " + page + " (search limit " + MAX_PAGES + ")");
            List<NewsCard> cards;
            try {
                cards = stableCards(page, previousSignature);
            } catch (TimeoutException ex) {
                throw blocked("Page " + page + " did not produce a settled, identifiable "
                        + "listing. Search is inconclusive; check loading, pagination and selectors.");
            }
            pagesInspected++;
            String signature = signature(cards);
            note("News page " + page + " | URL: " + driver.getCurrentUrl());
            for (NewsCard card : cards) note("Item: " + card.title() + " | Date: " + card.date());
            saveRecord();
            if (page == 1) capture("news-first-page.png");
            for (NewsCard card : cards) {
                if (sameTitle(card.title())) {
                    if (correctDate(card.date())) return card;
                    note("Exact title found, but its date did not match: " + card.date());
                    Files.write(evidence.resolve("title-with-different-date.png"),
                            card.element().getScreenshotAs(OutputType.BYTES));
                }
            }
            if (!seen.add(signature)) {
                throw blocked("A previously inspected title/date set repeated. Search is inconclusive.");
            }
            List<WebElement> controls = driver.findElements(NEXT);
            if (controls.isEmpty() || !controls.get(0).isDisplayed()) {
                throw blocked("Next control could not be identified; only the logged pages were searched.");
            }
            String disabled = controls.get(0).getDomAttribute("aria-disabled");
            if ("true".equals(disabled)) {
                throw blocked("Reached the listing end (Next disabled). W01 with the required "
                        + "title and date was not found in " + pagesInspected + " inspected pages.");
            }
            if (!"false".equals(disabled)) {
                throw blocked("Next availability could not be confirmed. Search is inconclusive.");
            }
            if (page == MAX_PAGES) {
                throw blocked("Reached the " + MAX_PAGES + "-page search limit without identifying W01.");
            }
            previousSignature = signature;
            step("Clicking Next to News page " + (page + 1));
            wait.until(ExpectedConditions.elementToBeClickable(NEXT)).click();
        }
        throw blocked("W01 was not identified within the search bound.");
    }

    private List<NewsCard> stableCards(int expectedPage, String oldSignature) {
        String[] last = {null};
        long[] changedAt = {System.nanoTime()};
        return wait.until(browser -> {
            try {
                List<NewsCard> cards = readCards();
                String signature = signature(cards);
                boolean ready = !cards.isEmpty() && currentPage() == expectedPage
                        && (oldSignature == null || !signature.equals(oldSignature));
                if (!ready) {
                    last[0] = null;
                    changedAt[0] = System.nanoTime();
                    return null;
                }
                if (!signature.equals(last[0])) {
                    last[0] = signature;
                    changedAt[0] = System.nanoTime();
                    return null;
                }
                return System.nanoTime() - changedAt[0] >= Duration.ofSeconds(2).toNanos()
                        ? cards : null;
            } catch (NoSuchElementException | StaleElementReferenceException ex) {
                last[0] = null;
                changedAt[0] = System.nanoTime();
                return null;
            }
        });
    }

    private List<NewsCard> readCards() {
        List<NewsCard> cards = new ArrayList<>();
        for (WebElement element : driver.findElements(CARDS)) {
            if (element.isDisplayed()) {
                String title = normalize(element.findElement(CARD_TITLE).getText());
                String date = normalize(element.findElement(CARD_DATE).getText());
                if (title.isBlank() || date.isBlank()) return List.of();
                cards.add(new NewsCard(element, title, date));
            }
        }
        return cards;
    }

    private static String signature(List<NewsCard> cards) {
        Set<String> values = new TreeSet<>();
        for (NewsCard card : cards) values.add(card.title() + " | " + card.date());
        return values.toString();
    }

    private int currentPage() {
        for (WebElement element : driver.findElements(CURRENT)) {
            String text = normalize(element.getText());
            if (element.isDisplayed() && text.matches("[0-9]+")) return Integer.parseInt(text);
        }
        return 0;
    }

    private static boolean correctDate(String text) {
        for (String pattern : List.of("MMM d, uuuu", "d MMM uuuu", "d MMMM uuuu")) {
            try {
                return LocalDate.parse(normalize(text),
                        DateTimeFormatter.ofPattern(pattern, Locale.ENGLISH)).equals(W01_DATE);
            } catch (DateTimeParseException ignored) {
                // Try the next equivalent display format.
            }
        }
        return false;
    }

    private static String normalize(String text) {
        return text.replaceAll("(?U)\\s+", " ").trim();
    }

    private static boolean sameTitle(String text) {
        return normalize(text).equalsIgnoreCase(W01);
    }

    private SkipException blocked(String reason) {
        outcome = "BLOCKED - W01 prerequisite not established";
        note("Article delivery was not assessed. Do not record an article-access Pass or Fail.");
        return new SkipException(reason);
    }

    private void returnToNews() {
        for (String handle : new ArrayList<>(driver.getWindowHandles())) {
            if (!originalWindows.contains(handle)) {
                driver.switchTo().window(handle);
                driver.close();
            }
        }
        driver.switchTo().window(sourceWindow);
        if (!driver.getCurrentUrl().split("[?#]", 2)[0].matches("https://(www\\.)?aau\\.edu\\.et/news/?")) {
            driver.navigate().back();
        }
        wait.until(browser -> browser.getCurrentUrl().split("[?#]", 2)[0]
                .matches("https://(www\\.)?aau\\.edu\\.et/news/?") && !readCards().isEmpty());
    }

    private void capture(String filename) throws IOException {
        Files.write(evidence.resolve(filename), driver.getScreenshotAs(OutputType.BYTES));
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