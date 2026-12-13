import java.io.IOException;
import java.time.Duration;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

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
import org.openqa.selenium.support.ui.WebDriverWait;

/** TC69 checks what the browser exposes for the visible search and signed-out login controls. */
public final class TC69AccessibleFormControlNamesTest extends AauCase {
    private static final By SEARCH_FIELD = By.cssSelector("input[placeholder='Search here....'], input[type=search]");
    private static final By SEARCH_OPENER = By.cssSelector(
            "img[src='/images/carbon-search.svg'], button[aria-label*='search' i]");

    private final StringBuilder evidence = new StringBuilder();
    private final StringBuilder clickOwners = new StringBuilder();
    private final List<String> issues = new ArrayList<>();

    @Override
    protected String caseId() {
        return "TC69";
    }

    @Override
    protected ChromeDriver createChromeSession(ChromeOptions options) throws IOException {
        // The audit needs the hydrated search controls, not completion of
        // unrelated home-page assets. The control waits still run after navigation.
        options.setPageLoadStrategy(PageLoadStrategy.EAGER);
        return super.createChromeSession(options);
    }

    @Override
    protected void checkCase() throws Exception {
        browser().manage().window().setSize(new Dimension(1440, 900));
        environmentDetail("pageLoadStrategy", "eager");
        try {
            inspectSearch();
            if (issues.isEmpty()) {
                inspectLogin();
            } else {
                step("The original TC69 attempt-2 already records names for the signed-out login controls. "
                        + "This targeted attempt established the missing search evidence.");
            }
        } finally {
            writeEvidence("accessible-control-names.txt", evidence.toString());
            writeEvidence("search-click-owners.txt", clickOwners.toString());
        }
        expect(issues.isEmpty(), "understandable names and appropriate roles for the selected controls",
                issues.isEmpty() ? "all selected controls expose a matching named role" : String.join(". ", issues));
        completeAssessment();
    }

    private void inspectSearch() throws Exception {
        open("https://www.aau.edu.et/");
        viewport("Homepage");
        // The first icon opens the panel. Record its clickable ancestor if it has one.
        WebElement opener = clickable(SEARCH_OPENER);
        control("Header magnifier which opens search", opener, "search");
        captureViewport("search-closed");
        clickWithTrace("Open search", opener);
        WebElement input = waitFor(driver -> driver.findElements(SEARCH_FIELD).stream()
                .filter(WebElement::isDisplayed).filter(field -> field.getRect().getWidth() > 150).findFirst().orElse(null));
        captureViewport("search-expanded-initial");
        String role = field("Search input", input, "search");
        if (!role.equals("textbox") && !role.equals("searchbox") && !role.equals("combobox")) {
            issues.add("Search input exposes role " + role);
        }

        // The X is at the right edge of the same field. Scope by visible geometry
        // so an unrelated close icon elsewhere on the page cannot count as evidence.
        WebElement close;
        try {
            close = new WebDriverWait(browser(), Duration.ofSeconds(35)).until(driver ->
                    adjoiningIcon(driver, input, true) != null ? adjoiningIcon(driver, input, false) : null);
        } catch (TimeoutException unresolved) {
            captureViewport("search-expanded-icons-unconfirmed");
            saveRightEdgeGeometry(input);
            block("The expanded search field appeared, but its leading and trailing icons could not both be confirmed as rendered");
            throw unresolved;
        }
        saveRightEdgeGeometry(input);
        captureViewport("search-expanded-full-icons");
        WebElement leading = adjoiningIcon(browser(), input, true);
        if (leading != null) {
            observation("Leading magnifier inside the expanded field", leading);
        }
        control("Visible X which closes search", close, "close", "dismiss", "hide");
        clickWithTrace("Dismiss search", close);
        waitFor(driver -> driver.findElements(SEARCH_FIELD).stream()
                .noneMatch(field -> field.isDisplayed() && field.getRect().getWidth() > 150));
        captureViewport("search-dismissed");
        step("Clicked the displayed magnifier and X. The search field appeared and then disappeared.");
    }

