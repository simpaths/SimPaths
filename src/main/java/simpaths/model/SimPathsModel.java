// define package
package simpaths.model;

// import Java packages

import jakarta.persistence.EntityManager;
import jakarta.persistence.EntityManagerFactory;
import jakarta.persistence.EntityTransaction;
import jakarta.persistence.Persistence;
import jakarta.persistence.Transient;
import microsim.alignment.outcome.AlignmentOutcomeClosure;
import microsim.alignment.outcome.ResamplingAlignment;
import microsim.annotation.GUIparameter;
import microsim.data.MultiKeyCoefficientMap;
import microsim.data.db.DatabaseUtils;
import microsim.engine.AbstractSimulationManager;
import microsim.engine.SimulationEngine;
import microsim.event.*;
import microsim.event.EventListener;
import microsim.matching.IterativeSimpleMatching;
import microsim.matching.MatchingClosure;
import microsim.matching.MatchingScoreClosure;
import org.apache.commons.collections4.keyvalue.MultiKey;
import org.apache.commons.collections4.map.LinkedMap;
import org.apache.commons.collections4.map.MultiKeyMap;
import org.apache.commons.lang3.ArrayUtils;
import org.apache.commons.lang3.time.StopWatch;
import org.apache.commons.lang3.tuple.Triple;
import org.apache.commons.math3.util.Pair;
import org.apache.logging.log4j.LogManager;
import org.apache.logging.log4j.Logger;
import org.jetbrains.annotations.NotNull;
import simpaths.data.*;
import simpaths.data.startingpop.Processed;
import simpaths.experiment.SimPathsCollector;
import simpaths.model.benefitunit.WealthModule;
import simpaths.model.decisions.DecisionParams;
import simpaths.model.decisions.ManagerPopulateGrids;
import simpaths.model.enums.*;
import simpaths.model.macro.MacroModelManager;
import simpaths.model.lifetime_incomes.ManagerLifetimeIncomes;
import simpaths.model.lifetime_incomes.TemplateIndividual;
import simpaths.model.taxes.*;
import simpaths.model.taxes.database.DatabaseExtension;
import simpaths.model.taxes.database.TaxDonorDataParser;

import java.io.*;
import java.nio.file.Path;
import java.sql.*;
import java.time.Duration;
import java.time.Instant;
import java.util.*;
import java.util.random.RandomGenerator;


/**
 *
 * CLASS TO MANAGE SIMULATION PROJECTIONS
 *
 */
public class SimPathsModel extends AbstractSimulationManager implements EventListener {

    public static String getPersistDatabasePath() {
        return PersistDatabasePath;
    }

    public static void setPersistDatabasePath(String persistDatabasePath) {
        PersistDatabasePath = persistDatabasePath;
    }

    public static void setPersistPopulation(boolean persistPopulation) {
        PersistPopulation = persistPopulation;
    }


    public boolean isFirstRun() {
        return isFirstRun;
    }

    public void setFirstRun(boolean firstRun) {
        isFirstRun = firstRun;
    }

    private boolean isFirstRun = true;		// set default to true - this is required to support single run simulations

    // default simulation parameters
    private static Logger log = LogManager.getLogger(SimPathsModel.class);

    private Country country; // = Country.UK;

    private boolean flagUpdateCountry = false;  // set to true if switch between countries

    @GUIparameter(section = "Model Parameters", name = "Pop Size", description = "Simulated population size (base year)")
    private Integer popSize = 50000;

    @GUIparameter(section = "Model Parameters", name = "Start Year", description = "Simulation first year")
    private Integer startYear = 2011;

    @GUIparameter(section = "Model Parameters", name = "End Year", description = "Simulation ends at year")
    private Integer endYear = 2026;

    private Integer maxAge = 130;

    private boolean fixTimeTrend = true;

    private Integer timeTrendStopsIn = 2023;

    private Integer timeTrendStopsInMonetaryProcesses = timeTrendStopsIn; // For monetary processes, time trend always continues to 2017 (last observed year in the estimation sample) and then values are grown at the growth rate read from Excel

//	private Integer ageNonWorkPeopleRetire = 65;	//The problem is that it is difficult to find donor benefitUnits for non-zero labour supply for older people who are in the Nonwork category but not Retired.  They should, in theory, still enter the Labour Market Module, but if we cannot find donor benefitUnits, how should we proceed?  We avoid this problem by defining that people over the age specified here are retired off if they have activity_status equal to Nonwork.

//	private Integer minRetireAgeMales = 45;
//
//	private Integer maxRetireAgeMales = 75;
//
//	private Integer minRetireAgeFemales = 45;
//
//	private Integer maxRetireAgeFemales = 75;

    private Boolean fixRandomSeed = true;

    @GUIparameter(section = "Model Parameters", name = "Random Seed", description = "Seed used for reproducible simulation draws")
    private Long randomSeedIfFixed = 606L;

    //The data comes from here: https://data.oecd.org/hha/household-savings.htm
    private Double savingRate = 0.056;

    private double interestRateInnov = 0.0;			// used to explore behavioural sensitivity to assumed interest rates (intertemporal elasticity of substitution)

    private double disposableIncomeFromLabourInnov = 0.0;		// used to explore behavioural sensitivity to disposable income (Marshallian labour supply elasticity)

//	private boolean refreshInputDatabase = false;		//Tables can be constructed in GUI dialog in launch, before JAS-mine GUI appears.  However, if skipping that, and manually altering the UKMODpolicySchedule.xlsx file, this will need to be set to true to build new input database before simulation is run (though the new input database will only be viewable in the output/input/input.h2.db file).

    private boolean initialisePotentialEarningsFromDatabase = true;

    private boolean useWeights = false;

    private boolean ignoreTargetsAtPopulationLoad = false;
    private final WealthModule wealthModule = new WealthModule();

//	private boolean useSBAMMatching = false;
    private UnionMatchingMethod unionMatchingMethod = UnionMatchingMethod.ParametricNoRegion;

    private boolean projectMortality = true;

    @GUIparameter(section = "Alignments", name = "Align Population", description = "Align the population to official projections")
    private boolean alignPopulation = true; //TODO: routine fails to replicate results for minor variations between simulations

    @GUIparameter(section = "Alignments", name = "Alignment Ends In", description = "Last year in which population alignment runs")
    // The current population projection workbook runs through 2120.  Keep the
    // GUI default as a practical, user-visible year rather than a sentinel.
    private Integer POPULATION_ALIGNMENT_END_YEAR = 2120;

    private final InheritanceModule inheritanceModule = new InheritanceModule();
    private int bequestSyntheticRecipientCount = 2;
    private Path inheritanceOutputDirectory;
    private final Map<Long, List<Person>> inheritanceClonesBySourceId = new HashMap<>();
    private final List<PendingParentLink> pendingInheritanceParentLinks = new ArrayList<>();
    private long validImmigrantParentReferences = 0;
    private long unresolvedImmigrantParentReferences = 0;

    private record PendingParentLink(Person child, long sourceChildId, Long sourceMotherId,
                                     Long sourceFatherId, SampleEntry entry) { }

    @GUIparameter(section = "Alignments", name = "Align Fertility", description = "Align fertility to projected fertility rates")
    private boolean alignFertility = false;

    @GUIparameter(section = "Alignments", name = "Alignment Ends In", description = "Last year in which fertility alignment runs")
    private Integer FERTILITY_ALIGNMENT_END_YEAR = 2040;
    private Double lastFertilityAdjustment = null;

    @GUIparameter(section = "Alignments", name = "Align In School", description = "Align the share of students aged 16–29")
    private boolean alignInSchool = false; //Set to true to align share of students among 16-29 age group

    @GUIparameter(section = "Alignments", name = "Alignment Ends In", description = "Last year in which in-school alignment runs")
    private Integer IN_SCHOOL_ALIGNMENT_END_YEAR = 2023;
    private Double lastInSchoolAdjustment = null;

    @GUIparameter(section = "Alignments", name = "Align Cohabitation", description = "Align the share of cohabiting individuals")
    private boolean alignCohabitation = true; //Set to true to align share of couples (cohabiting individuals)

    @GUIparameter(section = "Alignments", name = "Alignment Ends In", description = "Last year in which cohabitation alignment runs")
    private Integer PARTNERSHIP_ALIGNMENT_END_YEAR = 2023;
    private Double lastPartnershipAdjustment = null;

    // Set to true to align the share of retired persons among those aged Parameters.MIN_AGE_TO_RETIRE or older.
    // The search runs up to RETIREMENT_ALIGNMENT_END_YEAR and later years keep the adjustment of its last search: in a
    // run starting in that year, this is the one-year catch-up from the starting population to that year's target.
    @GUIparameter(section = "Alignments", name = "Align Retirement", description = "Align the share of retired people aged 50 and over")
    private boolean alignRetirement = false;

    @GUIparameter(section = "Alignments", name = "Alignment Ends In", description = "Last year in which retirement alignment runs")
    private Integer RETIREMENT_ALIGNMENT_END_YEAR = 2023;
    private Double lastRetirementAdjustment = null;

    @GUIparameter(section = "Alignments", name = "Align Employment", description = "Align employment shares by benefit-unit type")
    private boolean alignEmployment = false; //Set to true to align employment share

    @GUIparameter(section = "Alignments", name = "Alignment Ends In", description = "Last year in which employment alignment runs")
    private Integer EMPLOYMENT_ALIGNMENT_END_YEAR = Parameters.EMPLOYMENT_ALIGNMENT_END_YEAR;

    // Macro-parameter values for the selected start year.  These defaults are
    // Refreshed from economic_time_series.xlsx in the constructors and when
    // Start Year changes through the GUI.
    @GUIparameter(section = "Macro Parameters", name = "GDP", description = "GDP index at the simulation start year")
    private Double gdp = 100.0;

    @GUIparameter(section = "Macro Parameters", name = "Inflation", description = "Inflation index at the simulation start year")
    private Double inflation = 107.8;

    @GUIparameter(section = "Macro Parameters", name = "Wage Growth", description = "Wage-growth index at the simulation start year")
    private Double wageGrowth = 160.03142759740257;

    @GUIparameter(section = "Macro Parameters", name = "Saving Returns", description = "Real saving return at the simulation start year")
    private Double savingReturns = 0.00637147302054708;

    @GUIparameter(section = "Macro Parameters", name = "Debt Cost Low", description = "Low-cost debt rate at the simulation start year")
    private Double debtCostLow = 0.018231447124304356;

    @GUIparameter(section = "Macro Parameters", name = "Debt Cost High", description = "High-cost debt rate at the simulation start year")
    private Double debtCostHigh = 0.17796558441558474;

    @GUIparameter(section = "Macro Parameters", name = "Carer Hourly Wage", description = "Carer hourly wage at the simulation start year")
    private Double carerHourlyWage = 9.61038961038961;

    @GUIparameter(section = "Macro Parameters", name = "Pension Returns", description = "Real pension return at the simulation start year")
    private Double pensionReturns = 0.22949545454545453;

    @GUIparameter(section = "Macro Parameters", name = "Housing Returns", description = "Real housing return at the simulation start year")
    private Double housingReturns = -0.007899721706864371;

    @GUIparameter(section = "Macro Parameters", name = "Mortgage Rates", description = "Real mortgage rate at the simulation start year")
    private Double mortgageRates = 0.00634471243042678;

    public boolean addRegressionStochasticComponent = true; //If set to true, and regression contains ResStanDev variable, will evaluate the regression score including stochastic part, and omits the stochastic component otherwise.

    public boolean fixRegressionStochasticComponent = false; // If true, only draw stochastic component once and use the same value throughout the simulation. Currently applies to wage equations.

    public boolean commentsOn = true;

    public boolean debugCommentsOn = true;

    public boolean donorFinderCommentsOn = true;

    public boolean labourMarketCovid19On = false; // Set to true to use reduced-form labour market module for years affected by Covid-19 (2020, 2021)

    public boolean projectFormalChildcare = true;

    public boolean donorPoolAveraging = true;

    public boolean taxDonorUpratingByWage = false;

    private int ordering = Parameters.MODEL_ORDERING;    //Used in Scheduling of model events.  Schedule model events at the same time as the collector and observer events, but a lower order, so will be fired before the collector and observer have updated.

    private Set<Person> persons;
    private NewbornHealthDonors newbornHealthDonors;

    NewbornHealthDonors getNewbornHealthDonors() {
        if (newbornHealthDonors == null) {
            throw new IllegalStateException("Starting-population newborn health donors have not been initialized");
        }
        return newbornHealthDonors;
    }

    //For partnership matching - types based on region and gender:
    //private Map<Gender, LinkedHashMap<Region, Double>> partnershipTargetsGenderRegion;
    private MultiKeyMap<Object, Double> partnershipTargetsByGenderAndRegion;

    private LinkedHashMap<String, Double>  partnershipTargetsByKey;

    private long elapsedTime0;

    private long timerStartSim;

    private int year;

    // generalised logit error counters
    private int counterErrorH1a, counterErrorH1b;

    private Set<BenefitUnit> benefitUnits;

    private Set<Household> households;

    private Map<Gender, LinkedHashMap<Region, Set<Person>>> personsToMatch;

    private LinkedHashMap<String, Set<Person>> personsToMatch2;

    private double scalingFactor;

    private Map<Long, Double> initialHoursWorkedWeekly;

    private LabourMarket labourMarket;
    private final MacroModelManager macroManager = new MacroModelManager();

    private MacroModelMode mm_macroModel = MacroModelMode.OFF;
    private boolean macroModeFromGui;
    private String mm_macroBundleDir = "";
    private String mm_dsgeShockScenario = "";
    private String mm_ramseyScenario = "";
    private boolean mm_useMacroPathRecorder = false;
    private MacroLogLevel mm_macroLogging = MacroLogLevel.OFF;
    private double mm_ramseyFeedbackPersistence = 1.0;
    private int mm_ramseyFeedbackReferenceYear = 0;

    public int tmpPeopleAssigned = 0;

    Map<String, Double> policyNameIncomeMedianMap = new LinkedHashMap<>(); // Initialise a <String, Double> map to store names of policies and median incomes

    private Tests tests;

    @Transient
    SimPathsCollector collector;

    EventGroup firstYearSched = new EventGroup();
    EventGroup yearlySchedule = new EventGroup();

    private boolean projectSocialCare = true;

    private boolean flagSuppressChildcareCosts = false;

    private boolean flagSuppressSocialCareCosts = false;

    private boolean enableIntertemporalOptimisations = false;

    private boolean lifetimeIncomeImpute = false;      // request to generate new set of lifetime incomes
    private Integer lifetimeIncomeCapAge = 80;
    private Integer lifetimeIncomeEndAge = 120;
    private Integer lifetimeIncomeCohortSize = 500000;
    private boolean lifetimeIncomeWriteToCSV = true;
    private long lifetimeIncomeRandomSeed = 505;
    List<TemplateIndividual> lifetimeIncomeTemplates = new ArrayList<>();

    private boolean useSavedBehaviour = false;

    private String readGrid = "test1";

    // flag to project population using time series average statistics (dampens temporal variation)
    private boolean flagDefaultToTimeSeriesAverages = false;

    private boolean saveBehaviour = true;

    // save imperfect tax database matches to potentially expand input database
    private boolean saveImperfectTaxDBMatches = false;

    private Integer employmentOptionsOfPrincipalWorker = 3;

    private Integer employmentOptionsOfSecondaryWorker = 3;

    private boolean responsesToEducation = true;

    private boolean responsesToPension = false;

    private boolean responsesToLowWageOffer = true;

    private boolean responsesToRetirement = false;

    private boolean responsesToHealth = true;

    private boolean responsesToDisability = true;

    private Integer minAgeForPoorHealth = 45;

    private boolean responsesToRegion = false;

    RandomGenerator cohabitInnov;
    Random initialiseInnov1;
    Random initialiseInnov2;
    Random popAlignInnov;

//    private static String RunDatabasePath = RunDatabasePath;
    private static String RunDatabasePath;
    private static String PersistDatabasePath;
    private static boolean PersistPopulation = false;
    private static EntityManagerFactory emfStartingPopulationRun = null;
    private static EntityManagerFactory emfStartingPopulationPersist = null;



    /**
     *
     * CONSTRUCTOR FOR SIMULATION PROJECTIONS
     * @param country
     * @param startYear
     *
     */
    public SimPathsModel(Country country, int startYear) {
        super();
        this.country = country;
        this.startYear = startYear;
        refreshEconomicTimeSeriesStartValues();
    }

    public SimPathsModel(Country country) {
        super();
        this.country = country;
        refreshEconomicTimeSeriesStartValues();
    }

    private void refreshEconomicTimeSeriesStartValues() {
        Map<String, Double> values = Parameters.readEconomicTimeSeriesStartValues(startYear);
        gdp = values.getOrDefault("gdp", gdp);
        inflation = values.getOrDefault("inflation", inflation);
        wageGrowth = values.getOrDefault("wage_growth", wageGrowth);
        savingReturns = values.getOrDefault("saving_returns", savingReturns);
        debtCostLow = values.getOrDefault("debt_cost_low", debtCostLow);
        debtCostHigh = values.getOrDefault("debt_cost_hi", debtCostHigh);
        carerHourlyWage = values.getOrDefault("carer_hourly_wage", carerHourlyWage);
        pensionReturns = values.getOrDefault("pension_returns", pensionReturns);
        housingReturns = values.getOrDefault("housing_returns", housingReturns);
        mortgageRates = values.getOrDefault("mortgage_rates", mortgageRates);
    }


    /**
     *
     * METHOD TO BUILD THE MODEL SO THAT IT CAN BE EXECUTED
     *
     * This method is launched by JAS-mine when you press the
     * 'Build simulation model' button of the GUI
     *
     */
    @Override
    public void buildObjects() {
        configureMacroModel();
        // time check
        String outputPath = "./output/" + getEngine().getCurrentExperiment().runId;
        elapsedTime0 = System.currentTimeMillis();
        timerStartSim = elapsedTime0;

        // set seed for random number generator
        if (fixRandomSeed) SimulationEngine.getRnd().setSeed(randomSeedIfFixed);
        inheritanceModule.setSeed(Objects.requireNonNullElse(randomSeedIfFixed, 606L));
        inheritanceModule.setSyntheticRecipientCount(bequestSyntheticRecipientCount);
        cohabitInnov = new Random(SimulationEngine.getRnd().nextLong());
        initialiseInnov1 = new Random(SimulationEngine.getRnd().nextLong());
        initialiseInnov2 = new Random(SimulationEngine.getRnd().nextLong());
        // Unused draw: it seeded the removed education-level alignment. Kept so that
        // popAlignInnov and later streams keep their seeds, which leaves results unchanged.
        SimulationEngine.getRnd().nextLong();
        popAlignInnov = new Random(SimulationEngine.getRnd().nextLong());

        // load model parameters
        Parameters.setEconomicTimeSeriesStartValues(Map.ofEntries(
                Map.entry("gdp", gdp),
                Map.entry("inflation", inflation),
                Map.entry("wage_growth", wageGrowth),
                Map.entry("saving_returns", savingReturns),
                Map.entry("debt_cost_low", debtCostLow),
                Map.entry("debt_cost_hi", debtCostHigh),
                Map.entry("carer_hourly_wage", carerHourlyWage),
                Map.entry("pension_returns", pensionReturns),
                Map.entry("housing_returns", housingReturns),
                Map.entry("mortgage_rates", mortgageRates)));
        Parameters.loadParameters(country, maxAge, enableIntertemporalOptimisations, projectFormalChildcare,
                projectSocialCare, donorPoolAveraging, taxDonorUpratingByWage, fixTimeTrend, flagDefaultToTimeSeriesAverages,
                saveImperfectTaxDBMatches, timeTrendStopsIn, startYear, endYear, interestRateInnov,
                disposableIncomeFromLabourInnov, flagSuppressChildcareCosts, flagSuppressSocialCareCosts, lifetimeIncomeImpute);
        if (lifetimeIncomeImpute) {
            ManagerLifetimeIncomes.generateNormalisedProfiles(log, lifetimeIncomeCapAge, lifetimeIncomeEndAge, lifetimeIncomeCohortSize, lifetimeIncomeTemplates,
                    lifetimeIncomeWriteToCSV, lifetimeIncomeRandomSeed, outputPath);
            boolean projectSample = true;
            if (projectSample)
                ManagerLifetimeIncomes.imputeProfiles2(log, lifetimeIncomeCapAge, lifetimeIncomeRandomSeed, lifetimeIncomeTemplates, lifetimeIncomeWriteToCSV, outputPath);
        }
        if (enableIntertemporalOptimisations) {

            alignEmployment = false;
            DecisionParams.loadParameters(employmentOptionsOfPrincipalWorker, employmentOptionsOfSecondaryWorker,
                    responsesToHealth, minAgeForPoorHealth, responsesToDisability, responsesToRegion, responsesToEducation,
                    responsesToPension, responsesToLowWageOffer, responsesToRetirement, saveBehaviour,
                    readGrid, outputPath, startYear, endYear);
            //DecisionTests.compareGrids();
            //DatabaseExtension.extendInputData();
        }
        long elapsedTime1 = System.currentTimeMillis();
        System.out.println("Time to load parameters: " + (elapsedTime1 - elapsedTime0)/1000. + " seconds.");

        RunDatabasePath = DatabaseUtils.databaseInputUrl;
        // MultiRun uses a seed-suffixed run directory for CSV exports, while
        // the engine experiment's runId points to its parent directory.
        inheritanceOutputDirectory = Path.of(RunDatabasePath).toAbsolutePath().normalize()
                .getParent().getParent().resolve("csv");

        if (null == PersistDatabasePath) setPersistDatabasePath(RunDatabasePath);

        elapsedTime0 = elapsedTime1;

        // populate tax donor references
        if (flagUpdateCountry) {
            taxDatabaseUpdate();
            TaxDonorDataParser.populateDonorTaxUnitTables(country, false); // Populate tax unit donor tables from person data
        }
        populateTaxdbReferences();

        // run pre-simulation diagnostic tests
        //TestTaxRoutine.run();
        //TestRegressions.run(RegressionName.EducationE2a);

        elapsedTime1 = System.currentTimeMillis();
        System.out.println("Time to load tax database references: " + (elapsedTime1 - elapsedTime0)/1000. + " seconds.");
        elapsedTime0 = elapsedTime1;

        // set start year for simulation
        year = startYear;
        // UKMODpolicyNameForThisYear = Parameters.getUKMODpolicyForThisYear(year);

        //Display current country and start year in the console
        System.out.println("Country: " + country + ". Running simulation from: " + startYear + " to " + endYear);

        // creates initial population (Person and BenefitUnit objects) based on data in input database.
        // Note that the population may be cropped to simulate a smaller population depending on user choices in the GUI.
        ignoreTargetsAtPopulationLoad = !alignPopulation;
         createInitialPopulationDataStructures();
        newbornHealthDonors = new NewbornHealthDonors(persons);
        elapsedTime1 = System.currentTimeMillis();
        System.out.println("Time to create initial population structures: " + (elapsedTime1 - elapsedTime0)/1000. + " seconds.");
        elapsedTime0 = elapsedTime1;

        // initialise variables used to match partnerships
        createDataStructuresForPartnershipMatching();

        // earnings potential
        labourMarket = new LabourMarket(benefitUnits);
        if (!initialisePotentialEarningsFromDatabase) initialisePotentialEarningsByWageEquationAndEmployerSocialInsurance();

        // calculate the scaling factor for population alignment
        double popSizeBaseYear = 0;
        for (Gender gender : Gender.values()) {

            for (Region region : Parameters.getCountryRegions()) {

                for (int age = 0; age < maxAge; age++) {

                    popSizeBaseYear += Parameters.getPopulationProjections(gender, region, age, year);
                }
            }
        }
        scalingFactor = popSizeBaseYear / (double)persons.size();
        System.out.println("Scaling factor is " + scalingFactor);

        //Set up tests class
        tests = new Tests();

        // save current simulation parameters
        saveRunParameters();

        // finalise
        elapsedTime1 = System.currentTimeMillis();
        log.debug("Time to build objects: " + (elapsedTime1 - timerStartSim)/1000. + " seconds.");
        System.out.println("Time to complete initialisation " + (System.currentTimeMillis() - timerStartSim)/1000.0/60.0 + " minutes.");
        elapsedTime0 = elapsedTime1;
    }


