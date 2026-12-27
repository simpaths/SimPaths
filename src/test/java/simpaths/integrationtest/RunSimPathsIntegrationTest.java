package simpaths.integrationtest;

import java.io.BufferedReader;
import java.io.File;
import java.io.IOException;
import java.io.InputStreamReader;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.util.List;

import org.apache.commons.csv.CSVFormat;
import org.apache.commons.csv.CSVRecord;
import simpaths.data.Parameters;
import simpaths.model.macro.LaborSupplyAggregator;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import org.junit.jupiter.api.*;

@TestMethodOrder(MethodOrderer.OrderAnnotation.class)
public class RunSimPathsIntegrationTest {
    /** Absolute epsilon for numeric comparison. */
    private static final double ABS_EPSILON = 1e-9;
    /** Relative epsilon for numeric comparison. */
    private static final double REL_EPSILON = 1e-6;

    @Test
    @DisplayName("Initial database setup runs successfully")
    @Order(1)
    void testRunSetup() {
        runCommand(
                "java", "-jar", "multirun.jar", "-DBSetup", "-config", "test_create_database.yml"
        );
    }

    @Test
    @DisplayName("Database and configuration files are created")
    @Order(2)
    void testVerifySetupOutput() {
        assertFileExists("input/input.mv.db");
        assertFileExists("input/UKMOD/UKMODpolicySchedule.xlsx");
        assertFileExists("input/DatabaseCountryYear.xlsx");
    }

    @Test
    @DisplayName("Simulation runs successfully")
    @Order(3)
    void testRunSimulation() {
        runCommand(
            "java", "-jar", "multirun.jar", "-config", "test_run.yml", "-P", "root"
        );
    }

    @Nested
    @DisplayName("Simulation runs successfully")
    @Order(4)
    class testVerifySimulationOutput {

        private static final Path baselineOutput = Path.of("output", "INTEGRATION_TESTS");

        @Test
        public void compareWealthIncomeStatistics() throws IOException {
            compareFiles(
                    baselineOutput.resolve("csv/WealthIncomeStatistics.csv"),
                    Paths.get("src/test/java/simpaths/integrationtest/expected/WealthIncomeStatistics.csv")
            );
        }
        @Test
        public void compareDemographicStatistics() throws IOException {
        compareFiles(
            baselineOutput.resolve("csv/DemographicStatistics.csv"),
            Paths.get("src/test/java/simpaths/integrationtest/expected/DemographicStatistics.csv")
        );
        }
        @Test
        public void verifyAlignmentStatisticsExported() {
            assertTrue(
                    Files.exists(baselineOutput.resolve("csv/AlignmentStatistics.csv")),
                    "Expected output file is missing: " + baselineOutput.resolve("csv/AlignmentStatistics.csv")
            );
        }
        @Test
        public void compareWellbeingByGender() throws IOException {
            compareFiles(
                    baselineOutput.resolve("csv/WellbeingByGender.csv"),
                    Paths.get("src/test/java/simpaths/integrationtest/expected/WellbeingByGender.csv")
            );
        }
        @Test
        public void compareHealthStatistics() throws IOException {
            compareFiles(
                    baselineOutput.resolve("csv/HealthStatistics.csv"),
                    Paths.get("src/test/java/simpaths/integrationtest/expected/HealthStatistics.csv")
            );
        }
        @Test
        public void compareLabourStatistics() throws IOException {
            compareFiles(
                    baselineOutput.resolve("csv/LabourStatistics.csv"),
                    Paths.get("src/test/java/simpaths/integrationtest/expected/LabourStatistics.csv")
            );
        }
    }

