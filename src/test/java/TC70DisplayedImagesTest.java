import java.time.Duration;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

import org.openqa.selenium.Dimension;
import org.openqa.selenium.JavascriptExecutor;
import org.openqa.selenium.TimeoutException;
import org.openqa.selenium.WebElement;
import org.openqa.selenium.interactions.Actions;
import org.openqa.selenium.support.ui.WebDriverWait;

/** TC70 revisits the same three pages and checks images after their normal scroll triggers. */
public final class TC70DisplayedImagesTest extends AauCase {
    private static final String HOME = "https://www.aau.edu.et/";
    private static final List<String> PAGES = List.of("homepage", "news", "announcements");
    private final List<String> broken = new ArrayList<>();
    private final List<String> unresolved = new ArrayList<>();

    @Override
    protected String caseId() {
        return "TC70";
    }

    @Override
    protected void checkCase() throws Exception {
        browser().manage().window().setSize(new Dimension(1440, 900));
        for (String page : PAGES) {
            inspectPage(page);
        }
        expect(broken.isEmpty(), "inspected expected images render without terminal broken-image states",
                broken.isEmpty() ? "no stable zero-dimension loaded image in the inspected viewports"
                        : String.join(". ", broken));
        if (!unresolved.isEmpty()) {
            block("Some image states were unresolved after normal scrolling. " + String.join(". ", unresolved));
        }
        requireEvidenceReview("Inspect homepage, News and Announcements screenshots and normal-scroll image records. "
                + "Check intentional omissions, loading indicators and content slots before completing the visual verdict.");
    }

    private void inspectPage(String page) throws Exception {
        Map<String, Map<?, ?>> finalStates = new LinkedHashMap<>();
        boolean siteContentReady = false;
        try {
            String route = page.equals("homepage") ? HOME : HOME + page;
            step("Inspect " + page + " during a single navigation and ordinary scrolling");
            open(route);
            String viewport = String.valueOf(js("return innerWidth + ' × ' + innerHeight + ' CSS px';"));
            environmentDetail("viewport", viewport);
            step("Measured browser viewport " + viewport);
            siteContentReady = page.equals("homepage") || waitForListing(page);
            // Wheel by less than one viewport so lazy image slots enter view naturally.
            boolean atBottom = false;
            for (int position = 0; position < 18; position++) {
                List<?> observed = settleViewport();
                for (Object item : observed) {
                    Map<?, ?> image = (Map<?, ?>) item;
                    String key = image.get("alt") + " | " + image.get("domSource") + " | " + image.get("location");
                    finalStates.put(key, image);
                    if (isBroken(image)) {
                        verifyBroken(page, position, image);
                    }
                }
                if (position == 0 || position % 2 == 0) {
                    captureViewport(page + "-scroll-" + position);
                }
                if (Boolean.TRUE.equals(js("return scrollY + innerHeight >= document.documentElement.scrollHeight - 4"))) {
                    atBottom = true;
                    break;
                }
                int scrollDistance = ((Number) js("return Math.round(innerHeight * .7)")).intValue();
                new Actions(browser()).scrollByAmount(0, scrollDistance).perform();
            }
            if (!atBottom) {
                unresolved.add(page + " did not reach the end of its bounded scroll");
            }
            capturePage(page + "-final");
        } catch (TimeoutException problem) {
            unresolved.add(page + " did not finish normal navigation within the browser timeout");
        } finally {
            writeEvidence(page + "-image-states.txt",
                    finalStates.values().stream().map(Object::toString).reduce("", (all, row) -> all + row + "\n"));
        }
        if (!siteContentReady || finalStates.isEmpty()) {
            unresolved.add(page + " lacked settled main-page or listing evidence");
        }
        for (Map<?, ?> image : finalStates.values()) {
            if (pending(image)) {
                unresolved.add(page + " image " + image.get("alt") + " at " + image.get("location"));
            }
        }
    }

