// define package
package simpaths.data;

// import Java packages

import microsim.data.MultiKeyCoefficientMap;
import microsim.data.excel.ExcelAssistant;
import microsim.statistics.regression.*;
// import plug-in packages
import org.apache.commons.io.FileUtils;
import org.apache.commons.math3.util.FastMath;
import simpaths.data.startingpop.DataParser;
import simpaths.model.decisions.DecisionParams;
import simpaths.model.utilities.AnnuityRates;
import simpaths.model.BenefitUnit;
import simpaths.model.Person;
import simpaths.model.enums.*;
import org.apache.commons.collections4.map.LinkedMap;
import org.apache.commons.collections4.map.MultiKeyMap;
import org.apache.commons.lang3.tuple.Triple;
import org.apache.commons.math3.distribution.MultivariateNormalDistribution;
import org.apache.commons.math3.distribution.NormalDistribution;
import org.apache.commons.math3.util.Pair;
import org.apache.poi.openxml4j.util.ZipSecureFile;
import org.apache.poi.ss.usermodel.Cell;
import org.apache.poi.ss.usermodel.CellType;
import org.apache.poi.ss.usermodel.DataFormatter;
import org.apache.poi.ss.usermodel.Row;
import org.apache.poi.ss.usermodel.Sheet;
import org.apache.poi.ss.usermodel.Workbook;
import org.apache.poi.ss.usermodel.WorkbookFactory;
import simpaths.model.decisions.Grids;
import simpaths.model.taxes.DonorTaxUnit;
import simpaths.model.taxes.MatchFeature;
import simpaths.model.taxes.database.TaxDonorDataParser;

import java.io.File;
import java.io.IOException;
import java.io.InputStream;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.util.*;

import static microsim.statistics.regression.RegressionUtils.appendCoefficientMaps;


/**
 *
 * CLASS TO STORE MODEL PARAMETERS FOR GLOBAL ACCESS
 *
 */
public class Parameters {

//    private static String getCountryInputDir(Country country) {
//        return INPUT_DIRECTORY + country + File.separator;
//    }
//
//    private static String resolveCountryFile(Country country, String fileName) {
//        return getCountryInputDir(country) + fileName;
//    }

    public static final boolean TESTING_FLAG = false;
    private static final double POI_MIN_INFLATE_RATIO = 0.005d;

    static {
        // Some generated XLSX files contain highly-compressed style XML entries that are safe
        // but can trip POI's default zip-bomb threshold (0.01).
        ZipSecureFile.setMinInflateRatio(POI_MIN_INFLATE_RATIO);
    }

    // UKMOD variables


    // Insert here names of UKMOD variables to use in Person and BenefitUnit tables of the input database
    // NOTE: The model economises set-up costs for the donor population by considering policy projections generated
    // for multiple "system years" for the same input data. All non-financial statistics should consequently be the
    // same for the donor population (described under DONOR_STATIC_VARIABLES). Memory is further economised by assuming
    // a constant inflation adjustment for all factors in UKMOD, so that exogenous financial inputs vary by system year
    // only by the inflation rate. Setting this rate to the rate of inflation loaded in via scenario_uprating_factor.xls
    // permits these exogenous inputs to be inferred across system years without storing them separately for each year
    // The only financial statistics that vary by system should consequently be policy dependant variables,
    // (described below under DONOR_POLICY_VARIABLES). The model performs checks to ensure that these conditions are
    // met when it loads in data.
    public static final String[] DONOR_STATIC_VARIABLES = new String[] {
		"idhh",					//id of household
		"idperson", 			//id of person
		"idfather", 			//id of father
		"idmother", 			//id of mother
		"idpartner", 			//id of partner
        "tu_bu_uk_HeadID",      //id of benefit unit head
		"dag", 					//age
		"dct", 					//country
		"deh", 					//highest education level
		"dgn", 					//gender
		"drgn1", 			    //region (NUTS1)
		"dwt", 					//household weight
		"les", 					//labour employment status + health status
		"lcs", 					//labour civil servant dummy indicator
        "lcr01",                //carer status for benefits (0 no 1 yes)
		"lhw", 					//hours worked per week
        "yem", 					//employment income - used to construct work sector *NOT VALID FOR POLICY ANALYSIS*
        "yse", 					//self-employment income - used to construct work sector *NOT VALID FOR POLICY ANALYSIS*
        "bdioa",                //Attendance Allowance
        "bdisc",                //Disability Living Allowance
        "bdimb",                //Disability Living Allowance (mobility)
        "bdiscwa",              //Personal Independence Payment living allowance
        "bdimbwa",              //Personal Independence Payment mobility
        "bdict01",              //Incapacity Benefit
        "bdict02",              //Contributory Employment and Support Allowance
        "bsadi",                //income-related Employment and Support Allowance
        "bdiwi",                //Industrial injuries pension
        "bdisv",                //Severe Disablement Allowance
    };

    public static final String[] DONOR_POLICY_VARIABLES = new String[] {
        "xcc",                  //childcare costs
        "ils_earns",			//UKMOD output variable:- total labour earnings (employment + self-employment income + potentially other labour earnings like temporary employment, depending on country classification)
        "ils_origy",			//UKMOD output variable:- all gross income from labour, private pensions, investment income, property income, private transfers etc.
		"ils_dispy",			//Disposable income : from UKMOD output data after tax / benefit transfers (monthly demYear-scale)
		"ils_benmt",			//UKMOD output variable: income list: monetary benefits
		"ils_bennt",			//UKMOD output variable: income list: non-monetary benefits
        "bsauc_s",              //UKMOD output variable: simulated UC receipt
        "bho_s",
        "bwkmt_s",
        "bfamt_s",
        "bunct_s",
        "bsa_s",
        "bsadi_s",
    };

    public static final String[] HOUSEHOLD_VARIABLES_INITIAL = new String[] {
		"idHh",				            //id of household (can contain multiple benefit units)
    };

    public static final String[] BENEFIT_UNIT_VARIABLES_INITIAL = new String[] {
		"idHh",				            //id of household (can contain multiple benefit units)
		"idBu",	                        //id of a benefit unit
		"demRgn", 			            //demRgn (NUTS1)
        "yDispMonth",                   //disposable income
		"yBuQuintilesMonthC5",	        //benefit-unit income quantile
		"yNonBenBuGrossMonth",          //gross benefit-unit non-benefit income
		"wealthPrptyFlag",		        //flag indicating if benefit unit owns a house
		"wealthTotValue",	            //benefit unit total net wealth (includes pensions assets and housing)
        "wealthPensValue",              //benefit unit total private (personal and occupational) pensions
        "wealthPrptyValue",             //benefit unit value of main home (gross of mortgage debt)
        "wealthMortgageDebtValue",      //benefit unit value of mortgage debt
        "wealthUnsecuredDebtLowValue",  //benefit unit value of low-cost unsecured debt
        "wealthUnsecuredDebtHighValue", //benefit unit value of high-cost unsecured debt
    };

    public static final String[] PERSON_VARIABLES_INITIAL = new String[] {
		"idHh",					        //id of household (can contain multiple benefit units)
		"idBu",		                    //id of a benefit unit
		"idPers", 			            //id of person
		"wgtHhCross", 					//household dem
		"idFather", 			        //id of father
		"idMother", 			        //id of mother
		"demAge", 					    //age
		"eduHighestC4", 				//highest education incl. initial education spell
		"eduHighestMotherC3",			//highest education level of mother
		"eduHighestFatherC3",			//highest education level of father
		"eduHighestParentC3",			//imputed highest education level of either parent
		"demParentsKnownFlag",			//flag indicating that at least one parent is known/in the household
		"eduSpellFlag",					//in education dummy
		"eduReturnFlag",				//return to education dummy
		"demEthnC4",					//ethnicity
        "demEthnC6",				    //ethnicity 6 categories
		"healthSelfRated",				//health status
        "healthMentalMcs",              //mental health - SF12 score MCS
        "healthPhysicalPcs",            //physical health - SF12 score PCS
        "healthMentalPartnerMcs",       //mental health - SF12 score MCS (partner)
        "healthPhysicalPartnerPcs",     //physical health - SF12 score PCS (partner)
        "healthWbScore0to36",			//mental health status
		"healthPsyDstrss0to12",			//mental health status 0 to 12
        "demLifeSatScore0to10",         //life satisfaction
        "yFinDstrssFlag",	            //financial distress
		"demPartnerNYear",				//years in partnership
		"demEnterPartnerFlag",				//entered partnership in the initial population year
		"demAgePartnerDiff",			//partners age difference
		"demNChild0to2",				//number children aged 0-2
		"demNChild",					//number children
		"yNonBenPersGrossMonth",		//gross personal non-benefit income
		"yNonBenParentsGrossMonth",		//gross parents' non-benefit income
		"yMiscPersGrossMonth",			//gross personal non-employment non-benefit income
		"yCapitalPersMonth",  			//gross personal capital income
		"yPensPersGrossMonth",			//gross personal pension (public / occupational) income
		"yEmpPersGrossMonth",			//gross personal employment income
		"yEmpPersGrossMonthL1",			//previous-year gross personal employment income
		"yCapitalPersMonthL1",			//previous-year gross personal capital income
		"yPensPersGrossMonthL1",			//previous-year gross personal pension income
		"yPersAndPartnerGrossDiffMonth",//difference partner income
		"healthDsblLongtermFlag",		//long-term sick or disabled (we use this -and not healthDsblLongtermFlag- in the DataParser)
		"eduExitSampleFlag",			//year left education
		"statInterviewYear",			//system variable - year
		"statCollectionWave",			//system variable - wave
		"demMaleFlag", 					//demSex
		"labC4", 				        //labour employment status
		"labC5",                            //labour employment status with unemployment distinguished from inactivity
		"labUnempFlagILO",                 //ILO unemployment flag from the initial population
		"labHrsWorkWeek", 				//hours worked per week
		"demAdultChildFlag",		    //flag indicating adult child living at home in the data
		"labWageHrly",                  //initial value of hourly earnings from the data
        "careNeedFlag",                 //indicator that the individual needs social care
        "careHrsFormal",                //number of hours of formal care received
        "careFormalX",                  //cost of formal care received
        "careHrsInformal",              //number of hours of informal care received
        "careHrsProvidedWeek",          //number of informal care hour provided per week
        "yBenReceivedFlag",             //indicator of benefit receipt
        "yBenUCReceivedFlag",           //indicator of UC receipt
        "yBenNonUCReceivedFlag",        //indicator of other benefit receipt
        // Stable input CSV/database names; Person maps these to wealth-prefixed Java fields.
        "contRateOPEe",                 //initialisation value of employee contribution rate to occupational pension
        "contRateOPEr",                 //initialisation value of employer contribution rate to occupational pension
        "contRatePP",                   //initialisation value of contribution rate to occupational pension
        "demPensionerFlag",                //indicator that person has ever received a private pension
        "labEmpNyear",                  //Total years in employment since Jan 2007
		//"yem", 					    //employment income
		//"yse", 					    //self-employment income

		//From UKMOD output data before tax / benefit transfers, so not affected by UKMOD policy scenario (monthly demYear-scale).  We just use them calculated from UKMOD output because UKMOD has the correct way of aggregating each country's different component definitions
		//"ils_earns", 			//UKMOD output variable:- total labour earnings (employment + self-employment income + potentially other labour earnings like temporary employment, depending on country classification)
		//"ils_origy"			//UKMOD output variable:- all gross income from labour, private pensions, investment income, property income, private transfers etc.
    };

    //Parameters for managing tax and benefit imputations
    public static final int TAXDB_REGIMES = 5;
    private static Map<MatchFeature, Map<Integer, Integer>> taxdbCounter = new HashMap<MatchFeature, Map<Integer, Integer>>();			// records, for each of the three donor keys (first Integer), the increments (second Integer) associated with one unit change in characteristic (String).  The properties of taxdbCounter are specific to the KeyFunction used (and are populated by the associated function)
    private static List<DonorTaxUnit> donorPool;													// list of donors for tax imputation, in ascending order by private (original) income
    private static Map<Triple<Integer,Integer,Integer>,List<Integer>> taxdbReferences = new HashMap<>();	    // for Triple <system year, matching regime, regime index> returns a list of indices to donorPool that describes members of grouping, in ascending order by private income
    private static MahalanobisDistance mdDualIncome;
    private static MahalanobisDistance mdChildcare;
    private static MahalanobisDistance mdDualIncomeChildcare;

    //Labour Demand/Supply Convergence parameters
    public static final double INITIAL_DECAY_FACTOR = 1.;	//Initialisation of field that is used to check whether labour market equilibrium is progressing fast enough (is multiplied by a factor at each iteration when needed, so the factor gets exponentially smaller)
    public static final DemandAdjustment demandAdjustment = DemandAdjustment.PopulationGrowth;		//Choose the method by which we derive the factor applied to the converged labour demand in order to get the initial labour demand at the following timestep
    public static final double ETA = 0.2;		//(eta in Matteo's document).  If excess labour demand is greater than this value (0.1 == 10%), then iterate convergence procedure again
    public static final double CHI_minus = 0.1;		//Lambda in Matteo's document is adjusted by reducing by lambda -> lambda * (1 - CHI_minus), or increasing lambda by lambda -> lambda * (1 + CHI_plus)
    public static final double CHI_plus = 0.1;		//Lambda in Matteo's document is adjusted by reducing by lambda -> lambda * (1 - CHI_minus), or increasing lambda by lambda -> lambda * (1 + CHI_plus)
    public static final Map<Education, Double> adjustmentFactorByEducation;	//Lambda_s in Matteo's document, where s is the education level
    public static final double initialLambda = ETA/5.;	//Ensure adjustment is smaller than relative excess labour demand threshold
    public static final int MinimumIterationsBeforeTestingConvergenceCriteria = 20;	//Run this number of iterations to accumulate estimates of (aggregate) labour supply (cross) elasticities before testing the convergence criterion (i.e. the norm of (supply * demand elasticities) matrix < 1)
    public static final int MaxConvergenceAttempts = 2 * MinimumIterationsBeforeTestingConvergenceCriteria;		//Allow the equilibrium convergence criterion to fail the test this number of times before potentially terminating the simulation.
    public static final double RateOfConvergenceFactor = 0.9;
    public static final double MAX_EMPLOYMENT_ALIGNMENT = 5.0; // the amount by which the coefficient used in the employment alignment can be shifted up or down;

    // J1 (unemployment) regresses on the level of the real GDP index, which trends upwards and would push
    // unemployment towards zero in projections. Until J1 is re-estimated on a stationary measure (e.g. the
    // output gap), later years use the index of this year, the last year of the estimation data
    // (14_reg_unemployment.do).
    public static final int UNEMPLOYMENT_GDP_INDEX_LAST_YEAR = 2025;

    //Alignment parameters
    public static final int EMPLOYMENT_ALIGNMENT_END_YEAR = 2023;
    public static final double RETIREMENT_ALIGNMENT_BOUND = 3.0; // the retirement root search looks this far either side of its starting adjustment

    // parameters to manage simulation of optimised decisions
    public static boolean projectPensionWealth = true;
    public static boolean projectNonPensionWealth = true;
    public static boolean projectLowCostDebt = false;                     // mixed debt allows for two types of debt, designed to reflect low and high cost debt
    public static boolean projectHighCostDebt = true;                     // mixed debt allows for two types of debt, designed to reflect low and high cost debt
    public static boolean enableIntertemporalOptimisations = false;

    public static Grids grids = null;

    static {
        adjustmentFactorByEducation = new LinkedHashMap<Education, Double>();		//Initialise adjustment factor to the same value for all education levels
        for (Education edu: Education.values()) {
            adjustmentFactorByEducation.put(edu, initialLambda);
        }
    }

    public static void resetAdjustmentFactorByEducation() {
        for(Education edu: Education.values()) {
            adjustmentFactorByEducation.put(edu, initialLambda);
        }
    }

    public static final double childrenNumDiscrepancyConstraint(double numberOfChildren) {
        if(numberOfChildren <= 1) {
            return 0.;
        }
        else if(numberOfChildren <= 3) {
            return 1.;
        }
        else if(numberOfChildren <= 5) {
            return 2.;
        }
        else {
            return 3.;
        }
    }
    public static final double AgeDiscrepancyConstraint = 10;	//Difference of age must equal of be below this value (so we allow 10 year cumulated age difference)
    public static final TreeSet<Double> EarningsDiscrepancyConstraint = new TreeSet<>(Arrays.asList(0.01, 0.02, 0.03, 0.04, 0.05));	//Proportional difference

    //Initial matching differential bounds - the initial bounds that a match must satisfy, before being relaxed
    public static final double UNMATCHED_TOLERANCE_THRESHOLD = 0.1;		//Smallest proportion of a demSex left unmatched (we take the minimum of the male proportion and female proportions).  If there are more than this, we will relax the constraints (e.g. the bounds on age difference and potential earnings difference) until this target has been reached
    public static final int MAXIMUM_ATTEMPTS_MATCHING = 10;
    public static final double RELAXATION_FACTOR = 1.5;

    public static final int AGE_DIFFERENCE_INITIAL_BOUND = 999;
    public static final double POTENTIAL_EARNINGS_DIFFERENCE_INITIAL_BOUND = 999.;

    public static final double WEEKS_PER_MONTH = 365.25/(7.*12.);	// = 4.348214286
    public static final double WEEKS_PER_YEAR = 365.25 / 7.;

    // Determine probability of yearly labour supply matches persisting from previous year
    public static double labour_innovation_employment_persistence_probability = 0.9;
    public static double labour_innovation_notinemployment_persistence_probability = 0.1;

    public static final int HOURS_IN_WEEK = 18 * 7; // Waking hours per week (18 = 24 - 6 hours of sleep); caps informal care hours received (S2d) and scales leisure in the intertemporal optimisation. Not used for the labour-supply utility
    public static final int LABOUR_SUPPLY_LEISURE_ENDOWMENT_WEEKLY = 24 * 7; // Time endowment for leisure in the labour-supply utility: the estimation do-files define leisure = 168 - lhw - aidhrs
    //Is it possible for people to start going to the labour module (e.g. age 17) while they are living with parents (until age 18)?
    //Cannot see how its possible if it is the household that decides how much labour to supply.  If someone finishes school at 17, they need to leave home before they can enter the labour market.  So set age for finishing school and leaving home to 18.
    public static final boolean USE_CONTINUOUS_LABOUR_SUPPLY_HOURS = true; // If true, a random number of hours of weekly labour supply within each bracket will be generated. Otherwise, each discrete choice of labour supply corresponds to a fixed number of hours of labour supply, which is the same for all persons
    public static final int MAX_LABOUR_HOURS_IN_WEEK = 126;         // upper bound of realised hours; the enum of labour category FIFTY_FIVE hardcodes the same number, so change both together
    public static boolean useRepresentativeHoursInUtility = true;   // If true, Labour.getHours returns each bracket's representative hours while the labour-supply choice is being scored (Person.isEvaluatingLabourChoice), instead of the person's realised hours.
    public static boolean USE_UKHLS_LHW_DISTRIBUTION = true;        // If true, Labour categories draw realised hours from the UKHLS within-band distribution of observed hours. Falls back to a uniform draw within the band when off or unavailable.
    private static UkhlsHoursDistribution ukhlsHoursDistribution;   // loaded in loadParameters when USE_UKHLS_LHW_DISTRIBUTION is true;
    public static int maxAge;										// maximum age possible in simulation
    public static final int AGE_TO_BECOME_RESPONSIBLE = 18;			// Age become reference person of own benefit unit
    public static final int MIN_AGE_LEAVE_PH = 18;                  // Minimum age for a person to leave the parental home
    public static final int MAX_AGE_ADULT_CHILD = 45;                // Maximum age for a person to remain an adult child in the parental home
    // after this age a person stop considering leaving p.h. and stops being an a.c.
    public static final int MIN_AGE_TO_PROVIDE_CARE = 16;           // Minimum age to provide social care
    public static final int MIN_AGE_TO_LEAVE_EDUCATION = 16;		// Minimum age for a person to leave (full-demYear) education
    public static final int MAX_AGE_TO_STAY_IN_CONTINUOUS_EDUCATION = 29;
    public static final int MIN_AGE_COHABITATION = AGE_TO_BECOME_RESPONSIBLE;  	// Minimum age for partnership formation
    public static final int MIN_AGE_TO_HAVE_INCOME = 16; //Minimum age to have non-employment non-benefit income
    public static final int MIN_AGE_TO_RETIRE = 50; //Minimum age to consider retirement
    public static final int DEFAULT_AGE_TO_RETIRE = 67; //if pension included, but retirement decision not
    public static final int MIN_AGE_SOCIAL_CARE = 65; //Minimum age to receive formal social care
    public static final int MIN_AGE_FLEXIBLE_LABOUR_SUPPLY = 16; //Used when filtering people who can be "flexible in labour supply"
    public static final int MAX_AGE_FLEXIBLE_LABOUR_SUPPLY = 120;
    public static final int MAX_YEARS_IN_WORK_REGRESSION = 13; // Maximum Liwwh value observed in the labour-supply estimation data
    public static final int MIN_HOURS_FULL_TIME_EMPLOYED = 25;	// boundary: 1-25 hours is part-time and more than 25 is full-time
    public static final double MIN_HOURLY_WAGE_RATE = 1.5;
    public static final double MAX_HOURLY_WAGE_RATE = 150.0;
    public static final double MAX_HOURS_WEEKLY_FORMAL_CARE = 150.0;
    public static final double MAX_HOURS_WEEKLY_INFORMAL_CARE = HOURS_IN_WEEK;
    public static final double CHILDCARE_COST_EARNINGS_CAP = 0.5;  // maximum share of earnings payable as childcare (for benefit units with some earnings)
    public static final int MIN_DIFFERENCE_AGE_MOTHER_CHILD_IN_ALIGNMENT = 15; //When assigning children to mothers in the population alignment, specify how much older (at the minimum) the mother must be than the child
    public static final int MAX_EM_DONOR_RATIO = 3; // Used by BenefitUnit => convertGrossToDisposable() to decide whether gross-to-net ratio should be applied or disposable income from the donor used directly
    public static final double PERCENTAGE_OF_MEDIAN_EM_DONOR = 0.2; // Used by BenefitUnit => convertGrossToDisposable() to decide whether gross-to-net ratio should be applied or disposable income from the donor used directly
    public static final double PSYCHOLOGICAL_DISTRESS_GHQ12_CASES_CUTOFF = 4; // Define cut-off on the GHQ12 Likert scale above which individuals are classified as psychologically distressed

    //Initial value for the savings rate and demPopSurveyShare for capital income:
    public static double SAVINGS_RATE; //This is set in the country-specific part of this file

    //public static int MAX_AGE_IN_EDUCATION;// = MAX_AGE;//30;			// Max age a person can stay in education	//Cannot set here, as MAX_AGE is not known yet.  Now set to MAX_AGE in buildObjects in Model class.
    //public static int MAX_AGE_PARTNERSHIP;// = MAX_AGE;//75;  			// Max age a person can enter a partnership		//Cannot set here, as MAX_AGE is not known yet.  Now set to MAX_AGE in buildObjects in Model class.
    private static int MIN_START_YEAR = 2011; //Minimum allowed starting point. Should correspond to the oldest initial population.
    private static int MAX_START_YEAR = 2024; //Maximum allowed starting point. Should correspond to the most recent initial population.
    public static int startYear;
    public static int endYear;
    private static final int MIN_START_YEAR_TESTING = 2019;
    private static final int MAX_START_YEAR_TESTING = 2019; //Maximum allowed starting point. Should correspond to the most recent initial population.
    private static final int MIN_START_YEAR_TRAINING = 2021;
    private static final int MAX_START_YEAR_TRAINING = 2021; //Maximum allowed starting point. Should correspond to the most recent initial population.
    public static final int MIN_AGE_MATERNITY = 18;  			// Min age a person can give birth
    public static final int MAX_AGE_MATERNITY = 49;  			// Max age a person can give birth
    public static final boolean FLAG_SINGLE_MOTHERS = true;
    public static boolean flagUnemployment = false;
    public static ArrayList<Integer> includeYears;

    public static int BASE_PRICE_YEAR = 2015; 			// Base price year of model parameters
    public static final int LABOUR_SUPPLY_UTILITY_PRICE_YEAR = 2019; // Price year of labour-supply utility coefficient estimates

    public static double PROB_NEWBORN_IS_MALE = 0.5;            // Must be strictly greater than 0.0 and less than 1.0

    public static boolean UC_ROLLOUT = true;              // Whether UC is available in population or not

    public static final boolean systemOut = true;

    //Bootstrap all the regression coefficients if true

    public static boolean bootstrapAll = false;
    public static boolean multiRunMode = false;

    //Scheduling
    public static final int MODEL_ORDERING = 0;
    public static final int COLLECTOR_ORDERING = 1; //-2
    public static final int OBSERVER_ORDERING = 2; //-1

    //Initialise values specifying domain of original sick probability curves
    public static int femaleMinAgeSick = Integer.MAX_VALUE;
    public static int maleMinAgeSick = Integer.MAX_VALUE;
    public static int femaleMaxAgeSick = Integer.MIN_VALUE;
    public static int maleMaxAgeSick = Integer.MIN_VALUE;

    //For use with UKMOD and h2 input database construction
    public static String WORKING_DIRECTORY = System.getProperty("user.dir");
    public static String INPUT_DIRECTORY = WORKING_DIRECTORY + File.separator + "input" + File.separator;
    public static final String AGE_HEALTH_COST_PROFILE_FILENAME = "age_by_sex_health_cost_profile.xlsx";
    public static boolean trainingFlag = false;
    public static String INPUT_DIRECTORY_INITIAL_POPULATIONS = INPUT_DIRECTORY + "InitialPopulations" + File.separator; //Path to directory containing initial population for each year
    public static String ALIGNMENT_DIRECTORY = INPUT_DIRECTORY + "alignment_files" + File.separator;
    public static String UKMOD_DIRECTORY = INPUT_DIRECTORY + "UKMOD" + File.separator;
    public static String UKMOD_OUTPUT_DIRECTORY = UKMOD_DIRECTORY + "UKMODoutput" + File.separator;
    public static String PROJECTIONS_DIRECTORY = INPUT_DIRECTORY + "projections" + File.separator;
    public static String REGRESSION_DIRECTORY = INPUT_DIRECTORY + "regression_files" + File.separator;
    public static String SCENARIO_DIRECTORY = INPUT_DIRECTORY + "scenario" + File.separator;
    public static String MODEL_PARAMETERS_DIRECTORY = INPUT_DIRECTORY + "model_parameters" + File.separator;
    public static String UKMOD_TRAINING_DIRECTORY = UKMOD_OUTPUT_DIRECTORY + "training" + File.separator;
    public static String UKMODpolicyScheduleFilename = "UKMODpolicySchedule";
    public static String DatabaseCountryYearFilename = "DatabaseCountryYear";

    //Headings in Excel file of UKMOD policy scenarios
    public static final String UKMODpolicyScheduleHeadingFilename = "Filename";
    public static final String UKMODpolicyScheduleHeadingScenarioSystemYear = "Policy_System_Year";
    public static final String UKMODpolicyScheduleHeadingScenarioYearBegins = "Policy_Start_Year";
    public static final String UKMODpolicySchedulePlanHeadingDescription = "Description";
    //Names of donor attributes that depend on UKMOD policy parameters
    public static final String DISPOSABLE_INCOME_VARIABLE_NAME = "DISPOSABLE_INCOME_MONTHLY";
    public static final String EMPLOYER_SOCIAL_INSURANCE_VARIABLE_NAME = "EMPLOYER_SOCIAL_INSURANCE_CONTRIBUTION_PER_HOUR";
    public static final String GROSS_EARNINGS_VARIABLE_NAME = "GROSS_EARNINGS_MONTHLY";
    public static final String ORIGINAL_INCOME_VARIABLE_NAME = "ORIGINAL_INCOME_MONTHLY";
    public static final String HOURLY_WAGE_VARIABLE_NAME = "HOURLY_WAGE";
    public static final String ILS_BENMT_NAME = "ILS_BENMT";
    public static final String ILS_BENNT_NAME = "ILS_BENNT";
    //public static final String SELF_EMPLOY_SOCIAL_INSURANCE_VARIABLE_NAME = "SELF_EMPLOY_SOC_INSUR_CONTR_PER_HOUR";
    public static final String HOURS_WORKED_WEEKLY = "HOURS_WORKED_WEEKLY";

    public static final double MIN_CAPITAL_INCOME_PER_MONTH = 0.0;
    public static final double MAX_CAPITAL_INCOME_PER_MONTH = 4000.0;
    public static final double MIN_PERSONAL_PENSION_PER_MONTH = 0.0;
    public static final double MAX_PERSONAL_PENSION_PER_MONTH = 15000.0;

    private static String taxDonorInputFileName;
    private static String populationInitialisationInputFileName;
    private static MultiKeyMap<Object, Double> populationGrowthRatiosByRegionYear;

    public static boolean saveImperfectTaxDBMatches = false;
    public static final int IMPERFECT_THRESHOLD = 5999;

    public static String eq5dConversionParameters = "lawrence";


    /////////////////////////////////////////////////////////////////// INITIALISATION OF DATA STRUCTURES //////////////////////////////////
    public static Map<Integer, String> UKMODpolicySchedule = new TreeMap<Integer, String>();
    public static Map<Integer, Pair<String, Integer>> UKMODpolicyScheduleSystemYearMap = new TreeMap<>(); // This map stores year from which policy applies, and then a Pair of <name of policy, policy system year as specified in EM>. This is used when uprating values from the policy system year to a current simulated year.
    private static MultiKeyMap<Object, Double> fertilityRateByRegionYear;
    public static AnnuityRates annuityRates = new AnnuityRates();
    public static double annuityRealRateOfReturn = 0.011;
    public static double annuityMoneysWorth = 0.97;
    public static double pensionLumpSumShare = 0.25;
    public static double pensionLumpSumCap = 250000;
    private static Map<Integer, Double> fertilityRateByYear;
    private static volatile NavigableMap<Integer, Double> fertilityF1Rates;
    private static MultiKeyCoefficientMap populationProjections;
    private static String populationProjectionFilename = "align_popProjections.xlsx";
    public static final int ALIGN_MIN_AGE_ASSUME_DEATH = 65;
    public static final int ALIGN_MAX_AGE_REQUIRE_MATCH = 65;
    private static int populationProjectionsMaxYear;
    private static int populationProjectionsMinYear;
    private static int populationProjectionsMaxAge;

    //RMSE for linear regressions
    private static MultiKeyCoefficientMap coefficientMapRMSE;

    //Uprating factor
    private static boolean flagDefaultToTimeSeriesAverages;
    private static Double averageSavingReturns, averageDebtCostLow, averageDebtCostHigh;
    private static Map<String, Double> economicTimeSeriesStartValues = new HashMap<>();
    private static MultiKeyCoefficientMap upratingIndexMapRealGDP, mapRealGDPperCapita, upratingIndexMapInflation, socialCareProvisionTimeAdjustment,
            partnershipTimeAdjustment, studentsTimeAdjustment, fertilityTimeAdjustment, retirementTimeAdjustment,
            utilityTimeAdjustmentSingleMales, utilityTimeAdjustmentACMales, utilityTimeAdjustmentSingleFemales, utilityTimeAdjustmentACFemales,
            utilityTimeAdjustmentCouples, utilityTimeAdjustmentSingleDepMen, utilityTimeAdjustmentSingleDepWomen,
            upratingIndexMapRealWageGrowth, priceMapRealSavingReturns, priceMapRealPensionReturns, priceMapRealDebtCostLow, priceMapRealDebtCostHigh,
            wageRateFormalSocialCare, socialCarePolicy, partneredShare, priceMapRealHousingReturns, priceMapRealMortgageRates,
            employedShareACMales, employedShareACFemales, employedShareSingleDepMales, employedShareSingleDepFemales,
            employedShareSingleMales, employedShareSingleFemales, employedShareCouples, studentShare, retiredShare;
    public static Map<Integer, Double> partnershipAlignAdjustment, fertilityAlignAdjustment;
    public static MultiKeyMap<Object, Double> upratingFactorsMap = new MultiKeyMap<>();

    public static void setEconomicTimeSeriesStartValues(Map<String, Double> values) {
        economicTimeSeriesStartValues = values == null ? new HashMap<>() : new HashMap<>(values);
    }

