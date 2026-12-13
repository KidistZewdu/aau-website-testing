/** TC31 / TS10: find the exact 27 November 2026 workshop item and open it using the mouse. */
public class TC31WorkshopNewsArticleMouseTest extends AauNewsCases {
    @Override protected String caseId() { return "TC31"; }

    @Override protected void checkCase() throws Exception {
        // The bounded listing search persists each visited page. An unavailable exact item is Blocked.
        NewsCard workshop = findNews(true);
        assessArticle(workshop, openArticle(workshop));
    }
}