    @Test
    @Order(5)
    @DisplayName("UK macro run applies the 2022Q1 rate shock and captures post-alignment labour outcomes")
    void testUkMacroSimulation() throws IOException {
        // The collector and the macro recorder can write to different experiment folders.
        List<Path> previousOutputs = outputFolders();
        runCommand("java", "-jar", "multirun.jar", "-config", "test_macro_uk.yml", "-P", "none");
        List<Path> newFolders = outputFolders().stream()
                .filter(folder -> !previousOutputs.contains(folder))
                .toList();

        Path macroPaths = newOutputFile(newFolders, "MacroPaths.csv");
        Path persons = newOutputFile(newFolders, "Person.csv");
        List<CSVRecord> quarters = readCsv(macroPaths);
        assertEquals(8, quarters.size(), "Expected four quarters each for 2021 and 2022");
        List<CSVRecord> response = readCsv(Path.of("input", "UK", "MacroModel-2021q1", "irfs_eps_r.csv"));

        for (int i = 0; i < quarters.size(); i++) {
            CSVRecord row = quarters.get(i);
            int year = 2021 + i / 4;
            int quarter = 1 + i % 4;
            String period = year + "Q" + quarter;
            assertEquals(year, Integer.parseInt(row.get("year")), period);
            assertEquals(quarter, Integer.parseInt(row.get("quarter")), period);
            assertEquals(i == 4 ? 1.0 : 0.0, number(row, "eps_r"), period + " rate shock");
            if (year == 2021) {
                assertEquals(0.0, number(row, "participation_rate"), period + " precedes the first labour market");
                continue;
            }
            CSVRecord impulse = response.get(quarter - 1);
            double hourlyCycle = number(impulse, "w") - number(impulse, "h");
            assertEquals(hourlyCycle, number(row, "w") - number(row, "h"), 1e-8, period + " hourly wage cycle");
            double trend = number(row, "w_trend");
            assertTrue(trend > 0.0, period + " Ramsey wage trend");
            double combined = 100.0 * ((1.0 + trend / 100.0) * Math.exp(hourlyCycle / 100.0) - 1.0);
            assertEquals(combined, number(row, "w_total"), 1e-8, period + " combined wage path");
        }
        checkLabourOutcomes(readCsv(persons), quarters.subList(4, 8));
    }

    private static List<Path> outputFolders() throws IOException {
        try (var folders = Files.list(Path.of("output"))) {
            return folders.filter(Files::isDirectory).toList();
        }
    }

    private static Path newOutputFile(List<Path> folders, String name) {
        List<Path> matches = folders.stream()
                .map(folder -> folder.resolve("csv").resolve(name))
                .filter(Files::isRegularFile)
                .toList();
        assertEquals(1, matches.size(), "Expected one new " + name + " under " + folders);
        return matches.getFirst();
    }

    private static List<CSVRecord> readCsv(Path file) throws IOException {
        CSVFormat format = CSVFormat.DEFAULT.builder().setHeader().setSkipHeaderRecord(true).get();
        try (var reader = Files.newBufferedReader(file); var parser = format.parse(reader)) {
            return parser.getRecords();
        }
    }

    private static double number(CSVRecord row, String column) {
        return Double.parseDouble(row.get(column));
    }

    private static void checkLabourOutcomes(List<CSVRecord> people, List<CSVRecord> quarters) {
        int workingAge = 0;
        int working = 0;
        int fullTime = 0;
        for (CSVRecord person : people) {
            if (number(person, "time") != 2022 || !"NotYet".equals(person.get("demExitSample"))) {
                continue;
            }
            int age = Integer.parseInt(person.get("demAge"));
            if (age < LaborSupplyAggregator.DEFAULT_MIN_WORKING_AGE || age > LaborSupplyAggregator.DEFAULT_MAX_WORKING_AGE) {
                continue;
            }
            workingAge++;
            int hours = Integer.parseInt(person.get("labHrsWorkWeek"));
            if (hours > 0) {
                working++;
            }
            // Full-time workers in the original sample have no part-time wage adjustment.
            // Their gross earnings must already include the hourly wage used in the labour market.
            if (hours > Parameters.MIN_HOURS_FULL_TIME_EMPLOYED && !"ImmigrationAlignment".equals(person.get("demEnterSample"))) {
                fullTime++;
                double earnings = hours * number(person, "labWageFullTimeHrly") * Parameters.WEEKS_PER_MONTH;
                assertEquals(earnings, Math.sinh(number(person, "yEmpPersGrossMonth")), 1e-7,
                        "Wage adjustment must precede earnings for person " + person.get("id_Person"));
            }
        }
        assertTrue(fullTime > 0, "No full-time workers available to check the wage adjustment");
        double participation = 100.0 * working / workingAge;
        for (CSVRecord quarter : quarters) {
            assertEquals(participation, number(quarter, "participation_rate"), 1e-7,
                    "The recorded rate must use the population after labour choices and alignment");
        }
    }

    void compareFiles(Path actualFile, Path expectedFile) throws IOException {
        assertTrue(Files.exists(actualFile), "Expected output file is missing: " + actualFile);
        assertTrue(filesMatchWithTolerance(actualFile, expectedFile), fileMismatchMessage(actualFile, expectedFile));
    }

