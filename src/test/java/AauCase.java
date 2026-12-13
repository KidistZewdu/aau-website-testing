import java.io.IOException;
import java.net.URI;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardOpenOption;
import java.time.Duration;
import java.time.OffsetDateTime;
import java.time.ZoneId;
import java.util.LinkedHashMap;
import java.util.Locale;
import java.util.Map;
import java.util.Properties;
import java.util.Set;
import java.util.function.Function;

import org.openqa.selenium.BuildInfo;
import org.openqa.selenium.By;
import org.openqa.selenium.Capabilities;
import org.openqa.selenium.OutputType;
import org.openqa.selenium.StaleElementReferenceException;
import org.openqa.selenium.TakesScreenshot;
import org.openqa.selenium.WebDriver;
import org.openqa.selenium.WebDriverException;
import org.openqa.selenium.WebElement;
import org.openqa.selenium.chrome.ChromeDriver;
import org.openqa.selenium.chrome.ChromeOptions;
import org.openqa.selenium.firefox.FirefoxDriver;
import org.openqa.selenium.firefox.FirefoxOptions;
import org.openqa.selenium.json.Json;
import org.openqa.selenium.remote.RemoteWebDriver;
import org.openqa.selenium.support.ui.ExpectedConditions;
import org.openqa.selenium.support.ui.WebDriverWait;
import org.testng.SkipException;
import org.testng.TestNG;
import org.testng.annotations.Test;

/** Shared Selenium, TestNG, and attempt-evidence support for documented AAU cases. */
public abstract class AauCase {
    private static final Duration CONDITION_TIMEOUT = Duration.ofSeconds(12);
    private static final Set<String> AAU_HOSTS = Set.of("www.aau.edu.et", "portal.aau.edu.et");
    private static final String[] SECRET_VARIABLES = {
        "AAU_TEST_USERNAME", "AAU_TEST_PASSWORD", "AAU_RECOVERY_INBOX", "AAU_RECOVERY_CODE",
        "AAU_TEST_RECOVERED_PASSWORD", "AAU_ANDROID_SERIAL"
    };

    private final Map<String, Object> environment = new LinkedHashMap<>();
    private Path attemptDirectory;
    private WebDriver driver;
    private String browserName;
    private int expectationCount;
    private boolean completedAssessment;
    private boolean websiteInteractionStarted;
    private String pendingReview;

    protected abstract String caseId();

    /** Implement the documented prerequisites, interactions, expected results and evidence. */
    protected abstract void checkCase() throws Exception;

    /** Override for any test that handles credentials, an inbox, or a signed-in session. */
    protected boolean sensitiveCase() {
        return false;
    }

    /** Opt in when the case explicitly tests saving a public PDF through Chrome. */
    protected boolean downloadPublicPdf() {
        return false;
    }

    protected final Path downloadDirectory() {
        return attemptDirectory.resolve("downloads");
    }

    /** Let a case attach to an explicitly prepared Chrome environment. */
    protected ChromeDriver createChromeSession(ChromeOptions options) throws IOException {
        return new ChromeDriver(options);
    }

    /** Let comparison cases choose their loading waits while Firefox creates its own fresh profile. */
    protected FirefoxDriver createFirefoxSession(FirefoxOptions options) throws IOException {
        return new FirefoxDriver(options);
    }

    /** Let attached sessions release the case's own resources before disconnecting. */
    protected String closeBrowserSession(WebDriver session) {
        session.quit();
        return "Browser session closed";
    }

    /** Limit evidence to the case-owned browsing context when using an attached browser. */
    protected boolean permitsPageEvidence(WebDriver session) {
        return true;
    }

    protected boolean includeExceptionDetails() {
        return !sensitiveCase();
    }

    protected final void environmentDetail(String name, Object value) {
        environment.put(name, value);
    }

