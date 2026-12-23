package simpaths.model.person;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.EnumSource;
import simpaths.data.Parameters;
import simpaths.model.Person;
import simpaths.model.enums.Gender;
import simpaths.model.enums.Les_c4;
import simpaths.model.enums.Les_c5;
import simpaths.model.utilities.AnnuityRates;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

class PrivatePensionTest {

    @Test
    void occupationalAndPersonalContributionsGrowOneModelledPot() {
        PrivatePension prior = new PrivatePension();
        prior.setWealth(38_000);
        PrivatePension current = new PrivatePension();
        current.setWealthPensPpContRate(0.10);
        current.setWealthPensOpEeContRate(0.04);
        current.setWealthPensOpErContRate(0.06);

        current.projectWealth(prior, 100_000, 0.05, Les_c5.EmployedOrSelfEmployed);

        assertEquals(59_900, current.getWealth(), 1e-6);
    }

    @ParameterizedTest
    @EnumSource(value = Les_c5.class, names = {"Inactive", "Unemployed", "Student"})
    void nonWorkerReceivesReturnsWithoutNewPensionContributions(Les_c5 status) {
        PrivatePension prior = new PrivatePension();
        prior.setWealth(38_000);
        PrivatePension current = new PrivatePension();
        current.setWealthPensPpContRate(0.10);
        current.setWealthPensOpEeContRate(0.04);
        current.setWealthPensOpErContRate(0.06);

        current.projectWealth(prior, 100_000, 0.05, status);

        assertEquals(39_900, current.getWealth(), 1e-6);
        assertEquals(0, current.getWealthPensPpContRate(), 1e-6);
        assertEquals(0, current.getWealthPensOpEeContRate(), 1e-6);
        assertEquals(0, current.getWealthPensOpErContRate(), 1e-6);
    }

    @ParameterizedTest
    @EnumSource(value = Les_c5.class, mode = EnumSource.Mode.EXCLUDE, names = "EmployedOrSelfEmployed")
    void pensionMembershipUsesFiveCategoryStatus(Les_c5 status) {
        Person person = new Person(1L);
        person.setLabC4(Les_c4.EmployedOrSelfEmployed);
        person.setLabC5(status);
        PrivatePension pension = new PrivatePension();

        pension.membership(person, true, true, 0.5, 0.5);

        assertFalse(pension.isWealthPensOpMemberFlag());
        assertFalse(pension.isWealthPensPpMemberFlag());
    }

    @Test
    void annualCopyPreservesPensionBalanceAndPensionerStatus() {
        PrivatePension original = new PrivatePension();
        original.setWealth(38_000);
        original.setPensionIncomeAnnual(1_000);
        original.setWealthPensAccessFlag(true);

        PrivatePension copy = new PrivatePension(original);

        assertEquals(38_000, copy.getWealth(), 1e-6);
        assertEquals(1_000, copy.getPensionIncomeAnnual(), 1e-6);
        assertTrue(copy.isWealthPensAccessFlag());
        copy.setWealth(0);
        assertEquals(38_000, original.getWealth(), 1e-6);
    }

    @Test
    void pensionAccessConvertsThePotToIncomeAndClearsItsStockAndContributions() {
        PrivatePension working = new PrivatePension();
        working.setWealth(100_000);
        AnnuityRates savedRates = Parameters.annuityRates;
        double savedShare = Parameters.pensionLumpSumShare;
        double savedCap = Parameters.pensionLumpSumCap;
        try {
            AnnuityRates rates = mock(AnnuityRates.class);
            when(rates.getAnnuityRateByGenderAgeYear(Gender.Male, 65, 2030)).thenReturn(10.0);
            Parameters.annuityRates = rates;
            Parameters.pensionLumpSumShare = 0.25;
            Parameters.pensionLumpSumCap = 250_000;
            PrivatePension pension = new PrivatePension();
            pension.setWealthPensPpContRate(0.10);
            pension.setWealthPensOpEeContRate(0.04);
            pension.setWealthPensOpErContRate(0.06);

            pension.projectPensionAccess(65, Gender.Male, 2030, working);

            assertEquals(25_000, pension.getWealthPensLumpSumYear(), 1e-6);
            assertEquals(7_500, pension.getPensionIncomeAnnual(), 1e-6);
            assertEquals(0, pension.getWealth(), 1e-6);
            assertTrue(pension.isWealthPensAccessFlag());
            assertFalse(pension.isWealthPensPpMemberFlag());
            assertFalse(pension.isWealthPensOpMemberFlag());
            assertEquals(0, pension.getWealthPensPpContRate(), 1e-6);
            assertEquals(0, pension.getWealthPensOpEeContRate(), 1e-6);
            assertEquals(0, pension.getWealthPensOpErContRate(), 1e-6);
        } finally {
            Parameters.annuityRates = savedRates;
            Parameters.pensionLumpSumShare = savedShare;
            Parameters.pensionLumpSumCap = savedCap;
        }
    }
}
