import java.net.URI;
import java.io.IOException;
import java.time.Duration;
import java.util.List;
import java.util.Locale;
import java.util.Map;

import org.openqa.selenium.By;
import org.openqa.selenium.JavascriptExecutor;
import org.openqa.selenium.Keys;
import org.openqa.selenium.NoSuchWindowException;
import org.openqa.selenium.PageLoadStrategy;
import org.openqa.selenium.StaleElementReferenceException;
import org.openqa.selenium.TimeoutException;
import org.openqa.selenium.WebDriver;
import org.openqa.selenium.WebElement;
import org.openqa.selenium.chrome.ChromeDriver;
import org.openqa.selenium.chrome.ChromeOptions;
import org.openqa.selenium.support.ui.WebDriverWait;

/** Public portal navigation, authorized account flows, and local-only form validation. */
abstract class AauPortalAndFormCase extends AauCase {
    private static final String PORTAL = "https://portal.aau.edu.et/";
    private static final String HOME = "https://www.aau.edu.et/";
    private static final By PASSWORD = By.cssSelector("input[type='password']");
    private static final By USERNAME = By.cssSelector(
            "input[autocomplete='username'], input[name='username' i], input[id='username' i], "
            + "input[name='UserName' i], input[name='user_id' i], input[type='email'], input[type='text']");
    private static final By LOGIN = By.xpath(
            ".//button[@type='submit' or contains(translate(normalize-space(.),"
            + "'ABCDEFGHIJKLMNOPQRSTUVWXYZ','abcdefghijklmnopqrstuvwxyz'),'log in') or "
            + "contains(translate(normalize-space(.),'ABCDEFGHIJKLMNOPQRSTUVWXYZ','abcdefghijklmnopqrstuvwxyz'),'login') or "
            + "contains(translate(normalize-space(.),'ABCDEFGHIJKLMNOPQRSTUVWXYZ','abcdefghijklmnopqrstuvwxyz'),'sign in')]"
            + " | .//input[@type='submit']");
    private static final By RECOVERY_INPUT = By.cssSelector(
            "input[type='email'], input[autocomplete='email'], input[name*='email' i], "
            + "input[name*='user' i], input[type='text']");
    private static final By RECOVERY_EMAIL = By.cssSelector(
            "input[type='email'], input[autocomplete='email'], input[name*='email' i], input[id*='email' i]");
    private static final By RECOVERY_USERNAME = By.cssSelector(
            "input[autocomplete='username'], input[name*='user' i], input[id*='user' i]");
    private static final By LOCAL_FORMAT_FIELDS = By.cssSelector("input[type='email'],input[type='url']");
    private static final By LOCAL_REQUIRED_FIELDS = By.cssSelector(
            "input[required]:not([type='hidden']):not([type='password']):not([type='radio']):not([type='checkbox']), "
            + "textarea[required]");
    private static final By LOCAL_LENGTH_FIELDS = By.cssSelector(
            "input[type='text'][maxlength]:not([pattern]), input:not([type])[maxlength]:not([pattern]), "
            + "textarea[maxlength]:not([pattern])");

    @Override
    protected ChromeDriver createChromeSession(ChromeOptions options) throws IOException {
        if (List.of("TC41", "TC47", "TC48").contains(caseId())) {
            // We wait for the portal controls we use. Unrelated assets can finish separately.
            options.setPageLoadStrategy(PageLoadStrategy.EAGER);
        }
        return super.createChromeSession(options);
    }

    protected final void validLogin() throws Exception {
        Account account = approvedAccount(false);
        LoginForm login = openLogin();
        try {
            submitApprovedLogin(login, account.username(), account.password());
            verifySignedIn(account.path());
            completeAssessment();
        } finally {
            bestEffortLogout();
        }
    }

