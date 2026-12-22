package simpaths.model.benefitunit;

import microsim.data.MultiKeyCoefficientMap;
import microsim.statistics.regression.BinomialRegression;
import microsim.statistics.regression.LinearRegression;
import microsim.statistics.regression.RegressionType;
import org.apache.commons.math3.distribution.NormalDistribution;
import org.apache.commons.math3.util.FastMath;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.mockito.MockedStatic;
import simpaths.data.Parameters;
import simpaths.model.BenefitUnit;
import simpaths.model.annotations.UpdateManager;
import simpaths.model.enums.Indicator;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.Mockito.CALLS_REAL_METHODS;
import static org.mockito.Mockito.mockStatic;

class WealthHousingTest {

    @ParameterizedTest
    @CsvSource({
            // Prior property, current equity, mortgage draw, expected mortgage
            "0, -100, 0.01, 2000",
            "0, -100, 0.50, 2000",
            "0,    0, 0.50, 2000",
            "0,  100, 0.50, 2000",
            "0, -100, 0.99, 2000",
            "0,    0, 0.99, 2000",
            "0,  100, 0.99,    0",
            "100, -100, 0.99, 1000",
            "100,    0, 0.99, 1000",
            "100, 100, 0.01, 1000",
            "100, 100, 0.50,    0"
    })
    void mortgageRegressionsUseOwnershipTransitionNotEquitySign(
            double priorProperty, double equity, double draw, double expectedDebt) {
        var current = project(priorProperty, 0.0, equity, draw, 0.5);
        assertEquals(expectedDebt, current.getWealthMortgageDebtValue(), 1e-8);
        assertEquals(equity, current.getWealthHousing().getWealthNetHousing(), 1e-8);
        assertEquals(equity + expectedDebt, current.getWealthPrptyValue(), 1e-8);
        assertTrue(current.isHomeOwner());
    }

    @ParameterizedTest
    @CsvSource({"0,0", "1000,500"})
    void insufficientDrawIsReplacedBeforeSavingTheResidual(double property, double debt) {
        var current = project(property, debt, -3000, 0.99, 0.25);
        double accepted = current.getWealthMortgageDebtValue();
        assertTrue(accepted > 3000);
        assertEquals(-3000, current.getWealthHousing().getWealthNetHousing(), 1e-8);
        assertEquals(Math.log(accepted) - Math.log(1000),
                current.getWealthHousing().getWealthMortgageDebtInnovation(), 1e-10);
    }

    @Test
    void conditionalDrawPreservesValidAmountsAndExcludesEquality() {
        try (MockedStatic<Parameters> parameters = mockStatic(Parameters.class, CALLS_REAL_METHODS)) {
            var normal = new NormalDistribution();
            parameters.when(Parameters::getStandardNormalDistribution).thenReturn(normal);
            // At a cutoff of zero, the 25th percentile is the median rejected
            // draw. It maps to the median acceptable draw (75th percentile).
            assertEquals(normal.inverseCumulativeProbability(0.75),
                    WealthHousing.mortgageShock(0.25, 0, 1, -1), 1e-12);
            assertEquals(normal.inverseCumulativeProbability(0.8),
                    WealthHousing.mortgageShock(0.8, 0, 1, -1));
            assertTrue(WealthHousing.mortgageShock(0.5, 0, 1, -1) > 0);
            assertTrue(WealthHousing.mortgageShock(0.5, -10, 1, -1) > 10);
            assertThrows(IllegalStateException.class, () -> WealthHousing.mortgageShock(0.5, 0, 0, -1));
        }
    }

    private static WealthNonPension project(double priorProperty, double debt, double equity,
                                             double draw, double valueDraw) {
        BenefitUnit unit = new BenefitUnit(1L, 1L);
        WealthNonPension prior = new WealthNonPension(
                priorProperty - debt, priorProperty, debt, 0.0, 0.0, 0.0);
        prior.getWealthHousing().setWealthMortgageDebtInnovation(debt > 0 ? 0.2 : 0);
        unit.setWealthNonPensionForPopulationInitialization(prior);
        UpdateManager.applyAnnotations(unit);
        WealthNonPension current = new WealthNonPension();
        unit.setWealthNonPensionForPopulationInitialization(current);

        // Entry probability is 0.88 for new owners and 0.12 for continuing owners.
        // The new-owner indicator also doubles the amount from 1,000 to 2,000.
        var housing = coefficients(FastMath.asinh(equity));
        housing.putValue("HousingPersistence", 0.0);
        var entry = coefficients(-2.0);
        entry.putValue("NewHomeowner", 4.0);
        var amount = coefficients(Math.log(1000.0));
        amount.putValue("NewHomeowner", Math.log(2.0));
        var rmse = new MultiKeyCoefficientMap(new String[]{"REGRESSION"}, new String[]{"COEFFICIENT"});
        var continuing = coefficients(Math.log(1000.0));
        continuing.putValue("MortgagePersistence", 0.7);
        for (String code : new String[]{"HW1c", "HW1d", "HW2c", "HW2d"})
            rmse.putValue(code, 1.0);

        try (MockedStatic<Parameters> parameters = mockStatic(Parameters.class, CALLS_REAL_METHODS)) {
            parameters.when(Parameters::getStandardNormalDistribution).thenReturn(new NormalDistribution());
            parameters.when(Parameters::getCoefficientMapRMSE).thenReturn(rmse);
            parameters.when(Parameters::getRegHW1a).thenReturn(logit(coefficients(0.0)));
            parameters.when(Parameters::getRegHW1b).thenReturn(logit(coefficients(2.0)));
            parameters.when(Parameters::getRegHW1c).thenReturn(new LinearRegression(housing));
            parameters.when(Parameters::getRegHW1d).thenReturn(new LinearRegression(coefficients(FastMath.asinh(equity))));
            parameters.when(Parameters::getRegHW2a).thenReturn(logit(entry));
            parameters.when(Parameters::getRegHW2b).thenReturn(logit(coefficients(2.0)));
            parameters.when(Parameters::getRegHW2c).thenReturn(new LinearRegression(continuing));
            parameters.when(Parameters::getRegHW2d).thenReturn(new LinearRegression(amount));

            current.projectHousingWealth(unit, prior, 0.01, 0.5, draw, valueDraw);
        }
        return current;
    }

    private static MultiKeyCoefficientMap coefficients(double constant) {
        var map = new MultiKeyCoefficientMap(new String[]{"REGRESSOR"}, new String[]{"COEFFICIENT"});
        map.putValue("Constant", constant);
        return map;
    }

    private static BinomialRegression<Indicator> logit(MultiKeyCoefficientMap map) {
        return new BinomialRegression<>(RegressionType.Logit, Indicator.class, map);
    }
}
