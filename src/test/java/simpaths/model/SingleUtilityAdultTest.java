package simpaths.model;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertSame;

/**
 * The single-person labour-supply terms (Leisure, FixedCost_Disabled, HrsBelow36_HealthPhysicalPcs, ...)
 * describe the only adult of a single unit or, in a couple, the one partner at risk of work: the SingleDep
 * equation (4b, singles with a dependent partner) is estimated on that partner and applied to such couples.
 */
class SingleUtilityAdultTest {

    private static final String MALE = "male";
    private static final String FEMALE = "female";

    @Test
    void singleUnitsUseTheirOnlyAdultWhateverTheirRisk() {
        assertSame(MALE, BenefitUnit.singleUtilityAdult(MALE, null, false, false));
        assertSame(FEMALE, BenefitUnit.singleUtilityAdult(null, FEMALE, false, false));
        assertSame(MALE, BenefitUnit.singleUtilityAdult(MALE, null, true, false));
    }

    @Test
    void couplesWithOnePartnerAtRiskUseThatPartner() {
        assertSame(MALE, BenefitUnit.singleUtilityAdult(MALE, FEMALE, true, false));
        assertSame(FEMALE, BenefitUnit.singleUtilityAdult(MALE, FEMALE, false, true));
    }

    @Test
    void couplesWithBothOrNeitherAtRiskHaveNoSingleAdult() {
        assertNull(BenefitUnit.singleUtilityAdult(MALE, FEMALE, true, true));
        assertNull(BenefitUnit.singleUtilityAdult(MALE, FEMALE, false, false));
        assertNull(BenefitUnit.singleUtilityAdult(null, null, false, false));
    }
}
