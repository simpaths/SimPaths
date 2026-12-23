package simpaths.data;

import microsim.data.MultiKeyCoefficientMap;
import org.apache.commons.math3.util.FastMath;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import java.util.Arrays;
import java.util.Map;
import java.nio.file.Path;

import static org.junit.jupiter.api.Assertions.*;

class ParametersTest {

    private String previousInputDirectory;

    @BeforeEach
    void useProjectInputDirectory() {
        previousInputDirectory = Parameters.getInputDirectory();
        Parameters.setInputDirectory(Path.of("input").toAbsolutePath().toString());
    }

    @AfterEach
    void restoreInputDirectory() {
        Parameters.setInputDirectory(previousInputDirectory);
    }

    /**
     * Tests regressor validation logic using valid/invalid maps
     */
    @Test
    void validateRegressors() {

        String[] badValueVector = new String[] {"Dag", "Not_a_valid_value"};
        String[] goodValueVector = new String[] {"Dag", "Dhh_owned_L1", "PovertyToNonPoverty"};
        String[] keyVector = new String[] {"REGRESSOR"};

        MultiKeyCoefficientMap badMap = new MultiKeyCoefficientMap(keyVector, badValueVector);
        for (String badValue : badValueVector) {badMap.putValue(badValue, 0);}

        MultiKeyCoefficientMap goodMap = new MultiKeyCoefficientMap(keyVector, goodValueVector);
        for (String goodValue : goodValueVector) {goodMap.putValue(goodValue, 0);}

        assertThrows(RuntimeException.class, () -> Parameters.validateRegressors(badMap, "A map designed to contain invalid values", "Sheet1"));
        assertDoesNotThrow(() -> Parameters.validateRegressors(goodMap, "A map designed to contain valid values", "Sheet1"));

    }

    @Test
    void asinhHandlesLargeNegativeValues() {

        double val = FastMath.asinh(-4.848628049616065E8);

        assertTrue(Double.isFinite(val));
        assertTrue(val < 0.0);
        assertEquals(-20.692523713076813, val, 1.0e-12);
        assertEquals(-FastMath.asinh(4.848628049616065E8), val, 1.0e-12);
    }

    @Test
    void realDataAllowsStartYearsAfterLatestPopulation() {
        assertDoesNotThrow(() -> Parameters.validateStartYear(2025));
        assertThrows(IllegalArgumentException.class, () -> Parameters.validateStartYear(2010));
    }

    @Test
    void economicTimeSeriesStartValuesPreserveWorkbookPrecision() {
        Map<String, Double> values = Parameters.readEconomicTimeSeriesStartValues(2011);

        assertEquals(-0.027392490880683962, values.get("saving_returns"), 1.0e-15);
    }

    @Test
    void economicTimeSeriesStartValuesExtrapolateMissingYears() {
        Map<String, Double> values = Parameters.readEconomicTimeSeriesStartValues(2026);

        double savingReturns2021 = 0.049303785520141474;
        double savingReturns2022 = 0.046286405160227334;
        double annualGrowthFactor = savingReturns2022 / savingReturns2021;
        double expected = savingReturns2022 * Math.pow(annualGrowthFactor, 2026 - 2022);

        assertEquals(expected, values.get("saving_returns"), 1.0e-15);
    }
}