    private void saveRightEdgeGeometry(WebElement input) throws IOException {
        String json = String.valueOf(javascript(browser(), """
                const field = arguments[0].getBoundingClientRect();
                const x = Math.min(innerWidth - 10, field.right + 14), y = field.top + field.height / 2;
                function info(e) {const b=e.getBoundingClientRect(), s=getComputedStyle(e);
                  return {tag:e.tagName, html:e.outerHTML.slice(0,400), opacity:s.opacity, pointerEvents:s.pointerEvents,
                    box:{x:b.x,y:b.y,width:b.width,height:b.height}};}
                return JSON.stringify({field:{x:field.x,y:field.y,width:field.width,height:field.height}, x,y,
                    rightEdge:document.elementsFromPoint(x,y).slice(0,12).map(info),
                    nearbyIcons:[...document.querySelectorAll('nav svg,nav img,nav button')]
                      .filter(e => {const b=e.getBoundingClientRect();return b.y<field.bottom && b.bottom>field.y;}).map(info)});
                """, input));
        writeEvidence("search-expanded-geometry.json", json);
    }

    private void inspectLogin() throws Exception {
        open("https://portal.aau.edu.et/");
        viewport("Portal");
        WebElement password = visible(By.cssSelector("input[type=password]"));
        WebElement form = password.findElement(By.xpath("ancestor::form[1]"));
        WebElement username = form.findElements(By.cssSelector("input[type=text], input[autocomplete=username]"))
                .stream().filter(WebElement::isDisplayed).findFirst().orElseThrow();
        WebElement login = form.findElements(By.cssSelector("input[type=submit], button"))
                .stream().filter(WebElement::isDisplayed)
                .filter(element -> element.getAccessibleName().toLowerCase(Locale.ROOT).contains("login"))
                .findFirst().orElseThrow();
        field("Username field", username, "user");
        field("Password field", password, "password");
        control("Login button", login, "login", "log in", "sign in");
        captureViewport("public-login-form");
        step("Read the public login controls without entering credentials or submitting the form.");
    }

    private String field(String label, WebElement element, String wanted) {
        observation(label, element);
        if (!element.getAccessibleName().toLowerCase(Locale.ROOT).contains(wanted)) {
            issues.add(label + " exposes name " + shown(element.getAccessibleName()));
        }
        return element.getAriaRole();
    }

    private WebElement control(String label, WebElement icon, String... wanted) {
        // Inspect the visible artwork and every nearby wrapper. Click ownership
        // may belong to a plain HTML wrapper around a decorative SVG.
        @SuppressWarnings("unchecked")
        List<WebElement> chain = (List<WebElement>) javascript(browserUnchecked(), """
                const chain = [];
                for (let e = arguments[0]; e && chain.length < 10; e = e.parentElement) {
                  chain.push(e);
                  if (e.matches('nav,header,form')) break;
                }
                return chain;
                """, icon);
        clickOwners.append(label).append(" ancestors from artwork outward\n");
        for (WebElement element : chain) {
            clickOwners.append(element.getTagName()).append(" | ")
                .append(javascript(browserUnchecked(), """
                    const e = arguments[0], cls = typeof e.className === 'string' ? e.className : e.className.baseVal;
                    const key=Object.getOwnPropertyNames(e).find(k=>k.startsWith('__reactProps$'));
                    return ['class=' + (cls || ''), 'tabIndex=' + (e.tabIndex ?? ''), 'onclick=' + typeof e.onclick,
                      'reactOnClick=' + (key && typeof e[key]?.onClick === 'function'),
                      'aria-label=' + (e.getAttribute('aria-label') || ''), 'id=' + e.id].join(' | ');
                    """, element)).append(" | computed role=").append(shown(element.getAriaRole()))
                .append(" | computed name=").append(shown(element.getAccessibleName())).append('\n');
        }
        WebElement component = (WebElement) javascript(browserUnchecked(), """
                return arguments[0].find(e => {
                    const key=Object.getOwnPropertyNames(e).find(k=>k.startsWith('__reactProps$'));
                    return e.matches('button,a[href],[role=button]') || typeof e.onclick === 'function'
                        || !!(key && typeof e[key]?.onClick === 'function');
                  })
                  || arguments[0].find(e => e.matches('[tabindex]')) || arguments[0][0];
                """, chain);
        observation(label, component);
        if (!icon.equals(component)) {
            observation(label + " artwork", icon);
        }
        boolean named = List.of(wanted).stream().anyMatch(
                term -> component.getAccessibleName().toLowerCase(Locale.ROOT).contains(term));
        if (!named) {
            issues.add(label + " exposes name " + shown(component.getAccessibleName()));
        }
        if (!List.of("button", "link").contains(component.getAriaRole())) {
            issues.add(label + " exposes role " + shown(component.getAriaRole()));
        }
        return component;
    }