    protected final void invalidLogin() throws Exception {
        Account account = approvedAccount(true);
        LoginForm login = openLogin();
        String incorrect = "AAU-QA-incorrect-password";
        if (incorrect.equals(account.password())) {
            incorrect = "AAU-QA-incorrect-alternate";
        }
        try {
            submitApprovedLogin(login, account.username(), incorrect);
            WebElement feedback = waitFor(driver -> {
                if (portalRoute(account.path()) && logoutControl() != null) {
                    return logoutControl();
                }
                return nonemptyFeedback(driver);
            });
            boolean signedIn = portalRoute(account.path()) && logoutControl() != null;
            expect(!signedIn && firstVisible(browser(), PASSWORD) != null, "login rejected on the sign-in interface",
                    signedIn ? "the configured account page and sign-out control appeared" : "sign-in remains visible");
            expect(!feedback.getText().isBlank(), "readable rejection feedback", "a displayed feedback control");
            requireEvidenceReview("Review the rejection message using the authorized account session without recording secrets. "
                    + "The automation confirms visible feedback and a signed-out form.");
        } finally {
            bestEffortLogout();
        }
    }

    protected final void localLoginValidation(boolean leaveUsernameEmpty, boolean leavePasswordEmpty) throws Exception {
        String permittedUsername = leaveUsernameEmpty ? null : approvedUsername();
        LoginForm login = openLogin();
        try {
            clear(login.username());
            clear(login.password());
            if (!leaveUsernameEmpty) {
                login.username().sendKeys(permittedUsername);
            }
            if (!leavePasswordEmpty) {
                login.password().sendKeys("AAU-QA-nonsecret-sample");
            }
            if (leaveUsernameEmpty) {
                checkLocalInvalid(login.username(), "valueMissing", "missing username");
            }
            if (leavePasswordEmpty) {
                checkLocalInvalid(login.password(), "valueMissing", "missing password");
            }
            expect(firstVisible(browser(), PASSWORD) != null, "the signed-out sign-in form remains visible",
                    "local validation only, no form submitted");
            if (!sensitiveCase()) {
                capturePage("login-local-validation");
            }
            completeAssessment();
        } finally {
            clear(login.password());
            clear(login.username());
        }
    }

    protected final void emptyPasswordValidation() throws Exception {
        if (enabled("AAU_AUTHORIZED_TEST_ACCOUNT") && !empty(System.getenv("AAU_TEST_USERNAME"))) {
            localLoginValidation(false, true);
            return;
        }

        // We can check the public form without the approved username, but cannot finish TC41.
        try {
            open(PORTAL);
        } catch (TimeoutException obstacle) {
            step("Our portal navigation wait elapsed. We checked for the public login fields on the same page.");
        }
        LoginForm login = loginForm();
        WebElement password = login.password();
        clear(password);
        password.click();
        password.sendKeys(Keys.TAB);
        Map<?, ?> feedback = validity(password, true);
        // We keep the sensitive-case restrictions and record only empty-field metadata.
        step("Public login without an approved username. Username required="
                + login.username().getDomProperty("required") + ", password required="
                + password.getDomProperty("required") + ", password valueMissing=" + feedback.get("valueMissing")
                + ", password validation message present=" + !String.valueOf(feedback.get("message")).isBlank()
                + ". We entered no credentials and left the form unsubmitted.");
        block("An approved designated test username is needed to assess the documented empty-password case. "
                + "Only the public field constraints were checked.");
    }

    protected final void passwordMasking() throws Exception {
        LoginForm login = openLogin();
        WebElement password = login.password();
        String sample = "AAU-QA-nonsecret-sample";
        try {
            password.sendKeys(sample);
            expect("password".equals(password.getDomProperty("type")), "password type masks the entered characters",
                    "input type " + password.getDomProperty("type"));
            capturePage("password-masked");
            WebElement visibility = labelledControl(login.form(),
                    "(show|hide|toggle|visibility|view|reveal).*(password)|(password).*(show|hide|toggle|visibility|view|reveal)");
            if (visibility != null) {
                if (!nonSubmitControl(visibility)) {
                    block("Candidate password visibility button could submit the login form");
                }
                visibility.click();
                waitFor(driver -> "text".equals(password.getDomProperty("type")));
                expect(sample.equals(password.getDomProperty("value")), "the visibility control reveals the sample",
                        "input type text with unchanged nonsecret sample");
                capturePage("password-revealed-sample");
                visibility.click();
                expect(waitFor(driver -> "password".equals(password.getDomProperty("type"))),
                        "the visibility control masks the sample again", "input type password");
            } else {
                requireEvidenceReview("Inspect the sign-in screenshot for an unlabeled password visibility control. "
                        + "The automation verified native masking and found no control with a visibility label.");
                return;
            }
            completeAssessment();
        } finally {
            clear(password);
        }
    }

