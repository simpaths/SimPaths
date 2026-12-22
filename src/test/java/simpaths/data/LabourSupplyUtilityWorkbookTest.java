package simpaths.data;

import microsim.data.MultiKeyCoefficientMap;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;

import java.lang.reflect.Method;
import java.nio.file.Paths;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.HashSet;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;

/**
 * Each sheet of reg_labourSupplyUtility.xlsx must load through the model's loader (every regressor known to
 * Java), with one labelled covariance column per coefficient row and a value in every cell. Stata writes e(b) and
 * e(V) by position, so labels that do not match the estimated variables (e.g. a do-file listing fewer
 * variables than were estimated) shift every coefficient after the first mismatch.
 */
class LabourSupplyUtilityWorkbookTest {

    // The model's input workbook; other tests may point Parameters.REGRESSION_DIRECTORY at test fixtures.
    private static final String WORKBOOK = Paths.get(System.getProperty("user.dir"), "input", "regression_files",
            "reg_labourSupplyUtility.xlsx").toString();

    @ParameterizedTest
    @ValueSource(strings = {"Single_Females", "Single_Males", "SingleDep", "Couples", "SingleAC_Females", "SingleAC_Males"})
    void sheetLoadsWithMatchingRowAndColumnLabels(String sheet) throws Exception {
        Method load = Parameters.class.getDeclaredMethod("loadRegressionCoefficientMap", String.class, String.class);
        load.setAccessible(true);
        MultiKeyCoefficientMap map = (MultiKeyCoefficientMap) load.invoke(null,
                WORKBOOK, sheet);

        List<String> rows = new ArrayList<>();
        for (Object key : map.keySet()) rows.add(((org.apache.commons.collections4.keyvalue.MultiKey<?>) key).getKey(0).toString());
        List<String> columns = Arrays.asList(map.getValuesNames());

        assertEquals("COEFFICIENT", columns.get(0), sheet);
        assertEquals(rows.size(), columns.size() - 1, sheet + ": one covariance column per coefficient");
        assertEquals(new HashSet<>(rows), new HashSet<>(columns.subList(1, columns.size())),
                sheet + ": covariance columns must name the coefficient rows");
        for (Object key : map.keySet()) {
            for (String column : columns) {
                Object value = map.getValue(((org.apache.commons.collections4.keyvalue.MultiKey<?>) key).getKey(0), column);
                assertEquals(true, value instanceof Number, sheet + ": missing value at " + key + "/" + column);
            }
        }
    }
}
