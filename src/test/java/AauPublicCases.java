import java.io.IOException;
import java.net.URI;
import java.time.Duration;
import java.time.LocalDate;
import java.time.Month;
import java.time.YearMonth;
import java.time.format.DateTimeFormatter;
import java.time.format.DateTimeParseException;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.function.BooleanSupplier;
import java.util.function.Function;
import java.util.regex.Pattern;

import org.openqa.selenium.By;
import org.openqa.selenium.Dimension;
import org.openqa.selenium.JavascriptExecutor;
import org.openqa.selenium.Keys;
import org.openqa.selenium.StaleElementReferenceException;
import org.openqa.selenium.TimeoutException;
import org.openqa.selenium.WebDriver;
import org.openqa.selenium.WebElement;
import org.openqa.selenium.interactions.Actions;
import org.openqa.selenium.support.ui.Select;
import org.openqa.selenium.support.ui.WebDriverWait;

/** Public directory, archive, search and Programs interactions reused by TC01 through TC19. */
abstract class AauPublicCases extends AauCase {
    static final String HOME = "https://www.aau.edu.et/";
    static final String CONTACT = HOME + "contactus";
    static final String ARCHIVES = HOME + "archives";
    static final String PORTAL = "https://portal.aau.edu.et/";
    static final String LIBRARY = "library";
    static final String UNMATCHED = "zzqaunmatched20261126";
    static final YearMonth NOVEMBER = YearMonth.of(2026, 11);
    static final YearMonth OCTOBER = YearMonth.of(2026, 10);
    static final String WORKSHOP = "Addis Ababa University and Martin Luther University Open International Workshop on Just Transitions and Climate Governance";
    static final String ANNOUNCEMENT = "External Vaccancy Announcement";
    static final List<String> CAMPUS_NAMES = List.of("Sefereselam Campus", "Commerce Campus");
    static final List<String> EMERGENCY_HEADERS = List.of("Office", "Service", "Phone Number");
    private static final By EMERGENCY_LINK = By.xpath("//h3[normalize-space()='Essentials']/parent::div//a[normalize-space()='Emergency Services']");
    private static final By DIRECTORY_AREA = By.xpath("./ancestor::div[.//table][1]");
    private static final By EMERGENCY_STATUS = By.cssSelector(
        "tbody td[colspan], [role='status'], [aria-live], [data-state='empty'], p");
    private static final By EMERGENCY_LOADING = By.cssSelector(
        "[aria-busy='true'], [role='progressbar'], [data-loading='true'], .animate-spin, .animate-pulse, .skeleton");
    private static final Pattern EMERGENCY_EMPTY = Pattern.compile(
        "^(?:no (?:matching )?(?:(?:emergency(?: services?)?|directory) )?"
            + "(?:contacts?|contact entries|entries|records?|results?|services?|data|information)"
            + "(?: (?:were )?(?:found|available|to display|published))?"
            + "|there are no (?:emergency )?(?:services?|contacts?|entries|records?)(?: to display| available)?"
            + "|0 (?:emergency )?(?:contacts|entries|records)(?: to display| found)?)[.!]?$",
        Pattern.CASE_INSENSITIVE);
    private static final By DIRECTORY_PAGINATION = By.cssSelector("nav[aria-label='pagination']");
    private static final By PREVIOUS = By.cssSelector("a[aria-label='Go to previous page'], button[aria-label='Go to previous page']");
    private static final By NEXT = By.cssSelector("a[aria-label='Go to next page'], button[aria-label='Go to next page']");
    private static final By ARCHIVE_MONTH = By.cssSelector("select#month");
    private static final By ARCHIVE_YEAR = By.cssSelector("select#year");
    private static final By APPLY_ARCHIVE = By.xpath("//button[normalize-space()='Get Archive']");
    private static final By CARDS = By.cssSelector("div.announcement a.title");
    private static final By SEARCH_ICON = By.cssSelector("img[src='/images/carbon-search.svg']");
    private static final By HEADER_SEARCH = By.cssSelector("input[placeholder='Search here....']");
    private static final By MAIN_SEARCH = By.cssSelector("input[placeholder='START YOUR SEARCH']");
    private static final By SUBMIT_SEARCH = By.xpath("//input[@placeholder='START YOUR SEARCH']/parent::div/button");
    private static final By SEARCH_AREA = By.xpath("//input[@placeholder='START YOUR SEARCH']/ancestor::div[5]");
    private static final By SEARCH_RESULTS = By.cssSelector("div.listOfResult div.announcement a.title");
    private static final By PROGRAMS = By.xpath("//*[@id='navbarNav']//*[self::a or self::button][normalize-space()='Programs'] | //nav//*[self::a or self::button][normalize-space()='Programs']");
    private static final By PORTAL_LANDING = By.xpath("//h2[normalize-space()='Login to your account'] | //h3[normalize-space()='Online Exams' or normalize-space()='Apply for Admission' or normalize-space()='Alumni Services']");
    private static final Pattern EMPTY = Pattern.compile("(?is).*\\b(?:no (?:matching |search |archive )?(?:results?|matches|records?|items?|news|announcements?)|nothing found|no data|no (?:.*?) found for)\\b.*");
    private static final Pattern LOADING = Pattern.compile("(?i)^(loading|searching|please wait)([. …!]+)?$");

    record Directory(WebElement heading, WebElement area, WebElement table, List<String> headers, List<List<String>> rows) {}
    record EmergencySignal(List<String> headers, List<List<String>> rows, String emptyMessage,
                           boolean loading, boolean completionDeclared, boolean emptyDataResponse) {}
    record Pagination(String selected, List<String> controls, WebElement previous, WebElement next) {}
    record ArchiveEntry(String title, String dateText, LocalDate date, WebElement link) {}
    record ArchivePage(YearMonth period, List<ArchiveEntry> entries, String feedback, boolean complete) {}
    record ArchiveSignal(List<String> records, String emptyMessage) {}
    record Detail(String url, String headings, String text, boolean visibleError, boolean complete) {}
    record SearchResult(String title, String href, String context, WebElement link) {}
    record SearchPage(String keyword, List<SearchResult> results, String feedback, boolean noResults,
                      boolean controlsUsable, boolean complete, String completionSignal) {}
    record ProgramsResult(String menuChoice, Detail detail, boolean landingUnchanged) {}

