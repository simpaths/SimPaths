package simpaths.experiment;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.BeforeEach;
import static org.junit.jupiter.api.Assertions.*;

import java.io.ByteArrayOutputStream;
import java.io.PrintStream;
import java.nio.file.Path;
import java.util.Map;

import simpaths.data.Parameters;
import simpaths.model.SimPathsModel;
import simpaths.model.enums.Country;

public class SimPathsMultiRunTest {

    private static final ByteArrayOutputStream outContent = new ByteArrayOutputStream();
    private static final ByteArrayOutputStream errContent = new ByteArrayOutputStream();

    @BeforeAll
    public static void setUpStreams() {
        System.setOut(new PrintStream(outContent));
        System.setErr(new PrintStream(errContent));
    }

    @BeforeEach
    public void resetStreams() {
        outContent.reset();
        errContent.reset();
    }

    @Test
    public void testSimPathsMultiRunHelpOption() {
        String[] args = {"-h"};
        SimPathsMultiRun.main(args);

        String expectedHelpText = "SimPathsMultiRun can run multiple sequential runs";

        assertTrue(outContent.toString().contains(expectedHelpText));
//        assertEquals("", errContent.toString().trim());
    }

    @Test
    public void testBadConfigFile() {
        String[] args = {"-config", "wrong.yml"};
        SimPathsMultiRun.main(args);

        String expectedErrorText = "Config file wrong.yml not found; please supply a valid config file";
        assertTrue(errContent.toString().contains(expectedErrorText));
    }

    @Test
    public void modelArgsStartYearRefreshesEconomicDefaults() {
        String previousInputDirectory = Parameters.getInputDirectory();
        Parameters.setInputDirectory(Path.of("input").toAbsolutePath().toString());
        try {
            SimPathsModel model = new SimPathsModel(Country.UK, 2019);

            SimPathsMultiRun.updateParameters(model, Map.of("startYear", 2021));
            Map<String, Double> expected = Parameters.readEconomicTimeSeriesStartValues(2021);

            assertEquals(2021, model.getStartYear());
            assertEquals(expected.get("gdp"), model.getGdp());
            assertEquals(expected.get("saving_returns"), model.getSavingReturns());
        } finally {
            Parameters.setInputDirectory(previousInputDirectory);
        }
    }

    // Add more test methods for other scenarios as needed
}