    public static Map<String, Double> readEconomicTimeSeriesStartValues(int year) {
        Map<String, Double> values = new LinkedHashMap<>();
        String[] sheetNames = {
                "gdp", "inflation", "wage_growth", "saving_returns", "debt_cost_low",
                "debt_cost_hi", "carer_hourly_wage", "pension_returns", "housing_returns", "mortgage_rates"
        };

        File workbookFile = new File(MODEL_PARAMETERS_DIRECTORY + "economic_time_series.xlsx");
        if (!workbookFile.isFile()) {
            return values;
        }

        try (InputStream input = Files.newInputStream(workbookFile.toPath());
             Workbook workbook = WorkbookFactory.create(input)) {
            DataFormatter formatter = new DataFormatter();
            for (String sheetName : sheetNames) {
                Sheet sheet = workbook.getSheet(sheetName);
                if (sheet == null) {
                    continue;
                }

                Row header = sheet.getRow(0);
                int yearColumn = 0;
                int valueColumn = 1;
                if (header != null) {
                    for (int column = 0; column < header.getLastCellNum(); column++) {
                        String headerValue = formatter.formatCellValue(header.getCell(column)).trim();
                        if ("year".equalsIgnoreCase(headerValue)) {
                            yearColumn = column;
                        } else if ("value".equalsIgnoreCase(headerValue)) {
                            valueColumn = column;
                        }
                    }
                }

                NavigableMap<Integer, Double> series = new TreeMap<>();
                for (int rowIndex = 1; rowIndex <= sheet.getLastRowNum(); rowIndex++) {
                    Row row = sheet.getRow(rowIndex);
                    if (row == null) {
                        continue;
                    }

                    Double rowYear = numericCellValue(row.getCell(yearColumn));
                    Double rowValue = numericCellValue(row.getCell(valueColumn));
                    if (rowYear == null || rowValue == null || !Double.isFinite(rowValue)) {
                        continue;
                    }
                    series.put(rowYear.intValue(), rowValue);
                }

                Double startValue = extrapolateEconomicTimeSeriesValue(series, year);
                if (startValue != null) {
                    values.put(sheetName, startValue);
                }
            }
        } catch (IOException e) {
            throw new RuntimeException("Unable to read economic time-series defaults", e);
        }
        return values;
    }

    private static Double numericCellValue(Cell cell) {
        Object value = coefficientCellValue(cell);
        if (value instanceof Number number) {
            return number.doubleValue();
        }
        if (value instanceof String text) {
            try {
                return Double.parseDouble(text.trim());
            } catch (NumberFormatException ignored) {
                // Skip non-numeric cells in the workbook.
            }
        }
        return null;
    }

    /**
     * Resolve a GUI start-year value using the same nearest-observation and
     * annual-growth policy as {@link #extendValueTimeSeries(int, String,
     * String, MultiKeyCoefficientMap)}.  Keeping this policy in the workbook
     * reader prevents a missing-year GUI default from being mistaken for a
     * user override when the model is built.
     */
    private static Double extrapolateEconomicTimeSeriesValue(NavigableMap<Integer, Double> series, int year) {
        if (series.isEmpty()) {
            return null;
        }

        Double exactValue = series.get(year);
        if (exactValue != null) {
            return exactValue;
        }

        // The simulation's time-series extension searches backwards for runs
        // at or after the configured minimum start year, and forwards for
        // earlier runs.  This preserves the behaviour of extendValueTimeSeries
        // for gaps and for years outside the workbook's observed range.
        boolean extendBackward = year < getMinStartYear();
        Map.Entry<Integer, Double> anchor = extendBackward
                ? series.ceilingEntry(year)
                : series.floorEntry(year);
        if (anchor == null) {
            anchor = extendBackward ? series.firstEntry() : series.lastEntry();
        }

        if (year > anchor.getKey()) {
            Map.Entry<Integer, Double> previous = series.lowerEntry(anchor.getKey());
            double growthFactor = previous == null
                    ? 1.0
                    : annualGrowthFactor(anchor.getValue(), previous.getValue(),
                            anchor.getKey() - previous.getKey());
            double value = anchor.getValue();
            for (int candidate = anchor.getKey() + 1; candidate <= year; candidate++) {
                value *= growthFactor;
            }
            return value;
        }

        Map.Entry<Integer, Double> next = series.higherEntry(anchor.getKey());
        double growthFactor = next == null
                ? 1.0
                : annualGrowthFactor(anchor.getValue(), next.getValue(),
                        next.getKey() - anchor.getKey());
        double value = anchor.getValue();
        for (int candidate = anchor.getKey() - 1; candidate >= year; candidate--) {
            value *= growthFactor;
        }
        return value;
    }

    //For partnership types:
    private static MultiKeyCoefficientMap partnershipTypesFrequency;
    private static Map<Gender, MultiKeyMap<Region, Double>> partnershipTypesFrequencyByGenderAndRegion;

    //Mean and covariances for parametric matching
    private static MultiKeyCoefficientMap meanCovarianceParametricMatching;

    private static MultiKeyCoefficientMap fixedRetireAge;
//	private static MultiKeyCoefficientMap rawProbSick;
    private static MultiKeyCoefficientMap unemploymentRates;
//	private static MultiKeyMap probSick;

    //MultivariateNormalDistribution of age and potential earnings differential to use in the parametric partnership process
    public final static boolean PARTNERSHIP_MATCH_TO_MEANS = false;
    public static double targetMeanWageDifferential, targetMeanAgeDifferential;
    private static MultivariateNormalDistribution wageAndAgeDifferentialMultivariateNormalDistribution;

    //Parameters for projecting lifetime incomes
    private static MultiKeyCoefficientMap equivalisedIncomeByGenderAgeYear; //Load as MultiKeyCoefficientMap as all values are in the Excel file and just need to be accessible
    private static int equivalisedIncomeMaxYear;
    private static int equivalisedIncomeMinYear;
    private static int equivalisedIncomeMaxAge;
    private static MultiKeyCoefficientMap coeffLifetimeIncome1a;
    private static MultiKeyCoefficientMap coeffLifetimeIncome1b;
    private static MultiKeyCoefficientMap coeffLifetimeIncome2a;
    private static MultiKeyCoefficientMap coeffLifetimeIncome2b;
    private static LinearRegression regLifetimeIncome1a;
    private static LinearRegression regLifetimeIncome1b;
    private static LinearRegression regLifetimeIncome2a;
    private static LinearRegression regLifetimeIncome2b;

    //Mortality, fertility, and unemployment tables for the intertemporal optimisation model
    private static MultiKeyCoefficientMap mortalityProbabilityByGenderAgeYear; //Load as MultiKeyCoefficientMap as all values are in the Excel file and just need to be accessible
    private static int mortalityProbabilityMaxYear;
    private static int mortalityProbabilityMinYear;
    private static int mortalityProbabilityMaxAge;
    private static MultiKeyCoefficientMap fertilityProjectionsByYear; //NB: these currently only go up to 2043
    public static int fertilityProjectionsMaxYear;
    public static int fertilityProjectionsMinYear;
    private static MultiKeyCoefficientMap unemploymentRatesMaleGraduatesByAgeYear; //Load as MultiKeyCoefficientMap as all values are in the Excel file and just need to be accessible
    private static int unemploymentRatesMaleGraduatesMaxYear;
    private static int unemploymentRatesMaleGraduatesMinYear;
    private static int unemploymentRatesMaleGraduatesMaxAge;
    private static MultiKeyCoefficientMap unemploymentRatesMaleNonGraduatesByAgeYear; //Load as MultiKeyCoefficientMap as all values are in the Excel file and just need to be accessible
    private static int unemploymentRatesMaleNonGraduatesMaxYear;
    private static int unemploymentRatesMaleNonGraduatesMinYear;
    private static int unemploymentRatesMaleNonGraduatesMaxAge;
    private static MultiKeyCoefficientMap unemploymentRatesFemaleGraduatesByAgeYear; //Load as MultiKeyCoefficientMap as all values are in the Excel file and just need to be accessible
    private static int unemploymentRatesFemaleGraduatesMaxYear;
    private static int unemploymentRatesFemaleGraduatesMinYear;
    private static int unemploymentRatesFemaleGraduatesMaxAge;
    private static MultiKeyCoefficientMap unemploymentRatesFemaleNonGraduatesByAgeYear; //Load as MultiKeyCoefficientMap as all values are in the Excel file and just need to be accessible
    private static int unemploymentRatesFemaleNonGraduatesMaxYear;
    private static int unemploymentRatesFemaleNonGraduatesMinYear;
    private static int unemploymentRatesFemaleNonGraduatesMaxAge;
    // National unemployment-rate index used by the J1 regression.  The do-file
    // constructs this by dividing the UK series by its 2015 value.
    private static volatile Map<Integer, Double> nationalUnemploymentRateByYear;

    //Number of employments on full and flexible furlough from HMRC statistics, used as regressors in the Covid-19 module
    private static MultiKeyCoefficientMap employmentsFurloughedFull;
    private static MultiKeyCoefficientMap employmentsFurloughedFlex;

    /////////////////////////////////////////////////////////////////// REGRESSION COEFFICIENTS //////////////////////////////////////////

    //Health
    private static MultiKeyCoefficientMap coeffCovarianceHealthH1;
    private static MultiKeyCoefficientMap coeffCovarianceHealthH2; //Prob. long-term sick or disabled

    //Social care
    // private static MultiKeyCoefficientMap coeffCovarianceSocialCareS1b; // retired process
    private static MultiKeyCoefficientMap coeffCovarianceSocialCareS2a; // prob of needing social care 65+
    private static MultiKeyCoefficientMap coeffCovarianceSocialCareS2b;
    private static MultiKeyCoefficientMap coeffCovarianceSocialCareS2c;
    private static MultiKeyCoefficientMap coeffCovarianceSocialCareS2d;
    private static MultiKeyCoefficientMap coeffCovarianceSocialCareS2e;
    // private static MultiKeyCoefficientMap coeffCovarianceSocialCareS2f; // retired process
    // private static MultiKeyCoefficientMap coeffCovarianceSocialCareS2g; // retired process
    // private static MultiKeyCoefficientMap coeffCovarianceSocialCareS2h; // retired process
    // private static MultiKeyCoefficientMap coeffCovarianceSocialCareS2i; // retired process
    // private static MultiKeyCoefficientMap coeffCovarianceSocialCareS2j; // retired process
    // private static MultiKeyCoefficientMap coeffCovarianceSocialCareS2k; // retired process
    private static MultiKeyCoefficientMap coeffCovarianceSocialCareS3a;
    private static MultiKeyCoefficientMap coeffCovarianceSocialCareS3b;
    private static MultiKeyCoefficientMap coeffCovarianceSocialCareS3c;
    private static MultiKeyCoefficientMap coeffCovarianceSocialCareS3d;
    // private static MultiKeyCoefficientMap coeffCovarianceSocialCareS3e; // retired process

    //Pension wealth
    private static MultiKeyCoefficientMap coeffCovariancePensionWealthPW1a;
    private static MultiKeyCoefficientMap coeffCovariancePensionWealthPW1b;
    private static MultiKeyCoefficientMap coeffCovariancePensionWealthPW1c;
    private static MultiKeyCoefficientMap coeffCovariancePensionWealthPW1d;
    private static MultiKeyCoefficientMap coeffCovariancePensionWealthPW1e;
    private static MultiKeyCoefficientMap coeffCovariancePensionWealthPW1f;
    private static MultiKeyCoefficientMap coeffCovariancePensionWealthPW2a;
    private static MultiKeyCoefficientMap coeffCovariancePensionWealthPW2b;
    private static MultiKeyCoefficientMap coeffCovariancePensionWealthPW2c;

    //Housing wealth
    private static MultiKeyCoefficientMap coeffCovariancePensionWealthHW1a;
    private static MultiKeyCoefficientMap coeffCovariancePensionWealthHW1b;
    private static MultiKeyCoefficientMap coeffCovariancePensionWealthHW1c;
    private static MultiKeyCoefficientMap coeffCovariancePensionWealthHW1d;
    private static MultiKeyCoefficientMap coeffCovariancePensionWealthHW2a;
    private static MultiKeyCoefficientMap coeffCovariancePensionWealthHW2b;
    private static MultiKeyCoefficientMap coeffCovariancePensionWealthHW2c;
    private static MultiKeyCoefficientMap coeffCovariancePensionWealthHW2d;

    //Financial wealth
    private static MultiKeyCoefficientMap coeffCovarianceFinancialWealthFW1a;
    private static MultiKeyCoefficientMap coeffCovarianceFinancialWealthFW2a;
    private static MultiKeyCoefficientMap coeffCovarianceFinancialWealthFW2b;
    private static MultiKeyCoefficientMap coeffCovarianceFinancialWealthFW2c;
    private static MultiKeyCoefficientMap coeffCovarianceFinancialWealthFW2d;

    //Unemployment
    private static MultiKeyCoefficientMap coeffCovarianceUnemploymentJ1;
    // Legacy U1 coefficient maps retained for binary/source compatibility with old callers.
    private static MultiKeyCoefficientMap coeffCovarianceUnemploymentU1a;
    private static MultiKeyCoefficientMap coeffCovarianceUnemploymentU1b;
    private static MultiKeyCoefficientMap coeffCovarianceUnemploymentU1c;
    private static MultiKeyCoefficientMap coeffCovarianceUnemploymentU1d;

    //Financial distress
    private static MultiKeyCoefficientMap coeffCovarianceFinancialDistress;

    //Mental health
    private static MultiKeyCoefficientMap coeffCovarianceHM1Level; //Step 1 coefficients for mental health
    private static MultiKeyCoefficientMap coeffCovarianceHM2LevelMales; //Step 2 coefficients for mental health for males
    private static MultiKeyCoefficientMap coeffCovarianceHM2LevelFemales;
    // private static MultiKeyCoefficientMap coeffCovarianceHM2LevelMalesU25; //Step 2 coefficient for males under 25 in GQH estimation, we'll skip this for now
    // private static MultiKeyCoefficientMap coeffCovarianceHM2LevelFemalesU25;

    private static MultiKeyCoefficientMap coeffCovarianceHM1Case;
    private static MultiKeyCoefficientMap coeffCovarianceHM2CaseMales;
    private static MultiKeyCoefficientMap coeffCovarianceHM2CaseFemales;

    //Health
    private static MultiKeyCoefficientMap coeffCovarianceDHE_MCS1;
    private static MultiKeyCoefficientMap coeffCovarianceDHE_MCS2Males;
    private static MultiKeyCoefficientMap coeffCovarianceDHE_MCS2Females;
    private static MultiKeyCoefficientMap coeffCovarianceDHE_MCS2MalesU25;
    private static MultiKeyCoefficientMap coeffCovarianceDHE_MCS2FemalesU25;

    private static MultiKeyCoefficientMap coeffCovarianceDHE_PCS1;
    private static MultiKeyCoefficientMap coeffCovarianceDHE_PCS2Males;
    private static MultiKeyCoefficientMap coeffCovarianceDHE_PCS2Females;
    private static MultiKeyCoefficientMap coeffCovarianceDHE_PCS2MalesU25;
    private static MultiKeyCoefficientMap coeffCovarianceDHE_PCS2FemalesU25;

    private static MultiKeyCoefficientMap coeffCovarianceDLS1;
    private static MultiKeyCoefficientMap coeffCovarianceDLS2Males;
    private static MultiKeyCoefficientMap coeffCovarianceDLS2Females;

    private static MultiKeyCoefficientMap coeffCovarianceEQ5D;

    //Education
    private static MultiKeyCoefficientMap coeffCovarianceEducationE1a;
    private static MultiKeyCoefficientMap coeffCovarianceEducationE1b;
    private static MultiKeyCoefficientMap coeffCovarianceEducationE2;

    //Partnership
    private static MultiKeyCoefficientMap coeffCovariancePartnershipU1; //Probit enter partnership if in continuous education
    // private static MultiKeyCoefficientMap coeffCovariancePartnershipU1b; //Probit enter partnership if not in continuous education
    private static MultiKeyCoefficientMap coeffCovariancePartnershipU2; //Probit exit partnership (females)


    //Fertility
    private static MultiKeyCoefficientMap coeffCovarianceFertilityF1; //Probit fertility if in continuous education

    //Income
    private static MultiKeyCoefficientMap coeffCovarianceIncomeI1a; //Linear regression non-employment non-benefit income if in continuous education
    private static MultiKeyCoefficientMap coeffCovarianceIncomeI1b; //Linear regression non-employment non-benefit income if not in continuous education
    private static MultiKeyCoefficientMap coeffCovarianceIncomeI2b;
    private static MultiKeyCoefficientMap coeffCovarianceIncomeI3a; //Capital income if in continuous education
    private static MultiKeyCoefficientMap coeffCovarianceIncomeI3b; //Capital income if not in continuous education
    // private static MultiKeyCoefficientMap coeffCovarianceIncomeI3c; //Pension income for those aged over 50 who are not in continuous education
    // private static MultiKeyCoefficientMap coeffCovarianceIncomeI4a;
    // private static MultiKeyCoefficientMap coeffCovarianceIncomeI4b; //Pension income for those already retired
    // private static MultiKeyCoefficientMap coeffCovarianceIncomeI5a; //Pension income for those moving from employment to retirement
    // private static MultiKeyCoefficientMap coeffCovarianceIncomeI6a_selection, coeffCovarianceIncomeI6b_amount; // Selection equation for receiving pension income for those in retirement (I6a) and amount in levels (I6b), in the initial simulated year
    // private static MultiKeyCoefficientMap coeffCovarianceIncomeI3a_selection; //Probability of receiving capital income if in continuous education
    // private static MultiKeyCoefficientMap coeffCovarianceIncomeI3b_selection; //Probability of receiving capital income if not in continuous education
    // private static MultiKeyCoefficientMap coeffCovarianceIncomeI5a_selection; //Selection equation for receiving pension income for those moving from employment to retirement

    //Homeownership
    private static MultiKeyCoefficientMap coeffCovarianceHomeownership; //Probit regression assigning homeownership status

    //Wages
    private static MultiKeyCoefficientMap coeffCovarianceWagesMales, coeffCovarianceWagesMalesNE, coeffCovarianceWagesMalesE;
    private static MultiKeyCoefficientMap coeffCovarianceWagesFemales, coeffCovarianceWagesFemalesNE, coeffCovarianceWagesFemalesE;

    //Labour Market
    private static MultiKeyCoefficientMap coeffCovarianceEmploymentSelectionMales, coeffCovarianceEmploymentSelectionMalesNE, coeffCovarianceEmploymentSelectionMalesE;
    private static MultiKeyCoefficientMap coeffCovarianceEmploymentSelectionFemales, coeffCovarianceEmploymentSelectionFemalesNE, coeffCovarianceEmploymentSelectionFemalesE;
    private static MultiKeyCoefficientMap coeffLabourSupplyUtilityMales;
    private static MultiKeyCoefficientMap coeffLabourSupplyUtilityFemales;
    private static MultiKeyCoefficientMap coeffLabourSupplyUtilityACMales; //Adult children, male
    private static MultiKeyCoefficientMap coeffLabourSupplyUtilityACFemales; //Adult children, female
    private static MultiKeyCoefficientMap coeffLabourSupplyUtilityCouples;
    private static MultiKeyCoefficientMap coeffLabourSupplyUtilitySingleDep;

    // coefficients for Covid-19 labour supply models below
    // Initialisation
    private static MultiKeyCoefficientMap coeffCovarianceC19LS_SE;
    // Transitions
    // From lagged state "employed"
    private static MultiKeyCoefficientMap coeffC19LS_E1_NE; // For multi probit regressions, have to specify coefficients for each possible outcome, with "no changes" being the baseline. NE is not-employed.
    private static MultiKeyCoefficientMap coeffC19LS_E1_SE; // self-employed
    private static MultiKeyCoefficientMap coeffC19LS_E1_FF; // furloughed full
    private static MultiKeyCoefficientMap coeffC19LS_E1_FX; // furloughed flex
    private static MultiKeyCoefficientMap coeffC19LS_E1_SC; // some changes
    // From lagged state "furloughed full"
    private static MultiKeyCoefficientMap coeffC19LS_FF1_E; // employed
    private static MultiKeyCoefficientMap coeffC19LS_FF1_FX; // furloughed flex
    private static MultiKeyCoefficientMap coeffC19LS_FF1_NE; // not-employed
    private static MultiKeyCoefficientMap coeffC19LS_FF1_SE; // self-employed
    // From lagged state "furloughed flex"
    private static MultiKeyCoefficientMap coeffC19LS_FX1_E; // employed
    private static MultiKeyCoefficientMap coeffC19LS_FX1_FF; // furloughed flex
    private static MultiKeyCoefficientMap coeffC19LS_FX1_NE; // not-employed
    private static MultiKeyCoefficientMap coeffC19LS_FX1_SE; // self-employed
    // From lagged state "self-employed"
    private static MultiKeyCoefficientMap coeffC19LS_S1_E; // employed
    private static MultiKeyCoefficientMap coeffC19LS_S1_NE; // not-employed
    // From lagged state "not-employed"
    private static MultiKeyCoefficientMap coeffC19LS_U1_E; // employed
    private static MultiKeyCoefficientMap coeffC19LS_U1_SE; // self-employed

    // Define maps that the above coefficients are bundled into
    private static Map<Les_transitions_E1, MultiKeyCoefficientMap> coeffC19LS_E1Map;
    private static Map<Les_transitions_FF1, MultiKeyCoefficientMap> coeffC19LS_FF1Map;
    private static Map<Les_transitions_FX1, MultiKeyCoefficientMap> coeffC19LS_FX1Map;
    private static Map<Les_transitions_S1, MultiKeyCoefficientMap> coeffC19LS_S1Map;
    private static Map<Les_transitions_U1, MultiKeyCoefficientMap> coeffC19LS_U1Map;

    // Hours of work
    private static MultiKeyCoefficientMap coeffC19LS_E2a;
    private static MultiKeyCoefficientMap coeffC19LS_E2b;
    private static MultiKeyCoefficientMap coeffC19LS_F2a;
    private static MultiKeyCoefficientMap coeffC19LS_F2b;
    private static MultiKeyCoefficientMap coeffC19LS_F2c;
    private static MultiKeyCoefficientMap coeffC19LS_S2a;
    private static MultiKeyCoefficientMap coeffC19LS_U2a;

    // Probability of receiving SEISS
    private static MultiKeyCoefficientMap coeffC19LS_S3;

    //Leaving parental home
    private static  MultiKeyCoefficientMap coeffCovarianceLeaveHomeP1;

    //Retirement
    private static MultiKeyCoefficientMap coeffCovarianceRetirementR1a;
    private static MultiKeyCoefficientMap coeffCovarianceRetirementR1b;

    //Childcare

    public static final int MAX_CHILD_AGE_FOR_FORMAL_CARE = 14;
    private static MultiKeyCoefficientMap coeffCovarianceChildcareC1a;
    private static MultiKeyCoefficientMap coeffCovarianceChildcareC1b;

    ///////////////////////////////////////////////////////////STATISTICS FOR VALIDATION/////////////////////////////////////////////
    //Share of students by age
    private static MultiKeyCoefficientMap validationStudentsByAge;

    //Share of students by demRgn
    private static MultiKeyCoefficientMap validationStudentsByRegion;

    //Education level of over 17 year olds
    private static MultiKeyCoefficientMap validationEducationLevel;

    //Education level by age group
    private static MultiKeyCoefficientMap validationEducationLevelByAge;

    //Education level by demRgn
    private static MultiKeyCoefficientMap validationEducationLevelByRegion;

    //Share of couple by demRgn
    private static MultiKeyCoefficientMap validationPartneredShareByRegion;

    //Share of disabled by age
    private static MultiKeyCoefficientMap validationDisabledByAge;

    private static MultiKeyCoefficientMap validationDisabledByGender;

    //Health by age
    private static MultiKeyCoefficientMap validationHealthByAge;

    //Mental health by age and demSex
    private static MultiKeyCoefficientMap validationMentalHealthByAge;

    //Psychological distress cases by age and demSex
    private static MultiKeyCoefficientMap validationPsychDistressByAge, validationPsychDistressByAgeLow, validationPsychDistressByAgeMed, validationPsychDistressByAgeHigh;


    // Health
    private static MultiKeyCoefficientMap validationHealthMCSByAge, validationHealthPCSByAge;

    // Life Satisfaction
    private static MultiKeyCoefficientMap validationLifeSatisfactionByAge;

    //Employment by demSex
    private static MultiKeyCoefficientMap validationEmploymentByGender;

    //Employment by demSex and age
    private static MultiKeyCoefficientMap validationEmploymentByAgeAndGender;

    //Employment by maternity
    private static MultiKeyCoefficientMap validationEmploymentByMaternity;

    //Employment by demSex and demRgn
    private static MultiKeyCoefficientMap validationEmploymentByGenderAndRegion;

    private static MultiKeyCoefficientMap validationLabourSupplyByEducation;

    //Activity status
    private static MultiKeyCoefficientMap validationActivityStatus;

    //Homeownership status for benefit units
    private static MultiKeyCoefficientMap validationHomeownershipBenefitUnits;

    //Gross earnings yearly by education and demSex (for employed persons)
    private static MultiKeyCoefficientMap validationGrossEarningsByGenderAndEducation;

    //Hourly wages by education and demSex (for employed persons)
    private static MultiKeyCoefficientMap validationLhwByGenderAndEducation;

    //Hours worked weekly by education and demSex (for employed persons)
    private static MultiKeyCoefficientMap hourlyWageByGenderAndEducation;

    /////////////////////////////////////////////////////////////////// REGRESSION OBJECTS //////////////////////////////////////////

    //Health
    private static GeneralisedOrderedRegression<Dhe> regHealthH1;
    private static BinomialRegression<Indicator> regHealthH2;

    //Social care
    // private static LinearRegression regSocialCareS1b; // retired process
    private static BinomialRegression<Indicator> regNeedCareS2a;
    private static BinomialRegression<Indicator> regReceiveCareS2b;
    private static MultinomialRegression<SocialCareReceiptS2c> regSocialCareMarketS2c;
    private static LinearRegression regInformalCareHoursS2d;
    private static LinearRegression regFormalCareHoursS2e;
    // private static MultinomialRegression regNotPartnerInformalCareS2f; // retired process
    // private static LinearRegression regPartnerCareHoursS2g; // retired process
    // private static LinearRegression regDaughterCareHoursS2h; // retired process
    // private static LinearRegression regSonCareHoursS2i; // retired process
    // private static LinearRegression regOtherCareHoursS2j; // retired process
    // private static LinearRegression regFormalCareHoursS2k; // retired process
    private static BinomialRegression<Indicator> regCarePartnerProvCareToOtherS3a;
    private static BinomialRegression<Indicator> regNoCarePartnerProvCareToOtherS3b;
    private static OrderedRegression<CareHoursProvidedCategory> regCareHoursProvS3c;
    private static OrderedRegression<CareHoursProvidedCategory> regCareHoursProvS3d;
    // private static LinearRegression regCareHoursProvS3e; // retired process

    //Pension wealth
    private static BinomialRegression regPW1a;
    private static BinomialRegression regPW1b;
    private static BinomialRegression regPW2a;
    private static BinomialRegression regPW2b;
    private static MultinomialRegression regPW1c;
    private static MultinomialRegression regPW1e;
    private static LinearRegression regPW1d;
    private static LinearRegression regPW1f;
    private static LinearRegression regPW2c;

    //Housing wealth
    private static BinomialRegression regHW1a;
    private static BinomialRegression regHW1b;
    private static LinearRegression regHW1c;
    private static LinearRegression regHW1d;
    private static BinomialRegression regHW2a;
    private static BinomialRegression regHW2b;
    private static LinearRegression regHW2c;
    private static LinearRegression regHW2d;

    //Financial wealth
    private static LinearRegression regFW1a;
    private static BinomialRegression regFW2a;
    private static BinomialRegression regFW2b;
    private static LinearRegression regFW2c;
    private static LinearRegression regFW2d;

    //Unemployment
    private static BinomialRegression<Indicator> regUnemploymentJ1;
    // Legacy U1 regressions retained for binary/source compatibility with old callers.
    private static BinomialRegression<ReversedIndicator> regUnemploymentMaleGraduateU1a;
    private static BinomialRegression<ReversedIndicator> regUnemploymentMaleNonGraduateU1b;
    private static BinomialRegression<ReversedIndicator> regUnemploymentFemaleGraduateU1c;
    private static BinomialRegression<ReversedIndicator> regUnemploymentFemaleNonGraduateU1d;

    // Financial distress
    private static BinomialRegression<Indicator> regFinancialDistress;

    //Health mental
    private static LinearRegression regHealthHM1Level;
    private static LinearRegression regHealthHM2LevelMales;
    private static LinearRegression regHealthHM2LevelFemales;

    private static OrderedRegression<DhmGhq> regHealthHM1Case;
    private static LinearRegression regHealthHM2CaseMales;
    private static LinearRegression regHealthHM2CaseFemales;

    //Health
    private static LinearRegression regHealthMCS1;
    private static LinearRegression regHealthMCS2Males;
    private static LinearRegression regHealthMCS2Females;
    private static LinearRegression regHealthMCS2MalesU25;
    private static LinearRegression regHealthMCS2FemalesU25;

    private static LinearRegression regHealthPCS1;
    private static LinearRegression regHealthPCS2Males;
    private static LinearRegression regHealthPCS2Females;
    private static LinearRegression regHealthPCS2MalesU25;
    private static LinearRegression regHealthPCS2FemalesU25;

    private static LinearRegression regLifeSatisfaction1;
    private static LinearRegression regLifeSatisfaction2Males;
    private static LinearRegression regLifeSatisfaction2Females;

    private static LinearRegression regHealthEQ5D;

    //Education
    private static BinomialRegression<Indicator> regEducationE1a;
    private static BinomialRegression<Indicator> regEducationE1b;
    private static GeneralisedOrderedRegression<EducationLevel> regEducationE2;

    //Partnership
    private static BinomialRegression<Indicator> regPartnershipU1;
    private static BinomialRegression<ReversedIndicator> regPartnershipU2;


    //Fertility
    private static BinomialRegression<Indicator> regFertilityF1;

    //Income
    private static BinomialRegression<Indicator> regIncomeI1a;
    private static LinearRegression regIncomeI1b;
    private static LinearRegression regIncomeI2b;
    private static BinomialRegression<Indicator> regIncomeI3a;
    private static LinearRegression regIncomeI3b;
    // private static LinearRegression regIncomeI3c;
    // private static LinearRegression regIncomeI4a;
    // private static LinearRegression regIncomeI4b;
    // private static LinearRegression regIncomeI5a;
    // private static LinearRegression regIncomeI6b_amount;
    // private static BinomialRegression regIncomeI3a_selection;
    // private static BinomialRegression regIncomeI3b_selection;
    // private static BinomialRegression regIncomeI5a_selection;
    // private static BinomialRegression regIncomeI6a_selection;

    //Homeownership
    private static BinomialRegression<Indicator> regHomeownershipHO1a;

    private static MultinomialRegression<Education> regEducationLevel;

    //New simple educ level
    private static MultinomialRegression<Education> regSimpleEducLevel;

    //For Labour market
    private static LinearRegression regWagesMales;
    private static LinearRegression regWagesMalesE;
    private static LinearRegression regWagesMalesNE;
    private static LinearRegression regWagesFemales, regWagesFemalesE, regWagesFemalesNE;

    private static LinearRegression regEmploymentSelectionMale, regEmploymentSelectionMaleE, regEmploymentSelectionMaleNE;		//To calculate Inverse Mills Ratio for Heckman Two-Step Procedure
    private static LinearRegression regEmploymentSelectionFemale, regEmploymentSelectionFemaleE, regEmploymentSelectionFemaleNE;	//To calculate Inverse Mills Ratio for Heckman Two-Step Procedure
    private static NormalDistribution standardNormalDistribution;	//To sample the inverse mills ratio

    private static LinearRegression regLabourSupplyUtilityMales;
    private static LinearRegression regLabourSupplyUtilityFemales;
    private static LinearRegression regLabourSupplyUtilitySingleDep;
    private static LinearRegression regLabourSupplyUtilityACMales;
    private static LinearRegression regLabourSupplyUtilityACFemales;
    private static LinearRegression regLabourSupplyUtilityCouples;

    // Covid-19 labour transitions regressions below
    // Initialisation
    private static BinomialRegression<Indicator> regC19LS_SE; // Assigns self-employed status in the simulated population
    // Transitions
    private static MultinomialRegression<Les_transitions_E1> regC19LS_E1;  // Models transitions from employment
    private static MultinomialRegression<Les_transitions_FF1> regC19LS_FF1;  // Models transitions from furlough full
    private static MultinomialRegression<Les_transitions_FX1> regC19LS_FX1;  // Models transitions from furlough flex
    private static MultinomialRegression<Les_transitions_S1> regC19LS_S1;  // Models transitions from self-employment
    private static MultinomialRegression<Les_transitions_U1> regC19LS_U1;  // Models transitions from non-employment
    // Hours of work
    private static LinearRegression regC19LS_E2a;
    private static LinearRegression regC19LS_E2b;
    private static LinearRegression regC19LS_F2a;
    private static LinearRegression regC19LS_F2b;
    private static LinearRegression regC19LS_F2c;
    private static LinearRegression regC19LS_S2a;
    private static LinearRegression regC19LS_U2a;

    // Probability of SEISS
    private static BinomialRegression<Indicator> regC19LS_S3;

    //Leaving parental home
    private static BinomialRegression<Indicator> regLeaveHomeP1a;

    //Retirement
    private static BinomialRegression<Indicator> regRetirementR1a;
    private static BinomialRegression<Indicator> regRetirementR1b;

