import org.openqa.selenium.By;
import org.openqa.selenium.Dimension;
import org.openqa.selenium.JavascriptExecutor;
import org.openqa.selenium.Keys;
import org.openqa.selenium.WebDriver;
import org.openqa.selenium.WebElement;
import org.openqa.selenium.chromium.ChromiumDriver;
import org.openqa.selenium.interactions.Actions;
import org.openqa.selenium.support.ui.Select;

import java.io.IOException;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.Map;

/** Workflows shared by the performance, compatibility, accessibility and content cases. */
abstract class AauNonFunctionalCheck extends AauCase {
    private static final String HOME = "https://www.aau.edu.et/";
    private static final String PORTAL = "https://portal.aau.edu.et/";
    private static final By INPUT = By.cssSelector("input[placeholder='Search here....'], input[type=search]");
    private static final By SEARCH_TOGGLE = By.cssSelector("img[src='/images/carbon-search.svg'], button[aria-label*='search' i]");
    private static final By SEARCH_RESULTS = By.cssSelector("div.listOfResult div.announcement a.title");

    void navigationTiming(String metric, double limit, String... selectedPages) throws Exception {
        // Establish the acceptance rule before the browser makes any measurement.
        if (!Boolean.getBoolean("aau.performance.approved")) block("Coursework timing criteria are awaiting approval");
        open(HOME);
        StringBuilder raw = new StringBuilder("page,visit,metric,milliseconds,limit_ms\n");
        List<Double> medians = new ArrayList<>();
        String[] pages = selectedPages.length == 0 ? new String[]{"Homepage"} : selectedPages;
        List<String> urls = new ArrayList<>();
        for (String page : pages) urls.add(switch (page) {
            case "Homepage" -> HOME;
            case "Announcements" -> HOME + "announcements";
            case "Documents" -> internalLink(page).getAttribute("href");
            default -> throw new IllegalArgumentException("No documented measurement page for " + page);
        });
        step("Use Navigation Timing main-document timestamps, default cache, no throttling, three sequential visits per page");
        for (int i = 0; i < urls.size(); i++) {
            List<Double> measured = new ArrayList<>();
            for (int visit = 1; visit <= 3; visit++) {
                Thread.sleep(1500);
                open(urls.get(i));
                double sample = waitFor(driver -> {
                    Object value = ((JavascriptExecutor) driver).executeScript("""
                        const n = performance.getEntriesByType('navigation')[0];
                        if (!n || n.loadEventEnd <= 0) return null;
                        return arguments[0] === 'TTFB' ? n.responseStart - n.requestStart : n.loadEventEnd - n.startTime;
                        """, metric);
                    return value instanceof Number n && n.doubleValue() > 0 ? n.doubleValue() : null;
                });
                measured.add(sample);
                raw.append(String.format(Locale.ROOT, "%s,%d,%s,%.3f,%.0f%n", pages[i], visit, metric, sample, limit));
                writeEvidence("timing-" + (i + 1) + "-visit-" + visit + ".csv", raw.toString());
            }
            medians.add(measured.stream().sorted().toList().get(1));
            capturePage("timing-page-" + (i + 1));
        }
        writeEvidence("timing.csv", raw.toString());
        for (int i = 0; i < pages.length; i++) {
            expect(medians.get(i) <= limit, pages[i] + " median " + metric + " at most " + limit + " ms", medians.get(i) + " ms");
        }
        completeAssessment();
    }

    void searchTiming() throws Exception {
        if (!Boolean.getBoolean("aau.performance.approved")) block("Coursework timing criteria are awaiting approval");
        List<Double> measured = new ArrayList<>();
        StringBuilder raw = new StringBuilder("visit,metric,milliseconds,limit_ms\n");
        step("Measure with a monotonic clock from library submission through confirmed updated displayed results. Default cache, unthrottled, sequential visits");
        for (int visit = 1; visit <= 3; visit++) {
            Thread.sleep(1500);
            openDesktop(HOME);
            long nanos = searchLibrary();
            double millis = nanos / 1_000_000d;
            measured.add(millis);
            raw.append(String.format(Locale.ROOT, "%d,search response,%.3f,3000%n", visit, millis));
            writeEvidence("search-timing-visit-" + visit + ".csv", raw.toString());
        }
        writeEvidence("timing.csv", raw.toString());
        capturePage("library-search-results");
        double median = measured.stream().sorted().toList().get(1);
        expect(median <= 3000, "median library search response at most 3000 ms", median + " ms");
        completeAssessment();
    }

