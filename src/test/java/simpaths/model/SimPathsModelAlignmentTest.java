package simpaths.model;

import org.junit.jupiter.api.Test;
import simpaths.data.Parameters;
import simpaths.model.enums.AlignmentVariable;
import simpaths.model.enums.Country;

import java.util.Map;

import static org.junit.jupiter.api.Assertions.assertEquals;

class SimPathsModelAlignmentTest {

    @Test
    void partnershipAdjustmentUsesNeutralValueWhenRunStartsAfterAlignmentWindow() {
        int previousStartYear = Parameters.startYear;
        int previousEndYear = Parameters.endYear;
        Map<Integer, Double> previousAdjustments = Parameters.partnershipAlignAdjustment;
        try {
            Parameters.startYear = 2024;
            Parameters.endYear = 2026;
            Parameters.instantiateAlignmentMaps();

            SimPathsModel model = new SimPathsModel(Country.UK, 2024);

            assertEquals(0.0, model.getPartnershipAdjustment(2024));
        } finally {
            Parameters.startYear = previousStartYear;
            Parameters.endYear = previousEndYear;
            Parameters.partnershipAlignAdjustment = previousAdjustments;
        }
    }

    @Test
    void partnershipAdjustmentCarriesForwardTheLastAlignedValueWhenAvailable() {
        int previousStartYear = Parameters.startYear;
        int previousEndYear = Parameters.endYear;
        Map<Integer, Double> previousAdjustments = Parameters.partnershipAlignAdjustment;
        try {
            Parameters.startYear = 2022;
            Parameters.endYear = 2025;
            Parameters.instantiateAlignmentMaps();
            Parameters.setAlignmentValue(2023, 1.25, AlignmentVariable.PartnershipAlignment);

            SimPathsModel model = new SimPathsModel(Country.UK, 2022);

            assertEquals(1.25, model.getPartnershipAdjustment(2024));
        } finally {
            Parameters.startYear = previousStartYear;
            Parameters.endYear = previousEndYear;
            Parameters.partnershipAlignAdjustment = previousAdjustments;
        }
    }
}