    /**
     *
     * METHOD TO PROJECT THE POPULATION THROUGH TIME
     *
     * This method is run once for each simulated year after
     * the simulation is launched by JAS-mine when you press the
     * 'Start simulation' button of the GUI. This method defines
     * the order that simulated processes are executed. There are
     * three key categories of processes:
     *   Processes	 			These are processes applicable to the simulation population in aggregate
     *	 Person.Processes		Defined in Person Class of model package. These modules define processes specific to simulated 'individuals'
     *	 BenefitUnit.Processes	Defined in BenefitUnit Class of model package. These modules define processes specific to simulated 'benefitUnits'
     *
     * All processes are initialised as 'Events' within the JAS-mine simulation engine
     *
     * First year involves fewer processes than subsequent years, as many of the simulated characteristics are described by the input data
     * Characteristics simulated in the first year limited to control variables for the utility maximisation problem and states affected by
     * control variables (time use, transfer system, consumption/savings, and mental health 2 modules).
     * First year also allows for alignment routines
     *
     */
    @Override
    public void buildSchedule() {

        addEventToAllYears(Processes.StartYear);

        if (enableIntertemporalOptimisations)
            firstYearSched.addEvent(this, Processes.RationalOptimisation);

        addEventToAllYears(Processes.UpdateParameters);
        addEventToAllYears(Processes.GarbageCollection);
        if (enableIntertemporalOptimisations)
            yearlySchedule.addCollectionEvent(benefitUnits, BenefitUnit.Processes.UpdateWealth);
        yearlySchedule.addCollectionEvent(benefitUnits, BenefitUnit.Processes.Update);
        yearlySchedule.addCollectionEvent(persons, Person.Processes.SnapshotPartnerEmployment);
        yearlySchedule.addCollectionEvent(persons, Person.Processes.Update);

        yearlySchedule.addCollectionEvent(persons, Person.Processes.Aging);
        // Ageing also creates the new adult's benefit unit. Release their
        // deferred inheritance before this year's economic decisions.
        addEventToAllYears(Processes.ReleaseMatureTrusts);

        // Health Alignment - redrawing alignment used adjust state of individuals to projections by Gender and Age
        //Turned off for now as health determined below based on individual characteristics
        //yearlySchedule.addEvent(this, Processes.HealthAlignment);
        //yearlySchedule.addEvent(this, Processes.CheckForEmptyHouseholds);

        // Retirement alignment - runs before the Retirement process so the solved adjustment applies in the same year
        yearlySchedule.addEvent(this, Processes.RetirementAlignment);

        // Check whether persons have reached retirement Age
        yearlySchedule.addCollectionEvent(persons, Person.Processes.Retirement, false);

        // EDUCATION MODULE
        // In School alignment — runs before InSchool decisions so the solved adjustment applies in the same year
        yearlySchedule.addEvent(this, Processes.InSchoolAlignment);

        // Check In School - check whether still in education, and if leaving school, reset Education Level
        yearlySchedule.addCollectionEvent(persons, Person.Processes.InSchool);
        yearlySchedule.addCollectionEvent(persons, Person.Processes.LeavingSchool);

        // Check whether adult children leave the parental home - runs after education so that those in continuous education are excluded
        yearlySchedule.addCollectionEvent(persons, Person.Processes.ConsiderLeavingHome);

        // Homeownership status
        yearlySchedule.addCollectionEvent(benefitUnits, BenefitUnit.Processes.Homeownership);

        // HEALTH MODULE
        // Update Health - determine health (continuous) based on regression models: done here because health depends on education
        yearlySchedule.addCollectionEvent(persons, Person.Processes.Health);

//        // Update mental health - determine (continuous) mental health level based on regression models
//        yearlySchedule.addCollectionEvent(persons, Person.Processes.HealthMentalHM1); //Step 1 of mental health
//
//        //Update SF12 MCS and PCS health scores step 1
//        yearlySchedule.addCollectionEvent(persons, Person.Processes.HealthMCS1);
//        yearlySchedule.addCollectionEvent(persons, Person.Processes.HealthPCS1);
//        yearlySchedule.addCollectionEvent(persons, Person.Processes.LifeSatisfaction1);
        // HOUSEHOLD COMPOSITION MODULE: Decide whether to form a partnership, and then match partners

        // Update potential earnings so that as up to date as possible to decide partner in union matching.
        yearlySchedule.addCollectionEvent(persons, Person.Processes.UpdatePotentialHourlyEarnings);

        // Consider whether in consensual union (cohabiting)
        yearlySchedule.addEvent(this, Processes.CohabitationAlignment);
        yearlySchedule.addCollectionEvent(persons, Person.Processes.Cohabitation);

        // partnership variation
        yearlySchedule.addCollectionEvent(persons, Person.Processes.PartnershipDissolution);
        yearlySchedule.addEvent(this, Processes.UnionMatching);
        //yearlySchedule.addEvent(this, Processes.CheckForEmptyHouseholds);
        //yearlySchedule.addEvent(this, Processes.Timer);

        // Fertility
        yearlySchedule.addEvent(this, Processes.FertilityAlignment);        //Align to fertility rates implied by projected population statistics.
        yearlySchedule.addCollectionEvent(persons, Person.Processes.Fertility);
        yearlySchedule.addCollectionEvent(persons, Person.Processes.GiveBirth, false);        //Cannot use read-only collection schedule as newborn children cause concurrent modification exception.  Need to specify false in last argument of Collection event.
        addCollectionEventToAllYears(benefitUnits, BenefitUnit.Processes.UpdateDemographics);

        // Homeownership status - influenced by benefit unit demographics
        yearlySchedule.addCollectionEvent(benefitUnits, BenefitUnit.Processes.Homeownership);

        // TIME USE MODULE
        // Social care
        if (projectSocialCare) {
            yearlySchedule.addCollectionEvent(persons, Person.Processes.SocialCareReceipt);
            yearlySchedule.addCollectionEvent(persons, Person.Processes.SocialCareProvision);
        }

        // Unemployment
        yearlySchedule.addCollectionEvent(persons, Person.Processes.Unemployment);
        addEventToAllYears(Processes.AdvanceMacroModel);

        // update references for optimising behaviour
        // needs to be positioned after all decision states for the current period have been simulated
        if (enableIntertemporalOptimisations)
            yearlySchedule.addCollectionEvent(benefitUnits, BenefitUnit.Processes.UpdateStates, false);

        yearlySchedule.addCollectionEvent(benefitUnits, BenefitUnit.Processes.UpdateInvestmentIncome);
        yearlySchedule.addCollectionEvent(benefitUnits, BenefitUnit.Processes.UpdatePrivatePensionIncome);  // initialises privatePension for pensioners, including transition for new pensioners
        yearlySchedule.addEvent(this, Processes.LabourMarketUpdate);    // pension contributions for workers not yet pensioners

        // Assign benefit status to individuals in benefit units, from donors. Based on donor tax unit status.
        yearlySchedule.addCollectionEvent(benefitUnits, BenefitUnit.Processes.ReceivesBenefits);

        // Accumulate pension wealth stocks after final income is settled.
        if (Parameters.projectPensionWealth) {

            yearlySchedule.addCollectionEvent(persons, Person.Processes.UpdatePensionWealth);
            yearlySchedule.addCollectionEvent(benefitUnits, BenefitUnit.Processes.UpdatePensionWealth);
        }

        // CONSUMPTION AND SAVINGS MODULE
        yearlySchedule.addCollectionEvent(benefitUnits, BenefitUnit.Processes.ProjectDiscretionaryConsumption);
        yearlySchedule.addCollectionEvent(persons, Person.Processes.ProjectEquivConsumption);
        if (Parameters.projectNonPensionWealth) {

            yearlySchedule.addCollectionEvent(benefitUnits, BenefitUnit.Processes.UpdateNonPensionWealth);
            yearlySchedule.addEvent(this, Processes.AssignMortgageIncomeQuintiles);
            yearlySchedule.addCollectionEvent(benefitUnits, BenefitUnit.Processes.UpdateHousingWealth);
            yearlySchedule.addEvent(this, Processes.AssignFinancialWealthRanks);
            yearlySchedule.addCollectionEvent(benefitUnits, BenefitUnit.Processes.UpdateUnsecuredDebt);
            yearlySchedule.addCollectionEvent(persons, Person.Processes.UpdateNonPensionWealth);
        }
        yearlySchedule.addCollectionEvent(benefitUnits, BenefitUnit.Processes.UpdateTotalWealth);


        // equivalised disposable income
        yearlySchedule.addCollectionEvent(benefitUnits, BenefitUnit.Processes.CalculateChangeInEDI);
        // current-year poverty status, needed by FinancialDistress and the mental-health/wellbeing equations below
        yearlySchedule.addEvent(this, Processes.CalculateAtRiskOfPoverty);
        if (lifetimeIncomeImpute)
            yearlySchedule.addCollectionEvent(persons, Person.Processes.ReviseLifetimeIncome);

        // Update financial distress
        yearlySchedule.addCollectionEvent(persons, Person.Processes.FinancialDistress);

        // MENTAL HEALTH MODULE
        // Update mental health - determine (continuous) mental health level based on regression models + caseness
        yearlySchedule.addCollectionEvent(persons, Person.Processes.HealthMentalHM1); //Step 1 of mental health
        // modify the outcome of Step 1 depending on individual's exposures + caseness
        yearlySchedule.addCollectionEvent(persons, Person.Processes.HealthMentalHM2); //Step 2 of mental health.
        // update case-based measure
        yearlySchedule.addCollectionEvent(persons, Person.Processes.HealthMentalHM1Case);
        yearlySchedule.addCollectionEvent(persons, Person.Processes.HealthMentalHM2Case);

        // HEALTH and LIFE SATISFACTION 2
        yearlySchedule.addCollectionEvent(persons, Person.Processes.HealthMCS1); //Step 1 of mental health
        yearlySchedule.addCollectionEvent(persons, Person.Processes.HealthPCS1); //Step 1 of mental health
        yearlySchedule.addCollectionEvent(persons, Person.Processes.LifeSatisfaction1); //Step 1 of mental health
        yearlySchedule.addCollectionEvent(persons, Person.Processes.HealthMCS2);
        yearlySchedule.addCollectionEvent(persons, Person.Processes.HealthPCS2);
        yearlySchedule.addCollectionEvent(persons, Person.Processes.LifeSatisfaction2);

        // mortality (migration) and population alignment at year's end
        addCollectionEventToAllYears(persons, Person.Processes.ConsiderMortality);
        addEventToAllYears(Processes.PopulationAlignment); // start population alignment in year 0 (startYear)
        addEventToAllYears(Processes.CaptureMacroFeedback);
        addEventToAllYears(Processes.SettleInheritance);
        addCollectionEventToAllYears(benefitUnits, BenefitUnit.Processes.UpdateDemographics);
        // yearlySchedule.addEvent(this, Processes.PopulationAlignment);

        // END OF YEAR PROCESSES
        addCollectionEventToAllYears(persons, Person.Processes.HealthEQ5D);
        yearlySchedule.addEvent(this, Processes.CheckForImperfectTaxDBMatches);
        addEventToAllYears(tests, Tests.Processes.RunTests); //Run tests
        addCollectionEventToAllYears(persons, Person.Processes.UpdateOutputVariables); // Update idPartner, dhhtp_c4
        addEventToAllYears(Processes.EndYear);

        // UPDATE YEAR
        addEventToAllYears(Processes.UpdateYear);

        // UPDATE EVENT QUEUE
        getEngine().getEventQueue().scheduleOnce(firstYearSched, startYear, ordering);
        getEngine().getEventQueue().scheduleRepeat(yearlySchedule, startYear+1, ordering, 1.);

        // at termination of simulation
        int orderEarlier = -1;            //Set less than order so that this is called before the yearlySchedule in the endYear.
        getEngine().getEventQueue().scheduleOnce(new SingleTargetEvent(this, Processes.CleanUp), endYear+1, orderEarlier);
        SystemEvent end = new SystemEvent(SimulationEngine.getInstance(), SystemEventType.End);
        getEngine().getEventQueue().scheduleOnce(end, endYear+1, orderEarlier);

        log.debug("Time to build schedule " + (System.currentTimeMillis() - elapsedTime0)/1000. + " seconds.");
        elapsedTime0 = System.currentTimeMillis();
    }
    private void addEventToAllYears(Tests tt, Enum ee) {
        firstYearSched.addEvent(tt, ee);
        yearlySchedule.addEvent(tt, ee);
    }
    private void addEventToAllYears(SimPathsCollector cc, Enum ee) {
        firstYearSched.addEvent(cc, ee);
        yearlySchedule.addEvent(cc, ee);
    }
    void addEventToAllYears(Enum ee) {

        firstYearSched.addEvent(this, ee);
        yearlySchedule.addEvent(this, ee);
    }
    private void addCollectionEventToAllYears(Set set, Enum ee, boolean readOnly) {

        firstYearSched.addCollectionEvent(set, ee, readOnly);
        yearlySchedule.addCollectionEvent(set, ee, readOnly);
    }
    private void addCollectionEventToAllYears(Set set, Enum ee) {

        firstYearSched.addCollectionEvent(set, ee);
        yearlySchedule.addCollectionEvent(set, ee);
    }

    private void saveRunParameters() {

        String filePath = DatabaseUtils.databaseInputUrl;
        filePath = filePath.substring(0, filePath.length()-5) + "options.txt";
        try ( FileWriter fw = new FileWriter(filePath, true);
              BufferedWriter bw = new BufferedWriter(fw);
              PrintWriter pw = new PrintWriter(bw)
        ) {

            String line;
            line = "---------------------------------------------------";
            pw.println(line);
            line = "country: " + country;
            pw.println(line);
            line = "startYear: " + startYear;
            pw.println(line);
            line = "endYear: " + endYear;
            pw.println(line);
            line = "popSize: " + popSize;
            pw.println(line);
            line = "maxAge: " + maxAge;
            pw.println(line);
            line = "fixTimeTrend: " + fixTimeTrend;
            pw.println(line);
            line = "timeTrendStopsIn: " + timeTrendStopsIn;
            pw.println(line);
            line = "timeTrendStopsInMonetaryProcesses: " + timeTrendStopsInMonetaryProcesses;
            pw.println(line);
            line = "flagDefaultToTimeSeriesAverages: " + flagDefaultToTimeSeriesAverages;
            pw.println(line);
            line = "fixRandomSeed: " + fixRandomSeed;
            pw.println(line);
            line = "randomSeedIfFixed: " + randomSeedIfFixed;
            pw.println(line);
            line = "savingRate: " + savingRate;
            pw.println(line);
            line = "addRegressionStochasticComponent: " + addRegressionStochasticComponent;
            pw.println(line);
            line = "fixRegressionStochasticComponent: " + fixRegressionStochasticComponent;
            pw.println(line);
            line = "commentsOn: " + commentsOn;
            pw.println(line);
            line = "debugCommentsOn: " + debugCommentsOn;
            pw.println(line);
            line = "donorFinderCommentsOn: " + donorFinderCommentsOn;
            pw.println(line);
            line = "labourMarketCovid19On: " + labourMarketCovid19On;
            pw.println(line);
            line = "projectFormalChildcare: " + projectFormalChildcare;
            pw.println(line);
            line = "donorPoolAveraging: " + donorPoolAveraging;
            pw.println(line);
            line = "taxDonorUpratingByWage: " + taxDonorUpratingByWage;
            pw.println(line);
            line = "initialisePotentialEarningsFromDatabase: " + initialisePotentialEarningsFromDatabase;
            pw.println(line);
            line = "useWeights: " + useWeights;
            pw.println(line);
            wealthModule.writeRunParameters(pw);
            line = "projectMortality: " + projectMortality;
            pw.println(line);
            line = "alignPopulation: " + alignPopulation;
            pw.println(line);
            line = "populationAlignmentEndYear: " + POPULATION_ALIGNMENT_END_YEAR;
            pw.println(line);
            line = "bequestRule: pooled_last_adult";
            pw.println(line);
            line = "bequestSyntheticRecipientCount: " +
                    inheritanceModule.getSyntheticRecipientCount();
            pw.println(line);
            line = "pensionInheritanceRule: remaining_modelled_pot_before_retirement";
            pw.println(line);
            line = "alignFertility: " + alignFertility;
            pw.println(line);
            line = "fertilityAlignmentEndYear: " + FERTILITY_ALIGNMENT_END_YEAR;
            pw.println(line);
            line = "alignInSchool: " + alignInSchool;
            pw.println(line);
            line = "inSchoolAlignmentEndYear: " + IN_SCHOOL_ALIGNMENT_END_YEAR;
            pw.println(line);
            line = "alignCohabitation: " + alignCohabitation;
            pw.println(line);
            line = "cohabitationAlignmentEndYear: " + PARTNERSHIP_ALIGNMENT_END_YEAR;
            pw.println(line);
            line = "alignRetirement: " + alignRetirement;
            pw.println(line);
            line = "retirementAlignmentEndYear: " + RETIREMENT_ALIGNMENT_END_YEAR;
            pw.println(line);
            line = "alignEmployment: " + alignEmployment;
            pw.println(line);
            line = "employmentAlignmentEndYear: " + EMPLOYMENT_ALIGNMENT_END_YEAR;
            pw.println(line);
            line = "saveImperfectTaxDBMatches: " + saveImperfectTaxDBMatches;
            pw.println(line);
            line = "enableIntertemporalOptimisations: " + enableIntertemporalOptimisations;
            pw.println(line);
            line = "useSavedBehaviour: " + useSavedBehaviour;
            pw.println(line);
            line = "readGrid: " + readGrid;
            pw.println(line);
            line = "saveBehaviour: " + saveBehaviour;
            pw.println(line);
            line = "employmentOptionsOfPrincipalWorker: " + employmentOptionsOfPrincipalWorker;
            pw.println(line);
            line = "employmentOptionsOfSecondaryWorker: " + employmentOptionsOfSecondaryWorker;
            pw.println(line);
            line = "responsesToLowWageOffer: " + responsesToLowWageOffer;
            pw.println(line);
            line = "responsesToEducation: " + responsesToEducation;
            pw.println(line);
            line = "responsesToHealth: " + responsesToHealth;
            pw.println(line);
            line = "minAgeForPoorHealth: " + minAgeForPoorHealth;
            pw.println(line);
            line = "responsesToDisability: " + responsesToDisability;
            pw.println(line);
            line = "projectSocialCare: " + projectSocialCare;
            pw.println(line);
            line = "flagSuppressChildcareCosts: " + flagSuppressChildcareCosts;
            pw.println(line);
            line = "flagSuppressSocialCareCosts: " + flagSuppressSocialCareCosts;
            pw.println(line);
            line = "responsesToRegion: " + responsesToRegion;
            pw.println(line);
            line = "responsesToPension: " + responsesToPension;
            pw.println(line);
            line = "responsesToRetirement: " + responsesToRetirement;
            pw.println(line);
            line = "interestRateInnov: " + interestRateInnov;
            pw.println(line);
            line = "disposableIncomeInnov: " + disposableIncomeFromLabourInnov;
            pw.println(line);
        } catch (IOException ioe) {
            throw new RuntimeException(ioe);
        }
    }


    /**
     *
     * METHOD DEFINING PROCESSES APPLICABLE TO THE SIMULATED POPULATION IN AGGREGATE
     *
     */
    public enum Processes {

        StartYear,
        ReleaseMatureTrusts,
        EndYear,
        UnionMatching,
        LabourMarketUpdate,
        AdvanceMacroModel,
        CaptureMacroFeedback,
        AssignMortgageIncomeQuintiles,
        AssignFinancialWealthRanks,

        //Alignment Processes
        FertilityAlignment,
        PopulationAlignment,
        SettleInheritance,
        CohabitationAlignment,
        RetirementAlignment,
        // HealthAlignment,
        InSchoolAlignment,

        //Other processes
        Timer,
        UpdateParameters,
        RationalOptimisation,
        UpdateYear,
        CheckForEmptyBenefitUnits,
        GarbageCollection,
        CheckForImperfectTaxDBMatches,
        CalculateAtRiskOfPoverty,
        CleanUp,
    }