    void viewportCase(int width, int height, boolean mobileMenu) throws IOException {
        // Set CSS viewport dimensions through Chrome DevTools. Chrome remains a desktop browser.
        if (!(browser() instanceof ChromiumDriver)) block("Chrome DevTools viewport controls require Chrome");
        ((ChromiumDriver) browser()).executeCdpCommand("Emulation.setDeviceMetricsOverride", Map.of(
                "width", width, "height", height, "deviceScaleFactor", 1, "mobile", false));
        open(HOME);
        dimensions("homepage");
        capturePage("homepage");
        WebElement selected = mobileMenu ? mobileNewsLink(width) : internalLink("Documents");
        String destination = selected.getAttribute("href");
        selected.click();
        waitFor(driver -> driver.getCurrentUrl().equals(destination));
        dimensions("selected-destination");
        capturePage("selected-destination");
        requireEvidenceReview("Review both viewport screenshots for legibility, clipping and overlap. Check the selected destination and mobile menu when applicable.");
    }

    private WebElement mobileNewsLink(int width) throws IOException {
        By toggle = By.cssSelector("button[aria-label*='menu' i], button:has(svg.lucide-menu), svg.lucide-menu");
        List<WebElement> toggles = browser().findElements(toggle).stream().filter(WebElement::isDisplayed).toList();
        if (!toggles.isEmpty()) {
            toggles.getFirst().click();
        } else {
            // The captured 390px homepage shows an unlabeled hamburger at x339, y28.
            step("Use the visible hamburger at the upper-right header in the recorded 390 CSS pixel viewport");
            new Actions(browser()).moveToLocation(width - 51, 28).click().perform();
        }
        WebElement latest = waitFor(driver -> driver.findElements(By.xpath("//*[normalize-space(.)='Latest' and not(.//*[normalize-space(.)='Latest'])]"))
                .stream().filter(WebElement::isDisplayed).findFirst().orElse(null));
        capturePage("mobile-menu-open");
        Number y = (Number) ((JavascriptExecutor) browser()).executeScript("const r=arguments[0].getBoundingClientRect();return (r.top+r.bottom)/2;", latest);
        new Actions(browser()).moveToLocation(width - 55, y.intValue()).click().perform();
        capturePage("mobile-latest-expanded");
        return internalLink("News");
    }

    void keyboard(boolean focusOnly) throws IOException {
        openDesktop(HOME);
        if (!focusOnly) {
            keyboardNavigation();
            return;
        }
        Actions keys = new Actions(browser());
        StringBuilder trace = new StringBuilder();
        for (int number = 1; number <= 12; number++) {
            keys.sendKeys(Keys.TAB).perform();
            trace.append(number).append(' ').append(activeControl()).append('\n');
            if (number <= 5 || number == 8 || number == 12) capturePage("focus-" + number);
        }
        keys.keyDown(Keys.SHIFT).sendKeys(Keys.TAB).keyUp(Keys.SHIFT).perform();
        trace.append("Reverse ").append(activeControl()).append('\n');
        writeEvidence("focus-order.txt", trace.toString());
        requireEvidenceReview("Compare captured focus indicators with focus-order.txt. Verify selected links, fields and buttons separately.");
    }

