---
reading_navigation:
  previous:
    title: Getting Started
    url: getting-started/
  next:
    title: Running Your First Simulation
    url: getting-started/first-simulation/
---

<div class="setup-guide" markdown="1">

<header class="setup-guide__intro" markdown="1">

# Environment Setup

The same build works for training and research. If you already have `singlerun.jar`, you can go straight to [your first simulation](first-simulation.md).

</header>

<section class="setup-guide__section" markdown="1">

## Local requirements { #1-local-requirements }

| Component | Version | Sources |
| --- | --- | --- |
| Java Development Kit (JDK) | 25 | [Adoptium](https://adoptium.net/temurin/releases/?version=25) |
| Apache Maven | 3.8 or later | [Apache Maven](https://maven.apache.org/download.cgi) |
| Git | Not pinned | [Git](https://git-scm.com/install/) |

Check the installed versions in a terminal.

```bash
java -version
mvn -version
git --version
```

<aside class="setup-guide__note" aria-label="Java version requirement" markdown="1">

Check that `mvn -version` also reports Java 25. Maven can use a different JDK from the one your terminal finds.

</aside>
</section>

<section class="setup-guide__section" markdown="1">

## Clone the repository { #2-clone-the-repository }

These guides follow the `develop` branch. For a training run, start with a fresh copy so setup leaves any research files untouched.

```bash
git clone --branch develop https://github.com/simpaths/SimPaths.git
cd SimPaths
```

</section>

<section class="setup-guide__section" markdown="1">

## Build the executables { #3-build-the-executables }

Run Maven from the `SimPaths` directory, alongside `pom.xml`.

```bash
mvn clean package
```

Look for `BUILD SUCCESS` and two files in the same directory.

- `singlerun.jar` runs a single simulation, with or without the graphical interface.
- `multirun.jar` runs experiments configured in a YAML file.

</section>

<section class="setup-guide__section" markdown="1">

## Common build problems { #8-common-setup-problems }

- **Maven cannot find a project.** Check that your current directory contains `pom.xml`.
- **Java release 25 is unsupported.** Set `JAVA_HOME` to the JDK 25 installation and check `mvn -version` again.

</section>

<section class="setup-guide__next" id="next-step" markdown="1">

## After the build { #5-understand-first-time-setup }

The repository includes the files for a training run under `input/`. Setup loads them into a local database.
{ #4-check-the-required-input-layout }

- [Run your first simulation](first-simulation.md){ #6-training-data-fallback } with the bundled UK training data.
- [Prepare research inputs](data/index.md){ #7-policy-schedule-file } and check the policy schedule for your study.

</section>
</div>
