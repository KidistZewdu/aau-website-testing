import java.net.URI;
import java.time.Duration;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.regex.Pattern;

import org.openqa.selenium.By;
import org.openqa.selenium.JavascriptExecutor;
import org.openqa.selenium.StaleElementReferenceException;
import org.openqa.selenium.TimeoutException;
import org.openqa.selenium.WebDriver;
import org.openqa.selenium.WebElement;
import org.openqa.selenium.WindowType;
import org.openqa.selenium.json.Json;
import org.openqa.selenium.support.ui.WebDriverWait;

/** TC19. Preserve the selected search category and review the article bodies for ambiguous titles. */
public class TC19SearchCategoryFilterTest extends AauPublicCases {
    private static final String CATEGORY = "Announcement";
    private static final By CARDS = By.cssSelector("div.listOfResult div.announcement a.title");
    private static final By LIST = By.cssSelector("div.listOfResult");
    private static final By ARTICLE_TEXT = By.cssSelector("[class*='TextEditor_myTextEditor__'], article");
    private static final By HEADINGS = By.cssSelector("main h1, main h2, article h1, article h2, h1, h2, h3");
    private static final Pattern LIBRARY_MENTION = Pattern.compile("(?i)\\b(?:library|libraries)\\b");

    @Override
    protected String caseId() {
        return "TC19";
    }

    @Override
    protected void checkCase() throws Exception {
        // The previous attempt established the category and its result list. Open the same search once to obtain its live links.
        searchFromHome(LIBRARY, "search-interface");
        if (!selectedCategory("All") || awaitPublicLibraryResult() == null) {
            block("The original All baseline could not be re-established");
        }
        capturePage("library-all-settled");
        writeEvidence("all-result-cards.json", new Json().toJson(cardData(cards(browser()))));
        submitSearch(LIBRARY, "announcement-filter", CATEGORY);
        List<Card> filtered = settleAnnouncements();
        if (filtered == null || !selectedCategory(CATEGORY)) {
            block("The selected Announcement result state could not be confirmed");
        }
        String selectedTab = browser().getWindowHandle();
        String viewport = (String) ((JavascriptExecutor) browser()).executeScript("return `${innerWidth}x${innerHeight}`;");
        environmentDetail("viewport", viewport);
        capturePage("announcement-filter-settled");
        writeEvidence("announcement-result-cards.json", new Json().toJson(cardData(filtered)));
        expect(true, "the Announcement category remains selected", "Announcement selected after completing library search");
        if (filtered.isEmpty()) {
            expect(true, "clear no-results feedback when the chosen category is empty", "visible no-results feedback in search results");
            completeAssessment();
            return;
        }
        boolean allAnnouncement = filtered.stream().allMatch(card -> isAnnouncementLink(card.url())
            && card.context().lines().map(String::trim)
                .anyMatch(label -> label.equalsIgnoreCase("announcemnt") || label.equalsIgnoreCase("announcement")));
        expect(allAnnouncement, "all displayed cards belong to Announcement", "recorded type labels for " + filtered.size() + " result cards");
        if (filtered.size() > 10) {
            block("The result list changed materially and the scoped review cannot assess more than ten cards");
        }

        // Preserve the results tab. Visit only actual public links whose headline does not establish relevance.
        var details = new ArrayList<Map<String, String>>();
        for (int index = 0; index < filtered.size(); index++) {
            Card card = filtered.get(index);
            if (card.title().toLowerCase(Locale.ROOT).contains(LIBRARY)) {
                details.add(Map.of("title", card.title(), "url", card.url(), "method", "library appears in result headline"));
                continue;
            }
            if (!isAnnouncementLink(card.url())) {
                details.add(Map.of("title", card.title(), "url", card.url(), "method", "public announcement detail URL unavailable"));
                continue;
            }
            inspectCard(card, selectedTab, index + 1, details);
        }
        writeEvidence("announcement-detail-index.json", new Json().toJson(details));
        requireEvidenceReview("Review the retained category and check the full text of announcement titles without an obvious library connection.");
    }

