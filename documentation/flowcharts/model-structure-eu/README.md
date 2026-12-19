# EU model-structure diagram

`render-eu-diagram.cjs` draws `../../wiki/assets/images/model-structure-eu.svg`, the diagram on the website's European Models page (`overview/eu-model.md`). It reuses the UK diagram's geometry, so the two diagrams share their layout, styling and arrow directions.

Regenerate the SVG from this directory:

```sh
node render-eu-diagram.cjs ../model-structure-life/geometry-main-20261023.json ../../wiki/assets/images/model-structure-eu.svg
```

## Differences from the UK diagram

- The social care, wealth, private monetary transfers and well-being modules are left out. Connectors that passed through them join the neighbouring modules, in the same direction as in the UK diagram.
- Mental health, childcare costs, past income trajectories, pension rules and short-term fluctuations are left out of the remaining modules.
- Physical health is labelled self-rated health, and home ownership is added to household composition. The UK model simulates home ownership inside its wealth module.
- The page lists the UK processes that the European models do not simulate, rather than the diagram.

Checked on 19 December 2026 against SimPathsEU `develop` (`2f6b6c3`), the `IT-initial-version` branch (`a47bcbb`) and SimPaths `develop` (`14a100b`).