    //Childcare
    private static BinomialRegression<Indicator> regChildcareC1a;
    private static LinearRegression regChildcareC1b;

    private static Set<Region> countryRegions;
    private static Map<Region, Double> unemploymentRatesByRegion;
    public static boolean isFixTimeTrend;
    public static Integer timeTrendStopsIn;
    public static boolean flagFormalChildcare;
    public static boolean flagSocialCare;
    public static boolean flagSuppressChildcareCosts;
    public static boolean flagSuppressSocialCareCosts;
    public static boolean donorPoolAveraging;
    public static boolean taxDonorUpratingByWage;
    public static boolean lifetimeIncomeImpute;

    public static double realInterestRateInnov;
    public static double disposableIncomeFromLabourInnov;


    // Add missing alignment regressors with zero values so alignment can adjust them at runtime.
    private static void addFixedCostRegressors(MultiKeyCoefficientMap map, List<String> regressors) {
        for (String reg : regressors) {
            if ((reg.equals("AlignmentFixedCostMen") || reg.equals("AlignmentFixedCostWomen")
                    || reg.equals("AlignmentSingleDepMen") || reg.equals("AlignmentSingleDepWomen"))
                    && map.getValue(reg) == null) {
                // Infer the format from an existing coefficient
                Object sample = map.getValue("IncomeDiv100");
                if (sample instanceof Object[]) {
                    map.putValue(reg, new Object[]{0.0});
                } else {
                    map.putValue(reg, 0.0);
                }
            }
        }
    }
    /**
     *
     * METHOD TO LOAD PARAMETERS FOR GIVEN COUNTRY
     * @param country
     */
    public static void loadParameters(Country country, int maxAgeModel, boolean enableIntertemporalOptimisations,
                                      boolean projectFormalChildcare, boolean projectSocialCare, boolean donorPoolAveraging1,
                                      boolean taxDonorUpratingByWage1, boolean fixTimeTrend, boolean defaultToTimeSeriesAverages,
                                      boolean taxDBMatches, Integer timeTrendStops, int startYearModel, int endYearModel,
                                      double interestRateInnov1, double disposableIncomeFromLabourInnov1,
                                      boolean flagSuppressChildcareCosts1, boolean flagSuppressSocialCareCosts1,
                                      boolean lifetimeIncomeImpute1) {

        // display a dialog box to let the user know what is happening
        System.out.println("Loading model parameters");
        System.out.flush();

        maxAge = maxAgeModel;
        startYear = startYearModel;
        endYear = endYearModel;

        UKMODpolicySchedule = calculateUKMODpolicySchedule(country);
        taxDonorInputFileName = "population_" + country;
        populationInitialisationInputFileName = "population_initial_" + country;
        setCountryRegions(country);
        setEnableIntertemporalOptimisations(enableIntertemporalOptimisations);
        String countryString = country.toString();
        loadTimeSeriesFactorMaps(country);
        ukhlsHoursDistribution = USE_UKHLS_LHW_DISTRIBUTION ? UkhlsHoursDistribution.load(MODEL_PARAMETERS_DIRECTORY + UkhlsHoursDistribution.FILE_NAME) : null;
        instantiateAlignmentMaps();

        SAVINGS_RATE = 0.056;
        saveImperfectTaxDBMatches = taxDBMatches;

        flagDefaultToTimeSeriesAverages = defaultToTimeSeriesAverages;
        isFixTimeTrend = fixTimeTrend;
        timeTrendStopsIn = timeTrendStops;
        flagFormalChildcare = projectFormalChildcare;
        flagSocialCare = projectSocialCare;
        flagSuppressChildcareCosts = flagSuppressChildcareCosts1;
        flagSuppressSocialCareCosts = flagSuppressSocialCareCosts1;
        donorPoolAveraging = donorPoolAveraging1;
        taxDonorUpratingByWage = taxDonorUpratingByWage1;
        realInterestRateInnov = interestRateInnov1;
        disposableIncomeFromLabourInnov = disposableIncomeFromLabourInnov1;
        lifetimeIncomeImpute = lifetimeIncomeImpute1;
        fixedRetireAge = ExcelAssistant.loadCoefficientMap(SCENARIO_DIRECTORY + "scenario_retirementAgeFixed.xlsx", countryString, 1);

        // alignment parameters
        populationProjections = ExcelAssistant.loadCoefficientMap(ALIGNMENT_DIRECTORY + populationProjectionFilename, countryString, 3);
        setMapBounds(MapBounds.Population, countryString);

        //Partnership type frequencies
        partnershipTypesFrequency = ExcelAssistant.loadCoefficientMap(Parameters.getInputDirectory() + "/alignment_files/partnershipTypes2.xlsx", countryString, 2);
        partnershipTypesFrequencyByGenderAndRegion = new LinkedHashMap<Gender, MultiKeyMap<Region, Double>>();	//Create a map of maps to store the frequencies

        //Mortality rates
        mortalityProbabilityByGenderAgeYear = ExcelAssistant.loadCoefficientMap(PROJECTIONS_DIRECTORY + "projections_mortality.xlsx", "MortalityByGenderAgeYear", 2);
        setMapBounds(MapBounds.Mortality, countryString);

        //Fertility rates:
        fertilityProjectionsByYear = ExcelAssistant.loadCoefficientMap(PROJECTIONS_DIRECTORY + "projections_fertility.xlsx", "FertilityByYear", 1);
        setMapBounds(MapBounds.Fertility, countryString);

        //Lifetime incomes
        equivalisedIncomeByGenderAgeYear = ExcelAssistant.loadCoefficientMap(REGRESSION_DIRECTORY + "reg_lifetime_incomes.xlsx", "geometric_means", 2);
        setMapBounds(MapBounds.EquivalisedIncome, countryString);
        mapRealGDPperCapita = ExcelAssistant.loadCoefficientMap(REGRESSION_DIRECTORY + "reg_lifetime_incomes.xlsx", "gdp_pc", 1, 1);
        coeffLifetimeIncome1a = ExcelAssistant.loadCoefficientMap(REGRESSION_DIRECTORY + "reg_lifetime_incomes.xlsx", "LI1a", 1);
        coeffLifetimeIncome1b = ExcelAssistant.loadCoefficientMap(REGRESSION_DIRECTORY + "reg_lifetime_incomes.xlsx", "LI1b", 1);
        coeffLifetimeIncome2a = ExcelAssistant.loadCoefficientMap(REGRESSION_DIRECTORY + "reg_lifetime_incomes.xlsx", "LI2a", 1);
        coeffLifetimeIncome2b = ExcelAssistant.loadCoefficientMap(REGRESSION_DIRECTORY + "reg_lifetime_incomes.xlsx", "LI2b", 1);

        //RMSE
        coefficientMapRMSE = ExcelAssistant.loadCoefficientMap(REGRESSION_DIRECTORY + "reg_RMSE.xlsx", countryString, 1);

        //Employments on furlough
        employmentsFurloughedFull = ExcelAssistant.loadCoefficientMap(SCENARIO_DIRECTORY + "scenario_employments_furloughed.xlsx", "FullFurlough", 2);
        employmentsFurloughedFlex = ExcelAssistant.loadCoefficientMap(SCENARIO_DIRECTORY + "scenario_employments_furloughed.xlsx", "FlexibleFurlough", 2);

        //The Raw maps contain the estimates and covariance matrices, from which we bootstrap at the start of each simulation

        //Heckman model employment selection
        coeffCovarianceEmploymentSelectionMalesE = loadRegressionCoefficientMap(REGRESSION_DIRECTORY + "reg_employment_selection.xlsx", "W1mb-sel");
        coeffCovarianceEmploymentSelectionMalesNE = loadRegressionCoefficientMap(REGRESSION_DIRECTORY + "reg_employment_selection.xlsx", "W1ma-sel");
        coeffCovarianceEmploymentSelectionFemalesE = loadRegressionCoefficientMap(REGRESSION_DIRECTORY + "reg_employment_selection.xlsx", "W1fb-sel");
        coeffCovarianceEmploymentSelectionFemalesNE = loadRegressionCoefficientMap(REGRESSION_DIRECTORY + "reg_employment_selection.xlsx", "W1fa-sel");

        // Wages
        coeffCovarianceWagesMalesE = ExcelAssistant.loadCoefficientMap(REGRESSION_DIRECTORY + "reg_wages.xlsx", "W1mb", 1);
        coeffCovarianceWagesMalesNE = ExcelAssistant.loadCoefficientMap(REGRESSION_DIRECTORY + "reg_wages.xlsx", "W1ma", 1);
        coeffCovarianceWagesFemalesE = ExcelAssistant.loadCoefficientMap(REGRESSION_DIRECTORY + "reg_wages.xlsx", "W1fb", 1);
        coeffCovarianceWagesFemalesNE = ExcelAssistant.loadCoefficientMap(REGRESSION_DIRECTORY + "reg_wages.xlsx", "W1fa", 1);

        //Labour Supply coefficients from Zhechun's estimates on the EM input data
        //Employment alignment adjusts *fixed-cost* -> add the relevant alignment fixed-cost regressors to each subgroup
        coeffLabourSupplyUtilityMales = loadRegressionCoefficientMap(REGRESSION_DIRECTORY + "reg_labourSupplyUtility.xlsx", "Single_Males");

        coeffLabourSupplyUtilityFemales = loadRegressionCoefficientMap(REGRESSION_DIRECTORY + "reg_labourSupplyUtility.xlsx", "Single_Females");

        coeffLabourSupplyUtilitySingleDep = loadRegressionCoefficientMap(REGRESSION_DIRECTORY + "reg_labourSupplyUtility.xlsx", "SingleDep");

        coeffLabourSupplyUtilityACMales = loadRegressionCoefficientMap(REGRESSION_DIRECTORY + "reg_labourSupplyUtility.xlsx", "SingleAC_Males");

        coeffLabourSupplyUtilityACFemales = loadRegressionCoefficientMap(REGRESSION_DIRECTORY + "reg_labourSupplyUtility.xlsx", "SingleAC_Females");

        coeffLabourSupplyUtilityCouples = loadRegressionCoefficientMap(REGRESSION_DIRECTORY + "reg_labourSupplyUtility.xlsx", "Couples");

        //Heckman model employment selection
        coeffCovarianceEmploymentSelectionMalesE = loadRegressionCoefficientMap(REGRESSION_DIRECTORY + "reg_employment_selection.xlsx", "W1mb-sel");
        coeffCovarianceEmploymentSelectionMalesNE = loadRegressionCoefficientMap(REGRESSION_DIRECTORY + "reg_employment_selection.xlsx", "W1ma-sel");
        coeffCovarianceEmploymentSelectionFemalesE = loadRegressionCoefficientMap(REGRESSION_DIRECTORY + "reg_employment_selection.xlsx", "W1fb-sel");
        coeffCovarianceEmploymentSelectionFemalesNE = loadRegressionCoefficientMap(REGRESSION_DIRECTORY + "reg_employment_selection.xlsx", "W1fa-sel");

        // Load coefficients for Covid-19 labour supply models
        // Coefficients for process assigning simulated people to self-employment
        coeffCovarianceC19LS_SE = ExcelAssistant.loadCoefficientMap(REGRESSION_DIRECTORY + "reg_labourCovid19.xlsx", "C19LS_SE", 1);

        // Transitions from lagged state: employed
        coeffC19LS_E1_NE = ExcelAssistant.loadCoefficientMap(REGRESSION_DIRECTORY + "reg_labourCovid19.xlsx", "C19LS_E1_NE", 1);
        coeffC19LS_E1_SE = ExcelAssistant.loadCoefficientMap(REGRESSION_DIRECTORY + "reg_labourCovid19.xlsx", "C19LS_E1_SE", 1);
        coeffC19LS_E1_FF = ExcelAssistant.loadCoefficientMap(REGRESSION_DIRECTORY + "reg_labourCovid19.xlsx", "C19LS_E1_FF", 1);
        coeffC19LS_E1_FX = ExcelAssistant.loadCoefficientMap(REGRESSION_DIRECTORY + "reg_labourCovid19.xlsx", "C19LS_E1_FX", 1);
        coeffC19LS_E1_SC = ExcelAssistant.loadCoefficientMap(REGRESSION_DIRECTORY + "reg_labourCovid19.xlsx", "C19LS_E1_SC", 1);

        // Transitions from lagged state: furloughed full
        coeffC19LS_FF1_E = ExcelAssistant.loadCoefficientMap(REGRESSION_DIRECTORY + "reg_labourCovid19.xlsx", "C19LS_FF1_E", 1);
        coeffC19LS_FF1_FX = ExcelAssistant.loadCoefficientMap(REGRESSION_DIRECTORY + "reg_labourCovid19.xlsx", "C19LS_FF1_FX", 1);
        coeffC19LS_FF1_NE = ExcelAssistant.loadCoefficientMap(REGRESSION_DIRECTORY + "reg_labourCovid19.xlsx", "C19LS_FF1_NE", 1);
        coeffC19LS_FF1_SE = ExcelAssistant.loadCoefficientMap(REGRESSION_DIRECTORY + "reg_labourCovid19.xlsx", "C19LS_FF1_SE", 1);

        // Transitions from lagged state: furloughed flex
        coeffC19LS_FX1_E = ExcelAssistant.loadCoefficientMap(REGRESSION_DIRECTORY + "reg_labourCovid19.xlsx", "C19LS_FX1_E", 1);
        coeffC19LS_FX1_FF = ExcelAssistant.loadCoefficientMap(REGRESSION_DIRECTORY + "reg_labourCovid19.xlsx", "C19LS_FX1_FF", 1);
        coeffC19LS_FX1_NE = ExcelAssistant.loadCoefficientMap(REGRESSION_DIRECTORY + "reg_labourCovid19.xlsx", "C19LS_FX1_NE", 1);
        coeffC19LS_FX1_SE = ExcelAssistant.loadCoefficientMap(REGRESSION_DIRECTORY + "reg_labourCovid19.xlsx", "C19LS_FX1_SE", 1);

        // Transitions from lagged state: self-employed
        coeffC19LS_S1_E = ExcelAssistant.loadCoefficientMap(REGRESSION_DIRECTORY + "reg_labourCovid19.xlsx", "C19LS_S1_E", 1);
        coeffC19LS_S1_NE = ExcelAssistant.loadCoefficientMap(REGRESSION_DIRECTORY + "reg_labourCovid19.xlsx", "C19LS_S1_NE", 1);

        // Transitions from lagged state: not-employed
        coeffC19LS_U1_E = ExcelAssistant.loadCoefficientMap(REGRESSION_DIRECTORY + "reg_labourCovid19.xlsx", "C19LS_U1_E", 1);
        coeffC19LS_U1_SE = ExcelAssistant.loadCoefficientMap(REGRESSION_DIRECTORY + "reg_labourCovid19.xlsx", "C19LS_U1_SE", 1);

        // For multi logit regressions, put coefficients loaded below into maps
        coeffC19LS_E1Map = new LinkedHashMap<>(); //Add only categories from Les_transitions_E1 enum which are possible destinations for transitions from employment
        coeffC19LS_E1Map.put(Les_transitions_E1.NotEmployed, coeffC19LS_E1_NE);
        coeffC19LS_E1Map.put(Les_transitions_E1.SelfEmployed, coeffC19LS_E1_SE);
        coeffC19LS_E1Map.put(Les_transitions_E1.FurloughedFull, coeffC19LS_E1_FF);
        coeffC19LS_E1Map.put(Les_transitions_E1.FurloughedFlex, coeffC19LS_E1_FX);
        coeffC19LS_E1Map.put(Les_transitions_E1.SomeChanges, coeffC19LS_E1_SC);

        coeffC19LS_FF1Map = new LinkedHashMap<>(); //Add only categories from Les_transitions_FF1 enum which are possible destinations for transitions from furlough full
        coeffC19LS_FF1Map.put(Les_transitions_FF1.Employee, coeffC19LS_FF1_E);
        coeffC19LS_FF1Map.put(Les_transitions_FF1.FurloughedFlex, coeffC19LS_FF1_FX);
        coeffC19LS_FF1Map.put(Les_transitions_FF1.NotEmployed, coeffC19LS_FF1_NE);
        coeffC19LS_FF1Map.put(Les_transitions_FF1.SelfEmployed, coeffC19LS_FF1_SE);

        coeffC19LS_FX1Map = new LinkedHashMap<>(); //Add only categories from Les_transitions_FF1 enum which are possible destinations for transitions from furlough flex
        coeffC19LS_FX1Map.put(Les_transitions_FX1.Employee, coeffC19LS_FX1_E);
        coeffC19LS_FX1Map.put(Les_transitions_FX1.FurloughedFull, coeffC19LS_FX1_FF);
        coeffC19LS_FX1Map.put(Les_transitions_FX1.NotEmployed, coeffC19LS_FX1_NE);
        coeffC19LS_FX1Map.put(Les_transitions_FX1.SelfEmployed, coeffC19LS_FX1_SE);

        coeffC19LS_S1Map = new LinkedHashMap<>(); //Add only categories from Les_transitions_S1 enum which are possible destinations for transitions from self-employment
        coeffC19LS_S1Map.put(Les_transitions_S1.Employee, coeffC19LS_S1_E);
        coeffC19LS_S1Map.put(Les_transitions_S1.NotEmployed, coeffC19LS_S1_NE);

        coeffC19LS_U1Map = new LinkedHashMap<>(); //Add only categories from Les_transitions_U1 enum which are possible destinations for transitions from non-employment
        coeffC19LS_U1Map.put(Les_transitions_U1.Employee, coeffC19LS_U1_E);
        coeffC19LS_U1Map.put(Les_transitions_U1.SelfEmployed, coeffC19LS_U1_SE);

        // Coefficients for new working hours
        coeffC19LS_E2a = ExcelAssistant.loadCoefficientMap(REGRESSION_DIRECTORY + "reg_labourCovid19.xlsx", "C19LS_E2a", 1);
        coeffC19LS_E2b = ExcelAssistant.loadCoefficientMap(REGRESSION_DIRECTORY + "reg_labourCovid19.xlsx", "C19LS_E2b", 1);
        coeffC19LS_F2a = ExcelAssistant.loadCoefficientMap(REGRESSION_DIRECTORY + "reg_labourCovid19.xlsx", "C19LS_F2a", 1);
        coeffC19LS_F2b = ExcelAssistant.loadCoefficientMap(REGRESSION_DIRECTORY + "reg_labourCovid19.xlsx", "C19LS_F2b", 1);
        coeffC19LS_F2c = ExcelAssistant.loadCoefficientMap(REGRESSION_DIRECTORY + "reg_labourCovid19.xlsx", "C19LS_F2c", 1);
        coeffC19LS_S2a = ExcelAssistant.loadCoefficientMap(REGRESSION_DIRECTORY + "reg_labourCovid19.xlsx", "C19LS_S2a", 1);
        coeffC19LS_U2a = ExcelAssistant.loadCoefficientMap(REGRESSION_DIRECTORY + "reg_labourCovid19.xlsx", "C19LS_U2a", 1);

        // Coefficients for probability of SEISS
        coeffC19LS_S3 = ExcelAssistant.loadCoefficientMap(REGRESSION_DIRECTORY + "reg_labourCovid19.xlsx", "C19LS_S3", 1);

        //Health
        coeffCovarianceHealthH1 = ExcelAssistant.loadCoefficientMap(REGRESSION_DIRECTORY + "reg_health.xlsx", "H1", 1);
        coeffCovarianceHealthH2 = ExcelAssistant.loadCoefficientMap(REGRESSION_DIRECTORY + "reg_health.xlsx", "H2", 1);

        //Social care
        // coeffCovarianceSocialCareS1b = ExcelAssistant.loadCoefficientMap(REGRESSION_DIRECTORY + "reg_socialcare.xlsx", "S1b", 1); // retired process
        coeffCovarianceSocialCareS2a = loadRegressionCoefficientMap(REGRESSION_DIRECTORY + "reg_socialcare.xlsx", "S2a");
        coeffCovarianceSocialCareS2b = loadRegressionCoefficientMap(REGRESSION_DIRECTORY + "reg_socialcare.xlsx", "S2b");
        coeffCovarianceSocialCareS2c = loadRegressionCoefficientMap(REGRESSION_DIRECTORY + "reg_socialcare.xlsx", "S2c");
        coeffCovarianceSocialCareS2d = loadRegressionCoefficientMap(REGRESSION_DIRECTORY + "reg_socialcare.xlsx", "S2d");
        coeffCovarianceSocialCareS2e = loadRegressionCoefficientMap(REGRESSION_DIRECTORY + "reg_socialcare.xlsx", "S2e");
        // coeffCovarianceSocialCareS2f = ExcelAssistant.loadCoefficientMap(REGRESSION_DIRECTORY + "reg_socialcare.xlsx", "S2f", 1); // retired process
        // coeffCovarianceSocialCareS2g = ExcelAssistant.loadCoefficientMap(REGRESSION_DIRECTORY + "reg_socialcare.xlsx", "S2g", 1); // retired process
        // coeffCovarianceSocialCareS2h = ExcelAssistant.loadCoefficientMap(REGRESSION_DIRECTORY + "reg_socialcare.xlsx", "S2h", 1); // retired process
        // coeffCovarianceSocialCareS2i = ExcelAssistant.loadCoefficientMap(REGRESSION_DIRECTORY + "reg_socialcare.xlsx", "S2i", 1); // retired process
        // coeffCovarianceSocialCareS2j = ExcelAssistant.loadCoefficientMap(REGRESSION_DIRECTORY + "reg_socialcare.xlsx", "S2j", 1); // retired process
        // coeffCovarianceSocialCareS2k = ExcelAssistant.loadCoefficientMap(REGRESSION_DIRECTORY + "reg_socialcare.xlsx", "S2k", 1); // retired process
        coeffCovarianceSocialCareS3a = loadRegressionCoefficientMap(REGRESSION_DIRECTORY + "reg_socialcare.xlsx", "S3a");
        coeffCovarianceSocialCareS3b = loadRegressionCoefficientMap(REGRESSION_DIRECTORY + "reg_socialcare.xlsx", "S3b");
        coeffCovarianceSocialCareS3c = loadRegressionCoefficientMap(REGRESSION_DIRECTORY + "reg_socialcare.xlsx", "S3c");
        coeffCovarianceSocialCareS3d = loadRegressionCoefficientMap(REGRESSION_DIRECTORY + "reg_socialcare.xlsx", "S3d");
        // coeffCovarianceSocialCareS3e = ExcelAssistant.loadCoefficientMap(REGRESSION_DIRECTORY + "reg_socialcare.xlsx", "S3e", 1); // retired process

        //Pension wealth
        coeffCovariancePensionWealthPW1a = ExcelAssistant.loadCoefficientMap(REGRESSION_DIRECTORY + "reg_wealth_pensions.xlsx", "PW1a", 1);
        coeffCovariancePensionWealthPW1b = ExcelAssistant.loadCoefficientMap(REGRESSION_DIRECTORY + "reg_wealth_pensions.xlsx", "PW1b", 1);
        coeffCovariancePensionWealthPW1c = ExcelAssistant.loadCoefficientMap(REGRESSION_DIRECTORY + "reg_wealth_pensions.xlsx", "PW1c", 1);
        coeffCovariancePensionWealthPW1d = ExcelAssistant.loadCoefficientMap(REGRESSION_DIRECTORY + "reg_wealth_pensions.xlsx", "PW1d", 1);
        coeffCovariancePensionWealthPW1e = ExcelAssistant.loadCoefficientMap(REGRESSION_DIRECTORY + "reg_wealth_pensions.xlsx", "PW1e", 1);
        coeffCovariancePensionWealthPW1f = ExcelAssistant.loadCoefficientMap(REGRESSION_DIRECTORY + "reg_wealth_pensions.xlsx", "PW1f", 1);
        coeffCovariancePensionWealthPW2a = ExcelAssistant.loadCoefficientMap(REGRESSION_DIRECTORY + "reg_wealth_pensions.xlsx", "PW2a", 1);
        coeffCovariancePensionWealthPW2b = ExcelAssistant.loadCoefficientMap(REGRESSION_DIRECTORY + "reg_wealth_pensions.xlsx", "PW2b", 1);
        coeffCovariancePensionWealthPW2c = ExcelAssistant.loadCoefficientMap(REGRESSION_DIRECTORY + "reg_wealth_pensions.xlsx", "PW2c", 1);

        //Housing wealth
        coeffCovariancePensionWealthHW1a = ExcelAssistant.loadCoefficientMap(REGRESSION_DIRECTORY + "reg_wealth_housing.xlsx", "HW1a", 1);
        coeffCovariancePensionWealthHW1b = ExcelAssistant.loadCoefficientMap(REGRESSION_DIRECTORY + "reg_wealth_housing.xlsx", "HW1b", 1);
        coeffCovariancePensionWealthHW1c = ExcelAssistant.loadCoefficientMap(REGRESSION_DIRECTORY + "reg_wealth_housing.xlsx", "HW1c", 1);
        coeffCovariancePensionWealthHW1d = ExcelAssistant.loadCoefficientMap(REGRESSION_DIRECTORY + "reg_wealth_housing.xlsx", "HW1d", 1);
        coeffCovariancePensionWealthHW2a = ExcelAssistant.loadCoefficientMap(REGRESSION_DIRECTORY + "reg_wealth_housing.xlsx", "HW2a", 1);
        coeffCovariancePensionWealthHW2b = ExcelAssistant.loadCoefficientMap(REGRESSION_DIRECTORY + "reg_wealth_housing.xlsx", "HW2b", 1);
        coeffCovariancePensionWealthHW2c = ExcelAssistant.loadCoefficientMap(REGRESSION_DIRECTORY + "reg_wealth_housing.xlsx", "HW2c", 1);
        coeffCovariancePensionWealthHW2d = ExcelAssistant.loadCoefficientMap(REGRESSION_DIRECTORY + "reg_wealth_housing.xlsx", "HW2d", 1);

        //Financial wealth
        coeffCovarianceFinancialWealthFW1a = ExcelAssistant.loadCoefficientMap(REGRESSION_DIRECTORY + "reg_wealth_financial.xlsx", "FW1a", 1);
        coeffCovarianceFinancialWealthFW2a = ExcelAssistant.loadCoefficientMap(REGRESSION_DIRECTORY + "reg_wealth_financial.xlsx", "FW2a", 1);
        coeffCovarianceFinancialWealthFW2b = ExcelAssistant.loadCoefficientMap(REGRESSION_DIRECTORY + "reg_wealth_financial.xlsx", "FW2b", 1);
        coeffCovarianceFinancialWealthFW2c = ExcelAssistant.loadCoefficientMap(REGRESSION_DIRECTORY + "reg_wealth_financial.xlsx", "FW2c", 1);
        coeffCovarianceFinancialWealthFW2d = ExcelAssistant.loadCoefficientMap(REGRESSION_DIRECTORY + "reg_wealth_financial.xlsx", "FW2d", 1);

        //Unemployment: J1 replaces the former sex/education-specific U1a-U1d models.
        coeffCovarianceUnemploymentJ1 = loadRegressionCoefficientMap(REGRESSION_DIRECTORY + "reg_unemployment.xlsx", "J1");

        //Financial distress
        coeffCovarianceFinancialDistress = safeReadExcel(REGRESSION_DIRECTORY + "reg_financial_distress.xlsx", "FinDis", 1);

        //Health mental: level and case-based
        coeffCovarianceHM1Level = safeReadExcel(REGRESSION_DIRECTORY + "reg_health_mental.xlsx", "HM1_L", 1);
        coeffCovarianceHM2LevelMales = safeReadExcel(REGRESSION_DIRECTORY + "reg_health_mental.xlsx", "HM2_Males_L", 1);
        coeffCovarianceHM2LevelFemales = safeReadExcel(REGRESSION_DIRECTORY + "reg_health_mental.xlsx", "HM2_Females_L", 1);
        coeffCovarianceHM1Case = loadRegressionCoefficientMap(REGRESSION_DIRECTORY + "reg_health_mental.xlsx", "HM1_C");
        coeffCovarianceHM2CaseMales = safeReadExcel(REGRESSION_DIRECTORY + "reg_health_mental.xlsx", "HM2_Males_C", 1);
        coeffCovarianceHM2CaseFemales = safeReadExcel(REGRESSION_DIRECTORY + "reg_health_mental.xlsx", "HM2_Females_C", 1);

        //Health
        coeffCovarianceDHE_MCS1 = safeReadExcel(REGRESSION_DIRECTORY + "reg_health_wellbeing.xlsx", "DHE_MCS1", 1);
        coeffCovarianceDHE_MCS2Males = safeReadExcel(REGRESSION_DIRECTORY + "reg_health_wellbeing.xlsx", "DHE_MCS2_Males", 1);
        coeffCovarianceDHE_MCS2Females = safeReadExcel(REGRESSION_DIRECTORY + "reg_health_wellbeing.xlsx", "DHE_MCS2_Females", 1);
        // The current wellbeing workbook no longer contains separate U25 sheets.
        // Keep the existing under-25 process entry points backed by the current
        // gender-specific estimates.
        coeffCovarianceDHE_MCS2MalesU25 = coeffCovarianceDHE_MCS2Males;
        coeffCovarianceDHE_MCS2FemalesU25 = coeffCovarianceDHE_MCS2Females;

        coeffCovarianceDHE_PCS1 = safeReadExcel(REGRESSION_DIRECTORY + "reg_health_wellbeing.xlsx", "DHE_PCS1", 1);
        coeffCovarianceDHE_PCS2Males = safeReadExcel(REGRESSION_DIRECTORY + "reg_health_wellbeing.xlsx", "DHE_PCS2_Males", 1);
        coeffCovarianceDHE_PCS2Females = safeReadExcel(REGRESSION_DIRECTORY + "reg_health_wellbeing.xlsx", "DHE_PCS2_Females", 1);
        coeffCovarianceDHE_PCS2MalesU25 = coeffCovarianceDHE_PCS2Males;
        coeffCovarianceDHE_PCS2FemalesU25 = coeffCovarianceDHE_PCS2Females;

        coeffCovarianceDLS1 = safeReadExcel(REGRESSION_DIRECTORY + "reg_health_wellbeing.xlsx", "DLS1", 1);
        coeffCovarianceDLS2Males = safeReadExcel(REGRESSION_DIRECTORY + "reg_health_wellbeing.xlsx", "DLS2_Males", 1);
        coeffCovarianceDLS2Females = safeReadExcel(REGRESSION_DIRECTORY + "reg_health_wellbeing.xlsx", "DLS2_Females", 1);

        loadEQ5DParameters(countryString);

        //Life satisfaction
//        coeffCovarianceDLS1 = ExcelAssistant.loadCoefficientMap(REGRESSION_DIRECTORY + "reg_lifesatisfaction.xlsx", "DLS1", 1, columnsLifeSatisfaction1);

        //Education
        coeffCovarianceEducationE1a = ExcelAssistant.loadCoefficientMap(REGRESSION_DIRECTORY + "reg_education.xlsx", "E1a", 1);
        coeffCovarianceEducationE1b = ExcelAssistant.loadCoefficientMap(REGRESSION_DIRECTORY + "reg_education.xlsx", "E1b", 1);
        coeffCovarianceEducationE2 = ExcelAssistant.loadCoefficientMap(REGRESSION_DIRECTORY + "reg_education.xlsx", "E2", 1);

        //Partnership
        coeffCovariancePartnershipU1 = loadRegressionCoefficientMap(REGRESSION_DIRECTORY + "reg_partnership.xlsx", "U1");
        coeffCovariancePartnershipU2 = loadRegressionCoefficientMap(REGRESSION_DIRECTORY + "reg_partnership.xlsx", "U2");
        meanCovarianceParametricMatching = ExcelAssistant.loadCoefficientMap(SCENARIO_DIRECTORY + "scenario_parametricMatching.xlsx", "Parameters", 1);

        //Fertility
        coeffCovarianceFertilityF1 = ExcelAssistant.loadCoefficientMap(REGRESSION_DIRECTORY + "reg_fertility.xlsx", "F1", 1);

        //Income
        coeffCovarianceIncomeI1a = ExcelAssistant.loadCoefficientMap(REGRESSION_DIRECTORY + "reg_income.xlsx", "I1a", 1);
        coeffCovarianceIncomeI1b = ExcelAssistant.loadCoefficientMap(REGRESSION_DIRECTORY + "reg_income.xlsx", "I1b", 1);
        coeffCovarianceIncomeI2b = ExcelAssistant.loadCoefficientMap(REGRESSION_DIRECTORY + "reg_income.xlsx", "I2b", 1);
        coeffCovarianceIncomeI3a = ExcelAssistant.loadCoefficientMap(REGRESSION_DIRECTORY + "reg_income.xlsx", "I3a", 1);
        coeffCovarianceIncomeI3b = ExcelAssistant.loadCoefficientMap(REGRESSION_DIRECTORY + "reg_income.xlsx", "I3b", 1);

        //Leaving parental home
        coeffCovarianceLeaveHomeP1 = ExcelAssistant.loadCoefficientMap(REGRESSION_DIRECTORY + "reg_leave_parental_home.xlsx", "P1", 1);

        //Homeownership
        coeffCovarianceHomeownership = ExcelAssistant.loadCoefficientMap(REGRESSION_DIRECTORY + "reg_home_ownership.xlsx", "HO1", 1);

        //Retirement
        coeffCovarianceRetirementR1a = ExcelAssistant.loadCoefficientMap(REGRESSION_DIRECTORY + "reg_retirement.xlsx", "R1a", 1);
        coeffCovarianceRetirementR1b = ExcelAssistant.loadCoefficientMap(REGRESSION_DIRECTORY + "reg_retirement.xlsx", "R1b", 1);

        //Childcare
        coeffCovarianceChildcareC1a = ExcelAssistant.loadCoefficientMap(REGRESSION_DIRECTORY + "reg_childcarecost.xlsx", "C1a", 1);
        coeffCovarianceChildcareC1b = ExcelAssistant.loadCoefficientMap(REGRESSION_DIRECTORY + "reg_childcarecost.xlsx", "C1b", 1);

        //Bootstrap the coefficients
        if(bootstrapAll) {
            resetBootstrapTrace();
            if (systemOut) {
                // Validate coefficient maps for null covariance cells before bootstrapping.
                validateCoefficientMapsForBootstrap(new Object[][]{
                    {"coeffCovarianceWagesMalesE", coeffCovarianceWagesMalesE},
                    {"coeffCovarianceWagesMalesNE", coeffCovarianceWagesMalesNE},
                    {"coeffCovarianceWagesFemalesE", coeffCovarianceWagesFemalesE},
                    {"coeffCovarianceWagesFemalesNE", coeffCovarianceWagesFemalesNE},
                    {"coeffCovarianceEmploymentSelectionMalesE", coeffCovarianceEmploymentSelectionMalesE},
                    {"coeffCovarianceEmploymentSelectionMalesNE", coeffCovarianceEmploymentSelectionMalesNE},
                    {"coeffCovarianceEmploymentSelectionFemalesE", coeffCovarianceEmploymentSelectionFemalesE},
                    {"coeffCovarianceEmploymentSelectionFemalesNE", coeffCovarianceEmploymentSelectionFemalesNE},
                    {"coeffLabourSupplyUtilityMales", coeffLabourSupplyUtilityMales},
                    {"coeffLabourSupplyUtilityFemales", coeffLabourSupplyUtilityFemales},
                    {"coeffLabourSupplyUtilitySingleDep", coeffLabourSupplyUtilitySingleDep},
                    {"coeffLabourSupplyUtilityACMales", coeffLabourSupplyUtilityACMales},
                    {"coeffLabourSupplyUtilityACFemales", coeffLabourSupplyUtilityACFemales},
                    {"coeffLabourSupplyUtilityCouples", coeffLabourSupplyUtilityCouples},
                    {"coeffCovarianceEducationE1a", coeffCovarianceEducationE1a},
                    {"coeffCovarianceEducationE1b", coeffCovarianceEducationE1b},
                    {"coeffCovarianceEducationE2", coeffCovarianceEducationE2},
                    {"coeffCovarianceHealthH1", coeffCovarianceHealthH1},
                    {"coeffCovarianceHealthH2", coeffCovarianceHealthH2},
                    {"coeffCovarianceHM1Level", coeffCovarianceHM1Level},
                    {"coeffCovarianceHM2LevelMales", coeffCovarianceHM2LevelMales},
                    {"coeffCovarianceHM2LevelFemales", coeffCovarianceHM2LevelFemales},
                    {"coeffCovarianceHM1Case", coeffCovarianceHM1Case},
                    {"coeffCovarianceHM2CaseMales", coeffCovarianceHM2CaseMales},
                    {"coeffCovarianceHM2CaseFemales", coeffCovarianceHM2CaseFemales},
                    {"coeffCovarianceDHE_MCS1", coeffCovarianceDHE_MCS1},
                    {"coeffCovarianceDHE_MCS2Males", coeffCovarianceDHE_MCS2Males},
                    {"coeffCovarianceDHE_MCS2Females", coeffCovarianceDHE_MCS2Females},
                    {"coeffCovarianceDHE_PCS1", coeffCovarianceDHE_PCS1},
                    {"coeffCovarianceDHE_PCS2Males", coeffCovarianceDHE_PCS2Males},
                    {"coeffCovarianceDHE_PCS2Females", coeffCovarianceDHE_PCS2Females},
                    {"coeffCovarianceDLS1", coeffCovarianceDLS1},
                    {"coeffCovarianceDLS2Males", coeffCovarianceDLS2Males},
                    {"coeffCovarianceDLS2Females", coeffCovarianceDLS2Females},
                    // {"coeffCovarianceSocialCareS1b", coeffCovarianceSocialCareS1b}, // retired process
                    {"coeffCovarianceSocialCareS2a", coeffCovarianceSocialCareS2a},
                    {"coeffCovarianceSocialCareS2b", coeffCovarianceSocialCareS2b},
                    {"coeffCovarianceSocialCareS2c", coeffCovarianceSocialCareS2c},
                    {"coeffCovarianceSocialCareS2d", coeffCovarianceSocialCareS2d},
                    {"coeffCovarianceSocialCareS2e", coeffCovarianceSocialCareS2e},
                    // {"coeffCovarianceSocialCareS2f", coeffCovarianceSocialCareS2f}, // retired process
                    // {"coeffCovarianceSocialCareS2g", coeffCovarianceSocialCareS2g}, // retired process
                    // {"coeffCovarianceSocialCareS2h", coeffCovarianceSocialCareS2h}, // retired process
                    // {"coeffCovarianceSocialCareS2i", coeffCovarianceSocialCareS2i}, // retired process
                    // {"coeffCovarianceSocialCareS2j", coeffCovarianceSocialCareS2j}, // retired process
                    // {"coeffCovarianceSocialCareS2k", coeffCovarianceSocialCareS2k}, // retired process
                    {"coeffCovarianceSocialCareS3a", coeffCovarianceSocialCareS3a},
                    {"coeffCovarianceSocialCareS3b", coeffCovarianceSocialCareS3b},
                    {"coeffCovarianceSocialCareS3c", coeffCovarianceSocialCareS3c},
                    {"coeffCovarianceSocialCareS3d", coeffCovarianceSocialCareS3d},
                    {"coeffCovariancePensionWealthPW1a", coeffCovariancePensionWealthPW1a},
                    {"coeffCovariancePensionWealthPW1b", coeffCovariancePensionWealthPW1b},
                    {"coeffCovariancePensionWealthPW1c", coeffCovariancePensionWealthPW1c},
                    {"coeffCovariancePensionWealthPW1d", coeffCovariancePensionWealthPW1d},
                    {"coeffCovariancePensionWealthPW1e", coeffCovariancePensionWealthPW1e},
                    {"coeffCovariancePensionWealthPW1f", coeffCovariancePensionWealthPW1f},
                    {"coeffCovariancePensionWealthPW2a", coeffCovariancePensionWealthPW2a},
                    {"coeffCovariancePensionWealthPW2b", coeffCovariancePensionWealthPW2b},
                    {"coeffCovariancePensionWealthPW2c", coeffCovariancePensionWealthPW2c},
                    {"coeffCovariancePensionWealthHW1a", coeffCovariancePensionWealthHW1a},
                    {"coeffCovariancePensionWealthHW1b", coeffCovariancePensionWealthHW1b},
                    {"coeffCovariancePensionWealthHW1c", coeffCovariancePensionWealthHW1c},
                    {"coeffCovariancePensionWealthHW1d", coeffCovariancePensionWealthHW1d},
                    {"coeffCovariancePensionWealthHW2a", coeffCovariancePensionWealthHW2a},
                    {"coeffCovarianceFinancialWealthFW1a", coeffCovarianceFinancialWealthFW1a},
                    {"coeffCovarianceFinancialWealthFW2a", coeffCovarianceFinancialWealthFW2a},
                    {"coeffCovarianceFinancialWealthFW2b", coeffCovarianceFinancialWealthFW2b},
                    {"coeffCovarianceFinancialWealthFW2c", coeffCovarianceFinancialWealthFW2c},
                    {"coeffCovarianceFinancialWealthFW2d", coeffCovarianceFinancialWealthFW2d},
                    // {"coeffCovarianceSocialCareS3e", coeffCovarianceSocialCareS3e}, // retired process
                    {"coeffCovarianceEquivalisedIncomeMales", coeffLifetimeIncome1a},
                    {"coeffCovarianceEquivalisedIncomeFemales", coeffLifetimeIncome1b},
                    {"coeffCovarianceEquivalisedIncomeDynamics", coeffLifetimeIncome2a},
                    {"coeffCovarianceEquivalisedIncomeDynamics2", coeffLifetimeIncome2b},
                    {"coeffCovarianceUnemploymentJ1", coeffCovarianceUnemploymentJ1},
                    {"coeffCovarianceIncomeI1a", coeffCovarianceIncomeI1a},
                    {"coeffCovarianceIncomeI1b", coeffCovarianceIncomeI1b},
                    {"coeffCovarianceIncomeI2b", coeffCovarianceIncomeI2b},
                    {"coeffCovarianceIncomeI3a", coeffCovarianceIncomeI3a},
                    {"coeffCovarianceIncomeI3b", coeffCovarianceIncomeI3b},
                    {"coeffCovarianceLeaveHomeP1", coeffCovarianceLeaveHomeP1},
                    {"coeffCovarianceHomeownership", coeffCovarianceHomeownership},
                    {"coeffCovarianceRetirementR1a", coeffCovarianceRetirementR1a},
                    {"coeffCovarianceRetirementR1b", coeffCovarianceRetirementR1b},
                    {"coeffCovarianceChildcareC1a", coeffCovarianceChildcareC1a},
                    {"coeffCovarianceChildcareC1b", coeffCovarianceChildcareC1b},
                    {"coeffCovariancePartnershipU1", coeffCovariancePartnershipU1},
                    {"coeffCovariancePartnershipU2", coeffCovariancePartnershipU2},
                    {"coeffCovarianceFertilityF1", coeffCovarianceFertilityF1},
                });
            }

            //Wages
            //coeffCovarianceWagesMales = RegressionUtils.bootstrap(coeffCovarianceWagesMales);
            coeffCovarianceWagesMalesE = bootstrapWithTrace("coeffCovarianceWagesMalesE", coeffCovarianceWagesMalesE);
            coeffCovarianceWagesMalesNE = bootstrapWithTrace("coeffCovarianceWagesMalesNE", coeffCovarianceWagesMalesNE);
            //coeffCovarianceWagesFemales = RegressionUtils.bootstrap(coeffCovarianceWagesFemales);
            coeffCovarianceWagesFemalesE = bootstrapWithTrace("coeffCovarianceWagesFemalesE", coeffCovarianceWagesFemalesE);
            coeffCovarianceWagesFemalesNE = bootstrapWithTrace("coeffCovarianceWagesFemalesNE", coeffCovarianceWagesFemalesNE);

            //Employment selection
            //coeffCovarianceEmploymentSelectionMales = RegressionUtils.bootstrap(coeffCovarianceEmploymentSelectionMales);
            coeffCovarianceEmploymentSelectionMalesE = bootstrapWithTrace("coeffCovarianceEmploymentSelectionMalesE", coeffCovarianceEmploymentSelectionMalesE);
            coeffCovarianceEmploymentSelectionMalesNE = bootstrapWithTrace("coeffCovarianceEmploymentSelectionMalesNE", coeffCovarianceEmploymentSelectionMalesNE);
            //coeffCovarianceEmploymentSelectionFemales = RegressionUtils.bootstrap(coeffCovarianceEmploymentSelectionFemales);
            coeffCovarianceEmploymentSelectionFemalesE = bootstrapWithTrace("coeffCovarianceEmploymentSelectionFemalesE", coeffCovarianceEmploymentSelectionFemalesE);
            coeffCovarianceEmploymentSelectionFemalesNE = bootstrapWithTrace("coeffCovarianceEmploymentSelectionFemalesNE", coeffCovarianceEmploymentSelectionFemalesNE);

            //Labour supply utility
            coeffLabourSupplyUtilityMales = bootstrapWithTrace("coeffLabourSupplyUtilityMales", coeffLabourSupplyUtilityMales);

            coeffLabourSupplyUtilityFemales = bootstrapWithTrace("coeffLabourSupplyUtilityFemales", coeffLabourSupplyUtilityFemales);
            coeffLabourSupplyUtilitySingleDep = bootstrapWithTrace("coeffLabourSupplyUtilitySingleDep", coeffLabourSupplyUtilitySingleDep);

            coeffLabourSupplyUtilityACMales = bootstrapWithTrace("coeffLabourSupplyUtilityACMales", coeffLabourSupplyUtilityACMales);
            coeffLabourSupplyUtilityACFemales = bootstrapWithTrace("coeffLabourSupplyUtilityACFemales", coeffLabourSupplyUtilityACFemales);

            coeffLabourSupplyUtilityCouples = bootstrapWithTrace("coeffLabourSupplyUtilityCouples", coeffLabourSupplyUtilityCouples);



            //Education
            coeffCovarianceEducationE1a = bootstrapWithTrace("coeffCovarianceEducationE1a", coeffCovarianceEducationE1a);
            coeffCovarianceEducationE1b = bootstrapWithTrace("coeffCovarianceEducationE1b", coeffCovarianceEducationE1b);
            coeffCovarianceEducationE2 = bootstrapWithTrace("coeffCovarianceEducationE2", coeffCovarianceEducationE2);

            //Health
            coeffCovarianceHealthH1 = bootstrapWithTrace("coeffCovarianceHealthH1", coeffCovarianceHealthH1);//Note that this overrides the original coefficient map with bootstrapped values
            coeffCovarianceHealthH2 = bootstrapWithTrace("coeffCovarianceHealthH2", coeffCovarianceHealthH2);
            coeffCovarianceHM1Level = bootstrapWithTrace("coeffCovarianceHM1Level", coeffCovarianceHM1Level);
            coeffCovarianceHM2LevelMales = bootstrapWithTrace("coeffCovarianceHM2LevelMales", coeffCovarianceHM2LevelMales);
            coeffCovarianceHM2LevelFemales = bootstrapWithTrace("coeffCovarianceHM2LevelFemales", coeffCovarianceHM2LevelFemales);
            coeffCovarianceHM1Case = bootstrapWithTrace("coeffCovarianceHM1Case", coeffCovarianceHM1Case);
            coeffCovarianceHM2CaseMales = bootstrapWithTrace("coeffCovarianceHM2CaseMales", coeffCovarianceHM2CaseMales);
            coeffCovarianceHM2CaseFemales = bootstrapWithTrace("coeffCovarianceHM2CaseFemales", coeffCovarianceHM2CaseFemales);
            coeffCovarianceDHE_MCS1 = bootstrapWithTrace("coeffCovarianceDHE_MCS1", coeffCovarianceDHE_MCS1);
            coeffCovarianceDHE_MCS2Males = bootstrapWithTrace("coeffCovarianceDHE_MCS2Males", coeffCovarianceDHE_MCS2Males);
            coeffCovarianceDHE_MCS2Females = bootstrapWithTrace("coeffCovarianceDHE_MCS2Females", coeffCovarianceDHE_MCS2Females);
            coeffCovarianceDHE_PCS1 = bootstrapWithTrace("coeffCovarianceDHE_PCS1", coeffCovarianceDHE_PCS1);
            coeffCovarianceDHE_PCS2Males = bootstrapWithTrace("coeffCovarianceDHE_PCS2Males", coeffCovarianceDHE_PCS2Males);
            coeffCovarianceDHE_PCS2Females = bootstrapWithTrace("coeffCovarianceDHE_PCS2Females", coeffCovarianceDHE_PCS2Females);
            coeffCovarianceDHE_MCS2MalesU25 = coeffCovarianceDHE_MCS2Males;
            coeffCovarianceDHE_MCS2FemalesU25 = coeffCovarianceDHE_MCS2Females;
            coeffCovarianceDHE_PCS2MalesU25 = coeffCovarianceDHE_PCS2Males;
            coeffCovarianceDHE_PCS2FemalesU25 = coeffCovarianceDHE_PCS2Females;
            coeffCovarianceDLS1 = bootstrapWithTrace("coeffCovarianceDLS1", coeffCovarianceDLS1);
            coeffCovarianceDLS2Males = bootstrapWithTrace("coeffCovarianceDLS2Males", coeffCovarianceDLS2Males);
            coeffCovarianceDLS2Females = bootstrapWithTrace("coeffCovarianceDLS2Females", coeffCovarianceDLS2Females);

            //Social care
            // coeffCovarianceSocialCareS1b = RegressionUtils.bootstrap(coeffCovarianceSocialCareS1b); // retired process
            coeffCovarianceSocialCareS2a = bootstrapWithTrace("coeffCovarianceSocialCareS2a", coeffCovarianceSocialCareS2a);
            coeffCovarianceSocialCareS2b = bootstrapWithTrace("coeffCovarianceSocialCareS2b", coeffCovarianceSocialCareS2b);
            coeffCovarianceSocialCareS2c = bootstrapWithTrace("coeffCovarianceSocialCareS2c", coeffCovarianceSocialCareS2c);
            coeffCovarianceSocialCareS2d = bootstrapWithTrace("coeffCovarianceSocialCareS2d", coeffCovarianceSocialCareS2d);
            coeffCovarianceSocialCareS2e = bootstrapWithTrace("coeffCovarianceSocialCareS2e", coeffCovarianceSocialCareS2e);
            // coeffCovarianceSocialCareS2f = RegressionUtils.bootstrap(coeffCovarianceSocialCareS2f); // retired process
            // coeffCovarianceSocialCareS2g = RegressionUtils.bootstrap(coeffCovarianceSocialCareS2g); // retired process
            // coeffCovarianceSocialCareS2h = RegressionUtils.bootstrap(coeffCovarianceSocialCareS2h); // retired process
            // coeffCovarianceSocialCareS2i = RegressionUtils.bootstrap(coeffCovarianceSocialCareS2i); // retired process
            // coeffCovarianceSocialCareS2j = RegressionUtils.bootstrap(coeffCovarianceSocialCareS2j); // retired process
            // coeffCovarianceSocialCareS2k = RegressionUtils.bootstrap(coeffCovarianceSocialCareS2k); // retired process
            coeffCovarianceSocialCareS3a = bootstrapWithTrace("coeffCovarianceSocialCareS3a", coeffCovarianceSocialCareS3a);
            coeffCovarianceSocialCareS3b = bootstrapWithTrace("coeffCovarianceSocialCareS3b", coeffCovarianceSocialCareS3b);
            coeffCovarianceSocialCareS3c = bootstrapWithTrace("coeffCovarianceSocialCareS3c", coeffCovarianceSocialCareS3c);
            coeffCovarianceSocialCareS3d = bootstrapWithTrace("coeffCovarianceSocialCareS3d", coeffCovarianceSocialCareS3d);
            // coeffCovarianceSocialCareS3e = RegressionUtils.bootstrap(coeffCovarianceSocialCareS3e); // retired process

            //Pension wealth
            coeffCovariancePensionWealthPW1a = bootstrapWithTrace("coeffCovariancePensionWealthPW1a", coeffCovariancePensionWealthPW1a);
            coeffCovariancePensionWealthPW1b = bootstrapWithTrace("coeffCovariancePensionWealthPW1b", coeffCovariancePensionWealthPW1b);
            coeffCovariancePensionWealthPW1c = bootstrapWithTrace("coeffCovariancePensionWealthPW1c", coeffCovariancePensionWealthPW1c);
            coeffCovariancePensionWealthPW1d = bootstrapWithTrace("coeffCovariancePensionWealthPW1d", coeffCovariancePensionWealthPW1d);
            coeffCovariancePensionWealthPW1e = bootstrapWithTrace("coeffCovariancePensionWealthPW1e", coeffCovariancePensionWealthPW1e);
            coeffCovariancePensionWealthPW1f = bootstrapWithTrace("coeffCovariancePensionWealthPW1f", coeffCovariancePensionWealthPW1f);
            coeffCovariancePensionWealthPW2a = bootstrapWithTrace("coeffCovariancePensionWealthPW2a", coeffCovariancePensionWealthPW2a);
            coeffCovariancePensionWealthPW2b = bootstrapWithTrace("coeffCovariancePensionWealthPW2b", coeffCovariancePensionWealthPW2b);
            coeffCovariancePensionWealthPW2c = bootstrapWithTrace("coeffCovariancePensionWealthPW2c", coeffCovariancePensionWealthPW2c);

            //Housing wealth
            coeffCovariancePensionWealthHW1a = bootstrapWithTrace("coeffCovariancePensionWealthHW1a", coeffCovariancePensionWealthHW1a);
            coeffCovariancePensionWealthHW1b = bootstrapWithTrace("coeffCovariancePensionWealthHW1b", coeffCovariancePensionWealthHW1b);
            coeffCovariancePensionWealthHW1c = bootstrapWithTrace("coeffCovariancePensionWealthHW1c", coeffCovariancePensionWealthHW1c);
            coeffCovariancePensionWealthHW1d = bootstrapWithTrace("coeffCovariancePensionWealthHW1d", coeffCovariancePensionWealthHW1d);
            coeffCovariancePensionWealthHW2a = bootstrapWithTrace("coeffCovariancePensionWealthHW2a", coeffCovariancePensionWealthHW2a);
            coeffCovariancePensionWealthHW2b = bootstrapWithTrace("coeffCovariancePensionWealthHW2b", coeffCovariancePensionWealthHW2b);
            coeffCovariancePensionWealthHW2c = bootstrapWithTrace("coeffCovariancePensionWealthHW2c", coeffCovariancePensionWealthHW2c);
            coeffCovariancePensionWealthHW2d = bootstrapWithTrace("coeffCovariancePensionWealthHW2d", coeffCovariancePensionWealthHW2d);

            //Financial wealth
            coeffCovarianceFinancialWealthFW1a = bootstrapWithTrace("coeffCovarianceFinancialWealthFW1a", coeffCovarianceFinancialWealthFW1a);
            coeffCovarianceFinancialWealthFW2a = bootstrapWithTrace("coeffCovarianceFinancialWealthFW2a", coeffCovarianceFinancialWealthFW2a);
            coeffCovarianceFinancialWealthFW2b = bootstrapWithTrace("coeffCovarianceFinancialWealthFW2b", coeffCovarianceFinancialWealthFW2b);
            coeffCovarianceFinancialWealthFW2c = bootstrapWithTrace("coeffCovarianceFinancialWealthFW2c", coeffCovarianceFinancialWealthFW2c);
            coeffCovarianceFinancialWealthFW2d = bootstrapWithTrace("coeffCovarianceFinancialWealthFW2d", coeffCovarianceFinancialWealthFW2d);

            //lifetime incomes
            coeffLifetimeIncome1a = bootstrapWithTrace("coeffCovarianceEquivalisedIncomeMales", coeffLifetimeIncome1a);
            coeffLifetimeIncome1b = bootstrapWithTrace("coeffCovarianceEquivalisedIncomeFemales", coeffLifetimeIncome1b);
            coeffLifetimeIncome2a = bootstrapWithTrace("coeffCovarianceEquivalisedIncomeDynamics", coeffLifetimeIncome2a);
            coeffLifetimeIncome2b = bootstrapWithTrace("coeffCovarianceEquivalisedIncomeDynamics2", coeffLifetimeIncome2b);

            //Unemployment
            coeffCovarianceUnemploymentJ1 = bootstrapWithTrace("coeffCovarianceUnemploymentJ1", coeffCovarianceUnemploymentJ1);

            //Non-labour income
            coeffCovarianceIncomeI1a = bootstrapWithTrace("coeffCovarianceIncomeI1a", coeffCovarianceIncomeI1a);// Commented out as not used any more since income is split.
            coeffCovarianceIncomeI1b = bootstrapWithTrace("coeffCovarianceIncomeI1b", coeffCovarianceIncomeI1b);// Commented out as not used any more since income is split.
            coeffCovarianceIncomeI2b = bootstrapWithTrace("coeffCovarianceIncomeI2b", coeffCovarianceIncomeI2b);
            coeffCovarianceIncomeI3a = bootstrapWithTrace("coeffCovarianceIncomeI3a", coeffCovarianceIncomeI3a);
            coeffCovarianceIncomeI3b = bootstrapWithTrace("coeffCovarianceIncomeI3b", coeffCovarianceIncomeI3b);
            //coeffCovarianceIncomeI3c = RegressionUtils.bootstrap(coeffCovarianceIncomeI3c);
            //coeffCovarianceIncomeI4a = RegressionUtils.bootstrap(coeffCovarianceIncomeI4a);
            // coeffCovarianceIncomeI4b = RegressionUtils.bootstrap(coeffCovarianceIncomeI4b);
            // coeffCovarianceIncomeI5a = RegressionUtils.bootstrap(coeffCovarianceIncomeI5a);
            //coeffCovarianceIncomeI6a_selection = RegressionUtils.bootstrap(coeffCovarianceIncomeI6a_selection);
            //coeffCovarianceIncomeI6b_amount = RegressionUtils.bootstrap(coeffCovarianceIncomeI6b_amount);
            // coeffCovarianceIncomeI3a_selection = RegressionUtils.bootstrap(coeffCovarianceIncomeI3a_selection);
            // coeffCovarianceIncomeI3b_selection = RegressionUtils.bootstrap(coeffCovarianceIncomeI3b_selection);
            // coeffCovarianceIncomeI5a_selection = RegressionUtils.bootstrap(coeffCovarianceIncomeI5a_selection);

            //Leave parental home
            coeffCovarianceLeaveHomeP1 = bootstrapWithTrace("coeffCovarianceLeaveHomeP1", coeffCovarianceLeaveHomeP1);

            //Homeownership
            coeffCovarianceHomeownership = bootstrapWithTrace("coeffCovarianceHomeownership", coeffCovarianceHomeownership);

            //Retirement
            coeffCovarianceRetirementR1a = bootstrapWithTrace("coeffCovarianceRetirementR1a", coeffCovarianceRetirementR1a);
            coeffCovarianceRetirementR1b = bootstrapWithTrace("coeffCovarianceRetirementR1b", coeffCovarianceRetirementR1b);

            //Childcare
            coeffCovarianceChildcareC1a = bootstrapWithTrace("coeffCovarianceChildcareC1a", coeffCovarianceChildcareC1a);
            coeffCovarianceChildcareC1b = bootstrapWithTrace("coeffCovarianceChildcareC1b", coeffCovarianceChildcareC1b);

            //Specification of some processes depends on the country:
            coeffCovariancePartnershipU1 = bootstrapWithTrace("coeffCovariancePartnershipU1", coeffCovariancePartnershipU1);
            // coeffCovariancePartnershipU1b = RegressionUtils.bootstrap(coeffCovariancePartnershipU1b);
            coeffCovariancePartnershipU2 = bootstrapWithTrace("coeffCovariancePartnershipU2", coeffCovariancePartnershipU2);
            coeffCovarianceFertilityF1 = bootstrapWithTrace("coeffCovarianceFertilityF1", coeffCovarianceFertilityF1);

        }


        addFixedCostRegressors(coeffLabourSupplyUtilityMales, List.of("AlignmentFixedCostMen"));
        addFixedCostRegressors(coeffLabourSupplyUtilityFemales, List.of("AlignmentFixedCostWomen"));
        addFixedCostRegressors(coeffLabourSupplyUtilitySingleDep, List.of(
                "AlignmentFixedCostMen",
                "AlignmentFixedCostWomen",
                "AlignmentSingleDepMen",
                "AlignmentSingleDepWomen"
        ));
        addFixedCostRegressors(coeffLabourSupplyUtilityACMales, List.of("AlignmentFixedCostMen"));
        addFixedCostRegressors(coeffLabourSupplyUtilityACFemales, List.of("AlignmentFixedCostWomen"));
        addFixedCostRegressors(coeffLabourSupplyUtilityCouples, List.of("AlignmentFixedCostMen", "AlignmentFixedCostWomen"));

        //Health
        regHealthH1 = new GeneralisedOrderedRegression<>(RegressionType.GenOrderedLogit, Dhe.class, coeffCovarianceHealthH1);
        regHealthH2 = new BinomialRegression<>(RegressionType.Probit, Indicator.class, coeffCovarianceHealthH2);

        //Social care
        // regSocialCareS1b = new LinearRegression(coeffCovarianceSocialCareS1b); // retired process
        regNeedCareS2a = new BinomialRegression<>(RegressionType.Probit, Indicator.class, coeffCovarianceSocialCareS2a);
        regReceiveCareS2b = new BinomialRegression<>(RegressionType.Probit, Indicator.class, coeffCovarianceSocialCareS2b);
        regSocialCareMarketS2c = new MultinomialRegression<>(RegressionType.MultinomialLogit, SocialCareReceiptS2c.class, coeffCovarianceSocialCareS2c);
        regInformalCareHoursS2d = new LinearRegression(coeffCovarianceSocialCareS2d);
        regFormalCareHoursS2e = new LinearRegression(coeffCovarianceSocialCareS2e);
        // regNotPartnerInformalCareS2f = new MultinomialRegression<>(RegressionType.MultinomialLogit, NotPartnerInformalCarer.class, coeffCovarianceSocialCareS2f); // retired process
        // regPartnerCareHoursS2g = new LinearRegression(coeffCovarianceSocialCareS2g); // retired process
        // regDaughterCareHoursS2h = new LinearRegression(coeffCovarianceSocialCareS2h); // retired process
        // regSonCareHoursS2i = new LinearRegression(coeffCovarianceSocialCareS2i); // retired process
        // regOtherCareHoursS2j = new LinearRegression(coeffCovarianceSocialCareS2j); // retired process
        // regFormalCareHoursS2k = new LinearRegression(coeffCovarianceSocialCareS2k); // retired process
        regCarePartnerProvCareToOtherS3a = new BinomialRegression<>(RegressionType.Probit, Indicator.class, coeffCovarianceSocialCareS3a);
        regNoCarePartnerProvCareToOtherS3b = new BinomialRegression<>(RegressionType.Probit, Indicator.class, coeffCovarianceSocialCareS3b);
        regCareHoursProvS3c = new OrderedRegression<>(RegressionType.OrderedLogit, CareHoursProvidedCategory.class, coeffCovarianceSocialCareS3c);
        regCareHoursProvS3d = new OrderedRegression<>(RegressionType.OrderedLogit, CareHoursProvidedCategory.class, coeffCovarianceSocialCareS3d);
        // regCareHoursProvS3e = new LinearRegression(coeffCovarianceSocialCareS3e); // retired process

        //Pension wealth
        regPW1a = new BinomialRegression(RegressionType.Logit, Indicator.class, coeffCovariancePensionWealthPW1a);
        regPW1b = new BinomialRegression(RegressionType.Logit, Indicator.class, coeffCovariancePensionWealthPW1b);
        regPW1c = new MultinomialRegression<>(RegressionType.MultinomialLogit, PensionContribRate.class, coeffCovariancePensionWealthPW1c);
        regPW1d = new LinearRegression(coeffCovariancePensionWealthPW1d);
        regPW1e = new MultinomialRegression<>(RegressionType.MultinomialLogit, PensionContribRate.class, coeffCovariancePensionWealthPW1e);
        regPW1f = new LinearRegression(coeffCovariancePensionWealthPW1f);
        regPW2a = new BinomialRegression(RegressionType.Logit, Indicator.class, coeffCovariancePensionWealthPW2a);
        regPW2b = new BinomialRegression(RegressionType.Logit, Indicator.class, coeffCovariancePensionWealthPW2b);
        regPW2c = new LinearRegression(coeffCovariancePensionWealthPW2c);

        //Housing wealth
        regHW1a = new BinomialRegression(RegressionType.Logit, Indicator.class, coeffCovariancePensionWealthHW1a);
        regHW1b = new BinomialRegression(RegressionType.Logit, Indicator.class, coeffCovariancePensionWealthHW1b);
        regHW1c = new LinearRegression(coeffCovariancePensionWealthHW1c);
        regHW1d = new LinearRegression(coeffCovariancePensionWealthHW1d);
        regHW2a = new BinomialRegression(RegressionType.Logit, Indicator.class, coeffCovariancePensionWealthHW2a);
        regHW2b = new BinomialRegression(RegressionType.Logit, Indicator.class, coeffCovariancePensionWealthHW2b);
        regHW2c = new LinearRegression(coeffCovariancePensionWealthHW2c);
        regHW2d = new LinearRegression(coeffCovariancePensionWealthHW2d);

        //Financial wealth
        regFW1a = new LinearRegression(coeffCovarianceFinancialWealthFW1a);
        regFW2a = new BinomialRegression(RegressionType.Logit, Indicator.class, coeffCovarianceFinancialWealthFW2a);
        regFW2b = new BinomialRegression(RegressionType.Logit, Indicator.class, coeffCovarianceFinancialWealthFW2b);
        regFW2c = new LinearRegression(coeffCovarianceFinancialWealthFW2c);
        regFW2d = new LinearRegression(coeffCovarianceFinancialWealthFW2d);

        //lifetime incomes
        regLifetimeIncome1a = new LinearRegression(coeffLifetimeIncome1a);
        regLifetimeIncome1b = new LinearRegression(coeffLifetimeIncome1b);
        regLifetimeIncome2a = new LinearRegression(coeffLifetimeIncome2a);
        regLifetimeIncome2b = new LinearRegression(coeffLifetimeIncome2b);

        //Unemployment
        regUnemploymentJ1 = new BinomialRegression<>(RegressionType.Probit, Indicator.class, coeffCovarianceUnemploymentJ1);

        //Financial distress
        regFinancialDistress = new BinomialRegression<>(RegressionType.Logit, Indicator.class, coeffCovarianceFinancialDistress);

        //Health mental
        regHealthHM1Level = new LinearRegression(coeffCovarianceHM1Level);
        regHealthHM2LevelMales = new LinearRegression(coeffCovarianceHM2LevelMales);
        regHealthHM2LevelFemales = new LinearRegression(coeffCovarianceHM2LevelFemales);

        regHealthHM1Case = new OrderedRegression<>(RegressionType.OrderedLogit,DhmGhq.class,coeffCovarianceHM1Case);
        regHealthHM2CaseMales = new LinearRegression(coeffCovarianceHM2CaseMales);
        regHealthHM2CaseFemales = new LinearRegression(coeffCovarianceHM2CaseFemales);

        //Health
        regHealthMCS1 = new LinearRegression(coeffCovarianceDHE_MCS1);
        regHealthMCS2Males = new LinearRegression(coeffCovarianceDHE_MCS2Males);
        regHealthMCS2Females = new LinearRegression(coeffCovarianceDHE_MCS2Females);
        regHealthMCS2MalesU25 = new LinearRegression(coeffCovarianceDHE_MCS2MalesU25);
        regHealthMCS2FemalesU25 = new LinearRegression(coeffCovarianceDHE_MCS2FemalesU25);
        regHealthPCS1 = new LinearRegression(coeffCovarianceDHE_PCS1);
        regHealthPCS2Males = new LinearRegression(coeffCovarianceDHE_PCS2Males);
        regHealthPCS2Females = new LinearRegression(coeffCovarianceDHE_PCS2Females);
        regHealthPCS2MalesU25 = new LinearRegression(coeffCovarianceDHE_PCS2MalesU25);
        regHealthPCS2FemalesU25 = new LinearRegression(coeffCovarianceDHE_PCS2FemalesU25);
        regLifeSatisfaction1 = new LinearRegression(coeffCovarianceDLS1);
        regLifeSatisfaction2Males = new LinearRegression(coeffCovarianceDLS2Males);
        regLifeSatisfaction2Females = new LinearRegression(coeffCovarianceDLS2Females);

        // Education
        regEducationE1a = new BinomialRegression<>(RegressionType.Probit, Indicator.class, coeffCovarianceEducationE1a);
        regEducationE1b = new BinomialRegression<>(RegressionType.Probit, Indicator.class, coeffCovarianceEducationE1b);
        regEducationE2 = new GeneralisedOrderedRegression<>(RegressionType.GenOrderedLogit, EducationLevel.class, coeffCovarianceEducationE2);

        //Partnership
        MultiKeyCoefficientMap coeffPartnershipU1Appended = appendCoefficientMaps(coeffCovariancePartnershipU1, partnershipTimeAdjustment, "Year");
        // MultiKeyCoefficientMap coeffPartnershipU1bAppended = appendCoefficientMaps(coeffCovariancePartnershipU1b, partnershipTimeAdjustment, "Year");
        MultiKeyCoefficientMap coeffPartnershipU2Appended = appendCoefficientMaps(coeffCovariancePartnershipU2, partnershipTimeAdjustment, "Year", true);
        regPartnershipU1 = new BinomialRegression<>(RegressionType.Probit, Indicator.class, coeffPartnershipU1Appended);
        regPartnershipU2 = new BinomialRegression<>(RegressionType.Probit, ReversedIndicator.class, coeffPartnershipU2Appended);

        //Fertility
        MultiKeyCoefficientMap coeffFertilityF1aAppended = appendCoefficientMaps(coeffCovarianceFertilityF1, fertilityTimeAdjustment, "Year");
        regFertilityF1 = new BinomialRegression<>(RegressionType.Probit, Indicator.class, coeffFertilityF1aAppended);

        //Income
        regIncomeI1a = new BinomialRegression<Indicator>(RegressionType.Logit, Indicator.class, coeffCovarianceIncomeI1a);
        regIncomeI1b = new LinearRegression(coeffCovarianceIncomeI1b);
        regIncomeI2b = new LinearRegression(coeffCovarianceIncomeI2b);
        regIncomeI3a = new BinomialRegression<Indicator>(RegressionType.Logit, Indicator.class, coeffCovarianceIncomeI3a);
        regIncomeI3b = new LinearRegression(coeffCovarianceIncomeI3b);
        //regIncomeI3c = new LinearRegression(coeffCovarianceIncomeI3c);
        //regIncomeI4a = new LinearRegression(coeffCovarianceIncomeI4a);
        // regIncomeI4b = new LinearRegression(coeffCovarianceIncomeI4b);
        // regIncomeI5a = new LinearRegression(coeffCovarianceIncomeI5a);
        //regIncomeI6b_amount = new LinearRegression(coeffCovarianceIncomeI6b_amount);
        // regIncomeI3a_selection = new BinomialRegression(RegressionType.Logit, Indicator.class, coeffCovarianceIncomeI3a_selection);
        // regIncomeI3b_selection = new BinomialRegression(RegressionType.Logit, Indicator.class, coeffCovarianceIncomeI3b_selection);
        // regIncomeI5a_selection = new BinomialRegression(RegressionType.Logit, Indicator.class, coeffCovarianceIncomeI5a_selection);
        //regIncomeI6a_selection = new BinomialRegression(RegressionType.Logit, Indicator.class, coeffCovarianceIncomeI6a_selection);

        //Homeownership
        regHomeownershipHO1a = new BinomialRegression<>(RegressionType.Probit, Indicator.class, coeffCovarianceHomeownership);

        //XXX: Note: the model used for selection in Heckman procedure is a Probit, but to obtain Inverse Mills Ratio, linear prediction needs to be obtained - so linear regression used here
        //regEmploymentSelectionMale = new LinearRegression(coeffCovarianceEmploymentSelectionMales);
        regEmploymentSelectionMaleE = new LinearRegression(coeffCovarianceEmploymentSelectionMalesE);
        regEmploymentSelectionMaleNE = new LinearRegression(coeffCovarianceEmploymentSelectionMalesNE);
        //regEmploymentSelectionFemale = new LinearRegression(coeffCovarianceEmploymentSelectionFemales);
        regEmploymentSelectionFemaleE = new LinearRegression(coeffCovarianceEmploymentSelectionFemalesE);
        regEmploymentSelectionFemaleNE = new LinearRegression(coeffCovarianceEmploymentSelectionFemalesNE);
        standardNormalDistribution = new NormalDistribution();

        //Wages
        //regWagesMales = new LinearRegression(coeffCovarianceWagesMales);
        regWagesMalesE = new LinearRegression(coeffCovarianceWagesMalesE);
        regWagesMalesNE = new LinearRegression(coeffCovarianceWagesMalesNE);
        //regWagesFemales = new LinearRegression(coeffCovarianceWagesFemales);
        regWagesFemalesE = new LinearRegression(coeffCovarianceWagesFemalesE);
        regWagesFemalesNE = new LinearRegression(coeffCovarianceWagesFemalesNE);

        //Labour Supply regressions from Zhechun's estimates on the EM input data
        regLabourSupplyUtilityMales = new LinearRegression(coeffLabourSupplyUtilityMales);
        regLabourSupplyUtilityFemales = new LinearRegression(coeffLabourSupplyUtilityFemales);
        regLabourSupplyUtilitySingleDep = new LinearRegression(coeffLabourSupplyUtilitySingleDep);
        regLabourSupplyUtilityACMales = new LinearRegression(coeffLabourSupplyUtilityACMales);
        regLabourSupplyUtilityACFemales = new LinearRegression(coeffLabourSupplyUtilityACFemales);
        regLabourSupplyUtilityCouples = new LinearRegression(coeffLabourSupplyUtilityCouples);

        // Regressions for Covid-19 labour transition models below
        regC19LS_SE = new BinomialRegression<>(RegressionType.Probit, Indicator.class, coeffCovarianceC19LS_SE);
        regC19LS_E1 = new MultinomialRegression<>(RegressionType.MultinomialLogit, Les_transitions_E1.class, coeffC19LS_E1Map, true);
        regC19LS_FF1 = new MultinomialRegression<>(RegressionType.MultinomialLogit, Les_transitions_FF1.class, coeffC19LS_FF1Map, true);
        regC19LS_FX1 = new MultinomialRegression<>(RegressionType.MultinomialLogit, Les_transitions_FX1.class, coeffC19LS_FX1Map, true);
        regC19LS_S1 = new MultinomialRegression<>(RegressionType.MultinomialLogit, Les_transitions_S1.class, coeffC19LS_S1Map, true);
        regC19LS_U1 = new MultinomialRegression<>(RegressionType.MultinomialLogit, Les_transitions_U1.class, coeffC19LS_U1Map, true);
        regC19LS_E2a = new LinearRegression(coeffC19LS_E2a);
        regC19LS_E2b = new LinearRegression(coeffC19LS_E2b);
        regC19LS_F2a = new LinearRegression(coeffC19LS_F2a);
        regC19LS_F2b = new LinearRegression(coeffC19LS_F2b);
        regC19LS_F2c = new LinearRegression(coeffC19LS_F2c);
        regC19LS_S2a = new LinearRegression(coeffC19LS_S2a);
        regC19LS_U2a = new LinearRegression(coeffC19LS_U2a);
        regC19LS_S3 = new BinomialRegression<>(RegressionType.Logit, Indicator.class, coeffC19LS_S3);

        //Leaving parental home
        regLeaveHomeP1a = new BinomialRegression<>(RegressionType.Probit, Indicator.class, coeffCovarianceLeaveHomeP1);

        //Retirement
        regRetirementR1a = new BinomialRegression<>(RegressionType.Probit, Indicator.class, coeffCovarianceRetirementR1a);
        regRetirementR1b = new BinomialRegression<>(RegressionType.Probit, Indicator.class, coeffCovarianceRetirementR1b);

        //Childcare
        regChildcareC1a = new BinomialRegression<>(RegressionType.Probit, Indicator.class, coeffCovarianceChildcareC1a);
        regChildcareC1b = new LinearRegression(coeffCovarianceChildcareC1b);

        //Create the age and wage differential MultivariateNormalDistribution for partnership formation, using means and var-cov matrix loaded from Excel
        targetMeanAgeDifferential = ((Number) meanCovarianceParametricMatching.getValue("mean_dag_diff")).doubleValue();
        targetMeanWageDifferential = ((Number) meanCovarianceParametricMatching.getValue("mean_wage_diff")).doubleValue();
        double[] means = {targetMeanAgeDifferential, targetMeanWageDifferential};
        double[][] covariances = { {((Number) meanCovarianceParametricMatching.getValue("var_dag_diff")).doubleValue(), ((Number) meanCovarianceParametricMatching.getValue("cov_dag_wage_diff")).doubleValue()} , {((Number) meanCovarianceParametricMatching.getValue("cov_dag_wage_diff")).doubleValue(), ((Number) meanCovarianceParametricMatching.getValue("var_wage_diff")).doubleValue()}};
        wageAndAgeDifferentialMultivariateNormalDistribution = getMultivariateNormalDistribution(means, covariances);

        calculateFertilityRatesFromProjections();
        calculatePopulationGrowthRatiosFromProjections();
        int startYearH, endYearH;
        if (Parameters.enableIntertemporalOptimisations) {
            startYearH = Math.min(MIN_START_YEAR, DecisionParams.minBirthYear + Parameters.MIN_AGE_TO_RETIRE);
            endYearH = Math.max(MAX_START_YEAR, DecisionParams.maxBirthYear + Parameters.MAX_AGE_FLEXIBLE_LABOUR_SUPPLY);
        } else {
            startYearH = MIN_START_YEAR;
            endYearH = endYear;
        }
        annuityRates.evalAnnuityRates(startYearH, endYearH, Parameters.MIN_AGE_TO_RETIRE, Parameters.MAX_AGE_FLEXIBLE_LABOUR_SUPPLY);


        /////////////////////////////////////////////////POPULATE STATISTICS FOR VALIDATION/////////////////////////////
        //Students by Age
        validationStudentsByAge = ExcelAssistant.loadCoefficientMap(MODEL_PARAMETERS_DIRECTORY + "validation_statistics.xlsx", "studentsByAge", 1);

        //Students by Region
        validationStudentsByRegion = ExcelAssistant.loadCoefficientMap(MODEL_PARAMETERS_DIRECTORY + "validation_statistics.xlsx", "studentsByRegion", 1);

        //Education level of over 17 year olds
        validationEducationLevel = ExcelAssistant.loadCoefficientMap(MODEL_PARAMETERS_DIRECTORY + "validation_statistics.xlsx", "educationLevel", 1);

        //Education level by age group
        validationEducationLevelByAge = ExcelAssistant.loadCoefficientMap(MODEL_PARAMETERS_DIRECTORY + "validation_statistics.xlsx", "educationLevelByAge", 1);

        //Education level by demRgn
        validationEducationLevelByRegion = ExcelAssistant.loadCoefficientMap(MODEL_PARAMETERS_DIRECTORY + "validation_statistics.xlsx", "educationLevelByRegion", 1);

        //Partnered BU share by demRgn
        validationPartneredShareByRegion = ExcelAssistant.loadCoefficientMap(MODEL_PARAMETERS_DIRECTORY + "validation_statistics.xlsx", "partneredBUShareByRegion", 1);

        //Disabled by age
        validationDisabledByAge = ExcelAssistant.loadCoefficientMap(MODEL_PARAMETERS_DIRECTORY + "validation_statistics.xlsx", "disabledByAgeGroup", 1);

        validationDisabledByGender = ExcelAssistant.loadCoefficientMap(MODEL_PARAMETERS_DIRECTORY + "validation_statistics.xlsx", "disabledByGender", 1);

        //Health by age
        validationHealthByAge = ExcelAssistant.loadCoefficientMap(MODEL_PARAMETERS_DIRECTORY + "validation_statistics.xlsx", "healthByAgeGroup", 1);

        //Mental health by age and demSex
        validationMentalHealthByAge = ExcelAssistant.loadCoefficientMap(MODEL_PARAMETERS_DIRECTORY + "validation_statistics.xlsx", "mentalHealthByAgeGroup", 1);


        validationHealthMCSByAge = ExcelAssistant.loadCoefficientMap(MODEL_PARAMETERS_DIRECTORY + "validation_statistics.xlsx", "healthMCSByAgeGroup", 1);
        validationHealthPCSByAge = ExcelAssistant.loadCoefficientMap(MODEL_PARAMETERS_DIRECTORY + "validation_statistics.xlsx", "healthPCSByAgeGroup", 1);
        validationLifeSatisfactionByAge = ExcelAssistant.loadCoefficientMap(MODEL_PARAMETERS_DIRECTORY + "validation_statistics.xlsx", "lifeSatisfactionByAgeGroup", 1);

        //Psychological distress by age and demSex
        validationPsychDistressByAge = ExcelAssistant.loadCoefficientMap(MODEL_PARAMETERS_DIRECTORY + "validation_statistics.xlsx", "psychDistressByAgeGroup", 1);
        validationPsychDistressByAgeLow = ExcelAssistant.loadCoefficientMap(MODEL_PARAMETERS_DIRECTORY + "validation_statistics.xlsx", "psychDistressByAgeGroupLowED", 1);
        validationPsychDistressByAgeMed = ExcelAssistant.loadCoefficientMap(MODEL_PARAMETERS_DIRECTORY + "validation_statistics.xlsx", "psychDistressByAgeGroupMedED", 1);
        validationPsychDistressByAgeHigh = ExcelAssistant.loadCoefficientMap(MODEL_PARAMETERS_DIRECTORY + "validation_statistics.xlsx", "psychDistressByAgeGroupHiEd", 1);

        //Employment by demSex
        validationEmploymentByGender = ExcelAssistant.loadCoefficientMap(MODEL_PARAMETERS_DIRECTORY + "validation_statistics.xlsx", "employmentByGender", 1);

        //Employment by age and demSex
        validationEmploymentByAgeAndGender = ExcelAssistant.loadCoefficientMap(MODEL_PARAMETERS_DIRECTORY + "validation_statistics.xlsx", "employmentByGenderAndAge", 1);

        //Employment by maternity
        validationEmploymentByMaternity = ExcelAssistant.loadCoefficientMap(MODEL_PARAMETERS_DIRECTORY + "validation_statistics.xlsx", "employmentByMaternity", 1);

        //Employment by demSex and demRgn
        validationEmploymentByGenderAndRegion = ExcelAssistant.loadCoefficientMap(MODEL_PARAMETERS_DIRECTORY + "validation_statistics.xlsx", "employmentByGenderAndRegion", 1);

        //Labour supply by education
        validationLabourSupplyByEducation = ExcelAssistant.loadCoefficientMap(MODEL_PARAMETERS_DIRECTORY + "validation_statistics.xlsx", "labourSupplyByEducation", 1);

        //Activity status
        validationActivityStatus = ExcelAssistant.loadCoefficientMap(MODEL_PARAMETERS_DIRECTORY + "validation_statistics.xlsx", "activityStatus", 1);

        //Homeownership status
        validationHomeownershipBenefitUnits = ExcelAssistant.loadCoefficientMap(MODEL_PARAMETERS_DIRECTORY + "validation_statistics.xlsx", "homeownership", 1);

        //Gross earnings yearly by education and demSex (for employed persons)
        validationGrossEarningsByGenderAndEducation = ExcelAssistant.loadCoefficientMap(MODEL_PARAMETERS_DIRECTORY + "validation_statistics.xlsx", "grossEarningsByGenderAndEdu", 1);

        //Hourly wages by education and demSex (for employed persons)
        validationLhwByGenderAndEducation = ExcelAssistant.loadCoefficientMap(MODEL_PARAMETERS_DIRECTORY + "validation_statistics.xlsx", "lhwByGenderAndEdu", 1);

        //Hours worked weekly by education and demSex (for employed persons)
        hourlyWageByGenderAndEducation = ExcelAssistant.loadCoefficientMap(MODEL_PARAMETERS_DIRECTORY + "validation_statistics.xlsx", "hourlywageByGenderAndEdu", 1);
    }

