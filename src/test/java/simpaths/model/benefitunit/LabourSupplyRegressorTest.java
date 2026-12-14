package simpaths.model.benefitunit;

import org.junit.jupiter.api.Test;
import simpaths.model.BenefitUnit;
import simpaths.model.Person;
import simpaths.model.enums.Labour;
import simpaths.model.enums.Occupancy;

import java.lang.reflect.Field;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.mockito.Mockito.CALLS_REAL_METHODS;
import static org.mockito.Mockito.doReturn;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

class LabourSupplyRegressorTest {

    @Test
    void labourSupplyLeisureUsesAllHoursInWeekWithoutChangingGlobalLeisure() {
        Person person = mock(Person.class, CALLS_REAL_METHODS);
        doReturn(10.0).when(person).getCareHoursProvidedWeekly();
        doReturn(40.0).when(person).getHoursWorkedWeekly();

        assertEquals(118.0, person.getLabourSupplyLeisureHoursPerWeek(), 0.0);
        assertEquals(76.0, person.getLeisureHoursPerWeek(), 0.0);
    }

    @Test
    void laggedHoursRegressorsUseWeeklyHoursForAllSingleAlternatives() {
        List<Labour> alternatives = List.of(
                Labour.TEN, Labour.TWENTY, Labour.THIRTY,
                Labour.THIRTY_EIGHT, Labour.FORTY_FIVE, Labour.FIFTY_FIVE);

        for (int index = 0; index < alternatives.size(); index++) {
            Person male = person(alternatives.get(index), 17, 13);
            Person female = person(alternatives.get(index), 23, 11);
            BenefitUnit singleMale = unit(Occupancy.Single_Male, male, null);
            BenefitUnit singleFemale = unit(Occupancy.Single_Female, null, female);
            int otherIndex = (index + 1) % alternatives.size();

            assertEquals(17.0, singleMale.getDoubleValue(BenefitUnit.Variables.valueOf("Liwwh_" + (index + 1) + "0")), 0.0);
            assertEquals(23.0, singleFemale.getDoubleValue(BenefitUnit.Variables.valueOf("Liwwh_" + (index + 1))), 0.0);
            assertEquals(0.0, singleMale.getDoubleValue(BenefitUnit.Variables.valueOf("Liwwh_" + (otherIndex + 1) + "0")), 0.0);
            assertEquals(0.0, singleFemale.getDoubleValue(BenefitUnit.Variables.valueOf("Liwwh_" + (otherIndex + 1))), 0.0);
        }

        BenefitUnit zeroHoursSingle = unit(
                Occupancy.Single_Female, null, person(Labour.ZERO, 0, 0));
        for (int index = 1; index <= alternatives.size(); index++) {
            assertEquals(0.0, zeroHoursSingle.getDoubleValue(BenefitUnit.Variables.valueOf("Liwwh_" + index)), 0.0);
        }
    }

    @Test
    void laggedHoursRegressorsUseExactStoredHoursForIndependentCoupleChoices() {
        Person male = person(Labour.TEN, 41, 13);
        Person female = person(Labour.ZERO, 0, 0);
        when(male.atRiskOfWork()).thenReturn(true);
        when(female.atRiskOfWork()).thenReturn(false);
        BenefitUnit maleChoice = unit(Occupancy.Couple, male, female);
        assertEquals(41.0, maleChoice.getDoubleValue(BenefitUnit.Variables.Liwwh_Male_1), 0.0);

        Person nonRiskMale = person(Labour.ZERO, 0, 0);
        Person workingFemale = person(Labour.TEN, 47, 11);
        when(nonRiskMale.atRiskOfWork()).thenReturn(false);
        when(workingFemale.atRiskOfWork()).thenReturn(true);
        BenefitUnit femaleChoice = unit(Occupancy.Couple, nonRiskMale, workingFemale);
        assertEquals(47.0, femaleChoice.getDoubleValue(BenefitUnit.Variables.Liwwh_Female_1), 0.0);

        when(nonRiskMale.atRiskOfWork()).thenReturn(true);
        assertEquals(0.0, femaleChoice.getDoubleValue(BenefitUnit.Variables.Liwwh_Female_1), 0.0);
        when(female.atRiskOfWork()).thenReturn(true);
        assertEquals(0.0, maleChoice.getDoubleValue(BenefitUnit.Variables.Liwwh_Male_1), 0.0);
    }

