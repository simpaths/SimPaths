---
reading_navigation:
  previous:
    title: Input Data
    url: getting-started/data/
  next:
    title: Tax-Benefit Donors (UK)
    url: getting-started/data/tax-benefit-donors-uk/
---

# Initial Population (UK)

For a UK research run, compile the population for your chosen start year from licensed survey data. For an installation check, [use the bundled training population](../first-simulation.md).

1. Check which releases the [Stata master script](https://github.com/simpaths/SimPaths/blob/develop/input/input_processing/initial_populations/00_master.do) in your revision supports. Obtain the corresponding Understanding Society (study 6614) and Wealth and Assets Survey (study 7215) files from the [UK Data Service](https://ukdataservice.ac.uk/).
2. In `input/input_processing/initial_populations/00_master.do`, set the local paths and check the years to compile. Keep the shared `00_master_conditions.do` accessible in `input/input_processing/`.
3. Run the master script in Stata. Review the validation and consistency checks and record the survey releases, weighting choices and code revision.
4. Place the generated `population_initial_UK_<year>.csv` files directly in `input/initial_populations/`. Check that the file for your start year is present. Keep local paths and licensed records out of version control.

Prepare the [tax–benefit donors](tax-benefit-donors-uk.md) before building the database so that setup loads both sets of inputs together.
