import java.util.List;
import java.util.Optional;

import org.openqa.selenium.By;
import org.openqa.selenium.SearchContext;
import org.openqa.selenium.WebElement;

/** Shared public-page locators for the program, announcements, documents, and news cases. */
abstract class AauMiddleCase extends AauCase {
    static final String MAIN_SITE = "https://www.aau.edu.et";
    // We use the pagination labels and selected-page attribute that the browser exposes.
    static final String PAGINATION = "nav[aria-label='pagination']";
    static final By CURRENT_PAGE = By.cssSelector(PAGINATION + " [aria-current='page']");
    static final By NEXT_PAGE = By.cssSelector(PAGINATION + " [aria-label='Go to next page']");
    static final By PREVIOUS_PAGE = By.cssSelector(PAGINATION + " [aria-label='Go to previous page']");

    static List<WebElement> displayed(SearchContext container, By locator) {
        return container.findElements(locator).stream().filter(WebElement::isDisplayed).toList();
    }

    static Optional<WebElement> first(SearchContext container, By locator) {
        return displayed(container, locator).stream().findFirst();
    }

    // We check both a native disabled control and one marked unavailable through ARIA.
    static boolean available(WebElement element) {
        return element.isEnabled() && !"true".equalsIgnoreCase(element.getDomAttribute("aria-disabled"))
            && element.getDomAttribute("disabled") == null;
    }

    static String text(String value) {
        return value.replaceAll("(?U)\\s+", " ").strip();
    }

    static String currentPage(SearchContext container) {
        return first(container, CURRENT_PAGE).map(WebElement::getText).map(AauMiddleCase::text).orElse("");
    }
}
