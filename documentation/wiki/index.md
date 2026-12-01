---
hide:
  - toc
---

<section class="simpaths-home-hero" aria-labelledby="home-title">
<div class="simpaths-home-hero__inner">
  <div class="simpaths-home-hero__brand">
--8<-- "documentation/wiki/assets/images/homepage-hero-logo-dark.svg"
    <h1 id="home-title" class="simpaths-home-hero__title">SimPaths</h1>
    <p class="simpaths-home-hero__strap">Life Course Microsimulation</p>
  </div>
</div>
</section>

<section class="simpaths-home-intro-band">
<div class="simpaths-home-intro-band__inner">
  <p class="simpaths-home-intro-band__lede">SimPaths is an open-source framework for modelling individual and household life courses. It projects how people’s careers, family relationships, health and financial circumstances evolve over time and interact with one another. Its modular design supports analysis of alternative assumptions about tax and benefit systems, sensitivity to parameter estimates, and different approaches to projecting labour and leisure, consumption and saving decisions.</p>
  <p class="simpaths-home-intro-band__body">Standardised assumptions and data sources facilitate adaptation across countries. Models based on the framework currently exist for the UK, Greece, Hungary, Italy and Poland, with Germany, Spain and Sweden under development.</p>
  <p class="simpaths-home-intro-band__body">All source code is freely available for download under a European Free/Open Source Software (F/OSS) EUPL-1.2 license, alongside evolving, increasingly detailed documentation.</p>
  <div class="simpaths-home-intro-band__access-row" aria-label="SimPaths source code">
    <a href="https://github.com/simpaths/SimPaths" class="simpaths-home-intro-band__access">UK source code</a>
    <a href="https://github.com/simpaths/SimPathsEU" class="simpaths-home-intro-band__access">EU source code</a>
  </div>
  <h2 id="model-features" class="simpaths-home-features__heading">Model features</h2>
  <div class="simpaths-home-feature-map">
  <div class="sp-feature-exhibit" aria-labelledby="model-features">
    <section class="sp-feature-exhibit__item">
      <h3><button type="button" class="sp-feature-exhibit__trigger" id="feature-domains-trigger" aria-expanded="true" aria-labelledby="feature-domains-label" aria-controls="feature-domains-body feature-domains-visual">
        <span class="sp-feature-exhibit__label" id="feature-domains-label">Connected life domains</span>
        <svg class="sp-feature-exhibit__toggle" viewBox="0 0 16 16" aria-hidden="true"><path d="M2 8H14" fill="none" stroke="currentColor" stroke-width="1.4"/><path d="M8 2V14" fill="none" stroke="currentColor" stroke-width="1.4"/></svg>
      </button></h3>
      <div class="sp-feature-exhibit__body" id="feature-domains-body" role="region" aria-labelledby="feature-domains-trigger">
        <p>SimPaths follows individuals and households through linked changes in education, work, family life, health and finances. Earlier circumstances influence later outcomes, allowing researchers to examine how inequalities develop over the life course and how experiences differ across population groups.</p>
        <a class="sp-feature-exhibit__link" href="overview/#transitions-and-individual-variation">Explore linked life domains</a>
      </div>
      <figure class="sp-feature-exhibit__visual" id="feature-domains-visual">
        <div class="sp-motion-stage">
--8<-- "documentation/wiki/assets/images/model-features/domains.svg"
--8<-- "documentation/wiki/assets/images/model-features/domains-mobile.svg"
        </div>
      </figure>
    </section>
    <section class="sp-feature-exhibit__item">
      <h3><button type="button" class="sp-feature-exhibit__trigger" id="feature-behaviour-trigger" aria-expanded="true" aria-labelledby="feature-behaviour-label" aria-controls="feature-behaviour-body feature-behaviour-visual">
        <span class="sp-feature-exhibit__label" id="feature-behaviour-label">Behavioural responses</span>
        <svg class="sp-feature-exhibit__toggle" viewBox="0 0 16 16" aria-hidden="true"><path d="M2 8H14" fill="none" stroke="currentColor" stroke-width="1.4"/><path d="M8 2V14" fill="none" stroke="currentColor" stroke-width="1.4"/></svg>
      </button></h3>
      <div class="sp-feature-exhibit__body" id="feature-behaviour-body" role="region" aria-labelledby="feature-behaviour-trigger">
        <p>SimPaths models how economic decisions respond to changes in policy and household circumstances. Employment choices reflect preferences over disposable income and leisure, including joint decisions within couples. An optional intertemporal optimisation model jointly determines work and consumption choices over the life course.</p>
        <a class="sp-feature-exhibit__link" href="overview/modules/labour-income/#employment-decisions">Explore behavioural decisions</a>
      </div>
      <figure class="sp-feature-exhibit__visual" id="feature-behaviour-visual">
        <div class="sp-motion-stage">
