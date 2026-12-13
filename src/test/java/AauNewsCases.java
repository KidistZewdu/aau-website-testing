import java.io.IOException;
import java.net.URI;
import java.time.LocalDate;
import java.time.format.DateTimeFormatter;
import java.time.format.DateTimeParseException;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.Optional;
import java.util.Set;

import org.openqa.selenium.By;
import org.openqa.selenium.JavascriptExecutor;
import org.openqa.selenium.WebDriver;
import org.openqa.selenium.WebElement;

/** News listing, dated card samples, and linked article evidence for TC31 through TC33. */
abstract class AauNewsCases extends AauMiddleCase {
    private static final String WORKSHOP = "Addis Ababa University and Martin Luther University Open International Workshop on Just Transitions and Climate Governance";
    private static final LocalDate WORKSHOP_DATE = LocalDate.of(2026, 11, 27);
    private static final int MAX_PAGES = 6;
    private static final List<String> DATE_FORMATS = List.of("MMM d, uuuu", "MMMM d, uuuu", "d MMM uuuu", "d MMMM uuuu", "uuuu-MM-dd");
    // We find visible cards and keep each displayed title with its published date.
    private static final By CARD = By.xpath("//div[contains(concat(' ',normalize-space(@class),' '),' cursor-pointer ')]"
        + "[./p or ./div/p] | //article[.//time]");
    private static final By TEXT_PARTS = By.xpath("./p | ./div/p | .//time | .//h2 | .//h3");
    private static final By ARTICLE_HERO = By.cssSelector("h2.text-white");
    private static final By ARTICLE_HEADING = By.cssSelector("article h1, main h1");
    private static final By ARTICLE_TEXT = By.cssSelector("article p, div[class*='TextEditor_myTextEditor__'] p.PlaygroundEditorTheme__paragraph");

    protected final NewsCard findNews(boolean workshopRequired) throws IOException {
        open(MAIN_SITE + "/news");
        Set<List<String>> pages = new HashSet<>();
        List<NewsCard> cards = waitFor(driver -> {
            List<NewsCard> visible = newsCards(driver);
            return visible.isEmpty() ? null : visible;
        });
        capturePage("news-listing-start");
        for (int visited = 1; visited <= MAX_PAGES; visited++) {
            List<String> names = cards.stream().map(NewsCard::description).toList();
            if (!pages.add(names)) {
                block("The listing repeated an already-inspected title/date set");
            }
            String page = currentPage(browser());
            step("Inspected News listing page " + (page.isBlank() ? "label unavailable" : page));
            writeEvidence("news-page-inspected-" + visited + ".txt", "URL: " + browser().getCurrentUrl()
                + "\nCurrent pagination label: " + page + "\n" + String.join("\n", names));
            Optional<NewsCard> sample = cards.stream().filter(c -> workshopRequired
                ? c.title().equals(WORKSHOP) && c.date().equals(WORKSHOP_DATE)
                : !c.title().equals(WORKSHOP)).findFirst();
            if (sample.isPresent()) {
                capturePage("news-selected-source");
                return sample.get();
            }
            Optional<WebElement> next = first(browser(), NEXT_PAGE).filter(AauMiddleCase::available);
            if (visited == MAX_PAGES || next.isEmpty()) {
                break;
            }
            step("Click News Next once to continue searching for the documented sample");
            next.get().click();
            cards = waitFor(driver -> {
                List<NewsCard> current = newsCards(driver);
                List<String> newNames = current.stream().map(NewsCard::description).toList();
                return current.isEmpty() || names.equals(newNames) ? null : current;
            });
        }
        block("Required " + (workshopRequired ? "workshop title/date" : "non-workshop article")
            + " was not identified in " + pages.size() + " inspected News page(s)");
        throw new IllegalStateException("The preceding Blocked verdict should end the case");
    }