    private void clickWithTrace(String label, WebElement owner) throws Exception {
        // Record the browser event's composed path separately from the role/name
        // inspection, then use the ordinary Selenium pointer click.
        javascript(browser(), """
                window.aauClickPath = [];
                document.addEventListener('click', event => {
                  const path = event.composedPath().filter(e => e instanceof Element).slice(0, 10).map(e => {
                    const key=Object.getOwnPropertyNames(e).find(k=>k.startsWith('__reactProps$'));
                    return {tag:e.tagName,id:e.id,className:e.getAttribute('class'),handler:typeof e.onclick,
                      reactOnClick:!!(key && typeof e[key]?.onClick === 'function'),role:e.getAttribute('role'),
                      label:e.getAttribute('aria-label'),tabindex:e.getAttribute('tabindex')};
                  });
                  window.aauClickPath = {trusted:event.isTrusted,pointerType:event.pointerType,x:event.clientX,y:event.clientY,path};
                }, {capture:true, once:true});
                """);
        new Actions(browser()).moveToElement(owner).click().perform();
        clickOwners.append(label).append(" actual pointer event path ")
                .append(javascript(browser(), "return JSON.stringify(window.aauClickPath || []);")).append('\n');
    }

    private void viewport(String label) throws Exception {
        String dimensions = String.valueOf(javascript(browser(), "return innerWidth + ' × ' + innerHeight + ' CSS px';"));
        environmentDetail("viewport", dimensions);
        evidence.append(label).append(" viewport ").append(dimensions).append('\n');
    }

    private void observation(String label, WebElement element) {
        evidence.append(label).append(" | tag=").append(element.getTagName())
                .append(" | role=").append(shown(element.getAriaRole()))
                .append(" | name=").append(shown(element.getAccessibleName()))
                .append(" | aria-label=").append(shown(element.getDomAttribute("aria-label")))
                .append(" | alt=").append(shown(element.getDomAttribute("alt")))
                .append(" | title=").append(shown(element.getDomAttribute("title")))
                .append(" | tabindex=").append(shown(element.getDomAttribute("tabindex"))).append('\n');
    }

    private WebElement adjoiningIcon(WebDriver driver, WebElement input, boolean leading) {
        return (WebElement) javascript(driver, """
                const input = arguments[0], leading = arguments[1], field = input.getBoundingClientRect();
                const y = field.top + field.height / 2, x = leading ? field.left : field.right;
                let parent = input.parentElement;
                for (let level = 0; parent && level < 4; ++level, parent = parent.parentElement) {
                  const icons = [...parent.querySelectorAll('button, [role=button], svg, img, span')]
                    .filter(e => !e.contains(input))
                    .filter(e => {
                      const r = e.getBoundingClientRect(), s = getComputedStyle(e);
                      const cx = (r.left + r.right) / 2;
                      // The original magnifier remains under the panel at the
                      // X's position with opacity zero. Only sample the top hit.
                      for (let node = e; node && node !== parent; node = node.parentElement) {
                        if (Number(getComputedStyle(node).opacity) < .2) return false;
                      }
                      const hit = document.elementFromPoint(cx, y);
                      return r.width >= 7 && r.width <= 55 && r.height >= 7 && r.height <= 55
                        && r.top <= y && y <= r.bottom && Math.abs(cx - x) <= 50
                        && s.visibility === 'visible' && s.display !== 'none'
                        && (e.tagName.toLowerCase() !== 'img' || (e.complete && e.naturalWidth > 0))
                        && (e.tagName.toLowerCase() !== 'svg' || Boolean(e.querySelector('path,line,polyline,circle,use')))
                        && hit && (hit === e || e.contains(hit) || hit.contains(e))
                        && (e.tagName.toLowerCase() !== 'span' || e.querySelector('svg,img'));
                    })
                    .sort((a, b) => score(b) - score(a));
                  if (icons.length) return icons[0];
                  function score(e) {
                    const tag = e.tagName.toLowerCase();
                    return (tag === 'button' || e.getAttribute('role') === 'button') ? 3
                      : (tag === 'svg' || tag === 'img') ? 2 : 1;
                  }
                }
                return null;
                """, input, leading);
    }

    private WebDriver browserUnchecked() {
        try {
            return browser();
        } catch (java.io.IOException error) {
            throw new IllegalStateException("The active browser was unavailable", error);
        }
    }

    private static Object javascript(WebDriver driver, String script, Object... arguments) {
        return ((JavascriptExecutor) driver).executeScript(script, arguments);
    }

    private static String shown(String value) {
        return value == null || value.isBlank() ? "[empty]" : '"' + value.strip() + '"';
    }
}
