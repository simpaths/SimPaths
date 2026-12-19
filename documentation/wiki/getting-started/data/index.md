---
reading_navigation:
  previous:
    title: Getting Started
    url: getting-started/
  next:
    title: Initial Population (UK)
    url: getting-started/data/initial-population-uk/
---

# Input Data

For a UK study, choose the year your simulation will start and the policy systems you want to apply. These choices determine which population and tax–benefit files you need.

## Training and research data

Research requires authorised survey data and compatible UKMOD outputs. Keep restricted records and derived files out of the public repository.

Follow [Environment Setup](../environment-setup.md) if you need to build the model. The [training run](../first-simulation.md) is an optional installation check.

## Prepare the population { #2-obtain-data-for-the-initial-population }

The [initial population](initial-population-uk.md) describes people, benefit units and households at the start of the simulation. The UK scripts combine Understanding Society (UKHLS) with other sources, including the Wealth and Assets Survey. Match the survey releases to the scripts in your version of SimPaths.

## Prepare the tax–benefit donors { #3-obtain-data-for-tax-benefit-donors }

The [tax–benefit donor files](tax-benefit-donors-uk.md) contain UKMOD results that SimPaths uses to estimate taxes and benefits. Use the same donor population for every policy system. Check the [policy schedule](../../user-guide/tax-benefit-parameters.md#2-policy-schedule) to see when each system takes effect.

## Configure the study

Review the [model parameters and alignment targets](../../overview/parameterisation.md) for your study period. Record the code revision, input releases, policy schedule and run settings together.

Once the inputs are ready, [set up a single run](../../user-guide/single-runs.md) or [configure an experiment](../../user-guide/multiple-runs.md) with a chosen population size, start and end years, seed and output settings.

## European models

The European models for Poland, Spain and Italy are run from the SimPathsEU repository, with EU-SILC populations and EUROMOD donors. See [European Models](../../overview/eu-model.md#input-data).