    protected final void logout(boolean verifyProtectedPage) throws Exception {
        Account account = approvedAccount(false);
        LoginForm login = openLogin();
        try {
            submitApprovedLogin(login, account.username(), account.password());
            verifySignedIn(account.path());
            WebElement logout = waitFor(driver -> logoutControl());
            logout.click();
            waitFor(driver -> signedOutInterface(driver));
            expect(logoutControl() == null,
                    "logout returns to a signed-out page", "visible sign-in interface and absent sign-out control");
            if (verifyProtectedPage) {
                // Normal navigation to the same permitted page, inside this single approved test session.
                open(URI.create(PORTAL).resolve(account.path()).toString());
                browser().navigate().refresh();
                waitFor(driver -> firstVisible(driver, PASSWORD));
                expect(logoutControl() == null,
                        "refreshing the previous account page requires sign-in and does not display account information",
                        "the approved route returned to a signed-out sign-in form");
            }
            completeAssessment();
        } finally {
            bestEffortLogout();
        }
    }

    protected final void recoveryNavigation() throws Exception {
        Recovery recovery = openRecovery();
        expect(recovery.field().isDisplayed(), "the recovery control opens its input interface",
                "a displayed recovery field on the portal");
        capturePage("recovery-interface");
        requireEvidenceReview("Read the recovery interface and confirm that its instructions are understandable "
                + "and identify the required information.");
    }

    protected final void localRecoveryValidation(boolean incorrectEmail) throws Exception {
        Recovery recovery = openRecovery();
        // The site's form presents User Name before Email. Select the email field
        // by its own id/name/type rather than taking the first matching input.
        WebElement field = incorrectEmail ? firstVisible(recovery.form(), RECOVERY_EMAIL)
                : firstVisible(recovery.form(), By.cssSelector("input[required]"));
        if (field == null) {
            if (incorrectEmail) {
                block("The displayed recovery email field could not be associated with a usable input");
            }
            field = recovery.field();
        }
        try {
            clear(field);
            // We focus and leave the field so any ordinary field-level validation can run.
            field.click();
            if (incorrectEmail) {
                field.sendKeys("invalid-email");
            }
            field.sendKeys(Keys.TAB);
            Map<?, ?> local = recoveryFeedback(field);
            writeEvidence("recovery-local-constraints.txt", local.toString());
            capturePage("recovery-field-after-blur");
            if (!String.valueOf(local.get("fieldFeedback")).isBlank()) {
                requireEvidenceReview("Read our field-associated text after blur and confirm whether it identifies "
                        + (incorrectEmail ? "the invalid email format" : "the empty recovery input")
                        + " without a submission.");
                return;
            }
            checkLocalInvalid(field, incorrectEmail ? "typeMismatch" : "valueMissing",
                    incorrectEmail ? "incorrect email format" : "missing recovery input");
            capturePage("recovery-validation");
            completeAssessment();
        } finally {
            clear(field);
        }
    }

