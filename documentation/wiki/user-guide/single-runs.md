# Single Runs

Use `singlerun.jar` to inspect one simulation or test a model change. For an installation check with the bundled UK data, follow [Running Your First Simulation](../getting-started/first-simulation.md).

## Before you start

Run commands from the repository root, where [Environment Setup](../getting-started/environment-setup.md) created `singlerun.jar`. If you already have an input database for the intended population year and policy schedule, [run it directly](#run-without-the-graphical-interface).

## Set up research inputs

Prepare the [UK input files and policy schedule](../getting-started/data/index.md) first. Setup replaces `input/input.mv.db`. Run it when the population, start year, donor files or policy schedule change.

Keep your study's policy schedule in place. Only add `--rewrite-policy-schedule` if you intend to replace it with a schedule generated from the donor filenames.

This example uses a UK research population for 2019. Replace `2019` with the year of your population file.

```bash
java -jar singlerun.jar -Setup -c UK -s 2019 -g false
```

Check for setup errors and confirm that `input/DatabaseCountryYear.xlsx` records the intended year. If setup selects training data, check that the research population CSV is directly under `input/initial_populations/`.

## Run without the graphical interface

Run the model with the existing database and saved start year.

```bash
java -jar singlerun.jar -Run -g false
```

## Run interactively

```bash
java -jar singlerun.jar
```

Choose the [start-up options](gui.md#22-choose-the-start-up-processes) for the inputs you need to load. Adjust model and collector settings before building the simulation in the graphical interface. Changes to population size and other initialisation settings require rebuilding the simulation.

## Command-line options { #choose-the-right-configuration-route }

`-Setup` and `-Run` select separate stages. They cannot be used together. Omit both flags to prepare the database and run the simulation in one step.

<div class="technical-table technical-table--prose" role="region" aria-label="Simulation options and purposes" tabindex="0" markdown="1">

| Option | Purpose |
| --- | --- |
| `-Setup` | Prepare the database and exit. |
| `-Run` | Use the existing database and saved year. |
| `-c <CC>` | Select the country for setup. The current single-run launcher runs the UK model. |
| `-s <year>` | Set the start year during setup. Passing this with `-Run` leaves the saved year unchanged. |
| `-g true` or `-g false` | Enable or disable the graphical interface. |
| `--rewrite-policy-schedule` | Regenerate the [policy schedule](tax-benefit-parameters.md#2-policy-schedule) during setup. |

</div>

Check the options for your build with `java -jar singlerun.jar --help`.

For explicit control of the population size, end year, seed and output settings, use [Multiple Runs](multiple-runs.md) with `maxNumberOfRuns: 1`. The `-config`, `-p` and `-e` options belong to `multirun.jar`.

## Check the result

Check the console for errors and the completion message, then inspect the newest run directory under `output/`. The files depend on the [collector settings](../overview/modules/statistical-display.md). Record the code revision, input and parameter versions, seed, settings and policy schedule with the results.

If a population table is missing, check that setup and simulation use the same country and year. For missing donor files or policy years, check [Tax-Benefit Donors (UK)](../getting-started/data/tax-benefit-donors-uk.md) before rebuilding.
