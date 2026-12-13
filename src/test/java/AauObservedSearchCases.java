import java.io.IOException;
import java.net.URI;
import java.net.URLDecoder;
import java.nio.charset.StandardCharsets;
import java.time.Duration;
import java.util.ArrayList;
import java.util.Base64;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.concurrent.TimeUnit;

import org.openqa.selenium.By;
import org.openqa.selenium.JavascriptExecutor;
import org.openqa.selenium.Keys;
import org.openqa.selenium.TimeoutException;
import org.openqa.selenium.WebDriverException;
import org.openqa.selenium.WebElement;
import org.openqa.selenium.chrome.ChromeDriver;
import org.openqa.selenium.chrome.ChromeOptions;
import org.openqa.selenium.json.Json;
import org.openqa.selenium.logging.LogType;
import org.openqa.selenium.logging.LoggingPreferences;
import org.openqa.selenium.support.ui.WebDriverWait;

/** We review the result panel and the browser's own traffic after normal search actions. */
abstract class AauObservedSearchCases extends AauPublicCases {
    private static final By HEADER_ICON = By.cssSelector("img[src='/images/carbon-search.svg']");
    private static final By HEADER_FIELD = By.cssSelector("input[placeholder='Search here....']");
    private static final By FIELD = By.cssSelector("input[placeholder='START YOUR SEARCH']");
    private static final By SUBMIT = By.xpath("//input[@placeholder='START YOUR SEARCH']/parent::div/button");
    private static final Duration MAX_WAIT = Duration.ofSeconds(20);
    private static final Duration MIN_OBSERVATION = Duration.ofSeconds(6);
    private static final Duration STABLE_FOR = Duration.ofSeconds(2);
    private static final Set<String> RECORD_KEYS = Set.of("data", "results", "searchresults", "items", "records", "content", "result");
    private static final Set<String> CATEGORY_KEYS = Set.of("news", "announcement", "announcements", "events", "event");

    private final Json json = new Json();
    private final Map<String, Request> requests = new LinkedHashMap<>();
    private final List<String> knownSearchRoutes = new ArrayList<>();

    @Override
    protected ChromeDriver createChromeSession(ChromeOptions options) throws IOException {
        LoggingPreferences preferences = new LoggingPreferences();
        preferences.enable(LogType.PERFORMANCE, java.util.logging.Level.ALL);
        options.setCapability("goog:loggingPrefs", preferences);
        ChromeDriver chrome = super.createChromeSession(options);
        try {
            chrome.executeCdpCommand("Network.enable", Map.of());
            return chrome;
        } catch (WebDriverException error) {
            chrome.quit();
            throw error;
        }
    }

    protected SearchResultState headerSearch(String keyword, String label) throws IOException {
        desktop(HOME);
        WebElement icon = clickable(HEADER_ICON);
        scroll(icon);
        icon.click();
        WebElement field = visible(HEADER_FIELD);
        field.sendKeys(keyword);
        startObservation();
        step("Submit the public homepage search once with keyword [" + keyword + "]");
        field.sendKeys(Keys.ENTER);
        return observeOutcome(keyword, label, null);
    }

    // We set the keyword in the visible main field and use its own Search button.
    protected SearchResultState mainSearch(String keyword, String label) throws IOException {
        WebElement field = visible(FIELD);
        Map<?, ?> before = userState();
        field.sendKeys(Keys.chord(Keys.CONTROL, "a"), Keys.BACK_SPACE);
        if (!keyword.isEmpty()) {
            field.sendKeys(keyword);
        }
        if (!keyword.equals(field.getDomProperty("value"))) {
            block("The search field did not accept the intended text");
        }
        WebElement button = visible(SUBMIT);
        startObservation();
        step("Use the main website Search control once with keyword [" + keyword + "]");
        if (button.isEnabled() && !"true".equals(button.getDomAttribute("aria-disabled"))) {
            button.click();
        }
        return observeOutcome(keyword, label, before);
    }

