import java.io.IOException;
import java.net.URI;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.logging.Level;

import org.openqa.selenium.PageLoadStrategy;
import org.openqa.selenium.WebDriverException;
import org.openqa.selenium.chrome.ChromeDriver;
import org.openqa.selenium.chrome.ChromeOptions;
import org.openqa.selenium.json.Json;
import org.openqa.selenium.logging.LogType;
import org.openqa.selenium.logging.LoggingPreferences;

/** We follow the public Emergency Services link and save the visible state and browser's own requests. */
abstract class AauEmergencyCases extends AauPublicCases {
    private final Json json = new Json();
    private final Map<String, Map<String, Object>> requests = new LinkedHashMap<>();
    private ChromeDriver chrome;

    @Override
    protected ChromeDriver createChromeSession(ChromeOptions options) throws IOException {
        LoggingPreferences logging = new LoggingPreferences();
        logging.enable(LogType.PERFORMANCE, Level.ALL);
        options.setCapability("goog:loggingPrefs", logging);
        // We wait for specific page elements so that unrelated media cannot delay navigation.
        options.setPageLoadStrategy(PageLoadStrategy.EAGER);
        chrome = super.createChromeSession(options);
        try {
            chrome.executeCdpCommand("Network.enable", Map.of());
            return chrome;
        } catch (WebDriverException error) {
            chrome.quit();
            chrome = null;
            throw error;
        }
    }

    @Override
    protected final void checkCase() throws Exception {
        try {
            enterEmergencyDirectory(true);
            environmentDetail("viewport", js().executeScript("return innerWidth + 'x' + innerHeight;"));
            assessDirectory();
        } finally {
            saveDirectoryDom();
            saveFirstPartyRequests();
        }
    }

    /** Our individual cases keep their assertions for published entries, phone formats, or pagination. */
    protected abstract void assessDirectory() throws Exception;

    final Directory observedEmergencyDirectory() throws IOException {
        return settledEmergencyDirectory(this::zeroRecordsInCompletedDirectoryResponse);
    }

    private boolean zeroRecordsInCompletedDirectoryResponse() {
        if (chrome == null) {
            return false;
        }
        try {
            collectBrowserRequests();
        } catch (WebDriverException unavailable) {
            return false;
        }
        var matching = requests.values().stream().filter(this::isDirectoryData).toList();
        if (matching.isEmpty()) {
            return false;
        }
        var latest = matching.getLast();
        return Boolean.TRUE.equals(latest.get("finished")) && !latest.containsKey("failure")
            && latest.get("status") instanceof Number status && status.intValue() == 200
            && Integer.valueOf(0).equals(latest.get("recordCount"))
            && Long.valueOf(0).equals(latest.get("totalCount"));
    }

    private boolean isDirectoryData(Map<String, Object> request) {
        return "GET".equals(request.get("method")) && "api.aau.edu.et".equals(request.get("host"))
            && "/emergencies".equals(request.get("path"))
            && "https://www.aau.edu.et/emergencyservices".equals(request.get("documentOriginAndPath"));
    }

    private void saveDirectoryDom() throws IOException {
        if (chrome == null) {
            return;
        }
        try {
            Object state = js().executeScript("""
                const visible = el => el && el.getClientRects().length > 0
                    && getComputedStyle(el).visibility !== 'hidden';
                const heading = Array.from(document.querySelectorAll('h1,h2'))
                    .find(el => visible(el) && el.innerText.trim() === 'Emergency Services');
                let tableArea = heading;
                while (tableArea && !tableArea.querySelector('table')) tableArea = tableArea.parentElement;
                const area = tableArea && !['BODY','HTML'].includes(tableArea.tagName) ? tableArea : null;
                const table = area?.querySelector('table');
                const labels = controls => Array.from(controls ?? []).filter(visible).map(el => ({
                    text: el.innerText?.trim() ?? '', label: el.getAttribute('aria-label') ?? '',
                    page: el.getAttribute('aria-current') ?? '',
                    disabled: el.matches(':disabled, [aria-disabled=true]')
                }));
                const tableContext = area?.parentElement ?? area;
                return {
                    path: location.pathname, pageReady: document.readyState, viewport: [innerWidth, innerHeight],
                    directoryHeadingVisible: Boolean(heading), tableVisible: Boolean(visible(table)),
                    headers: Array.from(table?.querySelectorAll('thead th') ?? []).filter(visible).map(el => el.innerText.trim()),
                    rows: Array.from(table?.querySelectorAll('tbody tr') ?? []).filter(visible).map(el =>
                        Array.from(el.querySelectorAll('td, th')).map(cell => cell.innerText.trim())),
                    ariaBusy: [area, table, table?.querySelector('tbody')].map(el => el?.getAttribute('aria-busy') ?? null),
                    statusText: Array.from(tableContext?.querySelectorAll('[role=status], [aria-live], p') ?? [])
                        .filter(visible).map(el => el.innerText.trim()).filter(Boolean),
                    pagination: labels(tableContext?.querySelectorAll("nav a, nav button, [aria-current], [aria-label*='page' i]"))
                };
                """);
            writeEvidence("emergency-directory-dom.json", json.toJson(state));
        } catch (WebDriverException error) {
            step("Our scoped directory state was unavailable: " + error.getClass().getSimpleName());
        }
    }

