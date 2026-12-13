import java.io.IOException;
import java.net.URI;
import java.util.List;
import java.util.Map;
import java.util.Set;

import org.openqa.selenium.By;
import org.openqa.selenium.Dimension;
import org.openqa.selenium.JavascriptExecutor;
import org.openqa.selenium.PageLoadStrategy;
import org.openqa.selenium.TimeoutException;
import org.openqa.selenium.WebDriver;
import org.openqa.selenium.WebElement;
import org.openqa.selenium.chrome.ChromeDriver;
import org.openqa.selenium.chrome.ChromeOptions;
import org.openqa.selenium.interactions.Actions;

/** TC35: use two real links from the homepage header's Latest dropdown. */
public final class TC35HeaderNavigationTest extends AauCase {
    private static final String HOME = "https://www.aau.edu.et/";
    private static final By LATEST = By.xpath("//nav//*[self::button or @role='button'][normalize-space(.)='Latest']");

    @Override protected String caseId() { return "TC35"; }

    @Override protected ChromeDriver createChromeSession(ChromeOptions options) throws IOException {
        options.setPageLoadStrategy(PageLoadStrategy.EAGER);
        return super.createChromeSession(options);
    }

    @Override protected void checkCase() throws Exception {
        WebDriver driver = browser();
        driver.manage().window().setSize(new Dimension(1440, 900));
        for (String name : List.of("News", "Documents")) {
            open(HOME);
            WebElement latest = clickable(LATEST);
            // The desktop Latest menu can open on hover, so look for its real visible link before clicking.
            new Actions(driver).moveToElement(latest).pause(java.time.Duration.ofMillis(350)).perform();
            By option = By.xpath("//nav//a[@href][normalize-space(.)='" + name + "']");
            if (driver.findElements(option).stream().noneMatch(WebElement::isDisplayed)) {
                latest.click();
            }
            WebElement link = waitFor(session -> session.findElements(option).stream()
                    .filter(element -> element.isDisplayed() && element.isEnabled()).findFirst().orElse(null));
            String href = link.getDomProperty("href");
            URI linked = URI.create(href);
            if (!"https".equals(linked.getScheme()) || !Set.of("aau.edu.et", "www.aau.edu.et").contains(linked.getHost())) {
                block("The visible " + name + " dropdown option was not a recorded internal AAU link");
            }
            String file = name.toLowerCase(java.util.Locale.ROOT);
            capturePage(file + "-source");
            step("Select the visible " + name + " link from the homepage header Latest menu: " + href);
            Set<String> originalTabs = driver.getWindowHandles();
            String originalTab = driver.getWindowHandle();
            link.click();
            waitFor(session -> !session.getWindowHandles().equals(originalTabs) || !session.getCurrentUrl().equals(HOME));
            String newTab = driver.getWindowHandles().stream().filter(tab -> !originalTabs.contains(tab)).findFirst().orElse(null);
            if (newTab != null) {
                driver.switchTo().window(newTab);
            }
            // Wait for the relevant destination heading, and keep the actual view if it cannot be confirmed.
            By heading = name.equals("News")
                    ? By.xpath("//*[self::h1 or self::h2][contains(normalize-space(.),'New')]")
                    : By.xpath("//*[self::h1 or self::h2][contains(normalize-space(.),'Document')]");
            try {
                visible(heading);
            } catch (TimeoutException missingHeading) {
                step("The expected " + name + " destination heading could not be found. Saving the landed state.");
            }
            String url = driver.getCurrentUrl();
            String title = driver.getTitle();
            capturePage(file + "-destination");
            @SuppressWarnings("unchecked")
            Map<String, Number> viewport = (Map<String, Number>) ((JavascriptExecutor) driver)
                    .executeScript("return {width:innerWidth,height:innerHeight}");
            environmentDetail("viewportWidth", viewport.get("width"));
            environmentDetail("viewportHeight", viewport.get("height"));
            writeEvidence(file + "-route.txt", "Latest > " + name + "\nLinked URL " + href
                    + "\nDestination URL " + url + "\nDestination title " + title + "\nViewport "
                    + viewport.get("width") + " x " + viewport.get("height") + " CSS pixels\n");
            if (newTab != null) {
                driver.close();
                driver.switchTo().window(originalTab);
            }
        }
        requireEvidenceReview("Compare each recorded header link with its destination URL, title and visible page content.");
    }
}