    protected void requireLibraryBaseline(SearchResultState state) {
        if (!state.relatedLibraryCards() || !state.controlsUsable()) {
            block("A visible, relevant library baseline and usable controls could not be established");
        }
    }

    protected void assessNoMatchFeedback(SearchResultState state) throws IOException {
        if (!state.completedNoMatch()) {
            block("A completed no-match response could not be independently confirmed");
        }
        expect(state.noResultsMessage(), "clear no-results feedback after a completed unmatched query", state.visualSummary());
        expect(state.controlsUsable(), "usable search controls", state.visualSummary());
        completeAssessment();
    }

    protected boolean draftTextWorksAfterEmpty() throws IOException {
        WebElement field = visible(FIELD);
        field.sendKeys(LIBRARY);
        try {
            return LIBRARY.equals(field.getDomProperty("value")) && clickable(SUBMIT).isEnabled();
        } finally {
            field.sendKeys(Keys.chord(Keys.CONTROL, "a"), Keys.BACK_SPACE);
        }
    }

    private SearchResultState observeOutcome(String keyword, String label, Map<?, ?> before) throws IOException {
        var observations = new ArrayList<Map<String, Object>>();
        long start = System.nanoTime();
        long[] unchangedSince = {start};
        var previous = new ArrayList<Map<?, ?>>();
        boolean[] stable = {false};
        try {
            // We wait for a stable visible state and watch for matching browser activity before judging the result.
            new WebDriverWait(browser(), MAX_WAIT).pollingEvery(Duration.ofMillis(500)).until(driver -> {
                try {
                    collectBrowserEvents(keyword);
                    Map<?, ?> visual = userState();
                    long now = System.nanoTime();
                    observations.add(Map.of("elapsedMs", TimeUnit.NANOSECONDS.toMillis(now - start), "visible", visual));
                    if (previous.isEmpty() || !previous.getFirst().equals(visual) || yes(visual, "busy")) {
                        unchangedSince[0] = now;
                        previous.clear();
                        previous.add(visual);
                    }
                    stable[0] = yes(visual, "fieldPresent") && textValue(visual, "input").equals(keyword)
                        && now - start >= MIN_OBSERVATION.toNanos() && now - unchangedSince[0] >= STABLE_FOR.toNanos()
                        && requests.values().stream().noneMatch(request -> !request.finished && !request.failed);
                    if (!stable[0]) {
                        return false;
                    }
                    SearchResultState current = from(visual, keyword, before);
                    return current.completedNoMatch() || current.relatedLibraryCards() || current.emptySubmissionFinished();
                } catch (IOException error) {
                    throw new java.io.UncheckedIOException(error);
                }
            });
        } catch (TimeoutException timeout) {
            step("The bounded UI/request observation ended without an independent completion signal");
        }
        collectBrowserEvents(keyword);
        Map<?, ?> visual = userState();
        environmentDetail("viewport", visual.get("viewport"));
        Map<String, Object> evidence = new LinkedHashMap<>();
        evidence.put("keyword", keyword);
        evidence.put("before", before);
        evidence.put("stable", stable[0]);
        evidence.put("observations", observations);
        evidence.put("final", visual);
        evidence.put("browserOwnRequests", requests.values().stream().map(Request::summary).toList());
        // We keep the visible timeline and matching browser responses beside the final screenshot.
        writeEvidence(label + "-ui-and-request.json", json.toJson(evidence));
        capturePage(label);
        SearchResultState finalState = from(visual, keyword, before);
        return stable[0] ? finalState : new SearchResultState(false, false, false, false, false, finalState.visualSummary());
    }