    private Map<?, ?> recoveryFeedback(WebElement field) throws IOException {
        // We inspect the selected field, its native browser state, and visible field-linked text only.
        return (Map<?, ?>) ((JavascriptExecutor) browser()).executeScript("""
                const f = arguments[0];
                const linked = [f.getAttribute('aria-describedby'), f.getAttribute('aria-errormessage')]
                    .filter(Boolean).join(' ').split(/\\s+/).filter(Boolean)
                    .map(id => document.getElementById(id));
                const messages = [...f.form.querySelectorAll('[data-valmsg-for]')]
                    .filter(e => e.getAttribute('data-valmsg-for') === f.name);
                const fieldFeedback = [...new Set([...linked, ...messages])].filter(e =>
                    e && e.getClientRects().length && getComputedStyle(e).visibility === 'visible')
                    .map(e => e.innerText.trim()).filter(Boolean).join(' | ');
                return {name: f.name, type: f.type, required: f.required, willValidate: f.willValidate,
                    declaredRequired: f.getAttribute('data-val-required'),
                    declaredEmailFormat: f.getAttribute('data-val-email'),
                    ariaInvalid: f.getAttribute('aria-invalid'), fieldFeedback,
                    valid: f.validity.valid, valueMissing: f.validity.valueMissing,
                    typeMismatch: f.validity.typeMismatch, patternMismatch: f.validity.patternMismatch};
                """, field);
    }

    protected final void authorizedRecovery() throws Exception {
        Account account = approvedAccount(false);
        String inbox = System.getenv("AAU_RECOVERY_INBOX");
        String recoveredPassword = System.getenv("AAU_TEST_RECOVERED_PASSWORD");
        if (!enabled("AAU_AUTHORIZED_RECOVERY") || !enabled("AAU_RECOVERY_OPERATOR_READY")
                || empty(inbox) || empty(recoveredPassword) || Boolean.getBoolean("aau.headless")) {
            block("Recovery needs explicit reset authorization, the approved account and controlled inbox, "
                    + "a visible browser, and an available operator to complete the controlled inbox step");
        }
        Recovery recovery = openRecovery();
        WebElement email = firstVisible(recovery.form(), RECOVERY_EMAIL);
        WebElement username = firstVisible(recovery.form(), RECOVERY_USERNAME);
        if (email == null || username == null) {
            block("The required username and controlled inbox fields could not be verified on the recovery form");
        }
        checkSameOriginForm(recovery.form());
        username.sendKeys(account.username());
        email.sendKeys(inbox);
        step("The approved username and inbox were entered. The recovery operator submits the form once, "
                + "completes the controlled inbox flow in this same browser, and returns to the portal sign-in page.");
        System.out.println("TC49 is waiting for the approved operator to complete recovery in the visible browser.");
        new WebDriverWait(browser(), Duration.ofMinutes(3)).until(driver ->
                onPortal() && firstVisible(driver, PASSWORD) != null && firstVisible(driver, RECOVERY_INPUT) != null);
        LoginForm login = loginForm();
        try {
            submitApprovedLogin(login, account.username(), recoveredPassword);
            verifySignedIn(account.path());
            completeAssessment();
        } finally {
            bestEffortLogout();
        }
    }

    protected final void correctlyFormattedInput() throws Exception {
        WebElement field = publicFormField(LOCAL_FORMAT_FIELDS);
        String value = "url".equals(field.getDomProperty("type"))
                ? "https://qa.example" : "sample@qa.example";
        try {
            clear(field);
            field.sendKeys(value, Keys.TAB);
            Map<?, ?> result = validity(field, false);
            expect(value.equals(field.getDomProperty("value")) && Boolean.TRUE.equals(result.get("valid"))
                    && !"true".equals(field.getDomAttribute("aria-invalid")),
                    "the dummy value is accepted and no native validity error is shown",
                    "browser validity " + result.get("valid") + ", feedback " + result.get("message"));
            capturePage("form-valid-input");
            requireEvidenceReview("Inspect the captured form for any erroneous custom validation message after the field lost focus.");
        } finally {
            clear(field);
        }
    }

