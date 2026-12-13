import java.awt.image.BufferedImage;
import java.io.ByteArrayInputStream;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.Duration;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.Locale;
import java.util.Optional;
import java.util.Set;
import java.util.concurrent.TimeUnit;

import javax.imageio.ImageIO;

import org.openqa.selenium.By;
import org.openqa.selenium.Dimension;
import org.openqa.selenium.JavascriptExecutor;
import org.openqa.selenium.OutputType;
import org.openqa.selenium.TakesScreenshot;
import org.openqa.selenium.WebDriver;
import org.openqa.selenium.WebElement;
import org.openqa.selenium.support.ui.WebDriverWait;

/** Public catalogue and PDF-reader operations for TC28 through TC30. */
abstract class AauAdmissionPdfCases extends AauMiddleCase {
    static final String DOCUMENT_NAME = "Student Admissions Policy and Guideline.pdf";
    private static final By DOCUMENT_ROW = By.xpath("//*[self::h2 or self::h3 or self::h4]"
        + "[normalize-space(.)='" + DOCUMENT_NAME + "']/ancestor::li[1]");
    private static final By CATEGORY = By.xpath("//*[self::a or self::button]"
        + "[normalize-space(.)='Admissions' or normalize-space(.)='Admission' or normalize-space(.)='Registrar']");
    private static final By DOWNLOAD = By.xpath(".//*[self::a or self::button or self::p]"
        + "[translate(normalize-space(.),'ABCDEFGHIJKLMNOPQRSTUVWXYZ','abcdefghijklmnopqrstuvwxyz')='download']");

    protected final void startCatalogueDownload() throws IOException {
        open(MAIN_SITE + "/documents");
        waitFor(driver -> first(driver, DOCUMENT_ROW).or(() -> first(driver, CATEGORY)).orElse(null));
        if (first(browser(), DOCUMENT_ROW).isEmpty()) {
            WebElement category = clickable(CATEGORY);
            step("Select catalogue category " + category.getText());
            category.click();
        }
        WebElement row = visible(DOCUMENT_ROW);
        Optional<WebElement> action = first(row, DOWNLOAD).filter(AauMiddleCase::available);
        if (action.isEmpty()) {
            block("The named document was identified but an enabled Download control could not be confirmed");
        }
        writeEvidence("catalogue-document-entry.txt", row.getText());
        capturePage("catalogue-document");
        step("Click Download scoped to " + DOCUMENT_NAME);
        action.orElseThrow().click();
    }

    protected final Viewer openCatalogueViewer() throws IOException {
        WebDriver driver = browser();
        // Reserve enough viewer workspace for the page and page-number controls in screenshot evidence.
        driver.manage().window().setSize(new Dimension(1360, 1000));
        String sourceTab = driver.getWindowHandle();
        Set<String> before = driver.getWindowHandles();
        startCatalogueDownload();
        String destination = waitFor(session -> {
            Optional<String> opened = session.getWindowHandles().stream().filter(h -> !before.contains(h)).findFirst();
            opened.ifPresent(handle -> session.switchTo().window(handle));
            String url = session.getCurrentUrl();
            if (url.startsWith("about:") || url.startsWith("chrome://") || url.matches(".*/documents/?([?#].*)?")) {
                return null;
            }
            return url;
        });
        awaitPdfViewer();
        step("PDF viewer destination " + destination.split("[?#]", 2)[0]);
        return new Viewer(sourceTab, driver.getWindowHandle(), destination);
    }

    protected final void awaitPdfViewer() throws IOException {
        waitFor(session -> Boolean.TRUE.equals(((JavascriptExecutor) session).executeScript(
            "return document.readyState === 'complete' && "
            + "(document.contentType === 'application/pdf' || Boolean(document.querySelector('embed[type=\"application/pdf\"], pdf-viewer')));"))
            ? Boolean.TRUE : null);
    }

