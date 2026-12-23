package simpaths.model;

import org.junit.jupiter.api.Test;
import simpaths.data.Parameters;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.mockito.Mockito.doReturn;
import static org.mockito.Mockito.spy;

/**
 * Leisure in the labour-supply utility follows the estimation do-files (issue #599):
 * leisure = 168 - weekly hours worked - weekly care hours provided, floored at zero for
 * singles and adult children, not floored for couples.
 */
class LabourSupplyLeisureTest {

    private static final double TOLERANCE = 1.0e-12;

    @Test
    void endowmentIsFullWeekNotWakingHours() {
        assertEquals(168, Parameters.LABOUR_SUPPLY_LEISURE_ENDOWMENT_WEEKLY);
        assertEquals(126, Parameters.HOURS_IN_WEEK);
    }

    @Test
    void leisureSubtractsHoursWorkedAndCareFrom168() {
        Person person = spy(new Person(1L));
        doReturn(40.0).when(person).getHoursWorkedWeekly();
        doReturn(14.5).when(person).getCareHoursProvidedWeekly();

        assertEquals(168.0 - 40.0 - 14.5, person.getLeisureHoursPerWeek(), TOLERANCE);
    }

    @Test
    void notWorkingAndNoCareGivesFullEndowment() {
        Person person = spy(new Person(2L));
        doReturn(0.0).when(person).getHoursWorkedWeekly();
        doReturn(0.0).when(person).getCareHoursProvidedWeekly();

        assertEquals(168.0, person.getLeisureHoursPerWeek(), TOLERANCE);
    }

    @Test
    void negativeLeisureIsFlooredForSinglesOnly() {
        double negative = 168.0 - 55.0 - 120.0;

        assertEquals(0.0, BenefitUnit.leisureForLabourSupplyUtility(negative, true), TOLERANCE);
        assertEquals(negative, BenefitUnit.leisureForLabourSupplyUtility(negative, false), TOLERANCE);
        assertEquals(73.0, BenefitUnit.leisureForLabourSupplyUtility(73.0, true), TOLERANCE);
        assertEquals(73.0, BenefitUnit.leisureForLabourSupplyUtility(73.0, false), TOLERANCE);
    }
}
