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
 * J1 regressor realGDPGrowth: the real GDP index (2015=100) of the simulated year, held at its
 * Parameters.UNEMPLOYMENT_GDP_INDEX_LAST_YEAR value in later years.
 */
class UnemploymentGdpIndexTest {

    @ParameterizedTest
    @CsvSource({"2020, 2020", "2025, 2025", "2026, 2025", "2070, 2025"})
    void gdpIndexIsHeldAfterLastEstimationYear(int simulatedYear, int expectedGdpYear) {
        try (MockedStatic<Parameters> parameters = mockStatic(Parameters.class, CALLS_REAL_METHODS)) {
            // index value encodes the year it was read for
            parameters.when(() -> Parameters.getTimeSeriesValue(anyInt(), eq(TimeSeriesVariable.GDP)))
                    .thenAnswer(inv -> (double) (Integer) inv.getArgument(0));
            Person person = spy(new Person(1L));
            doReturn(simulatedYear).when(person).getYear();

            assertEquals(100.0 * expectedGdpYear, person.getDoubleValue(Person.Variables.realGDPGrowth), 0.0);
        }
    }
}
