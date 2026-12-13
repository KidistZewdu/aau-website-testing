/** TC20 / TS07: confirm the Amharic keyword returns a program tagged UG or Undergraduate. */
public class TC20UndergraduateAmharicSearchTest extends AauProgramCases {
    @Override protected String caseId() { return "TC20"; }

    @Override protected void checkCase() throws Exception {
        // Select the documented filter, submit Amharic, and save the settled result cards and selected inputs.
        ProgramResult result = searchUndergraduate("Amharic");
        expect(result.undergraduateSelected() && result.keyword().equals("Amharic"),
            "Undergraduate and keyword Amharic visibly selected", result.undergraduateSelected() + " | " + result.keyword());
        expect(result.matchingAmharic().isPresent(), "an Amharic result tagged Undergraduate or UG", result.rows().toString());
        completeAssessment(); // The shared harness closes the fresh browser after persisting evidence.
    }
}