    @Override
    public void onEvent(Enum<?> type) {
        switch ((Processes) type) {
            case StartYear -> {

                elapsedTime0 = System.currentTimeMillis();
                System.out.println("Starting year " + year);
                if (commentsOn) log.info("Starting year " + year);
            }
            case EndYear -> {

                long elapsedTime1 = System.currentTimeMillis();
                double timerForYear = (elapsedTime1 - elapsedTime0)/1000.0;
                System.out.println("Finished year " + year + " (in " + timerForYear + " seconds)");
                if (commentsOn) log.info("Finished year " + year + " (in " + timerForYear + " seconds)");
                elapsedTime0 = elapsedTime1;
            }
            case AssignFinancialWealthRanks -> {
                assignFinancialWealthRanks();
            }
            case AssignMortgageIncomeQuintiles -> {
                wealthModule.assignMortgageIncomeQuintiles(benefitUnits);
            }
            case PopulationAlignment -> {

                if (alignPopulation && year <= POPULATION_ALIGNMENT_END_YEAR) {

                    if ( year <= Parameters.getPopulationProjectionsMaxYear() ) {

                        if (useWeights) {
                            populationAlignmentWeighted();
                        } else {
                            populationAlignmentUnweighted();
                        }
                        if (commentsOn) log.info("Population alignment complete.");
                    } else {

                        if (commentsOn) log.info("Population alignment skipped as simulated year exceeds period covered by population projections.");
                    }
                }
            }
            case ReleaseMatureTrusts -> inheritanceModule.releaseMatureTrusts(year, persons);
            case SettleInheritance -> {
                markOrphanExits(benefitUnits);
                inheritanceModule.settleYear(year, persons, benefitUnits);
            }
            case CohabitationAlignment -> {

                if (alignCohabitation) {
                    partnershipAlignment();
                    if (commentsOn) log.info("Cohabitation alignment complete.");
                }
                clearPersonsToMatch();
            }
            case RetirementAlignment -> {

                if (alignRetirement) {
                    retirementAlignment();
                    if (commentsOn) log.info("Retirement alignment complete.");
                }
            }
//			case HealthAlignment -> {
//				healthAlignment();
//				if (commentsOn) log.info("Health alignment complete.");
//			}
            case UnionMatching -> {

                if(UnionMatchingMethod.SBAM.equals(unionMatchingMethod)) {
                    unionMatchingSBAM();
                } else if (UnionMatchingMethod.Parametric.equals(unionMatchingMethod)) {
                    unionMatching(false);
                } else {
                    unionMatching(false);
                    unionMatchingNoRegion(false); //Run matching again relaxing regions this time
                }
                if (commentsOn) log.info("Union matching complete.");
            }
            case FertilityAlignment -> {

                if (alignFertility) {
                    fertilityAlignment(); //Then align to meet the numbers implied by population projections by region
                    if (commentsOn) log.info("Fertility alignment complete.");
                }
            }
            case InSchoolAlignment -> {

                if (alignInSchool) {
                    inSchoolAlignment();
                    System.out.println("Proportion of students will be aligned.");
                }
            }
            case AdvanceMacroModel -> {
                if (macroManager.isRecorderActive()) {
                    macroManager.updateEquilibrium(year, startYear, country.name(), persons);
                }
            }
            case LabourMarketUpdate -> {

                labourMarket.update(year);
                if (macroManager.isRecorderActive()) {
                    macroManager.latchStartYearAnchorsPostLabourMarket(year, persons);
                    macroManager.logWageAdjustmentSummary();
                }
                if (commentsOn) log.info("Labour market update complete.");
            }
            case CaptureMacroFeedback -> {
                if (macroManager.isRecorderActive()) {
                    Set<Person> activePersons = new LinkedHashSet<>();
                    for (Person person : persons) {
                        if (SampleExit.NotYet.equals(person.getSampleExit())) {
                            activePersons.add(person);
                        }
                    }
                    macroManager.updateLevelAggregatesPostAlignment(year, activePersons);
                    macroManager.applyRamseyRecursiveFeedback(year, activePersons);
                }
            }
            case Timer -> {
                printElapsedTime();
            }
            case RationalOptimisation -> {
                Parameters.grids = ManagerPopulateGrids.run(this, useSavedBehaviour, saveBehaviour);
            }
            case UpdateParameters -> {
                updateParameters();
                if (commentsOn) log.info("Update Parameters Complete.");
            }
            case UpdateYear -> {

                if (commentsOn) log.info("It's New Year's Eve of " + year);
                System.out.println("It's New Year's Eve of " + year);
                if (year==endYear) {

                    double timerForSim = (System.currentTimeMillis() - timerStartSim)/1000.0/60.0;
                    System.out.println("Finished simulating population in " + timerForSim + " minutes");
                    if (commentsOn) log.info("Finished simulating population in " + timerForSim + " minutes");
                }
                year++;
            }
            case GarbageCollection -> {
                screenForExitingObjects();
            }
            case CheckForImperfectTaxDBMatches -> {

                if (Parameters.saveImperfectTaxDBMatches) {
                    screenForImperfectTaxDbMatches();
                }
            }
            case CalculateAtRiskOfPoverty -> {
                // Classify this year's at-risk-of-poverty status (EDI below 60% of the median) for every benefit unit,
                // including units formed this year. Otherwise the collector only does this after all model events, so
                // the poverty-transition regressors would compare last year's flag with itself (or with a blank flag).
                if (collector == null)
                    throw new IllegalStateException("collector must be set to classify at-risk-of-poverty status");
                collector.calculateAtRiskOfPoverty();
            }
            case CleanUp -> {

                macroManager.exportPaths(getEngine().getCurrentExperiment().getOutputFolder());
                if (macroManager.isLogMacroState()) {
                    macroManager.logDiagnosticsSummary();
                }
                try {
                    inheritanceModule.updateImmigrantLinkAudit(
                            validImmigrantParentReferences, unresolvedImmigrantParentReferences);
                    inheritanceModule.writeLedger(inheritanceOutputDirectory);
                } catch (IOException exception) {
                    throw new RuntimeException("Failed to save inheritance transfer ledger", exception);
                }
                if (Parameters.saveImperfectTaxDBMatches)
                    DatabaseExtension.extendInputData(getEngine().getCurrentExperiment().getOutputFolder());
            }
            default -> {
                throw new RuntimeException("failed to identify process type in SimPathsModel.onEvent");
            }
        }
    }


    /**
     *
     * METHODS IMPLEMENTING PROCESS LEVEL COMPUTATIONS
     *
     */

    private void assignFinancialWealthRanks() {

        benefitUnits.forEach(BenefitUnit :: updateNetFinancialAssetsValue);
        Map<BenefitUnit, Integer> wealthRanks = WeightedQuantileRanks.assign(
                benefitUnits,
                BenefitUnit::getNetFinancialWealthForRanking,
                BenefitUnit::getWeight,
                10);
        wealthRanks.forEach(BenefitUnit::setNetFinancialWealthDecile);

        Map<IncomeRankGroup, List<BenefitUnit>> incomeGroups = new LinkedHashMap<>();
        for (BenefitUnit benefitUnit : benefitUnits) {
            Double monthlyPrivateIncome = benefitUnit.getGrossIncomeMonthly();
            if (monthlyPrivateIncome == null || !Double.isFinite(monthlyPrivateIncome))
                throw new IllegalStateException("Current private income is not available for benefit unit "
                        + benefitUnit.getId());
            Person referencePerson = benefitUnit.getRefPerson();
            boolean graduate = Education.High.equals(referencePerson.getEduHighestC4());
            IncomeRankGroup group = new IncomeRankGroup(benefitUnit.getOccupancy(), graduate);
            incomeGroups.computeIfAbsent(group, ignored -> new ArrayList<>()).add(benefitUnit);
        }
        for (List<BenefitUnit> group : incomeGroups.values()) {
            Map<BenefitUnit, Integer> incomeRanks = WeightedQuantileRanks.assign(
                    group,
                    benefitUnit -> benefitUnit.getGrossIncomeMonthly(),
                    BenefitUnit::getWeight,
                    10);
            incomeRanks.forEach(BenefitUnit::setPrivateIncomeDecile);
        }
    }

    private record IncomeRankGroup(Occupancy occupancy, boolean graduate) {
    }


    /** Record dependent exits before inheritance matching and annual output,
     * rather than allowing next year's cleanup to remove them silently. */
    static void markOrphanExits(Set<BenefitUnit> units) {
        for (BenefitUnit unit : units) {
            boolean hasLivingAdult = unit.getMembers().stream().anyMatch(person ->
                    SampleExit.NotYet.equals(person.getSampleExit()) &&
                            person.getDemAge() >= Parameters.AGE_TO_BECOME_RESPONSIBLE);
            if (!hasLivingAdult)
                for (Person person : unit.getMembers())
                    if (SampleExit.NotYet.equals(person.getSampleExit()) &&
                            person.getDemAge() < Parameters.AGE_TO_BECOME_RESPONSIBLE)
                        person.setSampleExit(SampleExit.Orphan);
        }
    }

    private void screenForExitingObjects() {

        // screen for persons exiting the sample
        persons.removeIf(person -> (!SampleExit.NotYet.equals(person.getSampleExit())));
        for (BenefitUnit benefitUnit: benefitUnits) {
            benefitUnit.getMembers().removeIf(person -> !persons.contains(person));
        }

        // screen for empty benefit units
        benefitUnits.removeIf(benefitUnit -> (benefitUnit.getMale()==null && benefitUnit.getFemale()==null));
        for (Household household: households) {
            household.getBenefitUnits().removeIf(benefitUnit -> !benefitUnits.contains(benefitUnit));
        }

        // screen for empty households
        households.removeIf(household -> household.getBenefitUnits().isEmpty());

        // screen for benefit units not associated with a valid household
        benefitUnits.removeIf(benefitUnit -> (!households.contains(benefitUnit.getHousehold())));

        // screen for persons not associated with a valid benefit unit
        persons.removeIf(person -> (!benefitUnits.contains(person.getBenefitUnit())));

        // screen for residual problems
        for (Person person : persons) {
            if (!benefitUnits.contains(person.getBenefitUnit()))
                throw new RuntimeException("person included in model in benefit unit that is not included in model");
        }
        for (BenefitUnit benefitUnit: benefitUnits) {
            if (!households.contains(benefitUnit.getHousehold()))
                throw new RuntimeException("benefit unit included in model in household that is not included in model");
            if (benefitUnit.getMale()==null && benefitUnit.getFemale()==null)
                throw new RuntimeException("problem screening out benefit units with no responsible adults");
            int male = 0;
            int female = 0;
            for (Person person: benefitUnit.getMembers()) {
                if (!person.getBenefitUnit().equals(benefitUnit))
                    throw new RuntimeException("inconsistent linkages between benefit units and members");
                if (person.getDemAge()>=Parameters.AGE_TO_BECOME_RESPONSIBLE) {
                    if (Gender.Male.equals(person.getDemMaleFlag()))
                        male++;
                    else
                        female++;
                }
            }
            if (male>1)
                throw new RuntimeException("more than one mature male in benefit unit");
            if (female>1)
                throw new RuntimeException("more than one mature female in benefit unit");
            if (male+female<1)
                throw new RuntimeException("no mature adults in benefit unit");
        }
        for (Household household: households) {
            for (BenefitUnit benefitUnit : household.getBenefitUnits()) {
                if (!benefitUnit.getHousehold().equals(household))
                    throw new RuntimeException("inconsistent linkages between households and benefit units");
            }
        }
    }

    private void screenForImperfectTaxDbMatches() {

        Matches imperfectMatches = new Matches();
        for (BenefitUnit benefitUnit: benefitUnits) {

            Match match = benefitUnit.getTaxDbMatch();
            if (match==null)
                throw new RuntimeException("failed to identify tax database match");
            if (match.getMatchCriterion()>Parameters.IMPERFECT_THRESHOLD) {
                imperfectMatches.addMatch(match);
            }
        }
        if (!imperfectMatches.isEmpty()) {
            String dir = getEngine().getCurrentExperiment().getOutputFolder() + File.separator + "csv";
            imperfectMatches.write(dir, "poor_taxmatch_year_" + year + ".csv");
        }
    }


    /**
     *
     * PROCESS - POPULATION ALIGNMENT WHERE POPULATION IS WEIGHTED
     *
     */
    private void populationAlignmentWeighted() {

        int maxAlignAge = Math.min(maxAge, Parameters.getPopulationProjectionsMaxAge());
        MultiKeyMap<Object, Double> weightsByGenderRegionAndAge = MultiKeyMap.multiKeyMap(new LinkedMap<>());
        MultiKeyMap<Object, List<Person>> personsByGenderRegionAndAge = personsByAlignmentGroupInit(maxAlignAge);

        //Calculate Weights
        for (Gender gender : Gender.values()) {
            for (Region region: Parameters.getCountryRegions()) {
                for (int age = 0; age <= maxAlignAge; age++) {
                    double weight = 0.0;
                    for ( Person person : personsByGenderRegionAndAge.get(gender, region, age) ) {
                        weight += person.getWeight();
                    }
                    weight = Parameters.getPopulationProjections(gender, region, age, year) / weight;
                    weightsByGenderRegionAndAge.put(gender, region, age, weight);
                }
            }
        }

        //Re-weight simulation
        for (Person person : persons) {
            if (SampleExit.NotYet.equals(person.getSampleExit())) {

                Gender gender = person.getDemMaleFlag();
                Region region = person.getRegion();
                int age = Math.min(person.getDemAge(), maxAlignAge);
                double weight = ((Number)weightsByGenderRegionAndAge.get(gender, region, age)).doubleValue();
                person.setWgt(weight);
            }
        }
    }


    /**************************************************************
     *
     * PROCESS - POPULATION ALIGNMENT WHERE POPULATION IS UNWEIGHTED
     *
     * Alignment starts with youngest age and loops to oldest age
     * Method here implicitly attributes alignment to 2 processes:
     * 	1) domestic migration (between regions)
     * 	2) international migration (between countries) and death
     * Migratory flows managed at benefit unit level, and reference age of youngest member of each benefit unit
     * Process 1 exhausted when there are no domestic regions requiring opposing flows
     * Process 2 assumes:
     * 		international immigration if an increase in population number is required
     * 		international emigration if age is less than threshold (Parameters.ALIGN_MIN_AGE_ASSUME_DEATH) and
     * 			at least one benefit has a youngest member of the consiered age
     * 		death otherwise
     *
     **************************************************************/
    private void populationAlignmentUnweighted() {

        int maxAlignAge = Math.min(maxAge, Parameters.getPopulationProjectionsMaxAge());
        MultiKeyMap<Object, List<Person>> personsByAlignmentGroup = personsByAlignmentGroupInit(maxAlignAge);
        MultiKeyMap<Object, List<Person>> migrantPoolByAlignmentGroup = migrantPoolByAlignmentGroupInit(maxAlignAge, personsByAlignmentGroup);

        //Align to targets
        for (int age = 0; age <= maxAlignAge; age++) {

            for (Gender gender : Gender.values()) {

                boolean flagSufficientMigrants = populationAlignmentDomesticMigration(age, gender, maxAlignAge, personsByAlignmentGroup, migrantPoolByAlignmentGroup);
                populationAlignmentResidual(age, gender, maxAlignAge, personsByAlignmentGroup, flagSufficientMigrants, migrantPoolByAlignmentGroup);
            }
        }
    }


    /**************************************************************
     *
     * METHOD TO ORGANISE SIMULATED POPULATION INTO SUBSETS FOR ALIGNMENT
     *
     * @param maxAlignAge upper age for population alignment (lesser of maximum simulation age and age of supplied population projections)
     * @return Mapping of subsets and population maps
     *
     **************************************************************/
    private MultiKeyMap<Object, List<Person>> personsByAlignmentGroupInit(int maxAlignAge) {

        MultiKeyMap<Object, List<Person>> personsByAlignmentGroup = MultiKeyMap.multiKeyMap(new LinkedMap<>());

        //identify simulated personsByGenderRegionAndAge
        for (Gender gender : Gender.values()) {
            for (Region region: Parameters.getCountryRegions()) {
                for (int age = 0; age <= maxAlignAge; age++) {
                    personsByAlignmentGroup.put(gender, region, age, new LinkedList<>());
                }
            }
        }
        for (Person person : persons) {

            if (SampleExit.NotYet.equals(person.getSampleExit())) {

                int age = Math.min(person.getDemAge(), maxAlignAge);
                List<Person> listHere = personsByAlignmentGroup.get(person.getDemMaleFlag(), person.getRegion(), age);
                if (listHere==null)
                    throw new RuntimeException("failed to identify requested person alignment list");
                listHere.add(person);
            }
        }

        // order subgroup lists by id
        // NOTE: lists are used to ensure that simulated populations are replicable
        for (Gender gender : Gender.values()) {
            for (Region region : Parameters.getCountryRegions()) {
                for (int age = 0; age <= maxAlignAge; age++) {
                    Collections.sort(personsByAlignmentGroup.get(gender, region, age));
                    Collections.shuffle(personsByAlignmentGroup.get(gender, region, age), popAlignInnov);
                }
            }
        }

        return personsByAlignmentGroup;
    }


    /**************************************************************
     *
     * METHOD TO ORGANISE SIMULATED POPULATION OF POTENTIAL MIGRANTS INTO SUBGROUPS FOR POPULATION ALIGNMENT
     * 	as for personsByAlignmentGroup, but limited to population of individuals who are the exclusive youngest member of
     * 	their respective benefit units and are in households comprised of a single benefit unit
     *
     **************************************************************/
    private MultiKeyMap<Object, List<Person>> migrantPoolByAlignmentGroupInit(int maxAlignAge, MultiKeyMap<Object,
            List<Person>> personsByAlignmentGroup) {

        MultiKeyMap<Object, List<Person>> migrantsByAlignmentGroup;

        //identify simulated personsByGenderRegionAndAge
        migrantsByAlignmentGroup = MultiKeyMap.multiKeyMap(new LinkedMap<>());
        for (Gender gender : Gender.values()) {
            for (Region region: Parameters.getCountryRegions()) {
                for (int age = 0; age <= maxAlignAge; age++) {
                    migrantsByAlignmentGroup.put(gender, region, age, new LinkedList<>());
                    List<Person> personsInGroup = personsByAlignmentGroup.get(gender, region, age);
                    for (Person person : personsInGroup) {

                        boolean flagAccept = true;
                        if ( person.getBenefitUnit().getHousehold().getBenefitUnits().size() != 1) {
                            flagAccept = false;
                        } else {
                            for (Person member : person.getBenefitUnit().getMembers()) {
                                if ( member.getDemAge() <= person.getDemAge() && member != person ) flagAccept = false;
                            }
                        }
                        if (flagAccept) migrantsByAlignmentGroup.get(gender, region, age).add(person);
                    }
                }
            }
        }

        return migrantsByAlignmentGroup;
    }


    /*********************************************
     *
     * Method that uses domestic migration to adjust for population alignment
     *
     * @param age the currently considered age (in annual years)
     * @param gender the currently considered gender
     * @param maxAlignAge the upper age bound considered for population alignment
     * @param personsByAlignmentGroup a mapping organising current simulated population by gender region and age
     * @param migrantPoolByAlignmentGroup as for personsByAlignment group, but limited to youngest benefit unit members
     *
     *********************************************/
    private boolean populationAlignmentDomesticMigration(int age, Gender gender, int maxAlignAge,
                                                         MultiKeyMap<Object, List<Person>> personsByAlignmentGroup,
                                                         MultiKeyMap<Object, List<Person>> migrantPoolByAlignmentGroup) {

        boolean flagSufficientMigrants = true;

        // identify to and from regions
        List<Region> immigrantRegions = new LinkedList<>();
        List<Region> regions = new LinkedList<>(Parameters.getCountryRegions());
        Collections.sort(regions);
        List<Person> emigrantPool = new LinkedList<>();
        for (Region region : regions) {

            int targetNumber = (int) Math.round(Parameters.getPopulationProjections(gender, region, age, year) / scalingFactor);
            int simulatedNumber = personsByAlignmentGroup.get(gender, region, age).size();
            if (targetNumber > simulatedNumber) {

                for(int ii=0; ii<targetNumber-simulatedNumber; ii++) {
                    immigrantRegions.add(region);
                }
            }
            if (targetNumber < simulatedNumber) {

                for (Person person : migrantPoolByAlignmentGroup.get(gender, region, age)) {
                    emigrantPool.add(person);
                    simulatedNumber--;
                    if (targetNumber == simulatedNumber) break;
                }
                if (targetNumber < simulatedNumber) flagSufficientMigrants = false;
            }
        }
        Collections.shuffle(emigrantPool, popAlignInnov);
        Collections.shuffle(immigrantRegions, popAlignInnov);
        Iterator<Region> immigrantRegionsIterator = immigrantRegions.iterator();
        Iterator<Person> emigrantPoolIterator = emigrantPool.iterator();
        while ( immigrantRegionsIterator.hasNext() && emigrantPoolIterator.hasNext() ) {

            // simulate domestic migration
            Person migrant = emigrantPoolIterator.next();
            BenefitUnit migrantBU = migrant.getBenefitUnit();
            Set<Person> migrants = migrantBU.getMembers();
            Region fromRegion = migrantBU.getRegion();
            Region toRegion = immigrantRegionsIterator.next();
            migrantBU.setRegion(toRegion);

            // update working references
            for (Person person : migrants) {

                if (SampleExit.NotYet.equals(person.getSampleExit())) {

                    int ageHere = Math.min(person.getDemAge(), maxAlignAge);
                    Gender genderHere = person.getDemMaleFlag();

                    personsByAlignmentGroup.get(genderHere, fromRegion, ageHere).remove(person);
                    personsByAlignmentGroup.get(genderHere, toRegion, ageHere).add(person);
                    if (ageHere == age) {

                        migrantPoolByAlignmentGroup.get(genderHere, fromRegion, age).remove(person);
                        migrantPoolByAlignmentGroup.get(genderHere, toRegion, age).add(person);
                    }
                }
            }

            // update counters and references
            emigrantPoolIterator.remove();
            immigrantRegionsIterator.remove();
        }

        return flagSufficientMigrants;
    }


    /** Keep a living responsible adult when dependent children remain in the unit.
     * Members marked as exited remain attached until the next cleanup, so couple
     * status alone does not establish that another adult will survive.
     */
    static boolean canRemoveForPopulationAlignment(Person candidate, BenefitUnit unit) {
        if (!SampleExit.NotYet.equals(candidate.getSampleExit()))
            return false;
        if (candidate.getDemAge() < Parameters.AGE_TO_BECOME_RESPONSIBLE)
            return true;

        boolean hasLivingDependent = false;
        for (Person member : unit.getMembers()) {
            if (member == candidate || !SampleExit.NotYet.equals(member.getSampleExit()))
                continue;
            if (member.getDemAge() >= Parameters.AGE_TO_BECOME_RESPONSIBLE)
                return true;
            hasLivingDependent = true;
        }
        return !hasLivingDependent;
    }

