import java.io.IOException;
import java.net.URI;
import java.nio.file.Files;
import java.nio.file.StandardOpenOption;
import java.time.Duration;
import java.util.Base64;
import java.util.Map;

import org.openqa.selenium.JavascriptExecutor;
import org.openqa.selenium.PageLoadStrategy;
import org.openqa.selenium.TimeoutException;
import org.openqa.selenium.WebDriver;
import org.openqa.selenium.WindowType;
import org.openqa.selenium.chrome.ChromeDriver;
import org.openqa.selenium.chrome.ChromeOptions;
import org.openqa.selenium.interactions.Actions;
import org.openqa.selenium.json.Json;
import org.openqa.selenium.support.ui.WebDriverWait;

/**
 * TC60 Verify mobile responsiveness.
 *
 * Purpose. Check usability at the selected mobile viewport.
 *
 * Preconditions. Chrome Developer Tools are available.
 *
 * Data. 390 × 844 CSS pixels.
 *
 * Steps. 1. Open the homepage and selected additional page. 2. Set the viewport to 390 × 844 CSS pixels.
 * 3. Inspect text, images, buttons and menus. 4. Open the mobile menu and use a selected link. 5. Check
 * for clipped or overlapping content.
 *
 * Expected. Content remains readable and the menu and selected controls remain usable without unintended
 * overlap or clipping.
 *
 * Evidence and cleanup. The outcome, testing environment and supporting evidence will be recorded.
 *
 * Limitations. Browser viewport test. Record any horizontal overflow that prevents normal use.
 *
 * AauNonFunctionalCheck records the locators, bounded waits and concrete evidence.
 * AauCase records the actual environment and closes the browser session.
 */
public final class TC60MobileResponsivenessTest extends AauNonFunctionalCheck {
    @Override
    protected String caseId() {
        return "TC60";
    }

    @Override protected ChromeDriver createChromeSession(ChromeOptions options) throws IOException {
        options.setPageLoadStrategy(PageLoadStrategy.EAGER);
        return super.createChromeSession(options);
    }

    @Override
    protected void checkCase() throws Exception {
        viewportCase(390, 844, true);

        // A URL change can happen before the old menu stops covering the new page.
        Map<String, Object> settled = settledNews(false);
        environmentDetail("viewport", settled.get("width") + "x" + settled.get("height"));
        saveState("news-after-navigation", settled);
        if (!Boolean.TRUE.equals(settled.get("headingReachable"))) {
            if (!Boolean.TRUE.equals(settled.get("menuCoveringHeading"))) {
                block("The loaded News heading could not be identified behind a recognizable mobile drawer");
            }
            // Check whether the ordinary top-right drawer control makes the new page usable.
            capturePage("settled-news-menu-still-open");
            step("The settled mobile drawer still covered the News heading. Click its visible close control.");
            new Actions(browser()).moveToLocation(339, 28).click().perform();
            try {
                settled = settledNews(true);
            } catch (TimeoutException unresolved) {
                saveState("news-after-close-attempt", inspectNews(browser()));
                block("The News content was present but the effect of the mobile drawer close action did not settle");
            }
        }

        // Save both the settled first screen and another normal reading position.
        saveState("settled-news-layout", settled);
        capturePage("settled-news-top");
        recordCropEvidence();
        ((JavascriptExecutor) browser()).executeScript("window.scrollBy(0, 520)");
        capturePage("settled-news-scrolled");
        requireEvidenceReview("At 390 × 844 CSS pixels, compare the homepage, mobile menu and settled News view for readable content, usable selected controls, and unintended overlap or clipping.");
    }

    @SuppressWarnings("unchecked")
    private void recordCropEvidence() throws IOException {
        WebDriver driver = browser();
        JavascriptExecutor js = (JavascriptExecutor) driver;
        Map<String, Object> observed = (Map<String, Object>) js.executeScript("""
            const rect = elem => {
                const {x,y,width,height,right,bottom} = elem.getBoundingClientRect();
                return {x,y,width,height,right,bottom};
            };
            const loaded = [...document.images].find(img => {
                const r = img.getBoundingClientRect();
                return img.complete && img.naturalWidth > 0 && r.top >= 100 && r.top < 400 && r.width > 200;
            });
            const root = document.documentElement;
            const elements = [...document.querySelectorAll('body *')].filter(el => {
                const r = el.getBoundingClientRect();
                return r.width > 0 && r.height > 0 && r.right > root.clientWidth + 1;
            }).slice(0,40).map(el => {
                const s = getComputedStyle(el);
                return {tag:el.tagName, className:el.getAttribute('class'), position:s.position,
                    overflowX:s.overflowX, ...rect(el), label:el.getAttribute('aria-label')};
            });
            const image = loaded && (() => {
                const s = getComputedStyle(loaded);
                return {source:loaded.currentSrc, alt:loaded.alt, naturalWidth:loaded.naturalWidth,
                    naturalHeight:loaded.naturalHeight, objectFit:s.objectFit, objectPosition:s.objectPosition,
                    ...rect(loaded), parent:rect(loaded.parentElement)};
            })();
            return {viewWidth:innerWidth, viewHeight:innerHeight,
                documentScrollWidth:root.scrollWidth, documentClientWidth:root.clientWidth,
                bodyScrollWidth:document.body.scrollWidth, bodyClientWidth:document.body.clientWidth,
                documentOverflowX:getComputedStyle(root).overflowX, image, elements};
            """);
        writeEvidence("news-poster-and-overflow.json", new Json().toJson(observed));
        if (!(observed.get("image") instanceof Map<?, ?> image) || !(image.get("source") instanceof String source)) {
            step("The lead poster image could not be identified in the settled viewport");
            return;
        }
        URI uri = URI.create(source);
        String host = uri.getHost();
        if (!"https".equals(uri.getScheme()) || host == null || !host.endsWith(".aau.edu.et")) {
            step("The captured image source was not a first-party AAU HTTPS asset");
            return;
        }
        // Recover the pixels of the image the browser already loaded for comparison with the cropped card.
        String raw = imagePixels(js, source);
        if (raw.isEmpty()) {
            String news = driver.getWindowHandle();
            driver.switchTo().newWindow(WindowType.TAB);
            try {
                driver.get(source);
                raw = new WebDriverWait(driver, Duration.ofSeconds(15)).until(d -> {
                    String pixels = imagePixels((JavascriptExecutor) d, source);
                    return pixels.isEmpty() ? null : pixels;
                });
            } catch (TimeoutException unavailable) {
                step("The browser could not save an intrinsic comparison from the public poster URL");
            } finally {
                driver.close();
                driver.switchTo().window(news);
            }
        }
        if (!raw.isEmpty()) {
            Files.write(downloadDirectory().getParent().resolve("news-lead-intrinsic.png"),
                    Base64.getDecoder().decode(raw), StandardOpenOption.CREATE_NEW);
            step("Saved the intrinsic pixels of the exact lead poster shown in the News card");
        }
    }

