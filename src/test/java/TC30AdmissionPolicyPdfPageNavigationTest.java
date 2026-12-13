/** TC30 / TS09: navigate the browser's PDF viewer to pages 1, 2, then 1 and capture each result. */
public class TC30AdmissionPolicyPdfPageNavigationTest extends AauChromePdfViewerCase {
    @Override protected String caseId() { return "TC30"; }

    @Override protected void checkCase() throws Exception {
        Viewer viewer = openCatalogueViewer();
        try {
            // Select pages inside the open viewer just as a reader would, without reloading the PDF.
            byte[] first = captureViewerPage(1, "pdf-page-1", null);
            clickViewerThumbnail(2);
            byte[] second = captureViewerPage(2, "pdf-page-2", first);
            clickViewerThumbnail(1);
            captureViewerPage(1, "pdf-return-page-1", second);
            requireEvidenceReview("Confirm at least two pages exist, that viewer indicators/content show 1, 2, then 1 and each page renders.");
        } finally {
            closePdfTab(viewer);
        }
    }

}