    private List<Card> settleAnnouncements() throws java.io.IOException {
        long start = System.nanoTime();
        long[] stableSince = {start};
        var prior = new ArrayList<List<Card>>();
        return new WebDriverWait(browser(), Duration.ofSeconds(15)).ignoring(StaleElementReferenceException.class).until(driver -> {
            List<Card> current = cards(driver);
            boolean empty = driver.findElements(LIST).stream().anyMatch(result -> result.isDisplayed() && noResultsMessage(result.getText()));
            if (current.isEmpty() && !empty) {
                prior.clear();
                return null;
            }
            long now = System.nanoTime();
            if (prior.isEmpty() || !prior.getFirst().equals(current)) {
                stableSince[0] = now;
                prior.clear();
                prior.add(current);
            }
            return now - start >= Duration.ofSeconds(4).toNanos() && now - stableSince[0] >= Duration.ofSeconds(2).toNanos()
                ? current : null;
        });
    }

    private List<Card> cards(WebDriver driver) {
        return driver.findElements(CARDS).stream().filter(WebElement::isDisplayed).map(link -> {
            String url = link.getDomProperty("href");
            String context = link.findElement(By.xpath("./ancestor::div[contains(concat(' ',normalize-space(@class),' '),' announcement ')][1]")).getText();
            return new Card(normalized(link.getText()), url == null ? "" : url, context);
        }).toList();
    }

    private void inspectCard(Card card, String sourceTab, int number, List<Map<String, String>> details) throws java.io.IOException {
        String label = "announcement-detail-" + number;
        browser().switchTo().newWindow(WindowType.TAB);
        step("Inspect published announcement " + card.title());
        String body = "";
        try {
            try {
                open(card.url());
                body = new WebDriverWait(browser(), Duration.ofSeconds(14)).ignoring(StaleElementReferenceException.class)
                    .until(driver -> articleBody(driver, card.title()));
            } catch (TimeoutException inconclusive) {
                step("The announcement body did not meet the visible detail criteria for " + card.title());
            }
            // Read the body for relevance, and save only lines that support the keyword check. Applicant rosters are outside this test.
            List<String> excerpts = body.lines().map(String::strip).filter(line -> LIBRARY_MENTION.matcher(line).find())
                .limit(6).toList();
            writeEvidence(label + "-article.txt", "Title: " + card.title() + "\nDestination: " + browser().getCurrentUrl()
                + "\nArticle body confirmed: " + !body.isBlank() + "\n\n" + String.join("\n", excerpts));
            captureViewport(label);
            details.add(Map.of("title", card.title(), "url", browser().getCurrentUrl(), "method",
                body.isBlank() ? "article body not confirmed" : "visible announcement body", "articleFile", label + "-article.txt"));
        } finally {
            browser().close();
            browser().switchTo().window(sourceTab);
        }
    }

    private String articleBody(WebDriver driver, String title) {
        boolean matchingHeading = driver.findElements(HEADINGS).stream().filter(WebElement::isDisplayed)
            .anyMatch(heading -> normalized(heading.getText()).equalsIgnoreCase(title));
        if (!matchingHeading) {
            return null;
        }
        return driver.findElements(ARTICLE_TEXT).stream().filter(WebElement::isDisplayed)
            .map(WebElement::getText).filter(body -> !body.isBlank() && !normalized(body).equalsIgnoreCase(title))
            .findFirst().orElse(null);
    }

    private boolean isAnnouncementLink(String url) {
        if (url.isBlank() || !isPublicAauLink(url)) {
            return false;
        }
        return "/announcements/detail".equals(URI.create(url).getPath());
    }

    private List<Map<String, String>> cardData(List<Card> results) {
        return results.stream().map(card -> Map.of("title", card.title(), "url", card.url(), "context", card.context())).toList();
    }

    record Card(String title, String url, String context) { }
}
