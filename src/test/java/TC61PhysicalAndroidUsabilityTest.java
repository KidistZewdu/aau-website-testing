import java.io.IOException;
import java.io.OutputStream;
import java.net.URI;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.Duration;
import java.util.ArrayList;
import java.util.List;
import java.util.Set;
import java.util.concurrent.ExecutionException;
import java.util.concurrent.FutureTask;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.TimeoutException;
import java.util.regex.Pattern;

import org.openqa.selenium.By;
import org.openqa.selenium.JavascriptExecutor;
import org.openqa.selenium.WebDriver;
import org.openqa.selenium.WebDriverException;
import org.openqa.selenium.WebElement;
import org.openqa.selenium.WindowType;
import org.openqa.selenium.chrome.ChromeDriver;
import org.openqa.selenium.chrome.ChromeDriverService;
import org.openqa.selenium.chrome.ChromeOptions;
import org.openqa.selenium.interactions.Interactive;
import org.openqa.selenium.interactions.PointerInput;
import org.openqa.selenium.interactions.Sequence;
import org.testng.SkipException;

/**
 * TC61 / TS16. Check homepage layout and touch navigation in Chrome on a physical Android phone.
 * Preconditions: an authorized physical phone, already-running Chrome, ADB and a compatible ChromeDriver.
 * Use the visible mobile menu and one public AAU page. Never read or navigate pre-existing tabs.
 * Save images and viewport metrics from the AAU test tab for readability review.
 * Close only the test tab and detach the driver. The attached Chrome app retains its data and tabs.
 */
public final class TC61PhysicalAndroidUsabilityTest extends AauCase {
    private static final String HOME = "https://www.aau.edu.et/";
    private static final String PACKAGE = "com.android.chrome";
    private static final By MENU = By.cssSelector("button[aria-label*='menu' i],button[title*='menu' i],"
        + "button[aria-controls*='mobile' i],button[aria-controls*='navigation' i],header button:has(img[alt*='menu' i])");
    private static final By MOBILE_LINKS = By.cssSelector("a[href]");
    private static final By LATEST = By.xpath("//*[normalize-space(.)='Latest' and not(.//*[normalize-space(.)='Latest'])]");
    private static final Pattern CHROME_VERSION = Pattern.compile("(?m)^\\s*versionName=([0-9.]+)\\s*$");
    private static final Pattern DRIVER_VERSION = Pattern.compile("ChromeDriver ([0-9.]+)");
    private static final Set<String> PUBLIC_SECTIONS = Set.of("announcements", "news", "about", "history", "contactus",
        "offices", "services", "academics", "programs", "research", "archives", "events", "documents", "emergencyservices",
        "admission", "libraries", "library", "calendar", "departments", "institutes", "colleges", "life-at-aau");

    private String serial;
    private Path driverExecutable;
    private String priorTab;
    private String testTab;

    @Override
    protected String caseId() {
        return "TC61";
    }

    @Override
    protected boolean includeExceptionDetails() {
        // Driver diagnostic messages can contain the device serial and existing tab identifiers.
        return false;
    }

    @Override
    protected void checkCase() throws Exception {
        verifyPhysicalPhone();
        open(HOME);
        guardPublicTab(browser());
        long touchPoints = ((Number) script().executeScript("return navigator.maxTouchPoints")).longValue();
        if (touchPoints < 1) {
            block("The attached browser did not report a touch-capable viewport");
        }
        dimensions("android-home");
        capturePage("android-home");
        WebElement menu = waitFor(this::mobileMenu);
        step("Identified the visible mobile menu control as " + menu.getTagName()
            + "; accessible name [" + menu.getAccessibleName() + "]");

        Set<String> originalVisibleRoutes = Set.copyOf(browser().findElements(MOBILE_LINKS).stream()
            .filter(WebElement::isDisplayed).map(link -> link.getAttribute("href")).filter(link -> link != null).toList());
        script().executeScript("""
            window.aauObservedTouch = '';
            window.addEventListener('pointerdown', event => {
              window.aauObservedTouch = event.isTrusted ? event.pointerType : 'untrusted';
            }, {capture:true, once:true, passive:true});
            """);
        touch(menu, "mobile menu control");
        String actualTouch = String.valueOf(script().executeScript("return window.aauObservedTouch"));
        if (!"touch".equals(actualTouch)) {
            block("The Android browser did not confirm a trusted touch event on the menu interaction");
        }
        step("Android browser reported a trusted pointerdown event with pointer type touch");

        // Wait for a public navigation link, or expose the Latest submenu if the drawer uses groups.
        WebElement revealed = waitFor(session -> {
            WebElement direct = publicMenuLink(session, originalVisibleRoutes);
            return direct == null ? session.findElements(LATEST).stream().filter(WebElement::isDisplayed).findFirst().orElse(null) : direct;
        });
        capturePage("android-menu-open");
        WebElement choice = revealed;
        if (!publicAauUrl(revealed.getAttribute("href")) || !isPublicNavigationLink(revealed)) {
            List<?> points = (List<?>) script().executeScript("const r=arguments[0].getBoundingClientRect();return [innerWidth-45,(r.top+r.bottom)/2];", revealed);
            touchAt(((Number) points.get(0)).intValue(), ((Number) points.get(1)).intValue(), "Latest disclosure arrow");
            choice = waitFor(session -> publicMenuLink(session, originalVisibleRoutes));
            capturePage("android-latest-menu-open");
        }
        String expectedPath = URI.create(choice.getAttribute("href")).getPath();
        String label = choice.getText().strip();
        touch(choice, "public menu link " + label);

        waitFor(session -> HOME.equals(session.getCurrentUrl()) ? null : Boolean.TRUE);
        guardPublicTab(browser());
        String actualPath = URI.create(browser().getCurrentUrl()).getPath();
        waitFor(session -> ((JavascriptExecutor) session).executeScript("return document.readyState").equals("complete"));
        dimensions("android-destination");
        capturePage("android-destination");
        expect(normalizePath(expectedPath).equals(normalizePath(actualPath)),
            "touch navigation to selected public page " + expectedPath, "scoped destination " + actualPath);
        requireEvidenceReview("Inspect Android homepage, open menu and destination images for readable text, actionable touch controls, and major clipping, overlap or horizontal scrolling. Confirm the destination presents the selected public page rather than an error.");
    }