    /**
     *
     * Update the probability of sickness by age profile for those old enough to work, catering
     * for the change (increase) in retirement age in future years, by 'stretching' the
     * (approximated) curves for males and females using the instructions below.
     *
     * From Matteo:
     * " In every year we will evolve this fraction together with the state retirement age.
     * This means that the fraction of sick people at the minimum age (18) and at the maximum age
     * (the state retirement age) remain the same, and the fitted curve is scaled accordingly."
     *
     *	This means that if the fraction of people with bad health at age 60 is x% when state
     *	retirement age is 65, after state retirement age increases to 66 that fraction will be met
     *	at age 60/65*66 = 61 (rounded).
     *
     *	I don't mind using a cubic rather than a quadratic spline, try it out if you wish
     *	(differences are small). We can also use the actual numbers, I have used a spline just
     *	to smooth out the profiles.
     *
     */

    /*
    public static void updateProbSick(int year) {

        //Only need to update prob of sick profile if retirement years have changed, so check
        //For males
        boolean retirementYearsHaveChanged = ((Number)fixedRetireAge.getValue(year, Gender.Male.toString())) != ((Number)fixedRetireAge.getValue(year-1, Gender.Male.toString()));
        //For females - if case for males is already true, the boolean will always be true
        retirementYearsHaveChanged = retirementYearsHaveChanged || ((Number)fixedRetireAge.getValue(year, Gender.Female.toString())) != ((Number)fixedRetireAge.getValue(year-1, Gender.Female.toString()));

        if(retirementYearsHaveChanged) {
            LinkedHashMap<Gender, Integer> retirementAge = new LinkedHashMap<>();
            retirementAge.put(Gender.Male, ((Number)fixedRetireAge.getValue(year, Gender.Male.toString())).intValue());
            retirementAge.put(Gender.Female, ((Number)fixedRetireAge.getValue(year, Gender.Female.toString())).intValue());

            probSick.clear();
            for(Gender demSex: Gender.values()) {
                int minAge = Parameters.MIN_AGE_TO_LEAVE_EDUCATION;
                probSick.put(demSex, minAge, rawProbSick.getValue(demSex.toString(), minAge));
            }

            for(Object o: rawProbSick.keySet()) {
                MultiKey mk = (MultiKey)o;
                String demSex = (String) mk.getKey(0);
                int rawAge = (int) mk.getKey(1);
                int adjustedAge;
                if(demSex.equals(Gender.Male.toString())) {
                    adjustedAge = (int)(rawAge * retirementAge.get(Gender.Male)/(double)maleMaxAgeSick);
                    probSick.put(Gender.Male, adjustedAge, rawProbSick.get(mk));
                }
                else {
                    adjustedAge = (int)(rawAge * retirementAge.get(Gender.Female)/(double)femaleMaxAgeSick);
                    probSick.put(Gender.Female, adjustedAge, rawProbSick.get(mk));
                }

            }

            //Fill in any gaps in age, due to shift in ages, filling with linear interpolation (arithmetic
            //average of neighbouring ages)
            for(Gender demSex: Gender.values()) {
                for(int i = Parameters.MIN_AGE_TO_LEAVE_EDUCATION; i < retirementAge.get(demSex); i++) {
                    if(!probSick.containsKey(demSex, i)) {
                        double youngerVal = ((Number)probSick.get(demSex, i-1)).doubleValue();
                        double olderVal = ((Number)probSick.get(demSex, i+1)).doubleValue();
                        probSick.put(demSex, i, 0.5*(youngerVal + olderVal));	//Insert arithmetic average between ages
                    }
                }
            }

        }
    }

    public static void updateUnemploymentRate(int year) {
//		unemploymentRatesByRegion.clear();
        for(Region demRgn: countryRegions) {
            unemploymentRatesByRegion.put(demRgn, ((Number)unemploymentRates.getValue(demRgn.toString(), year)).doubleValue());
        }
    }
*/