    @Test
    void coupleLaggedHoursRegressorsMatchEveryJointAlternative() {
        List<Labour> alternatives = List.of(
                Labour.ZERO, Labour.TEN, Labour.TWENTY, Labour.THIRTY,
                Labour.THIRTY_EIGHT, Labour.FORTY_FIVE, Labour.FIFTY_FIVE);

        for (int maleIndex = 0; maleIndex < alternatives.size(); maleIndex++) {
            for (int femaleIndex = 0; femaleIndex < alternatives.size(); femaleIndex++) {
                if (maleIndex == 0 && femaleIndex == 0) {
                    continue;
                }

                Person male = person(alternatives.get(maleIndex), 17, 13);
                Person female = person(alternatives.get(femaleIndex), 23, 11);
                BenefitUnit couple = unit(Occupancy.Couple, male, female);
                String alternative = maleIndex + "" + femaleIndex;

                assertEquals(17.0, couple.getDoubleValue(BenefitUnit.Variables.valueOf("Liwwh_Male_" + alternative)), 0.0);
                assertEquals(23.0, couple.getDoubleValue(BenefitUnit.Variables.valueOf("Liwwh_Female_" + alternative)), 0.0);

                int otherFemaleIndex = (femaleIndex + 1) % alternatives.size();
                if (maleIndex != 0 || otherFemaleIndex != 0) {
                    String otherAlternative = maleIndex + "" + otherFemaleIndex;
                    assertEquals(0.0, couple.getDoubleValue(BenefitUnit.Variables.valueOf("Liwwh_Male_" + otherAlternative)), 0.0);
                    assertEquals(0.0, couple.getDoubleValue(BenefitUnit.Variables.valueOf("Liwwh_Female_" + otherAlternative)), 0.0);
                }
            }
        }

        BenefitUnit zeroHoursCouple = unit(
                Occupancy.Couple, person(Labour.ZERO, 0, 0), person(Labour.ZERO, 0, 0));
        assertEquals(0.0, zeroHoursCouple.getDoubleValue(BenefitUnit.Variables.Liwwh_Male_01), 0.0);
        assertEquals(0.0, zeroHoursCouple.getDoubleValue(BenefitUnit.Variables.Liwwh_Female_10), 0.0);
    }

    @Test
    void rawLaggedHoursGetterReturnsTheStoredWeeklyValue() throws Exception {
        Person person = mock(Person.class, CALLS_REAL_METHODS);
        Field laggedHours = Person.class.getDeclaredField("labHrsWorkWeekL1");
        laggedHours.setAccessible(true);
        laggedHours.set(person, 37);

        assertEquals(37, person.getLabHrsWorkWeekL1());
    }

    private static Person person(Labour alternative, int laggedHours, int yearsWorked) {
        Person person = mock(Person.class);
        when(person.getLabourSupplyWeekly()).thenReturn(alternative);
        when(person.getLabHrsWorkWeekL1()).thenReturn(laggedHours);
        when(person.getLiwwh()).thenReturn(yearsWorked);
        return person;
    }

    private static BenefitUnit unit(Occupancy occupancy, Person male, Person female) {
        BenefitUnit unit = mock(BenefitUnit.class, CALLS_REAL_METHODS);
        doReturn(occupancy).when(unit).getOccupancy();
        doReturn(male).when(unit).getMale();
        doReturn(female).when(unit).getFemale();
        return unit;
    }
}
