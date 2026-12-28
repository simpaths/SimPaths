# WELLSIM macro bundles for SimPaths UK

| Directory | Simulation start | Use |
|---|---|---|
| `dsge` | All years | Shared policy matrices, shock parameters, model metadata, steady state and impulse responses. |
| `2023q1` | 2023 | Default bundle lookup and UK reference export |
| `YYYYq1` | 2011–2022 | One bundle per year for retrospective runs. The UK training smoke test uses `2021q1`. |

For a macro-enabled run, set `startYear` to the year in the bundle's
`growth_terminal_state.json`. Set `mm_macroBundleDir` under `model_args` to
select a bundle explicitly. The default location is `MacroModel/2023q1` under the
configured input directory. Java reads the Ramsey files and shock scenario
from the selected directory and the fitted DSGE from its sibling `dsge`.
Keep both directories together when copying a handoff. A self-contained
export with local DSGE files takes precedence over the sibling directory.

A 2011 trend run uses this configuration.

```yaml
startYear: 2011

model_args:
    mm_macroModel: ramsey
    mm_macroBundleDir: input/MacroModel/2011q1
```

Training data support the 2021 start. Other starts require the corresponding
UK research initial population (`population_initial_UK_YYYY.csv`) and UKMOD
donor inputs. For a research run, set `parameter_args.trainingFlag` to
`false` and use a database built with those inputs.

Select `ramsey` for the trend or `ramsey_dsge` for the trend and cycle. The
`dsge` mode is available for cycle diagnostics. The normal UK model starts in
`off` mode. A run with a Ramsey trend uses the start-year real-wage index in
the wage equation and the macro trend supplies subsequent growth. The UK
first-year schedule uses the initial population's wages and hours. The
macro wage reaches labour supply from the second simulated year.

Each earlier bundle re-solves the Ramsey handoff using the existing UK
calibration and the same population alignment workbook as UK SimPaths.
Each handoff records the hashes of the same 15 fitted DSGE files. The
exports trace back to the SimPathsEU WELLSIM checkout at
`304a8aca4040e17483d5d324553d0f7c8b6401e2`.
The earlier bundles' provenance records identify both the date-specific
Ramsey detrending audit and the original data used to estimate the DSGE.

See the [UK rebuild workflow](../input_processing/macromodel/README.md) to
prepare a bundle for another start year or to refresh the underlying data
and re-estimate the DSGE.

## Training smoke test

Run this smoke test in a disposable checkout. The database setup command
replaces that checkout's input database with the training database.
From the disposable checkout's root, build the JAR and run the 2021–2022 test.

```text
mvn package
java -jar multirun.jar -DBSetup -config test_create_database.yml
java -jar multirun.jar -config test_macro_uk.yml
```

The smoke test applies a one-standard-deviation UK rate shock in 2022Q1.
Open `csv/MacroPaths.csv` in the experiment output for the trend, cycle and
realised feedback paths. The training data support testing the integration.

`mvn verify` also runs this scenario after the macro-off comparisons, using
the same training database. It checks the quarterly rate shock, the hourly
wage response and the labour outcomes after population alignment.