    /*********************************************
     *
     * Method that uses international migration and death to adjust for population alignment
     *
     * @param age the currently considered age (in annual years)
     * @param gender the currently considered gender
     * @param personsByAlignmentGroup a mapping organising current simulated population by gender region and age
     * @param flagSufficientMigrants flag to indicate that internal emigration in all regions covered by available pools
     * @param migrantPoolByAlignmentGroup as for personsByAlignmentGroup, but limited to youngest benefit unit members
     *
     *********************************************/
    private void populationAlignmentResidual(int age, Gender gender, int maxAlignAge,
                                             MultiKeyMap<Object, List<Person>> personsByAlignmentGroup,
                                             boolean flagSufficientMigrants,
                                             MultiKeyMap<Object, List<Person>> migrantPoolByAlignmentGroup) {

        int indicatorError = 0;
        List<Region> regions = new LinkedList<>(Parameters.getCountryRegions());
        Collections.sort(regions);
        for (Region region : regions) {

            int targetNumber = (int) Math.round(Parameters.getPopulationProjections(gender, region, age, year) / scalingFactor);
            int simulatedNumber = personsByAlignmentGroup.get(gender, region, age).size();
            if (targetNumber < simulatedNumber) {
                // emigration or death

                // consistency checks
                if (indicatorError == 0) indicatorError = -1;
                if (flagSufficientMigrants && indicatorError == 1) {
                    throw new RuntimeException("Inconsistent treatment of population alignment across regions");
                }

                if (age < Parameters.ALIGN_MIN_AGE_ASSUME_DEATH) {
                    // simulate emigration

                    Iterator<Person> migrantPoolByAlignmentGroupIterator = migrantPoolByAlignmentGroup.get(gender, region, age).iterator();
                    while (targetNumber < simulatedNumber && migrantPoolByAlignmentGroupIterator.hasNext()) {

                        Person emigrant = migrantPoolByAlignmentGroupIterator.next();
                        BenefitUnit emigrantBU = emigrant.getBenefitUnit();
                        Set<Person> emigrants = emigrantBU.getMembers();

                        // update working references
                        for (Person person : emigrants) {

                            if (SampleExit.NotYet.equals(person.getSampleExit())) {

                                int ageHere = Math.min(person.getDemAge(), maxAlignAge);
                                Gender genderHere = person.getDemMaleFlag();
                                personsByAlignmentGroup.get(genderHere, region, ageHere).remove(person);
                                if (ageHere == age && person!=emigrant) {
                                    migrantPoolByAlignmentGroup.get(genderHere, region, age).remove(person);
                                }
                                person.setSampleExit(SampleExit.EmigrationAlignment);
                            }
                        }
                        migrantPoolByAlignmentGroupIterator.remove();
                        simulatedNumber --;
                    }
                }
                Iterator<Person> personIterator = personsByAlignmentGroup.get(gender, region, age).iterator();
                while (targetNumber < simulatedNumber && personIterator.hasNext()) {
                    // simulate death - may be of any age

                    Person candidate = personIterator.next();
                    BenefitUnit benefitUnit = candidate.getBenefitUnit();
                    if ( benefitUnit == null ) {
                        throw new RuntimeException("Missing benefit unit for candidate to kill in population alignment.");
                    }
                    if (canRemoveForPopulationAlignment(candidate, benefitUnit)) {

                        candidate.setSampleExit(SampleExit.DeathAlignment);

                        // update counters and references
                        personIterator.remove();
                        if (migrantPoolByAlignmentGroup.get(gender, region,age).contains(candidate)) {
                            migrantPoolByAlignmentGroup.get(gender, region,age).remove(candidate);
                        }
                        simulatedNumber --;
                    }
                }
            }
            if (targetNumber > simulatedNumber) {
                // simulate international immigration

                // consistency checks
                if (indicatorError == 0) indicatorError = 1;
                if (flagSufficientMigrants && indicatorError == -1) {
                    throw new RuntimeException("Inconsistent treatment of population alignment across regions");
                }

                List<Person> migrantPool = migrantPoolByAlignmentGroup.get(gender, region, age);
                for (Region region1 : regions) {
                    if (region1 != region) {
                        migrantPool.addAll(migrantPoolByAlignmentGroup.get(gender, region1, age));
                    }
                }
                Iterator<Person> migrantPoolIterator = migrantPool.iterator();
                while (targetNumber>simulatedNumber && migrantPoolIterator.hasNext()) {

                    Person immigrant = migrantPoolIterator.next();
                    Household newHousehold = new Household();
                    households.add(newHousehold);
                    BenefitUnit immigrantBU = cloneBenefitUnit(immigrant.getBenefitUnit(), newHousehold, SampleEntry.ImmigrationAlignment);
                    immigrantBU.setRegion(region);
                    inheritanceModule.recordAlignmentEntry(year, immigrantBU);

                    // update counters and references
                    for (Person person : immigrantBU.getMembers()) {

                        int ageHere = Math.min(person.getDemAge(), maxAlignAge);
                        Gender genderHere = person.getDemMaleFlag();
                        personsByAlignmentGroup.get(genderHere, region, ageHere).add(person);
                    }
                    simulatedNumber ++;
                }
            }
        }
    }


    /**********************************************************
     *
     * METHOD TO CLONE EXISTING HOUSEHOLD AND ADD TO SIMULATED POPULATION - used for population initialisation
     *
     *********************************************************/
    private void cloneHousehold(Household originalHousehold, SampleEntry sampleEntry) {

        Household newHousehold = new Household(originalHousehold, sampleEntry);
        households.add(newHousehold);
        if (originalHousehold.getBenefitUnits().isEmpty())
            throw new RuntimeException("problem identifying household benefit units to clone");
        Map<Long, Person> clonedHouseholdPersons = new HashMap<>();
        List<PendingParentLink> parentLinks = new ArrayList<>();
        for (BenefitUnit originalBenefitUnit : originalHousehold.getBenefitUnits()) {
            cloneBenefitUnit(originalBenefitUnit, newHousehold, sampleEntry, clonedHouseholdPersons, parentLinks);
        }
        remapClonedParentLinks(clonedHouseholdPersons, parentLinks);
        resetCloneWeights(newHousehold, useWeights);
    }

    static void resetCloneWeights(Household household, boolean useWeights) {
        if (!useWeights)
            household.resetWeights(1.0d);
    }


    /**********************************************************
     *
     * METHOD TO CLONE EXISTING BENEFIT UNIT AND ADD TO SIMULATED POPULATION - used for population alignment
     *
     *********************************************************/
    private BenefitUnit cloneBenefitUnit(BenefitUnit originalBenefitUnit, Household newHousehold, SampleEntry sampleEntry) {

        Map<Long, Person> clonedUnitPersons = new HashMap<>();
        List<PendingParentLink> parentLinks = new ArrayList<>();
        BenefitUnit result = cloneBenefitUnit(originalBenefitUnit, newHousehold, sampleEntry,
                clonedUnitPersons, parentLinks);
        remapClonedParentLinks(clonedUnitPersons, parentLinks);
        if (SampleEntry.ImmigrationAlignment.equals(sampleEntry))
            inheritanceModule.cloneBalances(clonedUnitPersons);
        return result;
    }

    private BenefitUnit cloneBenefitUnit(BenefitUnit originalBenefitUnit, Household newHousehold,
                                         SampleEntry sampleEntry, Map<Long, Person> clonedPersons,
                                         List<PendingParentLink> parentLinks) {

        // initialise objects

        long seed0 = SimulationEngine.getRnd().nextLong();
        long seed = (SampleEntry.ProcessedInputData.equals(sampleEntry) && !Parameters.multiRunMode) ? originalBenefitUnit.getSeed() : seed0;

        BenefitUnit newBenefitUnit = new BenefitUnit(originalBenefitUnit, seed, sampleEntry);
        newBenefitUnit.setHousehold(newHousehold);
        benefitUnits.add(newBenefitUnit);

        if (originalBenefitUnit.getMembers().isEmpty())
            throw new RuntimeException("problem identifying benefit unit members to clone");
        Set<Person> originalPersons = originalBenefitUnit.getMembers();
        for (Person originalPerson : originalPersons) {

            seed0 = SimulationEngine.getRnd().nextLong();
            seed = (SampleEntry.ProcessedInputData.equals(sampleEntry) && !Parameters.multiRunMode) ? originalPerson.getSeed() : seed0;
            Person newPerson = new Person(originalPerson, seed, sampleEntry);
            newPerson.setBenefitUnit(newBenefitUnit);
            persons.add(newPerson);
            clonedPersons.put(originalPerson.getId(), newPerson);
            parentLinks.add(new PendingParentLink(newPerson, originalPerson.getId(),
                    originalPerson.getIdMother(), originalPerson.getIdFather(), sampleEntry));
            if (SampleEntry.InputData.equals(sampleEntry))
                inheritanceClonesBySourceId.computeIfAbsent(originalPerson.getId(), ignored -> new ArrayList<>())
                        .add(newPerson);
        }

        // final clean-up
        for (Person person : newBenefitUnit.getMembers()) {
            person.cloneCleanup();
        }

        return newBenefitUnit;
    }

    private void remapClonedParentLinks(Map<Long, Person> clonedPersons, List<PendingParentLink> parentLinks) {
        for (PendingParentLink link : parentLinks) {
            if (SampleEntry.ProcessedInputData.equals(link.entry())) {
                // Cached clones retain their simulated IDs. A parent in
                // another household therefore retains the same ID as well.
                link.child().setParentIds(link.sourceMotherId(), link.sourceFatherId());
                continue;
            }
            Person mother = clonedPersons.get(link.sourceMotherId());
            Person father = clonedPersons.get(link.sourceFatherId());
            link.child().setParentIds(mother == null ? null : mother.getId(),
                    father == null ? null : father.getId());
            if (SampleEntry.ImmigrationAlignment.equals(link.entry())) {
                if (link.sourceMotherId() != null) {
                    if (mother == null) unresolvedImmigrantParentReferences++;
                    else validImmigrantParentReferences++;
                }
                if (link.sourceFatherId() != null) {
                    if (father == null) unresolvedImmigrantParentReferences++;
                    else validImmigrantParentReferences++;
                }
            }
            if (SampleEntry.InputData.equals(link.entry()) &&
                    (mother == null && link.sourceMotherId() != null ||
                            father == null && link.sourceFatherId() != null))
                pendingInheritanceParentLinks.add(link);
        }
    }

    private void resolveUnambiguousCrossHouseholdParents() {
        long resolvedAcrossHouseholds = 0;
        long unresolved = 0;
        for (PendingParentLink link : pendingInheritanceParentLinks) {
            Long motherId = link.child().getIdMother();
            Long fatherId = link.child().getIdFather();
            if (motherId == null && link.sourceMotherId() != null) {
                motherId = uniqueSourceCloneId(link.sourceChildId(), link.sourceMotherId());
                if (motherId == null) unresolved++; else resolvedAcrossHouseholds++;
            }
            if (fatherId == null && link.sourceFatherId() != null) {
                fatherId = uniqueSourceCloneId(link.sourceChildId(), link.sourceFatherId());
                if (fatherId == null) unresolved++; else resolvedAcrossHouseholds++;
            }
            link.child().setParentIds(motherId, fatherId);
        }
        Set<Long> simulatedIds = new HashSet<>();
        persons.forEach(person -> simulatedIds.add(person.getId()));
        long valid = 0;
        for (Person person : persons) {
            if (person.getIdMother() != null && simulatedIds.contains(person.getIdMother())) valid++;
            if (person.getIdFather() != null && simulatedIds.contains(person.getIdFather())) valid++;
        }
        inheritanceModule.setFamilyLinkAudit(new InheritanceModule.FamilyLinkAudit(
                startYear, valid, resolvedAcrossHouseholds, unresolved, 0, 0));
        System.out.println("Inheritance family links at load: " + valid + " valid parent references, " +
                resolvedAcrossHouseholds + " resolved across households, " + unresolved + " unresolved.");
        pendingInheritanceParentLinks.clear();
        inheritanceClonesBySourceId.clear();
    }

    private Long uniqueSourceCloneId(long sourceChildId, Long sourceParentId) {
        if (sourceParentId == null)
            return null;
        List<Person> children = inheritanceClonesBySourceId.get(sourceChildId);
        List<Person> parents = inheritanceClonesBySourceId.get(sourceParentId);
        if (children == null || children.size() != 1 || parents == null || parents.size() != 1)
            return null;
        return parents.getFirst().getId();
    }


    /**
     *
     * PROCESS - HEALTH ALIGNMENT OF SIMULATED POPULATION
     *
     */
    /*
    //TODO: The health alignment might have to be handled differently with continuous health
    private void healthAlignment() {

        for (Gender gender: Gender.values()) {
            for (int age = Parameters.MIN_AGE_TO_ALIGN_HEALTH; age <= Parameters.getFixedRetireAge(year, gender); age++) {

                //Target proportion
                double proportionWithBadHealth = ((Number)Parameters.getProbSick().get(gender, age)).doubleValue();

                //People to be aligned in gender-age specific cell
                Set<Person> personsWithGenderAndAge = new LinkedHashSet<Person>();
                for (Region region: Parameters.getCountryRegions()) {
                    personsWithGenderAndAge.addAll(personsByGenderRegionAndAge.get(gender,  region,  age));
                }

                //Align
                new ResamplingWeightedAlignment<Person>().align(
                        personsWithGenderAndAge,
                        null,
                        new AlignmentOutcomeClosure<Person>() {

                            @Override
                            public boolean getOutcome(Person agent) {
                                return agent.getHealthSelfRated() == 1.; //TODO: Check the new continuous health status
                            }

                            @Override
                            public void resample(Person agent) {
                                //Swap health status
                                if (agent.getHealthSelfRated() > 1.) {
                                    agent.setHealthSelfRated(1.);
                                } else {
                                    agent.setHealthSelfRated(3.); //TODO: What numerical value should correspond to "good" health?
                                }
                            }

                        },
                        proportionWithBadHealth
                );
            }
        }
    }
    */

    /*
     * unionMatchingSBAM implements a partnership matching method presented by Stephensen 2013.
     */

    int partnershipsCreated = 0;
    int malesUnmatched = 0;
    int femalesUnmatched = 0;

    private void unionMatchingSBAM() {

        int malesToBePartnered = 0;
        int femalesToBePartnered = 0;
        partnershipsCreated = 0;

        for (Person p : persons) {
            if (p.isToBePartnered() == true) {
                if (p.getDemMaleFlag().equals(Gender.Male)) malesToBePartnered++;
                else if (p.getDemMaleFlag().equals(Gender.Female)) femalesToBePartnered++;
            }
        }

//		System.out.println("Number of males to be partnered is " + malesToBePartnered + " , number of females to be partnered is " + femalesToBePartnered);

        /* If adjustZeroEntries = true, zero frequencies are set to a very small number (1.e-6) for combinations of types that theoretically could occur. This are unlikely to result in any actual matches,
         * as they are set to nearest integer, but allow the matches we are interested in to be adjusted. (One possibility is to introduce matching with probability equal to the frequency for such combinations).
         */
        boolean adjustZeroEntries = true;

        //1. Load distribution of partnerships observed in Excel using ExcelLoader from partnershipTypes2.xlsx file. Store a copy in partnershipTypesToAdjust, which is
        // a MultiKeyCoefficientMap - it has 2 string keys that identify a value. 1st key is person type, 2nd key is partner type, value is the number of partnerships between these types
        // observed in the data.
        MultiKeyCoefficientMap partnershipTypesToAdjustMap = Parameters.getPartnershipTypesFrequency().clone(); //Clone the original map loaded from Excel to adjust frequencies on a copy

        //Create a set of keys on which the types are defined: currently Gender, Region, Education, Age Group
        var keysMultiKeySet = new LinkedHashSet<MultiKey<Object>>();
        Set<String> keysStringSet = new LinkedHashSet<String>();
        for(Gender gender : Gender.values()) {

            for(Region region : Parameters.getCountryRegions()) {

                Set<Person> tmpPersonsSet = new LinkedHashSet<Person>();
                tmpPersonsSet.addAll(personsToMatch.get(gender).get(region)); //Using currently defined process for cohabitation, add all people who want to match to a set

                //The set of people who want to match can be further divided based on observables, e.g. we include Education. This must match the Excel file with frequencies, also in order of variables
                for (Education education : Education.values()) {

                    for(int ageGroup = 0; ageGroup <= 11; ageGroup++) {

                        Set<Person> tmpPersonsSet2 = new LinkedHashSet<Person>(); //Add to this set people from tmpPersonsSet selected on further observables
                        String tmpKeyString = gender + " " + region + " " + education + " " + ageGroup; //MultiKey defined above, but for most methods we use a composite String key instead as MultiKeyMap has a limit of keys
                        for (Person person : tmpPersonsSet) {

                            if (person.getEduHighestC4().equals(education) && person.getDemAgeGroup() == ageGroup) tmpPersonsSet2.add(person); //If education level matches add person to the set
                        }

                        personsToMatch2.put(tmpKeyString, tmpPersonsSet2); //Add a key and set of people to set of persons to match. Each key corresponds to a set of people of certain Gender, Region, and Education who want to match

                        //Now add the number of people to match for gender, region, education as target
                        double tmpTargetDouble = personsToMatch2.get(tmpKeyString).size();

                        //Create a set containing row keys of partnershipTypesToAdjust:
                        Set<String> tmpKeysStringSet = new LinkedHashSet<String>();
                        for (var tmpKeyMultiKey : partnershipTypesToAdjustMap.keySet()) {
                            String key0String = tmpKeyMultiKey.getKey(0).toString();
                            tmpKeysStringSet.add(key0String); //The only types not in the set should be those that don't have any matches in the data
                        }

                        if(tmpKeysStringSet.contains(tmpKeyString)) { //Check if the target is contained in frequencies from the data - if not, 0 entries cannot be adjusted anyway

                            partnershipTargetsByKey.put(tmpKeyString, tmpTargetDouble); //Update partnershipTargetByKey
                            var tmpKeyMultiKey = new MultiKey<Object>(gender, region, education, ageGroup);
                            keysMultiKeySet.add(tmpKeyMultiKey); //Add MultiKey to set of keys
                            keysStringSet.add(tmpKeyString);
                        }
                    }
                }
            }
        }

        //For sparse matrix with only few positive entries, convergence is not very good. One way to deal with it is to use very small numbers instead of 0 for matches that
        //theoretically could occur? (i.e. no same sex matches, and no cross-region matches) but were not observed in the data.
        if(adjustZeroEntries) {

            for (var key1 : keysMultiKeySet) { //For each row in the frequency matrix

                Gender gender1 = (Gender) key1.getKey(0);
                Region region1 = (Region) key1.getKey(1);
                Education education1 = (Education) key1.getKey(2);
                int ageGroup1 = (int) key1.getKey(3);
                String key1String = gender1 + " " + region1 + " " + education1 + " " + ageGroup1;
                // System.out.println();
                for(var key2 : keysMultiKeySet) { //For each column

                    Gender gender2 = (Gender) key2.getKey(0);
                    Region region2 = (Region) key2.getKey(1);
                    Education education2 = (Education) key2.getKey(2);
                    int ageGroup2 = (int) key2.getKey(3);
                    String key2String = gender2 + " " + region2 + " " + education2 + " " + ageGroup2;
                    if(partnershipTypesToAdjustMap.get(key1String, key2String) != null) { //Value present, do nothing

                    } else if(!key1String.equals(key2String))  { //Null value, if not the same type, set to small number

                        partnershipTypesToAdjustMap.put(key1String, key2String, 1.e-6);
                    }
                    //else {
                    //	partnershipTypesToAdjust.put(key1String, key2String, 0.); //Same sex and cross-region matches to have 0 frequency -> this is now handled in the matching closure, by not matching such couples
                    //}
                    // System.out.print(partnershipTypesToAdjust.get(key1String, key2String) + " ");
                }
            }
        }

        //Iterate as on a matrix until the cumulative difference between frequencies in partnershipTypesToAdjust and the targets from partnershipTargetsByKey is smaller than the specified precision:
        int tmpCountInt = 0;
        double errorDouble = Double.MAX_VALUE;
        double precisionDouble = 1.e-1;
        while ((errorDouble >= precisionDouble) && tmpCountInt < 10)  { //100 iteration should be enough for the algorithm to converge, but this can be relaxed

            errorDouble = 0.;

            //These maps will hold row and column sums (updated in each iteration)
            LinkedHashMap<String, Double> rowSumsMap = new LinkedHashMap<String, Double>();
            LinkedHashMap<String, Double> colSumsMap = new LinkedHashMap<String, Double>();

            //These maps will hold row and column multipliers (updated in each iteration, and defined as Target/Sum_of_frequencies)
            LinkedHashMap<String, Double> rowMprMap = new LinkedHashMap<String, Double>();
            LinkedHashMap<String, Double> colMprMap = new LinkedHashMap<String, Double>();

            //Instead of iterating through rows and columns, go through every element of the map and add to the row / col sum depending on key1 and key2
            //partnershipTypesToAdjust is a map, where key is a MultiKey with two values (Strings): first value identifies one type, second value identifies second type, value stores the frequency of matches.
            //Instead of iterating through rows and columns, can iterate through each cell of the map and add it to rowSum (and later on to colSum).
            for (var mapEntry : partnershipTypesToAdjustMap.entrySet()) {
                var tmpKeyMultiKey = mapEntry.getKey(); //Get MultiKey identifying each cell (mk.getKey(0) is row, mk.getKey(1) is column)
                var keyStr = tmpKeyMultiKey.getKey(0).toString();
                double tmpValueDouble = ((Number) mapEntry.getValue()).doubleValue();
                tmpValueDouble += rowSumsMap.getOrDefault(keyStr, 0.0);
                rowSumsMap.put(keyStr, tmpValueDouble);
            }
            //Get target by key and divide by row sum for that key to get row multiplier, same for column later on
            partnershipTargetsByKey.keySet().iterator().forEachRemaining(key -> rowMprMap.put(key, partnershipTargetsByKey.get(key)/rowSumsMap.get(key)));

            //After the first iteration, rowSum might = 0 which means division is undefined resulting in null rowMpr entry - adjust to 0 if that happens
            rowMprMap.keySet().iterator().forEachRemaining(key -> {

                if(rowMprMap.get(key).isNaN()) rowMprMap.put(key, 0.);
                if(rowMprMap.get(key).isInfinite()) rowMprMap.put(key, 0.);
            });

            //Now knowing the row multiplier, multiply entries in the frequency map (partnershipTypesToAdjust)
            var frequenciesIterator = partnershipTypesToAdjustMap.mapIterator();
            while (frequenciesIterator.hasNext()) {

                frequenciesIterator.next();
                var tmpKeyMultiKey = frequenciesIterator.getKey();
                double tmpValueDouble = ((Number) frequenciesIterator.getValue()).doubleValue();
                tmpValueDouble *= rowMprMap.get(tmpKeyMultiKey.getKey(0).toString());
                frequenciesIterator.setValue(tmpValueDouble);
            }

            //Have to repeat for columns:
            frequenciesIterator = partnershipTypesToAdjustMap.mapIterator();
            while (frequenciesIterator.hasNext()) {

                frequenciesIterator.next();
                var tmpKeyMultiKey = frequenciesIterator.getKey();
                double tmpValueDouble = 0.;
                if (colSumsMap.get(tmpKeyMultiKey.getKey(1).toString()) == null) {

                    tmpValueDouble = ((Number) frequenciesIterator.getValue()).doubleValue();
                } else {

                    tmpValueDouble = colSumsMap.get(tmpKeyMultiKey.getKey(1).toString()) + ((Number) frequenciesIterator.getValue()).doubleValue();
                }

                //To get column sums add value to a map where key1 is the key
                colSumsMap.put(tmpKeyMultiKey.getKey(1).toString(), tmpValueDouble);
            }

            partnershipTargetsByKey.keySet().iterator().forEachRemaining(key -> colMprMap.put(key, partnershipTargetsByKey.get(key)/colSumsMap.get(key)));

            //As for rows, make sure multipliers are defined
            colMprMap.keySet().iterator().forEachRemaining(key -> {

                if(colMprMap.get(key).isNaN()) colMprMap.put(key, 0.);
                if(colMprMap.get(key).isInfinite()) colMprMap.put(key, 0.);
            });

            //Now knowing the col multiplier, multiply entries in the map with frequencies
            frequenciesIterator = partnershipTypesToAdjustMap.mapIterator();
            while (frequenciesIterator.hasNext()) {

                frequenciesIterator.next();
                var tmpKeyMultiKey = frequenciesIterator.getKey();
                double tmpValueDouble = ((Number) frequenciesIterator.getValue()).doubleValue();
                tmpValueDouble *= colMprMap.get(tmpKeyMultiKey.getKey(1).toString());
                frequenciesIterator.setValue(tmpValueDouble);
            }

            //Calculate error as the cumulative difference between targets and row and column sums
            for (String key : partnershipTargetsByKey.keySet()) {

                errorDouble += Math.abs(partnershipTargetsByKey.get(key) - rowSumsMap.get(key));
                errorDouble += Math.abs(partnershipTargetsByKey.get(key) - colSumsMap.get(key));
            }

            // System.out.println("Error is " + error + " and iteration is " + tmpCount);
            // System.out.print(".");
            tmpCountInt++;
        }

        //Print out adjusted frequencies
        partnershipTypesToAdjustMap.keySet().iterator().forEachRemaining(key -> System.out.println(key + "=" + partnershipTypesToAdjustMap.get(key)));

        /*
         * Use matching method provided with JAS-mine:
         */
        var ism = new IterativeSimpleMatching<Person>();
        for(String key : keysStringSet) {

            for(String keyOther : keysStringSet) {

                //Get number of people that should be matched for key, keyOther combination
                int tmpTargetInt;
                if(partnershipTypesToAdjustMap.get(key, keyOther) != null) {

                    tmpTargetInt = (int) Math.round(((Number) partnershipTypesToAdjustMap.getValue(key, keyOther)).doubleValue());
                } else tmpTargetInt = 0;

                //Check if for the combination of key, keyOther matches should be formed:
                if (tmpTargetInt > 0) {

                    double initialSizeQ1Double = personsToMatch2.get(key).size(); //Number of people to match ("row")
                    Set<Person> unmatchedQ1Set = new LinkedHashSet<Person>(); //Empty set to store people to match
                    unmatchedQ1Set.addAll(personsToMatch2.get(key)); //Add people to match

//					unmatchedQ1.stream().iterator().forEachRemaining(persontodisp -> System.out.println("PID " + persontodisp.getKey().getId() + " HHID " + persontodisp.getHousehold().getKey().getId()));

//					System.out.println("Matching "+ initialSizeQ1 +"  persons from " + key + " to " + keyOther);

                    double initialSizeQ2Double = personsToMatch2.get(keyOther).size(); //Number of people to match with ("column")
                    Set<Person> unmatchedQ2FullSet = new HashSet<Person>(); // Empty set to store people to match with (note that HashSet does not preserve order, so we will sample at random from it)
                    unmatchedQ2FullSet.addAll(personsToMatch2.get(keyOther)); //Add people to match with
                    Set<Person> unmatchedQ2Set = new LinkedHashSet<Person>();

                    //Keep only the number of people in unmatchedQ2 that is equal to the adjusted number of matches to create from partnershipTypesToAdjust:
                    Iterator<Person> unmatchedQ2FullSetIterator = unmatchedQ2FullSet.iterator();
                    for(int n = 0; n < tmpTargetInt && unmatchedQ2FullSetIterator.hasNext(); n++) {

                        Person person = unmatchedQ2FullSetIterator.next();
                        unmatchedQ2Set.add(person);
                    }

                    /*
                    System.out.println("Currently matching " + key + " with " + keyOther + ". The target is " + tmpTarget + " and there are " + unmatchedQ1.size() +
                                        " people in Q1 and " + unmatchedQ2.size() + " in Q2. (Originally Q2 had " + unmatchedQ2full.size() + " people.");
                    unmatchedQ2.stream().iterator().forEachRemaining(persontodisp -> System.out.println("PID " + persontodisp.getKey().getId() + " HHID " + persontodisp.getHousehold().getKey().getId()));
                     */
                    //System.out.println("People in Q1 = " + unmatched.getFirst().size() + " People in Q2 = " + unmatched.getSecond().size());
                    ism.matching(
                            unmatchedQ1Set, null, null, unmatchedQ2Set, null,

                            //This closure calculates the score for potential couple
                            new MatchingScoreClosure<Person>() {
                                @Override
                                public Double getValue(Person male, Person female) {

                                    return cohabitInnov.nextDouble(); //Random matching score
                                }
                            },

                            new MatchingClosure<Person>() {
                                @Override
                                public void match(Person p1, Person p2) {

                                    //If two people have the same gender or different region, simply don't match and do nothing?
                                    if (p1.getDemMaleFlag().equals(p2.getDemMaleFlag()) || !p1.getRegion().equals(p2.getRegion())) {
                                        // throw new RuntimeException("Error - both parties to match have the same gender!");
                                    } else {

                                        p1.setDemPartnerNYear(1); //First year in partnership
                                        p2.setDemPartnerNYear(1);

                                        // update benefit unit and household
                                        p1.setupNewBenefitUnit(p2, true);
                                        p1.setToBePartnered(false);         //Probably could be removed
                                        p2.setToBePartnered(false);
                                        personsToMatch2.get(key).remove(p1); //Remove matched persons and keep everyone else in the matching queue
                                        personsToMatch2.get(keyOther).remove(p2);
                                        personsToMatch.get(p1.getDemMaleFlag()).get(p1.getRegion()).remove(p1);
                                        personsToMatch.get(p2.getDemMaleFlag()).get(p2.getRegion()).remove(p2);
                                        partnershipsCreated++;
                                    }
                                }
                            }
                    );
                }
            }

            Set<Person> unmatchedSet = new LinkedHashSet<>();
            unmatchedSet.addAll(personsToMatch2.get(key));
            for (Person unmatchedPerson : unmatchedSet) {

                if (unmatchedPerson.getDemMaleFlag().equals(Gender.Male)) malesUnmatched++;
                else if (unmatchedPerson.getDemMaleFlag().equals(Gender.Female)) femalesUnmatched++;
            }

            /*
            personsToMatch2.get(key).clear();
            for(Gender gender: Gender.values()) {
                for(Region region : Parameters.getCountryRegions()) {
                    personsToMatch.get(gender).get(region).clear();
                }
            }
             */
        }

        // System.out.println("Total over all years of unmatched males is " + malesUnmatched + " and females " + femalesUnmatched);
    }