    final void desktop(String url) throws IOException {
        browser().manage().window().setSize(new Dimension(1440, 960));
        open(url);
    }

    final JavascriptExecutor js() throws IOException {
        return (JavascriptExecutor) browser();
    }

    final void scroll(WebElement element) throws IOException {
        js().executeScript("arguments[0].scrollIntoView({block:'center'});", element);
    }

    final WebElement firstShown(WebElement root, By selector) {
        return root.findElements(selector).stream().filter(WebElement::isDisplayed).findFirst().orElse(null);
    }

    final WebElement firstShown(WebDriver root, By selector) {
        return root.findElements(selector).stream().filter(WebElement::isDisplayed).findFirst().orElse(null);
    }

    final <T> T observe(int seconds, Function<WebDriver, T> condition) throws IOException {
        try {
            return new WebDriverWait(browser(), Duration.ofSeconds(seconds))
                .ignoring(StaleElementReferenceException.class).until(condition);
        } catch (TimeoutException incomplete) {
            return null;
        }
    }

    final String text(WebElement element) {
        return element == null ? "" : element.getText().strip();
    }

    final String normalized(String value) {
        return value == null ? "" : value.replaceAll("(?U)\\s+", " ").strip();
    }

    final boolean isPublicAauLink(String href) {
        if (href == null || href.isBlank()) {
            return false;
        }
        try {
            URI location = URI.create(href);
            return "https".equals(location.getScheme()) && location.getRawUserInfo() == null
                && location.getPort() == -1
                && ("www.aau.edu.et".equals(location.getHost()) || "portal.aau.edu.et".equals(location.getHost()));
        } catch (IllegalArgumentException invalid) {
            return false;
        }
    }

    final boolean clickPublicLink(WebElement link) throws IOException {
        String before = browser().getCurrentUrl();
        Set<String> windowsBefore = new LinkedHashSet<>(browser().getWindowHandles());
        String href = link.getAttribute("href");
        if (!isPublicAauLink(href)) {
            block("The selected link has no scoped public AAU destination: " + text(link));
        }
        step("Selecting " + text(link) + " with public path " + URI.create(href).getPath());
        scroll(link);
        link.click();
        return observe(10, driver -> {
            List<String> newWindows = driver.getWindowHandles().stream().filter(handle -> !windowsBefore.contains(handle)).toList();
            if (newWindows.size() == 1) {
                driver.switchTo().window(newWindows.getFirst());
                return true;
            }
            return sameLocationIgnoringFragment(before, driver.getCurrentUrl()) ? null : Boolean.TRUE;
        }) != null;
    }

    /** A hash-only change can move the viewport without loading a different destination. */
    static boolean sameLocationIgnoringFragment(String before, String after) {
        return before.split("#", 2)[0].equals(after.split("#", 2)[0]);
    }

    final void enterEmergencyDirectory() throws IOException {
        enterEmergencyDirectory(false);
    }

    final void enterEmergencyDirectory(boolean openCopiedAddressIfClickStaysOnHomepage) throws IOException {
        desktop(HOME);
        WebElement footer = visible(EMERGENCY_LINK);
        scroll(footer);
        capturePage("emergency-footer-link");
        String href = footer.getAttribute("href");
        boolean leftHomepage = clickPublicLink(footer);
        if (!leftHomepage && openCopiedAddressIfClickStaysOnHomepage
                && isPublicAauLink(href) && sameLocationIgnoringFragment(HOME, browser().getCurrentUrl())) {
            step("The first link click stayed on the homepage. Open its verified public address as a content check");
            open(href);
        }
        visible(directoryHeading("Emergency Services"));
    }

    private By directoryHeading(String heading) {
        return By.xpath("//*[self::h1 or self::h2][normalize-space(.)='" + heading + "']");
    }

    final Directory directory(String heading, boolean allowDataTime) throws IOException {
        WebElement headingElement = visible(directoryHeading(heading));
        // The table and pagination sit in the section containing the heading, not in a sitewide table.
        WebElement area = waitFor(driver -> headingElement.findElements(DIRECTORY_AREA).stream().findFirst().orElse(null));
        WebElement table = waitFor(driver -> firstShown(area, By.tagName("table")));
        if (allowDataTime) {
            // A loaded table may legitimately have no data. This bounded observation records that state.
            observe(8, driver -> !tableRows(table).isEmpty() || EMPTY.matcher(text(area)).matches() ? Boolean.TRUE : null);
        }
        List<String> headers = table.findElements(By.cssSelector("thead th, tr:first-child th")).stream()
            .filter(WebElement::isDisplayed).map(this::text).toList();
        return new Directory(headingElement, area, table, headers, tableRows(table));
    }

