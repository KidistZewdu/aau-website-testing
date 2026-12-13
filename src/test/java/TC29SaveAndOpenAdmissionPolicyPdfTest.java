import java.nio.file.Files;
import java.nio.file.Path;

/** TC29 / TS09: save the catalogue PDF via Download and open the saved file with a local PDF reader. */
public class TC29SaveAndOpenAdmissionPolicyPdfTest extends AauAdmissionPdfCases {
    @Override protected String caseId() { return "TC29"; }
    @Override protected boolean downloadPublicPdf() { return true; }

    @Override protected void checkCase() throws Exception {
        // Chrome saves the public attachment into this attempt. The browser profile itself is temporary.
        startCatalogueDownload();
        Path saved = awaitDownloadedPdf();
        step("Saved " + saved.getFileName() + " (" + Files.size(saved) + " bytes)");
        readPdfWithPoppler(saved);
        requireEvidenceReview("Inspect downloads/downloaded-pdf-cover.png and compare the cover title with the named catalogue entry.");
    }
}