    @Override
    protected ChromeDriver createChromeSession(ChromeOptions desktopOptions) {
        ChromeOptions android = new ChromeOptions();
        android.setExperimentalOption("androidPackage", PACKAGE);
        android.setExperimentalOption("androidUseRunningApp", true);
        android.setExperimentalOption("androidDeviceSerial", serial);
        ChromeDriverService service = new ChromeDriverService.Builder().usingDriverExecutable(driverExecutable.toFile())
            .withLogOutput(OutputStream.nullOutputStream()).build();

        ChromeDriver session = null;
        try {
            session = new ChromeDriver(service, android);
            priorTab = session.getWindowHandle();
            Set<String> priorTabs = Set.copyOf(session.getWindowHandles());
            session.switchTo().newWindow(WindowType.TAB);
            String candidate = session.getWindowHandle();
            if (priorTabs.contains(candidate)) {
                throw new SkipException("Android Chrome did not create a separate test tab");
            }
            testTab = candidate;
            return session;
        } catch (WebDriverException | SkipException error) {
            if (session != null) {
                closeBrowserSession(session);
            } else {
                service.stop();
            }
            throw new SkipException("Could not attach to running Android Chrome and open a separate test tab ("
                + error.getClass().getSimpleName() + ")");
        }
    }

    @Override
    protected String closeBrowserSession(WebDriver session) {
        String outcome = "No verified case tab to close";
        try {
            Set<String> tabs = session.getWindowHandles();
            if (testTab != null && tabs.contains(testTab)) {
                session.switchTo().window(testTab);
                session.close();
                outcome = "Closed the Android test tab";
            }
            if (priorTab != null && session.getWindowHandles().contains(priorTab)) {
                session.switchTo().window(priorTab);
            }
        } catch (WebDriverException error) {
            outcome += "; tab cleanup encountered " + error.getClass().getSimpleName();
        }
        try {
            // Attached ChromeDriver releases ADB forwarding; it did not launch the app.
            session.quit();
            return outcome + "; detached from running Android Chrome";
        } catch (WebDriverException error) {
            return outcome + "; driver detach encountered " + error.getClass().getSimpleName();
        }
    }

    @Override
    protected boolean permitsPageEvidence(WebDriver session) {
        return testTab != null && testTab.equals(session.getWindowHandle()) && publicAauUrl(session.getCurrentUrl());
    }

