import java.awt.image.BufferedImage;
import java.io.ByteArrayInputStream;
import java.io.IOException;
import java.io.UncheckedIOException;
import java.time.Duration;
import java.util.Arrays;

import javax.imageio.ImageIO;

import org.openqa.selenium.OutputType;
import org.openqa.selenium.PageLoadStrategy;
import org.openqa.selenium.TakesScreenshot;
import org.openqa.selenium.TimeoutException;
import org.openqa.selenium.chrome.ChromeDriver;
import org.openqa.selenium.chrome.ChromeOptions;
import org.openqa.selenium.interactions.Actions;
import org.openqa.selenium.support.ui.WebDriverWait;

/** The Chrome PDF viewer is browser UI, separate from the AAU page. */
abstract class AauChromePdfViewerCase extends AauAdmissionPdfCases {
    private static final int THUMBNAIL_X = 142;
    private int width;
    private int height;

    @Override protected ChromeDriver createChromeSession(ChromeOptions options) throws IOException {
        // Wait for the named catalogue row and then the rendered PDF instead of unrelated page resources.
        options.setPageLoadStrategy(PageLoadStrategy.EAGER);
        return super.createChromeSession(options);
    }

    protected final void clickViewerThumbnail(int page) throws IOException {
        int y = thumbnailCenter(page);
        step("Click visible Chrome PDF thumbnail for page " + page + " at " + THUMBNAIL_X + ", " + y);
        new Actions(browser()).moveToLocation(THUMBNAIL_X, y).click().perform();
    }

    protected final byte[] captureViewerPage(int page, String label, byte[] previous) throws IOException {
        byte[][] lastSample = {null};
        long[] stableSince = {0};
        byte[] sampled;
        try {
            sampled = new WebDriverWait(browser(), Duration.ofSeconds(60)).until(driver -> {
                BufferedImage screen = viewerScreenshot((TakesScreenshot) driver);
                width = screen.getWidth();
                height = screen.getHeight();
                if (!hasThumbnailHighlight(screen, page)) {
                    lastSample[0] = null;
                    return null;
                }
                // Compare the paper area, so toolbar changes alone do not count as a new rendered page.
                byte[] sample = paperSample(screen);
                if (sample == null || Arrays.equals(sample, previous)) {
                    lastSample[0] = null;
                    return null;
                }
                long now = System.nanoTime();
                if (!Arrays.equals(sample, lastSample[0])) {
                    lastSample[0] = sample;
                    stableSince[0] = now;
                    return null;
                }
                return now - stableSince[0] >= 750_000_000L ? sample : null;
            });
        } catch (TimeoutException error) {
            captureViewport(label + "-unconfirmed");
            writeViewerState(page, label);
            block("The Chrome viewer did not provide a settled page " + page + " frame with its selected thumbnail");
            throw error;
        }
        captureViewport(label);
        writeViewerState(page, label);
        step("Captured a stable Chrome viewer frame with page " + page + " selected");
        return sampled;
    }

    private void writeViewerState(int page, String label) throws IOException {
        environmentDetail("viewportWidth", width);
        environmentDetail("viewportHeight", height);
        writeEvidence(label + "-state.txt", "URL " + browser().getCurrentUrl().split("[?#]", 2)[0]
                + "\nBrowser screenshot " + width + " x " + height + " CSS pixels"
                + "\nRequested viewer page " + page + "\n");
    }

    private boolean hasThumbnailHighlight(BufferedImage image, int page) {
        // The viewer opens with its thumbnail strip visible at the window size set by the catalogue helper.
        int center = thumbnailCenter(page);
        if (image.getWidth() < 900 || image.getHeight() < center + 25) {
            return false;
        }
        int match = 0;
        for (int y = center - 25; y <= center + 25; y += 5) {
            for (int x = 82; x <= 89; x++) {
                int rgb = image.getRGB(x, y);
                int red = rgb >> 16 & 255;
                int green = rgb >> 8 & 255;
                int blue = rgb & 255;
                if (red > 95 && green > 140 && blue > 200 && blue - red > 35) {
                    match++;
                }
            }
        }
        return match >= 20;
    }

    private byte[] paperSample(BufferedImage image) {
        int left = image.getWidth() * 2 / 5;
        int right = image.getWidth() * 4 / 5;
        int top = image.getHeight() / 6;
        int bottom = image.getHeight() * 4 / 5;
        byte[] values = new byte[((right - left + 7) / 8) * ((bottom - top + 7) / 8)];
        int index = 0;
        int white = 0;
        int printed = 0;
        for (int y = top; y < bottom; y += 8) {
            for (int x = left; x < right; x += 8) {
                int rgb = image.getRGB(x, y);
                int brightness = ((rgb >> 16 & 255) + (rgb >> 8 & 255) + (rgb & 255)) / 3;
                values[index++] = (byte) brightness;
                if (brightness > 210) {
                    white++;
                } else if (brightness < 175) {
                    printed++;
                }
            }
        }
        return white > index / 3 && printed >= 12 ? values : null;
    }

    private static BufferedImage viewerScreenshot(TakesScreenshot driver) {
        try (var encoded = new ByteArrayInputStream(driver.getScreenshotAs(OutputType.BYTES))) {
            return ImageIO.read(encoded);
        } catch (IOException exception) {
            throw new UncheckedIOException(exception);
        }
    }

    private static int thumbnailCenter(int page) {
        return page == 1 ? 150 : 350;
    }
}