    /** We assess directory content and controls after establishing a reliable state for the page. */
    final Directory settledEmergencyDirectory(BooleanSupplier finishedEmptyData) throws IOException {
        EmergencySettling settling = new EmergencySettling();
        long began = System.nanoTime();
        StringBuilder trace = new StringBuilder(caseId() + " scoped directory readiness. Wait limit: 16 seconds.\n");
        String[] lastDiagnostic = {""};
        Directory settled = null;
        try {
            settled = observe(16, driver -> {
                WebElement heading = firstShown(driver, directoryHeading("Emergency Services"));
                WebElement area = heading == null ? null : firstShown(heading, DIRECTORY_AREA);
                WebElement table = area == null ? null : firstShown(area, By.tagName("table"));
                if (table == null) {
                    boolean loading = heading != null && emergencyLoading(heading.findElement(By.xpath("../..")));
                    settling.ready(new EmergencySignal(List.of(), List.of(), "", loading, false, false), 0);
                    String diagnostic = "heading visible=" + (heading != null) + ", table visible=false, loading=" + loading;
                    if (!diagnostic.equals(lastDiagnostic[0])) {
                        trace.append(Duration.ofNanos(System.nanoTime() - began).toMillis()).append(" ms: ")
                            .append(diagnostic).append('\n');
                        lastDiagnostic[0] = diagnostic;
                    }
                    return null;
                }
                List<String> headers = table.findElements(By.cssSelector("thead th, tr:first-child th")).stream()
                    .filter(WebElement::isDisplayed).map(this::text).toList();
                // Blank placeholders are not displayed contact data. Keep partial real rows for the content checks.
                List<List<String>> rows = tableRows(table).stream()
                    .filter(row -> row.stream().anyMatch(cell -> !cell.isBlank()))
                    .filter(row -> row.size() != 1 || !EMERGENCY_EMPTY.matcher(normalized(row.getFirst())).matches())
                    .toList();
                boolean loading = emergencyLoading(area);
                String message = area.findElements(EMERGENCY_STATUS).stream().filter(WebElement::isDisplayed)
                    .map(this::text).map(this::normalized)
                    .filter(label -> EMERGENCY_EMPTY.matcher(label).matches()).findFirst().orElse("");
                boolean declared = directoryComplete(area) || directoryComplete(table)
                    || table.findElements(By.tagName("tbody")).stream().anyMatch(this::directoryComplete);
                long elapsed = Duration.ofNanos(System.nanoTime() - began).toMillis();
                boolean emptyDataResponse = finishedEmptyData.getAsBoolean();
                EmergencySignal signal = new EmergencySignal(headers, rows, message, loading, declared, emptyDataResponse);
                boolean ready = settling.ready(signal, elapsed);
                String diagnostic = "headers=" + headers + ", displayed rows=" + rows.size() + ", loading=" + loading
                    + ", explicit empty text=[" + message + "], completion marker=" + declared
                    + ", completed empty data response=" + emptyDataResponse
                    + ", loading seen=" + settling.loadingWasSeen + ", settled=" + ready;
                if (!diagnostic.equals(lastDiagnostic[0])) {
                    trace.append(elapsed).append(" ms: ").append(diagnostic).append('\n');
                    lastDiagnostic[0] = diagnostic;
                }
                return ready ? new Directory(heading, area, table, headers, rows) : null;
            });
        } finally {
            trace.append("Finished after ").append(Duration.ofNanos(System.nanoTime() - began).toMillis())
                .append(" ms. Confirmed directory state: ").append(settled != null).append('\n');
            writeEvidence("emergency-readiness.txt", trace.toString());
        }
        if (settled == null) {
            step("No stable contact rows or positively completed scoped empty state was established");
            capturePage("emergency-readiness-unresolved");
            block("Emergency Services did not provide stable displayed contact rows or a confirmed completed empty state");
        }
        return settled;
    }

    private boolean emergencyLoading(WebElement area) {
        return "true".equals(area.getDomAttribute("aria-busy")) || "true".equals(area.getDomAttribute("data-loading"))
            || firstShown(area, EMERGENCY_LOADING) != null || markedLoading(area);
    }

    private boolean directoryComplete(WebElement region) {
        String state = region.getDomAttribute("data-state");
        return region.isDisplayed() && ("false".equals(region.getDomAttribute("aria-busy"))
            || state != null && List.of("loaded", "complete", "empty").contains(state));
    }

    static final class EmergencySettling {
        private EmergencySignal candidate;
        private long unchangedSince;
        private boolean loadingWasSeen;

        boolean ready(EmergencySignal current, long elapsedMillis) {
            loadingWasSeen |= current.loading();
            boolean hasRows = !current.rows().isEmpty();
            boolean showsEmpty = !current.emptyMessage().isBlank();
            // We verify completion separately from the blank table. An elapsed wait proves neither.
            boolean completedEmpty = current.emptyDataResponse()
                || showsEmpty && (loadingWasSeen || current.completionDeclared());
            if (current.loading() || current.headers().isEmpty() || (hasRows ? showsEmpty : !completedEmpty)) {
                candidate = null;
                return false;
            }
            if (!current.equals(candidate)) {
                candidate = current;
                unchangedSince = elapsedMillis;
                return false;
            }
            return elapsedMillis - unchangedSince >= 1000;
        }
    }

    private List<List<String>> tableRows(WebElement table) {
        List<List<String>> rows = new ArrayList<>();
        for (WebElement row : table.findElements(By.cssSelector("tbody tr"))) {
            if (!row.isDisplayed()) {
                continue;
            }
            List<String> cells = row.findElements(By.cssSelector("td, th[scope='row']")).stream()
                .filter(WebElement::isDisplayed).map(this::text).toList();
            if (cells.size() > 1 || cells.size() == 1 && !EMPTY.matcher(cells.getFirst()).matches()) {
                rows.add(cells);
            }
        }
        return rows;
    }

    final Pagination pagination(Directory directory) {
        WebElement nav = firstShown(directory.area(), DIRECTORY_PAGINATION);
        if (nav == null) {
            nav = firstShown(directory.heading().findElement(By.xpath("../..")), DIRECTORY_PAGINATION);
        }
        if (nav == null) {
            return new Pagination("not displayed", List.of(), null, null);
        }
        WebElement current = firstShown(nav, By.cssSelector("[aria-current='page']"));
        List<String> controls = nav.findElements(By.cssSelector("a, button")).stream().filter(WebElement::isDisplayed)
            .map(control -> text(control) + " [" + control.getDomAttribute("aria-label") + "] disabled=" + disabled(control)).toList();
        return new Pagination(text(current), controls, firstShown(nav, PREVIOUS), firstShown(nav, NEXT));
    }

    final boolean disabled(WebElement control) {
        return control != null && (!control.isEnabled() || "true".equals(control.getDomAttribute("aria-disabled"))
            || control.getDomAttribute("disabled") != null);
    }

    final void saveDirectory(String label, Directory directory) throws IOException {
        Pagination page = pagination(directory);
        scroll(directory.heading());
        capturePage(label);
        writeEvidence(label + "-rows.txt", "Headers " + directory.headers() + "\nPage " + page.selected()
            + "\nControls " + page.controls() + "\nRows " + directory.rows().size() + "\n" +
            String.join("\n", directory.rows().stream().map(cells -> String.join(" | ", cells)).toList()));
    }

    final Directory nextDirectory(Directory current, String heading) throws IOException {
        Pagination before = pagination(current);
        if (before.next() == null || disabled(before.next())) {
            return null;
        }
        scroll(before.next());
        before.next().click();
        waitFor(driver -> {
            try {
                return !before.selected().equals(pagination(current).selected()) || !current.rows().equals(tableRows(current.table()));
            } catch (StaleElementReferenceException replaced) {
                return true;
            }
        });
        return directory(heading, true);
    }