    protected final byte[] captureRenderedPdf(String label, byte[] previousPage) throws IOException {
        byte[][] observedFrame = {null};
        long[] stableSince = {0};
        byte[] ready = new WebDriverWait(browser(), Duration.ofSeconds(30)).until(session -> {
            byte[] frame = ((TakesScreenshot) session).getScreenshotAs(OutputType.BYTES);
            if (Arrays.equals(previousPage, frame) || !hasLightDocumentRegion(frame)) {
                observedFrame[0] = null;
                return null;
            }
            long now = System.nanoTime();
            if (!Arrays.equals(frame, observedFrame[0])) {
                observedFrame[0] = frame;
                stableSince[0] = now;
                return null;
            }
            return now - stableSince[0] >= 750_000_000L ? frame : null;
        });
        captureViewport(label);
        step("Captured a visibly rendered document frame for " + label);
        return ready;
    }

    private boolean hasLightDocumentRegion(byte[] frame) {
        // The Chrome viewer startup screen is dark. The documented document has a light page surface.
        try (var encoded = new ByteArrayInputStream(frame)) {
            BufferedImage screen = ImageIO.read(encoded);
            int light = 0;
            int samples = 0;
            for (int y = screen.getHeight() / 4; y < screen.getHeight() * 3 / 4; y += 16) {
                for (int x = screen.getWidth() / 3; x < screen.getWidth() * 9 / 10; x += 16) {
                    int rgb = screen.getRGB(x, y);
                    if (((rgb >> 16) & 255) > 190 && ((rgb >> 8) & 255) > 190 && (rgb & 255) > 190) {
                        light++;
                    }
                    samples++;
                }
            }
            return samples > 0 && light * 5 >= samples;
        } catch (IOException unreadable) {
            return false;
        }
    }

    protected final void closePdfTab(Viewer viewer) throws IOException {
        if (!viewer.pdfTab().equals(viewer.sourceTab())) {
            browser().close();
            browser().switchTo().window(viewer.sourceTab());
            step("Closed the PDF tab and returned to the catalogue");
        }
    }

    protected final Path awaitDownloadedPdf() throws IOException {
        return waitFor(driver -> {
            try (var entries = Files.list(downloadDirectory())) {
                // The catalogue can serve the public PDF under an extensionless volume identifier.
                List<Path> files = entries.filter(Files::isRegularFile).filter(this::completedDownload).toList();
                return files.size() == 1 ? files.getFirst() : null;
            } catch (IOException readError) {
                return null;
            }
        });
    }

    private boolean completedDownload(Path path) {
        String name = path.getFileName().toString().toLowerCase(Locale.ROOT);
        return !name.startsWith(".") && !name.endsWith(".crdownload") && !name.endsWith(".tmp");
    }

    protected final void readPdfWithPoppler(Path pdf) throws IOException, InterruptedException {
        Path info = downloadDirectory().resolve("pdfinfo.txt");
        try {
            boolean opened = runReader("pdfinfo", List.of(pdf.toString()), info);
            expect(opened, "saved file opens as a valid PDF", Files.readString(info));
            Path cover = downloadDirectory().resolve("downloaded-pdf-cover");
            boolean rendered = runReader("pdftoppm",
                List.of("-f", "1", "-l", "1", "-r", "120", "-png", "-singlefile", pdf.toString(), cover.toString()),
                downloadDirectory().resolve("cover-render.log"));
            expect(rendered && Files.isRegularFile(Path.of(cover + ".png")), "a rendered saved-file cover",
                rendered ? "cover render completed" : "reader could not render the first page");
        } catch (IOException error) {
            block("The saved PDF was captured, but the local PDF reader could not run or its evidence was inaccessible");
            throw error;
        }
    }

    private boolean runReader(String command, List<String> arguments, Path output)
            throws IOException, InterruptedException {
        String configured = System.getenv("AAU_" + command.toUpperCase(Locale.ROOT));
        List<String> invocation = new ArrayList<>();
        invocation.add(configured == null || configured.isBlank() ? command : configured);
        invocation.addAll(arguments);
        Files.createFile(output);
        Process proc = new ProcessBuilder(invocation).redirectErrorStream(true).redirectOutput(output.toFile()).start();
        try {
            if (!proc.waitFor(20, TimeUnit.SECONDS)) {
                block("The PDF reader exceeded its bounded execution time");
            }
            return proc.exitValue() == 0;
        } finally {
            if (proc.isAlive()) {
                proc.destroyForcibly();
            }
        }
    }

    protected record Viewer(String sourceTab, String pdfTab, String url) { }
}