    public static NormalDistribution getStandardNormalDistribution() {
        return standardNormalDistribution;
    }

    //For a given vector of means and a variance-covariance matrix, return a MultivariateNormalDistribution that can be sampled from using sample() method
    public static MultivariateNormalDistribution getMultivariateNormalDistribution(double[] means, double[][] covariances) {
        MultivariateNormalDistribution multivariateNormalDistribution = new MultivariateNormalDistribution(means, covariances);
        return multivariateNormalDistribution;
    }

    public static double getRMSEForRegression(String regressionName) {

        Object rmseValue = coefficientMapRMSE.getValue(regressionName);
        if (rmseValue instanceof Number) {
            return ((Number) rmseValue).doubleValue();
        }

        // Backward-compatible aliases for simplified social-care equations.
        if ("S2d".equals(regressionName)) {
            Object aliasValue = coefficientMapRMSE.getValue("S2g");
            if (aliasValue instanceof Number) {
                System.out.println("RMSE warning: using S2g RMSE as fallback for S2d");
                return ((Number) aliasValue).doubleValue();
            }
        } else if ("S2e".equals(regressionName)) {
            Object aliasValue = coefficientMapRMSE.getValue("S2k");
            if (aliasValue instanceof Number) {
                System.out.println("RMSE warning: using S2k RMSE as fallback for S2e");
                return ((Number) aliasValue).doubleValue();
            }
        }

        System.out.println("RMSE warning: missing RMSE for regression " + regressionName + ", defaulting to 0.0");
        return 0.0;
    }


    private static void calculateFertilityRatesFromProjections() {

        fertilityRateByRegionYear = MultiKeyMap.multiKeyMap(new LinkedMap<>());
        fertilityRateByYear = new HashMap<>();
        for (int year = startYear; year <= endYear; year++) {

            double projectedNumFertileWomenAll = 0.0, numNewBornAll = 0.0;
            for (Region demRgn : countryRegions) {

                double projectedNumFertileWomenByRegion = 0.0;
                for (int age = MIN_AGE_MATERNITY; age <= MAX_AGE_MATERNITY; age++) {
                    projectedNumFertileWomenByRegion += getPopulationProjections(Gender.Female, demRgn, age, year);
                }

                double numNewBornByRegion = 0.;
                for (Gender demSex: Gender.values()) {
                    numNewBornByRegion += getPopulationProjections(demSex, demRgn, 0, year);		//Number of people aged 0 in projected years
                }

                if (projectedNumFertileWomenByRegion <= 0.) {
                    throw new IllegalArgumentException("Projected Number of Females of Fertile Age is not positive!");
                }
                else {
                    projectedNumFertileWomenAll += projectedNumFertileWomenByRegion;
                    numNewBornAll += numNewBornByRegion;
                    fertilityRateByRegionYear.put(demRgn, year, numNewBornByRegion / projectedNumFertileWomenByRegion);
                }
            }
            fertilityRateByYear.put(year, numNewBornAll / projectedNumFertileWomenAll);
        }
    }


    private static void calculatePopulationGrowthRatiosFromProjections() {

        populationGrowthRatiosByRegionYear = MultiKeyMap.multiKeyMap(new LinkedMap<>());
        for(int year = startYear+1; year <= endYear; year++) {		//Year is the latter year, i.e. growth ratio for year t is Pop(t)/Pop(t-1)
            for(Region demRgn : countryRegions) {
                double numberOfPeopleInRegionThisYear = 0.;
                double numberOfPeopleInRegionPreviousYear = 0.;
                for(Gender demSex: Gender.values()) {
                    for(int age = 0; age <= maxAge; age++) {
                        numberOfPeopleInRegionThisYear += getPopulationProjections(demSex, demRgn, age, year);
                        numberOfPeopleInRegionPreviousYear += getPopulationProjections(demSex, demRgn, age, year-1);
                    }
                }
                populationGrowthRatiosByRegionYear.put(demRgn, year, numberOfPeopleInRegionThisYear / numberOfPeopleInRegionPreviousYear);
            }
        }
    }

    public static TreeMap<Integer, String> calculateUKMODpolicySchedule(Country country) {
        //Load current values for policy description and initiation year
        MultiKeyCoefficientMap currentUKMODpolicySchedule;

        if (trainingFlag) {
            File trainingSchedule = new File(UKMOD_TRAINING_DIRECTORY + UKMODpolicyScheduleFilename + ".xlsx");
            File runSchedule = new File(UKMOD_DIRECTORY + UKMODpolicyScheduleFilename + ".xlsx");
            try {
                FileUtils.copyFile(trainingSchedule, runSchedule);
            } catch (IOException e) {
                System.err.println("Could not replace UKMODoutput.xlsx from training data");
            }
        }
        
        currentUKMODpolicySchedule = ExcelAssistant.loadCoefficientMap(UKMOD_DIRECTORY + UKMODpolicyScheduleFilename + ".xlsx", country.toString(), 1, 3);
        TreeMap<Integer, String> newUKMODpolicySchedule = new TreeMap<>();

        for (var k : currentUKMODpolicySchedule.keySet()) {
            if(k.getKey(0) != null) {
                String name = k.getKey(0).toString();
                if(name != null &&
                        currentUKMODpolicySchedule.getValue(name, UKMODpolicyScheduleHeadingScenarioYearBegins) != null &&
                        currentUKMODpolicySchedule.getValue(name, UKMODpolicyScheduleHeadingScenarioSystemYear) != null) {
                    String policyStartYearString = currentUKMODpolicySchedule.getValue(name, UKMODpolicyScheduleHeadingScenarioYearBegins).toString();
                    String policySystemYearString = currentUKMODpolicySchedule.getValue(name, UKMODpolicyScheduleHeadingScenarioSystemYear).toString();
                    if(policyStartYearString != null && !policyStartYearString.isEmpty()) {
                        Integer policyStartYear = Integer.parseInt(policyStartYearString);
                        Integer policySystemYear = Integer.parseInt(policySystemYearString);
                        if(newUKMODpolicySchedule.containsKey(policyStartYear)) {
                            throw new IllegalArgumentException("ERROR - there is more than one UKMOD policy scenario with the same policy start year of " + policyStartYear + "!");
                        }
                        newUKMODpolicySchedule.put(policyStartYear, name.split(".txt")[0]);

                        if (policySystemYearString == null) {
                            throw new IllegalArgumentException("ERROR - there is at least one UKMOD policy scenario (" + name + ") with policy start year but no policy system year!");
                        } else {
                            Pair<String, Integer> policyNameSystemYearPair = new Pair<>(name.split(".txt")[0], policySystemYear);
                            UKMODpolicyScheduleSystemYearMap.put(policyStartYear, policyNameSystemYearPair);
                        }
                    }
                }
            }
        }
        if(newUKMODpolicySchedule.isEmpty())
            throw new IllegalArgumentException("ERROR - there are no UKMOD policies with valid \'" + UKMODpolicyScheduleHeadingScenarioYearBegins + "\' values specified in worksheet \'" + country + "\' of the " + UKMODpolicyScheduleFilename + ".xlsx file");

        // validate UKMOD input years
        boolean flagMissingBasePriceYear = true;
        for (int fromYear : UKMODpolicyScheduleSystemYearMap.keySet()) {
            int systemYear = UKMODpolicyScheduleSystemYearMap.get(fromYear).getValue();
            if (systemYear == BASE_PRICE_YEAR) {
                flagMissingBasePriceYear = false;
                break;
            }
        }
        if (flagMissingBasePriceYear)
            throw new RuntimeException("Must include a tax database generated for the base price year assumed for analysis (" + BASE_PRICE_YEAR + ")");

        return newUKMODpolicySchedule;
    }

    public static String getUKMODpolicyForThisYear(int year, Map<Integer, String> scenarioPlan) {
        String policyName;
        policyName = scenarioPlan.get(year);
        if(policyName == null) {	//Then, no UKMOD policy begins in that year.  Instead, must apply the prevailing policy.
            for(Integer policyStartYear: scenarioPlan.keySet()) {	//Should iterate in order of increasing value of integer
                if(policyStartYear <= year) {		//In case the start year of the whole simulation is later than the first entry, assign but iterate again and check the following year.  Stop when the policyStartYear is greater than the year
                    policyName = scenarioPlan.get(policyStartYear);
                }
                else {
                    if(policyName == null) {		//Check for case when the earliest policyStartYear is later than the current year.  Need to apply the policy with the earliest policyStartYear anyway, just so there is a policy to apply!
                        policyName = scenarioPlan.get(policyStartYear);
                    }
                    break;		//Stop if policyStartYear is greater than year
                }
            }
        }
        return policyName;
    }

    public static void setCountryRegions(Country country) {
        countryRegions = new LinkedHashSet<Region>();
        for(Region demRgn : Region.values()) {
            countryRegions.add(demRgn);
        }
    }

    //Benefit Unit ID is different in different countries of UKMOD. This method creates a map with name of the country and name of the benefit unit variable. It is used to create input database in the
    //SQLdataParser class.
    public static LinkedHashMap<Country, String> countryBenefitUnitNames = new LinkedHashMap<>();


    //-----------------------------------------------------------------------------------------------------
    // Access methods
    //-----------------------------------------------------------------------------------------------------

    public static MultinomialRegression<Education> getRegEducationLevel() {return regEducationLevel;}

    public static MultiKeyCoefficientMap getEmploymentsFurloughedFull() {
        return employmentsFurloughedFull;
    }

    public static double getEmploymentsFurloughedFullForMonthYear(int month, int year) {
        if (employmentsFurloughedFull.get(month, year) != null) {
            return ((Number) employmentsFurloughedFull.get(month, year)).doubleValue();
        } else return 0.;
    }

    public static void setEmploymentsFurloughedFull(MultiKeyCoefficientMap employmentsFurloughedFull) {
        Parameters.employmentsFurloughedFull = employmentsFurloughedFull;
    }

    public static MultiKeyCoefficientMap getEmploymentsFurloughedFlex() {
        return employmentsFurloughedFlex;
    }

    public static double getEmploymentsFurloughedFlexForMonthYear(int month, int year) {
        if (employmentsFurloughedFlex.get(month, year) != null) {
            return ((Number) employmentsFurloughedFlex.get(month, year)).doubleValue();
        } else return 0.;
    }

    public static void setEmploymentsFurloughedFlex(MultiKeyCoefficientMap employmentsFurloughedFlex) {
        Parameters.employmentsFurloughedFlex = employmentsFurloughedFlex;
    }

    public static GeneralisedOrderedRegression<Dhe> getRegHealthH1() { return regHealthH1; }
    public static BinomialRegression<Indicator> getRegHealthH2() { return regHealthH2; }