    final Map<String, String> campusPhones(String phase) throws IOException {
        Map<String, String> found = new LinkedHashMap<>();
        Set<List<List<String>>> visited = new LinkedHashSet<>();
        Directory page = directory("Contact us", true);
        for (int pageNumber = 1; pageNumber <= 40; pageNumber++) {
            if (!visited.add(page.rows())) {
                block("Contact us repeated a previously inspected directory page");
            }
            int column = page.headers().indexOf("Phone Number");
            if (column < 1) {
                block("The documented Phone Number column could not be identified: " + page.headers());
            }
            for (WebElement row : page.table().findElements(By.cssSelector("tbody tr"))) {
                if (!row.isDisplayed()) {
                    continue;
                }
                List<WebElement> cells = row.findElements(By.xpath("./td | ./th[@scope='row']"));
                if (cells.size() > column && CAMPUS_NAMES.contains(text(cells.getFirst()))) {
                    String campus = text(cells.getFirst());
                    if (found.containsKey(campus)) {
                        continue;
                    }
                    String phone = text(cells.get(column));
                    found.put(campus, phone);
                    step("Contact page " + pageNumber + " " + campus + " displayed Phone Number [" + phone + "]");
                    scroll(row);
                    capturePage(phase + "-" + campus.toLowerCase(Locale.ROOT).replace(' ', '-'));
                }
            }
            if (found.size() == CAMPUS_NAMES.size()) {
                break;
            }
            Directory next = nextDirectory(page, "Contact us");
            if (next == null) {
                break;
            }
            page = next;
        }
        writeEvidence(phase + "-campuses.txt", "Requested entries " + CAMPUS_NAMES + "\nFound " + found);
        return found;
    }

    final boolean explicitlyUnavailable(String value) {
        return normalized(value).matches("(?i)(?:n/?a|not (?:available|provided|published|listed|applicable)|unavailable|none|no (?:public )?(?:phone|telephone)(?: number)?(?: available| listed| provided)?)\\.?");
    }

    final boolean unexplainedPlaceholder(String value) {
        return normalized(value).matches("(?i)(?:[-–—.]+|test(?: data| label| entry| office| service)?|tbd|todo|null|undefined|placeholder|sample)");
    }

    final boolean noResultsMessage(String value) {
        return EMPTY.matcher(normalized(value)).matches();
    }

    final boolean markedLoading(WebElement area) {
        return firstShown(area, By.cssSelector("[aria-busy='true'],[role='progressbar']")) != null
            || text(area).lines().map(String::strip).anyMatch(line -> LOADING.matcher(line).matches());
    }

    final Month anotherMonth(YearMonth initial, YearMonth preferred) throws IOException {
        List<WebElement> options = new Select(visible(ARCHIVE_MONTH)).getOptions();
        List<String> labels = options.stream().filter(WebElement::isEnabled).map(this::text).toList();
        if (labels.contains(monthName(preferred.getMonth()))) {
            return preferred.getMonth();
        }
        return List.of(Month.values()).stream().filter(month -> month != initial.getMonth())
            .filter(month -> labels.contains(monthName(month))).findFirst().orElse(null);
    }

    final String monthName(Month month) {
        return month.getDisplayName(java.time.format.TextStyle.FULL, Locale.ENGLISH);
    }

    /** A transient empty message before rows render is never sufficient to settle an archive query. */
    static final class ArchiveSettling {
        private final List<String> original;
        private ArchiveSignal candidate;
        private long unchangedSince;
        private boolean loadingWasSeen;

        ArchiveSettling(List<String> original) {
            this.original = original;
        }

        boolean ready(ArchiveSignal current, boolean filterSelected, boolean loading, boolean requestOrRouteChanged,
                      long elapsedMillis) {
            loadingWasSeen |= loading;
            boolean completedOperation = loadingWasSeen || requestOrRouteChanged;
            boolean updatedRows = !current.records().isEmpty()
                && (completedOperation || !original.equals(current.records()));
            boolean completedEmpty = current.records().isEmpty() && !current.emptyMessage().isBlank() && completedOperation;
            if (!filterSelected || loading || !(updatedRows || completedEmpty)) {
                candidate = null;
                return false;
            }
            if (!current.equals(candidate)) {
                candidate = current;
                unchangedSince = elapsedMillis;
                return false;
            }
            return elapsedMillis - unchangedSince >= 1000;
        }
    }

    final ArchivePage applyArchive(YearMonth period, String label) throws IOException {
        WebElement heading = visible(By.xpath("//*[self::h1 or self::h2][normalize-space()='Monthly Archives']"));
        WebElement region = heading.findElement(By.xpath("./ancestor::div[.//select[@id='month']][1]"));
        ArchiveSettling settling = new ArchiveSettling(archiveRecordIdentity(archiveEntries(browser())));
        long requestsBefore = relatedResources("archive");
        String previousUrl = browser().getCurrentUrl();
        new Select(visible(ARCHIVE_MONTH)).selectByVisibleText(monthName(period.getMonth()));
        new Select(visible(ARCHIVE_YEAR)).selectByVisibleText(Integer.toString(period.getYear()));
        step("Applying Monthly Archives month " + monthName(period.getMonth()) + " and year " + period.getYear());
        WebElement apply = clickable(APPLY_ARCHIVE);
        scroll(apply);
        long started = System.nanoTime();
        apply.click();
        List<String> diagnostics = new ArrayList<>();
        ArchivePage settled = observe(16, driver -> {
            WebElement activeRegion = firstShown(driver, By.tagName("main"));
            if (activeRegion == null) {
                activeRegion = region;
            }
            boolean loading = markedLoading(activeRegion);
            List<ArchiveEntry> records = archiveEntries(driver);
            String feedback = feedback(activeRegion);
            boolean selection = archiveSelectionMatches(driver, period);
            boolean routeChanged = !previousUrl.equals(driver.getCurrentUrl());
            long requests = resourceCount(driver, "archive") - requestsBefore;
            long elapsed = Duration.ofNanos(System.nanoTime() - started).toMillis();
            boolean ready = settling.ready(archiveSignal(records, feedback), selection, loading, routeChanged || requests > 0, elapsed);
            diagnostics.add(elapsed + " ms | records=" + records.size() + " | selected=" + selection
                + " | loading=" + loading + " | archive resources=" + requests + " | route changed=" + routeChanged
                + " | ready=" + ready + " | feedback=" + normalized(feedback));
            return ready ? new ArchivePage(period, records, feedback, true) : null;
        });
        capturePage(label);
        WebDriver current = browser();
        WebElement main = firstShown(current, By.tagName("main"));
        WebElement finalRegion = main == null ? region : main;
        List<ArchiveEntry> finalRecords = archiveEntries(current);
        String finalFeedback = feedback(finalRegion);
        boolean consistentWithCapture = settled != null && archiveSelectionMatches(current, period) && !markedLoading(finalRegion)
            && archiveSignal(settled.entries(), settled.feedback()).equals(archiveSignal(finalRecords, finalFeedback));
        diagnostics.add("Immediately after screenshot and displayed-text capture | records=" + finalRecords.size()
            + " | consistent with confirmed result=" + consistentWithCapture + " | feedback=" + normalized(finalFeedback));
        writeEvidence(label + "-archive-wait.txt", String.join("\n", diagnostics));
        ArchivePage captured = new ArchivePage(period, finalRecords, finalFeedback, consistentWithCapture);
        writeEvidence(label + "-records.txt", "Applied period " + period + "\nConfirmed completion " + captured.complete()
            + "\nFeedback " + captured.feedback() + "\n" + String.join("\n", captured.entries().stream()
            .map(row -> row.dateText() + " | " + row.title() + " | date parsed: " + row.date()).toList()));
        return captured;
    }

