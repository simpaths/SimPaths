package simpaths.model;

import microsim.engine.SimulationEngine;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;
import org.mockito.MockedStatic;
import simpaths.data.Parameters;
import simpaths.data.statistics.WealthIncomeStatistics;
import simpaths.experiment.SimPathsCollector;
import simpaths.model.enums.Labour;
import simpaths.model.enums.Les_c4;
import simpaths.model.enums.Region;

import java.util.LinkedHashSet;
import java.util.Random;
import java.util.Set;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.mockito.Mockito.*;

class EmploymentEarningsQuintileTest {

    @ParameterizedTest
    @ValueSource(doubles = {1.0, 1.1})
    void pensionsUseTheDistributionAfterAllLabourChoices(double wageMultiplier) {
        SimPathsModel model = mock(SimPathsModel.class);
        when(model.getYear()).thenReturn(2022);
        SimPathsCollector collector = new SimPathsCollector(model);
        WealthIncomeStatistics statistics = new WealthIncomeStatistics();
        collector.setWealthIncomeStats(statistics);
        when(model.getCollector()).thenReturn(collector);

        Set<Person> people = new LinkedHashSet<>();
        Set<BenefitUnit> units = new LinkedHashSet<>();
        when(model.getPersons()).thenReturn(people);

        // The previous year's cut-offs would put everyone in the bottom group.
        statistics.setEmployedEarningsP20(1_000_000.0);
        for (int i = 1; i <= 9; i++) {
            Person worker = spy(new Person(i));
            worker.setLabC4(Les_c4.NotEmployed);
            worker.setLabWageFullTimeHrly(10.0 * i * wageMultiplier);
            doReturn(40).when(worker).getLabourSupplyHoursWeekly();
            people.add(worker);

            BenefitUnit unit = mock(BenefitUnit.class);
            when(unit.getAtRiskOfWork()).thenReturn(true);
            when(unit.getRegion()).thenReturn(Region.UKI);
            when(unit.getCollector()).thenReturn(collector);
            doReturn(unit).when(worker).getBenefitUnit();
            doAnswer(call -> {
                worker.setLabourSupplyWeekly(Labour.THIRTY_EIGHT);
                return null;
            }).when(unit).updateLabourSupply();
            units.add(unit);
        }
        Person nonWorker = new Person(10L);
        nonWorker.setLabC4(Les_c4.NotEmployed);
        people.add(nonWorker);

        // For nine equally spaced earnings, the four cut-offs are observations 2, 4, 6 and 8.
        double annualStep = 10.0 * wageMultiplier * 40 * Parameters.WEEKS_PER_YEAR;
        Person thirdWorker = people.stream().skip(2).findFirst().orElseThrow();
        BenefitUnit thirdUnit = thirdWorker.getBenefitUnit();
        doAnswer(call -> {
            assertEquals(2 * annualStep, statistics.getEmployedEarningsP20(), 1e-8);
            assertEquals(4 * annualStep, statistics.getEmployedEarningsP40(), 1e-8);
            assertEquals(6 * annualStep, statistics.getEmployedEarningsP60(), 1e-8);
            assertEquals(8 * annualStep, statistics.getEmployedEarningsP80(), 1e-8);
            assertEquals(1.0, thirdWorker.getDoubleValue(Person.Variables.Earnings_Q2));
            return null;
        }).when(thirdUnit).updateIncomeAfterLabourChoice();

        SimulationEngine engine = mock(SimulationEngine.class);
        when(engine.getManager(SimPathsModel.class.getCanonicalName())).thenReturn(model);
        try (MockedStatic<SimulationEngine> engines = mockStatic(SimulationEngine.class);
             MockedStatic<Parameters> parameters = mockStatic(Parameters.class, CALLS_REAL_METHODS)) {
            engines.when(SimulationEngine::getInstance).thenReturn(engine);
            engines.when(SimulationEngine::getRnd).thenReturn(new Random(1L));
            parameters.when(Parameters::getCountryRegions).thenReturn(Set.of(Region.UKI));
            parameters.when(() -> Parameters.getUKMODpolicyForThisYear(2022)).thenReturn("UK");
            new LabourMarket(units).update(2022);
        }
        verify(thirdUnit).updateIncomeAfterLabourChoice();
    }
}
