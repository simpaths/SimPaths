package simpaths.model.person;

import org.apache.commons.math3.util.FastMath;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;
import org.mockito.MockedStatic;
import simpaths.data.Parameters;
import simpaths.model.BenefitUnit;
import simpaths.model.Person;
import simpaths.model.enums.Gender;
import simpaths.model.enums.Indicator;
import simpaths.model.enums.Labour;
import simpaths.model.enums.Les_c4;
import simpaths.model.enums.Les_c5;
import simpaths.model.enums.SampleEntry;

import java.lang.reflect.Field;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.anyLong;
import static org.mockito.Mockito.CALLS_REAL_METHODS;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.mockStatic;

/**
 * demPensionerFlag records receipt of a private pension (ypnoab > 0.01, carried forward), as in
 * 02_create_UKHLS_variables.do. Retirement is held in the labour status, not in the flag.
 */
class PensionerFlagRetirementStatusTest {

    private static void set(Person person, String name, Object value) throws Exception {
        Field field = Person.class.getDeclaredField(name);
        field.setAccessible(true);
        field.set(person, value);
    }

    private static Person personWithoutHours(Les_c4 labC4L1, boolean pensionerFlag) {
        Person person = new Person(1L);
        person.setLabC4L1(labC4L1);
        person.setDemPensionerFlag(pensionerFlag);
        person.setLabUnempFlagILO(Indicator.False);
        return person;
    }

    @Test
    void retiredLastYearStaysRetiredWithoutPensionerFlag() {
        Person person = personWithoutHours(Les_c4.Retired, false);
        person.setLabourSupplyWeekly(Labour.ZERO);
        assertEquals(Les_c4.Retired, person.getLabC4());
        assertEquals(Les_c5.Retired, person.getLabC5());
    }

    @Test
    void unemployedRetireeKeepsRetiredC4() {
        Person person = personWithoutHours(Les_c4.Retired, false);
        person.setLabUnempFlagILO(Indicator.True);
        person.setLabourSupplyWeekly(Labour.ZERO);
        assertEquals(Les_c4.Retired, person.getLabC4());
        assertEquals(Les_c5.Unemployed, person.getLabC5());
    }

    @Test
    void retiredThisYearByRetirementProcessStaysRetired() {
        Person person = personWithoutHours(Les_c4.EmployedOrSelfEmployed, false);
        person.setLabC4(Les_c4.Retired);
        person.setLabourSupplyWeekly(Labour.ZERO);
        assertEquals(Les_c4.Retired, person.getLabC4());
        assertEquals(Les_c5.Retired, person.getLabC5());
    }

    @ParameterizedTest
    @ValueSource(booleans = {false, true})
    void scoringHoursDoesNotEraseThisYearsRetirement(boolean pensionerFlag) {
        Person person = personWithoutHours(Les_c4.EmployedOrSelfEmployed, pensionerFlag);
        person.setLabC4(Les_c4.Retired);
        person.setLabourSupplyWeekly(null);
        person.setEvaluatingLabourChoice(true);
        try {
            for (Labour option : Labour.values()) {
                person.setLabourSupplyWeekly(option);
                assertEquals(option, person.getLabourSupplyWeekly());
                if (option != Labour.ZERO) {
                    assertEquals(Les_c4.EmployedOrSelfEmployed, person.getLabC4());
                    assertEquals(Les_c5.EmployedOrSelfEmployed, person.getLabC5());
                }
            }
        } finally {
            person.setEvaluatingLabourChoice(false);
        }
        assertEquals(Les_c4.Retired, person.getLabC4());
        assertEquals(Les_c5.Retired, person.getLabC5());
        person.setLabourSupplyWeekly(Labour.ZERO);
        assertEquals(Les_c4.Retired, person.getLabC4());
        assertEquals(Les_c5.Retired, person.getLabC5());
    }

    @Test
    void newlyRetiredPersonWhoChoosesPositiveHoursIsEmployed() {
        Person person = new Person(1L) {
            @Override
            public double getLabourSupplySingleDraw() {
                return 0.5;
            }
        };
        person.setLabC4L1(Les_c4.EmployedOrSelfEmployed);
        person.setLabC4(Les_c4.Retired);
        person.setEvaluatingLabourChoice(true);
        person.setLabourSupplyWeekly(Labour.ZERO);
        person.setEvaluatingLabourChoice(false);
        person.setLabourSupplyWeekly(Labour.TWENTY);
        assertTrue(person.getLabourSupplyHoursWeekly() > 0);
        assertEquals(Les_c4.EmployedOrSelfEmployed, person.getLabC4());
        assertEquals(Les_c5.EmployedOrSelfEmployed, person.getLabC5());
    }

    @Test
    void pensionerFlagAloneDoesNotMakeNonWorkerRetired() {
        Person person = personWithoutHours(Les_c4.EmployedOrSelfEmployed, true);
        person.setLabourSupplyWeekly(Labour.ZERO);
        assertEquals(Les_c4.NotEmployed, person.getLabC4());
        assertEquals(Les_c5.Inactive, person.getLabC5());
    }

    @Test
    void pensionerFlagIsSetByPrivatePensionIncomeAndIsAbsorbing() {
        Person person = new Person(1L);
        person.setDemPensionerFlag(false);

        person.setYPensPersGrossMonth(FastMath.asinh(0.0));
        person.updatePensionerFlag();
        assertFalse(person.isPensioner());

        person.setYPensPersGrossMonth(FastMath.asinh(250.0));
        person.updatePensionerFlag();
        assertTrue(person.isPensioner());

        person.setYPensPersGrossMonth(FastMath.asinh(0.0));
        person.updatePensionerFlag();
        assertTrue(person.isPensioner());
    }

    @Test
    void copyKeepsPensionerFlagWhateverTheAge() throws Exception {
        try (MockedStatic<Parameters> parameters = mockStatic(Parameters.class, CALLS_REAL_METHODS)) {
            parameters.when(() -> Parameters.getWageAndAgeDifferentialMultivariateNormalDistribution(anyLong()))
                    .thenReturn(new double[]{0.0, 0.0});
            // Previously the flag was forced to false below MIN_AGE_TO_RETIRE: the initial populations
            // include pension recipients under 50, and retirees without a private pension.
            Object[][] cases = {
                    {40, Les_c4.NotEmployed, true},
                    {40, Les_c4.NotEmployed, false},
                    {80, Les_c4.Retired, false},
                    {80, Les_c4.Retired, true},
            };
            for (Object[] c : cases) {
                int age = (Integer) c[0];
                Les_c4 status = (Les_c4) c[1];
                boolean flag = (Boolean) c[2];
                Person original = new Person(1L, 123L);
                original.setDemAge(age);
                original.setDemMaleFlag(Gender.Male);
                original.setLabC4(status);
                set(original, "benefitUnit", mock(BenefitUnit.class));
                set(original, "labWageFullTimeHrly", 0.0);
                set(original, "labHrsWorkEnumWeek", Labour.ZERO);
                original.setDemPensionerFlag(flag);

                Person copy = new Person(original, 456L, SampleEntry.ProcessedInputData);
                assertEquals(flag, copy.isPensioner());
                assertEquals(status, copy.getLabC4());
            }
        }
    }
}
