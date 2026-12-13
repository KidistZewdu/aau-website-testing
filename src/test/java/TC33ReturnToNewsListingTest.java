/** TC33 / TS10: return to a usable News listing from an article by Back or source-tab switch. */
public class TC33ReturnToNewsListingTest extends AauNewsCases {
    @Override protected String caseId() { return "TC33"; }

    @Override protected void checkCase() throws Exception {
        // Use a currently available card. Source and return evidence records the actual navigation method.
        NewsCard news = findNews(false);
        returnToNews(openArticle(news));
        completeAssessment();
    }
}