    public static BinomialRegression<Indicator> getRegNeedCareS2a() { return regNeedCareS2a; }
    public static BinomialRegression<Indicator> getRegReceiveCareS2b() { return regReceiveCareS2b; }
    public static MultinomialRegression<SocialCareReceiptS2c> getRegSocialCareMarketS2c() { return regSocialCareMarketS2c; }
    public static LinearRegression getRegInformalCareHoursS2d() { return regInformalCareHoursS2d; }
    public static LinearRegression getRegFormalCareHoursS2e() { return regFormalCareHoursS2e; }
    // public static MultinomialRegression getRegNotPartnerInformalCareS2f() { return regNotPartnerInformalCareS2f; } // retired process
    // public static LinearRegression getRegCareHoursS1b() { return regSocialCareS1b; } // retired process
    // public static LinearRegression getRegPartnerCareHoursS2g() { return regPartnerCareHoursS2g; } // retired process
    // public static LinearRegression getRegDaughterCareHoursS2h() { return regDaughterCareHoursS2h; } // retired process
    // public static LinearRegression getRegSonCareHoursS2i() { return regSonCareHoursS2i; } // retired process
    // public static LinearRegression getRegOtherCareHoursS2j() { return regOtherCareHoursS2j; } // retired process
    // public static LinearRegression getRegFormalCareHoursS2k() { return regFormalCareHoursS2k; } // retired process
    public static BinomialRegression<Indicator> getRegCarePartnerProvCareToOtherS3a() { return regCarePartnerProvCareToOtherS3a; }
    public static BinomialRegression<Indicator> getRegNoCarePartnerProvCareToOtherS3b() { return regNoCarePartnerProvCareToOtherS3b; }
    public static OrderedRegression<CareHoursProvidedCategory> getRegCareHoursProvS3c() { return regCareHoursProvS3c; }
    public static OrderedRegression<CareHoursProvidedCategory> getRegCareHoursProvS3d() { return regCareHoursProvS3d; }
    // public static LinearRegression getRegCareHoursProvS3e() { return regCareHoursProvS3e; } // retired process

    public static BinomialRegression getRegPW1a() { return regPW1a; }
    public static BinomialRegression getRegPW1b() { return regPW1b; }
    public static BinomialRegression getRegPW2a() { return regPW2a; }
    public static BinomialRegression getRegPW2b() { return regPW2b; }
    public static MultinomialRegression getRegPW1c() { return regPW1c; }
    public static MultinomialRegression getRegPW1e() { return regPW1e; }
    public static LinearRegression getRegPW1d() { return regPW1d; }
    public static LinearRegression getRegPW1f() { return regPW1f; }
    public static LinearRegression getRegPW2c() { return regPW2c; }

    public static BinomialRegression getRegHW1a() { return regHW1a; }
    public static BinomialRegression getRegHW1b() { return regHW1b; }
    public static LinearRegression getRegHW1c() { return regHW1c; }
    public static LinearRegression getRegHW1d() { return regHW1d; }
    public static BinomialRegression getRegHW2a() { return regHW2a; }
    public static BinomialRegression getRegHW2b() { return regHW2b; }
    public static LinearRegression getRegHW2c() { return regHW2c; }
    public static LinearRegression getRegHW2d() { return regHW2d; }

    public static LinearRegression getRegFW1a() { return regFW1a; }
    public static BinomialRegression getRegFW2a() { return regFW2a; }
    public static BinomialRegression getRegFW2b() { return regFW2b; }
    public static LinearRegression getRegFW2c() { return regFW2c; }
    public static LinearRegression getRegFW2d() { return regFW2d; }

    public static LinearRegression getRegLifetimeIncome1a() {return regLifetimeIncome1a;}
    public static LinearRegression getRegLifetimeIncome1b() {return regLifetimeIncome1b;}
    public static LinearRegression getRegLifetimeIncome2a() {return regLifetimeIncome2a;}
    public static LinearRegression getRegLifetimeIncome2b() {return regLifetimeIncome2b;}

    public static BinomialRegression<ReversedIndicator> getRegUnemploymentMaleGraduateU1a() { return regUnemploymentMaleGraduateU1a; }
    public static BinomialRegression<ReversedIndicator> getRegUnemploymentMaleNonGraduateU1b() { return regUnemploymentMaleNonGraduateU1b; }
    public static BinomialRegression<ReversedIndicator> getRegUnemploymentFemaleGraduateU1c() { return regUnemploymentFemaleGraduateU1c; }
    public static BinomialRegression<ReversedIndicator> getRegUnemploymentFemaleNonGraduateU1d() { return regUnemploymentFemaleNonGraduateU1d; }
    public static BinomialRegression<Indicator> getRegUnemploymentJ1() { return regUnemploymentJ1; }

    public static BinomialRegression<Indicator> getRegFinancialDistress() { return regFinancialDistress; }

    public static LinearRegression getRegHealthHM1Level() { return regHealthHM1Level; }
    public static LinearRegression getRegHealthHM2LevelMales() { return regHealthHM2LevelMales; }
    public static LinearRegression getRegHealthHM2LevelFemales() { return regHealthHM2LevelFemales; }
    public static OrderedRegression<DhmGhq> getRegHealthHM1Case() {return regHealthHM1Case;}
    public static LinearRegression getRegHealthHM2CaseMales() {return regHealthHM2CaseMales;}
    public static LinearRegression getRegHealthHM2CaseFemales() {return regHealthHM2CaseFemales;}

    public static LinearRegression getRegHealthMCS1() { return regHealthMCS1; }
    public static LinearRegression getRegHealthMCS2Males() { return regHealthMCS2Males;   }
    public static LinearRegression getRegHealthMCS2Females() { return regHealthMCS2Females; }
    public static LinearRegression getRegHealthMCS2MalesU25() { return regHealthMCS2MalesU25;   }
    public static LinearRegression getRegHealthMCS2FemalesU25() { return regHealthMCS2FemalesU25; }

    public static LinearRegression getRegHealthPCS1() { return regHealthPCS1; }
    public static LinearRegression getRegHealthPCS2Males() { return regHealthPCS2Males; }
    public static LinearRegression getRegHealthPCS2Females() { return regHealthPCS2Females; }
    public static LinearRegression getRegHealthPCS2MalesU25() { return regHealthPCS2MalesU25; }
    public static LinearRegression getRegHealthPCS2FemalesU25() { return regHealthPCS2FemalesU25; }

    public static LinearRegression getRegLifeSatisfaction1() { return regLifeSatisfaction1; }
    public static LinearRegression getRegLifeSatisfaction2Males() { return regLifeSatisfaction2Males; }
    public static LinearRegression getRegLifeSatisfaction2Females() { return regLifeSatisfaction2Females; }

    public static BinomialRegression<Indicator> getRegEducationE1a() {return regEducationE1a;}
    public static BinomialRegression<Indicator> getRegEducationE1b() {return regEducationE1b;}
    public static GeneralisedOrderedRegression<EducationLevel> getRegEducationE2() {return regEducationE2;}

    public static LinearRegression getRegEQ5D() { return regHealthEQ5D; };

    public static BinomialRegression<Indicator> getRegPartnershipU1() {return regPartnershipU1;}
    public static BinomialRegression<ReversedIndicator> getRegPartnershipU2() {return regPartnershipU2;}

    public static BinomialRegression<Indicator> getRegFertilityF1() {return regFertilityF1;}

    public static BinomialRegression<Indicator> getRegIncomeI1a() {return regIncomeI1a;}
    public static LinearRegression getRegIncomeI1b() {return regIncomeI1b;}
    public static LinearRegression getRegIncomeI2b() { return regIncomeI2b; }
    public static BinomialRegression<Indicator> getRegIncomeI3a() { return regIncomeI3a; }
    public static LinearRegression getRegIncomeI3b() { return regIncomeI3b; }
    // public static LinearRegression getRegIncomeI3c() { return regIncomeI3c; }
    // public static LinearRegression getRegIncomeI4a() { return regIncomeI4a; }
    // public static LinearRegression getRegIncomeI4b() {return regIncomeI4b;}
    // public static LinearRegression getRegIncomeI5a() {return regIncomeI5a;}
    // public static LinearRegression getRegIncomeI6b_amount() { return regIncomeI6b_amount; }
    // public static BinomialRegression getRegIncomeI3a_selection() { return regIncomeI3a_selection; }
    // public static BinomialRegression getRegIncomeI3b_selection() { return regIncomeI3b_selection; }
    // public static BinomialRegression getRegIncomeI5a_selection() { return regIncomeI5a_selection; }
    // public static BinomialRegression getRegIncomeI6a_selection() { return regIncomeI6a_selection; }

    public static BinomialRegression<Indicator> getRegHomeownershipHO1a() {return regHomeownershipHO1a;}

    public static Set<Region> getCountryRegions() {
        return countryRegions;
    }

    public static MultiKeyMap<Object, Double> getFertilityRateByRegionYear() {
        return fertilityRateByRegionYear;
    }

    public static double getFertilityRateByRegionYear(Region demRgn, int year) {
        int yearHere = Math.max(fertilityProjectionsMinYear, Math.min(fertilityProjectionsMaxYear, year));
        //We calculate the rate per woman, but the standard to report (and what is used in the estimates) is per 1000 hence multiplication
        return 1000*((Number)fertilityRateByRegionYear.get(demRgn, yearHere)).doubleValue();
    }

    public static double getUnemploymentRateByGenderEducationAgeYear(Gender demSex, Education education, int age, int year) {
        // The former age/sex/education rate tables were removed with U1a-U1d.
        // Keep this compatibility method safe for legacy regressors; J1 uses
        // the national rate supplied by its current data pipeline when one is
        // available and otherwise receives the neutral zero default.
        if (unemploymentRatesMaleGraduatesByAgeYear == null
                || unemploymentRatesMaleNonGraduatesByAgeYear == null
                || unemploymentRatesFemaleGraduatesByAgeYear == null
                || unemploymentRatesFemaleNonGraduatesByAgeYear == null)
            return 0.0;
        double val;
        if (demSex.equals(Gender.Male)) {
            if (education.equals(Education.High)) {
                int yearHere = Math.max(unemploymentRatesMaleGraduatesMinYear, Math.min(unemploymentRatesMaleGraduatesMaxYear, year));
                int ageHere = Math.min(unemploymentRatesMaleGraduatesMaxAge, age);
                val = ((Number)unemploymentRatesMaleGraduatesByAgeYear.getValue(ageHere, yearHere)).doubleValue();
            } else {
                int yearHere = Math.max(unemploymentRatesMaleNonGraduatesMinYear, Math.min(unemploymentRatesMaleNonGraduatesMaxYear, year));
                int ageHere = Math.min(unemploymentRatesMaleNonGraduatesMaxAge, age);
                val = ((Number) unemploymentRatesMaleNonGraduatesByAgeYear.getValue(ageHere, yearHere)).doubleValue();
            }
        } else {
            if (education.equals(Education.High)) {
                int yearHere = Math.max(unemploymentRatesFemaleGraduatesMinYear, Math.min(unemploymentRatesFemaleGraduatesMaxYear, year));
                int ageHere = Math.min(unemploymentRatesFemaleGraduatesMaxAge, age);
                val = ((Number)unemploymentRatesFemaleGraduatesByAgeYear.getValue(ageHere, yearHere)).doubleValue();
            } else {
                int yearHere = Math.max(unemploymentRatesFemaleNonGraduatesMinYear, Math.min(unemploymentRatesFemaleNonGraduatesMaxYear, year));
                int ageHere = Math.min(unemploymentRatesFemaleNonGraduatesMaxAge, age);
                val = ((Number)unemploymentRatesFemaleNonGraduatesByAgeYear.getValue(ageHere, yearHere)).doubleValue();
            }
        }
        return val;
    }

    /**
     * Return the national unemployment-rate index used by J1.
     *
     * This deliberately is not the legacy age/sex/education unemployment-rate
     * series used by U1a-U1d.  The Stata J1 do-file imports
     * {@code UK_unemployment_rate}, then normalises it to its 2015 value.
     *
     * The source workbook is produced as part of the regression-estimation
     * workflow and is not part of the model input bundle.  It is therefore
     * loaded lazily, using the same external-data location as the do-files;
     * an equivalent model-parameter sheet is also accepted for packaged runs.
     */
    public static double getNationalUnemploymentRate(int year) {
        Map<Integer, Double> rates = nationalUnemploymentRateByYear;
        if (rates == null) {
            synchronized (Parameters.class) {
                rates = nationalUnemploymentRateByYear;
                if (rates == null) {
                    rates = loadNationalUnemploymentRate();
                    nationalUnemploymentRateByYear = rates;
                }
            }
        }
        Double rate = rates.get(year);
        if (rate == null) {
            throw new IllegalArgumentException("No national unemployment rate is available for simulation year " + year
                    + ". The J1 input must contain the UK_unemployment_rate series used by 14_reg_unemployment.do.");
        }
        return rate;
    }

    private static Map<Integer, Double> loadNationalUnemploymentRate() {
        List<File> candidates = List.of(
                new File(WORKING_DIRECTORY + File.separator + "external_data" + File.separator + "time_series_factor.xlsx"),
                new File(INPUT_DIRECTORY + "external_data" + File.separator + "time_series_factor.xlsx"),
                new File(MODEL_PARAMETERS_DIRECTORY + "economic_time_series.xlsx")
        );
        List<String> sheetNames = List.of("UK_unemployment_rate", "unemployment_rate");

        for (File file : candidates) {
            if (!file.isFile()) {
                continue;
            }
            try (InputStream input = Files.newInputStream(file.toPath());
                 Workbook workbook = WorkbookFactory.create(input)) {
                for (String sheetName : sheetNames) {
                    Sheet sheet = workbook.getSheet(sheetName);
                    if (sheet != null) {
                        return readNationalUnemploymentRate(sheet, file, sheetName);
                    }
                }
            } catch (IOException e) {
                throw new RuntimeException("Unable to load national unemployment rates from " + file, e);
            }
        }

        throw new IllegalStateException("Unable to load the national unemployment-rate series used by J1. "
                + "Expected UK_unemployment_rate in external_data/time_series_factor.xlsx "
                + "or unemployment_rate in model_parameters/economic_time_series.xlsx.");
    }

    private static Map<Integer, Double> readNationalUnemploymentRate(Sheet sheet, File file, String sheetName) {
        Row header = sheet.getRow(0);
        if (header == null) {
            throw new IllegalArgumentException("Sheet " + sheetName + " in " + file + " has no header row");
        }

        DataFormatter formatter = new DataFormatter();
        int yearColumn = -1;
        int valueColumn = -1;
        for (int column = 0; column < header.getLastCellNum(); column++) {
            String name = formatter.formatCellValue(header.getCell(column)).trim();
            if ("year".equalsIgnoreCase(name)) {
                yearColumn = column;
            } else if ("value".equalsIgnoreCase(name)
                    || "unemployment_rate".equalsIgnoreCase(name)
                    || "unemploymentRate".equalsIgnoreCase(name)) {
                valueColumn = column;
            }
        }
        if (yearColumn < 0 || valueColumn < 0) {
            throw new IllegalArgumentException("Sheet " + sheetName + " in " + file
                    + " must contain Year and Value columns");
        }

        Map<Integer, Double> rawRates = new TreeMap<>();
        for (int rowNumber = 1; rowNumber <= sheet.getLastRowNum(); rowNumber++) {
            Row row = sheet.getRow(rowNumber);
            if (row == null) {
                continue;
            }
            String yearText = formatter.formatCellValue(row.getCell(yearColumn)).trim();
            String valueText = formatter.formatCellValue(row.getCell(valueColumn)).trim();
            if (yearText.isEmpty() || valueText.isEmpty()) {
                continue;
            }
            try {
                int year = (int) Double.parseDouble(yearText);
                double value = Double.parseDouble(valueText);
                if (Double.isFinite(value)) {
                    rawRates.put(year, value);
                }
            } catch (NumberFormatException ignored) {
                // Ignore explanatory/non-data rows in the source workbook.
            }
        }

        Double base = rawRates.get(2015);
        if (base == null || !Double.isFinite(base) || base == 0.0) {
            throw new IllegalArgumentException("Sheet " + sheetName + " in " + file
                    + " does not contain a valid 2015 unemployment-rate base");
        }

        Map<Integer, Double> normalisedRates = new TreeMap<>();
        for (Map.Entry<Integer, Double> entry : rawRates.entrySet()) {
            normalisedRates.put(entry.getKey(), entry.getValue() / base);
        }
        return Collections.unmodifiableMap(normalisedRates);
    }

    public static LinearRegression getRegWagesMales() {
        return regWagesMales;
    }

    public static LinearRegression getRegWagesFemales() {
        return regWagesFemales;
    }

    public static String getTaxDonorInputFileName() {
        return taxDonorInputFileName;
    }

    public static void setTaxDonorInputFileName(String taxDonorInputFileName) {
        Parameters.taxDonorInputFileName = taxDonorInputFileName;
    }

    public static String getPopulationInitialisationInputFileName() {
        return populationInitialisationInputFileName;
    }
    public static String getPopulationInitialisationFilePath() {
        return getInputDirectoryInitialPopulations() + populationInitialisationInputFileName;
    }

    public static void setPopulationInitialisationInputFileName(String name) {
        populationInitialisationInputFileName = name;
    }

    public static LinearRegression getRegLabourSupplyUtilityCouples() {
        return regLabourSupplyUtilityCouples;
    }

    public static LinearRegression getRegLabourSupplyUtilityFemales() {
        return regLabourSupplyUtilityFemales;
    }

    public static LinearRegression getRegLabourSupplyUtilityMales() {
        return regLabourSupplyUtilityMales;
    }

    public static LinearRegression getRegLabourSupplyUtilitySingleDep() {
        return regLabourSupplyUtilitySingleDep;
    }

    public static LinearRegression getRegLabourSupplyUtilityACMales() {
        return regLabourSupplyUtilityACMales;
    }

    public static LinearRegression getRegLabourSupplyUtilityACFemales() {
        return regLabourSupplyUtilityACFemales;
    }

    public static LinearRegression getRegEmploymentSelectionMale() {
        return regEmploymentSelectionMale;
    }

    public static LinearRegression getRegEmploymentSelectionFemale() {
        return regEmploymentSelectionFemale;
    }

    public static MultiKeyMap<Object, Double> getPopulationGrowthRatiosByRegionYear() {
        return populationGrowthRatiosByRegionYear;
    }


    public static DemandAdjustment getDemandAdjustment() {
        return demandAdjustment;
    }

    public static int getMaxStartYear() {
        if (TESTING_FLAG)
            return MAX_START_YEAR_TESTING;
        else
            return (trainingFlag) ? MAX_START_YEAR_TRAINING : MAX_START_YEAR;
    }

    public static int getMinStartYear() {
        if (TESTING_FLAG)
            return MIN_START_YEAR_TESTING;
        else
            return (trainingFlag) ? MIN_START_YEAR_TRAINING : MIN_START_YEAR;
    }

    public static void validateStartYear(int year) {
        int min = getMinStartYear();
        int max = getMaxStartYear();
        if (year < min || ((TESTING_FLAG || trainingFlag) && year > max)) {
            String mode;
            if (TESTING_FLAG) mode = "testing data";
            else if (trainingFlag) mode = "training data";
            else mode = "real data";
            throw new IllegalArgumentException(
                    "Start year " + year + " is outside the allowed range [" + min + ", " +
                            ((TESTING_FLAG || trainingFlag) ? max : "no fixed maximum") + "] for " + mode + ".");
        }
    }

    public static String getUKMODOutputDirectory() {
        if (TESTING_FLAG)
            return UKMOD_OUTPUT_DIRECTORY;
        else
            return (trainingFlag) ? UKMOD_TRAINING_DIRECTORY : UKMOD_OUTPUT_DIRECTORY;
    }

    public static String getUKMODpolicyForThisYear(int year) {
        return getUKMODpolicyForThisYear(year, UKMODpolicySchedule);
    }

    /*
    public static MultiKeyMap getProbSick() {
        return probSick;
    }
    */
    /*
    public static double getUnemploymentRatesForRegion(Region demRgn) {
        return unemploymentRatesByRegion.get(demRgn);
    }
    */

    public static MultiKeyCoefficientMap getPartnershipTypesFrequency() {
        return partnershipTypesFrequency;
    }

    public static MultiKeyCoefficientMap getCoeffCovarianceHealthH1() { return coeffCovarianceHealthH1; }


    public static MultiKeyCoefficientMap getCoeffCovarianceWagesMalesE() { return coeffCovarianceWagesMalesE; }
    public static MultiKeyCoefficientMap getCoeffCovarianceWagesMalesNE() { return coeffCovarianceWagesMalesNE; }
    public static MultiKeyCoefficientMap getCoeffCovarianceWagesFemalesE() { return coeffCovarianceWagesFemalesE; }
    public static MultiKeyCoefficientMap getCoeffCovarianceWagesFemalesNE() { return coeffCovarianceWagesFemalesNE; }
    public static MultiKeyCoefficientMap getCoefficientMapRMSE() { return coefficientMapRMSE; }


    public static double getMortalityProbability(Gender demSex, int age, int year) {

        double mortalityProbability;
        int yearEval = Math.min(mortalityProbabilityMaxYear, Math.max(mortalityProbabilityMinYear, year));
        int ageEval = Math.min(mortalityProbabilityMaxAge, age);
        Number prob = ((Number) mortalityProbabilityByGenderAgeYear.getValue(demSex.toString(), ageEval, yearEval));
        if (prob==null) {
            throw new IllegalAccessError("ERROR - problem evaluating mortality probability for year: " + yearEval + ", age: " + ageEval + " and demSex " + demSex.toString());
        }
        mortalityProbability = prob.doubleValue() / 100000.0;

        return mortalityProbability;
    }

    public static Double getEquivalisedIncome(Gender demSex, int age, int year) {

        Double val = null;
        int ageHere = Math.min(age, equivalisedIncomeMaxAge);
        if (year<=equivalisedIncomeMaxYear && year>=equivalisedIncomeMinYear) {
            // obtain value from observed matrix

            Number nn = ((Number) equivalisedIncomeByGenderAgeYear.getValue(demSex.toString(), ageHere, year));
            if (nn==null) {
                throw new IllegalAccessError("ERROR - problem evaluating mean equivalised income for year: " + year + ", age: " + ageHere + " and demSex " + demSex.toString());
            }
            val = nn.doubleValue();
        }
        return val;
    }

    public static double getPopulationProjections(Gender demSex, Region demRgn, int age, int year) {

        double populationProjection;
        int yearEval = Math.min(populationProjectionsMaxYear, Math.max(populationProjectionsMinYear, year));
        int ageEval = Math.min(populationProjectionsMaxAge, age);
        Number val = ((Number)populationProjections.getValue(demSex.toString(), demRgn.toString(), ageEval, yearEval));
        if (val==null)
            throw new IllegalAccessError("ERROR - problem evaluating population projection for year: " + yearEval + ", age: " + ageEval + ", demRgn: " + demRgn.toString() + " and demSex: " + demSex.toString());
        populationProjection = val.doubleValue();

        return populationProjection;
    }

    public static int getPopulationProjectionsMaxAge() { return populationProjectionsMaxAge; }

    public static int getPopulationProjectionsMaxYear() { return populationProjectionsMaxYear; }

    public static double getFertilityF1Rate(int year) {
        NavigableMap<Integer, Double> rates = getFertilityF1Rates();
        if (year < rates.firstKey())
            throw new IllegalArgumentException("F1 fertility rate is unavailable before " + rates.firstKey() + ": " + year);
        return rates.get(rates.floorKey(Math.min(year, rates.lastKey())));
    }

    private static NavigableMap<Integer, Double> getFertilityF1Rates() {
        NavigableMap<Integer, Double> rates = fertilityF1Rates;
        if (rates == null) {
            synchronized (Parameters.class) {
                rates = fertilityF1Rates;
                if (rates == null) {
                    rates = loadFertilityF1Rates();
                    fertilityF1Rates = rates;
                }
            }
        }
        return rates;
    }

    private static NavigableMap<Integer, Double> loadFertilityF1Rates() {
        File inputFile = new File(PROJECTIONS_DIRECTORY, "fertility_f1_rates.xlsx");
        NavigableMap<Integer, Double> rates = new TreeMap<>();
        try (InputStream input = Files.newInputStream(inputFile.toPath());
             Workbook workbook = WorkbookFactory.create(input)) {
            if (workbook.getNumberOfSheets() != 1)
                throw new IllegalArgumentException("Expected exactly one sheet in " + inputFile);
            Sheet sheet = workbook.getSheetAt(0);
            DataFormatter formatter = new DataFormatter(Locale.ROOT);
            Row header = sheet.getRow(sheet.getFirstRowNum());
            if (header == null || header.getFirstCellNum() != 0 || header.getLastCellNum() != 2
                    || !formatter.formatCellValue(header.getCell(0)).trim().equals("year")
                    || !formatter.formatCellValue(header.getCell(1)).trim().equals("rate"))
                throw new IllegalArgumentException("Expected columns year,rate in " + inputFile);
            for (int rowIndex = sheet.getFirstRowNum() + 1; rowIndex <= sheet.getLastRowNum(); rowIndex++) {
                Row row = sheet.getRow(rowIndex);
                if (row == null || row.getLastCellNum() < 0)
                    continue;
                if (row.getFirstCellNum() != 0 || row.getLastCellNum() != 2
                        || row.getCell(0) == null || row.getCell(1) == null)
                    throw new IllegalArgumentException("Expected year and rate in " + inputFile + " at row " + (rowIndex + 1));
                int year = Integer.parseInt(formatter.formatCellValue(row.getCell(0)).trim());
                double rate = Double.parseDouble(formatter.formatCellValue(row.getCell(1)).trim());
                if (!Double.isFinite(rate) || rate < 0.0)
                    throw new IllegalArgumentException("Invalid F1 fertility rate for year " + year + ": " + rate);
                if (rates.put(year, rate) != null)
                    throw new IllegalArgumentException("Duplicate F1 fertility rate for year " + year);
            }
        } catch (IOException | NumberFormatException e) {
            throw new IllegalStateException("Unable to load F1 fertility rates from " + inputFile, e);
        }
        if (rates.isEmpty())
            throw new IllegalStateException("No F1 fertility rates found in " + inputFile);
        for (int year = rates.firstKey(); year <= rates.lastKey(); year++) {
            if (!rates.containsKey(year))
                throw new IllegalStateException("Missing F1 fertility rate for year " + year + " in " + inputFile);
        }
        return Collections.unmodifiableNavigableMap(rates);
    }

    public static MultiKeyCoefficientMap getFertilityProjectionsByYear() { return fertilityProjectionsByYear; }
    public static double getFertilityProjectionsByYear(int year) {
        int yearHere = Math.min(fertilityProjectionsMaxYear, Math.max(fertilityProjectionsMinYear, year));
        return ((Number) fertilityProjectionsByYear.getValue("Value", yearHere)).doubleValue();
    }

    public synchronized static double[] getWageAndAgeDifferentialMultivariateNormalDistribution(long statSeed) {
        wageAndAgeDifferentialMultivariateNormalDistribution.reseedRandomGenerator(statSeed);
        return wageAndAgeDifferentialMultivariateNormalDistribution.sample();
    }

    public static BinomialRegression<Indicator> getRegLeaveHomeP1a() {
        return regLeaveHomeP1a;
    }

    public static BinomialRegression<Indicator> getRegRetirementR1a() {
        return regRetirementR1a;
    }

    public static BinomialRegression<Indicator> getRegRetirementR1b() {
        return regRetirementR1b;
    }

    public static BinomialRegression<Indicator> getRegChildcareC1a() { return regChildcareC1a; }

    public static LinearRegression getRegChildcareC1b() {
        return regChildcareC1b;
    }

    // Access validation data
    private static double nanIfNull(MultiKeyCoefficientMap map, int year, String label) {
        // FIXME: why year-1?
        var val = (Number) map.getValue(year - 1, label);
        if (val == null) {
            return Double.NaN;
        }
        return val.doubleValue();
    }

    private static String ageStr(int from, int to) {
        return from + "_" + to;
    }

    private static String genderStr(Gender gender) {
        return switch (gender) {
            case Female -> "female";
            case Male -> "male";
        };
    }

    private static String eduStr(Education education) {
        return switch (education) {
            case Low -> "dehc3_low";
            case Medium -> "dehc3_med";
            case High -> "dehc3_high";
            case InEducation -> "dehc3_ineducation";
        };
    }

    private static String eduLevelStr(EducationLevel level) {
        return switch (level) {
            case Low -> "low";
            case Medium -> "med";
            case High -> "high";
        };
    }

    public static double validationStudents(int year) {
        return nanIfNull(validationStudentsByAge, year, "ageGroup_All");
    }

    public static double validationStudents(int year, int ageFrom, int ageTo) {
        var label = String.join("_", "ageGroup", ageStr(ageFrom, ageTo));
        return nanIfNull(validationStudentsByAge, year, label);
    }

    public static double validationStudents(int year, Region region) {
        var label = String.join("_", "region", region.name());
        return nanIfNull(validationStudentsByRegion, year, label);
    }

    public static double validationEduc(int year, EducationLevel level) {
        var label = String.join("_", "educ", eduLevelStr(level));
        return nanIfNull(validationEducationLevel, year, label);
    }

    public static double validationEduc(int year, EducationLevel level, int ageFrom, int ageTo) {
        var label = String.join("_", "educ", eduLevelStr(level), ageStr(ageFrom, ageTo));
        return nanIfNull(validationEducationLevelByAge, year, label);
    }

    public static double validationEduc(int year, EducationLevel level, Region region) {
        var label = String.join("_", "educ", eduLevelStr(level), region.name());
        return nanIfNull(validationEducationLevelByRegion, year, label);
    }

    public static double validationPartnered(int year) {
        var label = String.join("_", "partnered", "All");
        return nanIfNull(validationPartneredShareByRegion, year, label);
    }

    public static double validationPartnered(int year, Region region) {
        var label = String.join("_", "partnered", region.name());
        return nanIfNull(validationPartneredShareByRegion, year, label);
    }

    public static double validationDisabled(int year, Gender gender, int ageFrom, int ageTo) {
        var label = String.join("_", "disabled", genderStr(gender), ageStr(ageFrom, ageTo));
        return nanIfNull(validationDisabledByAge, year, label);
    }

    public static double validationDisabled(int year, Gender gender) {
        var label = String.join("_", "dlltsd", genderStr(gender));
        return nanIfNull(validationDisabledByGender, year, label);
    }

    public static double validationHealth(int year, Gender gender, int ageFrom, int ageTo) {
        var label = String.join("_", "health", genderStr(gender), ageStr(ageFrom, ageTo));
        return nanIfNull(validationHealthByAge, year, label);
    }

    public static double validationMentalHealth(int year, Gender gender, int ageFrom, int ageTo) {
        var label = String.join("_", "mental_health", genderStr(gender), ageStr(ageFrom, ageTo));
        return nanIfNull(validationMentalHealthByAge, year, label);
    }

    public static double validationHealthMcs(int year, Gender gender, int ageFrom, int ageTo) {
        var label = String.join("_", "health_mcs_score", genderStr(gender), ageStr(ageFrom, ageTo));
        return nanIfNull(validationHealthMCSByAge, year, label);
    }

    public static double validationHealthPcs(int year, Gender gender, int ageFrom, int ageTo) {
        var label = String.join("_", "health_pcs_score", genderStr(gender), ageStr(ageFrom, ageTo));
        return nanIfNull(validationHealthPCSByAge, year, label);
    }

    public static double validationLifeSatisfaction(int year, Gender gender, int ageFrom, int ageTo) {
        var label = String.join("_", "life_satisfaction", genderStr(gender), ageStr(ageFrom, ageTo));
        return nanIfNull(validationLifeSatisfactionByAge, year, label);
    }

    public static double validationPsychDistress(int year, Gender gender, int ageFrom, int ageTo) {
        var label = String.join("_", "psych_distress", genderStr(gender), ageStr(ageFrom, ageTo));
        return nanIfNull(validationPsychDistressByAge, year, label);
    }

    public static double validationPsychDistressLow(int year, Gender gender, int ageFrom, int ageTo) {
        var label = String.join("_", "psych_distress", genderStr(gender), ageStr(ageFrom, ageTo));
        return nanIfNull(validationPsychDistressByAgeLow, year, label);
    }

    public static double validationPsychDistressMed(int year, Gender gender, int ageFrom, int ageTo) {
        var label = String.join("_", "psych_distress", genderStr(gender), ageStr(ageFrom, ageTo));
        return nanIfNull(validationPsychDistressByAgeMed, year, label);
    }

    public static double validationPsychDistressHigh(int year, Gender gender, int ageFrom, int ageTo) {
        var label = String.join("_", "psych_distress", genderStr(gender), ageStr(ageFrom, ageTo));
        return nanIfNull(validationPsychDistressByAgeHigh, year, label);
    }

    public static double validationEmployment(int year, Gender gender) {
        // this one has a different gender label than others...
        var label = String.join("_", "employed", gender.name());
        return nanIfNull(validationEmploymentByGender, year, label);
    }

    public static double validationEmployment(int year, Gender gender, int ageFrom, int ageTo) {
        var label = String.join("_", "employed", genderStr(gender), ageStr(ageFrom, ageTo));
        return nanIfNull(validationEmploymentByAgeAndGender, year, label);
    }