    private SearchResultState from(Map<?, ?> visual, String keyword, Map<?, ?> before) {
        int results = ((Number) visual.get("count")).intValue();
        String feedback = textValue(visual, "feedback");
        String validation = textValue(visual, "validation");
        boolean noResultsMessage = noResultsMessage(feedback);
        boolean responseHasNoCards = requests.values().stream().anyMatch(r -> r.success() && Integer.valueOf(0).equals(r.records));
        boolean usable = yes(visual, "fieldUsable") && yes(visual, "searchUsable");
        boolean library = LIBRARY.equalsIgnoreCase(keyword) && results > 0
            && textValue(visual, "resultTitles").toLowerCase(Locale.ROOT).contains(LIBRARY);
        boolean previousCardsRemoved = before != null && ((Number) before.get("count")).intValue() > 0 && results == 0;
        boolean explicitEmptyGuidance = keyword.isEmpty() && (!validation.isBlank() || !feedback.isBlank());
        boolean emptyFinished = keyword.isEmpty() && (explicitEmptyGuidance || responseHasNoCards
            || previousCardsRemoved && requests.values().stream().noneMatch(request -> !request.success()));
        return new SearchResultState(!keyword.isEmpty() && results == 0 && (responseHasNoCards || noResultsMessage),
            noResultsMessage, usable, library, emptyFinished,
            "result count " + results + "; feedback [" + feedback + "]; validation [" + validation
            + "]; controls usable " + usable + "; completed zero-count browser response " + responseHasNoCards);
    }

    private Map<?, ?> userState() throws IOException {
        return (Map<?, ?>) ((JavascriptExecutor) browser()).executeScript("""
            const f = document.querySelector("input[placeholder='START YOUR SEARCH']");
            const b = f?.parentElement?.querySelector('button');
            const r = document.querySelector('div.listOfResult');
            const a = f?.parentElement?.parentElement?.parentElement?.parentElement?.parentElement;
            const visible = element => element && element.getClientRects().length > 0 && getComputedStyle(element).visibility !== 'hidden';
            const usable = element => visible(element) && !element.disabled && element.getAttribute('aria-disabled') !== 'true';
            const titles = Array.from(r?.querySelectorAll('div.announcement a.title') ?? []).filter(visible).map(el => el.innerText.trim());
            const notices = Array.from(a?.querySelectorAll("[role='alert'], [role='status'], [aria-live], p, small") ?? [])
                .filter(visible).map(el => el.innerText.trim()).filter(value => /no results|no match|nothing found|no data|please enter|keyword.*required|please type/i.test(value));
            const resultText = titles.length === 0 && visible(r) ? r.innerText.trim() : '';
            const feedback = Array.from(new Set([...notices, resultText].filter(Boolean))).join(' | ');
            return { fieldPresent: Boolean(f), input: f?.value ?? '', fieldUsable: usable(f) && !f.readOnly,
                searchUsable: usable(b), resultsPresent: Boolean(r), count: titles.length, resultTitles: titles.join(' | '),
                feedback, validation: f?.validationMessage ?? '', busy: document.readyState !== 'complete'
                    || Boolean(Array.from(a?.querySelectorAll("[aria-busy='true'], [role='progressbar'], .animate-spin") ?? []).find(visible)),
                viewport: `${innerWidth}x${innerHeight}` };
            """);
    }

    private void startObservation() throws IOException {
        browser().manage().logs().get(LogType.PERFORMANCE);
        requests.clear();
    }

    private void collectBrowserEvents(String keyword) throws IOException {
        ChromeDriver chrome = (ChromeDriver) browser();
        for (var entry : chrome.manage().logs().get(LogType.PERFORMANCE)) {
            Map<?, ?> event = map(map(json.toType(entry.getMessage(), Map.class)).get("message"));
            Map<?, ?> params = map(event.get("params"));
            String method = textValue(event, "method");
            String id = textValue(params, "requestId");
            if (id.isBlank()) {
                continue;
            }
            if ("Network.requestWillBeSent".equals(method)) {
                trackSearchRequest(id, params, keyword);
            }
            Request request = requests.get(id);
            if (request == null) {
                continue;
            }
            if ("Network.responseReceived".equals(method)) {
                Map<?, ?> response = map(params.get("response"));
                request.status = ((Number) response.get("status")).intValue();
                request.mime = textValue(response, "mimeType");
            } else if ("Network.loadingFinished".equals(method)) {
                request.finished = true;
                if (request.success()) {
                    if (!knownSearchRoutes.contains(request.route)) {
                        knownSearchRoutes.add(request.route);
                    }
                    request.records = responseCount(chrome, id);
                }
            } else if ("Network.loadingFailed".equals(method)) {
                request.failed = true;
            }
        }
    }

