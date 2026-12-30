# How to Run and Update Integration Tests

`RunSimPathsIntegrationTest` (`src/test/java/simpaths/integrationtest/RunSimPathsIntegrationTest.java`) runs the full simulation end-to-end and compares the resulting CSV output against reference files and checks the UK macro scenario.

## What it does

1. Builds the input database with `test_create_database.yml` and checks that `input/input.mv.db` and related files are created.
2. Runs a full simulation with `test_run.yml`.
3. Compares the CSV files in the baseline run's `output/INTEGRATION_TESTS/csv/` directory against the reference files in `src/test/java/simpaths/integrationtest/expected/`:
      - `WealthIncomeStatistics.csv`
      - `DemographicStatistics.csv`
      - `WellbeingByGender.csv`
      - `HealthStatistics.csv`
      - `LabourStatistics.csv`

`AlignmentStatistics.csv` is only checked for existence, not compared value-by-value.

4. Runs `test_macro_uk.yml` with the same training database and `-P none`. This run writes to separate experiment folders. The test looks for newly created `MacroPaths.csv` and `Person.csv` files. It checks the 2022Q1 rate shock and the hourly wage response against the 2021Q1 bundle, and checks that the post-alignment participation rate and full-time earnings agree with the person records.

Numeric values are compared with a tolerance rather than exact string matching (see below), so small floating-point differences between runs or platforms don't fail the test on their own.

## Running it locally

The test drives the packaged `multirun.jar` directly, so it needs a current build before it runs:

```bash
mvn verify
```

`mvn verify` packages the jars, runs the Failsafe integration test and checks its result. `mvn test` does **not** run this test: it is excluded by name there and only picked up by the Failsafe plugin (`**/*IntegrationTest.java`). Running `failsafe:integration-test` alone does not execute Failsafe's result-verification goal.

## Adjusting the tolerance locally

Numeric comparison uses two constants at the top of `RunSimPathsIntegrationTest`:

```java
private static final double ABS_EPSILON = 1e-9;
private static final double REL_EPSILON = 1e-6;
```

For each pair of values, the allowed tolerance is `max(ABS_EPSILON, REL_EPSILON * max(|expected|, |actual|))`.

If you are iterating locally and expect larger run-to-run noise (for example while experimenting with the number of simulated agents, or RNG seeding), you can temporarily raise one or both constants to stop unrelated noise from failing the test while you focus on a specific change. Revert them before committing — the checked-in values are the tolerances the project expects in CI.

## When the test fails

A baseline comparison failure prints a line-by-line diff between the actual and expected CSV files. For a macro check failure, inspect the new `MacroPaths.csv` and `Person.csv` files and the failed assertion in `target/failsafe-reports/`. If the difference is expected — for example you changed a substantive model process or the output structure — then:

1. Verify the new output is correct.
2. Replace the expected file with the new output, as the failure message shows:

    ```bash
    cp output/<run-timestamp>/csv/<File>.csv src/test/java/simpaths/integrationtest/expected/<File>.csv
    ```

3. Commit the updated expected file(s) so the change is visible in your pull request and the test passes for reviewers.
