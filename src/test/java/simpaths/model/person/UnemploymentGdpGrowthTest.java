package simpaths.model.person;

import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.mockito.MockedStatic;
import simpaths.data.Parameters;
import simpaths.model.Person;
import simpaths.model.enums.TimeSeriesVariable;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.mockito.ArgumentMatchers.anyInt;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.CALLS_REAL_METHODS;
import static org.mockito.Mockito.doReturn;
import static org.mockito.Mockito.mockStatic;
import static org.mockito.Mockito.spy;

/**
 * J1 regressor realGDPGrowthL1: growth of real GDP per head in the year before the simulated year,
 * 100 * (ln GDPpc(t-1) - ln GDPpc(t-2)), as in 14_reg_unemployment.do.
 */
class UnemploymentGdpGrowthTest {

    @ParameterizedTest
    @CsvSource({"2021", "2025", "2070"})
    void growthIsLaggedLogDifferenceOfGdpPerHead(int simulatedYear) {
        try (MockedStatic<Parameters> parameters = mockStatic(Parameters.class, CALLS_REAL_METHODS)) {
            // GDP per head grows by 5% between the two years before the simulated year
            parameters.when(() -> Parameters.getTimeSeriesValue(anyInt(), eq(TimeSeriesVariable.GDPperCapita)))
                    .thenAnswer(inv -> {
                        int year = inv.getArgument(0);
                        if (year == simulatedYear - 1) return 30000.0 * 1.05;
                        if (year == simulatedYear - 2) return 30000.0;
                        return Double.NaN;
                    });
            Person person = spy(new Person(1L));
            doReturn(simulatedYear).when(person).getYear();

            assertEquals(100.0 * Math.log(1.05), person.getDoubleValue(Person.Variables.realGDPGrowthL1), 1e-12);
        }
    }
}
