import org.openqa.selenium.json.Json;
import org.testng.TestNG;
import org.testng.annotations.Test;
import org.testng.xml.XmlClass;
import org.testng.xml.XmlSuite;
import org.testng.xml.XmlTest;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.time.OffsetDateTime;
import java.time.ZoneId;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;

/** Our Maven launcher gives each case its own TestNG run and evidence folder. */
public class AauOrderedExecutionTest {
    private final Json json = new Json();

    @Test
    @SuppressWarnings("unchecked")
    public void runSelectedCases() throws IOException {
        Path invocation = Path.of(Objects.requireNonNull(System.getProperty("aau.invocation"))).toAbsolutePath().normalize();
        Map<String, Object> plan = json.toType(Files.readString(invocation), Map.class);
        Path cycle = invocation.getParent().getParent().getParent();
        List<Map<String, Object>> cases = (List<Map<String, Object>>) plan.get("cases");
        List<String> finished = new ArrayList<>();
        checkpoint(cycle, cases, finished);
        for (Map<String, Object> entry : cases) {
            String id = entry.get("id").toString();
            String className = entry.get("className").toString();
            if (!id.matches("TC(?:0[1-9]|[1-6][0-9]|7[0-2])")
                    || !className.matches(id + "[A-Za-z0-9]+Test")) {
                throw new IllegalArgumentException("Invalid manifest case " + id);
            }
            Path attempt = cycle.resolve(id).resolve(entry.get("attempt").toString());
            Files.createDirectories(attempt.getParent());
            Files.createDirectory(attempt);
            System.setProperty("aau.attemptDir", attempt.toString());
            System.setProperty("aau.cycleId", cycle.getFileName().toString());
            System.setProperty("aau.browser", entry.getOrDefault("browser", "chrome").toString());
            String review = entry.getOrDefault("review", "Inspect relevant evidence and confirm all expected results.").toString();
            Files.writeString(attempt.resolve("review-notes.md"), "# Review notes\n\n" + review + "\n");
            Files.writeString(attempt.resolve("presentation-notes.md"), entry.get("presentation").toString());
            Files.writeString(attempt.resolve("invocation.txt"), invocation.getParent().getFileName() + "\n");
            // We save the source used by this attempt so later edits leave the original evidence intact.
            copySources(attempt, className);
            System.out.println("[AAU START] " + id + "/" + attempt.getFileName());
            OffsetDateTime started = OffsetDateTime.now();
            try {
                runCase(id, className, attempt.resolve("testng"));
            } catch (RuntimeException error) {
                if (!Files.exists(attempt.resolve("result.json"))) {
                    recordRunnerObstacle(attempt, id, started, error.getClass().getSimpleName());
                }
            }
            if (!Files.exists(attempt.resolve("result.json"))) {
                recordRunnerObstacle(attempt, id, started, "TestNG produced no Java case result");
            }
            System.out.println("[AAU END] " + id + "/" + attempt.getFileName());
            finished.add(id);
            checkpoint(cycle, cases, finished);
        }
    }

    private void runCase(String id, String className, Path reports) {
        XmlSuite suite = new XmlSuite();
        suite.setName("AAU revised execution " + id);
        suite.setParallel(XmlSuite.ParallelMode.NONE);
        suite.setThreadCount(1);
        XmlTest test = new XmlTest(suite);
        test.setName(id);
        test.setXmlClasses(List.of(new XmlClass(className)));
        TestNG testng = new TestNG();
        testng.setXmlSuites(List.of(suite));
        testng.setOutputDirectory(reports.toString());
        testng.setUseDefaultListeners(true);
        testng.setVerbose(1);
        // AauCase closes the browser after each test and saves the recorded cleanup state.
        testng.run();
    }

    private void copySources(Path attempt, String className) throws IOException {
        Path sources = Files.createDirectory(attempt.resolve("source"));
        Path javaRoot = Path.of("src", "test", "java");
        try (var files = Files.list(javaRoot)) {
            for (Path file : files.filter(Files::isRegularFile).toList()) {
                String name = file.getFileName().toString();
                if (name.equals(className + ".java") || (name.endsWith(".java") && !name.matches("TC\\d{2}.*"))) {
                    Files.copy(file, sources.resolve(name));
                }
            }
        }
        for (String name : List.of("pom.xml", "aau-ordered-suite.xml", "aau-ordered-cases.json")) {
            Files.copy(Path.of(name), sources.resolve(name));
        }
    }

    private void recordRunnerObstacle(Path attempt, String id, OffsetDateTime started, String detail) throws IOException {
        String reason = "Case launcher could not complete execution. " + detail;
        Map<String, Object> row = new LinkedHashMap<>();
        row.put("caseId", id);
        row.put("startedAt", started.toString());
        row.put("endedAt", OffsetDateTime.now().toString());
        row.put("timezone", ZoneId.systemDefault().getId());
        row.put("automationOutcome", "Runner error");
        row.put("reviewedOutcome", "Blocked");
        row.put("reviewState", "Complete");
        row.put("websiteInteractionStarted", false);
        row.put("reason", reason);
        Files.writeString(attempt.resolve("execution.log"), started + " " + reason + "\n");
        Files.writeString(attempt.resolve("result.json"), json.toJson(row));
    }

    private void checkpoint(Path cycle, List<Map<String, Object>> cases, List<String> finished) throws IOException {
        List<String> selected = cases.stream().map(c -> c.get("id").toString()).toList();
        List<String> remaining = selected.stream().filter(id -> !finished.contains(id)).toList();
        Map<String, String> blocked = new LinkedHashMap<>();
        List<String> pending = new ArrayList<>();
        List<String> cycleCompleted = new ArrayList<>();
        try (var paths = Files.walk(cycle, 3)) {
            for (Path path : paths.filter(p -> p.getFileName().toString().equals("result.json")).sorted().toList()) {
                Map<?, ?> row = json.toType(Files.readString(path), Map.class);
                String id = Objects.toString(row.get("caseId"));
                if (!cycleCompleted.contains(id)) cycleCompleted.add(id);
                blocked.remove(id);
                pending.remove(id);
                if ("Blocked".equals(row.get("reviewedOutcome"))) blocked.put(id, Objects.toString(row.get("reason")));
                if ("Pending Review".equals(row.get("reviewState"))) pending.add(id);
            }
        }
        Map<?, ?> cyclePlan = json.toType(Files.readString(cycle.resolve("cycle.json")), Map.class);
        List<?> cycleSelection = (List<?>) cyclePlan.get("selected");
        List<?> cycleRemaining = cycleSelection.stream().filter(id -> !cycleCompleted.contains(id)).toList();
        Map<String, Object> snapshot = Map.of("updatedAt", OffsetDateTime.now().toString(), "selected", selected,
                "completedThisInvocation", finished, "blocked", blocked, "pendingReviews", pending,
                "remainingThisInvocation", remaining, "completedCycleCases", cycleCompleted, "remainingCycleCases", cycleRemaining,
                "nextAction", remaining.isEmpty() ? "Review and report" : "Run " + remaining.getFirst());
        Path next = cycle.resolve("checkpoint.next.json");
        Files.writeString(next, json.toJson(snapshot));
        Files.move(next, cycle.resolve("checkpoint.json"), StandardCopyOption.REPLACE_EXISTING);
    }
}
