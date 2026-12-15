package simpaths.data;

import java.io.IOException;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.Collections;

import org.apache.commons.math3.random.RandomGenerator;

import microsim.dev.statistics.MeanAndCovarianceMatrix;
import microsim.dev.statistics.regression.LinearFit;
import microsim.dev.statistics.regression.Regressor;
import simpaths.model.Person;

public class LinearFits {
    final LinearFit<Person> regWagesMalesE;

    private static Path regfile(String filename) {
        return Path.of(Parameters.REGRESSION_DIRECTORY, filename);
    }

    private static LinearFit<Person> lfPerson(String filename, String sheet, RandomGenerator rng) throws IOException {
        var cov = MeanAndCovarianceMatrix.fromExcel(regfile(filename), sheet, "REGRESSOR",
                "COEFFICIENT", 1e-5);
        var names = cov.names();
        var coeffs = cov.normalDistribution(rng).sample();

        var regs = new ArrayList<Regressor<Person>>();
        for (var ivar = 0; ivar < names.size(); ivar++) {
            regs.add(new Regressor<>(RegressionVars.person(names.get(ivar)), coeffs[ivar]));
        }

        return new LinearFit<>(Collections.unmodifiableList(regs), 0.0);
    }

    public LinearFits(RandomGenerator rng) throws IOException {
        regWagesMalesE = lfPerson("reg_wages.xlsx", "W1mb", rng);
    }
}
