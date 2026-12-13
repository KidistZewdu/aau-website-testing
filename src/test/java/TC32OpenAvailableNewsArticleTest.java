/** TC32 / TS10: open an available dated article other than the named workshop item. */
public class TC32OpenAvailableNewsArticleTest extends AauNewsCases {
    @Override protected String caseId() { return "TC32"; }

    @Override protected void checkCase() throws Exception {
        // Record the title and date from the source before assessing the opened title and paragraphs.
        NewsCard news = findNews(false);
        assessArticle(news, openArticle(news));
    }
}
