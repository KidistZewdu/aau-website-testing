import java.io.IOException;
import java.util.List;
import java.util.Optional;

import org.openqa.selenium.By;
import org.openqa.selenium.WebDriver;
import org.openqa.selenium.WebElement;
import org.openqa.selenium.support.ui.Select;

/** Listing state, accessible pagination controls, and evidence for TC24 through TC27. */
abstract class AauAnnouncementCases extends AauMiddleCase {
    // We read the visible category and accessible pagination labels from the listing.
    private static final String ALL_LABEL = "All Announcements";
    private static final By ALL = By.xpath("//button[normalize-space(.)='" + ALL_LABEL + "']");
    private static final By CATEGORY_SELECT = By.xpath("//select[./option[normalize-space(.)='" + ALL_LABEL + "']]");
    private static final By TITLE = By.xpath("//h3[not(ancestor::footer or ancestor::header or ancestor::nav)]");
    private static final By LAST_PAGE = By.cssSelector(PAGINATION + " [aria-label='Go to last page']");
    private static final By NUMBERED_PAGE = By.cssSelector(PAGINATION + " a, " + PAGINATION + " button");
    private static final int LAST_PAGE_CLICK_LIMIT = 5;

    protected record AnnouncementPage(String number, List<String> titles, boolean allSelected,
            boolean previousAvailable, Optional<Boolean> nextAvailable) { }

    protected final AnnouncementPage firstAnnouncementPage() throws IOException {
        open(MAIN_SITE + "/announcements");
        WebElement category = waitFor(driver -> first(driver, CATEGORY_SELECT).or(() -> first(driver, ALL)).orElse(null));
        if ("select".equals(category.getTagName())) {
            Select select = new Select(category);
            if (!ALL_LABEL.equals(text(select.getFirstSelectedOption().getText()))) {
                step("Select All Announcements in the visible category dropdown");
                select.selectByVisibleText(ALL_LABEL);
            }
        } else if (!isSelected(category)) {
            step("Select All Announcements using the visible category button");
            category.click();
        }
        AnnouncementPage first = waitFor(driver -> {
            AnnouncementPage candidate = readPage(driver);
            return "1".equals(candidate.number()) && !candidate.titles().isEmpty() && candidate.allSelected()
                ? candidate : null;
        });
        saveAnnouncements("announcement-page-1", first);
        return first;
    }

    protected final AnnouncementPage numberTwo(AnnouncementPage before) throws IOException {
        By pageTwo = By.xpath("//nav[@aria-label='pagination']//*[self::a or self::button][normalize-space(.)='2']");
        return navigatePage(before, pageTwo, "number 2");
    }

    protected final AnnouncementPage next(AnnouncementPage before) throws IOException {
        return navigatePage(before, NEXT_PAGE, "Next");
    }

    protected final AnnouncementPage previous(AnnouncementPage before) throws IOException {
        return navigatePage(before, PREVIOUS_PAGE, "Previous");
    }

    protected final AnnouncementPage last(AnnouncementPage page) throws IOException {
        Optional<WebElement> last = first(browser(), LAST_PAGE);
        if (last.filter(AauMiddleCase::available).isPresent()) {
            return navigatePage(page, LAST_PAGE, "Last");
        }
        Optional<Integer> highest = displayed(browser(), NUMBERED_PAGE).stream().map(WebElement::getText)
            .map(AauMiddleCase::text).filter(n -> n.matches("[0-9]{1,5}")).map(Integer::parseInt)
            .max(Integer::compareTo);
        if (highest.isPresent() && !highest.get().toString().equals(page.number())) {
            By highestControl = By.xpath("//nav[@aria-label='pagination']//*[self::a or self::button][normalize-space(.)='"
                + highest.get() + "']");
            page = navigatePage(page, highestControl, "highest visible page " + highest.get());
        }
        for (int click = 0; click < LAST_PAGE_CLICK_LIMIT && page.nextAvailable().orElse(false); click++) {
            page = next(page);
        }
        if (page.nextAvailable().isEmpty() || page.nextAvailable().orElseThrow()) {
            block("Could not establish the final page through the available controls within "
                + LAST_PAGE_CLICK_LIMIT + " ordinary Next clicks");
        }
        return page;
    }

    private AnnouncementPage navigatePage(AnnouncementPage before, By locator, String label) throws IOException {
        Optional<WebElement> control = first(browser(), locator).filter(AauMiddleCase::available);
        if (control.isEmpty()) {
            block("No enabled " + label + " pagination control is identifiable on page " + before.number());
        }
        step("Click " + label + " using the mouse on announcements page " + before.number());
        control.orElseThrow().click();
        // We wait for the selected page or its titles to change and for the new view to settle.
        long[] stableSince = {0};
        AnnouncementPage[] lastState = {null};
        return waitFor(driver -> {
            AnnouncementPage current = readPage(driver);
            boolean transition = !current.number().equals(before.number()) || !current.titles().equals(before.titles());
            if (!transition || current.titles().isEmpty() || current.number().isBlank()) {
                return null;
            }
            if (!current.equals(lastState[0])) {
                lastState[0] = current;
                stableSince[0] = System.nanoTime();
                return null;
            }
            return System.nanoTime() - stableSince[0] >= 600_000_000L ? current : null;
        });
    }

    protected final void saveAnnouncements(String label, AnnouncementPage page) throws IOException {
        // We save the selected page, titles and control states alongside the viewport image.
        writeEvidence(label + "-titles.txt", "Selected page: " + page.number() + "\nAll Announcements selected: "
            + page.allSelected() + "\nPrevious available: " + page.previousAvailable()
            + "\nNext available: " + page.nextAvailable().map(String::valueOf).orElse("control missing")
            + "\n" + String.join("\n", page.titles()));
        capturePage(label);
    }

    private AnnouncementPage readPage(WebDriver driver) {
        List<String> titles = displayed(driver, TITLE).stream().map(WebElement::getText)
            .map(AauMiddleCase::text).filter(t -> !t.isBlank()).distinct().toList();
        return new AnnouncementPage(currentPage(driver), titles, allSelected(driver),
            first(driver, PREVIOUS_PAGE).map(AauMiddleCase::available).orElse(false),
            first(driver, NEXT_PAGE).map(AauMiddleCase::available));
    }

    private boolean allSelected(WebDriver driver) {
        return first(driver, CATEGORY_SELECT).map(e -> text(new Select(e).getFirstSelectedOption().getText()).equals(ALL_LABEL))
            .orElseGet(() -> first(driver, ALL).map(this::isSelected).orElse(false));
    }

    private boolean isSelected(WebElement element) {
        String classes = element.getDomAttribute("class");
        return "true".equals(element.getDomAttribute("aria-pressed"))
            || "true".equals(element.getDomAttribute("aria-selected"))
            || (classes != null && List.of(classes.split("\\s+")).contains("border-b-2"));
    }
}
