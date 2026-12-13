import java.io.IOException;
import java.net.URI;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.Duration;
import java.util.List;
import java.util.Locale;
import java.util.Map;

import org.openqa.selenium.By;
import org.openqa.selenium.Dimension;
import org.openqa.selenium.JavascriptExecutor;
import org.openqa.selenium.Keys;
import org.openqa.selenium.PageLoadStrategy;
import org.openqa.selenium.StaleElementReferenceException;
import org.openqa.selenium.WebDriver;
import org.openqa.selenium.WebElement;
import org.openqa.selenium.chrome.ChromeDriver;
import org.openqa.selenium.chrome.ChromeOptions;
import org.openqa.selenium.firefox.FirefoxDriver;
import org.openqa.selenium.firefox.FirefoxOptions;
import org.openqa.selenium.support.ui.WebDriverWait;

/** We use the same documented public task and measured viewport for each browser or OS run. */
abstract class AauBrowserComparison extends AauCase {
    private static final String HOME = "https://www.aau.edu.et/";
    private static final By HEADER_SEARCH = By.cssSelector("img[src='/images/carbon-search.svg'],button[aria-label*='search' i]");
    private static final By HEADER_INPUT = By.cssSelector("input[placeholder='Search here....']");
    private static final By RESULTS_INPUT = By.cssSelector("input[placeholder='START YOUR SEARCH']");
    private static final By ALL = By.xpath("//button[normalize-space(.)='All']");
    private static final By CARDS = By.cssSelector("div.listOfResult div.announcement a.title");

    @Override protected ChromeDriver createChromeSession(ChromeOptions options) throws IOException {
        // Our explicit waits check the task controls without waiting for unrelated page assets.
        options.setPageLoadStrategy(PageLoadStrategy.EAGER);
        return super.createChromeSession(options);
    }

    @Override protected FirefoxDriver createFirefoxSession(FirefoxOptions options) throws IOException {
        // Wait for the controls we use instead of the final unrelated asset. The driver uses a fresh disposable profile.
        options.setPageLoadStrategy(PageLoadStrategy.EAGER);
        return super.createFirefoxSession(options);
    }

    final void compareWindowsBrowsers(boolean search) throws IOException {
        if (!System.getProperty("os.name").toLowerCase(Locale.ROOT).contains("windows 11")) {
            block("Our comparison needs an actual Windows 11 host");
        }
        captureComparisonTask(search);
        requireEvidenceReview("Compare the selected action and displayed result across the saved Chrome and Firefox browser attempts.");
    }

    final void compareOperatingSystems(boolean search) throws IOException {
        String variant = System.getProperty("aau.portability.variant", "comparison");
        if (variant.equals("arch")) {
            Path release = Path.of("/etc/os-release");
            boolean arch = System.getProperty("os.name").equals("Linux") && Files.isRegularFile(release)
                    && Files.readAllLines(release).stream().anyMatch(line -> line.matches("ID=(arch|\"arch\")"));
            if (!arch) {
                block("Our Arch comparison needs an identified Arch Linux runtime");
            }
        } else if (variant.equals("windows11")) {
            if (!System.getProperty("os.name").toLowerCase(Locale.ROOT).contains("windows 11")) {
                block("Our Windows comparison needs an actual Windows 11 runtime");
            }
        } else {
            block("Select the Arch Linux or Windows 11 variant for our portability comparison");
        }
        captureComparisonTask(search);
        requireEvidenceReview("Compare the selected action and displayed result across our saved Windows 11 and Arch Linux Chrome runs.");
    }

    private void captureComparisonTask(boolean search) throws IOException {
        WebDriver driver = browser();
        prepareComparableViewport(driver);
        open(HOME);
        farWait(driver).until(current -> shown(current, By.xpath("//button[normalize-space(.)='Latest']"))
                .stream().findFirst().orElse(null));
        capturePage("homepage");
        if (search) {
            compareLibrarySearch(driver);
        } else {
            compareDocumentsLink(driver);
        }
    }

