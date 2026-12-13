/** TC22 / TS07: inspect completion, empty feedback and filter retention for a harmless unmatched keyword. */
public class TC22UnmatchedUndergraduateProgramSearchTest extends AauProgramCases {
    @Override protected String caseId() { return "TC22"; }

    @Override protected void checkCase() throws Exception {
        // Await a confirmed response. An inconclusive list refresh is recorded as Blocked by the harness.
        ProgramResult result = searchUndergraduate("zzqaunmatched20261126");
        expect(result.programs().isEmpty() && !result.empty().isBlank(), "clear feedback and zero returned programs",
            result.rows() + " | " + result.empty());
        expect(result.undergraduateSelected(), "Undergraduate still selected", String.valueOf(result.undergraduateSelected()));
        completeAssessment();
    }
}