    private void trackSearchRequest(String id, Map<?, ?> params, String keyword) {
        String type = textValue(params, "type");
        if (!type.equals("Fetch") && !type.equals("XHR")) {
            return;
        }
        Map<?, ?> request = map(params.get("request"));
        String url = textValue(request, "url");
        URI uri = URI.create(url);
        String host = uri.getHost();
        if (host == null || !(host.equals("aau.edu.et") || host.endsWith(".aau.edu.et"))) {
            return;
        }
        String route = textValue(request, "method") + " " + host + uri.getPath();
        boolean exactTestQuery = !keyword.isEmpty() && (URLDecoder.decode(url, StandardCharsets.UTF_8).contains(keyword)
            || textValue(request, "postData").contains(keyword));
        // Empty submission may reuse the search route just identified from the baseline.
        if (exactTestQuery || keyword.isEmpty() && knownSearchRoutes.contains(route)) {
            requests.put(id, new Request(route, exactTestQuery ? "documented keyword" : "baseline search route after empty click"));
        }
    }

    private Integer responseCount(ChromeDriver chrome, String id) {
        try {
            // This reads Chrome's already-received response. It does not send a request to the website.
            Map<String, Object> cached = chrome.executeCdpCommand("Network.getResponseBody", Map.of("requestId", id));
            String body = textValue(cached, "body");
            if (yes(cached, "base64Encoded")) {
                body = new String(Base64.getDecoder().decode(body), StandardCharsets.UTF_8);
            }
            return body.length() <= 2_000_000 ? countRecords(json.toType(body, Object.class), 0) : null;
        } catch (WebDriverException | IllegalArgumentException error) {
            return null;
        }
    }

    private Integer countRecords(Object value, int depth) {
        if (value instanceof List<?> list) {
            return list.size();
        }
        if (!(value instanceof Map<?, ?> map) || depth >= 3 || Boolean.FALSE.equals(map.get("success"))
                || map.get("error") instanceof String error && !error.isBlank()) {
            return null;
        }
        var categories = new ArrayList<Integer>();
        for (var entry : map.entrySet()) {
            String key = entry.getKey().toString().toLowerCase(Locale.ROOT).replace("_", "").replace("-", "");
            if (RECORD_KEYS.contains(key)) {
                Integer records = countRecords(entry.getValue(), depth + 1);
                if (records != null) {
                    return records;
                }
            } else if (CATEGORY_KEYS.contains(key) && entry.getValue() instanceof List<?> list) {
                categories.add(list.size());
            }
        }
        return categories.isEmpty() ? null : categories.stream().mapToInt(Integer::intValue).sum();
    }

    private static Map<?, ?> map(Object value) {
        return value instanceof Map<?, ?> result ? result : Map.of();
    }

    private static String textValue(Map<?, ?> map, String key) {
        Object value = map.get(key);
        return value == null ? "" : value.toString();
    }

    private static boolean yes(Map<?, ?> map, String key) {
        return Boolean.TRUE.equals(map.get(key));
    }

    private static final class Request {
        private final String route;
        private final String association;
        private int status;
        private boolean finished;
        private boolean failed;
        private String mime = "";
        private Integer records;

        private Request(String route, String association) {
            this.route = route;
            this.association = association;
        }

        private boolean success() {
            return finished && !failed && status >= 200 && status < 300;
        }

        private Map<String, Object> summary() {
            Map<String, Object> record = new LinkedHashMap<>();
            record.put("routeWithoutQuery", route);
            record.put("association", association);
            record.put("httpStatus", status);
            record.put("finished", finished);
            record.put("failed", failed);
            record.put("contentType", mime);
            record.put("recognizedResultCount", records);
            return record;
        }
    }

    protected record SearchResultState(boolean completedNoMatch, boolean noResultsMessage, boolean controlsUsable,
            boolean relatedLibraryCards, boolean emptySubmissionFinished, String visualSummary) { }
}