    /**
     *
     * PROCESS - UNION MATCHING OF SIMULATED POPULATION
     * Matching Based On Earning Potential differential AND age differential
     * (option C in Lia & Matteo's document 'BenefitUnit formation')
     *
     */
    List<Pair<Person,Person>> matches = new ArrayList<>();


    /**
     *
     * @param alignmentRun If true, real unions will not be formed. Instead, flags will be set for individual to indicate those who would have formed a union.
     *
     */
    protected void unionMatching(boolean alignmentRun) {

        matches.clear();
        for (Region region : Parameters.getCountryRegions()) {

            Set<Person> unmatchedMales = new LinkedHashSet<>();
            Set<Person> unmatchedFemales = new LinkedHashSet<>();
            unmatchedMales.addAll(personsToMatch.get(Gender.Male).get(region));
            unmatchedFemales.addAll(personsToMatch.get(Gender.Female).get(region));
            Pair<Set<Person>, Set<Person>> unmatched = new Pair<>(unmatchedMales, unmatchedFemales);

            evalMatches(unmatched, alignmentRun);
        }
    }

    protected void unionMatchingNoRegion(boolean alignmentRun) {

        Set<Person> unmatchedMales = new LinkedHashSet<>();
        Set<Person> unmatchedFemales = new LinkedHashSet<>();
        for (Region region : Parameters.getCountryRegions()) {
            unmatchedMales.addAll(personsToMatch.get(Gender.Male).get(region));
            unmatchedFemales.addAll(personsToMatch.get(Gender.Female).get(region));
        }
        Pair<Set<Person>, Set<Person>> unmatched = new Pair<>(unmatchedMales, unmatchedFemales);

        evalMatches(unmatched, alignmentRun);

        if (!alignmentRun) {
            if (commentsOn) log.debug("Partnership matched");
        }
    }

    private void evalMatches(Pair<Set<Person>, Set<Person>> unmatched, boolean alignmentRun) {

        if (!unmatched.getFirst().isEmpty() && !unmatched.getSecond().isEmpty()) {

            UnionMatching unionMatching = new UnionMatching(unmatched, alignmentRun);
            unionMatching.evaluate("GM");
            List<Pair<Person,Person>> matchesHere = unionMatching.getMatches();
            for (Pair<Person,Person> match : matchesHere) {
                Person male = match.getFirst();
                Person female = match.getSecond();
                personsToMatch.get(male.getDemMaleFlag()).get(male.getRegion()).remove(male);
                for (Region region : Parameters.getCountryRegions()) {
                    personsToMatch.get(female.getDemMaleFlag()).get(region).remove(female);
                }
            }
            matches.addAll(matchesHere);
        }
    }


    /*
    Private helper method used to set up alignment for different occupancy types
     */
    private void activityAlignment(
            TimeSeriesVariable adjustmentMap, // map storing adjustment values used in the alignment process
            MultiKeyCoefficientMap coefficientMap, // map storing original labour supply utility regression coefficients
            String[] regressionCoefficientName, // name of regression coefficient to adjust
            OccupancyExtended occupancy, // benefit unit occupancy extended to allow all types used in labour supply module
            String occupancyLabel // displays the type of benefit unit to which adjustment is applied
    ) {
        // Start from the configured value for the current year.
        double utilityAdjustment = Parameters.getTimeSeriesValue(getYear(), adjustmentMap);
        System.out.println("Utility adjustment for " + occupancyLabel + " has started");

        // start timer
        Instant beforeRS2 = Instant.now();


        ActivityAlignmentV2 activityAlignment = new ActivityAlignmentV2(benefitUnits, coefficientMap, regressionCoefficientName, occupancy);
        // Use subgroup-specific bounds to reduce boundary-only solutions while keeping a single bounded search interval.
        double alignmentBound = Parameters.MAX_EMPLOYMENT_ALIGNMENT * 40 ;
        // Diagnostics probe only the actual bounded interval.
        final double epsFunction = 5.0E-3;
        activityAlignment.printDiagnostics(utilityAdjustment, alignmentBound, epsFunction);
        RootSearch2 search = getRootSearch2(utilityAdjustment, activityAlignment, 0.5, epsFunction, alignmentBound);
        // epsFunction tolerance is set to 0.5% seem to be sufficient

        System.out.println("=== Root Search Summary ===");
        System.out.println("Root found at: " + search.getTarget()[0]);
        System.out.println("Iterations: " + search.getIterationCount());
        System.out.println("Bound search diagnostics: " + search.getBoundSearchDiagnosticsSummary());
        if (search.getIterationCount() > 0) {
            for (RootSearch2.IterationInfo it : search.getIterationHistory()) {
                System.out.printf("Iter %3d | x=% .6f | f(x)=% .3e | step=% .3e | funcTol=%-5s | ordTol=%-5s%n",
                        it.getIteration(), it.getX(), it.getFx(), it.getStep(),
                        it.isFuncTolMet(), it.isOrdTolMet());
            }
        }

        // stop timer
        Instant afterRS2 = Instant.now();

        // display time to complete
        Duration durationTotalRS2 = Duration.between(beforeRS2, afterRS2);
        System.out.println("Utility adjustment for " + occupancyLabel + " completed in " +
                String.format("%.3f", (double)durationTotalRS2.toSeconds()/60.0) + " minutes");


        if (search.isTargetAltered()) {
            Parameters.putTimeSeriesValue(getYear(), search.getTarget()[0], adjustmentMap);
            System.out.println("Utility adjustment for " + occupancyLabel + " was " + search.getTarget()[0]);
        }
    }


    public void activityAlignmentSingleMales() {
        activityAlignment(
                TimeSeriesVariable.UtilityAdjustmentSingleMales,
                Parameters.getCoeffLabourSupplyUtilityMales(),
                new String[]{"AlignmentFixedCostMen"},
                OccupancyExtended.Single_Male,
                "single males"
        );
    }

    public void activityAlignmentSingleACMales() {
        activityAlignment(
                TimeSeriesVariable.UtilityAdjustmentACMales,
                Parameters.getCoeffLabourSupplyUtilityACMales(),
                new String[]{"AlignmentFixedCostMen"},
                OccupancyExtended.Male_AC,
                "single AC males"
        );
    }

    public void activityAlignmentSingleACFemales() {
        activityAlignment(
                TimeSeriesVariable.UtilityAdjustmentACFemales,
                Parameters.getCoeffLabourSupplyUtilityACFemales(),
                new String[]{"AlignmentFixedCostWomen"},
                OccupancyExtended.Female_AC,
                "single AC females"
        );
    }

    public void activityAlignmentSingleFemales() {
        activityAlignment(
                TimeSeriesVariable.UtilityAdjustmentSingleFemales,
                Parameters.getCoeffLabourSupplyUtilityFemales(),
                new String[]{"AlignmentFixedCostWomen"},
                OccupancyExtended.Single_Female,
                "single females"
        );
    }

    // single dep male-side
    public void activityAlignmentSingleDepMale() {
        activityAlignment(
                TimeSeriesVariable.UtilityAdjustmentSingleDepMen,
                Parameters.getCoeffLabourSupplyUtilitySingleDep(),
                new String[]{"AlignmentSingleDepMen"},
                OccupancyExtended.Single_DepMales,
                "single dependent (male only)"
        );
    }

    // single dep female-side
    public void activityAlignmentSingleDepFemale(){
        activityAlignment(
                TimeSeriesVariable.UtilityAdjustmentSingleDepWomen,
                Parameters.getCoeffLabourSupplyUtilitySingleDep(),
                new String[]{"AlignmentSingleDepWomen"},
                OccupancyExtended.Single_DepFemales,
                "single dependent (female only)"
        );
    }


    public void activityAlignmentCouples() {
        activityAlignment(
                TimeSeriesVariable.UtilityAdjustmentCouples,
                Parameters.getCoeffLabourSupplyUtilityCouples(),
                new String[]{"AlignmentFixedCostMen","AlignmentFixedCostWomen"},
                OccupancyExtended.Couple,
                "couples"
        );
    }

    private void partnershipAlignment() {
        if (getYear() > PARTNERSHIP_ALIGNMENT_END_YEAR) {
            lastPartnershipAdjustment = getFrozenPartnershipAdjustment();
            System.out.println("Partnership alignment skipped after " + PARTNERSHIP_ALIGNMENT_END_YEAR
                    + "; holding adjustment at " + lastPartnershipAdjustment);
            return;
        }

        // Instantiate alignment object
        PartnershipAlignment partnershipAlignment = new PartnershipAlignment(persons);

        // define limits of search algorithm
        double partnershipAdjustment = Parameters.getTimeSeriesValue(getYear(), TimeSeriesVariable.PartnershipAdjustment);
        double minVal = Math.max(-4.0, - partnershipAdjustment - 4.0);
        double maxVal = Math.min(4.0, - partnershipAdjustment + 4.0);

        // run search
        RootSearch search = getRootSearch(0.0, minVal, maxVal, partnershipAlignment, 0.0, 5.0E-3); // epsOrdinates and epsFunction determine the stopping condition for the search. For partnershipAlignment error term is the difference between target and observed share of partnered individuals.

        // check result
        //double val = partnershipAlignment.evaluate(search.getTarget());

        lastPartnershipAdjustment = search.getTarget()[0];
        // update and exit
        if (search.isTargetAltered()) {
            Parameters.setAlignmentValue(getYear(), search.getTarget()[0], AlignmentVariable.PartnershipAlignment); // If adjustment is altered from the initial value, update the map
            System.out.println("Partnership adjustment value was " + search.getTarget()[0]);
        }
    }

    @NotNull
    private static RootSearch getRootSearch(double initialAdjustment, IEvaluation alignmentClass, double epsOrdinates, double epsFunction, double modifier) {
        double minVal = initialAdjustment - modifier;
        double maxVal = initialAdjustment + modifier;
        return getRootSearch(initialAdjustment, minVal, maxVal, alignmentClass, epsOrdinates, epsFunction);
    }

    @NotNull
    private static RootSearch getRootSearch(double initialAdjustment, double minVal, double maxVal, IEvaluation alignmentClass, double epsOrdinates, double epsFunction) {
        double[] startVal = new double[] {initialAdjustment}; // Starting values for the adjustment
        double[] lowerBound = new double[] {minVal};
        double[] upperBound = new double[] {maxVal};
        RootSearch search = new RootSearch(lowerBound, upperBound, startVal, alignmentClass, epsOrdinates, epsFunction);
        search.evaluate();
        return search;
    }

    @NotNull
    private static RootSearch2 getRootSearch2(double initialAdjustment, IEvaluation alignmentClass, double epsOrdinates, double epsFunction, double modifier) {
        double minVal = initialAdjustment - modifier;
        double maxVal = initialAdjustment + modifier;
        return getRootSearch2(initialAdjustment, minVal, maxVal, alignmentClass, epsOrdinates, epsFunction);
    }

    @NotNull
    private static RootSearch2 getRootSearch2(double initialAdjustment, double minVal, double maxVal, IEvaluation alignmentClass, double epsOrdinates, double epsFunction) {
        double[] startVal = new double[] {initialAdjustment}; // Starting values for the adjustment
        double[] lowerBound = new double[] {minVal};
        double[] upperBound = new double[] {maxVal};
        RootSearch2 search = new RootSearch2(lowerBound, upperBound, startVal, alignmentClass, epsOrdinates, epsFunction);
        search.evaluate();
        return search;
    }


    /**
     *
     * PROCESS - ALIGN THE SHARE OF COHABITING INDIVIDUALS IN THE SIMULATED POPULATION
     *
     */
    private void considerCohabitationAlignment() {

        //Create a list of individuals who are allowed to enter a partnership for whom alignment should be performed
        int numPersonsWhoCanBePartnered = 0;
        int numPersonsToBePartnered = 0;
        ArrayList<Person> personsWhoCanBePartnered = new ArrayList<>();
        for (Person person : persons) {
            if (person.getDemAge() >= Parameters.MIN_AGE_COHABITATION && person.getPartner() == null) {
                numPersonsWhoCanBePartnered++;
                personsWhoCanBePartnered.add(person);
                if (person.isToBePartnered()) {
                    numPersonsToBePartnered++;
                }
            }
        }

        int targetNumberToBePartnered = (int) ( (double) numPersonsWhoCanBePartnered * 0.3); // - numPersonsToBePartnered;

        if ((targetNumberToBePartnered - numPersonsToBePartnered) > 0) {
            new ResamplingAlignment<Person>().align(
                    personsWhoCanBePartnered,
                    null,
                    new AlignmentOutcomeClosure<Person>() {
                        @Override
                        public boolean getOutcome(Person agent) {
                            return agent.isToBePartnered();
                        }

                        @Override
                        public void resample(Person agent) {
                            agent.setToBePartnered(true);
                            personsToMatch.get(agent.getDemMaleFlag()).get(agent.getBenefitUnit().getRegion()).add(agent);
                        }
                    },
                    targetNumberToBePartnered);
        }
    }


