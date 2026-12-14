---
reading_navigation:
  previous:
    title: Environment Setup
    url: getting-started/environment-setup/
  next:
    title: User Guide
    url: user-guide/
---

<div class="setup-guide" markdown="1">

<header class="setup-guide__intro" markdown="1">

# Running Your First Simulation

Check your installation by running the UK model with the bundled 2021 training population. For analysis, [prepare research inputs](data/index.md) before running the model.

</header>

<section class="setup-guide__section" markdown="1">

## Before you run

Open a terminal in the `SimPaths` directory containing `singlerun.jar`. If the file is missing, follow [Environment Setup](environment-setup.md){ #1-build-the-project } first.

You can also [run the model from the graphical interface](../user-guide/gui.md#2-first-gui-run-with-bundled-training-data) without using the commands below.
{ #if-you-want-to-use-the-gui }

</section>

<section class="setup-guide__section" id="recommended-first-run-headless-and-explicit" markdown="1">

## Prepare the training database { #2-run-setup-only }

Use a fresh copy of the repository and leave the training files in place. Training setup replaces the local input database and copies the training policy schedule into `input/UKMOD/`.

```bash
java -jar singlerun.jar -Setup -c UK -s 2021 -g false
```

<aside class="setup-guide__note" aria-label="Setup check" markdown="1">

Wait for `Setup complete, exiting.` Check for errors and confirm that `input/input.mv.db` exists before continuing.

</aside>

</section>

<section class="setup-guide__section" markdown="1">

## Run the simulation { #3-run-the-simulation-only }

Run the model from the same directory. It reads the start year saved during setup.

```bash
java -jar singlerun.jar -Run -g false
```

<aside class="setup-guide__note" aria-label="Run progress" markdown="1">

The first year can take a while to load. Look for `Starting year 2021` and then `Finished year 2021`. Leave the terminal open until the run finishes.

</aside>

</section>

<section class="setup-guide__section" markdown="1">

## What success looks like

Look for `Finished simulating population` in the terminal. Open `csv/DemographicStatistics.csv` in the newest folder under `output/`. With the current defaults, the `time` column contains six years, from `2021.0` through `2026.0`.

</section>

<section class="setup-guide__section" markdown="1">

## Common first-run problems

<div class="technical-table technical-table--prose" role="region" aria-label="First-run problems and checks" tabindex="0" markdown="1">

| Problem | What to check |
| --- | --- |
| Unable to access `singlerun.jar` | Run the command in the directory where [Maven built the executables](environment-setup.md#3-build-the-executables). |
| Population or donor files missing | Check <code>input/<wbr>initial_populations/<wbr>training/</code> and <code>input/<wbr>UKMOD/<wbr>UKMODoutput/<wbr>training/</code>. A CSV directly in <code>input/<wbr>initial_populations/</code> switches setup to research data. |
| Policy schedule missing | Check that <code>input/<wbr>UKMOD/<wbr>UKMODpolicySchedule.xlsx</code> is present. |
| Unexpected start year | Check <code>input/<wbr>DatabaseCountryYear.xlsx</code>. Changing the year requires a new setup. |

</div>

</section>

<section class="setup-guide__next" markdown="1">

## Where to go next

[Single Runs](../user-guide/single-runs.md#choose-the-right-configuration-route){ #what-the-main-flags-do } explains the command-line options. To configure an experiment, see [Multiple Runs](../user-guide/multiple-runs.md).

</section>
</div>