    private List<String> archiveRecordIdentity(List<ArchiveEntry> rows) {
        return rows.stream().map(row -> row.title() + " | " + row.dateText()).toList();
    }

    private ArchiveSignal archiveSignal(List<ArchiveEntry> rows, String message) {
        return new ArchiveSignal(archiveRecordIdentity(rows), rows.isEmpty() && noResultsMessage(message) ? normalized(message) : "");
    }

    private boolean archiveSelectionMatches(WebDriver driver, YearMonth expected) {
        WebElement month = firstShown(driver, ARCHIVE_MONTH);
        WebElement year = firstShown(driver, ARCHIVE_YEAR);
        return month != null && year != null && text(new Select(month).getFirstSelectedOption()).equals(monthName(expected.getMonth()))
            && text(new Select(year).getFirstSelectedOption()).equals(Integer.toString(expected.getYear()));
    }

    private List<ArchiveEntry> archiveEntries(WebDriver driver) {
        return driver.findElements(CARDS).stream().filter(WebElement::isDisplayed)
            .map(link -> {
                WebElement card = link.findElement(By.xpath("./ancestor::div[contains(concat(' ',normalize-space(@class),' '),' announcement ')][1]"));
                String title = text(link);
                List<String> candidateDates = text(card).lines().map(String::strip).filter(line -> !line.equals(title)).toList();
                for (String line : candidateDates) {
                    LocalDate date = date(line);
                    if (date != null) {
                        return new ArchiveEntry(title, line, date, link);
                    }
                }
                return new ArchiveEntry(title, String.join(" | ", candidateDates), null, link);
            }).toList();
    }

    private LocalDate date(String value) {
        String dateText = normalized(value);
        for (String format : List.of("MMM d, uuuu", "MMMM d, uuuu", "d MMM uuuu", "d MMMM uuuu", "uuuu-MM-dd")) {
            try {
                return LocalDate.parse(dateText, DateTimeFormatter.ofPattern(format, Locale.ENGLISH));
            } catch (DateTimeParseException unsupported) {
                // The visible date and unparsed values are preserved in evidence.
            }
        }
        return null;
    }

    final void checkArchivePeriod(ArchivePage page) throws IOException {
        if (!page.complete()) {
            block("The applied archive period could not be confirmed complete: " + page.period());
        }
        List<ArchiveEntry> dated = page.entries().stream().filter(row -> row.date() != null).toList();
        if (dated.isEmpty() && !page.entries().isEmpty()) {
            requireEvidenceReview("Dates could not be parsed automatically for " + page.period() + ". Inspect displayed record dates and compare dated entries with the selected month.");
            return;
        }
        expect(page.entries().isEmpty() ? noResultsMessage(page.feedback()) : dated.stream()
                .allMatch(row -> YearMonth.from(row.date()).equals(page.period())),
            "dates within " + page.period() + " or visible empty-result feedback",
            "dates " + dated.stream().map(ArchiveEntry::date).toList() + "; undated rows "
                + (page.entries().size() - dated.size()) + "; feedback " + page.feedback());
    }

    final Detail detail(String label, boolean navigationConfirmed) throws IOException {
        observe(10, driver -> {
            if (!"complete".equals(((JavascriptExecutor) driver).executeScript("return document.readyState"))) {
                return null;
            }
            return firstShown(driver, By.cssSelector("main h1, main h2, article h1, article h2, body h1, body h2"));
        });
        WebDriver driver = browser();
        WebElement region = firstShown(driver, By.cssSelector("article, main, [role='main']"));
        if (region == null) {
            region = driver.findElement(By.tagName("body"));
        }
        List<String> headings = region.findElements(By.cssSelector("h1,h2,h3")).stream().filter(WebElement::isDisplayed)
            .map(this::text).filter(value -> !value.isBlank()).toList();
        String paragraphs = String.join("\n", region.findElements(By.cssSelector("p, table, ul, ol")).stream()
            .filter(WebElement::isDisplayed).map(this::text).filter(value -> !value.isBlank()).toList());
        String url = driver.getCurrentUrl();
        if (!isPublicAauLink(url)) {
            block("The selected link left the two documented public AAU hosts");
        }
        boolean error = headings.stream().anyMatch(value -> value.matches("(?i)^(?:404|404.*page not found|page not found|access denied|service unavailable|server error)$"));
        boolean complete = navigationConfirmed && !markedLoading(region) && !headings.isEmpty();
        capturePage(label);
        writeEvidence(label + "-detail.txt", "Route " + URI.create(url).getPath() + "\nHeadings " + headings
            + "\nVisible page error " + error + "\n\n" + paragraphs);
        return new Detail(url, String.join("\n", headings), paragraphs, error, complete);
    }