    private void keyboardNavigation() throws IOException {
        visible(By.xpath("//button[normalize-space(.)='Latest']"));
        Actions keys = new Actions(browser());
        StringBuilder trace = new StringBuilder();
        WebElement menu = null;
        for (int press = 1; press <= 24; press++) {
            keys.sendKeys(Keys.TAB).perform();
            WebElement focused = browser().switchTo().activeElement();
            trace.append(press).append(' ').append(activeControl()).append('\n');
            if (focused.getTagName().equals("button") && focused.getText().strip().equals("Latest")) {
                menu = focused;
                break;
            }
        }
        writeEvidence("focus-order.txt", trace.toString());
        if (menu == null) block("Tab did not reach the selected Latest navigation button within the recorded sequence");
        keys.keyDown(Keys.SHIFT).sendKeys(Keys.TAB).keyUp(Keys.SHIFT).perform();
        String reverse = activeControl();
        keys.sendKeys(Keys.TAB).perform();
        expect(browser().switchTo().activeElement().equals(menu), "Tab after Shift+Tab returns to Latest", activeControl());
        writeEvidence("reverse-focus.txt", reverse + "\nReturned to " + activeControl());
        capturePage("keyboard-focus-before-activation");
        keys.sendKeys(Keys.SPACE).perform();
        waitFor(driver -> driver.findElements(By.linkText("News")).stream().anyMatch(WebElement::isDisplayed));
        capturePage("menu-open-by-space");
        for (int press = 1; press <= 14; press++) {
            keys.sendKeys(Keys.TAB).perform();
            WebElement focused = browser().switchTo().activeElement();
            String href = focused.getAttribute("href");
            if (focused.getTagName().equals("a") && href != null && href.startsWith(HOME) && !href.contains("#")
                    && !href.equals(HOME)) {
                writeEvidence("keyboard-selected-link.txt", activeControl() + "\n" + href + "\n");
                keys.sendKeys(Keys.ENTER).perform();
                waitFor(driver -> driver.getCurrentUrl().equals(href));
                capturePage("keyboard-after-activation");
                requireEvidenceReview("Verify logical forward and reverse focus for the sampled menu controls and the recorded Enter destination.");
                return;
            }
        }
        block("No safe first-party link was reached with Tab after opening Latest by keyboard");
    }

    void zoom() throws IOException {
        openDesktop(HOME);
        selectBrowserZoom("100%");
        open(HOME);
        double baseline = ((Number) javascript("return devicePixelRatio")).doubleValue();
        capturePage("zoom-100-percent");
        try {
            selectBrowserZoom("200%");
            open(HOME);
            double measured = ((Number) javascript("return devicePixelRatio")).doubleValue();
            if (Math.abs(measured / baseline - 2.0) > 0.05) block("The actual browser zoom ratio could not be verified at 200 percent");
            dimensions("zoom-200");
            capturePage("zoom-200-percent");
            WebElement documents = internalLink("Documents");
            String path = documents.getAttribute("href");
            documents.click();
            waitFor(driver -> driver.getCurrentUrl().equals(path));
            capturePage("zoom-200-destination");
        } finally {
            selectBrowserZoom("100%");
        }
        requireEvidenceReview("Compare 100 and 200 percent screenshots. Check whether important text, menus and controls remain readable and usable.");
    }

    void labels() throws IOException {
        openDesktop(HOME);
        WebElement search = searchInput();
        StringBuilder names = new StringBuilder("Search input: ").append(search.getAccessibleName()).append('\n');
        for (WebElement control : browser().findElements(SEARCH_TOGGLE)) {
            if (control.isDisplayed()) names.append("Search control: ").append(control.getAccessibleName()).append('\n');
        }
        capturePage("search-form");
        open(PORTAL);
        WebElement password = visible(By.cssSelector("input[type=password]"));
        WebElement form = password.findElement(By.xpath("ancestor::form[1]"));
        for (WebElement control : form.findElements(By.cssSelector("input:not([type=hidden]), button"))) {
            if (control.isDisplayed()) names.append("Login control ").append(control.getAttribute("type")).append(": ")
                    .append(control.getAccessibleName()).append('\n');
        }
        writeEvidence("control-names.txt", names.toString());
        capturePage("public-login-form");
        requireEvidenceReview("Review displayed labels and browser-computed accessible names. No account details were entered.");
    }

    void content(String kind) throws IOException {
        openDesktop(HOME);
        List<String> pages = kind.equals("images") ? List.of("News", "Announcements")
                : kind.equals("spelling") ? List.of("News", "Announcements") : List.of("Academics", "News", "Announcements");
        List<String> urls = new ArrayList<>();
        for (String page : pages) urls.add(switch (page) {
            case "News" -> HOME + "news";
            case "Announcements" -> HOME + "announcements";
            case "Academics" -> internalLink("Study at AAU").getAttribute("href");
            default -> throw new IllegalArgumentException("No selected page for " + page);
        });
        inspectContent(kind, "homepage");
        for (int i = 0; i < pages.size(); i++) {
            open(urls.get(i));
            String label = pages.get(i).toLowerCase(Locale.ROOT);
            inspectContent(kind, label);
            if (kind.equals("consistency")) compareFirstListingLink(label);
        }
        requireEvidenceReview(switch (kind) {
            case "images" -> "Check visible image samples and natural dimensions. Distinguish deliberate omissions and lazy loading from defects.";
            case "spelling" -> "Read captured headings, news and announcement titles for clear misspellings and unintended repeated items.";
            default -> "Compare captured listings with their same-site detail pages. Confirm apparent missing, inconsistent or outdated information against available official evidence.";
        });
    }

