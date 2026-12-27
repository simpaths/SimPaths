package simpaths.model;

import microsim.engine.SimulationEngine;
import org.apache.commons.lang3.tuple.Triple;
import org.apache.commons.math3.util.Pair;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.mockito.MockedStatic;
import simpaths.data.Parameters;
import simpaths.model.enums.Country;
import simpaths.model.enums.MacroModelMode;
import simpaths.model.enums.TimeSeriesVariable;
import simpaths.model.enums.UpratingCase;
import simpaths.model.macro.MacroModelManager;
import simpaths.model.taxes.DonorKeys;
import simpaths.model.taxes.DonorTaxImputation;
import simpaths.model.taxes.DonorTaxUnit;
import simpaths.model.taxes.DonorTaxUnitPolicy;
import simpaths.model.taxes.MatchFeature;

import java.lang.reflect.Field;
import java.util.EnumMap;
import java.util.List;
import java.util.Map;
import java.util.Random;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.mockito.Mockito.*;

class DonorTaxUpratingTest {

    @ParameterizedTest
    @CsvSource({
            "RAMSEY_DSGE, false, 2022, 2020, 1.0",
            "OFF,         true,  2022, 2020, 1.5",
            "RAMSEY,      true,  2021, 2020, 1.25",
            "RAMSEY,      true,  2022, 2020, 1.375",
            "RAMSEY_DSGE, true,  2022, 2022, 0.9166666666666667",
            "DSGE,        true,  2022, 2022, 1.1"
    })
    void donorSelectionAndLowIncomeAmountsUseTheSameWageFactor(
            MacroModelMode mode, boolean uprate, int year, int systemYear, double expectedFactor) throws Exception {
        boolean previousFlag = Parameters.taxDonorUpratingByWage;
        var previousSchedule = Parameters.UKMODpolicyScheduleSystemYearMap;
        try (MockedStatic<Parameters> parameters = mockStatic(Parameters.class, CALLS_REAL_METHODS);
             MockedStatic<SimulationEngine> engines = mockStatic(SimulationEngine.class)) {
            Parameters.taxDonorUpratingByWage = uprate;
            Parameters.UKMODpolicyScheduleSystemYearMap = Map.of(year, new Pair<>("UK", systemYear));
            parameters.when(() -> Parameters.readEconomicTimeSeriesStartValues(2021)).thenReturn(Map.of());
            parameters.when(() -> Parameters.getTimeSeriesIndex(2020, UpratingCase.Earnings)).thenReturn(0.8);
            parameters.when(() -> Parameters.getTimeSeriesIndex(2021, UpratingCase.Earnings)).thenReturn(1.0);
            parameters.when(() -> Parameters.getTimeSeriesIndex(2022, UpratingCase.Earnings)).thenReturn(1.2);
            parameters.when(() -> Parameters.getTimeSeriesValue(Parameters.BASE_PRICE_YEAR, TimeSeriesVariable.Inflation))
                    .thenReturn(1.0);
            parameters.when(() -> Parameters.getTimeSeriesValue(systemYear, TimeSeriesVariable.Inflation))
                    .thenReturn(1.25);

            SimPathsModel model = new SimPathsModel(Country.UK, 2021);
            model.setYear(year);
            model.setMacroModelMode(mode);
            // Simulate the annual deviation supplied by the macro pass, including a first-year diagnostic.
            Field manager = SimPathsModel.class.getDeclaredField("macroManager");
            manager.setAccessible(true);
            Field deviation = MacroModelManager.class.getDeclaredField("wageDeviation");
            deviation.setAccessible(true);
            deviation.setDouble(manager.get(model), 10.0);

            SimulationEngine engine = mock(SimulationEngine.class);
            engines.when(SimulationEngine::getInstance).thenReturn(engine);
            engines.when(SimulationEngine::getRnd).thenReturn(new Random(1L));
            when(engine.getManager(SimPathsModel.class.getCanonicalName())).thenReturn(model);

            // Use the final matching regime with two donors and no secondary income or childcare.
            int regime = Parameters.TAXDB_REGIMES - 1;
            Map<MatchFeature, Map<Integer, Integer>> counters = new EnumMap<>(MatchFeature.class);
            for (MatchFeature feature : MatchFeature.values()) {
                counters.put(feature, Map.of(0, 1, 1, 1, 2, 1, 3, 1, 4, 1));
            }
            parameters.when(Parameters::getTaxdbCounter).thenReturn(counters);
            parameters.when(Parameters::getTaxdbReferences)
                    .thenReturn(Map.of(Triple.of(systemYear, regime, 0), List.of(0, 1)));
            parameters.when(Parameters::getDonorPool)
                    .thenReturn(List.of(donor(1, systemYear, 100.0), donor(2, systemYear, 125.0)));

            DonorKeys keys = mock(DonorKeys.class);
            when(keys.getSimYear()).thenReturn(year);
            when(keys.getPriceYear()).thenReturn(Parameters.BASE_PRICE_YEAR);
            when(keys.isLowIncome(regime)).thenReturn(true);
            when(keys.getRandomDraw()).thenReturn(0.01);
            double adjustment = expectedFactor / 1.25;
            when(keys.getOriginalIncomePerWeek()).thenReturn(100.0 * adjustment / Parameters.WEEKS_PER_MONTH);

            DonorTaxImputation result = new DonorTaxImputation(keys);
            result.evaluate();

            assertEquals(1L, result.getDonorID());
            assertEquals(90.0 * adjustment, result.getDisposableIncomePerMonth(), 1e-9);
            assertEquals(20.0 * adjustment, result.getBenefitsReceivedPerMonth(), 1e-9);
        } finally {
            Parameters.taxDonorUpratingByWage = previousFlag;
            Parameters.UKMODpolicyScheduleSystemYearMap = previousSchedule;
        }
    }

    private DonorTaxUnit donor(long id, int systemYear, double income) {
        DonorTaxUnit unit = new DonorTaxUnit();
        unit.setId(id);
        unit.setWeight(1.0);
        DonorTaxUnitPolicy policy = new DonorTaxUnitPolicy();
        policy.setSystemYear(systemYear);
        policy.setOriginalIncomePerMonth(income);
        policy.setDisposableIncomePerMonth(0.9 * income);
        policy.setBenMeansTestPerMonth(0.2 * income);
        policy.setBenNonMeansTestPerMonth(0.0);
        policy.setReceivesUC(0);
        policy.setReceivesLegacyBenefit(0);
        unit.getPolicies().add(policy);
        return unit;
    }
}
