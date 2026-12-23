package simpaths.model.benefitunit;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;
import simpaths.data.Parameters;
import simpaths.model.BenefitUnit;

import java.lang.reflect.Field;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.mockito.Mockito.doReturn;
import static org.mockito.Mockito.spy;

/**
 * The labour-supply utility income terms use disposable income only, as hhcon (summed ils_dispy) in the
 * estimation do-files, so they match the leisure x income terms: care costs are not subtracted.
 */
class LabourSupplyIncomeTermsTest {

    private static final double TOLERANCE = 1.0e-10;
    private final boolean childcareFlag = Parameters.flagFormalChildcare;
    private final boolean socialCareFlag = Parameters.flagSocialCare;

    @AfterEach
    void restoreFlags() {
        Parameters.flagFormalChildcare = childcareFlag;
        Parameters.flagSocialCare = socialCareFlag;
    }

    @Test
    void incomeTermsUseDisposableIncomeAndIgnoreCareCosts() throws Exception {
        Parameters.flagFormalChildcare = true;
        Parameters.flagSocialCare = true;
        BenefitUnit unit = spy(new BenefitUnit(1L, 1L));
        doReturn(1234.0).when(unit).getDisposableIncomeMonthlyUpratedToBasePriceYear();
        setField(unit, "xChildCareWeek", 200.0);
        setField(unit, "xCareWeek", 50.0);

        assertEquals(12.34, unit.getDoubleValue(BenefitUnit.Variables.IncomeDiv100), TOLERANCE);
        assertEquals(12.34 * 12.34, unit.getDoubleValue(BenefitUnit.Variables.IncomeSqDiv10000), TOLERANCE);
    }

    private static void setField(BenefitUnit unit, String name, double value) throws Exception {
        Field field = BenefitUnit.class.getDeclaredField(name);
        field.setAccessible(true);
        field.set(unit, value);
    }
}