    /**
     *
     * PROCESS - ALIGN THE SHARE OF STUDENTS IN THE SIMULATED POPULATION
     *
     */
    private void inSchoolAlignment() {
        if (getYear() > IN_SCHOOL_ALIGNMENT_END_YEAR) {
            lastInSchoolAdjustment = getFrozenInSchoolAdjustment();
            System.out.println("InSchool alignment skipped after " + IN_SCHOOL_ALIGNMENT_END_YEAR
                    + "; holding adjustment at " + lastInSchoolAdjustment);
            return;
        }

        InSchoolAlignment inSchoolAlignment = new InSchoolAlignment(persons);
        double inSchoolAdjustment;
        // Warm-start from the previously solved year to stabilise/accelerate yearly root search.
        if (getYear() > startYear) {
            inSchoolAdjustment = Parameters.getTimeSeriesValue(getYear() - 1, TimeSeriesVariable.InSchoolAdjustment);
        } else {
            inSchoolAdjustment = Parameters.getTimeSeriesValue(getYear(), TimeSeriesVariable.InSchoolAdjustment);
        }
        final double epsOrdinates = 0.0;
        final double epsFunction = 5.0E-3;
        final double initialBound = 20.0;
        final double tightSideBound = 5.0;
        final double maxDirectionalExpansion = 100.0;
        final int maxAttempts = 6;

        System.out.println("InSchool adjustment has started");
        double minVal = inSchoolAdjustment - initialBound;
        double maxVal = inSchoolAdjustment + initialBound;
        RootSearch search = getRootSearch(inSchoolAdjustment, minVal, maxVal, inSchoolAlignment, epsOrdinates, epsFunction);

        int attempts = 1;
        while (!search.isBracketed() && attempts < maxAttempts) {
            Double fL = search.getLowerEvalFx();
            Double fU = search.getUpperEvalFx();
            if (fL == null || fU == null) {
                break;
            }

            if (fL < 0.0 && fU < 0.0) {
                // Simulated share remains too high on both bounds; move search strongly to negative side.
                double currentNegSpan = inSchoolAdjustment - minVal;
                double nextNegSpan = Math.min(maxDirectionalExpansion, Math.max(initialBound, 2.0 * currentNegSpan));
                minVal = inSchoolAdjustment - nextNegSpan;
                maxVal = inSchoolAdjustment + tightSideBound;
            } else if (fL > 0.0 && fU > 0.0) {
                // Simulated share remains too low on both bounds; move search strongly to positive side.
                double currentPosSpan = maxVal - inSchoolAdjustment;
                double nextPosSpan = Math.min(maxDirectionalExpansion, Math.max(initialBound, 2.0 * currentPosSpan));
                minVal = inSchoolAdjustment - tightSideBound;
                maxVal = inSchoolAdjustment + nextPosSpan;
            } else {
                break;
            }

            attempts++;
            search = getRootSearch(inSchoolAdjustment, minVal, maxVal, inSchoolAlignment, epsOrdinates, epsFunction);
        }

        RootSearch.IterationInfo first = search.getIterationHistory().isEmpty() ? null : search.getIterationHistory().get(0);
        double target = inSchoolAlignment.getTargetStudentShare();
        System.out.println("=== InSchool alignment diagnostics ===");
        System.out.println("Population size: " + persons.size());
        System.out.println("Target share: " + target);
        System.out.println("Search bounds used: [" + minVal + ", " + maxVal + "] after " + attempts + " attempt(s)");
        if (first != null) {
            double f0 = first.getFx();
            System.out.println("Diag adj=" + inSchoolAdjustment
                    + " | simulated=" + (target - f0)
                    + " | f(x)=" + f0);
        }
        if (search.getLowerEvalFx() != null && search.getUpperEvalFx() != null) {
            double fL = search.getLowerEvalFx();
            double fU = search.getUpperEvalFx();
            double simL = target - fL;
            double simU = target - fU;
            System.out.println("Diag adj=" + search.getLowerEvalX() + " | simulated=" + simL + " | f(x)=" + fL);
            System.out.println("Diag adj=" + search.getUpperEvalX() + " | simulated=" + simU + " | f(x)=" + fU);
            double minSimulated = Math.min(simL, simU);
            double maxSimulated = Math.max(simL, simU);
            if (target < minSimulated || target > maxSimulated) {
                System.out.println("Target out of tested range: target=" + target
                        + ", simulatedMin=" + minSimulated
                        + ", simulatedMax=" + maxSimulated);
            } else {
                System.out.println("Target within tested range: target=" + target
                        + ", simulatedMin=" + minSimulated
                        + ", simulatedMax=" + maxSimulated);
            }
        } else {
            System.out.println("Bound probes not required (initial point already within tolerance).");
        }

        System.out.println("=== Root Search Summary ===");
        System.out.println("Root found at: " + search.getTarget()[0]);
        System.out.println("Target altered: " + search.isTargetAltered());
        System.out.println("Iterations: " + search.getIterationCount());
        for (RootSearch.IterationInfo it : search.getIterationHistory()) {
            System.out.printf("Iter %3d | x=% .6f | f(x)=% .3e | step=% .3e | funcTol=%-5s | ordTol=%-5s%n",
                    it.getIteration(), it.getX(), it.getFx(), it.getStep(),
                    it.isFuncTolMet(), it.isOrdTolMet());
        }

        lastInSchoolAdjustment = search.getTarget()[0];
        // Always persist the solved value for the current year so the InSchool process (which runs next in the
        // schedule and reads timeseries[year] via getInSchoolAdjustment) applies exactly this adjustment.
        Parameters.putTimeSeriesValue(getYear(), search.getTarget()[0], TimeSeriesVariable.InSchoolAdjustment);
        System.out.println("InSchool adjustment value was " + search.getTarget()[0]);
    }


    /**
     *
     * PROCESS - ALIGN THE SHARE OF RETIRED PERSONS AGED MIN_AGE_TO_RETIRE OR OLDER IN THE SIMULATED POPULATION
     *
     * Searches for the shift to the R1a/R1b probit index at which the expected retired share (RetirementAlignment)
     * meets the target in alignment_targets_retirement.xlsx, and stores it in the RetirementAdjustment time series,
     * which the Retirement process reads next in the schedule.
     *
     */
    private void retirementAlignment() {
        if (getYear() > RETIREMENT_ALIGNMENT_END_YEAR) {
            lastRetirementAdjustment = getFrozenRetirementAdjustment();
            System.out.println("Retirement alignment skipped after " + RETIREMENT_ALIGNMENT_END_YEAR
                    + "; holding adjustment at " + lastRetirementAdjustment);
            return;
        }

        RetirementAlignment retirementAlignment = new RetirementAlignment(persons);

        // Warm-start from the previously solved year to stabilise/accelerate yearly root search.
        double retirementAdjustment;
        if (getYear() > startYear) {
            retirementAdjustment = Parameters.getTimeSeriesValue(getYear() - 1, TimeSeriesVariable.RetirementAdjustment);
        } else {
            retirementAdjustment = Parameters.getTimeSeriesValue(getYear(), TimeSeriesVariable.RetirementAdjustment);
        }
        RootSearch search = getRootSearch(retirementAdjustment, retirementAlignment, 1.0E-6, 1.0E-6, Parameters.RETIREMENT_ALIGNMENT_BOUND);
        if (search.isTargetAltered() && !search.isBracketed()) {
            System.out.println("WARNING: retirement alignment target " + retirementAlignment.getTargetRetiredShare()
                    + " not reached within +/-" + Parameters.RETIREMENT_ALIGNMENT_BOUND + " of " + retirementAdjustment
                    + " (target minus expected share " + search.getLowerEvalFx() + " at " + search.getLowerEvalX()
                    + ", " + search.getUpperEvalFx() + " at " + search.getUpperEvalX() + "); using the closer bound");
        }

        // update and exit: always persist the solved value for the current year, as the Retirement process (which runs
        // next in the schedule and reads timeseries[year] via getRetirementAdjustment) applies exactly this adjustment
        lastRetirementAdjustment = search.getTarget()[0];
        Parameters.putTimeSeriesValue(getYear(), search.getTarget()[0], TimeSeriesVariable.RetirementAdjustment);
        System.out.println("Retirement adjustment value was " + search.getTarget()[0]
                + " (target retired share " + retirementAlignment.getTargetRetiredShare() + ")");
    }


    /**
     * PROCESS - FERTILITY ALIGNMENT OF SIMULATED POPULATION
     *
     * Process aligns to period fertility rate. This ensures "sensible" numbers of children per simulated woman
     * Population alignment is at the end of the simulated schedule, which ensures that population aggregates
     * match official estimates.
     */
    private void fertilityAlignment() {
        if (getYear() > FERTILITY_ALIGNMENT_END_YEAR) {
            lastFertilityAdjustment = getFrozenFertilityAdjustment();
            System.out.println("Fertility alignment skipped after " + FERTILITY_ALIGNMENT_END_YEAR
                    + "; holding adjustment at " + lastFertilityAdjustment);
            return;
        }

        // Instantiate alignment object
        FertilityAlignment fertilityAlignment = new FertilityAlignment(persons);

        // define limits of search algorithm
        double fertilityAdjustment = Parameters.getTimeSeriesValue(getYear(), TimeSeriesVariable.FertilityAdjustment);
        double minVal = Math.max(-4.0, - fertilityAdjustment - 4.0);
        double maxVal = Math.min(4.0, - fertilityAdjustment + 4.0);

        // run search
        RootSearch search = getRootSearch(0.0, minVal, maxVal, fertilityAlignment, 0.0, 5.0E-3); // epsOrdinates and epsFunction determine the stopping condition for the search. For partnershipAlignment error term is the difference between target and observed share of partnered individuals.

        lastFertilityAdjustment = search.getTarget()[0];
        // update and exit
        if (search.isTargetAltered()) {
            Parameters.setAlignmentValue(getYear(), search.getTarget()[0], AlignmentVariable.FertilityAlignment); // If adjustment is altered from the initial value, update the map
            System.out.println("Fertility adjustment value was " + search.getTarget()[0]);
        }
    }


    /**
     *
     * UPDATE MODEL PARAMETERS TO REFLECT YEAR
     *
     */
    private void updateParameters() {

        counterErrorH1a = 0;
//		Parameters.updateProbSick(year);		//Make any adjustments to the sickness probability profile by age depending on retirement age
//		Parameters.updateUnemploymentRate(year);
    }


    /**
     *
     * REPORT ELAPSED TIME TO LOG
     *
     */
    private void printElapsedTime() {
        log.debug("Year: " + year + ", Elapsed time: " + (System.currentTimeMillis() - elapsedTime0)/1000. + " seconds.");
    }

    private void taxDatabaseUpdate() {

        System.out.println("Updating country reference for tax database");

        Connection conn = null;
        try {
            if (isFirstRun) {

                Class.forName("org.h2.Driver");
                conn = DriverManager.getConnection("jdbc:h2:file:" + RunDatabasePath + ";TRACE_LEVEL_FILE=0;TRACE_LEVEL_SYSTEM_OUT=0;AUTO_SERVER=TRUE", "sa", "");
                TaxDonorDataParser.updateDefaultDonorTables(conn, country);
            }
        }
        catch(ClassNotFoundException|SQLException e){
            throw new RuntimeException("SQL Exception thrown! " + e.getMessage());
        } finally {
            try {
                if (conn != null) { conn.close(); }
            } catch (SQLException e) {
                e.printStackTrace();
            }
        }
    }


    private void inputDatabaseInteraction() {

        Connection conn = null;
        Statement stat = null;
        try {
            Class.forName("org.h2.Driver");
            System.out.println("Reading from database at " + RunDatabasePath);
            try {
                conn = DriverManager.getConnection("jdbc:h2:"+ RunDatabasePath + ";TRACE_LEVEL_FILE=0;TRACE_LEVEL_SYSTEM_OUT=0;AUTO_SERVER=TRUE", "sa", "");
            }
            catch (SQLException e) {
                log.info(e.getMessage());
                throw new RuntimeException("SQL Exception! " + e.getMessage());
            }

            //If user chooses start year that is higher than the last available initial population, last available population should be used but with uprated monetary values
            boolean uprateInitialPopulation = (startYear > Parameters.getMaxStartYear());

            stat = conn.createStatement();

            System.out.println("Database connection established");
            if (isFirstRun) {
                //Create database tables to be used in simulation from country and year specific tables
                String[] tableNamesInitial = new String[]{"HOUSEHOLD", "BENEFITUNIT", "PERSON"};
                for (String tableName : tableNamesInitial) {
                    stat.execute("DROP TABLE IF EXISTS " + tableName + " CASCADE");
                    int year;
                    if (uprateInitialPopulation) {
                        year = Parameters.getMaxStartYear(); // Load the last available initial population from all available in tables of the database
                    } else {
                        year = startYear; // Load the country-year specific initial population from all available in tables of the database
                    }
                    stat.execute("CREATE TABLE " + tableName + " AS SELECT * FROM " + tableName + "_" + country + "_" + year);
                    System.out.println("Completed reading from " + tableName + "_" + country + "_" + year);
                }
            }

            initialHoursWorkedWeekly = new LinkedHashMap<Long, Double>();

            //Add hours from initial population which is now different than donor
            String query2 = "SELECT ID, " + Parameters.HOURS_WORKED_WEEKLY + " FROM PERSON";
            ResultSet rs2 = stat.executeQuery(query2);
            while (rs2.next()) {
                initialHoursWorkedWeekly.put(rs2.getLong("ID"), rs2.getDouble(Parameters.HOURS_WORKED_WEEKLY));
            }

            //If start year is higher than the last available population, calculate the uprating factor and apply it to the monetary values in the database:
            if (uprateInitialPopulation & isFirstRun) {
                double upratingFactor =
                        Parameters.getTimeSeriesIndex(startYear, UpratingCase.ModelInitialise) /
                                Parameters.getTimeSeriesIndex(Parameters.getMaxStartYear(), UpratingCase.ModelInitialise);
                if (!Double.isFinite(upratingFactor) || upratingFactor <= 0.0)
                    throw new IllegalStateException("Invalid initial population uprating factor: " + upratingFactor);
                String[] asinhIncomes = {"yNonBenPersGrossMonth", "yMiscPersGrossMonth", "yCapitalPersMonth",
                        "yPensPersGrossMonth", "yEmpPersGrossMonth"};
                uprateAsinhColumns(stat, "PERSON", upratingFactor, asinhIncomes);
                // These columns were added to later initial-population schemas.  Keep older
                // populations usable when they are not present in the copied PERSON table.
                uprateAsinhColumnsIfPresent(stat, "PERSON", upratingFactor,
                        "yNonBenParentsGrossMonth", "yCapitalPersMonthL1", "yPensPersGrossMonthL1",
                        "yEmpPersGrossMonthL1");
                uprateLevelColumns(stat, "PERSON", upratingFactor, "labWageHrly", "careFormalX");
                uprateLevelColumns(stat, "BENEFITUNIT", upratingFactor, "yDispMonth", "wealthTotValue", "wealthPensValue",
                        "wealthPrptyValue", "wealthMortgageDebtValue", "wealthUnsecuredDebtLowValue", "wealthUnsecuredDebtHighValue");
                uprateLevelColumnsIfPresent(stat, "BENEFITUNIT", upratingFactor, "yNonBenBuGrossMonth");
                stat.execute("UPDATE HOUSEHOLD SET SIMULATION_TIME = " + startYear);
                stat.execute("UPDATE BENEFITUNIT SET SIMULATION_TIME = " + startYear + ", HHTIME = " + startYear);
                stat.execute("UPDATE PERSON SET SIMULATION_TIME = " + startYear + ", BUTIME = " + startYear + ", SYSTEM_YEAR = " + startYear);
                System.out.println("Completed uprating initial population tables");
            }
        }
        catch(ClassNotFoundException|SQLException e){
            if(e instanceof ClassNotFoundException) {
                log.debug( "ERROR: Class not found: " + e.getMessage() + "\nCheck that the input.h2.db "
                        + "exists in the input folder.  If not, unzip the input.h2.zip file and store the resulting "
                        + "input.h2.db in the input folder!\n");
            } else {
                log.debug("SQL Exception thrown: " + e.getMessage());
                throw new RuntimeException("SQL Exception thrown! " + e.getMessage());
//	    			throw new RuntimeException("SQL Exception thrown! " + e.getMessage());
            }
        } finally {
            try {
                if (stat != null) { stat.close(); }
                if (conn != null) { conn.close(); }
            } catch (SQLException e) {
                log.debug("SQL Exception thrown: " + e.getMessage());
                e.printStackTrace();
            }
        }
    }

    private static void uprateLevelColumns(Statement stat, String table, double factor, String... columns) throws SQLException {
        for (String column : columns) {
            stat.execute("ALTER TABLE " + table + " ALTER COLUMN " + column + " DOUBLE PRECISION");
            stat.execute("UPDATE " + table + " SET " + column + " = " + column + " * " + factor + " WHERE " + column + " <> -9");
        }
    }

    private static void uprateAsinhColumns(Statement stat, String table, double factor, String... columns) throws SQLException {
        for (String column : columns) {
            stat.execute("ALTER TABLE " + table + " ALTER COLUMN " + column + " DOUBLE PRECISION");
            String value = "(SINH(" + column + ") * " + factor + ")";
            stat.execute("UPDATE " + table + " SET " + column + " = SIGN(" + value + ") * LN(ABS(" + value
                    + ") + SQRT(POWER(" + value + ", 2) + 1)) WHERE " + column + " <> -9");
        }
    }

    private static void uprateAsinhColumnsIfPresent(Statement stat, String table, double factor, String... columns) throws SQLException {
        for (String column : columns) {
            if (columnExists(stat, table, column)) {
                uprateAsinhColumns(stat, table, factor, column);
            }
        }
    }

    private static void uprateLevelColumnsIfPresent(Statement stat, String table, double factor, String... columns) throws SQLException {
        for (String column : columns) {
            if (columnExists(stat, table, column)) {
                uprateLevelColumns(stat, table, factor, column);
            }
        }
    }

    private static boolean columnExists(Statement stat, String table, String column) throws SQLException {
        try (ResultSet resultSet = stat.getConnection().getMetaData().getColumns(
                null, null, table.toUpperCase(Locale.ROOT), column.toUpperCase(Locale.ROOT))) {
            return resultSet.next();
        }
    }


    //----------------------------------------------------------
    //
    //	CREATE INPUT POPULATION FROM INPUT DATABASE DATA
    //
    //----------------------------------------------------------

    /**
     * Note that this method makes minimal assumptions on the input database data.  It does NOT assume the data
     * is from UKMOD data files.  This makes the simulation very flexible with regards to input database data,
     * but it does mean that the method is not optimised for speed.
     *
     */
    private void createInitialPopulationDataStructures() {

        // initialisations
        System.out.println("Creating population structures");
        persons = new LinkedHashSet<Person>();
        benefitUnits = new LinkedHashSet<BenefitUnit>();
        households = new LinkedHashSet<Household>(); //Also initialise set of families to which benefitUnits belong

        double aggregatePersonsWeight = 0.;            //Aggregate Weight of simulated individuals (a weighted sum of the simulated individuals)
        double aggregateHouseholdsWeight = 0.;        //Aggregate Weight of simulated benefitUnits (a weighted sum of the simulated households)

        //TODO: Slight differences between otherwise identical simulations arise when loading "processed" vs "unprocessed" data (distinguished by the if statement below)
        Processed processed = PersistPopulation ? getProcessed() : null;
        if (processed!=null) {

            List<Household> households = new ArrayList<>(processed.getHouseholds());
            if (households.isEmpty())
                throw new RuntimeException("No households in processed set");
            System.out.println("Found processed dataset - preparing for simulation");
            inheritanceModule.restorePopulationLineage(processed.getInheritanceLineage(),
                    processed.getPersons());

            // update counters and augment attributes
            long householdIdCounter = 1L, benefitUnitIdCounter = 1L, personIdCounter = 1L;
            for ( Household originalHousehold : households) {
                if (originalHousehold.getId() > householdIdCounter)
                    householdIdCounter = originalHousehold.getId();
                for (BenefitUnit benefitUnit : originalHousehold.getBenefitUnits()) {
                    if (benefitUnit.getId() > benefitUnitIdCounter)
                        benefitUnitIdCounter = benefitUnit.getId();
                    wealthModule.prepareBenefitUnit(benefitUnit);
                    for (Person person : benefitUnit.getMembers()) {
                        if (person.getId() > personIdCounter)
                            personIdCounter = person.getId();
                        person.setAdditionalFieldsInInitialPopulation();
                    }
                    benefitUnit.initializeFields();
                }
                cloneHousehold(originalHousehold, SampleEntry.ProcessedInputData);
            }
            Household.setHouseholdIdCounter(householdIdCounter+1);
            BenefitUnit.setBenefitUnitIdCounter(benefitUnitIdCounter+1);
            Person.setPersonIdCounter(personIdCounter+1);
        } else {

            StopWatch stopwatch = new StopWatch();
            stopwatch.start();

            System.out.println("Initialising input dataset for assumed start year");
            inputDatabaseInteraction();
            System.out.println("Completed initialising input dataset");
            System.out.println("Loading survey data for starting population");
            log.info("Loading survey data for starting population");
            List<Household> inputHouseholdList = loadStartingPopulation();
            inheritanceModule.indexSourceFamilies(inputHouseholdList);
            System.out.println("completed loading survey data for starting population");
            log.info("completed loading survey data for starting population");

            if (!useWeights) {
                // Expand population, sample, and remove weights

                System.out.println("Will expand the initial population to " + popSize + " individuals, each of whom has an equal weight.");

                // Approach to resampling considered here is designed to allow for surveys that over-sample some population
                // subgroups. In this case you may have many similar observations in the sample all with low survey weights
                // so that replicating by a factor adjustment on weight of each observation may result in none of the
                // observations being included in the simulated sample (unless the simulated sample was very large).
                List<Household> householdList1 = new LinkedList<>();
                List<Household> householdList2 = new LinkedList<>();
                Double minWeight = null;
                for (Household household : inputHouseholdList) {
                    double hhweight = household.getWeight();
                    boolean hasChild = false;
                    initialiseLoadedHousehold(household);
                    for (BenefitUnit benefitUnit : household.getBenefitUnits())
                        for (Person person : benefitUnit.getMembers())
                            if (person.getDemAge()<Parameters.AGE_TO_BECOME_RESPONSIBLE)
                                hasChild = true;
                    if (ignoreTargetsAtPopulationLoad || hasChild)
                        householdList1.add(household);
                    else
                        householdList2.add(household);
                    if (hhweight>0.1 && (minWeight == null || hhweight < minWeight))
                        minWeight = hhweight;
                }
                double replicationFactor = 1.0 / minWeight;    // ensures each sampled household represented at least 1 time in list

                List<Household> householdList1Deweighted = new LinkedList<>();
                for (Household household : householdList1) {

                    int numberOfClones = (int) Math.round(household.getWeight() * replicationFactor);
                    for (int ii=0; ii<numberOfClones; ii++) {
                        householdList1Deweighted.add(household);
                    }
                }
                List<Household> householdList2Deweighted = new LinkedList<>();
                for (Household household : householdList2) {

                    int numberOfClones = (int) Math.round(household.getWeight() * replicationFactor);
                    for (int ii=0; ii<numberOfClones; ii++) {
                        householdList2Deweighted.add(household);
                    }
                }

                Collections.shuffle(householdList1Deweighted, initialiseInnov1);
                Collections.shuffle(householdList2Deweighted, initialiseInnov2);
                InitialPopulationFilter filter;
                if (!ignoreTargetsAtPopulationLoad)
                    filter = new InitialPopulationFilter(popSize, startYear, maxAge);
                else
                    filter = new InitialPopulationFilter();
                boolean flagSearch1 = true, flagConsiderRegion = true;
                int counter = 0;
                while (persons.size() < (int)((double)popSize*0.999)) {

                    counter++;
                    int populationLag = persons.size();

                    if (flagSearch1)
                        searchForClones(householdList1Deweighted, flagConsiderRegion, filter);
                    else
                        searchForClones(householdList2Deweighted, flagConsiderRegion, filter);

                    if (!ignoreTargetsAtPopulationLoad) {
                        // reporting

                        if (flagSearch1 && flagConsiderRegion)
                            System.out.println("Resampling child households with region: iteration " + counter + " for population size " + persons.size());
                        else if (flagSearch1 && !flagConsiderRegion)
                            System.out.println("Resampling child households without region: iteration " + counter + " for population size " + persons.size());
                        else if (!flagSearch1 && flagConsiderRegion)
                            System.out.println("Resampling adult households with region: iteration " + counter + " for population size " + persons.size());
                        else
                            System.out.println("Resampling adult households without region: iteration " + counter + " for population size " + persons.size());
                    }

                    // consider next iteration
                    int increment = persons.size() - populationLag;
                    if (increment < 50 || ((double)increment/(double)popSize) < 0.005) {
                        // switch search strategy
                        if (flagConsiderRegion)
                            flagConsiderRegion = false;
                        else if (flagSearch1) {
                            flagSearch1 = false;
                            flagConsiderRegion = true;
                        } else
                           break;
                    }
                }
                //filter.getRemainingVacancies();
            } else {
                // Use population weights, but still run the same initialization and
                // copy constructors as the unweighted branch. The copy constructors
                // provide fallbacks for transient lags while retaining survey weights.
                for (Household household : inputHouseholdList) {
                    initialiseLoadedHousehold(household);
                    cloneHousehold(household, SampleEntry.InputData);
                }
            }

            stopwatch.stop();
            System.out.println("Time elapsed " + stopwatch.getTime()/1000 + " seconds");
        }

        if (processed == null)
            resolveUnambiguousCrossHouseholdParents();

        if (lifetimeIncomeImpute) {

            String outputPath = "./output/" + getEngine().getCurrentExperiment().runId;
            ManagerLifetimeIncomes.imputeProfiles(log, persons, lifetimeIncomeTemplates, lifetimeIncomeWriteToCSV, outputPath);
        }

        if (Parameters.projectNonPensionWealth) {
            // HW2c residual reconstruction uses the same common income ranks
            // that are assigned immediately before housing projection later.
            wealthModule.assignMortgageIncomeQuintiles(benefitUnits);
        }
        wealthModule.initializePopulation(benefitUnits);

        // Save only newly compiled input data. The wealth module deliberately
        // reconstructs its transient state whenever population data load.
        if (processed == null && PersistPopulation) {
            System.out.println("Saving compiled input data for future reference");
            persistProcessed();
        }

        // finalise
        System.out.println("Number of simulated individuals (persons.size()) is " + persons.size() + " living in " + benefitUnits.size() + " simulated benefitUnits.");
        initialHoursWorkedWeekly = null;
        System.gc();
    }

