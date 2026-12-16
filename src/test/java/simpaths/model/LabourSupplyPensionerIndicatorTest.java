package simpaths.model;

import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;

import java.lang.reflect.Field;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.mockito.Mockito.doReturn;
import static org.mockito.Mockito.spy;

/**
 * Pensioner indicator in the labour-supply utility (FixedCost_Pensioner, HrsBelow36_Pensioner):
 * reached state pension age OR demPensionerFlag.
 */
class LabourSupplyPensionerIndicatorTest {

    @ParameterizedTest
    @CsvSource({
            "0.0, false, 0.0",
            "1.0, false, 1.0",
            "0.0, true,  1.0",
            "1.0, true,  1.0",
    })
    void pensionerIsStatePensionAgeOrPensionerFlag(double reachedRetirementAge, boolean pensionerFlag, double expected) {
        Person person = spy(new Person(1L));
        doReturn(reachedRetirementAge).when(person).getDoubleValue(Person.Variables.Reached_Retirement_Age);
        person.setDemPensionerFlag(pensionerFlag);

        assertEquals(expected, person.getLabourSupplyPensionerIndicator(), 0.0);
    }

    @ParameterizedTest
    @CsvSource({"0.0, 0.0", "1.0, 1.0"})
    void missingPensionerFlagFallsBackToAgeCondition(double reachedRetirementAge, double expected) throws Exception {
        Person person = spy(new Person(2L));
        doReturn(reachedRetirementAge).when(person).getDoubleValue(Person.Variables.Reached_Retirement_Age);
        Field flag = Person.class.getDeclaredField("demPensionerFlag");
        flag.setAccessible(true);
        flag.set(person, null);

        assertEquals(expected, person.getLabourSupplyPensionerIndicator(), 0.0);
    }
}