    final Detail archiveDestination(ArchivePage page, String title, LocalDate date, String label) throws IOException {
        if (!page.complete()) {
            step("Archive result completion could not be confirmed for " + title);
            return null;
        }
        List<ArchiveEntry> matching = page.entries().stream()
            .filter(row -> normalized(row.title()).equalsIgnoreCase(normalized(title)) && date.equals(row.date())).toList();
        if (matching.size() != 1) {
            step("Required title/date pair " + title + " / " + date + " had " + matching.size() + " matching records");
            return null;
        }
        scroll(matching.getFirst().link());
        capturePage(label + "-source");
        return detail(label + "-destination", clickPublicLink(matching.getFirst().link()));
    }

    final boolean titleMatches(Detail detail, String title) {
        return detail.headings().lines().map(this::normalized).anyMatch(heading -> heading.equalsIgnoreCase(normalized(title)));
    }

    private long relatedResources(String token) throws IOException {
        return resourceCount(browser(), token);
    }

    private long resourceCount(WebDriver driver, String token) {
        // Resource Timing observes requests the UI already made. This performs no extra request.
        Object entries = ((JavascriptExecutor) driver).executeScript("""
            return performance.getEntriesByType('resource').filter(entry => {
              const path = new URL(entry.name).pathname.toLowerCase();
              return ['fetch','xmlhttprequest'].includes(entry.initiatorType) && path.includes(arguments[0]);
            }).length;
            """, token);
        return ((Number) entries).longValue();
    }

    private String feedback(WebElement area) {
        List<String> notices = new ArrayList<>();
        for (WebElement alert : area.findElements(By.cssSelector("[role='status'],[role='alert'],[aria-live]"))) {
            if (alert.isDisplayed() && !text(alert).isBlank()) {
                notices.add(text(alert));
            }
        }
        for (String line : text(area).lines().map(String::strip).toList()) {
            if (noResultsMessage(line)) {
                notices.add(line);
            }
        }
        return String.join(" | ", new LinkedHashSet<>(notices));
    }

    final SearchPage searchFromHome(String keyword, String label) throws IOException {
        desktop(HOME);
        WebElement trigger = clickable(SEARCH_ICON);
        scroll(trigger);
        trigger.click();
        WebElement field = visible(HEADER_SEARCH);
        step("Submitting header search keyword [" + keyword + "]");
        field.sendKeys(keyword, Keys.ENTER);
        visible(MAIN_SEARCH);
        return captureSearchAfter(keyword, label, List.of(), "homepage route", true, -1);
    }

    final void chooseAll() throws IOException {
        WebElement all = firstShown(visible(SEARCH_AREA), By.xpath(".//button[normalize-space()='All']"));
        if (all != null) {
            step("Selecting the All search category");
            all.click();
        } else {
            step("All search category control is absent");
        }
    }

    final List<String> categoryLabels() throws IOException {
        return visible(SEARCH_AREA).findElements(By.cssSelector("button")).stream().filter(WebElement::isDisplayed)
            .map(this::text).filter(label -> !label.isBlank() && !label.equalsIgnoreCase("Search")).distinct().toList();
    }

    final WebElement categoryButton(String category) throws IOException {
        return visible(SEARCH_AREA).findElements(By.cssSelector("button")).stream().filter(WebElement::isDisplayed)
            .filter(button -> text(button).equals(category)).findFirst().orElse(null);
    }

    final boolean selectedCategory(String category) throws IOException {
        WebElement control = categoryButton(category);
        if (control == null) {
            return false;
        }
        String classes = control.getDomAttribute("class");
        return "true".equals(control.getDomAttribute("aria-pressed")) || "true".equals(control.getDomAttribute("aria-selected"))
            || "active".equalsIgnoreCase(control.getDomAttribute("data-state"))
            || classes != null && List.of(classes.split("\\s+")).containsAll(List.of("border-black", "border-b-4"));
    }

    final SearchPage submitSearch(String keyword, String label) throws IOException {
        return submitSearch(keyword, label, null);
    }

    final SearchPage submitSearch(String keyword, String label, String category) throws IOException {
        List<String> initial = searchResults(browser()).stream().map(SearchResult::title).toList();
        long requestsBefore = relatedResources("search");
        if (category != null) {
            WebElement control = categoryButton(category);
            if (control == null) {
                block("Search category no longer available: " + category);
            }
            step("Selecting the search category " + category);
            control.click();
        }
        WebElement field = visible(MAIN_SEARCH);
        field.sendKeys(Keys.chord(Keys.CONTROL, "a"), Keys.BACK_SPACE);
        if (!keyword.isEmpty()) {
            field.sendKeys(keyword);
        }
        if (!keyword.equals(field.getDomProperty("value"))) {
            block("The main search input did not retain the selected test data");
        }
        step("Submitting main search keyword [" + keyword + "]");
        clickable(SUBMIT_SEARCH).click();
        return captureSearchAfter(keyword, label, initial, "submitted search", false, requestsBefore);
    }

    private SearchPage captureSearchAfter(String keyword, String label, List<String> initial, String action,
                                         boolean newSearchPage, long requestsBefore) throws IOException {
        boolean[] loadingWasSeen = {false};
        SearchPage settled = observe(14, driver -> {
            WebElement area = firstShown(driver, SEARCH_AREA);
            if (area == null) {
                return null;
            }
            if (markedLoading(area)) {
                loadingWasSeen[0] = true;
                return null;
            }
            SearchPage snapshot = searchSnapshot(driver, keyword, false, "");
            List<String> observed = snapshot.results().stream().map(SearchResult::title).toList();
            boolean changed = !initial.equals(observed) && (!observed.isEmpty() || firstShown(driver, By.cssSelector("div.listOfResult")) != null);
            boolean requestCompleted = requestsBefore >= 0 && resourceCount(driver, "search") > requestsBefore;
            boolean explicitNotice = snapshot.noResults() || !snapshot.feedback().isBlank() && keyword.isEmpty();
            String signal = null;
            if (explicitNotice) {
                signal = "visible search feedback or input validation";
            } else if (changed || newSearchPage && !observed.isEmpty()) {
                signal = "updated displayed search list";
            } else if ((loadingWasSeen[0] || requestCompleted) && !observed.isEmpty()) {
                signal = loadingWasSeen[0] ? "observed loading cycle and visible list" : "search request and visible list";
            }
            return signal == null ? null : searchSnapshot(driver, keyword, true, signal);
        });
        if (settled == null) {
            settled = searchSnapshot(browser(), keyword, false, "Result update could not be confirmed");
        }
        capturePage(label);
        writeEvidence(label + "-results.txt", "Action " + action + "\nKeyword [" + keyword + "]\nCompleted " + settled.complete()
            + "\nCompletion evidence " + settled.completionSignal() + "\nFeedback " + settled.feedback()
            + "\nUsable controls " + settled.controlsUsable() + "\n\n" + String.join("\n", settled.results().stream()
            .map(result -> result.title() + " | " + result.href() + " | " + result.context()).toList()));
        return settled;
    }