    @Test
    public final void executeDocumentedCase() throws Exception {
        OffsetDateTime started = OffsetDateTime.now();
        initializeAttempt();
        String automationOutcome = "FAIL";
        String reviewedOutcome = "Blocked";
        String reviewState = "Complete";
        String reason = "Case interrupted before a verdict";
        String cleanup = "Browser not started";

        try {
            step("Started " + caseId() + " using " + getClass().getSimpleName());
            checkCase();
            if (pendingReview != null) {
                reviewedOutcome = null;
                reviewState = "Pending Review";
                reason = pendingReview;
            } else {
                if (!completedAssessment) {
                    block("Case ended before recording its completed assessment");
                }
                reviewedOutcome = "Pass";
                reason = "All documented expected results were assessed and met";
            }
            automationOutcome = "PASS";
        } catch (ExpectedResultMismatch mismatch) {
            reviewedOutcome = "Fail";
            reason = mismatch.getMessage();
            captureFailure();
            throw mismatch;
        } catch (SkipException obstacle) {
            automationOutcome = "SKIP";
            reason = safe(obstacle.getMessage());
            captureFailure();
            throw new SkipException(reason);
        } catch (WebDriverException obstacle) {
            automationOutcome = "SKIP";
            reason = "Browser obstacle (" + obstacle.getClass().getSimpleName() + ")";
            if (includeExceptionDetails()) {
                reason += ": " + safe(obstacle.getRawMessage());
            }
            captureFailure();
            throw new SkipException(reason);
        } catch (Exception | AssertionError error) {
            reason = "Automation error (" + error.getClass().getSimpleName() + ")";
            if (includeExceptionDetails()) {
                reason += ": " + safe(error.getMessage());
            }
            captureFailure();
            throw new IllegalStateException(reason);
        } finally {
            if (driver != null) {
                try {
                    cleanup = closeBrowserSession(driver);
                } catch (WebDriverException error) {
                    cleanup = "Browser cleanup failed (" + error.getClass().getSimpleName() + ")";
                }
            }
            saveResult(started, automationOutcome, reviewedOutcome, reviewState, reason, cleanup);
        }
    }

    protected final void step(String action) throws IOException {
        Files.writeString(attemptDirectory.resolve("execution.log"),
            OffsetDateTime.now() + " " + safe(action) + System.lineSeparator(),
            StandardOpenOption.CREATE, StandardOpenOption.APPEND);
    }

    /** Fail only when an assessed documented expected result is contradicted. */
    protected final void expect(boolean met, String expected, String observed) throws IOException {
        String details = "Expected " + safe(expected) + ". Observed " + safe(observed) + ".";
        step(details);
        expectationCount++;
        if (!met) {
            throw new ExpectedResultMismatch(details);
        }
    }

    /** Use only after all documented expected results have been evaluated. */
    protected final void completeAssessment() {
        if (expectationCount == 0) {
            block("Case has no recorded assertions on an expected result");
        }
        completedAssessment = true;
    }

    /** Save the remaining evidence-review checklist, even if all automatic checks succeeded. */
    protected final void requireEvidenceReview(String checklist) throws IOException {
        pendingReview = safe(checklist);
        step("Evidence review pending. " + pendingReview);
    }

    protected final void block(String reason) {
        throw new SkipException(safe(reason));
    }

    /** Start a fresh browser only after the case has checked its prerequisites. */
    protected final WebDriver browser() throws IOException {
        if (driver != null) {
            return driver;
        }
        step("Opening a fresh " + browserName + " browser session");
        boolean headless = Boolean.getBoolean("aau.headless");
        if (browserName.equals("chrome")) {
            ChromeOptions options = new ChromeOptions();
            if (headless) {
                options.addArguments("--headless");
            }
            String binary = System.getenv("AAU_CHROME_BINARY");
            if (binary != null && !binary.isBlank()) {
                options.setBinary(binary);
            }
            if (downloadPublicPdf() && !sensitiveCase()) {
                Files.createDirectory(downloadDirectory());
                options.setExperimentalOption("prefs", Map.of(
                    "download.default_directory", downloadDirectory().toString(),
                    "download.prompt_for_download", false,
                    "plugins.always_open_pdf_externally", true));
            }
            driver = createChromeSession(options);
        } else if (browserName.equals("firefox")) {
            FirefoxOptions options = new FirefoxOptions();
            if (headless) {
                options.addArguments("-headless");
            }
            String binary = System.getenv("AAU_FIREFOX_BINARY");
            if (binary != null && !binary.isBlank()) {
                options.setBinary(binary);
            }
            driver = createFirefoxSession(options);
        } else {
            block("Unsupported browser " + browserName);
        }

        Capabilities capabilities = ((RemoteWebDriver) driver).getCapabilities();
        environment.put("browser", capabilities.getBrowserName());
        environment.put("browserVersion", capabilities.getBrowserVersion());
        Object chrome = capabilities.getCapability("chrome");
        if (chrome instanceof Map<?, ?> chromeDetails) {
            environment.put("driverVersion", chromeDetails.get("chromedriverVersion"));
        } else {
            environment.put("driverVersion", capabilities.getCapability("moz:geckodriverVersion"));
        }
        driver.manage().timeouts().implicitlyWait(Duration.ZERO);
        driver.manage().timeouts().pageLoadTimeout(Duration.ofSeconds(30));
        driver.manage().timeouts().scriptTimeout(Duration.ofSeconds(10));
        return driver;
    }

