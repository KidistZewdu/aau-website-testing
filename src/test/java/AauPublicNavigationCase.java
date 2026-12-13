import java.net.URI;
import java.util.ArrayList;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Locale;
import java.util.Set;

import org.openqa.selenium.By;
import org.openqa.selenium.Dimension;
import org.openqa.selenium.JavascriptExecutor;
import org.openqa.selenium.TimeoutException;
import org.openqa.selenium.WebDriver;
import org.openqa.selenium.WebElement;

/** Samples live public navigation anchors and records their actual destination evidence. */
abstract class AauPublicNavigationCase extends AauCase {
    private static final String HOME = "https://www.aau.edu.et/";
    private static final By HEADER = By.cssSelector("header,[role='banner']");
    private static final By NAVIGATION = By.cssSelector("header nav,[role='banner'] nav,[role='navigation'],nav");
    private static final By MAIN = By.cssSelector("main,[role='main'],#main,#main-content,#content,article");
    private static final By BANNERS = By.cssSelector("main [class*='banner' i],main [class*='hero' i],[role='region']");
    private static final By FOOTER = By.cssSelector("footer,[role='contentinfo']");
    private static final By COLLAPSED_MENU = By.cssSelector(
            "button[aria-expanded='false'][aria-controls],button[aria-label*='menu' i],"
            + "button:has(svg.lucide-menu),button:has(svg[data-icon='menu'])");

    protected final void homepage() throws Exception {
        open(HOME);
        awaitDocument();
        WebElement body = visible(By.tagName("body"));
        visible(MAIN);
        capturePage("homepage-top");
        List<String> snapshot = new ArrayList<>();
        inspectComponent("header", HEADER, snapshot, true);
        inspectComponent("navigation", NAVIGATION, snapshot, false);
        inspectComponent("main", MAIN, snapshot, true);
        inspectComponent("banner", BANNERS, snapshot, false);
        inspectComponent("footer", FOOTER, snapshot, true);

        List<String> imageChecks = new ArrayList<>();
        for (WebElement image : body.findElements(By.cssSelector("img[src]"))) {
            if (image.isDisplayed()) {
                String width = image.getDomProperty("naturalWidth");
                imageChecks.add("alt " + image.getDomAttribute("alt") + ", natural width " + width);
            }
        }
        writeEvidence("homepage-components.txt", String.join("\n", snapshot)
                + "\n\nImage observations\n" + String.join("\n", imageChecks));
        expect(!visiblePageError(), "the homepage opens without a page-level error",
                "title " + browser().getTitle() + "; current URL " + publicAddress(browser().getCurrentUrl()));
        requireEvidenceReview("Inspect the captured homepage header, navigation, main content, images, any banner, "
                + "and footer for visibility and usability. Confirm missing semantic landmarks from the displayed page.");
    }

    protected final void internalLinks(boolean footer) throws Exception {
        if (!footer) {
            // The compact headless window displays only a menu button. Use a normal desktop
            // window for this header-link sample. Scroll/device cases handle other viewports.
            browser().manage().window().setSize(new Dimension(1366, 768));
            step("Using a desktop browser window for the public header-navigation sample");
        }
        open(HOME);
        awaitDocument();
        // The observed AAU header uses a visible nav element, without a header or banner landmark.
        By region = footer ? FOOTER : NAVIGATION;
        WebElement section = visible(region);
        if (footer) {
            scroll(section);
        }
        List<Link> links = findLinks(section, false, 2);
        if (!footer && links.size() < 2) {
            // Some navigation layouts reveal link anchors only after expanding the menu.
            for (WebElement toggle : section.findElements(COLLAPSED_MENU)) {
                if (toggle.isDisplayed() && toggle.isEnabled()) {
                    toggle.click();
                    links = findLinks(section, false, 2);
                    if (links.size() == 2) {
                        break;
                    }
                }
            }
        }
        if (links.size() != 2) {
            capturePage("insufficient-source-links");
            block("Two distinct displayed internal links could not be identified in the documented page region");
        }
        followSamples(region, links);
    }