    private void verifyPhysicalPhone() throws Exception {
        Path adb = requiredFile("AAU_ANDROID_ADB", "Android SDK platform-tools adb executable");
        driverExecutable = requiredFile("AAU_ANDROID_CHROMEDRIVER", "compatible ChromeDriver executable");
        serial = System.getenv("AAU_ANDROID_SERIAL");
        if (serial == null || !serial.matches("[a-zA-Z0-9._:-]+")) {
            block("No explicitly selected authorized Android device is configured");
        }
        if (!adb(adb, "get-state").equals("device") || serial.startsWith("emulator-")
            || adb(adb, "shell", "getprop", "ro.kernel.qemu").equals("1")
            || adb(adb, "shell", "getprop", "ro.boot.qemu").equals("1")) {
            block("The selected Android environment could not be verified as a connected physical phone");
        }
        String model = adb(adb, "shell", "getprop", "ro.product.model");
        String manufacturer = adb(adb, "shell", "getprop", "ro.product.manufacturer");
        String version = adb(adb, "shell", "getprop", "ro.build.version.release");
        if (model.isBlank() || version.isBlank()) {
            block("ADB could not identify the physical phone model and Android release");
        }
        String chrome = parsedVersion(CHROME_VERSION, adb(adb, "shell", "dumpsys", "package", PACKAGE));
        String chromeDriver = parsedVersion(DRIVER_VERSION, command(List.of(driverExecutable.toString(), "--version")));
        if (chrome.isEmpty() || chromeDriver.isEmpty() || !buildVersion(chrome).equals(buildVersion(chromeDriver))) {
            block("Android Chrome and the configured ChromeDriver do not have the same major.minor.build version");
        }
        if (!adb(adb, "shell", "pidof", PACKAGE).matches("[0-9 ]+")) {
            block("Chrome must already be running on the selected Android phone");
        }
        String host = System.getProperty("aau.os.detail", System.getProperty("os.name") + " " + System.getProperty("os.version"));
        environmentDetail("hostOs", host);
        environmentDetail("os", "Android " + version);
        environmentDetail("deviceModel", manufacturer + " " + model);
        environmentDetail("deviceType", "Physical phone verified by ADB");
        environmentDetail("headless", false);
        environmentDetail("androidChromeVersion", chrome);
        environmentDetail("androidChromeDriverVersion", chromeDriver);
        writeEvidence("physical-device.txt", "Physical phone " + manufacturer + " " + model + "\nAndroid " + version
            + "\nChrome " + chrome + "\nChromeDriver " + chromeDriver + "\nHost " + host
            + "\nADB authenticated physical-device connection. Chrome is already running. No emulation or device resizing.");
        step("Attaching to running Chrome on the verified Android phone in one separate test tab");
    }

    private Path requiredFile(String variable, String purpose) {
        String value = System.getenv(variable);
        if (value == null || value.isBlank() || !Files.isRegularFile(Path.of(value))) {
            block("The " + purpose + " is unavailable. Configure " + variable);
        }
        return Path.of(value);
    }

    private String adb(Path executable, String... arguments) throws Exception {
        List<String> invocation = new ArrayList<>(List.of(executable.toString(), "-s", serial));
        invocation.addAll(List.of(arguments));
        return command(invocation);
    }

    private String command(List<String> invocation) throws IOException, InterruptedException {
        Process child = new ProcessBuilder(invocation).redirectErrorStream(true).start();
        FutureTask<String> read = new FutureTask<>(() -> new String(child.getInputStream().readAllBytes(), StandardCharsets.UTF_8));
        Thread.ofVirtual().start(read);
        try {
            if (!child.waitFor(8, TimeUnit.SECONDS) || child.exitValue() != 0) {
                block("The ADB or ChromeDriver prerequisite check did not complete successfully");
            }
            return read.get(2, TimeUnit.SECONDS).strip();
        } catch (ExecutionException | TimeoutException error) {
            throw new IOException("Could not read the tool prerequisite result", error);
        } finally {
            if (child.isAlive()) {
                child.destroyForcibly();
            }
        }
    }

    private String parsedVersion(Pattern pattern, String toolOutput) {
        var match = pattern.matcher(toolOutput);
        return match.find() ? match.group(1) : "";
    }

    private String buildVersion(String version) {
        return version.replaceFirst("\\.[0-9]+$", "");
    }

    private boolean publicAauUrl(String url) {
        if (url == null || url.isBlank()) {
            return false;
        }
        URI location = URI.create(url);
        return "https".equals(location.getScheme()) && "www.aau.edu.et".equals(location.getHost())
            && location.getRawUserInfo() == null && location.getPort() == -1;
    }

    private boolean isPublicNavigationLink(WebElement link) {
        String href = link.getAttribute("href");
        String target = link.getDomAttribute("target");
        if (href == null || !publicAauUrl(href) || link.getText().isBlank() || (target != null && !target.isBlank() && !target.equals("_self"))) {
            return false;
        }
        URI address = URI.create(href);
        String route = normalizePath(address.getPath());
        return route.length() > 1 && address.getQuery() == null && address.getFragment() == null
            && PUBLIC_SECTIONS.contains(route.substring(1).split("/", 2)[0]);
    }

    private WebElement publicMenuLink(WebDriver session, Set<String> originalVisibleRoutes) {
        return session.findElements(MOBILE_LINKS).stream().filter(WebElement::isDisplayed)
            .filter(link -> link.getText().strip().matches("(?i)News|Announcements"))
            .filter(this::isPublicNavigationLink)
            .filter(link -> !originalVisibleRoutes.contains(link.getAttribute("href")))
            .findFirst().orElse(null);
    }

