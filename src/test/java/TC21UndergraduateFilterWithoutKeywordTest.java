/** TC21 / TS07: inspect all displayed program types with a blank keyword and Undergraduate selected. */
public class TC21UndergraduateFilterWithoutKeywordTest extends AauProgramCases {
    @Override protected String caseId() { return "TC21"; }

    @Override protected void checkCase() throws Exception {
        // Fresh navigation clears any old letter filters. The shared helper records all inspected rows and types.
        ProgramResult result = searchUndergraduate("");
        expect(result.undergraduateSelected() && result.keyword().isBlank(), "Undergraduate with an empty keyword",
            result.undergraduateSelected() + " | " + result.keyword());
        boolean valid = result.programs().isEmpty() ? !result.empty().isBlank()
            : result.programs().stream().allMatch(Program::undergraduate);
        expect(valid, "only Undergraduate/UG entries, or clearly explained empty state",
            result.rows() + " | " + result.empty());
        completeAssessment();
    }
}