    private void prepareComparableViewport(WebDriver driver) throws IOException {
        driver.manage().window().setSize(new Dimension(1440, 900));
        // Match the measured viewport, because the browsers have different outer window borders.
        for (int adjustment = 0; adjustment < 3; adjustment++) {
            List<?> viewport = (List<?>) script(driver, "return [innerWidth,innerHeight]");
            int width = ((Number) viewport.get(0)).intValue();
            int height = ((Number) viewport.get(1)).intValue();
            if (width == 1422 && height == 748) break;
            Dimension window = driver.manage().window().getSize();
            driver.manage().window().setSize(new Dimension(window.width + 1422 - width, window.height + 748 - height));
        }
        String viewport = String.valueOf(script(driver, "return innerWidth+'x'+innerHeight"));
        if (!"1422x748".equals(viewport) && driver instanceof ChromeDriver chrome) {
            // Our desktop comparison uses CSS pixels even if a host constrains the outer window.
            chrome.executeCdpCommand("Emulation.setDeviceMetricsOverride",
                    Map.of("width", 1422, "height", 748, "deviceScaleFactor", 1, "mobile", false));
            viewport = String.valueOf(script(driver, "return innerWidth+'x'+innerHeight"));
        }
        environmentDetail("viewport", viewport);
        environmentDetail("pageLoadStrategy", "eager");
        writeEvidence("baseline-viewport.txt", String.valueOf(script(driver, """
                return JSON.stringify({width:innerWidth,height:innerHeight,devicePixelRatio,navigatorOnline:navigator.onLine});
                """)));
        if (!"1422x748".equals(viewport)) {
            block("Our browser could not match the recorded 1422 x 748 CSS-pixel comparison viewport");
        }
        step("Matched the 1422 x 748 CSS-pixel desktop viewport before opening the homepage");
    }

    private void compareDocumentsLink(WebDriver driver) throws IOException {
        // Each browser selects the same public Documents footer link and retains its intended address.
        WebElement link = farWait(driver).until(current -> shown(current, By.linkText("Documents")).stream()
                .filter(element -> (HOME + "documents").equals(element.getDomProperty("href")))
                .findFirst().orElse(null));
        String intended = link.getDomProperty("href");
        script(driver, "arguments[0].scrollIntoView({block:'center'})", link);
        capturePage("documents-source-link");
        step("Click the homepage Documents link targeting " + intended);
        link.click();
        farWait(driver).until(current -> "/documents".equals(URI.create(current.getCurrentUrl()).getPath()));
        visible(By.xpath("//*[self::h1 or self::h2][normalize-space(.)='Documents']"));
        capturePage("documents");
        writeEvidence("documents-navigation.txt", "Selected Documents link " + intended + "\nFinal address "
                + driver.getCurrentUrl() + "\nTitle " + driver.getTitle() + "\n");
    }

    private void compareLibrarySearch(WebDriver driver) throws IOException {
        // Our matched data are the header query library and the All category on Global Search.
        clickable(HEADER_SEARCH).click();
        WebElement input = farWait(driver).until(current -> shown(current, HEADER_INPUT).stream()
                .filter(field -> field.getRect().getWidth() > 100).findFirst().orElse(null));
        input.sendKeys("library");
        step("Submit the public library query from the home header search");
        input.sendKeys(Keys.ENTER);
        farWait(driver).until(current -> "/globalsearch".equals(URI.create(current.getCurrentUrl()).getPath()));
        // Our result controls mount after the public route changes, so we wait for them explicitly.
        WebElement resultsInput = farWait(driver).until(current -> shown(current, RESULTS_INPUT)
                .stream().findFirst().orElse(null));
        WebElement all = farWait(driver).until(current -> shown(current, ALL).stream().findFirst().orElse(null));
        if (!allSelected(all)) all.click();
        List<WebElement> relevant = farWait(driver).until(current -> {
            List<WebElement> matches = shown(current, CARDS).stream().filter(link ->
                    link.getText().toLowerCase(Locale.ROOT).contains("library")).toList();
            return matches.isEmpty() ? null : matches;
        });
        capturePage("library-all");
        writeEvidence("library-all-scoped-result.txt", "Page " + driver.getCurrentUrl().split("[?#]", 2)[0]
                + "\nKeyword " + resultsInput.getDomProperty("value") + "\nAll selected " + allSelected(visible(ALL))
                + "\nDisplayed cards " + shown(driver, CARDS).size() + "\nRelevant headlines "
                + relevant.stream().map(WebElement::getText).toList() + "\n");
    }

    private static boolean allSelected(WebElement control) {
        return "true".equals(control.getDomAttribute("aria-selected"))
                || "true".equals(control.getDomAttribute("aria-pressed"))
                || String.valueOf(control.getDomAttribute("class")).contains("border-black");
    }

    private static List<WebElement> shown(WebDriver driver, By selector) {
        return driver.findElements(selector).stream().filter(WebElement::isDisplayed).toList();
    }

    private static WebDriverWait farWait(WebDriver driver) {
        WebDriverWait wait = new WebDriverWait(driver, Duration.ofSeconds(30));
        wait.ignoring(StaleElementReferenceException.class);
        return wait;
    }

    private static Object script(WebDriver driver, String code, Object... args) {
        return ((JavascriptExecutor) driver).executeScript(code, args);
    }
}