    private void initialiseLoadedHousehold(Household household) {
        for (BenefitUnit benefitUnit : household.getBenefitUnits()) {
            wealthModule.prepareBenefitUnit(benefitUnit);
            for (Person person : benefitUnit.getMembers())
                person.setAdditionalFieldsInInitialPopulation();
            benefitUnit.initializeFields();
        }
    }

    private void searchForClones(List<Household> householdList, boolean flagConsiderRegion, InitialPopulationFilter filter) {

        for (Household originalHousehold : householdList) {

            if (flagConsiderRegion) {
                if (ignoreTargetsAtPopulationLoad || filter.evaluate(originalHousehold)) {
                    cloneHousehold(originalHousehold, SampleEntry.InputData);
                }
            } else {
                for (Region region : Parameters.getCountryRegions()) {
                    if (ignoreTargetsAtPopulationLoad || filter.evaluate(originalHousehold, region)) {
                        cloneHousehold(originalHousehold, SampleEntry.InputData);
                    }
                }
            }
            if (persons.size() >= popSize) break;
        }
    }

    //Requires Labour Market to be initialised and UKMOD policy scenario for start year to be specified, hence it is called after creating the Labour Market object
    private void initialisePotentialEarningsByWageEquationAndEmployerSocialInsurance() {
        for(Person person: persons) {
            person.initialisePotentialHourlyEarnings();    //XXX: We override the initialisation of persons' earnings using the estimated wage equation (this may be necessary to ensure the proportional change in unit labour cost is not ridiculously large ~10^100, due to discrepancy between the earnings data in the input database population and the estimated earnings from the wage equation of Bargain et al.  Only once the current discrepancy is fixed (hopefully using our own wage equation), can we start to re-initialise using values in the input data).
        }
    }

    // initialise attributes used to manage partnership matching
    private void createDataStructuresForPartnershipMatching() {

        personsToMatch = new LinkedHashMap<>();
        for (Gender gender: Gender.values()) {
            personsToMatch.put(gender, new LinkedHashMap<>());
            for (Region region: Region.values()) {
                personsToMatch.get(gender).put(region, new LinkedHashSet<>());
            }
        }
        personsToMatch2 = new LinkedHashMap<>();
        for (Gender gender : Gender.values()) {
            for (Region region : Region.values()) {
                for(Education education: Education.values()) {
                    for(int ageGroup = 0; ageGroup <= 6; ageGroup++) { //Age groups with numerical values are created in Person class setAdditionalFieldsInInitialPopulation() method and must match Excel partnershipTypes2.xlsx file.
                        String tmpKey = gender + " " + region + " " + education + " " + ageGroup;
                        personsToMatch2.put(tmpKey, new LinkedHashSet<>());
                    }
                }
            }
        }

        // For SBAM matching, initial targets:
        partnershipTargetsByGenderAndRegion = MultiKeyMap.multiKeyMap(new LinkedMap<>());
        for (Gender gender : Gender.values()) {
            for (Region region : Parameters.getCountryRegions()) {
                double tmpTarget = personsToMatch.get(gender).get(region).size();
                partnershipTargetsByGenderAndRegion.put(gender, region, tmpTarget);
            }
        }
        partnershipTargetsByKey = new LinkedHashMap<>();
    }

    // ---------------------------------------------------------------------
    // Access methods
    // ---------------------------------------------------------------------

    private void configureMacroModel() {
        boolean useDsge = mm_macroModel.usesDsge();
        boolean useRamsey = mm_macroModel.usesRamseyTrend();

        // The GUI warns about inactive settings and retains them for switching modes.
        // Configuration files and command-line runs must specify compatible settings.
        if (!macroModeFromGui && !useDsge && hasDsgeShockScenario()) {
            throw new IllegalArgumentException("mm_dsgeShockScenario requires a DSGE macro model mode");
        }
        if (!macroModeFromGui && !useRamsey && (hasRamseyScenario() || hasCustomRamseyFeedback())) {
            throw new IllegalArgumentException("Ramsey scenario and feedback settings require a Ramsey macro model mode");
        }

        macroManager.setEnabled(usesMacroWages());
        macroManager.setUseDsge(useDsge);
        macroManager.setUseRamseyTrend(useRamsey);
        macroManager.setMacroBundleDir(macroBundleDirForRun());
        macroManager.setDsgeShockScenario(useDsge ? mm_dsgeShockScenario : "");
        macroManager.setRamseyScenario(useRamsey ? mm_ramseyScenario : "");
        macroManager.setPathRecordingEnabled(mm_useMacroPathRecorder);
        macroManager.setRecorderOnlyMode(mm_useMacroPathRecorder && !usesMacroWages());
        macroManager.setLogMacroState(mm_macroLogging.logsState());
        macroManager.setVerboseMacroLogging(mm_macroLogging.isVerbose());
        int referenceYear = useRamsey ? mm_ramseyFeedbackReferenceYear : 0;
        MacroModelManager.requireFeedbackReferenceYearInsideRun(referenceYear, startYear, endYear);
        macroManager.setRamseyFeedbackPersistence(useRamsey ? mm_ramseyFeedbackPersistence : 1.0);
        macroManager.setRamseyFeedbackReferenceYear(referenceYear);
    }

    private String macroBundleDirForRun() {
        if (macroModeFromGui && usesMacroWages() && country == Country.UK
                && (mm_macroBundleDir == null || mm_macroBundleDir.isBlank())) {
            return Path.of(Parameters.getInputDirectory(), "MacroModel", startYear + "q1").toString();
        }
        return mm_macroBundleDir;
    }

    public boolean hasDsgeShockScenario() {
        return mm_dsgeShockScenario != null && !mm_dsgeShockScenario.isBlank();
    }

    public boolean hasRamseyScenario() {
        return mm_ramseyScenario != null && !mm_ramseyScenario.isBlank();
    }

    public boolean hasCustomRamseyFeedback() {
        return mm_ramseyFeedbackPersistence != 1.0 || mm_ramseyFeedbackReferenceYear != 0;
    }

    public MacroModelMode getMacroModelMode() {
        return mm_macroModel;
    }

    public void setMacroModelMode(MacroModelMode mode) {
        mm_macroModel = mode;
        macroModeFromGui = false;
    }

    public void setMacroModelModeFromGui(MacroModelMode mode) {
        mm_macroModel = mode;
        macroModeFromGui = true;
    }

    public void setMacroBundleDir(String directory) {
        mm_macroBundleDir = directory;
    }

    public void setDsgeShockScenario(String scenario) {
        mm_dsgeShockScenario = scenario;
    }

    public boolean isMacroPathRecordingEnabled() {
        return mm_useMacroPathRecorder;
    }

    boolean usesMacroWages() {
        return mm_macroModel.isOn();
    }

    int wageGrowthRegressorYear() {
        // Ramsey supplies the trend from handoff onward, including in retrospective runs.
        return mm_macroModel.usesRamseyTrend() ? startYear : year;
    }

    /**
     * Real earnings index for donor matching. A Ramsey run replaces the external trend
     * from the handoff. The DSGE-only mode adds its cycle to the external trend.
     * Only the current year's macro adjustment is available during a labour choice.
     */
    public double getTaxDonorWageIndex(int simYear) {
        if (!usesMacroWages() || simYear != year || simYear <= startYear) {
            return Parameters.getTimeSeriesIndex(simYear, UpratingCase.Earnings);
        }
        double baseIndex = Parameters.getTimeSeriesIndex(wageGrowthRegressorYear(), UpratingCase.Earnings);
        return baseIndex * (1.0 + macroManager.getWageDeviation() / 100.0);
    }

    public Integer getStartYear() {
        return startYear;
    }

    public Set<Person> getPersons() {
        return persons;
    }

    public Set<BenefitUnit> getBenefitUnits() {
        return benefitUnits;
    }

    public Set<Household> getHouseholds() {
        return households;
    }

    public Integer getEndYear() { return endYear; }

    public Integer getMaxAge() { return maxAge; }

    public void setMaxAge(Integer maxAge) { this.maxAge = maxAge; }

    public Person getPerson(Long id) {

        for (Person person : persons) {
            if ((person.getKey() != null) && (person.getKey().getId() == id))
                return person;
        }
        throw new RuntimeException("Person with id " + id + " is not present!");
    }

    public Country getCountry() {
        return country;
    }

    public void setCountry(Country country) {
        this.country = country;
    }

    public boolean getProjectMortality() { return projectMortality; }

    public void setProjectMortality(boolean projectMortality) { this.projectMortality = projectMortality; }

    public boolean getProjectFormalChildcare() { return projectFormalChildcare; }
    public void setProjectFormalChildcare(boolean projectFormalChildcare) { this.projectFormalChildcare = projectFormalChildcare; }
    public boolean getDonorPoolAveraging() { return donorPoolAveraging; }
    public void setDonorPoolAveraging(boolean val) { donorPoolAveraging = val; }
    public boolean getTaxDonorUpratingByWage() { return taxDonorUpratingByWage; }
    public void setTaxDonorUpratingByWage(boolean val) { taxDonorUpratingByWage = val; }

    public Integer getPopSize() {
        return popSize;
    }

    public void setPopSize(Integer popSize) {
        this.popSize = popSize;
    }

    public int getYear() {
        return year;
    }

//	public Integer getMinRetireAgeMales() {
//		return minRetireAgeMales;
//	}
//
//	public Integer getMinRetireAgeFemales() {
//		return minRetireAgeFemales;
//	}
//
//	public void setMinRetireAgeFemales(Integer minRetireAgeFemales) {
//		this.minRetireAgeFemales = minRetireAgeFemales;
//	}
//
//	public void setMinRetireAgeMales(Integer minRetireAgeMales) {
//		this.minRetireAgeMales = minRetireAgeMales;
//	}
//
//	public int getMinRetireAge(Gender gender) {
//		if(gender.equals(Gender.Female)) {
//			return minRetireAgeFemales;
//		} else {
//			return minRetireAgeMales;
//		}
//	}

//	public Integer getMaxRetireAgeMales() {
//		return maxRetireAgeMales;
//	}
//
//	public void setMaxRetireAgeMales(Integer maxRetireAgeMales) {
//		this.maxRetireAgeMales = maxRetireAgeMales;
//	}

//	public Integer getMaxRetireAgeFemales() {
//		return maxRetireAgeFemales;
//	}
//
//	public void setMaxRetireAgeFemales(Integer maxRetireAgeFemales) {
//		this.maxRetireAgeFemales = maxRetireAgeFemales;
//	}
//
//	public int getMaxRetireAge(Gender gender) {
//		if(gender.equals(Gender.Female)) {
//			return maxRetireAgeFemales;
//		} else {
//			return maxRetireAgeMales;
//		}
//	}

    public void setStartYear(Integer startYear) {
        if (Objects.equals(this.startYear, startYear)) {
            this.startYear = startYear;
            return;
        }
        this.startYear = startYear;
        if (startYear != null) {
            refreshEconomicTimeSeriesStartValues();
        }
    }

    public void setEndYear(Integer endYear) {
        this.endYear = endYear;
    }

    public Integer getTimeTrendStopsIn() {
        return timeTrendStopsIn;
    }

    public Integer getTimeTrendStopsInMonetaryProcesses() {
        return timeTrendStopsInMonetaryProcesses;
    }

    public boolean isFixTimeTrend() {
        return fixTimeTrend;
    }

    public void setFixTimeTrend(boolean fixTimeTrend) {
        this.fixTimeTrend = fixTimeTrend;
    }

    public void setTimeTrendStopsIn(Integer timeTrendStopsIn) {
        this.timeTrendStopsIn = timeTrendStopsIn;
    }

    public Boolean getFixRandomSeed() {
        return fixRandomSeed;
    }

    public void setFixRandomSeed(Boolean fixRandomSeed) {
        this.fixRandomSeed = fixRandomSeed;
    }

    public Long getRandomSeedIfFixed() {
        return randomSeedIfFixed;
    }

    public void setRandomSeedIfFixed(Long randomSeedIfFixed) {
        this.randomSeedIfFixed = randomSeedIfFixed;
    }

    public void setInterestRateInnov(double innov) {
        interestRateInnov = innov;
    }

    public void setDisposableIncomeFromLabourInnov(double innov) {
        disposableIncomeFromLabourInnov = innov;
    }

    public Double getSavingRate() {
        return savingRate;
    }

    public void setSavingRate(Double savingRate) {
        this.savingRate = savingRate;
    }

    public Map<Gender, LinkedHashMap<Region, Set<Person>>> getPersonsToMatch() {
        return personsToMatch;
    }

    public int getNumberOfSimulatedPersons() {
        return persons.size();
    }

    public int getNumberOfSimulatedHouseholds() {
        return benefitUnits.size();
    }

    public int getPopulationProjectionByAge0_18() {
        return getPopulationProjectionByAge(0,18);
    }

    public int getPopulationProjectionByAge0() {
        return getPopulationProjectionByAge(0,0);
    }

    public int getPopulationProjectionByAge2_10() {
        return getPopulationProjectionByAge(2,10);
    }

    public int getPopulationProjectionByAge19_25() {
        return getPopulationProjectionByAge(19,25);
    }

    public int getPopulationProjectionByAge40_59() {
        return getPopulationProjectionByAge(40,59);
    }

    public int getPopulationProjectionByAge60_79() {
        return getPopulationProjectionByAge(60,79);
    }

    public int getPopulationProjectionByAge80_100() {
        return getPopulationProjectionByAge(80,100);
    }

    public int getPopulationProjectionByAge(int startAge, int endAge) {
        double numberOfPeople = 0.;
        for (Gender gender : Gender.values()) {
            for (Region region : Parameters.getCountryRegions()) {
                for (int age = startAge; age <= endAge; age++) {
                    numberOfPeople += Parameters.getPopulationProjections(gender, region, age, year);
                }
            }
        }
        int numberOfPeopleScaled = (int) Math.round(numberOfPeople / scalingFactor);
        return numberOfPeopleScaled;
    }

    public double getWeightedNumberOfPersons() {
        double sum = 0.;
        for(Person person : persons) {
            if(!useWeights) { //If not using weights everyone has weight 1 multiplied by scaling factor
                sum += person.getWeight() * scalingFactor;
            } else { //If using weights
                sum += person.getWeight();
            }
        }
        return sum;
    }

    public double getWeightedNumberOfHouseholds() {
        double sum = 0.;
        for(BenefitUnit house: benefitUnits) {

            if(!useWeights) { //If not using weights everyone has weight 1 multiplied by scaling factor
                sum += house.getWeight() * scalingFactor;
            } else { //If using weights
                sum += house.getWeight();
            }
        }
        return sum;
    }

    public double getWeightedNumberOfHouseholds80minus() {
        double sum = 0.;
        for(BenefitUnit house: benefitUnits) {

            int maleAge = 0;
            int femaleAge = 0;
            if (house.getMale() != null) {
                if(house.getFemale() != null) {
                    maleAge = house.getMale().getDemAge();
                    femaleAge = house.getFemale().getDemAge();
                } else {
                    maleAge = house.getMale().getDemAge();
                }
            } else {
                femaleAge = house.getFemale().getDemAge();
            }


            if (Math.max(maleAge, femaleAge) <= 80 && Math.min(maleAge, femaleAge) >= 0) {
                if(!useWeights) { //If not using weights everyone has weight 1 multiplied by scaling factor
                    sum += house.getWeight() * scalingFactor;
                } else { //If using weights
                    sum += house.getWeight();
                }
            }
        }
        return sum;
    }

    //	public Integer getAgeNonWorkPeopleRetire() {
//		return ageNonWorkPeopleRetire;
//	}
//
//	public void setAgeNonWorkPeopleRetire(Integer ageNonWorkPeopleRetire) {
//		this.ageNonWorkPeopleRetire = ageNonWorkPeopleRetire;
//	}

    public Map<Long, Double> getInitialHoursWorkedWeekly() {
        return initialHoursWorkedWeekly;
    }

//	public boolean isRefreshInputDatabase() {
//		return refreshInputDatabase;
//	}
//
//	public void setRefreshInputDatabase(boolean refreshInputDatabase) {
//		this.refreshInputDatabase = refreshInputDatabase;
//	}

    public boolean isInitialisePotentialEarningsFromDatabase() {
        return initialisePotentialEarningsFromDatabase;
    }

    public void setInitialisePotentialEarningsFromDatabase(boolean initialisePotentialEarningsFromDatabase) {
        this.initialisePotentialEarningsFromDatabase = initialisePotentialEarningsFromDatabase;
    }


    public LabourMarket getLabourMarket() {
        return labourMarket;
    }

    public boolean isUseWeights() {
        return useWeights;
    }

    public void setUseWeights(boolean useWeights) {
        this.useWeights = useWeights;
    }

    public WealthModule getWealthModule() {
        return wealthModule;
    }


    public UnionMatchingMethod getUnionMatchingMethod() {
        return unionMatchingMethod;
    }

    public void setUnionMatchingMethod(String value) {
        this.unionMatchingMethod = (value == null || value.isBlank())
                ? UnionMatchingMethod.ParametricNoRegion
                : UnionMatchingMethod.valueOf(value);
    }

    public void setUnionMatchingMethod(UnionMatchingMethod unionMatchingMethod) {
        this.unionMatchingMethod = unionMatchingMethod == null
                ? UnionMatchingMethod.ParametricNoRegion
                : unionMatchingMethod;
    }

    public boolean isAlignFertility() {
        return alignFertility;
    }


    public void setAlignFertility(boolean alignFertility) {
        this.alignFertility = alignFertility;
    }

    public void setSaveImperfectTaxDBMatches(boolean flag) {
        saveImperfectTaxDBMatches = flag;
    }

    public void setAlignPopulation(boolean flag) {
        alignPopulation = flag;
    }

    public Integer getPopulationAlignmentEndYear() {
        return POPULATION_ALIGNMENT_END_YEAR;
    }

    public Integer getPOPULATION_ALIGNMENT_END_YEAR() {
        return POPULATION_ALIGNMENT_END_YEAR;
    }

    public void setPopulationAlignmentEndYear(Integer year) {
        POPULATION_ALIGNMENT_END_YEAR = year;
    }

    public void setPOPULATION_ALIGNMENT_END_YEAR(Integer year) {
        POPULATION_ALIGNMENT_END_YEAR = year;
    }

    public void setBequestSyntheticRecipientCount(int count) {
        bequestSyntheticRecipientCount = count;
        inheritanceModule.setSyntheticRecipientCount(count);
    }

    public InheritanceModule getInheritanceModule() {
        return inheritanceModule;
    }

    public void setAlignCohabitation(boolean flag) {
        alignCohabitation = flag;
    }

    public Integer getFertilityAlignmentEndYear() {
        return FERTILITY_ALIGNMENT_END_YEAR;
    }

    public Integer getFERTILITY_ALIGNMENT_END_YEAR() {
        return FERTILITY_ALIGNMENT_END_YEAR;
    }

    public void setFertilityAlignmentEndYear(Integer year) {
        FERTILITY_ALIGNMENT_END_YEAR = year;
    }

    public void setFERTILITY_ALIGNMENT_END_YEAR(Integer year) {
        FERTILITY_ALIGNMENT_END_YEAR = year;
    }

    public Integer getInSchoolAlignmentEndYear() {
        return IN_SCHOOL_ALIGNMENT_END_YEAR;
    }

    public Integer getIN_SCHOOL_ALIGNMENT_END_YEAR() {
        return IN_SCHOOL_ALIGNMENT_END_YEAR;
    }

    public void setInSchoolAlignmentEndYear(Integer year) {
        IN_SCHOOL_ALIGNMENT_END_YEAR = year;
    }

    public void setIN_SCHOOL_ALIGNMENT_END_YEAR(Integer year) {
        IN_SCHOOL_ALIGNMENT_END_YEAR = year;
    }

    public Integer getCohabitationAlignmentEndYear() {
        return PARTNERSHIP_ALIGNMENT_END_YEAR;
    }

    public Integer getPARTNERSHIP_ALIGNMENT_END_YEAR() {
        return PARTNERSHIP_ALIGNMENT_END_YEAR;
    }

    public void setCohabitationAlignmentEndYear(Integer year) {
        PARTNERSHIP_ALIGNMENT_END_YEAR = year;
    }

    public void setPARTNERSHIP_ALIGNMENT_END_YEAR(Integer year) {
        PARTNERSHIP_ALIGNMENT_END_YEAR = year;
    }

    public void setAlignInSchool(boolean flag) {
        alignInSchool = flag;
    }

    public boolean isAlignInSchool() { return alignInSchool;    }

    public void setAlignRetirement(boolean flag) {
        alignRetirement = flag;
    }

    public Integer getRetirementAlignmentEndYear() {
        return RETIREMENT_ALIGNMENT_END_YEAR;
    }

    public Integer getRETIREMENT_ALIGNMENT_END_YEAR() {
        return RETIREMENT_ALIGNMENT_END_YEAR;
    }

    public void setRetirementAlignmentEndYear(Integer year) {
        RETIREMENT_ALIGNMENT_END_YEAR = year;
    }

    public void setRETIREMENT_ALIGNMENT_END_YEAR(Integer year) {
        RETIREMENT_ALIGNMENT_END_YEAR = year;
    }

    public boolean isAlignRetirement() { return alignRetirement; }

    public boolean isAlignPopulation() { return alignPopulation; }

