package simpaths.data.startingpop;

import org.junit.jupiter.api.Test;

import java.sql.Connection;
import java.sql.DriverManager;
import java.sql.ResultSet;
import java.sql.Statement;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;

class DataParserSchemaTest {

    @Test
    void suppliedNewPopulationColumnsArePreserved() throws Exception {
        try (Connection connection = DriverManager.getConnection("jdbc:h2:mem:new_population_columns;DB_CLOSE_DELAY=-1", "sa", "");
             Statement statement = connection.createStatement()) {
            statement.execute("CREATE TABLE population (eduHighestParentC3 INT, demEnterPartnerFlag INT, "
                    + "yEmpPersGrossMonthL1 DOUBLE, yCapitalPersMonthL1 DOUBLE, yPensPersGrossMonthL1 DOUBLE)");
            statement.execute("INSERT INTO population VALUES (2, 1, 1.5, 2.5, 3.5)");
            String projection = DataParser.inputColumnProjection(connection, "population",
                    List.of("eduHighestParentC3", "demEnterPartnerFlag", "yEmpPersGrossMonthL1",
                            "yCapitalPersMonthL1", "yPensPersGrossMonthL1"));
            try (ResultSet result = statement.executeQuery("SELECT " + projection + " FROM population")) {
                result.next();
                assertEquals(2, result.getInt("eduHighestParentC3"));
                assertEquals(1, result.getInt("demEnterPartnerFlag"));
                assertEquals(1.5, result.getDouble("yEmpPersGrossMonthL1"));
                assertEquals(2.5, result.getDouble("yCapitalPersMonthL1"));
                assertEquals(3.5, result.getDouble("yPensPersGrossMonthL1"));
            }
        }
    }

    @Test
    void updatedInitialPopulationNamesAreProjectedIntoTheCurrentSchema() throws Exception {
        try (Connection connection = DriverManager.getConnection("jdbc:h2:mem:initial_population_schema;DB_CLOSE_DELAY=-1", "sa", "");
             Statement statement = connection.createStatement()) {
            statement.execute("CREATE TABLE updated_input (idHh INT, labC4 INT, labC5 INT, yBuQuintilesMonthC5 INT, labUnempFlagILO INT)");
            statement.execute("INSERT INTO updated_input VALUES (7, 4, 5, 4, 1)");

            String projection = DataParser.inputColumnProjection(connection, "updated_input",
                    List.of("idHh", "labC4", "labC5", "yBuQuintilesMonthC5", "labUnempFlagILO"));
            statement.execute("CREATE TABLE projected_input AS SELECT " + projection + " FROM updated_input");

            try (ResultSet result = statement.executeQuery("SELECT idHh, labC4, labC5, yBuQuintilesMonthC5 FROM projected_input")) {
                result.next();
                assertEquals(7, result.getInt("idHh"));
                assertEquals(4, result.getInt("labC4"));
                assertEquals(5, result.getInt("labC5"));
                assertEquals(4, result.getInt("yBuQuintilesMonthC5"));
            }
        }
    }

    @Test
    void legacyTrainingNamesRemainUsable() throws Exception {
        try (Connection connection = DriverManager.getConnection("jdbc:h2:mem:legacy_initial_population_schema;DB_CLOSE_DELAY=-1", "sa", "");
             Statement statement = connection.createStatement()) {
            statement.execute("CREATE TABLE legacy_input (labC4 INT, yHhQuintilesMonthC5 INT)");

            String projection = DataParser.inputColumnProjection(connection, "legacy_input",
                    List.of("labC4", "labC5", "yBuQuintilesMonthC5"));
            assertEquals("labC4,labC4 AS labC5,yHhQuintilesMonthC5 AS yBuQuintilesMonthC5", projection);
        }
    }

    @Test
    void newlyAddedOptionalColumnsHaveLegacyNullFallbacks() throws Exception {
        try (Connection connection = DriverManager.getConnection("jdbc:h2:mem:legacy_optional_columns;DB_CLOSE_DELAY=-1", "sa", "");
             Statement statement = connection.createStatement()) {
            statement.execute("CREATE TABLE legacy_input (idHh INT)");

            String projection = DataParser.inputColumnProjection(connection, "legacy_input",
                    List.of("idHh", "yNonBenBuGrossMonth", "eduHighestParentC3", "demParentsKnownFlag",
                            "demEnterPartnerFlag", "yNonBenParentsGrossMonth", "yEmpPersGrossMonthL1",
                            "yCapitalPersMonthL1", "yPensPersGrossMonthL1"));
            statement.execute("CREATE TABLE projected_input AS SELECT " + projection + " FROM legacy_input");

            try (ResultSet result = statement.executeQuery("SELECT * FROM projected_input")) {
                assertEquals(true, result.getMetaData().getColumnCount() == 9);
            }
        }
    }

    @Test
    void benefitUnitRowsAreCanonicalisedBeforePrimaryKeyCreation() throws Exception {
        try (Connection connection = DriverManager.getConnection("jdbc:h2:mem:benefit_unit_dedup;DB_CLOSE_DELAY=-1", "sa", "");
             Statement statement = connection.createStatement()) {
            statement.execute("CREATE TABLE benefit_units ("
                    + "hhid BIGINT, id BIGINT, demRgn INT, yDispMonth DOUBLE, yBuQuintilesMonthC5 INT, "
                    + "yNonBenBuGrossMonth DOUBLE, wealthPrptyFlag INT, wealthTotValue DOUBLE, wealthPensValue DOUBLE, "
                    + "wealthPrptyValue DOUBLE, wealthMortgageDebtValue DOUBLE, wealthUnsecuredDebtLowValue DOUBLE, "
                    + "wealthUnsecuredDebtHighValue DOUBLE)");
            statement.execute("INSERT INTO benefit_units VALUES "
                    + "(10, 23, 9, 2677.0, 5, 2808.9, 1, 100.0, 40.0, 120.0, 20.0, 1.0, 2.0),"
                    + "(10, 23, 9, 2677.0, 5, 0.0, 1, 0.0, 0.0, 120.0, 20.0, 1.0, 2.0)");

            DataParser.normaliseBenefitUnitRows(connection, "benefit_units");

            try (ResultSet result = statement.executeQuery("SELECT COUNT(*) AS n, yNonBenBuGrossMonth AS income, "
                    + "wealthTotValue AS wealth FROM benefit_units")) {
                result.next();
                assertEquals(1, result.getInt("n"));
                assertEquals(2808.9, result.getDouble("income"), 1e-9);
                assertEquals(100.0, result.getDouble("wealth"), 1e-9);
            }
        }
    }
}