    protected final void invalidPublicInput(boolean invalidFormat) throws Exception {
        WebElement field = publicFormField(invalidFormat ? LOCAL_FORMAT_FIELDS : LOCAL_REQUIRED_FIELDS);
        try {
            clear(field);
            if (invalidFormat) {
                field.sendKeys("url".equals(field.getDomProperty("type")) ? "not-a-url" : "invalid-email");
            }
            checkLocalInvalid(field, invalidFormat ? "typeMismatch" : "valueMissing",
                    invalidFormat ? "incorrect field format" : "a missing required field");
            capturePage("form-local-validation");
            completeAssessment();
        } finally {
            clear(field);
        }
    }

    protected final void lengthBoundaries() throws Exception {
        WebElement field = publicFormField(LOCAL_LENGTH_FIELDS);
        int limit = Integer.parseInt(field.getDomAttribute("maxlength"));
        if (limit < 2 || limit > 300) {
            block("The displayed form did not expose a suitable modest maximum length for three typing samples");
        }
        step("Recorded the field's maximum length, " + limit + " characters");
        try {
            for (int offset : List.of(-1, 0, 1)) {
                int supplied = limit + offset;
                clear(field);
                field.sendKeys("q".repeat(supplied));
                int actual = field.getDomProperty("value").length();
                Map<?, ?> result = validity(field, offset > 0);
                if (offset <= 0) {
                    expect(actual == supplied && Boolean.TRUE.equals(result.get("valid")),
                            "the otherwise valid within-limit value is accepted",
                            "typed " + supplied + " characters, retained " + actual + ", validity " + result.get("valid"));
                } else {
                    expect(actual == limit || Boolean.TRUE.equals(result.get("tooLong")),
                            "the above-limit value is prevented or identified",
                            "typed " + supplied + " characters, retained " + actual + ", tooLong "
                            + result.get("tooLong") + ", message " + result.get("message"));
                }
                capturePage("form-boundary-" + supplied);
            }
            completeAssessment();
        } finally {
            clear(field);
        }
    }

    private LoginForm openLogin() throws Exception {
        open(PORTAL);
        step("Wait for the portal's visible password input, its named user field and enclosing form");
        return loginForm();
    }

    private LoginForm loginForm() throws Exception {
        return waitFor(driver -> {
            if (!onPortal()) {
                return null;
            }
            WebElement password = firstVisible(driver, PASSWORD);
            if (password == null) {
                return null;
            }
            WebElement form = enclosingForm(password);
            if (form == null) {
                return null;
            }
            WebElement username = firstVisible(form, USERNAME);
            return username == null ? null : new LoginForm(form, username, password);
        });
    }

    private Recovery openRecovery() throws Exception {
        open(PORTAL);
        WebElement link = waitFor(driver -> labelledControl(driver,
                "(forgot|recover|reset|lost).*(password)|(password).*(forgot|recover|reset|lost)"));
        if (!nonSubmitControl(link)) {
            block("A candidate recovery control could submit a form and its navigation role is unclear");
        }
        if ("a".equals(link.getTagName())) {
            String href = link.getDomProperty("href");
            if (!onPortal(href)) {
                block("Recovery link does not resolve to the documented HTTPS portal");
            }
        }
        String startUrl = browser().getCurrentUrl();
        List<WebElement> originalFields = browser().findElements(RECOVERY_INPUT);
        step("Activate the displayed password recovery navigation control, then wait for its input form");
        link.click();
        return waitFor(driver -> {
            if (!onPortal()) {
                return null;
            }
            for (WebElement field : driver.findElements(RECOVERY_INPUT)) {
                if (field.isDisplayed() && field.isEnabled()) {
                    WebElement form = enclosingForm(field);
                    boolean newInterface = !originalFields.contains(field) || !startUrl.equals(driver.getCurrentUrl());
                    if (newInterface && form != null && firstVisible(form, PASSWORD) == null) {
                        return new Recovery(form, field);
                    }
                }
            }
            return null;
        });
    }