    private WebElement mobileMenu(WebDriver session) {
        WebElement named = session.findElements(MENU).stream().filter(WebElement::isDisplayed).findFirst().orElse(null);
        if (named != null) {
            return named;
        }
        // The responsive header can expose the hamburger as an unlabeled image or SVG.
        return (WebElement) ((JavascriptExecutor) session).executeScript("""
            const candidates = [...document.querySelectorAll('svg, img, [class*=hamburger i]')].filter(icon => {
              const bounds = icon.getBoundingClientRect();
              if (bounds.left < innerWidth * .68 || bounds.top < 0 || bounds.top > 80 ||
                  bounds.width < 12 || bounds.width > 64 || bounds.height < 10 || bounds.height > 64) return false;
              const hit = document.elementFromPoint(bounds.left + bounds.width / 2, bounds.top + bounds.height / 2);
              if (!hit || !icon.contains(hit)) return false;
              const descriptor = [icon.getAttribute('src'), icon.getAttribute('alt'), icon.getAttribute('class'),
                  icon.getAttribute('data-icon'), icon.getAttribute('aria-label')].join(' ');
              if (/menu|hamburger|equiv|format.align/i.test(descriptor)) return true;
              const pathData = [...icon.querySelectorAll('path')].map(path => path.getAttribute('d') || '').join(' ');
              const horizontalPaths = (pathData.match(/[hH]\\s*-?\\d/g) || []).length;
              const horizontalLines = [...icon.querySelectorAll('line')].filter(line =>
                  line.getAttribute('y1') === line.getAttribute('y2') && line.getAttribute('x1') !== line.getAttribute('x2')).length;
              return horizontalPaths >= 3 || horizontalLines >= 3;
            });
            if (candidates.length === 1) return candidates[0];
            // Attempt-2 shows the unlabeled three-bar control near x348, y28 at 384 CSS pixels.
            if (innerWidth < 360 || innerWidth > 430) return null;
            const hit = document.elementFromPoint(innerWidth - 36, 28);
            return hit?.closest('button,[role=button]') || hit?.closest('svg,img') || null;
            """);
    }

    private String normalizePath(String path) {
        return path.length() > 1 ? path.replaceFirst("/+$", "") : path;
    }

    private void guardPublicTab(WebDriver session) {
        if (!permitsPageEvidence(session)) {
            block("The browser did not remain on the dedicated public AAU test tab");
        }
    }

    private JavascriptExecutor script() throws IOException {
        return (JavascriptExecutor) browser();
    }

    private void touch(WebElement element, String action) throws IOException {
        guardPublicTab(browser());
        Object point = script().executeScript("""
            const element = arguments[0];
            element.scrollIntoView({block:'center', inline:'center', behavior:'instant'});
            const rect = element.getBoundingClientRect();
            const x = Math.floor((Math.max(0,rect.left) + Math.min(window.innerWidth,rect.right))/2);
            const y = Math.floor((Math.max(0,rect.top) + Math.min(window.innerHeight,rect.bottom))/2);
            const hit = document.elementFromPoint(x,y);
            return hit && element.contains(hit) ? [x,y] : null;
            """, element);
        if (!(point instanceof List<?> values) || values.size() != 2) {
            block("A visible unobstructed touch target could not be identified for " + action);
        }
        List<?> pixels = (List<?>) point;
        int x = ((Number) pixels.get(0)).intValue();
        int y = ((Number) pixels.get(1)).intValue();
        touchAt(x, y, action);
    }

    private void touchAt(int x, int y, String action) throws IOException {
        guardPublicTab(browser());
        PointerInput finger = new PointerInput(PointerInput.Kind.TOUCH, "aau-finger");
        Sequence tap = new Sequence(finger, 0);
        tap.addAction(finger.createPointerMove(Duration.ZERO, PointerInput.Origin.viewport(), x, y));
        tap.addAction(finger.createPointerDown(PointerInput.MouseButton.LEFT.asArg()));
        tap.addAction(finger.createPointerUp(PointerInput.MouseButton.LEFT.asArg()));
        step("Sending W3C touch tap on " + action + " at CSS viewport coordinates " + x + "," + y);
        ((Interactive) browser()).perform(List.of(tap));
    }

    private void dimensions(String label) throws IOException {
        guardPublicTab(browser());
        Object observed = script().executeScript("""
            const root = document.documentElement;
            return { viewportWidthCssPx: innerWidth, viewportHeightCssPx: innerHeight,
                     scrollWidthCssPx: root.scrollWidth, screenWidthCssPx: screen.width,
                     screenHeightCssPx: screen.height, devicePixelRatio, maxTouchPoints:navigator.maxTouchPoints };
            """);
        writeEvidence(label + "-dimensions.txt", "Physical Android browser WebDriver observations\n" + observed);
    }
}