    protected final void externalLink() throws Exception {
        open(HOME);
        awaitDocument();
        for (By region : List.of(FOOTER, HEADER, MAIN)) {
            for (WebElement section : browser().findElements(region)) {
                if (!section.isDisplayed()) {
                    continue;
                }
                List<Link> links = findLinks(section, true, 1);
                if (!links.isEmpty()) {
                    followSamples(region, links);
                    return;
                }
            }
        }
        capturePage("no-sampled-external-link");
        block("No official public external destination could be identified from a displayed AAU link");
    }

    private List<Link> findLinks(WebElement section, boolean external, int limit) {
        Set<String> addresses = new LinkedHashSet<>();
        List<Link> result = new ArrayList<>();
        for (WebElement candidate : section.findElements(By.cssSelector("a[href]"))) {
            if (!candidate.isDisplayed() || !candidate.isEnabled()) {
                continue;
            }
            String label = candidate.getAccessibleName().strip();
            URI destination = validHttpAddress(candidate.getDomProperty("href"));
            if (label.isBlank() || destination == null || external == isAau(destination)
                    || destination.getFragment() != null || destination.getPath().toLowerCase(Locale.ROOT).endsWith(".pdf")
                    || label.toLowerCase(Locale.ROOT).contains("emergency services")
                    || (!external && samePublicPage(destination, URI.create(HOME)))) {
                continue;
            }
            if (external && !destination.getScheme().equals("https")) {
                continue;
            }
            String address = candidate.getDomProperty("href");
            if (addresses.add(address)) {
                result.add(new Link(label, address));
                if (result.size() == limit) {
                    break;
                }
            }
        }
        return result;
    }

    private void followSamples(By region, List<Link> samples) throws Exception {
        WebDriver session = browser();
        List<String> routeNotes = new ArrayList<>();
        List<String> mismatches = new ArrayList<>();
        String sourceTab = session.getWindowHandle();
        for (int index = 0; index < samples.size(); index++) {
            Link sample = samples.get(index);
            if (index > 0) {
                session.switchTo().window(sourceTab);
                open(HOME);
                awaitDocument();
            }
            WebElement link = waitFor(driver -> findSourceAnchor(region, sample));
            scroll(link);
            step("Recorded sampled public link " + sample.label() + " to " + publicAddress(sample.address()));
            capturePage("navigation-source-" + (index + 1));
            Set<String> originalTabs = session.getWindowHandles();
            String originalUrl = session.getCurrentUrl();
            try {
                link.click();
            } catch (TimeoutException error) {
                // The external article can be fully displayed while an unrelated resource keeps
                // the renderer busy. The selected URL and visible content still need verification.
                boolean external = !isAau(URI.create(sample.address()));
                boolean navigated = !session.getWindowHandles().equals(originalTabs)
                        || !session.getCurrentUrl().equals(originalUrl);
                if (!external || !navigated) {
                    throw error;
                }
                step("The renderer timed out after external navigation. Checking the destination evidence from the existing tab.");
            }
            waitFor(driver -> !driver.getWindowHandles().equals(originalTabs)
                    || !driver.getCurrentUrl().equals(originalUrl));
            var opened = session.getWindowHandles().stream().filter(tab -> !originalTabs.contains(tab)).findFirst();
            if (opened.isPresent()) {
                session.switchTo().window(opened.get());
            }
            if (isAau(URI.create(sample.address()))) {
                awaitDocument();
            } else {
                waitFor(driver -> !driver.getTitle().isBlank());
                visible(By.tagName("body"));
            }
            String destination = session.getCurrentUrl();
            String title = session.getTitle();
            capturePage("navigation-destination-" + (index + 1));
            URI expected = URI.create(sample.address());
            URI landed = validHttpAddress(destination);
            boolean rightDestination = landed != null && samePublicPage(expected, landed);
            boolean hasError = visiblePageError();
            String observation = sample.label() + " -> " + publicAddress(destination) + ", title " + title;
            routeNotes.add(observation + ", same linked address " + rightDestination + ", page-level error " + hasError);
            if (landed == null || !sameHost(expected, landed) || hasError) {
                mismatches.add(observation);
            }
            if (opened.isPresent()) {
                session.close();
                session.switchTo().window(sourceTab);
            }
        }
        writeEvidence("navigation-samples.txt", String.join("\n", routeNotes));
        expect(mismatches.isEmpty(), "each destination remains on the linked site without a page-level error",
                mismatches.isEmpty() ? String.join("; ", routeNotes) : String.join("; ", mismatches));
        requireEvidenceReview("Compare the recorded link purpose with the destination title, URL and captured content. "
                + "Review a same-host path redirect before deciding whether the destination is correct.");
    }