    private WebElement publicFormField(By fields) throws Exception {
        // Candidate pages are the public site, Contact us, and the public portal.
        // Restrict selection to visible, enabled fields in forms and use only dummy text.
        for (String url : List.of(HOME, HOME + "contactus", PORTAL)) {
            open(url);
            for (WebElement field : browser().findElements(fields)) {
                if (field.isDisplayed() && field.isEnabled() && field.getDomAttribute("readonly") == null
                        && enclosingForm(field) != null) {
                    if (fields.equals(LOCAL_LENGTH_FIELDS)) {
                        int limit = Integer.parseInt(field.getDomAttribute("maxlength"));
                        if (limit < 2 || limit > 300) {
                            continue;
                        }
                    }
                    step("Recorded public form field " + field.getAccessibleName() + " at " + url
                            + ", input type " + field.getDomProperty("type"));
                    return field;
                }
            }
        }
        block("No matching visible public form field with the required client-side constraint could be identified");
        return null;
    }

    private void checkLocalInvalid(WebElement field, String reason, String description) throws Exception {
        Map<?, ?> feedback = validity(field, true);
        String message = String.valueOf(feedback.get("message"));
        boolean expectedConstraint = Boolean.TRUE.equals(feedback.get(reason))
                || ("typeMismatch".equals(reason) && Boolean.TRUE.equals(feedback.get("patternMismatch")));
        if (!expectedConstraint) {
            block("Local validation did not expose an assessment for " + description
                    + ". The form was left unsubmitted on the live site");
        }
        expect(!message.isBlank(), "readable local validation feedback for " + description,
                sensitiveCase() ? "native validation message present: " + !message.isBlank() : message);
    }

    private Map<?, ?> validity(WebElement field, boolean presentFeedback) throws Exception {
        // reportValidity presents local feedback and never submits the form.
        return (Map<?, ?>) ((JavascriptExecutor) browser()).executeScript(
                "const f = arguments[0]; if (arguments[1]) f.reportValidity();"
                + "return {valid:f.validity.valid, valueMissing:f.validity.valueMissing,"
                + "typeMismatch:f.validity.typeMismatch, patternMismatch:f.validity.patternMismatch,"
                + "tooLong:f.validity.tooLong, message:f.validationMessage};",
                field, presentFeedback);
    }

    private Account approvedAccount(boolean negativeTest) {
        String username = approvedUsername();
        String password = System.getenv("AAU_TEST_PASSWORD");
        String path = System.getenv("AAU_PORTAL_ACCOUNT_PATH");
        if (empty(password) || empty(path) || !path.matches("/[A-Za-z0-9_./-]*") || path.contains("//")
                || path.contains("..")) {
            block("A designated test account, explicit approval and its expected permitted portal path are required");
        }
        if (negativeTest && !enabled("AAU_AUTHORIZED_NEGATIVE_LOGIN")) {
            block("Separate approval for the one documented incorrect-password attempt is required");
        }
        return new Account(username, password, path);
    }

    private String approvedUsername() {
        String username = System.getenv("AAU_TEST_USERNAME");
        if (!enabled("AAU_AUTHORIZED_TEST_ACCOUNT") || empty(username)) {
            block("An explicitly approved designated test username is required");
        }
        return username;
    }

    private void submitApprovedLogin(LoginForm login, String username, String password) throws Exception {
        checkSameOriginForm(login.form());
        WebElement button = firstVisible(login.form(), LOGIN);
        if (button == null) {
            block("A visible login submit control could not be verified on the approved portal form");
        }
        clear(login.username());
        clear(login.password());
        login.username().sendKeys(username);
        login.password().sendKeys(password);
        step("Submit the approved test-account sign-in once. Credentials and private pages are excluded from evidence.");
        button.click();
    }

    private void verifySignedIn(String path) throws Exception {
        String state = waitFor(driver -> {
            if (portalRoute(path) && logoutControl() != null) {
                return "signed in";
            }
            if (firstVisible(driver, PASSWORD) != null && nonemptyFeedback(driver) != null) {
                return "sign-in feedback";
            }
            return null;
        });
        boolean authenticated = "signed in".equals(state);
        expect(authenticated, "the authorized account reaches its configured page with a sign-out control",
                authenticated ? "configured path and sign-out control displayed" : "visible sign-in form with feedback");
    }

