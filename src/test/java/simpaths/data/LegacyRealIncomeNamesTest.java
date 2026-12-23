package simpaths.data;

import microsim.data.MultiKeyCoefficientMap;
import org.apache.poi.ss.usermodel.DataFormatter;
import org.apache.poi.ss.usermodel.Row;
import org.apache.poi.ss.usermodel.Sheet;
import org.apache.poi.ss.usermodel.Workbook;
import org.apache.poi.ss.usermodel.WorkbookFactory;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;

import java.io.File;
import java.nio.file.Paths;
import java.util.Arrays;
import java.util.List;

import static org.junit.jupiter.api.Assertions.*;

/**
 * Old notation (RealIncomeChange = income-fall flag, RealIncomeDecrease_D = D.log_income) is read as the new
 * notation (RealIncomeDecreaseFlag, RealIncomeChange) in the financial distress and health workbooks.
 */
class LegacyRealIncomeNamesTest {

    private static final String DIR = Paths.get(System.getProperty("user.dir"), "input", "regression_files").toString();

    private static MultiKeyCoefficientMap map(String[] rows, double[] coefficients) {
        String[] values = new String[rows.length + 1];
        values[0] = "COEFFICIENT";
        System.arraycopy(rows, 0, values, 1, rows.length);
        MultiKeyCoefficientMap map = new MultiKeyCoefficientMap(new String[]{"REGRESSOR"}, values);
        for (int i = 0; i < rows.length; i++) {
            Object[] row = new Object[rows.length + 1];
            row[0] = coefficients[i];
            for (int j = 0; j < rows.length; j++) row[j + 1] = 10.0 * i + j;   // covariance entry (i,j)
            map.putValue(rows[i], row);
        }
        return map;
    }

    @Test
    void oldNotationIsRenamedOnBothAxesKeepingValues() {
        MultiKeyCoefficientMap legacy = map(new String[]{"demAge", "RealIncomeChange", "RealIncomeDecrease_D"},
                new double[]{0.5, 0.192, -0.103});
        MultiKeyCoefficientMap read = Parameters.translateLegacyRealIncomeNames(legacy,
                DIR + File.separator + "reg_financial_distress.xlsx", "FinDis");

        assertEquals(List.of("COEFFICIENT", "demAge", "RealIncomeDecreaseFlag", "RealIncomeChange"),
                Arrays.asList(read.getValuesNames()));
        assertNull(read.getValue("RealIncomeDecrease_D"));
        assertEquals(0.192, read.getValue("RealIncomeDecreaseFlag", "COEFFICIENT"));
        assertEquals(-0.103, read.getValue("RealIncomeChange", "COEFFICIENT"));
        assertEquals(0.5, read.getValue("demAge", "COEFFICIENT"));
        // covariance (flag, D.log_income) was (row 1, column 2) and keeps its value
        assertEquals(12.0, read.getValue("RealIncomeDecreaseFlag", "RealIncomeChange"));
        assertEquals(21.0, read.getValue("RealIncomeChange", "RealIncomeDecreaseFlag"));
    }

    @Test
    void newNotationAndOtherWorkbooksAreUnchanged() {
        MultiKeyCoefficientMap current = map(new String[]{"RealIncomeChange", "RealIncomeDecreaseFlag"}, new double[]{1, 2});
        assertSame(current, Parameters.translateLegacyRealIncomeNames(current, DIR + "/reg_health_mental.xlsx", "HM2_Males_L"));

        MultiKeyCoefficientMap legacy = map(new String[]{"RealIncomeChange", "RealIncomeDecrease_D"}, new double[]{1, 2});
        assertSame(legacy, Parameters.translateLegacyRealIncomeNames(legacy, DIR + "/reg_education.xlsx", "E1a"));
    }

    @Test
    void mixedNotationIsRejected() {
        MultiKeyCoefficientMap mixed = map(new String[]{"RealIncomeDecrease_D", "RealIncomeDecreaseFlag"}, new double[]{1, 2});
        assertThrows(IllegalArgumentException.class, () ->
                Parameters.translateLegacyRealIncomeNames(mixed, DIR + "/reg_health_wellbeing.xlsx", "DLS2_Males"));
    }

    /** Every sheet the model reads that uses the income-change regressors loads in the new notation. */
    @ParameterizedTest
    @CsvSource({
            "reg_financial_distress.xlsx, FinDis",
            "reg_health_mental.xlsx, HM2_Males_L", "reg_health_mental.xlsx, HM2_Females_L",
            "reg_health_mental.xlsx, HM2_Males_C", "reg_health_mental.xlsx, HM2_Females_C",
            "reg_health_wellbeing.xlsx, DHE_MCS2_Males", "reg_health_wellbeing.xlsx, DHE_MCS2_Females",
            "reg_health_wellbeing.xlsx, DHE_PCS2_Males", "reg_health_wellbeing.xlsx, DHE_PCS2_Females",
            "reg_health_wellbeing.xlsx, DLS2_Males", "reg_health_wellbeing.xlsx, DLS2_Females",
    })
    void modelWorkbooksLoadInNewNotation(String file, String sheet) throws Exception {
        String path = DIR + File.separator + file;
        MultiKeyCoefficientMap read = Parameters.safeReadExcel(path, sheet, 1);
        assertNull(read.getValue("RealIncomeDecrease_D"), sheet);
        assertNotNull(read.getValue("RealIncomeChange"), sheet);
        assertNotNull(read.getValue("RealIncomeDecreaseFlag"), sheet);

        // In the old notation, the income-fall flag's coefficient was stored as RealIncomeChange.
        Double oldFlag = null, oldChange = null;
        try (Workbook wb = WorkbookFactory.create(new File(path), null, true)) {
            Sheet ws = wb.getSheet(sheet);
            DataFormatter f = new DataFormatter();
            for (Row row : ws) {
                String name = f.formatCellValue(row.getCell(0));
                if ("RealIncomeChange".equals(name)) oldFlag = row.getCell(1).getNumericCellValue();
                if ("RealIncomeDecrease_D".equals(name)) oldChange = row.getCell(1).getNumericCellValue();
            }
        }
        if (oldChange != null) {
            assertEquals(oldFlag, ((Number) read.getValue("RealIncomeDecreaseFlag", "COEFFICIENT")).doubleValue(), 0.0);
            assertEquals(oldChange, ((Number) read.getValue("RealIncomeChange", "COEFFICIENT")).doubleValue(), 0.0);
        }
    }
}