    private void inspectContent(String kind, String label) throws IOException {
        if (kind.equals("images")) {
            javascript("window.scrollTo(0, Math.floor(document.documentElement.scrollHeight / 2))");
            writeEvidence(label + "-image-dom.txt", String.valueOf(javascript("""
                    return [...document.images].filter(i => i.getBoundingClientRect().width > 0)
                        .map(i => [i.currentSrc, i.alt, i.complete, i.naturalWidth, i.naturalHeight].join(' | ')).join('\\n');
                    """)));
        }
        capturePage(label);
    }

    private void compareFirstListingLink(String label) throws IOException {
        List<WebElement> links = browser().findElements(By.cssSelector("div.announcement a.title, main article a[href], main h2 a[href], main h3 a[href]"));
        for (WebElement link : links) {
            String href = link.getAttribute("href");
            if (link.isDisplayed() && !link.getText().isBlank() && href != null && href.startsWith(HOME)
                    && !href.equals(browser().getCurrentUrl()) && !href.contains("#")) {
                writeEvidence(label + "-listing-selection.txt", link.getText() + "\n" + href + "\n");
                link.click();
                waitFor(driver -> driver.getCurrentUrl().equals(href));
                capturePage(label + "-detail");
                return;
            }
        }
        step("No comparable listing item was selected for " + label);
    }

    private WebElement internalLink(String text) throws IOException {
        return waitFor(driver -> driver.findElements(By.linkText(text)).stream().filter(WebElement::isDisplayed)
                .filter(link -> {
                    String href = link.getAttribute("href");
                    return href != null && href.startsWith(HOME) && !href.contains("#");
                }).findFirst().orElse(null));
    }

    private WebElement searchInput() throws IOException {
        List<WebElement> current = browser().findElements(INPUT).stream().filter(WebElement::isDisplayed).toList();
        if (!current.isEmpty()) return current.getFirst();
        clickable(SEARCH_TOGGLE).click();
        return visible(INPUT);
    }

    private long searchLibrary() throws IOException {
        WebElement input = searchInput();
        input.clear();
        input.sendKeys("library");
        String prior = browser().getCurrentUrl();
        long began = System.nanoTime();
        input.sendKeys(Keys.ENTER);
        waitFor(driver -> {
            if (driver.getCurrentUrl().equals(prior)) return null;
            return driver.findElements(SEARCH_RESULTS).stream().filter(WebElement::isDisplayed)
                    .anyMatch(link -> link.getText().toLowerCase(Locale.ROOT).contains("library")) ? Boolean.TRUE : null;
        });
        return System.nanoTime() - began;
    }

    private void openDesktop(String url) throws IOException {
        browser().manage().window().setSize(new Dimension(1440, 900));
        open(url);
    }

    private void dimensions(String label) throws IOException {
        writeEvidence(label + "-viewport.txt", String.valueOf(javascript("""
                return JSON.stringify({width: innerWidth, height: innerHeight, cssScrollWidth: document.documentElement.scrollWidth,
                    devicePixelRatio: devicePixelRatio});
                """)) + "\n");
    }

    private String activeControl() throws IOException {
        return String.valueOf(javascript("""
                const e = document.activeElement;
                return [e.tagName, e.id, e.getAttribute('aria-label'), e.innerText?.slice(0,100),
                        getComputedStyle(e).outline, getComputedStyle(e).boxShadow].join(' | ');
                """));
    }

    private void selectBrowserZoom(String label) throws IOException {
        browser().get("chrome://settings/appearance");
        WebElement zoom = waitFor(driver -> (WebElement) ((JavascriptExecutor) driver).executeScript("""
                const search = root => {
                    for (const select of root.querySelectorAll('select')) {
                        const options = [...select.options].map(o => o.text.trim());
                        if (options.includes('100%') && options.includes('200%')) return select;
                    }
                    for (const el of root.querySelectorAll('*')) {
                        if (el.shadowRoot) { const match = search(el.shadowRoot); if (match) return match; }
                    }
                    return null;
                };
                return search(document);
                """));
        new Select(zoom).selectByVisibleText(label);
        step("Set Chrome's browser zoom to " + label);
    }

    private Object javascript(String script) throws IOException {
        return ((JavascriptExecutor) browser()).executeScript(script);
    }

}