    private void bestEffortLogout() throws Exception {
        try {
            if (onPortal()) {
                WebElement logout = logoutControl();
                if (logout != null) {
                    logout.click();
                    waitFor(driver -> signedOutInterface(driver));
                    step("Authorized test account signed out during cleanup");
                }
            }
        } catch (org.openqa.selenium.WebDriverException exception) {
            step("Sign-out confirmation was unavailable during cleanup. The browser session will close.");
        }
    }

    private WebElement logoutControl() {
        return onPortal() ? labelledControl(session(), "(log|sign)[ -]?out") : null;
    }

    private void checkSameOriginForm(WebElement form) throws Exception {
        if (!onPortal() || !onPortal(form.getDomProperty("action"))) {
            block("The account form does not stay on the documented HTTPS portal origin");
        }
    }

    private boolean portalRoute(String path) {
        String url = session().getCurrentUrl();
        return onPortal(url) && path.equals(URI.create(url).getPath());
    }

    private boolean onPortal() {
        return onPortal(session().getCurrentUrl());
    }

    private boolean onPortal(String url) {
        if (url == null || url.isBlank()) {
            return false;
        }
        URI address = URI.create(url);
        return "https".equals(address.getScheme()) && "portal.aau.edu.et".equals(address.getHost())
                && address.getPort() == -1 && address.getUserInfo() == null;
    }

    private WebDriver session() {
        try {
            return browser();
        } catch (java.io.IOException error) {
            throw new IllegalStateException("Could not access the browser session", error);
        }
    }

    private static WebElement labelledControl(org.openqa.selenium.SearchContext scope, String label) {
        return scope.findElements(By.cssSelector("a[href],button,input[type='button'],[role='button']")).stream()
                .filter(element -> element.isDisplayed() && element.isEnabled())
                .filter(element -> element.getAccessibleName().toLowerCase(Locale.ROOT).matches(".*(" + label + ").*"))
                .findFirst().orElse(null);
    }

    private static boolean nonSubmitControl(WebElement control) {
        return !"submit".equals(control.getDomProperty("type"));
    }

    private static WebElement firstVisible(org.openqa.selenium.SearchContext scope, By locator) {
        return scope.findElements(locator).stream().filter(element -> element.isDisplayed() && element.isEnabled())
                .findFirst().orElse(null);
    }

    private WebElement signedOutInterface(WebDriver driver) {
        if (!onPortal()) {
            return null;
        }
        WebElement form = firstVisible(driver, PASSWORD);
        return form == null ? labelledControl(driver, "^(log|sign)[ -]?in$|^login$") : form;
    }

    private static WebElement nonemptyFeedback(WebDriver driver) {
        return driver.findElements(By.cssSelector("[role='alert'], .alert-danger, .validation-summary-errors, "
                + ".field-validation-error, .invalid-feedback, .text-danger")).stream()
                .filter(element -> element.isDisplayed() && !element.getText().isBlank()).findFirst().orElse(null);
    }

    private static WebElement enclosingForm(WebElement field) {
        return field.findElements(By.xpath("./ancestor::form[1]")).stream().findFirst().orElse(null);
    }

    private static void clear(WebElement field) {
        try {
            field.clear();
        } catch (StaleElementReferenceException | NoSuchWindowException ignored) {
            // Navigation disposed of the field or browser window, including its entered value.
        }
    }

    private static boolean enabled(String variable) {
        return "true".equalsIgnoreCase(System.getenv(variable));
    }

    private static boolean empty(String value) {
        return value == null || value.isBlank();
    }

    private record Account(String username, String password, String path) {}
    private record LoginForm(WebElement form, WebElement username, WebElement password) {}
    private record Recovery(WebElement form, WebElement field) {}
}
