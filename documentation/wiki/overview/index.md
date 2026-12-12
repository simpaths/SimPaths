---
title: Model overview
hide:
  - footer
---

<div class="model-overview" id="model" markdown>

# Model overview {#model-description}

SimPaths is an open-source framework for modelling individual and household life course events. It projects life histories, tracing changes in people’s careers, family relationships, health and financial circumstances. Researchers can compare tax and benefit policies and test how sensitive the projections are to parameter estimates. The modular design also lets them vary how SimPaths models decisions about work, leisure, consumption and saving.

The framework is coded in Java using the [JAS-mine](../jasmine-reference/index.md) simulation libraries. The [UK model](#model-structure) and its European counterparts share this framework, with country-specific data, estimated relationships and policy systems. Module availability also differs: the mental-health, social-care and separate asset projections described here are UK extensions.

<div class="module-diagram__heading" markdown>
## UK model structure {#model-structure}

<a class="diagram-key__full-size" href="../assets/images/model-structure-uk.svg" target="_blank" rel="noopener">Full diagram ↗</a>
</div>

<figure class="module-diagram">
  <figcaption>Select a module to explore its methods. For the order of calculations, see the <a href="../developer-guide/internals/simpaths-model/">event schedule</a>.</figcaption>
  <div class="module-diagram__map">
    <img src="../assets/images/model-structure-uk.svg" alt="UK model structure. Arrows show how the groups of processes connect across years. The full diagram uses purple dashed outlines for processes under development." width="1400" height="1078" decoding="async">
    <!-- Link coordinates use the original SVG viewBox. Each span also covers its printed label.
         The compact layout folds the same links into three columns. -->
    <svg class="module-diagram__flow" viewBox="-28 -115 365 281" preserveAspectRatio="none" aria-hidden="true">
      <defs><marker id="cycle-tip" markerWidth="6" markerHeight="6" refX="5" refY="3" orient="auto"><path d="M0 0L6 3L0 6Z" fill="currentColor"/></marker></defs>
      <g stroke="currentColor" fill="none" marker-end="url(#cycle-tip)">
        <path d="M91 -82H113"/>
        <path d="M213 -82H235"/>
        <path d="M286 -60V-35"/>
        <path d="M237 -11H215"/>
        <path d="M115 -11H93"/>
        <path d="M42 11V34"/>
        <path d="M91 58H113"/>
        <path d="M213 58H235"/>
        <path d="M286 80V104"/>
        <path d="M237 128H215"/>
        <path d="M115 128H93"/>
        <path d="M-7 128H-22V-82H-9"/>
      </g>
    </svg>
    <div role="group" aria-label="UK model methods">
      <a href="modules/ageing/" aria-label="Demography and ageing" style="--x:204.43; --y:-49.15; --w:49.86; --h:49.86; --mx:42; --my:-82">
        <span style="--dx:-58.43; --dy:-26.85; --tw:33; --th:14">Demography</span>
      </a>
      <a href="modules/education/" aria-label="Education module" style="--x:279.5; --y:9.42; --w:50.6; --h:50.6; --mx:164; --my:-82">
        <span style="--dx:21.5; --dy:-20.42; --tw:25; --th:13">Education</span>
      </a>
      <a href="modules/health/" aria-label="Health module" style="--x:203.56; --y:9.42; --w:49.38; --h:49.38; --mx:286; --my:-82">
        <span style="--dx:-48.56; --dy:-20.42; --tw:21; --th:13">Health</span>
      </a>
      <a href="modules/family-composition/" aria-label="Household composition" style="--x:128.49; --y:9.42; --w:49.38; --h:49.38; --mx:286; --my:-11">
        <span style="--dx:-56.49; --dy:-22.42; --tw:31; --th:18">Household composition</span>
      </a>
      <a href="modules/social-care/" aria-label="Social care module" style="--x:128.49; --y:72.5; --w:51.64; --h:51.64; --mx:164; --my:-11">
        <span style="--dx:-53.49; --dy:-26.5; --tw:27; --th:14">Social care</span>
      </a>
      <a href="modules/investment-income/#retirement" aria-label="Retirement and pension income" style="--x:204.73; --y:72.5; --w:49.38; --h:49.38; --mx:42; --my:-11">
        <span style="--dx:17.27; --dy:-28.5; --tw:29; --th:11">Retirement</span>
      </a>
      <a href="modules/wealth/" aria-label="Wealth module" style="--x:282.2; --y:72.5; --w:64; --h:62; --mx:42; --my:58">
        <span style="--dx:24.8; --dy:-28.5; --tw:23; --th:15">Wealth</span>
      </a>
      <a href="parameterisation/#macroeconomic-assumptions" aria-label="Macroeconomic assumptions" style="--x:282.42; --y:134.92; --w:49.38; --h:49.38; --mx:164; --my:58">
        <span style="--dx:24.58; --dy:-26.92; --tw:23; --th:15">Macro assumptions</span>
      </a>
      <a href="modules/labour-income/" aria-label="Labour supply and wages" style="--x:164.095; --y:134.92; --w:119.97; --h:45.86; --radius:99rem; --mx:286; --my:58">
        <span style="--dx:-89.095; --dy:-26.92; --tw:34; --th:15">Labour supply</span>
      </a>
      <a href="modules/wealth/#inheritance-and-bequests" aria-label="Private transfers and bequests" style="--x:38.99; --y:134.92; --w:49.38; --h:49.38; --mx:286; --my:128">
        <span style="--dx:-63.99; --dy:-25.92; --tw:42; --th:15">Private transfers</span>
      </a>
      <a href="modules/consumption/" aria-label="Income and consumption" style="--x:39; --y:71; --w:52; --h:52; --mx:164; --my:128">
        <span style="--dx:-60; --dy:-22; --tw:35; --th:18">Income and consumption</span>
      </a>
      <a href="modules/health/#other-health-and-wellbeing-measures" aria-label="Well-being and life satisfaction" style="--x:39; --y:9.5; --w:50; --h:50; --mx:42; --my:128">
        <span style="--dx:-59; --dy:-20.5; --tw:32; --th:15">Well-being</span>
      </a>
    </div>
  </div>
</figure>

<section class="diagram-key" aria-label="Diagram notes">
<details class="diagram-key__notes">
<summary>Implementation notes</summary>
<dl>
<dt>Reading the arrows</dt>
<dd>The arrows show conceptual connections. The <a href="../developer-guide/internals/simpaths-model/">annual event schedule</a> gives the order of calculations. Purple dashed outlines mark processes under development.</dd>
<dt>Wealth and transfers</dt>
<dd>The UK development version supports separate housing, financial and private pension projections. The configuration determines which projections run. The model settles bequests after death. Transfers between living people remain a proposed extension.</dd>
<dt>Population, wages and childcare</dt>
<dd>Internal mobility and external migration use population alignment to adjust the population to demographic targets. Wage growth comes from external assumptions. The childcare calculations cover formal childcare use and expenditure.</dd>
<dt>Well-being and pensions</dt>
<dd>The model already represents life satisfaction and public pension income. The dashed outlines refer to additional well-being outcomes and a proposed method of calculating pension entitlements.</dd>
</dl>
</details>
<a href="#simulated-modules">Browse all modules ↓</a>
</section>

## Population and model components {#simulated-modules}

The UK model starts with people and households from [Understanding Society](../getting-started/data/initial-population-uk.md). For taxes and benefits, it groups a single adult or couple with any dependent children into a *benefit unit*. A household can contain several benefit units.

<section class="model-overview__components" aria-label="Model components" markdown>

- [Ageing](modules/ageing.md) Mortality, population alignment and leaving home
- [Education](modules/education.md) Student status and qualifications
- [Family composition](modules/family-composition.md) Partnerships, separation and fertility
- [Health](modules/health.md) Physical health, disability and life satisfaction
- [Mental health](modules/mental-health.md) Psychological distress and economic transitions
- [Social care](modules/social-care.md) Care needs, receipt and informal provision
- [Labour income](modules/labour-income.md) Wages, employment and working hours
- [Investment income](modules/investment-income.md) Retirement, private pensions and capital income
- [Disposable income](modules/disposable-income.md) Taxes, benefits and matching to donor data
- [Consumption](modules/consumption.md) Spending, childcare costs and saving
- [Wealth](modules/wealth.md) Housing, mortgages, pensions, debt and inheritance
- [Statistical display](modules/statistical-display.md) Charts, records and simulation outputs

</section>

## How the simulation operates {#how-the-model-works}

### The annual cycle

The [UK model structure](#model-structure) shows how the modules relate to one another. The [annual event schedule](../developer-guide/internals/simpaths-model.md) determines when each process runs.

In the UK annual schedule, the model stores previous-year states and updates ages, education, homeownership, general health and potential wages. Partnership and fertility processes establish family circumstances before care, labour supply and income are evaluated. Consumption is then projected, followed by financial distress, mental-health and well-being outcomes. Mortality and population alignment occur towards the end of the year.

The initial year uses a reduced schedule because many starting characteristics are supplied by the input data.

### Transitions and individual variation

Many demographic, family and health transitions are projected using equations estimated from survey data. For a discrete outcome, an equation supplies probabilities conditional on individual and family characteristics, and a random draw determines the realised outcome. These characteristics can include previous-year states and outcomes from other modules. Earlier circumstances therefore influence later outcomes, while changes in one part of a person's life can affect others.

### Economic decisions and policy

The labour-supply model represents choices between working-hours alternatives through preferences over disposable income and leisure. Disposable income under each alternative is imputed from precomputed tax–benefit results, using the benefit unit's circumstances: UKMOD supplies these results for the UK model and EUROMOD for the European models. A tax–benefit reform can therefore change both income at given working hours and the incentives to work. The [labour-income](modules/labour-income.md) and [disposable-income](modules/disposable-income.md) pages describe these calculations.

The UK model also provides a forward-looking specification that chooses employment and discretionary consumption jointly, based on expected utility over the remaining lifetime. Explicit non-pension wealth projections are available without forward-looking optimisation: in that configuration, discretionary consumption is projected using an estimated equation. When neither forward-looking optimisation nor non-pension wealth projections are enabled, consumption follows an income-based rule with an assumed saving adjustment for non-retired people.

## Parameters, validation and uncertainty {#defining-and-interpreting-a-projection}

[Model parameterisation](parameterisation.md) describes the data, estimated parameters and external assumptions used to define a projection. Separate sections explain [model validation](../validation/index.md) and [uncertainty analysis](../user-guide/uncertainty-analysis.md).

For the model's design and methodological foundations, see [Bronka et al. (2025), *SimPaths: an open-source microsimulation model for life course analysis*](https://microsimulation.pub/articles/00318).

<div class="model-overview__related" markdown>

[Development roadmap](roadmap.md) · [How to cite](how-to-cite.md)

</div>

</div>
