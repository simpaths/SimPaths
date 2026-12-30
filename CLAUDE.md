# CLAUDE.md

This file provides guidance to Claude Code (claude.ai/code) when working with code in this repository.

## Important: Directory Path Contains Spaces

The project root is `C:\MyFiles\99 DEV ENV\JAS-MINE\SimPaths`. The path contains spaces, so always wrap paths in double quotes in shell/Bash commands, e.g.:

```bash
cd "C:\MyFiles\99 DEV ENV\JAS-MINE\SimPaths"
mvn -f "C:\MyFiles\99 DEV ENV\JAS-MINE\SimPaths\pom.xml" compile
```

## Build & Run Commands

```bash
# Compile only
mvn compile

# Run unit tests (excludes integration tests)
mvn test

# Run a single test class
mvn test -Dtest=MahalanobisDistanceTest

# Run a single test method
mvn test -Dtest=PersonTest#methodName

# Build the JARs, run the integration tests and check their result
# (replaces input/input.mv.db with a training-data database, see "Integration tests")
mvn verify

# Build shaded JARs (produces singlerun.jar and multirun.jar in project root)
mvn package

# Run simulation headless via multirun.jar (uses config/default.yml)
java -jar multirun.jar -config default.yml

# Run database setup only (rebuilds input/input.mv.db)
java -jar multirun.jar -DBSetup -config default.yml

# Run with GUI (single run)
java -jar singlerun.jar

# Single run without GUI: setup only, then run only
java -jar singlerun.jar -Setup -c UK -s 2019 -g false
java -jar singlerun.jar -Run -g false
```

`-config` takes a file name relative to `config/`, so `-config config/default.yml` fails with "Config file ... not found". Run the JARs from the project root.

JDK 25 is required (`maven.compiler.release` in `pom.xml`); check that `mvn -version` reports it too. Dependencies are pulled from Maven Central and JitPack (for JAS-mine, currently 5.2.0).

### Input database and training data

Both setup commands rebuild `input/input.mv.db` from the population CSVs in `input/InitialPopulations/` and the UKMOD output in `input/UKMOD/UKMODoutput/`. Re-run setup after changing either of these, or `input/UKMOD/UKMODpolicySchedule.xlsx`. The research population CSVs and UKMOD `.txt` files are licensed and git-ignored; never commit them.

If `input/InitialPopulations/` has no CSV files, setup switches to the de-identified training data in the `training/` subfolders. Training data only supports `startYear: 2021`; research data supports 2011 onwards, provided the population for that year is in the database.

Every `multirun.jar` run rewrites the tracked file `input/DatabaseCountryYear.xlsx` with its start year, so leave that change out of unrelated commits.

## Architecture Overview

