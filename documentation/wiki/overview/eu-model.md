---
title: European Models
---

# European Models

SimPaths EU applies the SimPaths framework to Poland, Spain and Italy. It is developed in the [SimPathsEU repository](https://github.com/simpaths/SimPathsEU/tree/develop), where the Italian model is on the [`IT-initial-version`](https://github.com/simpaths/SimPathsEU/tree/IT-initial-version) branch until it is merged into `develop`. Models for Sweden and Germany will be added.

## Survey and tax–benefit data {#input-data}

<div class="technical-table" role="region" aria-labelledby="input-data" tabindex="0" markdown="1">

| | UK | EU |
| --- | --- | --- |
| Survey data | Understanding Society, with the Wealth and Assets Survey for wealth | EU-SILC longitudinal panel for 2005–2023, harmonised with the [GESIS compilation programs](https://www.gesis.org/en/missy/materials/EU-SILC/tools/datahandling) |
| Tax–benefit data | UKMOD results, based on the Family Resources Survey | EUROMOD results for each country, for the policy systems of 2011–2024 |

</div>

The surveys measure some states differently, which explains several of the differences in [assumptions and parameterisation](#assumptions-and-parameterisation).

## Model structure {#model-structure}

<figure markdown="span">
  ![SimPaths EU model structure, in the layout of the UK diagram. From the start, the cycle runs through the demographic, education, health, household composition and retirement modules, then the macro module, labour supply and income and consumption, and back to the demographic module in the next year.](../assets/images/model-structure-eu.svg){ width="1400" height="1078" loading="lazy" }
  <figcaption>Conceptual annual cycle; the arrows do not give the order of calculations. <a href="../../assets/images/model-structure-eu.svg" target="_blank" rel="noopener">Full diagram ↗</a></figcaption>
</figure>

The diagram follows the [UK model structure](index.md#model-structure) without the modules that only the UK model simulates. The table lists which modules the European models share with the UK model; the module names link to the UK descriptions.

<div class="technical-table" role="region" aria-labelledby="model-structure" tabindex="0" markdown="1">

| Module | European models | Differences from the UK model |
| --- | --- | --- |
| [Demographic](modules/ageing.md) | Shared | |
| [Education](modules/education.md) | Shared | |
| [Household composition](modules/family-composition.md) | Shared | Also includes home ownership, projected with a probit equation |
| [Retirement](modules/investment-income.md#retirement) | Shared | Defined differently: see [Retirement and disability](#retirement-and-disability) |
| [Macro](parameterisation.md#macroeconomic-assumptions) | Shared | |
| [Health](modules/health.md) | Partly shared | No mental health (GHQ-12), SF-12 scores or EQ-5D. Adds optional disability alignment |
| [Labour supply](modules/labour-income.md) | Partly shared | Unemployment is not separated from inactivity, and there is no forward-looking specification. Working-hours choices differ: see [Labour supply](#labour-supply) |
| [Income and consumption](modules/consumption.md) | Partly shared | No childcare costs. Consumption follows an income-based rule: see [Tax–benefit matching and consumption](#tax-benefit-matching-and-consumption) |
| [Social care](modules/social-care.md) | Not simulated | |
| [Wealth](modules/wealth.md) | Not simulated | Private pension income is set to zero |
| [Private monetary transfers](modules/wealth.md#inheritance-and-bequests) | Not simulated | |
| [Well-being](modules/health.md#other-health-and-wellbeing-measures) | Not simulated | |

</div>

The processes the two models share run in the same order within the year.

## Assumptions and parameterisation {#assumptions-and-parameterisation}

The sections below describe differences in model assumptions and parameterisation within shared processes, rather than in model structure. Each country's equations are also estimated on its own EU-SILC data.

### Retirement and disability {#retirement-and-disability}

The two surveys define retirement and disability differently. In the European models, both also take people out of work, and retirement is permanent.

<div class="technical-table" role="region" aria-labelledby="retirement-and-disability" tabindex="0" markdown="1">

| | UK | EU |
| --- | --- | --- |
| Retired, in the data | Current activity is retired (`jbstat` = 4) | Self-defined status is retired (`PL030` = 5, `PL031` = 7 or `PL032` = 3), and everyone aged 75 or over |
| After retirement | Can return to work or become unemployed | Remains retired |
| Disabled, in the data | Current activity is long-term sick or disabled (`jbstat` = 8), or receives a disability benefit | Self-defined status is permanently disabled or unable to work (`PL030` = 6, `PL031` = 8 or `PL032` = 4) |
| Retired and disabled | Possible | Not possible: disability ends at retirement |
| Work | Retired and disabled people choose their working hours | Retired and disabled people do not work |

</div>

Because the UK definition counts disability-benefit recipients, it can include people in work. Disability rates are therefore not directly comparable between the two models.

### State pension age {#state-pension-age}

- **UK:** the same for men and women, rising from 65 to 66 in 2019, 67 in 2027 and 68 in 2045.
- **Poland:** 65 for men and 60 for women, except 66 and 61 in 2016–2017.
- **Spain:** 65 for men and women, 66 from 2021 and 67 from 2027.
- **Italy:** 65 for men and 60 for women until 2011, rising to 67 for both from 2019.

The UK rule is coded in `Parameters.getStatePensionAge`; the European models read each year's ages from `state_pension_age.xlsx`.

### Labour supply {#labour-supply}

The European models offer fewer working-hours alternatives, with bands that differ by country and, in Spain and Italy, by gender. Only people aged 16–75 who are not students, retired or disabled choose their hours; in the UK model, everyone aged 16 or over except students does.

<div class="technical-table" role="region" aria-labelledby="labour-supply" tabindex="0" markdown="1">

| Model | Weekly-hours alternatives |
| --- | --- |
| UK | 0, 6–15, 16–25, 26–35, 36–40, 41–49 and 50 or more |
| Poland | 0, 6–39, 40 and 41–80 |
| Spain | Women: 0, 6–25, 26–34, 35–39, 40 and 41–84. Men: 0, 6–34, 35–39, 40, 41–55 and 56–84 |
| Italy | Women: 0, 6–29, 30–35, 36–39 and 40–60. Men: 0, 6–35, 36–39, 40–49 and 50–60 |

</div>

### Tax–benefit matching and consumption {#tax-benefit-matching-and-consumption}

- **Donor matching:** each country's EUROMOD results are matched without using disability, and each benefit unit takes its nearest donor. The UK model also matches on disability and care provision, and averages over the nearest donors.
- **Consumption:** follows an income-based rule, with an assumed saving rate for benefit units whose reference person is not retired. By default, the UK model projects consumption with an estimated equation as part of its wealth projections, and it can also use forward-looking optimisation.

## Running the European models {#running}

Select the country with `-c` (for example `-c PL`); the SimPathsEU README lists the options. Training data are included for Poland and Spain, with 2019 as the start year. For research runs, put each country's starting populations in `input/<country>/InitialPopulations/` and its EUROMOD output in `input/<country>/EUROMODoutput/`. The scripts that build the populations from EU-SILC are in `input_processing/data_construction/`.
