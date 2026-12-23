package simpaths.model;

import org.apache.poi.ss.usermodel.Row;
import org.apache.poi.ss.usermodel.Sheet;
import org.apache.poi.ss.usermodel.Workbook;
import org.apache.poi.ss.usermodel.WorkbookFactory;
import org.junit.jupiter.api.Test;
import simpaths.model.enums.Labour;

import java.io.File;
import java.lang.reflect.Field;
import java.util.ArrayList;
import java.util.List;

import static org.junit.jupiter.api.Assertions.*;

/**
 * Lagged weekly hours in the labour-supply utility (issue #599). The estimation uses
 * asclogit casevars(temp_l1_lhw [sp_temp_l1_lhw]) with temp_l1_lhw = L1.lhw, so each
 * non-base alternative has a coefficient on the previous year's continuous weekly hours.
 */
class LaggedHoursTermTest {

    private static final double TOLERANCE = 1.0e-12;
    private static final Labour[] B = Labour.values();

    @Test
    void bracketIndicesFollowLabourEnumOrder() {
        assertArrayEquals(new Labour[]{Labour.ZERO, Labour.TEN, Labour.TWENTY, Labour.THIRTY,
                Labour.THIRTY_EIGHT, Labour.FORTY_FIVE, Labour.FIFTY_FIVE}, B);
    }

    @Test
    void parsesSinglesAndCouplesNames() {
        assertEquals(new BenefitUnit.LaggedHoursTerm(Labour.THIRTY, null, null, false),
                BenefitUnit.LaggedHoursTerm.parse("labHrsWorkWeekL1_3"));
        assertEquals(new BenefitUnit.LaggedHoursTerm(null, Labour.TEN, Labour.FIFTY_FIVE, true),
                BenefitUnit.LaggedHoursTerm.parse("labHrsWorkWeekL1_Male_16"));
        assertEquals(new BenefitUnit.LaggedHoursTerm(null, Labour.FIFTY_FIVE, Labour.ZERO, false),
                BenefitUnit.LaggedHoursTerm.parse("labHrsWorkWeekL1_Female_60"));
        assertNull(BenefitUnit.LaggedHoursTerm.parse("Liwwh_3"));
        assertNull(BenefitUnit.LaggedHoursTerm.parse("labHrsWorkWeekL1_7"));
    }

    @Test
    void singlesTermAppliesOnlyToItsAlternative() {
        BenefitUnit.LaggedHoursTerm term = BenefitUnit.LaggedHoursTerm.parse("labHrsWorkWeekL1_4");
        for (Labour alternative : B) {
            double expected = alternative == Labour.THIRTY_EIGHT ? 37.0 : 0.0;
            assertEquals(expected, term.value(null, alternative, 0.0, 37.0), TOLERANCE, "female " + alternative);
            assertEquals(expected, term.value(alternative, null, 37.0, 0.0), TOLERANCE, "male " + alternative);
        }
        assertThrows(IllegalStateException.class, () -> term.value(Labour.ZERO, Labour.THIRTY_EIGHT, 1.0, 1.0));
    }

    @Test
    void eachCouplesTermAppliesOnlyToItsJointAlternative() {
        // For every one of the 49 joint alternatives, exactly the two terms named by it are non-zero:
        // the male term carries the male's lag and the female term the female's lag. 00 has none.
        double maleLag = 41.0;
        double femaleLag = 22.0;
        for (Labour m : B) {
            for (Labour f : B) {
                int nonZero = 0;
                for (int x = 0; x < B.length; x++) {
                    for (int y = 0; y < B.length; y++) {
                        if (x == 0 && y == 0) continue;
                        for (String who : new String[]{"Male", "Female"}) {
                            BenefitUnit.LaggedHoursTerm term =
                                    BenefitUnit.LaggedHoursTerm.parse("labHrsWorkWeekL1_" + who + "_" + x + y);
                            double v = term.value(m, f, maleLag, femaleLag);
                            boolean active = B[x] == m && B[y] == f;
                            double expected = active ? ("Male".equals(who) ? maleLag : femaleLag) : 0.0;
                            assertEquals(expected, v, TOLERANCE, who + "_" + x + y + " at " + m + "/" + f);
                            if (v != 0.0) nonZero++;
                        }
                    }
                }
                assertEquals(m == Labour.ZERO && f == Labour.ZERO ? 0 : 2, nonZero, m + "/" + f);
            }
        }
        BenefitUnit.LaggedHoursTerm couples = BenefitUnit.LaggedHoursTerm.parse("labHrsWorkWeekL1_Male_11");
        assertThrows(IllegalStateException.class, () -> couples.value(Labour.TEN, null, 1.0, 0.0));
    }

    @Test
    void everyCoefficientInTheUtilityWorkbookIsAVariableWithATerm() throws Exception {
        List<String> names = new ArrayList<>();
        try (Workbook wb = WorkbookFactory.create(new File("input/regression_files/reg_labourSupplyUtility.xlsx"), null, true)) {
            for (Sheet sheet : wb) {
                for (Row row : sheet) {
                    if (row.getCell(0) == null) continue;
                    String name = row.getCell(0).toString();
                    if (name.startsWith("labHrsWorkWeekL1_")) names.add(sheet.getSheetName() + ":" + name);
                }
            }
        }
        assertEquals(6 + 6 + 96, names.size(), names.toString());
        for (String entry : names) {
            String name = entry.substring(entry.indexOf(':') + 1);
            BenefitUnit.Variables.valueOf(name);
            assertNotNull(BenefitUnit.LaggedHoursTerm.parse(name), entry);
        }
    }

    @Test
    void personLagIsRealisedHoursOrZeroWhenUnknown() throws Exception {
        Person person = new Person(1L);
        Field lag = Person.class.getDeclaredField("labHrsWorkWeekL1");
        lag.setAccessible(true);

        lag.set(person, 43);
        assertEquals(43.0, person.getHoursWorkedWeeklyL1(), TOLERANCE);
        lag.set(person, null);
        assertEquals(0.0, person.getHoursWorkedWeeklyL1(), TOLERANCE);
        lag.set(person, -9);
        assertEquals(0.0, person.getHoursWorkedWeeklyL1(), TOLERANCE);
    }
}