    private WebElement findSourceAnchor(By region, Link link) {
        for (WebElement section : session().findElements(region)) {
            for (WebElement candidate : section.findElements(By.cssSelector("a[href]"))) {
                if (candidate.isDisplayed() && candidate.isEnabled()
                        && link.address().equals(candidate.getDomProperty("href"))) {
                    return candidate;
                }
            }
            for (WebElement toggle : section.findElements(COLLAPSED_MENU)) {
                if (toggle.isDisplayed() && toggle.isEnabled()
                        && !"true".equals(toggle.getDomAttribute("aria-expanded"))) {
                    toggle.click();
                    for (WebElement candidate : section.findElements(By.cssSelector("a[href]"))) {
                        if (candidate.isDisplayed() && candidate.isEnabled()
                                && link.address().equals(candidate.getDomProperty("href"))) {
                            return candidate;
                        }
                    }
                }
            }
        }
        return null;
    }

    private void inspectComponent(String label, By locator, List<String> observations, boolean capture)
            throws Exception {
        WebElement component = browser().findElements(locator).stream().filter(WebElement::isDisplayed)
                .findFirst().orElse(null);
        if (component == null) {
            observations.add(label + ": no displayed component matched the semantic locator");
            return;
        }
        observations.add(label + ": " + component.getTagName() + ", displayed");
        if (capture) {
            scroll(component);
            capturePage("homepage-" + label);
        }
    }

    private void scroll(WebElement element) throws Exception {
        ((JavascriptExecutor) browser()).executeScript("arguments[0].scrollIntoView({block:'center'});", element);
    }

    private void awaitDocument() throws Exception {
        waitFor(driver -> "complete".equals(((JavascriptExecutor) driver).executeScript("return document.readyState")));
        visible(By.tagName("body"));
    }

    private boolean visiblePageError() throws Exception {
        String title = browser().getTitle().strip().toLowerCase(Locale.ROOT);
        String body = browser().findElement(By.tagName("body")).getText().strip().toLowerCase(Locale.ROOT);
        return title.matches("(404|500|503)([ -].*)?") || title.matches("^(page not found|internal server error|service unavailable)$")
                || body.matches("(?s)^(404 not found|500 internal server error|503 service unavailable)(\\s.*)?$");
    }

    private static boolean isAau(URI address) {
        String host = address.getHost().toLowerCase(Locale.ROOT);
        return host.equals("aau.edu.et") || host.endsWith(".aau.edu.et");
    }

    private static boolean sameHost(URI first, URI second) {
        return first.getHost().replaceFirst("(?i)^www\\.", "")
                .equalsIgnoreCase(second.getHost().replaceFirst("(?i)^www\\.", ""));
    }

    private static boolean samePublicPage(URI first, URI second) {
        return sameHost(first, second) && first.getPath().replaceAll("/$", "").equals(second.getPath().replaceAll("/$", ""));
    }

    private static URI validHttpAddress(String value) {
        if (value == null || value.isBlank()) {
            return null;
        }
        try {
            URI address = URI.create(value);
            return Set.of("https", "http").contains(address.getScheme()) && address.getHost() != null
                    && address.getUserInfo() == null && address.getPort() == -1 ? address : null;
        } catch (IllegalArgumentException error) {
            return null;
        }
    }

    private static String publicAddress(String url) {
        URI address = validHttpAddress(url);
        if (address == null) {
            return "[browser error or non-web address]";
        }
        return address.getScheme() + "://" + address.getHost() + address.getPath();
    }

    private WebDriver session() {
        try {
            return browser();
        } catch (java.io.IOException error) {
            throw new IllegalStateException("Could not access the browser session", error);
        }
    }

    private record Link(String label, String address) {}
}