SimPaths is a **dynamic microsimulation model** built on the [JAS-mine](https://github.com/jasmineRepo) simulation framework. It projects individual and household life histories year-by-year across domains: labour market, health, demographics, social care, and taxes/benefits.

### Simulation entity hierarchy

```
Household          — groups BenefitUnits sharing a dwelling (parent–adult-child links)
  └─ BenefitUnit  — the tax/benefit assessment unit (couple or single + dependent children)
       └─ Person  — the individual agent (all life-course state is stored here)
```

All three are JPA `@Entity` classes persisted via Hibernate/H2. Each carries a `PanelEntityKey` (id + simulation_time + simulation_run).

### Simulation lifecycle

`SimPathsModel` (extends `AbstractSimulationManager`) owns the main simulation loop. `SimPathsModel.buildSchedule()` defines the ordered events it fires each year, which update entities via `EventListener.onEvent()`. From the second simulated year, the sequence is:

1. `BenefitUnit.Update`, `Person.SnapshotPartnerEmployment`, then `Person.Update`: last year's values are stored as lags before anyone changes benefit unit.
2. Ageing (at 18 a person gets their own benefit unit), release of matured inheritance trusts, retirement, education, leaving the parental home, home ownership, physical health.
3. Potential earnings, partnership formation and dissolution, union matching, fertility, then home ownership again (it depends on the new demographics).
4. Social care (if enabled), unemployment, `AdvanceMacroModel`, investment and private pension income, then `LabourMarketUpdate` and benefit receipt. Once all households have chosen hours, the model calculates earnings quintiles for pension membership and contributions before final tax-benefit imputation.
5. Pension wealth, consumption, then non-pension wealth, housing and mortgages, unsecured debt and total wealth.
6. `CalculateChangeInEDI`, then `CalculateAtRiskOfPoverty`: current-year income and poverty status.
7. Financial distress, mental health (GHQ-12), SF-12 and life satisfaction.
8. Mortality, population alignment, `CaptureMacroFeedback`, inheritance (`SettleInheritance`), EQ-5D, output variables.

The retirement, in-school, cohabitation and fertility alignment events each run immediately before the process they adjust; employment alignment runs inside `LabourMarketUpdate`.

`SimPathsCollector` collects statistics after the model events. The first simulated year (`startYear`) uses a reduced schedule (`firstYearSched`) that includes both macro events, mortality, population alignment, inheritance, EQ-5D and bookkeeping. The first labour choices take place in the second year.

Both macro events run when a macro model or the path recorder is active. `AdvanceMacroModel` sets the wage adjustment before households choose their hours. The initial labour diagnostics use the hours carried into the year. The DSGE uses the scenario shocks to calculate the cycle independently of those hours. In the start year the input wages and hours apply.

`CaptureMacroFeedback` uses the active population after alignment to update the recorded employment, hours and population measures. From the feedback reference year, Ramsey uses those realised outcomes to revise the path for subsequent years. If `LaborSupplyAggregator.getPersonHours` cannot read a person's hours, it counts zero hours for that person in the aggregate. This fallback leaves the labour record unchanged and produces no separate log entry. `mm_macroLogging` controls the yearly summaries and detailed diagnostics.

`documentation/SimPathsUK_Schedule.xlsx` describes the schedule in detail, but `buildSchedule()` is authoritative.

### Key classes to know

| Class | Role |
|---|---|
| `SimPathsModel` | Orchestrates yearly event schedule; holds all population lists |
| `SimPathsStart` | Entry point for single runs (GUI or headless) |
| `SimPathsMultiRun` | Entry point for multi-run / sensitivity analysis |
| `SimPathsCollector` | Collects and exports output statistics each year |
| `Parameters` | Static store for all model parameters and regression coefficients loaded from Excel |
| `ManagerRegressions` | Routes regression evaluation calls to the correct JAS-mine regression objects |
| `Person` / `BenefitUnit` | Core simulation agents — most behavioural logic lives here |
| `LabourMarket` | Runs the yearly labour supply and income update |
| `WealthModule`, `WealthNonPension`, `WealthHousing`, `WealthFinancial` (`model/benefitunit/`) | Benefit-unit non-pension wealth: housing, mortgages, financial assets, unsecured debt |
| `PrivatePension` (`model/person/`) | Each person's private pension membership, contributions, pot and income |
| `InheritanceModule` | Bequests, trusts for minors and their audit files |
| `UpdateManager` (`model/annotations/`) | Applies the `@Lag` and `@NullInitialised` field annotations at the start of each year |

### Tax-benefit imputation (`model/taxes/`)

Tax and benefit outcomes are not calculated analytically. Instead, the model uses **statistical matching**: simulated households are matched to a pre-built donor database derived from UKMOD output. `TaxDonorDataParser` builds this database; `DonorTaxImputation` performs the matching using a key function. `KeyFunction` is hard-wired to `KeyFunction4`; `KeyFunction1`–`KeyFunction3` are alternatives that no code currently selects. With `donorPoolAveraging` (default `true`), disposable income is averaged over the nearest donors instead of taken from the single closest one.

### Intertemporal optimisation (`model/decisions/`)

An optional backward-induction module solves for optimal lifetime consumption and labour supply. `ManagerSolveGrids` runs the solution over a multi-dimensional state-space grid (age, health, education, pension, region, etc.). `ManagerPopulateGrids` sets up the grid geometry. This is computationally expensive and disabled by default (`enableIntertemporalOptimisations: false`). Enabling it switches `alignEmployment` off and non-pension wealth projection on.

### Wealth, pensions and inheritance

`Parameters.projectNonPensionWealth` and `Parameters.projectPensionWealth` switch the two projections on separately; both default to `true`. Non-pension wealth is held by the benefit unit and private pensions by the person. The coefficients are in `reg_wealth_housing.xlsx`, `reg_wealth_financial.xlsx` and `reg_wealth_pensions.xlsx`.

- **Order within the year.** `UpdateNonPensionWealth` → `AssignMortgageIncomeQuintiles` → `UpdateHousingWealth` → `AssignFinancialWealthRanks` → `UpdateUnsecuredDebt`. The two `Assign*` events rank the whole population, so they must sit between the unit-level updates.
- **Population load.** `WealthModule.initializePopulation` rebuilds the persistent residual states of the housing, mortgage and debt equations. The optional caps on the housing and mortgage residuals are set in `wealth_args`.
- **Inheritance.** A surviving partner keeps the unit's non-pension wealth; the positive net estate passes on when the last responsible adult dies. A private pension pot passes on only if its owner dies before retirement. Heirs are sought in the order partner, children, descendants, parents, then matched adults (`bequestSyntheticRecipientCount`, default 2). Minors' shares are held in trust until `ReleaseMatureTrusts`. Alignment deaths trigger bequests; emigration does not.

### Regression system

All behavioural equations are estimated externally and loaded at startup from the `reg_*.xlsx` files in `input/regression_files/`. `Parameters` loads them via JAS-mine's `ExcelAssistant`/`MultiKeyCoefficientMap`. `RegressionName` (enum) names every equation; `ManagerRegressions` dispatches calls by type (linear, probit, ordered probit, multinomial logit, etc.).

`multirun.jar` resamples the coefficients by default (`Parameters.bootstrapAll = true`). Pass `--bootstrap false`, or set `bootstrapAll: false` under `parameter_args`, for fixed-coefficient runs, for example when comparing output before and after a code change.

The Stata code behind the inputs is in `input/input_processing/`: `initial_populations/` (starting populations), `regression_estimates/` (most `reg_*.xlsx` files) and `labour_supply/` (labour-supply utility). `00_master_conditions.do` holds the shared sample conditions and age limits. `documentation/SimPaths_Stata_Parameters.xlsx` compares the Stata and Java parameters.

### Alignment

Several processes are aligned to external targets. The flags are `SimPathsModel` fields, set through `model_args`:

| Flag | Default | Implementation | Search runs up to |
|---|---|---|---|
| `alignPopulation` | `true` | `SimPathsModel.populationAlignment*` (official projections by gender, region and age) | last projection year |
| `alignCohabitation` | `true` | `PartnershipAlignment` | `PARTNERSHIP_ALIGNMENT_END_YEAR` (2023) |
| `alignFertility` | `false` | `FertilityAlignment` | `FERTILITY_ALIGNMENT_END_YEAR` (2040) |
| `alignInSchool` | `false` | `InSchoolAlignment` | `IN_SCHOOL_ALIGNMENT_END_YEAR` (2023, a constant) |
| `alignRetirement` | `false` | `RetirementAlignment` | `RETIREMENT_ALIGNMENT_END_YEAR` (2023) |
| `alignEmployment` | `false` | `ActivityAlignmentV2`, by benefit-unit subgroup | `Parameters.EMPLOYMENT_ALIGNMENT_END_YEAR` (2023, a constant) |

After their end year, the cohabitation, fertility, in-school and retirement alignments hold the last adjustment. `SocialCareAlignment` exists but the model does not call it. Alignment factors are exported to `AlignmentStatistics.csv` each run.

The target do-files in `input/alignment_files/DoFilesTarget/` (`01` employment, `02` in school, `03` partnered, `05` retirement) compute each target on the initial populations reweighted to the official population in `align_popProjections.xlsx` by gender × region × single year of age. The weighted UKHLS sample has a different age mix (issue #576), while the simulated population follows the official mix. `00_popproj_weights.do` defines `popproj_weight`, which adds `wgt_popproj` = `wgthhcross` × official count / survey weighted count of the person's cell (ages 90+ pooled). Call it on the whole annual file, before restricting to the target population; employment sums it over the benefit unit. The do-files write `alignment_targets_*.xlsx` straight to `input/alignment_files/`. The earlier versions, weighted by `wgthhcross` only, are kept as `*_NotPopProjAgeNormalised.do` and `*_NotPopProjAgeNormalised.xlsx`; the model does not read them.

`04_no_ageing_population_targets.do` is different: it builds `align_popProjections_no_ageing_2026.xlsx`, a counterfactual that freezes the 2026 age mix within each gender and region but keeps projected population totals. Select it with `populationProjectionFilename` under `parameter_args`, as in `config/wealth_inequality_no_ageing_2070.yml`.

Retirement alignment (`alignRetirement`, default `false`) shifts the R1a/R1b probit index in `Person.updateRetirementStatus` so that the share of retired persons among those aged `MIN_AGE_TO_RETIRE` (50) or older meets `input/alignment_files/alignment_targets_retirement.xlsx`. `RetirementAlignment.inTargetPopulation` defines that population for `alignRtrdSimShare` in `AlignmentStatistics.csv`. The alignment itself runs just before the Retirement process, when `labC5` is still null (it is `@NullInitialised`, unlike in SimPathsEU), so like `Person.updateRetirementStatus` it reads the lagged status `labC5L1` (`getLaggedLabourStatusC5()`) and takes everyone aged 50+ as the population. Code that ports alignment logic from SimPathsEU must account for this. `input/alignment_files/DoFilesTarget/05_retirement_targets_initpopdata.do` computes the target from the reweighted initial populations on the persons aged 50+ with a labour status, so its `min_age_to_retire` must equal `MIN_AGE_TO_RETIRE`. The adjustment lives in the `retirement_adjustment` sheet of `alignment_adjustment_series.xlsx` (`TimeSeriesVariable.RetirementAdjustment`) and, like `students_adjustment`, is a direct probit shift that is not appended to the regression coefficients. The search runs up to `RETIREMENT_ALIGNMENT_END_YEAR` (2023, settable through `model_args`) and later years keep its last adjustment, so in a run starting in 2023 the one-year catch-up from the starting population is applied in every later year; leave it off for long projections.

### Configuration

Runs are configured via YAML files in `config/`. `default.yml` documents all available keys with their defaults. CLI flags override YAML values. `SimPathsMultiRun` reads the YAML and sets fields by reflection:

| Section | Target |
|---|---|
| top level, `innovation_args` | `SimPathsMultiRun` |
| `model_args` | `SimPathsModel` |
| `wealth_args` | `WealthModule` |
| `collector_args` | `SimPathsCollector` |
| `parameter_args` | `Parameters` |

An unknown key only prints a stack trace and is ignored, so a mistyped or renamed key silently leaves the default in place. When renaming a configurable field, update every file in `config/`. `SimPathsMultiRun` supports two enum fields under `model_args`. Set `mm_macroModel` to `off`, `ramsey`, `dsge` or `ramsey_dsge`, and `mm_macroLogging` to `off`, `state` or `verbose`. Other enum fields such as `unionMatchingMethod` cannot be set from YAML.

### Output

`SimPathsCollector` writes its files to `output/<run-timestamp>/csv/`. The macro recorder writes to the experiment's `csv` folder, which can have a different timestamp. Key files include
- `WealthIncomeStatistics.csv` — income and wealth (Gini, percentiles, plus income and wealth by age band)
- `DemographicStatistics.csv` — demographics by age band (partnership, dependent children, population counts)
- `HealthStatistics.csv` — population health by age band (self-rated health, disability shares)
- `LabourStatistics.csv` — labour market transitions, participation, full-time/part-time shares by age band
- `AlignmentStatistics.csv` — alignment diagnostics
- `MacroPaths.csv` — quarterly macro paths and labour diagnostics, written by `MacroModelManager` at the end of the experiment when `mm_useMacroPathRecorder: true`. The recorder also works with `mm_macroModel: off`. Its `year` and `quarter` columns identify each observation.
- `WellbeingByGender.csv` — wellbeing and quality of life (GHQ-12, SF-12, life satisfaction, QALYs, WELLBYs), ages 25–64, three rows per year (Total/Male/Female)
- `Person.csv`, `BenefitUnit.csv`, `Household.csv` — microdata, one row per entity per year (large)
- `inheritance_*.csv`, `alignment_wealth_flows.csv` — bequest and alignment wealth ledgers, written by `InheritanceModule` at the end of the run

Off by default: `persistWealthValidationStatistics`, and `persistHealthSpendingStatistics`, which writes `HealthSpendingStatistics.csv` and `HealthSpendingByAge.csv` from 2028 using the cost profile in `input/model_parameters/`. `OutputReadme` writes a description of the files into each run's CSV folder; update it when adding or changing an output.

The four age-band outputs share one population traversal per year via `AgeBandAggregates`; the bands are 18–29, 30–54 and 55–74.

### Integration tests

`RunSimPathsIntegrationTest` runs the full simulation end-to-end using the built JARs and compares CSV output against reference files in `src/test/java/simpaths/integrationtest/expected/`. If a substantive change shifts the output, update the expected files and commit them. `AlignmentStatistics.csv` is only checked for existence. The same test then runs `test_macro_uk.yml` against the training database. It checks the 2022Q1 rate shock, the hourly wage response, full-time earnings and the post-alignment participation rate in the new output folders. See `documentation/wiki/developer-guide/how-to/integration-tests.md` for how to update the expected files.

Run it with `mvn verify`; `mvn test` does not include it, and `mvn failsafe:integration-test` alone does not fail the build when the test fails. The test rebuilds `input/input.mv.db` from the **training** data, so re-run setup afterwards before any research run. `HealthSpendingIntegrationTest` is skipped unless `-Dsimpaths.healthSpending.integration=true` is set.

## Documentation and Workflow

- The website https://simpaths.org/ is built from `documentation/wiki/` (`mkdocs.yml`) and published from `develop`. Edit the source here, in the same change as the code it describes. Preview with `mkdocs build --strict` after installing `documentation/requirements.txt`; `documentation/scripts/preflight-docs.sh` runs the full checks.
- Module descriptions are in `documentation/wiki/overview/modules/`.
- Pull requests normally target `develop`; `main` holds releases. CI builds the JARs and runs the integration test on every pull request to either.
- Before adding or renaming a variable, read `documentation/wiki/developer-guide/how-to/new-variable.md` and follow the naming rules in `documentation/SimPaths_Variable_Codebook.xlsx`. New state must be set on every route that creates a `Person` or `BenefitUnit`: population load, copy constructor, birth and new-unit formation.

## Domain Knowledge

This section records design principles and non-obvious rationale accumulated through development. Update it as new insights emerge.

### Price levels: SimPaths vs. the tax donor database

All SimPaths financial variables are stored in **real 2015 prices** (`BASE_PRICE_YEAR`). The tax donor database, however, is denominated in **nominal prices of the respective policy year**.

Tax donor matching therefore requires a two-step price bridge:
1. Inflate SimPaths income to policy-year prices before matching.
2. Deflate the imputed financial values from the matched donor record back to 2015 prices.

The default uprating series is `TimeSeriesVariable.Inflation`, sourced from the `inflation` worksheet in `input/model_parameters/economic_time_series.xlsx`: ONS CPI (D7BT, annual average) outturns up to 2025, 2026 grown with the OBR March 2022 forecast, then the 1988–2026 average growth rate. The initial populations are deflated with CPIH instead (L522, matrix `inflation` in `initial_populations/00_master.do`); the two differ by up to about 1.5%. With `taxDonorUpratingByWage: true` (under `model_args`, default `false`), the model also scales donor amounts by the ratio of the simulated real earnings index to the historical index for the donor's policy year. This factor enters matching and the direct imputation of low-income amounts. Ramsey uses the start-year index and the current macro wage adjustment. DSGE alone applies the cycle to the external earnings index. With the macro model off, both indices come from the external series.

### Lagged regressors are kept on the person

The equations were estimated with lags defined per person (`xtset idperson swv` in Stata), so a lagged regressor follows the person, not their current benefit unit. Each lag is an `@Lag` field on `Person`, filled by a private `get*ForLag()` getter in `Person.Update`, before ageing or partnership changes move anyone to a new unit. If a person has no history yet (first simulated year, newborns, immigrants), the read-time getter falls back as shown below. The copy constructor copies all of these lags.

| Lag | `Person` field | Captured from the unit's | Under 18 | No personal history |
|---|---|---|---|---|
| Income quintile | `yBuQuintilesMonthC5L1` | `yBuQuintilesMonthC5` | parents' value | unit's lag → Q3 |
| Home ownership | `demPrptyFlagL1` | stored lag `wealthPrptyFlagL1` | parents' value | not owned |
| Number of children | `numberChildrenAllL1`, `numberChildren02L1` | current counts | 0 | unit's lag → 0 |
| Household composition | `demCompHhC4L1` | `demCompHhC4` | `SingleNoChildren` | unit's lag → `SingleNoChildren` |
| At-risk-of-poverty flag | `yPvrtyFlagL1` | `yPvrtyFlag` | parents' value | unit's lag → no transition |
| Equivalised disposable income | `yDispEquivYearL1` | stored lag `yDispEquivYearL1` | parents' value | unit's lag → no change |

- **Capture order.** `BenefitUnit.Update` runs before `Person.Update` and nulls the unit's `@NullInitialised` fields (e.g. `wealthPrptyFlag`, `yDispEquivYear`). For those, copy the unit's stored lag, not its current value. Check this when adding a new lag.
- **Partner employment.** `Person.SnapshotPartnerEmployment` captures the combined employment lag for all people before `Person.Update` resets `labC4`. As in the current-year getter, a missing individual status is classified as not employed.
- **Under 18.** Children and household composition use 0 children and `SingleNoChildren` below `Parameters.AGE_TO_BECOME_RESPONSIBLE`. The other lags use the parents' unit's value.
- **Home ownership.** `demPrptyFlagL1` is a nullable `Boolean`; read it with `Boolean.TRUE.equals(...)`.
- **Poverty and income change.** These regressors compare the person's lag with the current unit's current value (`getYPvrtyFlag()`, `getEquivalisedDisposableIncomeYearly()`).
- **Income-change names.** `RealIncomeChange` is the change in log real equivalised income (`D.log_income`) and `RealIncomeDecreaseFlag` is 1 if that income fell. Workbooks estimated before `variable_update.do` renamed them use `RealIncomeChange` for the flag and `RealIncomeDecrease_D` for the change. `Parameters.translateLegacyRealIncomeNames` renames such sheets on load (recognised by `RealIncomeDecrease_D`), but only in `reg_financial_distress.xlsx`, `reg_health_mental.xlsx` and `reg_health_wellbeing.xlsx`. Re-estimated workbooks in the new notation load unchanged.

Unit tests: `src/test/java/simpaths/model/person/Lagged*Test`.

Whether the education equations (E1a/E1b) should use parental rather than own-unit income is a separate, unresolved specification question (issue #543); it needs consistent re-estimation and Java changes.

### Labour status: `labC4` and `labC5`

`labC5` separates unemployment from inactivity; `labC4` does not. Both are `@NullInitialised` each year, with person-level lags `labC4L1` and `labC5L1`. Set them together, as `Person.setLabourSupplyWeekly` does. Retirement decisions and alignment use `labC5`; the combined own-and-partner status still uses `labC4`.

Retirement is not absorbing in the simulation. A person retired this year (by R1a/R1b) or last year (`labC4L1 = Retired`) can work or become unemployed, but cannot become inactive or a student (`Person.setLabourSupplyWeekly`). If unemployed, they have `labC5 = Unemployed` while `labC4` stays `Retired`, so the two can legitimately differ. A retiree who works and later stops becomes inactive unless R1a/R1b retires them again.

`demPensionerFlag` means "has ever received a private pension", as in `02_create_UKHLS_variables.do` (`ypnoab > 0.01`, carried forward). It does not imply retirement: the initial populations contain retirees without it and pension recipients who work. `Person.updatePensionerFlag` sets it once private pension income is received, and it is never reset. It enters only the labour-supply pensioner terms (`getLabourSupplyPensionerIndicator`).

### Current-year poverty status is classified mid-year

`BenefitUnit.yPvrtyFlag` is 1 when equivalised disposable income is below 60% of the weighted median. The flag used to be set only by the collector, after all of the year's events. So `FinancialDistress` and the mental-health and wellbeing equations (`HM1`/`HM2`, `MCS`/`PCS`, `DLS`) read last year's flag, or no flag for a unit formed that year. Entry into and exit from poverty therefore never switched on.

`SimPathsModel.Processes.CalculateAtRiskOfPoverty` now runs right after `CalculateChangeInEDI` and before `FinancialDistress`. It calls `collector.calculateAtRiskOfPoverty()` and throws if no collector is attached. Any new process that reads the current poverty flag must be scheduled after this event. Unit tests don't run the yearly schedule, so only the integration test checks this ordering.

### Unemployment (J1) and GDP growth

J1's `realGDPGrowthL1` is last year's growth of UK real GDP per head in per cent, `100 × (ln GDPpc(t−1) − ln GDPpc(t−2))`, as in `14_reg_unemployment.do`. Both read the `gdp_pc` sheet of `reg_lifetime_incomes.xlsx` (`TimeSeriesVariable.GDPperCapita`, also used by the lifetime-income regressions), which runs to 2110, so the regressor stays stationary in long projections. The `gdp` sheet of `input/model_parameters/economic_time_series.xlsx` (`TimeSeriesVariable.GDP`, ONS YBEZ index) no longer enters J1; it still uprates capital, pensions and the initial population when the start year is after the latest population.

J1 runs when `Parameters.flagUnemployment` is true (default; settable under `parameter_args`, and set to `responsesToLowWageOffer` when `enableIntertemporalOptimisations` is on). It is the only source of `labUnempFlagILO` after the start year: people drawn as unemployed are not at risk of work and get `labC5 = Unemployed`; people outside the J1 sample (outside the flexible labour-supply ages or in education) have the flag cleared. With the flag off, the initial-population flag persists unchanged.

### Leisure in the labour-supply utility

The estimation do-files define leisure as `24*7 − lhw − aidhrs` (168 hours, no sleep deduction), so `Person.getLeisureHoursPerWeek()` uses `Parameters.LABOUR_SUPPLY_LEISURE_ENDOWMENT_WEEKLY` (168), not `HOURS_IN_WEEK` (126 waking hours, still used to cap informal care *received* in S2d and in the intertemporal module). The singles and adult-children samples set negative leisure to 0 and the couples sample does not; `BenefitUnit.leisureForLabourSupplyUtility` does the same (issue #599).

The `labHrsWorkWeekL1_*` coefficients come from `asclogit ..., casevars(temp_l1_lhw [sp_temp_l1_lhw])` with `temp_l1_lhw = L1.lhw`: one coefficient per non-base alternative on the previous year's continuous weekly hours (`Person.getHoursWorkedWeeklyL1()`), not years worked (`getLiwwh()`). `BenefitUnit.LaggedHoursTerm` parses the names: `_k` for singles (alternative k), `_Male_XY` / `_Female_XY` for couples (male bracket X, female bracket Y, both must match). Brackets index `Labour.values()`; alternative 0 (`00`) is the base.

The `SingleDep` sheet (`4b`, singles with a dependent partner) is estimated on the one partner at risk of work in a couple and applied to such couples, so its single-person terms (`Leisure`, `FixedCost_Disabled`, `HrsBelow36_HealthPhysicalPcs`, ...) read that partner via `BenefitUnit.getSingleUtilityAdultOrNull()`, not only the adult of a single unit.

All income terms of the labour-supply utility (`IncomeDiv100`, `IncomeSqDiv10000`, the leisure × income and income × demographics interactions) use disposable income only (`getDisposableIncomeMonthlyUpratedToBasePriceYear()`), as `hhcon` (summed `ils_dispy`) in the estimation. Childcare and social care costs are not subtracted there; they enter only through the tax-donor match.

The pensioner terms (`FixedCost_Pensioner`, `HrsBelow36_Pensioner`, mapped to `FixedCost_RetirementAge` / `Hrs_below36_RetirementAge` and their `_Male`/`_Female` versions) use `Person.getLabourSupplyPensionerIndicator()`: reached state pension age OR `demPensionerFlag`. This approximates Stata's `temp_pensioner2` (receives any pension).

### Equivalence scale

`BenefitUnit.getEquivalisedWeight()` and `Household.getEquivalisedDisposableIncomeYearly()` must both use the OECD scale: 1.0 for the first adult, 0.5 for each further person aged 14+, 0.3 per child under 14 (issue #541).
