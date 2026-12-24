package simpaths.model;

import org.junit.jupiter.api.Test;
import simpaths.model.enums.Labour;
import simpaths.model.enums.Les_c4;
import simpaths.model.enums.Les_c5;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.mockito.Mockito.doAnswer;
import static org.mockito.Mockito.doReturn;
import static org.mockito.Mockito.spy;

class ActivityAlignmentRetirementTest {
    @Test
    void alignmentCountsTrialEmploymentWithoutOverwritingRetirement() {
        Person male = spy(new Person(1L));
        doReturn(0.5).when(male).getLabourSupplySingleDraw();
        male.setLabC4L1(Les_c4.EmployedOrSelfEmployed);
        male.setLabC4(Les_c4.Retired);
        Person female = new Person(2L);
        female.setLabC4(Les_c4.Retired);
        female.setLabC5(Les_c5.Unemployed);

        BenefitUnit bu = spy(new BenefitUnit(1L));
        doReturn(male).when(bu).getMale();
        doReturn(female).when(bu).getFemale();
        doAnswer(invocation -> {
            male.setLabourSupplyWeekly(Labour.TWENTY);
            female.setLabourSupplyWeekly(Labour.ZERO);
            return null;
        }).when(bu).updateFixedCostsAndLabour();

        assertEquals(0.5, ActivityAlignmentV2.trialEmploymentFraction(bu));
        assertEquals(Les_c4.Retired, male.getLabC4());
        assertEquals(Les_c5.Retired, male.getLabC5());
        assertEquals(Les_c4.Retired, female.getLabC4());
        assertEquals(Les_c5.Unemployed, female.getLabC5());
        male.setLabourSupplyWeekly(Labour.ZERO);
        assertEquals(Les_c4.Retired, male.getLabC4());
    }
}