    private void saveFirstPartyRequests() throws IOException {
        if (chrome == null) {
            return;
        }
        try {
            collectBrowserRequests();
            writeEvidence("emergency-browser-requests.json", json.toJson(Map.of(
                "method", "Passive Chrome DevTools log from ordinary website navigation. No direct requests were sent.",
                "scope", "First-party AAU Fetch, XHR, and Emergency Services document requests. Only directory pagination counts are kept from queries and responses.",
                "requests", new ArrayList<>(requests.values()))));
        } catch (WebDriverException error) {
            step("Our passive Chrome browser-request log was unavailable: " + error.getClass().getSimpleName());
        }
    }

    private void collectBrowserRequests() {
        for (var entry : chrome.manage().logs().get(LogType.PERFORMANCE)) {
            Map<?, ?> event = object(object(json.toType(entry.getMessage(), Map.class)).get("message"));
            Map<?, ?> params = object(event.get("params"));
            String id = text(params, "requestId");
            String eventName = text(event, "method");
            if ("Network.requestWillBeSent".equals(eventName)) {
                recordRequest(id, params);
            }
            Map<String, Object> request = requests.get(id);
            if (request == null) {
                continue;
            }
            switch (eventName) {
                case "Network.responseReceived" -> {
                    Map<?, ?> response = object(params.get("response"));
                    request.put("status", response.get("status"));
                    request.put("mimeType", text(response, "mimeType"));
                }
                case "Network.loadingFinished" -> {
                    request.put("finished", true);
                    request.put("encodedDataLength", params.get("encodedDataLength"));
                    describeCachedResponse(id, request);
                }
                case "Network.loadingFailed" -> {
                    request.put("finished", true);
                    request.put("failure", text(params, "errorText"));
                    request.put("blockedReason", text(params, "blockedReason"));
                }
                default -> { }
            }
        }
    }

    private void recordRequest(String id, Map<?, ?> params) {
        String type = text(params, "type");
        Map<?, ?> sent = object(params.get("request"));
        String address = text(sent, "url");
        if (!address.startsWith("https://")) {
            return;
        }
        URI url;
        try {
            url = URI.create(address);
        } catch (IllegalArgumentException malformed) {
            return;
        }
        String host = url.getHost();
        if (host == null || !(host.equals("aau.edu.et") || host.endsWith(".aau.edu.et"))) {
            return;
        }
        String path = url.getPath();
        if (!(type.equals("Fetch") || type.equals("XHR") || type.equals("Document") && path.equals("/emergencyservices"))) {
            return;
        }
        var request = new LinkedHashMap<String, Object>();
        request.put("type", type);
        request.put("method", text(sent, "method"));
        request.put("host", host);
        request.put("path", path);
        request.put("finished", false);
        if ("api.aau.edu.et".equals(host) && "/emergencies".equals(path)) {
            // We record the source document without its query and keep only numeric pagination parameters.
            request.put("documentOriginAndPath", text(params, "documentURL").split("[?#]", 2)[0]);
            String rawQuery = url.getRawQuery();
            if (rawQuery != null) {
                request.put("pagingParameters", List.of(rawQuery.split("&")).stream()
                    .filter(part -> part.matches("(page|limit|size|offset|take|skip)=\\d{1,8}")).toList());
            }
        }
        requests.put(id, request);
    }

    private void describeCachedResponse(String id, Map<String, Object> request) {
        Object mimeType = request.get("mimeType");
        if (mimeType == null || !mimeType.toString().contains("json")
                || !request.get("path").toString().toLowerCase(java.util.Locale.ROOT).contains("emergenc")) {
            return;
        }
        try {
            // We inspect only an already-received response, keeping property names and list counts.
            Map<?, ?> cached = chrome.executeCdpCommand("Network.getResponseBody", Map.of("requestId", id));
            String payload = text(cached, "body");
            if (!Boolean.TRUE.equals(cached.get("base64Encoded")) && payload.length() <= 200_000) {
                Object value = json.toType(payload, Object.class);
                request.put("jsonShape", shape(value, 0));
                if (isDirectoryData(request) && value instanceof Map<?, ?> data
                        && data.get("items") instanceof List<?> items && data.get("total") instanceof Number total) {
                    request.put("recordCount", items.size());
                    request.put("totalCount", total.longValue());
                }
            }
        } catch (RuntimeException unreadable) {
            request.put("jsonShape", "unavailable");
        }
    }

    private Object shape(Object value, int depth) {
        if (value instanceof List<?> list) {
            var result = new LinkedHashMap<String, Object>();
            result.put("arrayLength", list.size());
            if (!list.isEmpty() && depth < 2) {
                result.put("firstItemShape", shape(list.getFirst(), depth + 1));
            }
            return result;
        }
        if (value instanceof Map<?, ?> map && depth < 3) {
            var result = new LinkedHashMap<String, Object>();
            map.entrySet().stream().limit(30).forEach(entry ->
                result.put(String.valueOf(entry.getKey()), shape(entry.getValue(), depth + 1)));
            return result;
        }
        return value == null ? "null" : value.getClass().getSimpleName();
    }

    private Map<?, ?> object(Object value) {
        return value instanceof Map<?, ?> map ? map : Map.of();
    }

    private String text(Map<?, ?> values, String key) {
        return values.get(key) == null ? "" : values.get(key).toString();
    }
}