    private String imagePixels(JavascriptExecutor js, String source) {
        return (String) js.executeScript("""
            const image = [...document.images].find(img => img.currentSrc === arguments[0] && img.complete);
            if (!image?.naturalWidth || image.naturalWidth * image.naturalHeight > 12000000) return '';
            const canvas = document.createElement('canvas');
            canvas.width = image.naturalWidth;
            canvas.height = image.naturalHeight;
            canvas.getContext('2d').drawImage(image, 0, 0);
            try { return canvas.toDataURL('image/png').split(',')[1]; } catch (e) { return ''; }
            """, source);
    }

    private Map<String, Object> settledNews(boolean requireUncovered) throws IOException {
        final long[] stableSince = {0};
        final String[] prior = {null};
        return new WebDriverWait(browser(), Duration.ofSeconds(18)).until(driver -> {
            if (!driver.getCurrentUrl().matches("https://www\\.aau\\.edu\\.et/news/?([?#].*)?")) return null;
            Map<String, Object> state = inspectNews(driver);
            if (!Boolean.TRUE.equals(state.get("newsReady")) || (requireUncovered
                    && !Boolean.TRUE.equals(state.get("headingReachable")))) {
                stableSince[0] = 0;
                prior[0] = null;
                return null;
            }
            String current = state.get("headingReachable") + ":" + state.get("menuCoveringHeading");
            long now = System.nanoTime();
            if (!current.equals(prior[0])) {
                prior[0] = current;
                stableSince[0] = now;
            }
            return now - stableSince[0] >= Duration.ofSeconds(2).toNanos() ? state : null;
        });
    }

    @SuppressWarnings("unchecked")
    private static Map<String, Object> inspectNews(WebDriver driver) {
        return (Map<String, Object>) ((JavascriptExecutor) driver).executeScript("""
                const heading = Array.from(document.querySelectorAll('h1,h2,h3,h4,[role=heading],p,span,div')).find(element =>
                    /^what.s new$/i.test(element.textContent.trim()) && element.getClientRects().length
                    && !Array.from(element.children).some(child => /^what.s new$/i.test(child.textContent.trim())));
                const bounds = heading?.getBoundingClientRect();
                const hit = bounds && document.elementFromPoint(bounds.left + bounds.width / 2,
                    bounds.top + bounds.height / 2);
                const top = document.elementFromPoint(339, 28);
                const topButton = top?.closest('button');
                const visibleLatest = [...document.querySelectorAll('button,a,span,div')].some(element => {
                    const rect = element.getBoundingClientRect();
                    return rect.top >= 57 && rect.top < 350 && rect.width > 0 && rect.height > 0
                        && /^latest$/i.test(element.innerText?.trim() || '');
                });
                const topIcon = topButton?.querySelector('svg')?.outerHTML?.slice(0, 500) || '';
                const newsLinks = [...document.querySelectorAll('a[href]')]
                    .filter(a => /\\/news\\/(?:detail|[a-z0-9])/i.test(a.getAttribute('href'))).length;
                return {width: innerWidth, height: innerHeight,
                    pageWidth: document.documentElement.clientWidth,
                    scrollWidth: document.documentElement.scrollWidth,
                    readyState: document.readyState, heading: heading?.innerText || '',
                    newsReady: document.readyState !== 'loading' && Boolean(heading)
                        && (newsLinks > 0 || /(?:Jan|Feb|Mar|Apr|May|Jun|Jul|Aug|Sep|Oct|Nov|Dec) [0-9]{1,2}, 20[0-9]{2}/.test(document.body.innerText)),
                    newsLinks, headingReachable: Boolean(heading && hit && heading.contains(hit)),
                    headingHit: hit?.tagName + ' ' + (hit?.innerText || '').slice(0, 120),
                    menuCoveringHeading: Boolean(heading && hit && !heading.contains(hit) && visibleLatest),
                    headerControlName: topButton?.getAttribute('aria-label') || '', topIcon};
                """);
    }

    private void saveState(String label, Map<String, Object> state) throws IOException {
        writeEvidence(label + ".json", new Json().toJson(state));
        step("Recorded " + label + " at " + state.get("width") + " × " + state.get("height")
                + " CSS pixels. News heading reached at its screen position: " + state.get("headingReachable"));
    }
}