    String fileMismatchMessage(Path actualFile, Path expectedFile) throws IOException {
        List<String> actualLines = Files.readAllLines(actualFile);
        List<String> expectedLines = Files.readAllLines(expectedFile);
        int maxLines = Math.max(expectedLines.size(), actualLines.size());

        StringBuilder differences = new StringBuilder();
        for (int i = 0; i < maxLines; i++) {
            String expectedLine = (i < expectedLines.size()) ? expectedLines.get(i) : "<MISSING>";
            String actualLine = (i < actualLines.size()) ? actualLines.get(i) : "<EXTRA>";

            if (!linesMatchWithTolerance(expectedLine, actualLine)) {
                differences.append(String.format("""
                    Line %d:
                    Expected: %s
                    Actual  : %s
                    """,
                            i + 1, expectedLine, actualLine));
            }
        }

        return String.format("""

            The actual output from the integration test does not match the expected output.

            Actual output file  : %s
            Expected output file: %s

            Differences:

            %s
            IF THIS IS EXPECTED - for example, if you have changed substantive processes within the model
            or the structure of the output, please:

            1. Verify that the output is correct and as expected.
            2. Replace the expected output file with the new output file:
                cp %s %s
            3. Commit this change to Git, so that the changes are visible in your pull request and this test passes.

            """, actualFile, expectedFile, differences, actualFile, expectedFile);
    }

    private boolean filesMatchWithTolerance(Path actualFile, Path expectedFile) throws IOException {
        List<String> actualLines = Files.readAllLines(actualFile);
        List<String> expectedLines = Files.readAllLines(expectedFile);

        if (actualLines.size() != expectedLines.size()) {
            return false;
        }

        for (int i = 0; i < expectedLines.size(); i++) {
            if (!linesMatchWithTolerance(expectedLines.get(i), actualLines.get(i))) {
                return false;
            }
        }
        return true;
    }

    private boolean linesMatchWithTolerance(String expectedLine, String actualLine) {
        String[] expectedTokens = expectedLine.split(",", -1);
        String[] actualTokens = actualLine.split(",", -1);

        if (expectedTokens.length != actualTokens.length) {
            return false;
        }

        for (int i = 0; i < expectedTokens.length; i++) {
            if (!tokensMatchWithTolerance(expectedTokens[i], actualTokens[i])) {
                return false;
            }
        }
        return true;
    }

    private boolean tokensMatchWithTolerance(String expectedToken, String actualToken) {
        String expectedTrimmed = expectedToken.trim();
        String actualTrimmed = actualToken.trim();

        Double expectedNumber = tryParseDouble(expectedTrimmed);
        Double actualNumber = tryParseDouble(actualTrimmed);

        if (expectedNumber != null && actualNumber != null) {
            double e = expectedNumber;
            double a = actualNumber;
            if (Double.isNaN(e) && Double.isNaN(a)) {
                return true;
            }
            if (Double.isNaN(e) || Double.isNaN(a)) {
                return false;
            }
            if (Double.isInfinite(e) || Double.isInfinite(a)) {
                return Double.compare(e, a) == 0;
            }
            double diff = Math.abs(e - a);
            double tolerance = Math.max(ABS_EPSILON, REL_EPSILON * Math.max(Math.abs(e), Math.abs(a)));
            return diff <= tolerance;
        }

        return expectedToken.equals(actualToken);
    }

    private Double tryParseDouble(String value) {
        try {
            return Double.parseDouble(value);
        } catch (NumberFormatException e) {
            return null;
        }
    }

    private void runCommand(String... args) {
        try {
            ProcessBuilder processBuilder = new ProcessBuilder();
            processBuilder.command(args);
            processBuilder.redirectErrorStream(true);

            Process process = processBuilder.start();
            try (BufferedReader reader = new BufferedReader(new InputStreamReader(process.getInputStream()))) {
                String line;
                while ((line = reader.readLine()) != null) {
                    System.out.println(line); // Log output to console when running in Maven
                }
            }
            int exitCode = process.waitFor();

            assertEquals(0, exitCode, "Process exited with error code: " + exitCode);
        } catch (Exception e) {
            throw new RuntimeException("Failed to run: " + e.getMessage(), e);
        }
    }

    private void assertFileExists(String path) {
        assertTrue(new File(path).exists(), "Missing file " + path);
    }
}