    /** Open a documented first-party address. A timeout is recorded as an obstacle. */
    protected final void open(String url) throws IOException {
        URI destination = URI.create(url);
        if (!"https".equals(destination.getScheme()) || !AAU_HOSTS.contains(destination.getHost())
                || destination.getRawUserInfo() != null || destination.getPort() != -1) {
            throw new IllegalArgumentException("Expected an HTTPS URL on an AAU test host");
        }
        WebDriver session = browser();
        websiteInteractionStarted = true;
        step("Navigate to " + publicUrl(url));
        session.get(url);
    }

    protected final WebElement visible(By locator) throws IOException {
        return waitFor(ExpectedConditions.visibilityOfElementLocated(locator));
    }

    protected final WebElement clickable(By locator) throws IOException {
        return waitFor(ExpectedConditions.elementToBeClickable(locator));
    }

    protected final <T> T waitFor(Function<? super WebDriver, T> condition) throws IOException {
        return new WebDriverWait(browser(), CONDITION_TIMEOUT).ignoring(StaleElementReferenceException.class)
            .until(condition);
    }

    /** Capture the viewport image, visible body text, current title, and public URL. */
    protected final void capturePage(String label) throws IOException {
        if (sensitiveCase()) {
            step("Suppressed page image and displayed text for a sensitive case");
            return;
        }
        WebDriver session = browser();
        if (!permitsPageEvidence(session)) {
            step("Suppressed displayed-text evidence outside the case-owned browsing context");
            return;
        }
        captureViewport(label);
        String body = session.findElements(By.tagName("body")).stream().findFirst()
            .map(WebElement::getText).orElse("");
        writeEvidence(label + ".txt", "URL " + publicUrl(session.getCurrentUrl())
            + "\nTitle " + safe(session.getTitle()) + "\n\n" + body);
        step("Saved viewport image and displayed text for " + label);
    }

    /** Save a screenshot alone when the native browser viewer does not expose body text. */
    protected final void captureViewport(String label) throws IOException {
        validateLabel(label);
        if (sensitiveCase()) {
            step("Suppressed viewport image for a sensitive case");
            return;
        }
        WebDriver session = browser();
        if (!permitsPageEvidence(session)) {
            step("Suppressed viewport image outside the case-owned browsing context");
            return;
        }
        byte[] image = ((TakesScreenshot) session).getScreenshotAs(OutputType.BYTES);
        Files.write(attemptDirectory.resolve(label + ".png"), image, StandardOpenOption.CREATE_NEW);
    }

    /** Write selected public DOM values, visible text, or raw measurements with their units. */
    protected final void writeEvidence(String filename, String content) throws IOException {
        validateLabel(filename);
        if (sensitiveCase()) {
            step("Suppressed raw file evidence for a sensitive case");
            return;
        }
        Files.writeString(attemptDirectory.resolve(filename), safe(content), StandardOpenOption.CREATE_NEW);
    }