--8<-- "documentation/wiki/assets/images/model-features/behaviour.svg"
--8<-- "documentation/wiki/assets/images/model-features/behaviour-mobile.svg"
        </div>
      </figure>
    </section>
    <section class="sp-feature-exhibit__item">
      <h3><button type="button" class="sp-feature-exhibit__trigger" id="feature-tax-trigger" aria-expanded="true" aria-labelledby="feature-tax-label" aria-controls="feature-tax-body feature-tax-visual">
        <span class="sp-feature-exhibit__label" id="feature-tax-label">Tax–benefit detail</span>
        <svg class="sp-feature-exhibit__toggle" viewBox="0 0 16 16" aria-hidden="true"><path d="M2 8H14" fill="none" stroke="currentColor" stroke-width="1.4"/><path d="M8 2V14" fill="none" stroke="currentColor" stroke-width="1.4"/></svg>
      </button></h3>
      <div class="sp-feature-exhibit__body" id="feature-tax-body" role="region" aria-labelledby="feature-tax-trigger">
        <p>Detailed tax and benefit rules affect households differently according to their earnings, working hours and family circumstances. SimPaths draws on precomputed UKMOD and EUROMOD results to estimate disposable income, supporting comparisons of who gains or loses from a reform as people’s circumstances change over time.</p>
        <a class="sp-feature-exhibit__link" href="overview/modules/disposable-income/">Explore tax–benefit modelling</a>
      </div>
      <figure class="sp-feature-exhibit__visual" id="feature-tax-visual">
        <div class="sp-motion-stage">
--8<-- "documentation/wiki/assets/images/model-features/tax.svg"
--8<-- "documentation/wiki/assets/images/model-features/tax-mobile.svg"
        </div>
      </figure>
    </section>
    <section class="sp-feature-exhibit__item">
      <h3><button type="button" class="sp-feature-exhibit__trigger" id="feature-assumptions-trigger" aria-expanded="true" aria-labelledby="feature-assumptions-label" aria-controls="feature-assumptions-body feature-assumptions-visual">
        <span class="sp-feature-exhibit__label" id="feature-assumptions-label">Alternative assumptions</span>
        <svg class="sp-feature-exhibit__toggle" viewBox="0 0 16 16" aria-hidden="true"><path d="M2 8H14" fill="none" stroke="currentColor" stroke-width="1.4"/><path d="M8 2V14" fill="none" stroke="currentColor" stroke-width="1.4"/></svg>
      </button></h3>
      <div class="sp-feature-exhibit__body" id="feature-assumptions-body" role="region" aria-labelledby="feature-assumptions-trigger">
        <p>Vary economic and demographic assumptions, compare behavioural specifications, and test sensitivity to estimated parameters.</p>
        <a class="sp-feature-exhibit__link" href="overview/parameterisation/">Explore model assumptions</a>
      </div>
      <figure class="sp-feature-exhibit__visual" id="feature-assumptions-visual">
        <div class="sp-motion-stage">
--8<-- "documentation/wiki/assets/images/model-features/assumptions.svg"
--8<-- "documentation/wiki/assets/images/model-features/assumptions-mobile.svg"
        </div>
        <figcaption>
          <span>Alternative demographic scenarios provide a basis for comparing model outcomes.</span>
          <span>Source: SimPaths Wealth Module, Glasgow 2026, slide 21.</span>
        </figcaption>
      </figure>
    </section>
  </div>
  </div>
</div>
</section>