    // FIXME: enum for maternity state
    public static double validationEmployment(int year, boolean withChild, boolean childIsInfant) {
        String chStr;
        if (withChild) {
            if (childIsInfant) {
                chStr = "with_child_0_5";
            } else {
                chStr = "with_child_6_18";
            }
        } else {
            chStr = "without_child";
        }
        var label = String.join("_", "emp", chStr);
        return nanIfNull(validationEmploymentByMaternity, year, label);
    }

    public static double validationEmployment(int year, Gender gender, Region region) {
        var label = String.join("_", "employed", genderStr(gender), region.name());
        return nanIfNull(validationEmploymentByGenderAndRegion, year, label);
    }

    public static double validationLabourSupply(int year, Education education) {
        // this one has a different education label than others...
        var label = String.join("_", "labour_supply", education.name());
        return nanIfNull(validationLabourSupplyByEducation, year, label);
    }

    // FIXME: enum for status
    /// `status` can be `"employed"`, `"notemployedretired"`, `"student"`
    public static double validationActivityStatus(int year, String status) {
        var label = String.join("_", "as", status);
        return nanIfNull(validationActivityStatus, year, label);
    }

    public static double validationHomeOwnership(int year) {
        var val = (Number) validationHomeownershipBenefitUnits.getValue(year - 1);
        if (val == null) {
            return Double.NaN;
        }
        return val.doubleValue();
    }

    public static double validationGrossEarnings(int year, Gender gender, Education education) {
        var label = String.join("_", "grossearnings", genderStr(gender), eduStr(education));
        return nanIfNull(validationGrossEarningsByGenderAndEducation, year, label);
    }

    public static double validationLhw(int year, Gender gender) {
        var label = String.join("_", "lhw", genderStr(gender));
        return nanIfNull(validationLhwByGenderAndEducation, year, label);
    }

    public static double validationLhw(int year, Gender gender, Education education) {
        var label = String.join("_", "lhw", genderStr(gender), eduStr(education));
        return nanIfNull(validationLhwByGenderAndEducation, year, label);
    }

    public static double validationHourlyWage(int year, Gender gender, Education education) {
        var label = String.join("_", "hourlywage", genderStr(gender), eduStr(education));
        return nanIfNull(hourlyWageByGenderAndEducation, year, label);
    }

    ///////////////////////////////////////////GETTERS FOR COVID-19 LABOUR TRANSITIONS//////////////////////////////////
    public static BinomialRegression<Indicator> getRegC19LS_SE() {
        return regC19LS_SE;
    }

    public static MultinomialRegression<Les_transitions_E1> getRegC19LS_E1() {return regC19LS_E1;}
    public static MultinomialRegression<Les_transitions_FF1> getRegC19LS_FF1() {return regC19LS_FF1;}
    public static MultinomialRegression<Les_transitions_FX1> getRegC19LS_FX1() {return regC19LS_FX1;}
    public static MultinomialRegression<Les_transitions_S1> getRegC19LS_S1() {return regC19LS_S1;}
    public static MultinomialRegression<Les_transitions_U1> getRegC19LS_U1() {return regC19LS_U1;}

    public static LinearRegression getRegC19LS_E2a() {
        return regC19LS_E2a;
    }

    public static LinearRegression getRegC19LS_E2b() {
        return regC19LS_E2b;
    }

    public static LinearRegression getRegC19LS_F2a() {
        return regC19LS_F2a;
    }

    public static LinearRegression getRegC19LS_F2b() {
        return regC19LS_F2b;
    }

    public static LinearRegression getRegC19LS_F2c() {
        return regC19LS_F2c;
    }

    public static LinearRegression getRegC19LS_S2a() {
        return regC19LS_S2a;
    }

    public static LinearRegression getRegC19LS_U2a() {
        return regC19LS_U2a;
    }

    public static BinomialRegression<Indicator> getRegC19LS_S3() {
        return regC19LS_S3;
    }

    public static LinearRegression getRegWagesMalesE() {
        return regWagesMalesE;
    }

    public static LinearRegression getRegWagesMalesNE() {
        return regWagesMalesNE;
    }

    public static LinearRegression getRegWagesFemalesE() {
        return regWagesFemalesE;
    }

    public static LinearRegression getRegWagesFemalesNE() {
        return regWagesFemalesNE;
    }

    public static LinearRegression getRegEmploymentSelectionMaleE() {
        return regEmploymentSelectionMaleE;
    }

    public static LinearRegression getRegEmploymentSelectionMaleNE() {
        return regEmploymentSelectionMaleNE;
    }

    public static LinearRegression getRegEmploymentSelectionFemaleE() {
        return regEmploymentSelectionFemaleE;
    }

    public static LinearRegression getRegEmploymentSelectionFemaleNE() {
        return regEmploymentSelectionFemaleNE;
    }

    public static void loadTimeSeriesFactorMaps(Country country) {

        // load demYear varying rates
        priceMapRealSavingReturns = ExcelAssistant.loadCoefficientMap(MODEL_PARAMETERS_DIRECTORY + "economic_time_series.xlsx", "saving_returns", 1, 1);
        priceMapRealPensionReturns = ExcelAssistant.loadCoefficientMap(MODEL_PARAMETERS_DIRECTORY + "economic_time_series.xlsx", "pension_returns", 1, 1);
        priceMapRealHousingReturns = ExcelAssistant.loadCoefficientMap(MODEL_PARAMETERS_DIRECTORY + "economic_time_series.xlsx", "housing_returns", 1, 1);
        priceMapRealMortgageRates = ExcelAssistant.loadCoefficientMap(MODEL_PARAMETERS_DIRECTORY + "economic_time_series.xlsx", "mortgage_rates", 1, 1);
        priceMapRealDebtCostLow = ExcelAssistant.loadCoefficientMap(MODEL_PARAMETERS_DIRECTORY + "economic_time_series.xlsx", "debt_cost_low", 1, 1);
        priceMapRealDebtCostHigh = ExcelAssistant.loadCoefficientMap(MODEL_PARAMETERS_DIRECTORY + "economic_time_series.xlsx", "debt_cost_hi", 1, 1);
        priceMapRealSavingReturns = ExcelAssistant.loadCoefficientMap(MODEL_PARAMETERS_DIRECTORY + "economic_time_series.xlsx", "saving_returns", 1, 1);
        priceMapRealDebtCostLow = ExcelAssistant.loadCoefficientMap(MODEL_PARAMETERS_DIRECTORY + "economic_time_series.xlsx", "debt_cost_low", 1, 1);
        priceMapRealDebtCostHigh = ExcelAssistant.loadCoefficientMap(MODEL_PARAMETERS_DIRECTORY + "economic_time_series.xlsx", "debt_cost_hi", 1, 1);

        // load demYear varying wage rates
        wageRateFormalSocialCare = ExcelAssistant.loadCoefficientMap(MODEL_PARAMETERS_DIRECTORY + "economic_time_series.xlsx", "carer_hourly_wage", 1, 1);

        // load demYear varying indices
        upratingIndexMapRealGDP = ExcelAssistant.loadCoefficientMap(MODEL_PARAMETERS_DIRECTORY + "economic_time_series.xlsx", "gdp", 1, 1);
        upratingIndexMapInflation = ExcelAssistant.loadCoefficientMap(MODEL_PARAMETERS_DIRECTORY + "economic_time_series.xlsx", "inflation", 1, 1);
        upratingIndexMapRealWageGrowth = ExcelAssistant.loadCoefficientMap(MODEL_PARAMETERS_DIRECTORY + "economic_time_series.xlsx", "wage_growth", 1, 1);
        applyEconomicTimeSeriesStartValues();
        socialCareProvisionTimeAdjustment = ExcelAssistant.loadCoefficientMap(ALIGNMENT_DIRECTORY + "alignment_adjustment_series.xlsx", "care_adjustment", 1, 1);
        partnershipTimeAdjustment = ExcelAssistant.loadCoefficientMap(ALIGNMENT_DIRECTORY + "alignment_adjustment_series.xlsx", "cohabitation_adjustment", 1, 1);
        studentsTimeAdjustment = ExcelAssistant.loadCoefficientMap(ALIGNMENT_DIRECTORY + "alignment_adjustment_series.xlsx", "students_adjustment", 1, 1);
        fertilityTimeAdjustment = ExcelAssistant.loadCoefficientMap(ALIGNMENT_DIRECTORY + "alignment_adjustment_series.xlsx", "fertility_adjustment", 1, 1);
        // direct probit shift on R1a/R1b (Person.updateRetirementStatus), like students_adjustment on E1a; not
        // appended to the regression coefficients, so the workbook value is not counted twice
        retirementTimeAdjustment = ExcelAssistant.loadCoefficientMap(ALIGNMENT_DIRECTORY + "alignment_adjustment_series.xlsx", "retirement_adjustment", 1, 1);
        utilityTimeAdjustmentSingleMales = ExcelAssistant.loadCoefficientMap(ALIGNMENT_DIRECTORY + "alignment_adjustment_series.xlsx", "utility_adj_smales", 1, 1);
        utilityTimeAdjustmentSingleFemales = ExcelAssistant.loadCoefficientMap(ALIGNMENT_DIRECTORY + "alignment_adjustment_series.xlsx", "utility_adj_sfemales", 1, 1);
        utilityTimeAdjustmentACMales = ExcelAssistant.loadCoefficientMap(ALIGNMENT_DIRECTORY + "alignment_adjustment_series.xlsx", "utility_adj_acmales", 1, 1);
        utilityTimeAdjustmentACFemales = ExcelAssistant.loadCoefficientMap(ALIGNMENT_DIRECTORY + "alignment_adjustment_series.xlsx", "utility_adj_acfemales", 1, 1);

        utilityTimeAdjustmentCouples = ExcelAssistant.loadCoefficientMap(ALIGNMENT_DIRECTORY + "alignment_adjustment_series.xlsx", "utility_adj_couples", 1, 1);
        utilityTimeAdjustmentSingleDepMen = ExcelAssistant.loadCoefficientMap(ALIGNMENT_DIRECTORY + "alignment_adjustment_series.xlsx", "utility_adj_singledepmen", 1, 1);
        utilityTimeAdjustmentSingleDepWomen = ExcelAssistant.loadCoefficientMap(ALIGNMENT_DIRECTORY + "alignment_adjustment_series.xlsx", "utility_adj_singledepwomen", 1, 1);


        // rebase indices to base year defined by BASE_PRICE_YEAR
        rebaseIndexMap(TimeSeriesVariable.GDP);
        rebaseIndexMap(TimeSeriesVariable.Inflation);
        rebaseIndexMap(TimeSeriesVariable.WageGrowth);

        //studentShare = ExcelAssistant.loadCoefficientMap(MODEL_PARAMETERS_DIRECTORY + "social_care_parameters.xlsx", "students", 1,1);
        studentShare = ExcelAssistant.loadCoefficientMap(ALIGNMENT_DIRECTORY + "alignment_targets_inSchool.xlsx", "students", 1,1);

        // share of retired persons among those aged MIN_AGE_TO_RETIRE or older (RetirementAlignment.inTargetPopulation)
        retiredShare = ExcelAssistant.loadCoefficientMap(ALIGNMENT_DIRECTORY + "alignment_targets_retirement.xlsx", "retirement", 1,1);

        // load year-specific social care policy parameters
        socialCarePolicy = ExcelAssistant.loadCoefficientMap(MODEL_PARAMETERS_DIRECTORY + "social_care_parameters.xlsx", "social care", 1, 8);
        partneredShare = ExcelAssistant.loadCoefficientMap(ALIGNMENT_DIRECTORY + "alignment_targets_partnered_share.xlsx", "partnered_share", 1, 1);
        //employedShareSingleMales = ExcelAssistant.loadCoefficientMap(MODEL_PARAMETERS_DIRECTORY + "social_care_parameters.xlsx", "employment_smales", 1, 1);
        //employedShareSingleFemales = ExcelAssistant.loadCoefficientMap(MODEL_PARAMETERS_DIRECTORY + "social_care_parameters.xlsx", "employment_sfemales", 1, 1);
        //employedShareCouples = ExcelAssistant.loadCoefficientMap(MODEL_PARAMETERS_DIRECTORY + "social_care_parameters.xlsx", "employment_couples", 1, 1);

        employedShareSingleMales = ExcelAssistant.loadCoefficientMap(ALIGNMENT_DIRECTORY + "alignment_targets_employment.xlsx", "Single_male", 1,1);
        employedShareACMales = ExcelAssistant.loadCoefficientMap(ALIGNMENT_DIRECTORY + "alignment_targets_employment.xlsx", "SingleAC_Males", 1,1);
        employedShareSingleFemales = ExcelAssistant.loadCoefficientMap(ALIGNMENT_DIRECTORY + "alignment_targets_employment.xlsx", "Single_female", 1,1);
        employedShareACFemales = ExcelAssistant.loadCoefficientMap(ALIGNMENT_DIRECTORY + "alignment_targets_employment.xlsx", "SingleAC_Females", 1,1);
        employedShareCouples = ExcelAssistant.loadCoefficientMap(ALIGNMENT_DIRECTORY + "alignment_targets_employment.xlsx", "Couples", 1,1);
        employedShareSingleDepMales = ExcelAssistant.loadCoefficientMap(ALIGNMENT_DIRECTORY + "alignment_targets_employment.xlsx", "SingleDep_Males", 1,1);
        employedShareSingleDepFemales = ExcelAssistant.loadCoefficientMap(ALIGNMENT_DIRECTORY + "alignment_targets_employment.xlsx", "SingleDep_Females", 1,1);

    }

    private static void applyEconomicTimeSeriesStartValues() {
        int year = startYear;
        putEconomicStartValue("gdp", upratingIndexMapRealGDP, year);
        putEconomicStartValue("inflation", upratingIndexMapInflation, year);
        putEconomicStartValue("wage_growth", upratingIndexMapRealWageGrowth, year);
        putEconomicStartValue("saving_returns", priceMapRealSavingReturns, year);
        putEconomicStartValue("debt_cost_low", priceMapRealDebtCostLow, year);
        putEconomicStartValue("debt_cost_hi", priceMapRealDebtCostHigh, year);
        putEconomicStartValue("carer_hourly_wage", wageRateFormalSocialCare, year);
        putEconomicStartValue("pension_returns", priceMapRealPensionReturns, year);
        putEconomicStartValue("housing_returns", priceMapRealHousingReturns, year);
        putEconomicStartValue("mortgage_rates", priceMapRealMortgageRates, year);
    }

    private static void putEconomicStartValue(String sheetName, MultiKeyCoefficientMap map, int year) {
        Double value = economicTimeSeriesStartValues.get(sheetName);
        if (value != null) {
            map.putValue(year, value);
        }
    }

    /**
     * UKHLS hours distribution used to draw realised hours, or null when USE_UKHLS_LHW_DISTRIBUTION is off
     * (Labour then falls back to a uniform draw within each band).
     */
    public static UkhlsHoursDistribution getUkhlsHoursDistribution() {
        return USE_UKHLS_LHW_DISTRIBUTION ? ukhlsHoursDistribution : null;
    }

    public static void instantiateAlignmentMaps() {
        partnershipAlignAdjustment = new HashMap<>();
        fertilityAlignAdjustment = new HashMap<>();
        for (int yy=startYear; yy<=endYear; yy++) {
            partnershipAlignAdjustment.put(yy,0.0);
            fertilityAlignAdjustment.put(yy,0.0);
        }
    }

    public static void loadTimeSeriesFactorForTaxDonor(Country country) {

        TimeSeriesVariable index = getTimeSeriesVariable(UpratingCase.TaxDonor);
        switch (index) {
            case GDP -> {
                upratingIndexMapRealGDP = ExcelAssistant.loadCoefficientMap(MODEL_PARAMETERS_DIRECTORY + "economic_time_series.xlsx", "gdp", 1, 1);
                rebaseIndexMap(TimeSeriesVariable.GDP);
            }
            case WageGrowth -> {
                upratingIndexMapRealWageGrowth = ExcelAssistant.loadCoefficientMap(MODEL_PARAMETERS_DIRECTORY + "economic_time_series.xlsx", "wage_growth", 1, 1);
                rebaseIndexMap(TimeSeriesVariable.WageGrowth);
            }
            case Inflation -> {
                upratingIndexMapInflation = ExcelAssistant.loadCoefficientMap(MODEL_PARAMETERS_DIRECTORY + "economic_time_series.xlsx", "inflation", 1, 1);
                rebaseIndexMap(TimeSeriesVariable.Inflation);
            }
        }
    }

    private static void rebaseIndexMap(TimeSeriesVariable indexType) {
        rebaseIndexMap(indexType, BASE_PRICE_YEAR, true);
    }

    private static void rebaseIndexMap(TimeSeriesVariable timeSeriesVariable, int baseYear, boolean ratioAdjust) {

        MultiKeyCoefficientMap map = getTimeSeriesValueMap(timeSeriesVariable);
        double valueBase = getTimeSeriesValue(baseYear, timeSeriesVariable);
        for (var key : map.keySet()) {

            double valueHere = ((Number) map.getValue(key)).doubleValue();
            if (ratioAdjust) {
                map.replace(key, valueHere/valueBase);
            } else {
                map.replace(key, valueHere - valueBase);
            }
        }
    }

    private static MultiKeyCoefficientMap getTimeSeriesValueMap(TimeSeriesVariable timeSeriesVariable) {

        MultiKeyCoefficientMap map = null;
        switch (timeSeriesVariable) {
            case GDP -> {
                map = upratingIndexMapRealGDP;
            }
            case GDPperCapita -> {
                map = mapRealGDPperCapita;
            }
            case Inflation -> {
                map = upratingIndexMapInflation;
            }
            case WageGrowth -> {
                map = upratingIndexMapRealWageGrowth;
            }
            case CarerWageRate -> {
                map = wageRateFormalSocialCare;
            }
            case CareProvisionAdjustment -> {
                map = socialCareProvisionTimeAdjustment;
            }
            case PartnershipAdjustment -> {
                map = partnershipTimeAdjustment;
            }
            case FertilityAdjustment -> {
                map = fertilityTimeAdjustment;
            }
            case UtilityAdjustmentSingleMales -> {
                map = utilityTimeAdjustmentSingleMales;
            }
            case UtilityAdjustmentACMales -> {
                map = utilityTimeAdjustmentACMales;
            }
            case UtilityAdjustmentSingleFemales -> {
                map = utilityTimeAdjustmentSingleFemales;
            }
            case UtilityAdjustmentACFemales -> {
                map = utilityTimeAdjustmentACFemales;
            }
            case UtilityAdjustmentSingleDepMen -> {
                map = utilityTimeAdjustmentSingleDepMen;
            }
            case UtilityAdjustmentSingleDepWomen -> {
                map = utilityTimeAdjustmentSingleDepWomen;
            }

            case UtilityAdjustmentCouples -> {
                map = utilityTimeAdjustmentCouples;
            }
            case InSchoolAdjustment -> {
                map = studentsTimeAdjustment;
            }
            case RetirementAdjustment -> {
                map = retirementTimeAdjustment;
            }
            case FixedRetirementAge -> {
                map = fixedRetireAge;
            }
        }
        return map;
    }

    private static MultiKeyCoefficientMap getTargetShareMap(TargetShares targetShareType) {

        MultiKeyCoefficientMap map = null;
        switch (targetShareType) {
            case Partnership -> {
                map = partneredShare;
            }
            case Retirement -> {
                map = retiredShare;
            }
            case Students -> {
                map = studentShare;
            }
            case EmploymentSingleMales -> {
                map = employedShareSingleMales;
            }
            case EmploymentACMales -> {
                map = employedShareACMales;
            }
            case EmploymentSingleFemales -> {
                map = employedShareSingleFemales;
            }
            case EmploymentACFemales -> {
                map = employedShareACFemales;
            }
            case EmploymentSingleDepMales -> {
                map = employedShareSingleDepMales;
            }
            case EmploymentSingleDepFemales -> {
                map = employedShareSingleDepFemales;
            }
            case EmploymentCouples -> {
                map = employedShareCouples;
            }
        }

        return map;
    }

    public static Double getTimeSeriesIndex(int year, UpratingCase upratingCase) {

        TimeSeriesVariable timeSeriesVariable = getTimeSeriesVariable(upratingCase);
        return getTimeSeriesValue(year, timeSeriesVariable);
    }

    private static TimeSeriesVariable getTimeSeriesVariable(UpratingCase upratingCase) {

        TimeSeriesVariable timeSeriesVariable = null;
        switch (upratingCase) {
            case Capital, ModelInitialise, Pension -> {
                timeSeriesVariable = TimeSeriesVariable.GDP;
            }
            case Earnings -> {
                timeSeriesVariable = TimeSeriesVariable.WageGrowth;
            }
            case TaxDonor -> {
                timeSeriesVariable = TimeSeriesVariable.Inflation;
            }
        }
        return timeSeriesVariable;
    }

    public static double getTimeSeriesValue(int year, TimeSeriesVariable timeSeriesVariable) {
        return getTimeSeriesValue(year, null, null, timeSeriesVariable);
    }

    public static double getTimeSeriesValue(int year, String stringKey1, TimeSeriesVariable timeSeriesVariable) {
        return getTimeSeriesValue(year, stringKey1, null, timeSeriesVariable);
    }

    public static double getTimeSeriesValue(int year, String stringKey1, String stringKey2, TimeSeriesVariable timeSeriesVariable) {

        MultiKeyCoefficientMap valueMap = getTimeSeriesValueMap(timeSeriesVariable);
        Object val = getObjectFromTimeSeriesValueMap(year, stringKey1, stringKey2, valueMap);
        if (val == null)
            val = extendValueTimeSeries(year, stringKey1, stringKey2, valueMap);
        return ((Number) val).doubleValue();
    }

    private static Object getObjectFromTimeSeriesValueMap(int year, String stringKey1, String stringKey2, MultiKeyCoefficientMap map) {
        if (stringKey1==null)
            return map.getValue(year);
        else if (stringKey2==null)
            return map.getValue(year, stringKey1);
        else
            return map.getValue(stringKey1, stringKey2, year);
    }

    public static void putTimeSeriesValue(int year, Object valPut, TimeSeriesVariable variableType) {
        putTimeSeriesValue(year, null, null, valPut, variableType);
    }

    public static void putTimeSeriesValue(int year, String stringKey1, Object valPut, TimeSeriesVariable variableType) {
        putTimeSeriesValue(year, stringKey1, null, valPut, variableType);
    }

    public static void putTimeSeriesValue(int year, String stringKey1, String stringKey2, Object valPut, TimeSeriesVariable variableType) {

        MultiKeyCoefficientMap valueMap = getTimeSeriesValueMap(variableType);
        putTimeSeriesValue(year, stringKey1, stringKey2, valPut, valueMap);
    }

    public static void putTimeSeriesValue(int year, String stringKey1, String stringKey2, Object valPut, MultiKeyCoefficientMap valueMap) {

        Object val = getObjectFromTimeSeriesValueMap(year, stringKey1, stringKey2, valueMap);
        if (val == null) {
            if (stringKey1==null)
                valueMap.putValue(year, valPut);
            else if (stringKey2==null)
                valueMap.putValue(year, stringKey1, valPut);
            else
                valueMap.putValue(stringKey1, stringKey2, year, valPut);
        } else {
            if (stringKey1==null)
                valueMap.replaceValue(year, valPut);
            else if (stringKey2==null)
                valueMap.replaceValue(year, stringKey1, valPut);
            else
                valueMap.replaceValue(stringKey1, stringKey2, year, valPut);
        }
    }

    private synchronized static Object extendValueTimeSeries(int year, String stringKey1, String stringKey2, MultiKeyCoefficientMap mapToExtend) {

        Object valObj = getObjectFromTimeSeriesValueMap(year, stringKey1, stringKey2, mapToExtend);
        if (valObj == null) {
            // Extend from the nearest available observation. If the immediate
            // neighbouring year is missing, use the nearest available year on
            // that side and annualise the growth over the full gap.
            int searchDirection = year < getMinStartYear() ? 1 : -1;
            Integer mapYear = findAvailableTimeSeriesYear(year, searchDirection,
                    stringKey1, stringKey2, mapToExtend);
            if (mapYear == null) {
                throw new IllegalStateException("No time-series value available to extend year " + year);
            }

            valObj = getObjectFromTimeSeriesValueMap(mapYear, stringKey1, stringKey2, mapToExtend);
            double val = ((Number) valObj).doubleValue();
            double growthFactor = 1.0;
            if (year > mapYear) {
                // Extend series forward through year.
                Integer previousYear = findAvailableTimeSeriesYear(mapYear - 1, -1,
                        stringKey1, stringKey2, mapToExtend);
                if (previousYear != null) {
                    Object valObj1 = getObjectFromTimeSeriesValueMap(previousYear,
                            stringKey1, stringKey2, mapToExtend);
                    growthFactor = annualGrowthFactor(val, ((Number) valObj1).doubleValue(),
                            mapYear - previousYear);
                }
                for (int yy = mapYear + 1; yy <= year; yy++) {
                    val *= growthFactor;
                    putTimeSeriesValue(yy, stringKey1, stringKey2, val, mapToExtend);
                }
            } else {
                // Extend series backward through year.
                Integer nextYear = findAvailableTimeSeriesYear(mapYear + 1, 1,
                        stringKey1, stringKey2, mapToExtend);
                if (nextYear != null) {
                    Object valObj1 = getObjectFromTimeSeriesValueMap(nextYear,
                            stringKey1, stringKey2, mapToExtend);
                    growthFactor = annualGrowthFactor(val, ((Number) valObj1).doubleValue(),
                            nextYear - mapYear);
                }
                for (int yy = mapYear - 1; yy >= year; yy--) {
                    val *= growthFactor;
                    putTimeSeriesValue(yy, stringKey1, stringKey2, val, mapToExtend);
                }
            }
        }
        return getObjectFromTimeSeriesValueMap(year, stringKey1, stringKey2, mapToExtend);
    }

    private static Integer findAvailableTimeSeriesYear(int startYear, int direction,
                                                        String stringKey1, String stringKey2,
                                                        MultiKeyCoefficientMap map) {
        for (int candidate = startYear; candidate >= 1900 && candidate <= 2500; candidate += direction) {
            if (getObjectFromTimeSeriesValueMap(candidate, stringKey1, stringKey2, map) != null) {
                return candidate;
            }
        }
        return null;
    }

    private static double annualGrowthFactor(double currentValue, double referenceValue, int yearGap) {
        if (yearGap <= 0 || !Double.isFinite(currentValue) || !Double.isFinite(referenceValue)
                || Math.abs(referenceValue) <= 1.0E-9) {
            return 1.0;
        }

        double ratio = currentValue / referenceValue;
        if (!Double.isFinite(ratio) || ratio <= 0.0) {
            return 1.0;
        }
        return Math.pow(ratio, 1.0 / yearGap);
    }

    private static MultiKeyCoefficientMap getTimeSeriesRateMap(TimeVaryingRate rateType) {

        MultiKeyCoefficientMap map = null;
        switch (rateType) {
            case RealSavingReturn -> {
                map = priceMapRealSavingReturns;
            }
            case RealPensionReturn -> {
                map = priceMapRealPensionReturns;
            }
            case RealHousingReturn -> {
                map = priceMapRealHousingReturns;
            }
            case RealMortgageRate -> {
                map = priceMapRealMortgageRates;
            }
            case RealDebtCostLow -> {
                map = priceMapRealDebtCostLow;
            }
            case RealDebtCostHigh -> {
                map = priceMapRealDebtCostHigh;
            }
        }

        return map;
    }

    private static Double getTimeSeriesRateParameter(TimeVaryingRate rateType) {

        switch (rateType) {
            case RealSavingReturn -> {
                return averageSavingReturns;
            }
            case RealDebtCostLow -> {
                return averageDebtCostLow;
            }
            case RealDebtCostHigh -> {
                return averageDebtCostHigh;
            }
        }
        throw new RuntimeException("failed to find requested demYear varying rate");
    }

    private static void setTimeSeriesRateParameter(TimeVaryingRate rateType, double val) {

        switch (rateType) {
            case RealSavingReturn -> {
                averageSavingReturns = val;
                return;
            }
            case RealDebtCostLow -> {
                averageDebtCostLow = val;
                return;
            }
            case RealDebtCostHigh -> {
                averageDebtCostHigh = val;
                return;
            }
        }
        throw new RuntimeException("failed to find requested demYear varying rate");
    }

    public static double getTimeSeriesRate(int year, TimeVaryingRate rateType) {

        if (flagDefaultToTimeSeriesAverages) {
            return getSampleAverageRate(rateType);
        } else {
            MultiKeyCoefficientMap rateMap = getTimeSeriesRateMap(rateType);
            Object val = rateMap.getValue(year);
            if (val == null)
                val = extendRateTimeSeries(year, rateMap);
            return ((Number) val).doubleValue();
        }
    }

    private synchronized static Object extendRateTimeSeries(int year, MultiKeyCoefficientMap mapToExtend) {

        Object val = mapToExtend.getValue(year);
        if (val == null) {
            // assume that series is capped at end by rates to assume for out-of sample projections

            Integer yearMin = null, yearMax = null;
            for (Object key: mapToExtend.keySet()) {
                // loop over all existing keys to search for min and max

                int yearHere = key.hashCode();
                if (yearHere>0) {

                    if (yearHere<1900 || yearHere>2500)
                        throw new RuntimeException("problem extending time series");
                    if (yearMin == null) {
                        yearMin = yearHere;
                        yearMax = yearHere;
                    }
                    if (yearHere < yearMin) yearMin = yearHere;
                    if (yearHere > yearMax) yearMax = yearHere;
                }
            }
            if (year > yearMax) {
                // extend series forward through demYear

                double outOfSampleRate = ((Number) mapToExtend.getValue(yearMax)).doubleValue();
                for (int yy = yearMax + 1; yy <= year; yy++) {
                    mapToExtend.putValue(yy, outOfSampleRate);
                }
                val = outOfSampleRate;
            }
            if (year < yearMin) {
                // extend series backward through demYear

                double outOfSampleRate = ((Number) mapToExtend.getValue(yearMin)).doubleValue();
                for (int yy = yearMin - 1; yy >= year; yy--) {
                    mapToExtend.putValue(yy, outOfSampleRate);
                }
                val = outOfSampleRate;
            }
        }
        return val;
    }

    public static double getSampleAverageRate(TimeVaryingRate rateType) {

        Double val = getTimeSeriesRateParameter(rateType);
        if (!isFinite(val)) {

            val = 0.0;
            double nn = 0.0;
            MultiKeyCoefficientMap rateMapToUse = getTimeSeriesRateMap(rateType);
            for (Object key: rateMapToUse.keySet()) {
                // loop over all existing keys to obtain sample average

                nn ++;
                val += ((Number) rateMapToUse.getValue(key)).doubleValue();
            }
            val /= nn;
            setTimeSeriesRateParameter(rateType, val);
        }
        return val;
    }

    public static void setEnableIntertemporalOptimisations(boolean val) {
        enableIntertemporalOptimisations = val;
        if (val)
            projectNonPensionWealth = true;
    }

    public static double getTargetShare(int year, TargetShares targetShareType) {

        MultiKeyCoefficientMap map = getTargetShareMap(targetShareType);
        Object val = map.getValue(year);
        if (val == null)
            val = extendRateTimeSeries(year, map);
        return ((Number) val).doubleValue();
    }

    public static double getSocialCarePolicyValue(int year, String param) {

        Object val = socialCarePolicy.getRowColumnValue(year, param);
        if (val == null)
            val = extendSocialCarePolicy(year, param);
        return ((Number) val).doubleValue();
    }

    public synchronized static Object extendSocialCarePolicy(int year, String param) {

        Object val = socialCarePolicy.getRowColumnValue(year, param);
        if (val==null) {
            // assume that series is capped at end by assumed geometric growth rate

            int minYear = 9999, maxYear=0;
            for (Object key : socialCarePolicy.keySet()) {
                if (key.hashCode()>0) {
                    if (key.hashCode()<1900 || key.hashCode()>2500)
                        throw new RuntimeException("problem extending time series for social policy parameters");
                    if (key.hashCode() < minYear)
                        minYear = key.hashCode();
                    if (key.hashCode() > maxYear)
                        maxYear = key.hashCode();
                }
            }
            if (year < minYear) {
                // extend backward through demYear

                Object[] values0 = (Object[]) socialCarePolicy.getValue(minYear+1);
                Object[] values1 = (Object[]) socialCarePolicy.getValue(minYear);
                for( int yy=minYear-1; yy>=year; yy--) {
                    Object[] values2 = new Object[values1.length];
                    for (int ii=0; ii<values1.length; ii++) {
                        double val0 = ((Number) values0[ii]).doubleValue();
                        double val1 = ((Number) values1[ii]).doubleValue();
                        values2[ii] = val1 * val1 / val0;
                    }
                    socialCarePolicy.putValue(yy, values2);
                    values0 = values1;
                    values1 = values2;
                }
            }
            else {
                // extend forward through demYear

                Object[] values0 = (Object[]) socialCarePolicy.getValue(maxYear-1);
                Object[] values1 = (Object[]) socialCarePolicy.getValue(maxYear);
                for( int yy=maxYear+1; yy<=year; yy++) {
                    Object[] values2 = new Object[values1.length];
                    for (int ii=0; ii<values1.length; ii++) {
                        double val0 = ((Number) values0[ii]).doubleValue();
                        double val1 = ((Number) values1[ii]).doubleValue();
                        values2[ii] = val1 * val1 / val0;
                    }
                    socialCarePolicy.putValue(yy, values2);
                    values0 = values1;
                    values1 = values2;
                }
            }
            val = socialCarePolicy.getRowColumnValue(year, param);
        }
        return val;
    }