    protected final Article openArticle(NewsCard sample) throws IOException {
        WebDriver driver = browser();
        String listing = driver.getCurrentUrl();
        String sourceTab = driver.getWindowHandle();
        Set<String> existingTabs = driver.getWindowHandles();
        step("Open the selected News card with the mouse: " + sample.description());
        sample.element().click();
        waitFor(session -> {
            session.getWindowHandles().stream().filter(h -> !existingTabs.contains(h)).findFirst()
                .ifPresent(handle -> session.switchTo().window(handle));
            String destination = session.getCurrentUrl();
            return !listing.equals(destination) && !destination.startsWith("about:") ? destination : null;
        });
        // Read the heading after actual article paragraphs render. A transitioning route can briefly render a 404 heading.
        List<String> paragraphs = waitFor(session -> {
            List<String> visible = displayed(session, ARTICLE_TEXT).stream().map(WebElement::getText)
                .map(AauMiddleCase::text).filter(t -> !t.isBlank()).toList();
            return visible.isEmpty() ? null : visible;
        });
        WebElement heading = waitFor(session -> first(session, ARTICLE_HERO)
            .or(() -> first(session, ARTICLE_HEADING)).orElse(null));
        String title = text(heading.getText());
        // We record the chosen card, listing link, destination and readable text together.
        writeEvidence("news-article-content.txt", "Selected: " + sample.description() + "\nListing URL: " + listing
            + "\nDestination URL: " + driver.getCurrentUrl() + "\nTitle: " + title + "\n\n"
            + String.join("\n\n", paragraphs));
        capturePage("news-article-destination");
        Optional<WebElement> firstParagraph = first(driver, ARTICLE_TEXT);
        if (firstParagraph.isPresent()) {
            ((JavascriptExecutor) driver).executeScript("arguments[0].scrollIntoView({block: 'center'});", firstParagraph.get());
            capturePage("news-article-body");
        }
        return new Article(listing, sourceTab, driver.getWindowHandle(), title, paragraphs);
    }

    protected final void assessArticle(NewsCard sample, Article article) throws IOException {
        expect(sample.title().equals(article.title()), "matching title '" + sample.title() + "'", article.title());
        expect(!article.paragraphs().isEmpty(), "visible article body text", article.paragraphs().size() + " paragraph(s)");
        requireEvidenceReview("Inspect the article screenshot and captured paragraphs to confirm the visible body text is readable.");
    }

    protected final void returnToNews(Article article) throws IOException {
        WebDriver driver = browser();
        if (article.destinationTab().equals(article.sourceTab())) {
            step("Use browser Back in the original tab");
            driver.navigate().back();
        } else {
            step("Return to the News source tab and close the extra article tab");
            driver.close();
            driver.switchTo().window(article.sourceTab());
        }
        List<NewsCard> resumed = waitFor(session -> {
            List<NewsCard> visible = newsCards(session);
            return visible.isEmpty() ? null : visible;
        });
        capturePage("news-listing-returned");
        URI original = URI.create(article.listing());
        URI restored = URI.create(driver.getCurrentUrl());
        expect(original.getHost().equals(restored.getHost()) && original.getPath().equals(restored.getPath()),
            "returned to the News listing " + article.listing(), driver.getCurrentUrl());
        expect(resumed.stream().anyMatch(card -> available(card.element())), "usable, enabled news card after return",
            resumed.size() + " dated article card(s) visible");
    }

    private List<NewsCard> newsCards(WebDriver driver) {
        List<NewsCard> cards = new ArrayList<>();
        for (WebElement card : displayed(driver, CARD)) {
            List<String> labels = displayed(card, TEXT_PARTS).stream().map(WebElement::getText)
                .map(AauMiddleCase::text).filter(s -> !s.isBlank()).toList();
            Optional<LocalDate> date = labels.stream().map(this::parseDate).flatMap(Optional::stream).findFirst();
            Optional<String> title = labels.stream().filter(label -> parseDate(label).isEmpty()).findFirst();
            if (title.isPresent() && date.isPresent()) {
                cards.add(new NewsCard(card, title.get(), date.get()));
            }
        }
        return cards;
    }

    private Optional<LocalDate> parseDate(String label) {
        for (String format : DATE_FORMATS) {
            try {
                return Optional.of(LocalDate.parse(label, DateTimeFormatter.ofPattern(format, Locale.ENGLISH)));
            } catch (DateTimeParseException ignored) {
                // Try another displayed English date format before excluding this label.
            }
        }
        return Optional.empty();
    }

    protected record NewsCard(WebElement element, String title, LocalDate date) {
        String description() { return title + " | " + date; }
    }

    protected record Article(String listing, String sourceTab, String destinationTab, String title,
            List<String> paragraphs) { }
}
