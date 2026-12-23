---
reading_navigation:
  previous:
    title: Initial Population (UK)
    url: getting-started/data/initial-population-uk/
  next:
    title: Single Runs
    url: user-guide/single-runs/
---

# Tax-Benefit Donors (UK)

SimPaths uses precomputed UKMOD results to assign taxes and benefits to simulated benefit units. UKMOD runs on Windows. Once prepared, the files can be used on any platform supported by SimPaths.

1. Obtain an authorised version of [UKMOD](https://www.microsimulation.ac.uk/ukmod/access/) and the corresponding input data. For regional analysis, use the pooled three-year Family Resources Survey datasets described by the UKMOD provider.
2. Run each required policy system on the same donor population, including the base price year required by your code and parameters. Export the variables required by SimPaths and check that the files have consistent row counts.
3. Place the policy output files (`.txt`) directly in `input/UKMOD/UKMODoutput/`. Keep licensed files out of the public repository.
4. Check the filenames and effective years in the [policy schedule](../../user-guide/tax-benefit-parameters.md#2-policy-schedule) at `input/UKMOD/UKMODpolicySchedule.xlsx`. Save a copy of any custom schedule before regenerating it.

Once the [population](initial-population-uk.md) and donor files are in place, review the [study settings](index.md#configure-the-study). Build the database once for [a single run](../../user-guide/single-runs.md) or [a batch of runs](../../user-guide/multiple-runs.md).