    private SearchPage searchSnapshot(WebDriver driver, String keyword, boolean complete, String signal) {
        WebElement field = firstShown(driver, MAIN_SEARCH);
        WebElement submit = firstShown(driver, SUBMIT_SEARCH);
        WebElement area = firstShown(driver, SEARCH_AREA);
        boolean usable = field != null && field.isEnabled() && !"true".equals(field.getDomProperty("readOnly"))
            && submit != null && !disabled(submit);
        String message = area == null ? "" : feedback(area);
        String validation = field == null ? "" : normalized(field.getDomProperty("validationMessage"));
        if (!validation.isBlank() && keyword.isEmpty()) {
            message = (message + " " + validation).strip();
        }
        return new SearchPage(keyword, searchResults(driver), message, noResultsMessage(message), usable, complete, signal);
    }

    private List<SearchResult> searchResults(WebDriver driver) {
        return driver.findElements(SEARCH_RESULTS).stream().filter(WebElement::isDisplayed).map(link -> {
            WebElement card = link.findElement(By.xpath("./ancestor::div[contains(concat(' ',normalize-space(@class),' '),' announcement ')][1]"));
            String href = link.getAttribute("href");
            return new SearchResult(text(link), href == null ? "" : href.split("[?#]", 2)[0], text(card), link);
        }).filter(result -> !result.title().isBlank()).toList();
    }

    final List<SearchResult> libraryResults(SearchPage page) {
        return page.results().stream().filter(this::relatedToLibrary).toList();
    }

    private boolean relatedToLibrary(SearchResult result) {
        return result.title().toLowerCase(Locale.ROOT).contains(LIBRARY)
            || result.context().toLowerCase(Locale.ROOT).contains(LIBRARY);
    }

    final SearchResult awaitPublicLibraryResult() throws IOException {
        // The initial result region can show an empty message before the library links appear.
        // Observe a visible actionable prerequisite, without resubmitting the query.
        return observe(12, driver -> {
            WebElement area = firstShown(driver, SEARCH_AREA);
            WebElement field = firstShown(driver, MAIN_SEARCH);
            if (area == null || field == null || !LIBRARY.equalsIgnoreCase(field.getDomProperty("value"))
                    || markedLoading(area)) {
                return null;
            }
            return searchResults(driver).stream().filter(this::relatedToLibrary)
                .filter(result -> isPublicAauLink(result.href())).findFirst().orElse(null);
        });
    }

    final void checkLibrary(SearchPage search) throws IOException {
        if (!search.complete()) {
            block("The library search did not reach a confirmed final result state: " + search.completionSignal());
        }
        expect(!search.results().isEmpty(), "a nonempty library search list",
            "result count " + search.results().size() + " and feedback [" + search.feedback() + "]");
        List<SearchResult> related = libraryResults(search);
        if (related.isEmpty()) {
            requireEvidenceReview("Inspect the saved result titles and summaries for at least one library-related item for [" + search.keyword() + "].");
        } else {
            expect(true, "at least one library-related item", "result title(s) " + related.stream().map(SearchResult::title).toList());
        }
    }

    final boolean hasLiteralMatch(SearchPage page) {
        return page.results().stream().anyMatch(result -> result.context().toLowerCase(Locale.ROOT).contains(page.keyword().toLowerCase(Locale.ROOT)));
    }

    final void checkUnmatched(SearchPage page) throws IOException {
        if (!page.complete() || hasLiteralMatch(page)) {
            block("An evaluated no-match search could not be established for [" + page.keyword() + "]");
        }
        if (!page.noResults() && !page.results().isEmpty()) {
            block("Submitted search still shows listed results, so a completed no-match state cannot be confirmed");
        }
        expect(page.noResults() && page.controlsUsable(), "clear no-results feedback and usable search controls",
            "feedback [" + page.feedback() + "]; controls usable " + page.controlsUsable());
    }

    final boolean resultMatchesCategory(SearchResult result, String category) {
        String plainCategory = category.toLowerCase(Locale.ROOT).strip().replaceFirst("s$", "");
        String path = result.href().toLowerCase(Locale.ROOT);
        return !plainCategory.isBlank() && (path.contains("/" + plainCategory)
            || result.context().lines().map(String::strip).anyMatch(line -> line.equalsIgnoreCase(category)));
    }

    final WebElement publicPrograms(String label, boolean mayReloadBlank) throws IOException {
        desktop(PORTAL);
        WebElement landing = observe(9, driver -> firstShown(driver, PORTAL_LANDING));
        if (landing == null && mayReloadBlank && text(browser().findElement(By.tagName("body"))).isBlank()) {
            capturePage(label + "-initial-blank");
            step("The portal landing page is blank. Reloading it once as allowed by the case.");
            browser().navigate().refresh();
            landing = observe(9, driver -> firstShown(driver, PORTAL_LANDING));
        }
        if (!isPublicAauLink(browser().getCurrentUrl())) {
            block("Public portal landing redirected outside the planned AAU hosts");
        }
        capturePage(label + "-landing");
        WebElement control = observe(8, driver -> firstShown(driver, PROGRAMS));
        if (control == null) {
            step("No visible public Programs control was identified. Public landing markers visible: " + (landing != null));
        }
        return control;
    }