    private void initializeAttempt() throws IOException {
        String supplied = System.getProperty("aau.attemptDir");
        if (supplied == null || supplied.isBlank()) {
            throw new IllegalStateException("Start the case through the AAU runner to allocate attempt evidence");
        }
        attemptDirectory = Path.of(supplied);
        if (!attemptDirectory.isAbsolute() || !Files.isDirectory(attemptDirectory)) {
            throw new IllegalStateException("Attempt evidence path must be an existing absolute directory");
        }
        Files.createFile(attemptDirectory.resolve("execution.log"));
        browserName = System.getProperty("aau.browser", "chrome").toLowerCase(Locale.ROOT);
        environment.put("os", System.getProperty("aau.os.detail", System.getProperty("os.name")
            + " " + System.getProperty("os.version") + " " + System.getProperty("os.arch")));
        environment.put("browserRequested", browserName);
        environment.put("headless", Boolean.getBoolean("aau.headless"));
        environment.put("java", Runtime.version().toString());
        environment.put("javaVendor", System.getProperty("java.vendor"));
        environment.put("maven", System.getProperty("aau.mavenVersion"));
        environment.put("selenium", new BuildInfo().getReleaseLabel());
        environment.put("testng", testNgVersion());
    }

    private String testNgVersion() throws IOException {
        try (var source = TestNG.class.getResourceAsStream("/META-INF/maven/org.testng/testng/pom.properties")) {
            if (source == null) {
                String origin = TestNG.class.getProtectionDomain().getCodeSource().getLocation().getPath();
                return Path.of(URI.create("file:" + origin)).getFileName().toString()
                    .replaceFirst("^testng-", "").replaceFirst("\\.jar$", "");
            }
            Properties properties = new Properties();
            properties.load(source);
            return properties.getProperty("version");
        }
    }

    private void captureFailure() {
        if (driver == null) {
            return;
        }
        try {
            capturePage("failure");
        } catch (IOException | WebDriverException evidenceError) {
            try {
                step("Could not collect failure page evidence (" + evidenceError.getClass().getSimpleName() + ")");
            } catch (IOException ignored) {
                // Keep the originating test outcome if the execution log is also unavailable.
            }
        }
    }

    private void saveResult(OffsetDateTime started, String automationOutcome, String reviewedOutcome,
            String reviewState, String reason, String cleanup) throws IOException {
        step("Finished with " + reviewState + ". " + reason + ". " + cleanup + ".");
        Map<String, Object> result = new LinkedHashMap<>();
        result.put("cycleId", System.getProperty("aau.cycleId"));
        result.put("caseId", caseId());
        result.put("testClass", getClass().getSimpleName());
        result.put("startedAt", started.toString());
        result.put("endedAt", OffsetDateTime.now().toString());
        result.put("timezone", ZoneId.systemDefault().getId());
        result.put("automationOutcome", automationOutcome);
        result.put("reviewedOutcome", reviewedOutcome);
        result.put("reviewState", reviewState);
        result.put("reason", reason);
        result.put("websiteInteractionStarted", websiteInteractionStarted);
        result.put("expectationsAssessed", expectationCount);
        result.put("cleanup", cleanup);
        result.put("environment", environment);
        Files.writeString(attemptDirectory.resolve("result.json"), new Json().toJson(result),
            StandardOpenOption.CREATE_NEW);
    }

    private void validateLabel(String label) {
        if (!label.matches("[a-zA-Z0-9][a-zA-Z0-9_.-]*")) {
            throw new IllegalArgumentException("Invalid evidence filename or label");
        }
    }

    private String publicUrl(String rawUrl) {
        if (sensitiveCase()) {
            return "[sensitive route suppressed]";
        }
        URI uri = URI.create(rawUrl);
        return uri.getScheme() + "://" + uri.getHost() + uri.getRawPath();
    }

    private String safe(String text) {
        if (text == null) {
            return "";
        }
        String redacted = text;
        for (String variable : SECRET_VARIABLES) {
            String secret = System.getenv(variable);
            if (secret != null && !secret.isBlank()) {
                redacted = redacted.replace(secret, "[redacted]");
            }
        }
        return redacted;
    }

    private static final class ExpectedResultMismatch extends AssertionError {
        ExpectedResultMismatch(String message) {
            super(message);
        }
    }
}