<section id="use-simpaths" class="simpaths-home-paths" aria-labelledby="use-simpaths-title">
<div class="simpaths-home-paths__inner">
  <div class="simpaths-first-run">
    <div class="simpaths-first-run__summary">
  <header class="simpaths-home-paths__header">
    <h2 id="use-simpaths-title">Use SimPaths</h2>
  </header>
      <p class="simpaths-first-run__intro">Try a first simulation using the training population and tax–benefit data included in the repository. This lets you check the installation before preparing inputs for your own research.</p>
    </div>
      <ol class="simpaths-first-run__steps" aria-label="Steps to a first simulation">
        <li><a href="getting-started/environment-setup/">
          <span class="simpaths-first-run__number" aria-hidden="true">01</span>
          <span><strong>Set up the software</strong><span class="simpaths-first-run__description">Install Java and Maven, then build SimPaths.</span></span>
          <span class="simpaths-first-run__arrow" aria-hidden="true">→</span>
        </a></li>
        <li><a href="getting-started/data/">
          <span class="simpaths-first-run__number" aria-hidden="true">02</span>
          <span><strong>Check the input data</strong><span class="simpaths-first-run__description">Locate the training population, tax–benefit donors and parameter files.</span></span>
          <span class="simpaths-first-run__arrow" aria-hidden="true">→</span>
        </a></li>
        <li><a href="getting-started/first-simulation/">
          <span class="simpaths-first-run__number" aria-hidden="true">03</span>
          <span><strong>Run your first simulation</strong><span class="simpaths-first-run__description">Prepare the database, launch the model and check the run.</span></span>
          <span class="simpaths-first-run__arrow" aria-hidden="true">→</span>
        </a></li>
      </ol>
      <footer class="simpaths-first-run__footer">
        <p class="simpaths-first-run__note">Training data are for learning and testing, not substantive analysis.</p>
        <a class="simpaths-home-paths__browse" href="documentation/">Browse the full documentation <span aria-hidden="true">→</span></a>
      </footer>
  </div>
</div>
</section>

<section id="selected-research" class="simpaths-home-research-band">
<div class="research-section">
<div class="research-header">
  <h2 class="section-heading">Selected Research</h2>
  <a href="research/" class="archive-link">All research <span aria-hidden="true">→</span></a>
</div>

<div class="research-list">

<a href="https://www.sciencedirect.com/science/article/pii/S0167268125000319" class="research-entry research-entry--lead">
  <div class="research-entry__meta">
    <span class="research-label">Life course · <time datetime="2025">2025</time></span>
  </div>
  <h3 class="research-title">Attenuation and reinforcement mechanisms over the life course</h3>
  <p class="research-summary">Separates the direct effects of partnership breakdown and health shocks<br class="research-summary__break"> from feedback through work, family and health over time.</p>
  <p class="research-journal">Journal of Economic Behavior &amp; Organization</p>
  <p class="research-authors">Richiardi M, Bronka P, van de Ven J</p>
  <span class="research-read">Read paper <span aria-hidden="true">↗</span></span>
</a>

<a href="https://doi.org/10.1093/eurpub/ckaf161.076" class="research-entry">
  <div class="research-entry__meta">
    <span class="research-label">Mental health · <time datetime="2025">2025</time></span>
  </div>
  <h3 class="research-title">Tax reforms vs benefit enhancement to address mental health inequalities: a microsimulation study</h3>
  <p class="research-journal">European Journal of Public Health</p>
  <p class="research-authors">Igelstrom E, Kopasker D, Richiardi MG, Katikireddi SV</p>
  <span class="research-read">Read conference abstract <span aria-hidden="true">↗</span></span>
</a>

<a href="https://journals.plos.org/plosmedicine/article?id=10.1371/journal.pmed.1004358" class="research-entry">
  <div class="research-entry__meta">
    <span class="research-label">Health policy · <time datetime="2024">2024</time></span>
  </div>
  <h3 class="research-title">Short-term impacts of Universal Basic Income on population mental health inequalities in the UK</h3>
  <p class="research-journal">PLOS Medicine</p>
  <p class="research-authors">Thomson RM, Kopasker D, Bronka P, et al.</p>
  <span class="research-read">Read paper <span aria-hidden="true">↗</span></span>
</a>

</div>
</div>
</section>