    private List<WebElement> programsMenu(WebElement trigger) {
        List<WebElement> candidates = new ArrayList<>();
        for (WebElement parent : trigger.findElements(By.xpath("./ancestor::li[1]"))) {
            candidates.addAll(parent.findElements(By.cssSelector("ul a, .dropdown-menu a, .dropdown-menu button, [role='menuitem']")));
        }
        String controlled = trigger.getDomAttribute("aria-controls");
        if (controlled != null && !controlled.isBlank()) {
            for (WebElement menu : browserUncheckedFind(By.id(controlled))) {
                if (menu.isDisplayed()) {
                    candidates.addAll(menu.findElements(By.cssSelector("a,button,[role='menuitem']")));
                }
            }
        }
        return candidates.stream().filter(WebElement::isDisplayed).filter(candidate -> !candidate.equals(trigger)).distinct().toList();
    }

    private List<WebElement> browserUncheckedFind(By locator) {
        try {
            return browser().findElements(locator);
        } catch (IOException error) {
            throw new java.io.UncheckedIOException(error);
        }
    }

    private boolean safeProgramOption(WebElement choice) {
        String name = text(choice).toLowerCase(Locale.ROOT);
        String href = choice.getAttribute("href");
        return name.matches(".*\\b(programs?|programmes?|undergraduate|graduate|postgraduate|bachelor|master|phd|diploma)\\b.*")
            && !name.matches(".*\\b(apply|application|login|register|payment|enroll)\\b.*") && isPublicAauLink(href);
    }

    final boolean tabTo(WebElement target, String label) throws IOException {
        Set<WebElement> visited = new LinkedHashSet<>();
        List<String> sequence = new ArrayList<>();
        for (int count = 0; count <= 40; count++) {
            WebElement focused = browser().switchTo().activeElement();
            sequence.add(focused.getTagName() + " " + normalized(text(focused)).replaceAll("^(.{180}).+$", "$1…"));
            if (target.equals(focused)) {
                writeEvidence(label + "-tab-order.txt", String.join("\n", sequence));
                return true;
            }
            if (!visited.add(focused)) {
                break;
            }
            new Actions(browser()).sendKeys(Keys.TAB).perform();
        }
        writeEvidence(label + "-tab-order.txt", String.join("\n", sequence));
        return false;
    }

    final ProgramsResult usePrograms(WebElement control, String sameOption, String label, boolean keyboard) throws IOException {
        String initialUrl = browser().getCurrentUrl();
        String previousText = text(browser().findElement(By.tagName("body")));
        Set<String> windows = new LinkedHashSet<>(browser().getWindowHandles());
        step("Activating the public Programs control with " + (keyboard ? "the keyboard" : "one pointer click"));
        if (keyboard) {
            Keys key = control.getTagName().equalsIgnoreCase("button") ? Keys.SPACE : Keys.ENTER;
            new Actions(browser()).sendKeys(key).perform();
        } else {
            scroll(control);
            control.click();
        }
        Boolean changeObserved = observe(10, driver -> {
            List<String> added = driver.getWindowHandles().stream().filter(window -> !windows.contains(window)).toList();
            if (added.size() == 1) {
                driver.switchTo().window(added.getFirst());
                return true;
            }
            WebElement body = driver.findElement(By.tagName("body"));
            if (!sameLocationIgnoringFragment(initialUrl, driver.getCurrentUrl())
                    || !previousText.equals(text(body)) && !markedLoading(body)) {
                return true;
            }
            return !programsMenu(control).isEmpty();
        });
        step("Programs activation produced a route, visible content, tab or menu change within the observation window: " + (changeObserved != null));
        String menuChoice = null;
        if (windows.equals(browser().getWindowHandles()) && sameLocationIgnoringFragment(initialUrl, browser().getCurrentUrl())) {
            WebElement activeControl = firstShown(browser(), PROGRAMS);
            List<WebElement> menu = activeControl == null ? List.of() : programsMenu(activeControl);
            if (!menu.isEmpty()) {
                capturePage(label + "-menu");
                List<WebElement> choices = menu.stream().filter(this::safeProgramOption)
                    .filter(option -> sameOption == null || text(option).equals(sameOption)).toList();
                step("Programs menu choices: " + menu.stream().map(this::text).toList());
                if (choices.isEmpty()) {
                    return new ProgramsResult(null, detail(label + "-result", true), true);
                }
                WebElement selected = choices.getFirst();
                menuChoice = text(selected);
                if (keyboard) {
                    boolean reachable = tabTo(selected, label + "-menu");
                    expect(reachable, "a Programs menu option reachable using Tab", "keyboard option focus found " + reachable);
                    new Actions(browser()).sendKeys(Keys.ENTER).perform();
                    observe(10, driver -> {
                        List<String> added = driver.getWindowHandles().stream().filter(window -> !windows.contains(window)).toList();
                        if (added.size() == 1) {
                            driver.switchTo().window(added.getFirst());
                            return true;
                        }
                        return !sameLocationIgnoringFragment(initialUrl, driver.getCurrentUrl());
                    });
                } else {
                    clickPublicLink(selected);
                }
            }
        }
        boolean untouched = previousText.equals(text(browser().findElement(By.tagName("body"))))
            && windows.equals(browser().getWindowHandles())
            && sameLocationIgnoringFragment(initialUrl, browser().getCurrentUrl());
        writeEvidence(label + "-interaction.txt", "Activation method " + (keyboard ? "keyboard" : "pointer")
            + "\nRoute/visible content/tab/menu change observed " + (changeObserved != null)
            + "\nStill on same document route " + sameLocationIgnoringFragment(initialUrl, browser().getCurrentUrl())
            + "\nSelected public option " + (menuChoice == null ? "None" : menuChoice)
            + "\nLanding content unchanged " + untouched);
        return new ProgramsResult(menuChoice, detail(label + "-result", true), untouched);
    }

    final void programsAssessment(List<ProgramsResult> results) throws IOException {
        List<ProgramsResult> settled = results.stream().filter(result -> result != null && result.detail().complete()).toList();
        expect(settled.stream().noneMatch(result -> result.landingUnchanged() || result.detail().visibleError()),
            "a public Programs destination or usable program content on every completed interaction",
            "observed unchanged landing or visible page error on " + settled.stream()
                .filter(result -> result.landingUnchanged() || result.detail().visibleError()).count() + " completed interactions");
        if (settled.size() != results.size()) {
            block("One or more Programs interactions lacked a visible control or a settled destination");
        }
        requireEvidenceReview("Review the Programs destination screenshots and visible headings and content. Confirm program information is usable, any menu choice is relevant, and each expected navigation works.");
    }
}