    public Integer getEmploymentAlignmentEndYear() {
        return EMPLOYMENT_ALIGNMENT_END_YEAR;
    }

    public Integer getEMPLOYMENT_ALIGNMENT_END_YEAR() {
        return EMPLOYMENT_ALIGNMENT_END_YEAR;
    }

    public void setEmploymentAlignmentEndYear(Integer year) {
        EMPLOYMENT_ALIGNMENT_END_YEAR = year;
    }

    public void setEMPLOYMENT_ALIGNMENT_END_YEAR(Integer year) {
        EMPLOYMENT_ALIGNMENT_END_YEAR = year;
    }

    public void setAlignEmployment(boolean flag) {
        alignEmployment = flag;
    }

    public Double getGdp() { return gdp; }
    public void setGdp(Double gdp) { this.gdp = gdp; }

    public Double getInflation() { return inflation; }
    public void setInflation(Double inflation) { this.inflation = inflation; }

    public Double getWageGrowth() { return wageGrowth; }
    public void setWageGrowth(Double wageGrowth) { this.wageGrowth = wageGrowth; }

    public Double getSavingReturns() { return savingReturns; }
    public void setSavingReturns(Double savingReturns) { this.savingReturns = savingReturns; }

    public Double getDebtCostLow() { return debtCostLow; }
    public void setDebtCostLow(Double debtCostLow) { this.debtCostLow = debtCostLow; }

    public Double getDebtCostHigh() { return debtCostHigh; }
    public void setDebtCostHigh(Double debtCostHigh) { this.debtCostHigh = debtCostHigh; }

    public Double getCarerHourlyWage() { return carerHourlyWage; }
    public void setCarerHourlyWage(Double carerHourlyWage) { this.carerHourlyWage = carerHourlyWage; }

    public Double getPensionReturns() { return pensionReturns; }
    public void setPensionReturns(Double pensionReturns) { this.pensionReturns = pensionReturns; }

    public Double getHousingReturns() { return housingReturns; }
    public void setHousingReturns(Double housingReturns) { this.housingReturns = housingReturns; }

    public Double getMortgageRates() { return mortgageRates; }
    public void setMortgageRates(Double mortgageRates) { this.mortgageRates = mortgageRates; }

    public boolean isEnableIntertemporalOptimisations() { return enableIntertemporalOptimisations; }

    public double getInSchoolAdjustment() {
        if (!alignInSchool) {
            return 0.0;
        }
        if (year > IN_SCHOOL_ALIGNMENT_END_YEAR) {
            return getFrozenInSchoolAdjustment();
        }
        return Parameters.getTimeSeriesValue(year, TimeSeriesVariable.InSchoolAdjustment);
    }

    private double getFrozenInSchoolAdjustment() {
        if (lastInSchoolAdjustment == null) {
            lastInSchoolAdjustment = Parameters.getTimeSeriesValue(IN_SCHOOL_ALIGNMENT_END_YEAR, TimeSeriesVariable.InSchoolAdjustment);
        }
        return lastInSchoolAdjustment;
    }

    public double getRetirementAdjustment() {
        return getRetirementAdjustment(year);
    }

    /**
     * Shift to the R1a/R1b probit index applied by the Retirement process: 0 unless retirement alignment is on; the
     * value solved for the year up to RETIREMENT_ALIGNMENT_END_YEAR; and the value of that last year afterwards.
     */
    public double getRetirementAdjustment(int year) {
        if (!alignRetirement) {
            return 0.0;
        }
        if (year > RETIREMENT_ALIGNMENT_END_YEAR) {
            return getFrozenRetirementAdjustment();
        }
        return Parameters.getTimeSeriesValue(year, TimeSeriesVariable.RetirementAdjustment);
    }

    private double getFrozenRetirementAdjustment() {
        if (lastRetirementAdjustment == null) {
            lastRetirementAdjustment = Parameters.getTimeSeriesValue(RETIREMENT_ALIGNMENT_END_YEAR, TimeSeriesVariable.RetirementAdjustment);
        }
        return lastRetirementAdjustment;
    }

    public double getPartnershipAdjustment() {
        return getPartnershipAdjustment(year);
    }

    public double getPartnershipAdjustment(int year) {
        if (!alignCohabitation) {
            return 0.0;
        }
        if (year > PARTNERSHIP_ALIGNMENT_END_YEAR) {
            return getFrozenPartnershipAdjustment();
        }
        return Parameters.getAlignmentValue(year, AlignmentVariable.PartnershipAlignment);
    }

    private double getFrozenPartnershipAdjustment() {
        if (lastPartnershipAdjustment == null) {
            // Alignment maps are created from the selected start year.  A run
            // beginning after the alignment window therefore has no 2023 key;
            // in that case there is no previously estimated adjustment to
            // carry forward and the neutral adjustment is the correct value.
            lastPartnershipAdjustment = Parameters.partnershipAlignAdjustment
                    .getOrDefault(PARTNERSHIP_ALIGNMENT_END_YEAR, 0.0);
        }
        return lastPartnershipAdjustment;
    }

    public double getFertilityAdjustment() {
        return getFertilityAdjustment(year);
    }

    public double getFertilityAdjustment(int year) {
        if (!alignFertility) {
            return 0.0;
        }
        if (year > FERTILITY_ALIGNMENT_END_YEAR) {
            return getFrozenFertilityAdjustment();
        }
        return Parameters.getAlignmentValue(year, AlignmentVariable.FertilityAlignment);
    }

    private double getFrozenFertilityAdjustment() {
        if (lastFertilityAdjustment == null) {
            lastFertilityAdjustment = Parameters.getAlignmentValue(FERTILITY_ALIGNMENT_END_YEAR, AlignmentVariable.FertilityAlignment);
        }
        return lastFertilityAdjustment;
    }

    public void setYear(int year) {
        this.year = year;
    }

    public boolean getProjectSocialCare() { return projectSocialCare; }
    public void setProjectSocialCare(boolean projectSocialCare) {
        this.projectSocialCare = projectSocialCare;
    }

    public boolean getEnableIntertemporalOptimisations() {
        return enableIntertemporalOptimisations;
    }

    public void setEnableIntertemporalOptimisations(boolean enableIntertemporalOptimisations) {
        this.enableIntertemporalOptimisations = enableIntertemporalOptimisations;
    }

    public boolean getUseSavedBehaviour() { return useSavedBehaviour; }

    public void setUseSavedBehaviour(boolean useSavedBehaviour) {
        this.useSavedBehaviour = useSavedBehaviour;
    }

    public String getReadGrid() { return readGrid; }

    public void setReadGrid(String readGrid) {
        this.readGrid = readGrid;
    }

    public int getEmploymentOptionsOfPrincipalWorker() { return employmentOptionsOfPrincipalWorker; }

    public void setEmploymentOptionsOfPrincipalWorker(int employmentOptionsOfPrincipalWorker) {
        this.employmentOptionsOfPrincipalWorker = employmentOptionsOfPrincipalWorker;
    }

    public int getEmploymentOptionsOfSecondaryWorker() { return employmentOptionsOfSecondaryWorker; }

    public void setEmploymentOptionsOfSecondaryWorker(int employmentOptionsOfSecondaryWorker) {
        this.employmentOptionsOfSecondaryWorker = employmentOptionsOfSecondaryWorker;
    }

    public boolean getResponsesToHealth() { return responsesToHealth; }

    public void setResponsesToHealth(boolean responsesToHealth) {
        this.responsesToHealth = responsesToHealth;
    }

    public boolean getResponsesToDisability() { return responsesToDisability; }

    public void setResponsesToDisability(boolean responsesToDisability) {
        this.responsesToDisability = responsesToDisability;
    }

    public int getMinAgeForPoorHealth() { return minAgeForPoorHealth; }

    public void setMinAgeForPoorHealth(int minAgeForPoorHealth) {
        this.minAgeForPoorHealth = minAgeForPoorHealth;
    }

    public double getScalingFactor() {
        return scalingFactor;
    }


    public boolean getResponsesToEducation() { return responsesToEducation; }

    public void setResponsesToEducation(boolean responsesToEducation) {
        this.responsesToEducation = responsesToEducation;
    }


    public boolean getResponsesToRegion() { return responsesToRegion; }

    public void setResponsesToRegion(boolean responsesToRegion) {
        this.responsesToRegion = responsesToRegion;
    }

    public boolean getFlagDefaultToTimeSeriesAverages() { return flagDefaultToTimeSeriesAverages; }
    public void setFlagDefaultToTimeSeriesAverages(boolean val) { flagDefaultToTimeSeriesAverages = val; }
    public boolean getResponsesToLowWageOffer() { return responsesToLowWageOffer; }
    public void setResponsesToLowWageOffer(boolean val) { responsesToLowWageOffer = val; }
    public boolean getResponsesToRetirement() { return responsesToRetirement;}
    public void setResponsesToRetirement(boolean val) { responsesToRetirement = val;}
    public boolean getResponsesToPension() { return responsesToPension;}
    public void setResponsesToPension(boolean val) { responsesToPension = val;}

    public Map<String, Double> getPolicyNameIncomeMedianMap() {
        return policyNameIncomeMedianMap;
    }

    /*
    policyNameIncomeMedianMap is calculated before the first year is simulated and therefore contains non-uprated gross income values.
    This is then uprated in this method, before being used in BenefitUnit to decide if a ratio or imputation of disposable income should be used.
     */
    public Double getUpratedMedianIncomeForCurrentYear() {
        String policyName = Parameters.getUKMODpolicyForThisYear(year);
        Double value = policyNameIncomeMedianMap.get(policyName) * (double) Parameters.upratingFactorsMap.get(year, policyName);
        return value;
    }

    public boolean isLabourMarketCovid19On() {
        return labourMarketCovid19On;
    }

    public void setLabourMarketCovid19On(boolean labourMarketCovid19On) {
        this.labourMarketCovid19On = labourMarketCovid19On;
    }

    public SimPathsCollector getCollector() {
        return collector;
    }

    public void setCollector(SimPathsCollector collector) {
        this.collector = collector;
    }

    public boolean isAlignCohabitation() {
        return alignCohabitation;
    }

    public boolean isAlignEmployment() {
        return alignEmployment;
    }


    /**
     *
     * POPULATE PARAMETERS.taxdbReferences FOR EVALUATING TAX AND BENEFIT PAYMENTS
     *
     */
    private static void populateTaxdbReferences() {

        Map<Triple<Integer,Integer,Integer>,List<Integer>> taxdbReferences = Parameters.getTaxdbReferences();
        if (taxdbReferences.size() == 0) {
            // Checks if the map is already populated; if not proceed with the code below. This should happen only on the first run of the model.

            System.out.println("Populating donor database indices");

            //------------------------------------------------------------
            // start work
            //------------------------------------------------------------
            EntityTransaction txn = null;
            try {

                // access database and obtain donor pool
                var propertyMap = new HashMap<String, String>();
                propertyMap.put("hibernate.connection.url", "jdbc:h2:file:" + RunDatabasePath + ";TRACE_LEVEL_FILE=0;TRACE_LEVEL_SYSTEM_OUT=0;AUTO_SERVER=TRUE");
                EntityManager em = Persistence.createEntityManagerFactory("tax-database", propertyMap).createEntityManager();
                txn = em.getTransaction();
                txn.begin();
                String query = "SELECT DISTINCT tu FROM DonorTaxUnit tu LEFT JOIN FETCH tu.policies tp ORDER BY tp.originalIncomePerMonth";
                //String query = "SELECT tu FROM DonorTaxUnit tu";
                List<DonorTaxUnit> donorPool = em.createQuery(query).getResultList();
//                donorPool.sort(Comparator.comparingDouble(tu ->
//                        tu.getPolicyBySystemYear(Parameters.BASE_PRICE_YEAR).getOriginalIncomePerMonth()
//                ));

                System.out.println("Completed accessing donor data from the database");

                double[][] dataDualIncome = {}, dataChildcare = {}, dataDualIncomeChildcare = {};

                // loop over each donor
                for (int ii = 0; ii < donorPool.size(); ii++) {

                    DonorTaxUnit donor = donorPool.get(ii);
                    for (int fromYear : Parameters.UKMODpolicyScheduleSystemYearMap.keySet()) {

                        // populate taxdbReferences
                        int systemYear = Parameters.UKMODpolicyScheduleSystemYearMap.get(fromYear).getValue();
                        DonorTaxUnitPolicy donorPolicy = donor.getPolicyBySystemYear(systemYear);
                        for (int jj = 0; jj < Parameters.TAXDB_REGIMES; jj++) {

                            int index = donorPolicy.getDonorKey(jj);

                            Triple<Integer, Integer, Integer> key =  Triple.of(systemYear, jj, index);
                            List<Integer> donors = taxdbReferences.get(key);
                            if (donors == null) {
                                // need to instantiate list

                                taxdbReferences.put(key, new ArrayList<>());
                                taxdbReferences.get(key).add(ii);
                            } else {
                                // list exists - need to find correct insertion point

                                int kk = donors.size() - 1;
                                while (kk >= -1) {
                                    if (kk == -1) {
                                        // reached bottom of existing list

                                        taxdbReferences.get(key).add(0, ii);
                                    } else {
                                        // internal to list

                                        DonorTaxUnit lastDonor = donorPool.get(donors.get(kk));
                                        if (lastDonor.getPolicyBySystemYear(systemYear).getOriginalIncomePerMonth() <=
                                                donor.getPolicyBySystemYear(systemYear).getOriginalIncomePerMonth()) {
                                            // append donor to end of list

                                            taxdbReferences.get(key).add(kk + 1, ii);
                                            kk = -1;
                                        }
                                    }
                                    kk--;
                                }
                            }
                        }
                    }


                    // collect data for populating MahalanobisDistance objects
                    double originalIncome = donor.getPolicyBySystemYear(Parameters.BASE_PRICE_YEAR).getNormalisedOriginalIncomePerMonth();
                    double secondIncome = donor.getPolicyBySystemYear(Parameters.BASE_PRICE_YEAR).getNormalisedSecondIncomePerMonth();
                    double childcareCost = donor.getPolicyBySystemYear(Parameters.BASE_PRICE_YEAR).getNormalisedChildcareCostPerMonth();;
                    if (secondIncome > 0.01 && childcareCost < 0.01) {
                        double[] datum = {originalIncome, secondIncome};
                        dataDualIncome = ArrayUtils.add(dataDualIncome, datum);
                    }
                    if (childcareCost > 0.01 && secondIncome < 0.01) {
                        double[] datum = {originalIncome, childcareCost};
                        dataChildcare = ArrayUtils.add(dataChildcare, datum);
                    }
                    if (secondIncome>0.01 && childcareCost>0.01) {
                        double[] datum = {originalIncome, secondIncome, childcareCost};
                        dataDualIncomeChildcare = ArrayUtils.add(dataDualIncomeChildcare, datum);
                    }
                }
                MahalanobisDistance mdDualIncome = new MahalanobisDistance(dataDualIncome);
                MahalanobisDistance mdChildcare = new MahalanobisDistance(dataChildcare);
                MahalanobisDistance mdDualIncomeChildcare = new MahalanobisDistance(dataDualIncomeChildcare);

                // instantiate Parameters for retrieval
                Parameters.setTaxdbReferences(taxdbReferences);
                Parameters.setDonorPool(donorPool);
                Parameters.setMdDualIncome(mdDualIncome);
                Parameters.setMdChildcare(mdChildcare);
                Parameters.setMdDualIncomeChildcare(mdDualIncomeChildcare);

                // close database connection
                txn.commit();
                em.close();
            } catch (Exception e) {
                if (txn != null && txn.isActive()) {
                    txn.rollback();
                }
                e.printStackTrace();
            }
        }
    }

    public void clearPersonsToMatch() {

        for (Gender gender: Gender.values()) {
            for (Region region: Region.values()) {
                personsToMatch.get(gender).get(region).clear();
            }
        }
        for (Gender gender : Gender.values()) {
            for (Region region : Region.values()) {
                for (Education education: Education.values()) {
                    for (int ageGroup = 0; ageGroup <= 6; ageGroup++) { //Age groups with numerical values are created in Person class setAdditionalFieldsInInitialPopulation() method and must match Excel partnershipTypes2.xlsx file.
                        String tmpKey = gender + " " + region + " " + education + " " + ageGroup;
                        personsToMatch2.get(tmpKey).clear();
                    }
                }
            }
        }
    }

    private Processed getProcessed() {
        return getProcessed(country, startYear, popSize, ignoreTargetsAtPopulationLoad);
    }

    private Processed getProcessed(Country country, int startYear, int popSize, boolean ignoreTargetsAtPopulationLoad) {

        Processed processed = null;

        EntityTransaction txn = null;
        try {

            // query database
            var propertyMap = new HashMap<String, String>();
            propertyMap.put("hibernate.connection.url", "jdbc:h2:file:" + getPersistDatabasePath() + ";TRACE_LEVEL_FILE=0;TRACE_LEVEL_SYSTEM_OUT=0;AUTO_SERVER=TRUE");
            if (emfStartingPopulationPersist == null)
                emfStartingPopulationPersist = Persistence.createEntityManagerFactory("starting-population", propertyMap);
            EntityManager em = emfStartingPopulationPersist.createEntityManager();
            txn = em.getTransaction();
            txn.begin();
//            String query = "SELECT DISTINCT processed FROM Processed processed LEFT JOIN FETCH processed.households households LEFT JOIN FETCH households.benefitUnits benefitUnits LEFT JOIN FETCH benefitUnits.members members WHERE processed.startYear = " + startYear + " AND processed.popSize = " + popSize + " AND processed.country = " + country + " AND processed.noTargets = " + ignoreTargetsAtPopulationLoad + " ORDER BY households.key.id";
            String query = "SELECT processed FROM Processed processed WHERE processed.startYear = " + startYear + " AND processed.popSize = " + popSize + " AND processed.country = " + country + " AND processed.noTargets = " + ignoreTargetsAtPopulationLoad;
            log.info("Submitting SQL query: " + query);

            List<Processed> processedList = em.createQuery(query).getResultList();
            log.info("Query complete");
            List<Processed> compatible = new ArrayList<>();
            for (Processed candidate : processedList) {
                if (candidate.hasCompatibleInheritanceLineage()) {
                    compatible.add(candidate);
                } else {
                    log.info("Rebuilding processed population without compatible inheritance lineage: " + candidate.getId());
                    em.remove(candidate);
                }
            }
            processedList = compatible;
            if (!processedList.isEmpty()) {

                if (processedList.size()>1)
                    throw new RuntimeException("more than one relevant dataset returned from database");
                processed = processedList.get(0);
                // force-initialize lazy collections within the open session (triggers SUBSELECT batch loads)
                processed.resetDependents();

                em.createQuery(
                                "SELECT p FROM Processed p LEFT JOIN FETCH p.households h WHERE p = :proc ORDER BY h.key.id",
                                Processed.class)
                        .setParameter("proc", processed)
                        .getSingleResult()
                        .resetDependents();
            }

            // close database connection
            txn.commit();
            em.close();
        } catch (Exception e) {
            if (txn != null) {
                txn.rollback();
            }
            e.printStackTrace();
            throw new RuntimeException("Problem sourcing data for starting population");
        }

        return processed;
    }

    private List<Household> loadStartingPopulation() {

        List<Household> households;

        EntityTransaction txn = null;
        try {

            var propertyMap = new HashMap<String, String>();
            propertyMap.put("hibernate.connection.url", "jdbc:h2:file:" + RunDatabasePath + ";TRACE_LEVEL_FILE=0;TRACE_LEVEL_SYSTEM_OUT=0;AUTO_SERVER=TRUE");
            if (emfStartingPopulationRun == null)
                emfStartingPopulationRun = Persistence.createEntityManagerFactory("starting-population", propertyMap);
            EntityManager em = emfStartingPopulationRun.createEntityManager();
            txn = em.getTransaction();
            txn.begin();
            String query = "SELECT households FROM Household households";
//            String query = "SELECT DISTINCT households FROM Household households LEFT JOIN FETCH households.benefitUnits benefitUnits LEFT JOIN FETCH benefitUnits.members members";
            log.info("Submitting SQL query: " + query);
            households = em.createQuery(query).getResultList();
            log.info("Query complete");

            // force-initialize lazy collections within the open session (triggers SUBSELECT batch loads)
            for (Household hh : households) {
                for (BenefitUnit bu : hh.getBenefitUnits()) {
                    bu.getMembers().size();
                }
            }

            // close database connection
            em.close();
        } catch (Exception e) {
            if (txn != null) {
                txn.rollback();
            }
            e.printStackTrace();
            throw new RuntimeException("Problem sourcing data for starting population");
        }

        return households;
    }

    private void persistProcessed() {
        persistProcessed(households, country, startYear, popSize, ignoreTargetsAtPopulationLoad);
    }

    private void persistProcessed(Set<Household> households, Country country, int startYear, int popSize, boolean ignoreTargetsAtPopulationLoad) {

        EntityTransaction txn = null;
        try {

            var propertyMap = new HashMap<String, String>();
            propertyMap.put("hibernate.connection.url", "jdbc:h2:file:" + getPersistDatabasePath() + ";TRACE_LEVEL_FILE=0;TRACE_LEVEL_SYSTEM_OUT=0;AUTO_SERVER=TRUE");
            if (emfStartingPopulationPersist == null)
                emfStartingPopulationPersist = Persistence.createEntityManagerFactory("starting-population", propertyMap);
            EntityManager em = emfStartingPopulationPersist.createEntityManager();
            txn = em.getTransaction();
            txn.begin();


            log.info("Initialising processed");
            Processed processed = new Processed(country, startYear, popSize, ignoreTargetsAtPopulationLoad);
            processed.setInheritanceLineage(inheritanceModule.exportPopulationLineage(persons));
            log.info("Generating ID");
            em.persist(processed);  // generates processed id
            log.info("Assigning ID across households");

            for (Household household : households) {
                household.setProcessed(processed);
                for (BenefitUnit benefitUnit : household.getBenefitUnits()) {
                    benefitUnit.setProcessedId(processed.getId());
                    for (Person person : benefitUnit.getMembers()) {
                        person.setProcessedId(processed.getId());
                    }
                }
            }
            processed.setHouseholds(households);

            log.info("Re-running em.persist()");
            em.persist(processed);
            txn.commit();
            em.close();
        } catch (Exception e) {
            if (txn != null) {
                txn.rollback();
            }
            e.printStackTrace();
            throw new RuntimeException("Problem sourcing data for starting population");
        }
    }

    public int getCounterErrorH1a() { return counterErrorH1a; }
    public int getCounterErrorH1b() { return counterErrorH1b; }
    public void addCounterErrorH1a() { counterErrorH1a++; }
    public void addCounterErrorH1b() { counterErrorH1b++; }
}