    private boolean waitForListing(String page) throws Exception {
        try {
            waitFor(driver -> Boolean.TRUE.equals(((JavascriptExecutor) driver).executeScript("""
                    if (arguments[0] === 'news') {
                      // The News card titles and images are rendered together. The
                      // existing evidence shows that item cards need not be anchors.
                      const text = document.body.innerText;
                      return [...document.images].some(i => i.alt.trim().length > 18
                        && text.includes(i.alt.trim()) && i.getBoundingClientRect().width > 1);
                    }
                    return [...document.querySelectorAll('a[href]')].some(
                      e => e.pathname.startsWith('/' + arguments[0] + '/') && e.innerText.trim().length > 0);
                    """, page)));
            return true;
        } catch (TimeoutException timeout) {
            step("No settled item link appeared on " + page + " within the bounded listing wait");
            return false;
        }
    }

    private List<?> settleViewport() throws Exception {
        // The first frame allows the wheel scroll and IntersectionObserver to run.
        Thread.sleep(300);
        try {
            return new WebDriverWait(browser(), Duration.ofSeconds(4)).until(driver -> {
                List<?> snapshot = images((JavascriptExecutor) driver);
                return snapshot.stream().map(Map.class::cast).noneMatch(TC70DisplayedImagesTest::pending)
                        ? snapshot : null;
            });
        } catch (TimeoutException timeout) {
            return images((JavascriptExecutor) browser());
        }
    }

    private void verifyBroken(String page, int position, Map<?, ?> image) throws Exception {
        String label = page + " " + image.get("alt") + " (" + image.get("selectedSource") + ")";
        if (broken.contains(label)) {
            return;
        }
        Thread.sleep(500);
        boolean terminal = images((JavascriptExecutor) browser()).stream().map(Map.class::cast)
                .anyMatch(next -> next.get("selectedSource").equals(image.get("selectedSource")) && isBroken(next));
        if (terminal) {
            broken.add(label);
            captureViewport(page + "-terminal-image-" + position + "-" + broken.size());
        }
    }

    private static boolean pending(Map<?, ?> image) {
        return !Boolean.TRUE.equals(image.get("complete")) || String.valueOf(image.get("selectedSource")).isBlank();
    }

    private static boolean isBroken(Map<?, ?> image) {
        return !pending(image) && ((Number) image.get("naturalWidth")).intValue() == 0
                && ((Number) image.get("naturalHeight")).intValue() == 0;
    }

    private static List<?> images(JavascriptExecutor driver) {
        return (List<?>) driver.executeScript("""
                return [...document.images].flatMap(img => {
                  const r = img.getBoundingClientRect(), style = getComputedStyle(img);
                  if (r.width < 2 || r.height < 2 || r.bottom < 2 || r.top > innerHeight - 2
                    || r.right < 2 || r.left > innerWidth - 2 || style.visibility !== 'visible') return [];
                  for (let e = img; e; e = e.parentElement) {
                    const s = getComputedStyle(e);
                    if (s.display === 'none' || Number(s.opacity) === 0 || e.getAttribute('aria-hidden') === 'true') return [];
                    if (e !== img && (/(auto|hidden|scroll|clip)/.test(s.overflowX)
                                 || /(auto|hidden|scroll|clip)/.test(s.overflowY))) {
                      const b = e.getBoundingClientRect();
                      if (r.right <= b.left || r.left >= b.right || r.bottom <= b.top || r.top >= b.bottom) return [];
                    }
                  }
                  const domSource = img.getAttribute('src') || img.getAttribute('srcset') || '';
                  if (!domSource) return [];
                  const recent = performance.getEntriesByName(img.currentSrc).at(-1);
                  const section = img.closest('section, article, footer, nav');
                  const location = section?.querySelector('h1,h2,h3,h4')?.innerText?.trim() ||
                     section?.tagName?.toLowerCase() || 'page';
                  return [{alt: img.alt, domSource, selectedSource: img.currentSrc, complete: img.complete,
                           naturalWidth: img.naturalWidth, naturalHeight: img.naturalHeight,
                           httpStatus: recent?.responseStatus ?? 0, location,
                           viewportTop: Math.round(r.top), scroll: Math.round(scrollY)}];
                });
                """);
    }

    private Object js(String script) throws Exception {
        return ((JavascriptExecutor) browser()).executeScript(script);
    }
}