    public static Map<MatchFeature, Map<Integer, Integer>> getTaxdbCounter() {
        return taxdbCounter;
    }
    public static void setTaxdbCounter(Map<MatchFeature, Map<Integer, Integer>> map) {
        taxdbCounter = map;
    }

    /**
     * Triple: system year, matching regime, regime index
     * @return
     */
    public static Map<Triple<Integer,Integer,Integer>,List<Integer>> getTaxdbReferences() {
        return taxdbReferences;
    }
    public static void setTaxdbReferences(Map<Triple<Integer,Integer,Integer>,List<Integer>> map) {
        taxdbReferences = map;
    }
    public static List<DonorTaxUnit> getDonorPool() {
        return donorPool;
    }
    public static void setDonorPool(List<DonorTaxUnit> list) {
        donorPool = list;
    }
    public static void setMdDualIncome(MahalanobisDistance md) {
        mdDualIncome = md;
    }
    public static MahalanobisDistance getMdDualIncome() {
        return mdDualIncome;
    }
    public static void setMdChildcare(MahalanobisDistance md) {
        mdChildcare = md;
    }
    public static MahalanobisDistance getMdChildcare() {
        return mdChildcare;
    }
    public static void setMdDualIncomeChildcare(MahalanobisDistance md) {
        mdDualIncomeChildcare = md;
    }
    public static MahalanobisDistance getMdDualIncomeChildcare() {
        return mdDualIncomeChildcare;
    }
    public static double normaliseWeeklyIncome(int priceYear, double weeklyFinancial) {
        return normaliseMonthlyIncome(priceYear, weeklyFinancial * WEEKS_PER_MONTH);
    }
    public static double normaliseWeeklyIncome(int currentPriceYear, int targetWagesYear, double weeklyFinancial) {
        return normaliseMonthlyIncome(currentPriceYear, targetWagesYear, weeklyFinancial * WEEKS_PER_MONTH);
    }
    public static double normaliseMonthlyIncome(int currentPriceYear, double monthlyFinancial) {
        return normaliseMonthlyIncome(currentPriceYear, BASE_PRICE_YEAR, currentPriceYear, currentPriceYear, monthlyFinancial);
    }
    public static double normaliseMonthlyIncome(int currentPriceYear, int targetWagesYear, double monthlyFinancial) {
        return normaliseMonthlyIncome(currentPriceYear, BASE_PRICE_YEAR, currentPriceYear, targetWagesYear, monthlyFinancial);
    }
    public static double normaliseWeeklyIncome(int currentPriceYear, int targetPriceYear, int currentWagesYear, int targetWagesYear, double weeklyFinancial) {
        return normaliseMonthlyIncome(currentPriceYear, targetPriceYear, currentWagesYear, targetWagesYear, weeklyFinancial * WEEKS_PER_MONTH);
    }
    public static double normaliseMonthlyIncome(int currentPriceYear, int targetPriceYear, int currentWagesYear, int targetWagesYear, double monthlyFinancial) {
        double infAdj = 1.0;
        if (currentPriceYear != targetPriceYear)
            infAdj = getTimeSeriesValue(targetPriceYear, TimeSeriesVariable.Inflation) / getTimeSeriesValue(currentPriceYear, TimeSeriesVariable.Inflation);
        if (currentWagesYear != targetWagesYear)
            infAdj *= getTimeSeriesValue(targetWagesYear, TimeSeriesVariable.WageGrowth) / getTimeSeriesValue(currentWagesYear, TimeSeriesVariable.WageGrowth);
        return FastMath.asinh(monthlyFinancial * infAdj);

    }
    public static void setTrainingFlag(boolean flag) {
        trainingFlag = flag;
    }
    public static String getInputDirectoryInitialPopulations() {
        if (TESTING_FLAG)
            return INPUT_DIRECTORY_INITIAL_POPULATIONS;
        else
            return (trainingFlag) ? INPUT_DIRECTORY_INITIAL_POPULATIONS + "training"  + File.separator  : INPUT_DIRECTORY_INITIAL_POPULATIONS;
    }
    private static void setMapBounds(MapBounds map, String countryString) {

        String rgn = countryString + "C";
        boolean searchBack = true;
        boolean searchForward = true;
        boolean searchAge;
        searchAge = !map.equals(MapBounds.Fertility);
        int ii = 1;
        int maxYear=0, minYear=0, maxAge=0;
        while (searchBack || searchForward || searchAge) {

            if (searchForward) {

                Number val = switch (map) {
                    case UnemploymentMaleGraduates -> (Number) unemploymentRatesMaleGraduatesByAgeYear.getValue(25, MIN_START_YEAR + ii);
                    case UnemploymentMaleNonGraduates -> (Number) unemploymentRatesMaleNonGraduatesByAgeYear.getValue(25, MIN_START_YEAR + ii);
                    case UnemploymentFemaleGraduates -> (Number) unemploymentRatesFemaleGraduatesByAgeYear.getValue(25, MIN_START_YEAR + ii);
                    case UnemploymentFemaleNonGraduates -> (Number) unemploymentRatesFemaleNonGraduatesByAgeYear.getValue(25, MIN_START_YEAR + ii);
                    case Fertility -> (Number) fertilityProjectionsByYear.getValue("Value", MIN_START_YEAR + ii);
                    case Mortality -> (Number) mortalityProbabilityByGenderAgeYear.getValue("Female", 25, MIN_START_YEAR + ii);
                    case EquivalisedIncome -> (Number) equivalisedIncomeByGenderAgeYear.getValue("Female", 25, MIN_START_YEAR + ii);
                    default -> (Number) populationProjections.getValue("Female", rgn, 25, MIN_START_YEAR + ii);
                };
                if (val==null) {
                    maxYear = MIN_START_YEAR + ii - 1;
                    searchForward = false;
                }
            }
            if (searchBack) {

                Number val = switch (map) {
                    case UnemploymentMaleGraduates -> (Number) unemploymentRatesMaleGraduatesByAgeYear.getValue(25, MIN_START_YEAR - ii);
                    case UnemploymentMaleNonGraduates -> (Number) unemploymentRatesMaleNonGraduatesByAgeYear.getValue(25, MIN_START_YEAR - ii);
                    case UnemploymentFemaleGraduates -> (Number) unemploymentRatesFemaleGraduatesByAgeYear.getValue(25, MIN_START_YEAR - ii);
                    case UnemploymentFemaleNonGraduates -> (Number) unemploymentRatesFemaleNonGraduatesByAgeYear.getValue(25, MIN_START_YEAR - ii);
                    case Fertility -> (Number) fertilityProjectionsByYear.getValue("Value", MIN_START_YEAR - ii);
                    case Mortality -> (Number) mortalityProbabilityByGenderAgeYear.getValue("Female", 25, MIN_START_YEAR - ii);
                    case EquivalisedIncome -> (Number) equivalisedIncomeByGenderAgeYear.getValue("Female", 25, MIN_START_YEAR - ii);
                    default -> (Number) populationProjections.getValue("Female", rgn, 25, MIN_START_YEAR - ii);
                };
                if (val==null) {
                    minYear = MIN_START_YEAR - ii + 1;
                    searchBack = false;
                }
            }
            if (searchAge) {

                Number val = switch (map) {
                    case UnemploymentMaleGraduates -> (Number) unemploymentRatesMaleGraduatesByAgeYear.getValue(55+ii, MIN_START_YEAR);
                    case UnemploymentMaleNonGraduates -> (Number) unemploymentRatesMaleNonGraduatesByAgeYear.getValue(55+ii, MIN_START_YEAR);
                    case UnemploymentFemaleGraduates -> (Number) unemploymentRatesFemaleGraduatesByAgeYear.getValue(55+ii, MIN_START_YEAR);
                    case UnemploymentFemaleNonGraduates -> (Number) unemploymentRatesFemaleNonGraduatesByAgeYear.getValue(55+ii, MIN_START_YEAR);
                    case Mortality -> (Number) mortalityProbabilityByGenderAgeYear.getValue("Female", 55+ii, MIN_START_YEAR);
                    case EquivalisedIncome -> (Number) equivalisedIncomeByGenderAgeYear.getValue("Female", 55+ii, MIN_START_YEAR);
                    default -> (Number) populationProjections.getValue("Female", rgn, 55+ii, MIN_START_YEAR);
                };
                if (val==null) {
                    maxAge = 55 + ii - 1;
                    searchAge = false;
                }
            }
            ii++;
        }
        switch (map) {
            case UnemploymentMaleGraduates -> {
                unemploymentRatesMaleGraduatesMaxYear = maxYear;
                unemploymentRatesMaleGraduatesMinYear = minYear;
                unemploymentRatesMaleGraduatesMaxAge = maxAge;
            }
            case UnemploymentMaleNonGraduates -> {
                unemploymentRatesMaleNonGraduatesMaxYear = maxYear;
                unemploymentRatesMaleNonGraduatesMinYear = minYear;
                unemploymentRatesMaleNonGraduatesMaxAge = maxAge;
            }
            case UnemploymentFemaleGraduates -> {
                unemploymentRatesFemaleGraduatesMaxYear = maxYear;
                unemploymentRatesFemaleGraduatesMinYear = minYear;
                unemploymentRatesFemaleGraduatesMaxAge = maxAge;
            }
            case UnemploymentFemaleNonGraduates -> {
                unemploymentRatesFemaleNonGraduatesMaxYear = maxYear;
                unemploymentRatesFemaleNonGraduatesMinYear = minYear;
                unemploymentRatesFemaleNonGraduatesMaxAge = maxAge;
            }
            case Fertility -> {
                fertilityProjectionsMaxYear = maxYear;
                fertilityProjectionsMinYear = minYear;
            }
            case Mortality -> {
                mortalityProbabilityMaxYear = maxYear;
                mortalityProbabilityMinYear = minYear;
                mortalityProbabilityMaxAge = maxAge;
            }
            case EquivalisedIncome -> {
                equivalisedIncomeMaxYear = maxYear;
                equivalisedIncomeMinYear = minYear;
                equivalisedIncomeMaxAge = maxAge;
            }
            default -> {
                populationProjectionsMaxYear = maxYear;
                populationProjectionsMinYear = minYear;
                populationProjectionsMaxAge = maxAge;
            }
        }
    }

    public static int getStatePensionAge(int year, int age) {

        int spa;
        if (year - age + 65 < 2019) {
            spa = 65;
        } else if (year - age + 66 < 2027) {
            spa = 66;
        } else if (year - age + 67 < 2045) {
            spa = 67;
        } else {
            spa = 68;
        }
        return spa;
    }

    public static MultiKeyCoefficientMap getCoeffLabourSupplyUtilityMales() {
        return coeffLabourSupplyUtilityMales;
    }

    public static MultiKeyCoefficientMap getCoeffLabourSupplyUtilityACMales() {
        return coeffLabourSupplyUtilityACMales;
    }

    public static MultiKeyCoefficientMap getCoeffLabourSupplyUtilityACFemales() {
        return coeffLabourSupplyUtilityACFemales;
    }

    public static MultiKeyCoefficientMap getCoeffLabourSupplyUtilityFemales() {
        return coeffLabourSupplyUtilityFemales;
    }

    public static MultiKeyCoefficientMap getCoeffLabourSupplyUtilityCouples() {
        return coeffLabourSupplyUtilityCouples;
    }
    public static MultiKeyCoefficientMap getCoeffLabourSupplyUtilitySingleDep() {
        return coeffLabourSupplyUtilitySingleDep;
    }


    public static double updateProbability(double init, double threshold) {

        if (init<0.0 || init>1.0)
            throw new RuntimeException("call to update probability that is not strictly within range of 0 and 1");
        if (threshold<0.0 || threshold>1.0)
            throw new RuntimeException("call to update probability where threshold is not strictly within range of 0 and 1");

        return (init<threshold) ? init/threshold : (1.0-init)/(1.0-threshold);
    }
    public static double updateProbability(double init) {

        return (init<0.5) ? init/0.5 : (1-init) / 0.5;
    }

    public static double getAlignmentValue(int year, AlignmentVariable variableType) {
        switch (variableType) {
            case PartnershipAlignment -> {
                Double val = partnershipAlignAdjustment.get(year);
                if (!isFinite(val))
                    throw new RuntimeException("value undefined for partnershipAlignAdjustment in year " + year);
                return val;
            }
            case FertilityAlignment -> {
                Double val = fertilityAlignAdjustment.get(year);
                if (!isFinite(val))
                    throw new RuntimeException("value undefined for fertilityAlignAdjustment in year " + year);
                return val;
            }
            default -> {
                throw new RuntimeException("failed to identify alignment value type to get");
            }
        }
    }

    public static void setAlignmentValue(int year, double val, AlignmentVariable variableType) {
        switch (variableType) {
            case PartnershipAlignment -> {
                partnershipAlignAdjustment.put(year, val);
            }
            case FertilityAlignment -> {
                fertilityAlignAdjustment.put(year, val);
            }
            default -> {
                throw new RuntimeException("failed to identify alignment value type in set");
            }
        }
    }

    public static double getFertilityRateByYear(int year) {
        Double val = fertilityRateByYear.get(year);
        if (!isFinite(val))
            throw new RuntimeException("value undefined for getFertilityRateByYear in year " + year);
        return val;
    }

    public static void databaseSetup(Country country, boolean executeWithGui, int startYear) {

        // Remove the H2 database and sidecar files before rebuilding it.  In
        // particular, a stale AUTO_SERVER lock can redirect a new connection
        // to an old H2 server instead of creating the local input.mv.db file.
        String databasePath = getInputDirectory() + "input";
        safeDelete(databasePath + ".mv.db");
        safeDelete(databasePath + ".lock.db");
        safeDelete(databasePath + ".trace.db");

        // Detect if data available; set to testing data if not
        Collection<File> testList = FileUtils.listFiles(new File(Parameters.getInputDirectoryInitialPopulations()), new String[]{"csv"}, false);
        if (testList.isEmpty())
            Parameters.setTrainingFlag(true);

        // populate new database for starting data
        try {
            DataParser.databaseFromCSV(country, executeWithGui); // Initial database tables
        } catch (IllegalArgumentException e) {
            throw new RuntimeException("Error populating initial database from CSV files: " + e.getMessage());
        }

        // populate new database for tax donors
        String taxDonorInputFilename = "tax_donor_population_" + country;
        Parameters.setTaxDonorInputFileName(taxDonorInputFilename);
        Parameters.loadTimeSeriesFactorForTaxDonor(country);
        TaxDonorDataParser.constructAggregateTaxDonorPopulationCSVfile(country, executeWithGui);
        TaxDonorDataParser.databaseFromCSV(country, startYear, executeWithGui); // Donor database tables from csv data
        TaxDonorDataParser.populateDonorTaxUnitTables(country, executeWithGui); // Populate tax unit donor tables from person data
    }

    private static void safeDelete(String filePath) {
        File file = new File(filePath);
        try {
            Files.deleteIfExists(file.toPath());
        } catch (IOException e) {
            e.printStackTrace();
        } catch (Throwable e) {
            e.printStackTrace();
            throw e;
        }
    }

    public static void loadEQ5DParameters(String countryString) {

        File regressionFile = new File(REGRESSION_DIRECTORY + "reg_eq5d.xlsx");
        if (!regressionFile.isFile()) {
            // Keep small/custom input fixtures that pre-date the subdirectory layout working.
            regressionFile = new File(INPUT_DIRECTORY + "reg_eq5d.xlsx");
        }
        coeffCovarianceEQ5D = ExcelAssistant.loadCoefficientMap(regressionFile.getPath(), countryString + "_EQ5D_" + eq5dConversionParameters, 1);
        regHealthEQ5D = new LinearRegression(coeffCovarianceEQ5D);
    }
    private static void updateInputSubdirectories() {
        INPUT_DIRECTORY_INITIAL_POPULATIONS = INPUT_DIRECTORY + "InitialPopulations" + File.separator;
        ALIGNMENT_DIRECTORY = INPUT_DIRECTORY + "alignment_files" + File.separator;
        UKMOD_DIRECTORY = INPUT_DIRECTORY + "UKMOD" + File.separator;
        UKMOD_OUTPUT_DIRECTORY = UKMOD_DIRECTORY + "UKMODoutput" + File.separator;
        PROJECTIONS_DIRECTORY = INPUT_DIRECTORY + "projections" + File.separator;
        REGRESSION_DIRECTORY = INPUT_DIRECTORY + "regression_files" + File.separator;
        SCENARIO_DIRECTORY = INPUT_DIRECTORY + "scenario" + File.separator;
        MODEL_PARAMETERS_DIRECTORY = INPUT_DIRECTORY + "model_parameters" + File.separator;
        UKMOD_TRAINING_DIRECTORY = UKMOD_OUTPUT_DIRECTORY + "training" + File.separator;
        fertilityF1Rates = null;
    }

    public static void setWorkingDirectory(String workingDirectory) {
        WORKING_DIRECTORY = workingDirectory;
        INPUT_DIRECTORY = WORKING_DIRECTORY + File.separator + "input" + File.separator;
        updateInputSubdirectories();
    }

    public static void setInputDirectory(String inputDirectory) {
        File inputpath = new File(inputDirectory);
        if (inputpath.isAbsolute()){
            INPUT_DIRECTORY = inputDirectory + File.separator;
        } else {
            INPUT_DIRECTORY = WORKING_DIRECTORY + File.separator + inputDirectory + File.separator;
        }
        updateInputSubdirectories();
    }
    public static void setInputDirectoryInitialPopulations(String inputDirectoryInitialPopulations) {
        File inputpath = new File(inputDirectoryInitialPopulations);
        if (inputpath.isAbsolute()){
            INPUT_DIRECTORY_INITIAL_POPULATIONS = inputDirectoryInitialPopulations + File.separator;
        } else {
            INPUT_DIRECTORY_INITIAL_POPULATIONS = WORKING_DIRECTORY + File.separator + inputDirectoryInitialPopulations + File.separator;
        }
    }

    public static void setUKMODOutputDirectory(String ukmodOutputDirectory) {
        File inputPath = new File(ukmodOutputDirectory);
        if (inputPath.isAbsolute()){
            UKMOD_OUTPUT_DIRECTORY = ukmodOutputDirectory + File.separator;
        } else {
            UKMOD_OUTPUT_DIRECTORY = WORKING_DIRECTORY + File.separator + ukmodOutputDirectory + File.separator;
        }
        UKMOD_TRAINING_DIRECTORY = UKMOD_OUTPUT_DIRECTORY + "training" + File.separator;
    }

    public static void validateRegressors(MultiKeyCoefficientMap map, String excelFileName, String sheetName) {
        if (map == null) return;

        // Get the values read from the REGRESSOR column by ExcelAssistant (excludes 'Constant')
        var regressorNames = map.keySet();

        // Check across all
        for (var mk : regressorNames) {
            String keyName = mk.getKey(0).toString();

            // Test if a Person Enum
            try {
                Person.Variables.valueOf(keyName);
            } catch (IllegalArgumentException e) {
                try {
                    BenefitUnit.Variables.valueOf(keyName);
                } catch (IllegalArgumentException e2) {

                    // This fires if the string isn't in the Enum
                    throw new RuntimeException("Validation failed for " + excelFileName + " in " + sheetName +
                            ": Regressor '" + keyName + "' not found in Person.Variables. " +
                            "Check for typos in Excel or missing Enums in Person.java.");
                }
            }
        }
    }

    public static MultiKeyCoefficientMap safeReadExcel(String excelFileName, String sheetName, int keyColumns) {

        MultiKeyCoefficientMap map = ExcelAssistant.loadCoefficientMap(excelFileName, sheetName, keyColumns);
        map = translateLegacyRealIncomeNames(map, excelFileName, sheetName);

        validateRegressors(map, excelFileName,  sheetName);

        return map;

    }

    public static MultiKeyCoefficientMap safeReadExcel(String excelFileName, String sheetName, int keyColumns, int valueColumns) {

        MultiKeyCoefficientMap map = ExcelAssistant.loadCoefficientMap(excelFileName, sheetName, keyColumns, valueColumns);
        map = translateLegacyRealIncomeNames(map, excelFileName, sheetName);

        validateRegressors(map, excelFileName, sheetName);

        return map;

    }

    /** Workbooks that may still use the old names of the income-change regressors (see translateLegacyRealIncomeNames). */
    static final Set<String> LEGACY_REAL_INCOME_WORKBOOKS =
            Set.of("reg_financial_distress.xlsx", "reg_health_mental.xlsx", "reg_health_wellbeing.xlsx");

    /**
     * Reads the old notation of the income-change regressors in workbooks estimated before variable_update.do
     * renamed them. Old: RealIncomeChange = 1 if real equivalised income fell (exp_incchange == 1) and
     * RealIncomeDecrease_D = D.log_income. New: RealIncomeChange = D.log_income and RealIncomeDecreaseFlag =
     * 1 if income fell. A sheet in the old notation is recognised by RealIncomeDecrease_D; its rows and
     * covariance columns are renamed to the new names, keeping every value. Sheets in the new notation, and
     * other workbooks, are returned unchanged, so re-estimated workbooks need no code change.
     */
    static MultiKeyCoefficientMap translateLegacyRealIncomeNames(MultiKeyCoefficientMap map, String excelFileName, String sheetName) {
        if (map == null || !LEGACY_REAL_INCOME_WORKBOOKS.contains(new File(excelFileName).getName())) return map;
        if (map.getValue("RealIncomeDecrease_D") == null) return map;
        if (map.getValue("RealIncomeDecreaseFlag") != null)
            throw new IllegalArgumentException("Sheet " + sheetName + " in " + excelFileName
                    + " mixes the old (RealIncomeDecrease_D) and new (RealIncomeDecreaseFlag) income-change notation");

        Map<String, String> rename = Map.of(
                "RealIncomeChange", "RealIncomeDecreaseFlag",
                "RealIncomeDecrease_D", "RealIncomeChange");
        String[] valueNames = Arrays.stream(map.getValuesNames())
                .map(name -> rename.getOrDefault(name, name)).toArray(String[]::new);
        MultiKeyCoefficientMap translated = new MultiKeyCoefficientMap(map.getKeysNames(), valueNames);
        for (var entry : map.entrySet()) {
            String key = entry.getKey().getKey(0).toString();
            translated.putValue(rename.getOrDefault(key, key), entry.getValue());
        }
        return translated;
    }

    /**
     * Load a regression map while tolerating stale duplicate columns/rows in
     * workbooks updated in place by Stata. Ordered-logit exports label cut points
     * as "Constant"; those are renamed on both axes to the Cut1...CutN names
     * consumed by OrderedRegression.
     */
    private static MultiKeyCoefficientMap loadRegressionCoefficientMap(String excelFileName, String sheetName) {
        try (InputStream input = Files.newInputStream(new File(excelFileName).toPath());
             Workbook workbook = WorkbookFactory.create(input)) {
            Sheet worksheet = workbook.getSheet(sheetName);
            if (worksheet == null || worksheet.getRow(0) == null) {
                throw new IllegalArgumentException("Missing regression worksheet " + sheetName
                        + " in " + excelFileName);
            }

            Row header = worksheet.getRow(0);
            int columnCount = header.getLastCellNum();
            if (columnCount < 2) {
                throw new IllegalArgumentException("Regression worksheet " + sheetName
                        + " has no coefficient columns in " + excelFileName);
            }

            DataFormatter formatter = new DataFormatter();
            String[] keys = {formatter.formatCellValue(header.getCell(0))};
            boolean orderedLogit = "HM1_C".equals(sheetName) || "S3c".equals(sheetName) || "S3d".equals(sheetName);
            List<String> valueNameList = new ArrayList<>();
            List<Integer> valueColumns = new ArrayList<>();
            Set<String> seenValueNames = new HashSet<>();
            int cutPoint = 0;
            for (int column = 1; column < columnCount; column++) {
                String valueName = normaliseRegressionName(formatter.formatCellValue(header.getCell(column)), excelFileName, sheetName);
                if (orderedLogit && "Constant".equals(valueName)) {
                    valueName = "Cut" + (++cutPoint);
                }
                if (seenValueNames.add(valueName)) {
                    valueNameList.add(valueName);
                    valueColumns.add(column);
                }
            }
            if (orderedLogit && cutPoint == 0) {
                throw new IllegalArgumentException("No ordered-logit cut points found in "
                        + excelFileName + " (" + sheetName + ")");
            }

            String[] valueNames = valueNameList.toArray(String[]::new);
            MultiKeyCoefficientMap map = new MultiKeyCoefficientMap(keys, valueNames);
            Set<String> seenKeys = new HashSet<>();
            int cutRow = 0;
            for (int rowNumber = 1; rowNumber <= worksheet.getLastRowNum(); rowNumber++) {
                Row row = worksheet.getRow(rowNumber);
                if (row == null) {
                    continue;
                }
                Object key = coefficientCellValue(row.getCell(0, Row.MissingCellPolicy.CREATE_NULL_AS_BLANK));
                String keyName = normaliseRegressionName(key == null ? "" : key.toString(), excelFileName, sheetName);
                if (orderedLogit && "Constant".equals(keyName)) {
                    keyName = "Cut" + (++cutRow);
                }
                key = keyName;
                if (!orderedLogit && !seenKeys.add(keyName)) {
                    continue;
                }
                Object[] valueVector = new Object[valueColumns.size()];
                for (int i = 0; i < valueColumns.size(); i++) {
                    valueVector[i] = coefficientCellValue(
                            row.getCell(valueColumns.get(i), Row.MissingCellPolicy.CREATE_NULL_AS_BLANK));
                }
                map.putValue(key, valueVector);
            }
            validateRegressors(map, excelFileName, sheetName);
            return map;
        } catch (IOException e) {
            throw new RuntimeException("Unable to load regression worksheet " + sheetName
                    + " from " + excelFileName, e);
        }
    }

    private static Object coefficientCellValue(Cell cell) {
        if (cell == null) {
            return null;
        }
        CellType cellType = cell.getCellType();
        return switch (cellType) {
            case NUMERIC -> cell.getNumericCellValue();
            case BOOLEAN -> cell.getBooleanCellValue();
            case STRING -> cell.getStringCellValue();
            case FORMULA -> cell.getCachedFormulaResultType() == CellType.NUMERIC
                    ? cell.getNumericCellValue() : cell.getStringCellValue();
            case BLANK, ERROR, _NONE -> null;
        };
    }

    private static String normaliseRegressionName(String name, String excelFileName, String sheetName) {
        if (name != null && excelFileName.endsWith("reg_labourSupplyUtility.xlsx")) {
            return switch (name) {
                case "FixedCost_Pensioner" -> "FixedCost_RetirementAge";
                case "FixedCost_Pensioner_Male" -> "FixedCost_RetirementAge_Male";
                case "FixedCost_Pensioner_Female" -> "FixedCost_RetirementAge_Female";
                case "Hrs36Plus_Male" -> "Hrs_36plus_Male";
                case "Hrs36Plus_Female" -> "Hrs_36plus_Female";
                case "HrsBelow36_Disabled" -> "Hrs_below36_Disabled";
                case "HrsBelow36_Disabled_Male" -> "Hrs_below36_Disabled_Male";
                case "HrsBelow36_Disabled_Female" -> "Hrs_below36_Disabled_Female";
                case "HrsBelow36_Pensioner" -> "Hrs_below36_RetirementAge";
                case "HrsBelow36_Pensioner_Male" -> "Hrs_below36_RetirementAge_Male";
                case "HrsBelow36_Pensioner_Female" -> "Hrs_below36_RetirementAge_Female";
                default -> name;
            };
        }
        return name;
    }

    public static String getInputDirectory() {
        return INPUT_DIRECTORY;
    }

    public static File getAgeHealthCostProfileFile() {
        return getAgeHealthCostProfileFile(AGE_HEALTH_COST_PROFILE_FILENAME);
    }

    public static File getAgeHealthCostProfileFile(String filename) {
        return new File(MODEL_PARAMETERS_DIRECTORY, filename);
    }

    public static boolean isFinite(Double dd) {
        if (dd==null)
            return false;
        return !dd.isInfinite() && !dd.isNaN();
    }

    private static MultiKeyCoefficientMap bootstrapWithTrace(String mapName, MultiKeyCoefficientMap map) {
        try {
            appendBootstrapTrace("START " + mapName);
            return RegressionUtils.bootstrap(map);
        } catch (RuntimeException e) {
            appendBootstrapTrace("FAIL  " + mapName + " :: " + e.getMessage());
            System.err.println("Bootstrap failed for map: " + mapName);
            throw new RuntimeException("Bootstrap failed for map: " + mapName + ". Cause: " + e.getMessage());
        }
    }

    private static File bootstrapTraceFile() {
        return new File(System.getProperty("java.io.tmpdir"), "simpaths_bootstrap_trace.log");
    }

    private static void resetBootstrapTrace() {
        try {
            FileUtils.writeStringToFile(bootstrapTraceFile(), "", StandardCharsets.UTF_8, false);
        } catch (IOException ignored) {
            // tracing is best-effort only
        }
    }

    private static void appendBootstrapTrace(String line) {
        try {
            FileUtils.writeStringToFile(bootstrapTraceFile(), line + System.lineSeparator(), StandardCharsets.UTF_8, true);
        } catch (IOException ignored) {
            // tracing is best-effort only
        }
    }

    private static void validateCoefficientMapsForBootstrap(Object[][] namedMaps) {
        if (namedMaps == null) {
            return;
        }
        for (Object[] entry : namedMaps) {
            if (entry == null || entry.length != 2) {
                continue;
            }
            validateCoefficientMapForBootstrap((String) entry[0], (MultiKeyCoefficientMap) entry[1]);
        }
    }

    private static void validateCoefficientMapForBootstrap(String name, MultiKeyCoefficientMap map) {
        if (map == null) {
            System.out.println("Bootstrap validation: map is null: " + name);
            return;
        }
        String[] keyNames = map.getKeysNames();
        if (keyNames == null || keyNames.length == 0
                || !RegressionColumnNames.REGRESSOR.toString().equals(keyNames[0])) {
            System.out.println("Bootstrap validation: unexpected key names for " + name + ": " + Arrays.toString(keyNames));
        }
        String[] valueNames = map.getValuesNames();
        if (valueNames == null || valueNames.length == 0) {
            System.out.println("Bootstrap validation: missing value names for " + name);
            return;
        }
        for (int i = 0; i < valueNames.length; i++) {
            String valueName = valueNames[i];
            if (valueName == null || valueName.trim().isEmpty()) {
                System.out.println("Bootstrap validation: blank value name for " + name + " at index " + i
                        + " valueNames=" + Arrays.toString(valueNames));
            }
        }
        int coeffIndex = -1;
        Map<String, Integer> covariateIndex = new HashMap<>();
        for (int i = 0; i < valueNames.length; i++) {
            String valueName = valueNames[i];
            if (RegressionColumnNames.COEFFICIENT.toString().equals(valueName)) {
                coeffIndex = i;
            } else {
                covariateIndex.put(valueName, i);
            }
        }
        if (coeffIndex == -1) {
            System.out.println("Bootstrap validation: missing COEFFICIENT column for " + name);
        }
        int issueCount = 0;
        for (var mapEntry : map.entrySet()) {
            var key = mapEntry.getKey();
            var rowObj = mapEntry.getValue();
            Object[] rowValues;
            if (rowObj instanceof Object[]) {
                rowValues = (Object[]) rowObj;
            } else if (rowObj != null) {
                rowValues = new Object[]{rowObj};
            } else {
                rowValues = null;
            }
            String regressor = String.valueOf(key.getKey(0));
            if (rowValues == null) {
                System.out.println("Bootstrap validation: null row for " + name + " regressor=" + regressor);
                issueCount++;
                if (issueCount >= 20) {
                    break;
                }
                continue;
            }
            if (coeffIndex >= 0) {
                if (coeffIndex >= rowValues.length || rowValues[coeffIndex] == null) {
                    System.out.println("Bootstrap validation: missing coefficient for " + name + " regressor=" + regressor);
                    issueCount++;
                }
            }
            for (Map.Entry<String, Integer> entry : covariateIndex.entrySet()) {
                Integer idx = entry.getValue();
                if (idx == null || idx >= rowValues.length || rowValues[idx] == null) {
                    System.out.println("Bootstrap validation: missing covariance for " + name
                            + " regressor=" + regressor + " covariate=" + entry.getKey());
                    issueCount++;
                    if (issueCount >= 20) {
                        break;
                    }
                }
            }
            if (issueCount >= 20) {
                System.out.println("Bootstrap validation: stopping after 20 issues for " + name);
                break;
            }
        }
    }
}
