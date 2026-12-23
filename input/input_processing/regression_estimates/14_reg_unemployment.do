********************************************************************************
* PROJECT:  		SimPaths UK
* SECTION:			Unemployment   
* OBJECT: 			Probit Regresion Models 
* AUTHORS:			Daria Popova
* LAST UPDATE:		18 Dec 2026 (DP)
* COUNTRY: 			UK  
*
* NOTES: 			
* 
********************************************************************************
clear all
set more off
set mem 200m
set type double
//set maxvar 120000
set maxvar 30000


/********************************* SET LOG FILE *******************************/

cap log close 
log using "${dir_log}/reg_unemployment.log", replace


/********************************* SET EXCEL FILE *****************************/

putexcel set "$dir_results/reg_unemployment", sheet("Info") modify //replace
putexcel A1 = "Description:", bold
putexcel B1 = "Model parameters governing projection of unemployment"
putexcel A2 = "Authors:	"
putexcel B2 = "Daria Popova" 
putexcel A3 = "Last edit: 18 Dec 2026 (DP)"

putexcel A5 = "Process:", bold
putexcel B5 = "Description:", bold

putexcel A6 = "J1"
putexcel B6 = "Prob of being unemployed"

putexcel A10 = "Notes:", bold
putexcel B10 = "Estimation sample: UK_pooled_ipop2.dta with grossing up weight dwt" 
putexcel B11 = "Conditions for processes are defined as globals in 00_master_conditions.do"

putexcel set "$dir_results/reg_unemployment", sheet("Gof") modify
putexcel A1 = "Goodness of fit", bold		



/********************************* PREPARE DATA *******************************/
*==============================================================================
* Prepare data on unemployment rates
*==============================================================================
import excel "$dir_external_data/time_series_factor.xlsx", ///
	sheet("UK_unemployment_rate") firstrow clear

rename Year stm
rename Value unemployment_rate

destring stm, replace
replace stm = stm - 2000

sum unemployment_rate if stm == 15
gen base = r(mean)
replace unemployment_rate = unemployment_rate / base
drop base

save "$dir_external_data/unemployment_rates", replace

*==============================================================================
* Prepare data on growth in UK real GDP per head
* Source: reg_lifetime_incomes.xlsx, sheet gdp_pc
*==============================================================================
import excel "$dir_external_data/reg_lifetime_incomes.xlsx", sheet("gdp_pc") cellrange(A2:B192) clear
rename A stm
rename B gdp_pc
replace stm = stm - 2000
tsset stm

* Growth in year t
gen realGDPGrowth = 100 * (ln(gdp_pc) - ln(L1.gdp_pc))
label variable realGDPGrowth "Real GDP per head growth (%)"

* Growth lagged one year, used in the regressions
gen realGDPGrowthL1 = L1.realGDPGrowth
label variable realGDPGrowthL1 "Real GDP per head growth, lagged one year (%)"


* Eyeball check: GDP per head, growth and lagged growth by year
format realGDPGrowth realGDPGrowthL1 %6.2f
list stm gdp_pc realGDPGrowth realGDPGrowthL1 if inrange(stm, 8, 25), ///
	noobs separator(0)

twoway (connected realGDPGrowth stm) (connected realGDPGrowthL1 stm) ///
	if inrange(stm, 8, 25), yline(0) ///
	xtitle("Year (20xx)") ytitle("Growth (%)") ///
	legend(order(1 "Growth" 2 "Growth, lagged one year")) ///
	name(gdp_growth, replace)


keep stm realGDPGrowth realGDPGrowthL1
save "$dir_external_data/gdp_growth", replace

*==============================================================================
* Load data 
use "${estimation_sample2}", clear //use sample after wage prediction 
*==============================================================================
* Merge in unemployment rate 
merge m:1 stm using "$dir_external_data/unemployment_rates", keep(1 3) nogen ///
	keepusing(unemployment_rate)
gen unemploymentRate = unemployment_rate

*==============================================================================
* Merge in real GDP per head growth
merge m:1 stm using "$dir_external_data/gdp_growth", keep(1 3) nogen

*==============================================================================

* Set data 
xtset idperson swv
sort idperson swv 

* rename pedicted wage 
capture confirm variable labWageHrly
if _rc == 0 {
    gen labWageHrlyL1 = l.labWageHrly
	gen Hourly_wage = labWageHrly
}


*==============================================================================
* Merge in individual PTRs  
count
sort idperson swv  
merge 1:1 idperson swv using "$dir_external_data/work_incentives_UKHLS", keep(1 3) nogen keepusing (ptrpc)
gen indPTRs = ptrpc
replace indPTRs =. if dag<$age_seek_employment

count if indPTRs>0 & dag<$age_seek_employment
count if indPTRs>0 & dag>=$age_seek_employment
count if indPTRs==. & dag>=$age_seek_employment

/*
*==============================================================================
* Imputation of missing individual PTRs, by year
* Two regression specifications depending on predicted wage availability
*==============================================================================

* Preserve original PTRs and reset any previous imputations
capture confirm variable indPTRs_orig
if _rc {
    gen double indPTRs_orig = indPTRs
}

replace indPTRs = indPTRs_orig

* Predictors: predicted wage available
local xvars_wage ///
    demMaleFlag demAge demAgeSq ///
    eduHighestC4Medium eduHighestC4Low ///
    labStatusC5Retired ///
    healthPhysicalPcs healthMentalMcs healthDsblLongtermFlag ///
    demCompHhC82 demCompHhC83 demCompHhC84 demCompHhC85 demCompHhC86 demCompHhC87 demCompHhC88 ///
    demNChild demNChild0to2 ///
    labWageHrly $regions $ethnicity

* Predictors: predicted wage missing
local xvars_nowage ///
    demMaleFlag demAge demAgeSq ///
    eduHighestC4Medium eduHighestC4Low ///
    labStatusC5Retired ///
    healthPhysicalPcs healthMentalMcs healthDsblLongtermFlag ///
    demCompHhC82 demCompHhC83 demCompHhC84 demCompHhC85 demCompHhC86 demCompHhC87 demCompHhC88 ///
    demNChild demNChild0to2 ///
    $regions $ethnicity

* Check person-year identifier
isid idperson stm

* Identify years
levelsof stm if dag >= $age_seek_employment & ///
    missing(indPTRs_orig), local(years)

* Estimate and impute separately by year ==> use years because policies may vary by year rather than wave 
foreach y of local years {

    display "Imputing PTRs for year `y'"

    *----------------------------------------------------------------------
    * Step 1: Individuals with predicted wage available
    *----------------------------------------------------------------------

    quietly count if stm == `y' & ///
        dag >= $age_seek_employment & ///
        missing(indPTRs_orig) & !missing(labWageHrly)

    local nmissing_wage = r(N)

    if `nmissing_wage' > 0 {

        capture quietly regress indPTRs_orig `xvars_wage' ///
            if stm == `y' & dag >= $age_seek_employment & ///
            !missing(indPTRs_orig) & !missing(labWageHrly)

        if !_rc {

            local ndonors = e(N)

            predict double ptr_hat if stm == `y' & ///
                dag >= $age_seek_employment & ///
                missing(indPTRs_orig) & !missing(labWageHrly), xb

            quietly count if stm == `y' & ///
                missing(indPTRs_orig) & !missing(labWageHrly) & ///
                !missing(ptr_hat)

            local nfilled_wage = r(N)

            replace indPTRs = ptr_hat if stm == `y' & ///
                missing(indPTRs_orig) & !missing(labWageHrly) & ///
                !missing(ptr_hat)

            display "  Predicted wage available:"
            display "    Donors: `ndonors'"
            display "    Imputed: `nfilled_wage'"

            drop ptr_hat
        }
        else {
            display "  Regression with predicted wage could not be estimated."
        }
    }

    *----------------------------------------------------------------------
    * Step 2: Individuals without predicted wage
    *----------------------------------------------------------------------

    quietly count if stm == `y' & ///
        dag >= $age_seek_employment & ///
        missing(indPTRs_orig) & missing(labWageHrly)

    local nmissing_nowage = r(N)

    if `nmissing_nowage' > 0 {

        capture quietly regress indPTRs_orig `xvars_nowage' ///
            if stm == `y' & dag >= $age_seek_employment & ///
            !missing(indPTRs_orig) & missing(labWageHrly)

        if !_rc {

            local ndonors = e(N)

            predict double ptr_hat if stm == `y' & ///
                dag >= $age_seek_employment & ///
                missing(indPTRs_orig) & missing(labWageHrly), xb

            quietly count if stm == `y' & ///
                missing(indPTRs_orig) & missing(labWageHrly) & ///
                !missing(ptr_hat)

            local nfilled_nowage = r(N)

            replace indPTRs = ptr_hat if stm == `y' & ///
                missing(indPTRs_orig) & missing(labWageHrly) & ///
                !missing(ptr_hat)

            display "  Predicted wage missing:"
            display "    Donors: `ndonors'"
            display "    Imputed: `nfilled_nowage'"

            drop ptr_hat
        }
        else {
            display "  Regression without predicted wage could not be estimated."
        }
    }
}
*/
/*
*==============================================================================
* Imputation of missing individual PTRs using PMM, by year
* Step 1: Predicted wage available
* Step 2: Predicted wage missing (if no previous obs)
*==============================================================================

* Preserve original PTRs and reset previous imputations
capture confirm variable indPTRs_orig
if _rc {
    gen double indPTRs_orig = indPTRs
}

replace indPTRs = indPTRs_orig

* Predictors: predicted wage available
local xvars_wage ///
    demMaleFlag demAge demAgeSq ///
    eduHighestC4Medium eduHighestC4Low ///
    labStatusC5Retired ///
    healthPhysicalPcs healthMentalMcs healthDsblLongtermFlag ///
    demCompHhC82 demCompHhC83 demCompHhC84 ///
    demCompHhC85 demCompHhC86 demCompHhC87 demCompHhC88 ///
    demNChild demNChild0to2 ///
    labWageHrly $regions $ethnicity

* Predictors: predicted wage missing
local xvars_nowage ///
    demMaleFlag demAge demAgeSq ///
    eduHighestC4Medium eduHighestC4Low ///
    labStatusC5Retired ///
    healthPhysicalPcs healthMentalMcs healthDsblLongtermFlag ///
    demCompHhC82 demCompHhC83 demCompHhC84 ///
    demCompHhC85 demCompHhC86 demCompHhC87 demCompHhC88 ///
    demNChild demNChild0to2 ///
    $regions $ethnicity

* Check person-year identifier
isid idperson stm

* Save original dataset
tempfile original results
save `original', replace

* Identify years
levelsof stm if dag >= $age_seek_employment, local(years)

local first = 1

foreach y of local years {

    display "Imputing PTRs for year `y'"

    *----------------------------------------------------------------------
    * STEP 1: Predicted wage available
    *----------------------------------------------------------------------

    use `original', clear

    keep if stm == `y' & dag >= $age_seek_employment ///
        & !missing(labWageHrly)

    * Retain observations with complete predictors
    egen nmiss_x = rowmiss(`xvars_wage')
    keep if nmiss_x == 0
    drop nmiss_x

    quietly count if missing(indPTRs)
    local nmissing = r(N)

    quietly count if !missing(indPTRs)
    local ndonors = r(N)

    if `nmissing' > 0 & `ndonors' >= 5 {

        mi set mlong
        mi stset, clear
        mi register imputed indPTRs

        local seed = 12345 + `y'

        mi impute pmm indPTRs `xvars_wage', ///
            add(1) knn(5) rseed(`seed')

        mi extract 1, clear

        * Keep only originally missing PTRs
        keep if missing(indPTRs_orig)
        keep idperson stm indPTRs

        if `first' {
            save `results', replace
            local first = 0
        }
        else {
            append using `results'
            save `results', replace
        }
    }

    *----------------------------------------------------------------------
    * STEP 2: Predicted wage missing
    *----------------------------------------------------------------------

    use `original', clear

    keep if stm == `y' & dag >= $age_seek_employment ///
        & missing(labWageHrly)

    * Retain observations with complete remaining predictors
    egen nmiss_x = rowmiss(`xvars_nowage')
    keep if nmiss_x == 0
    drop nmiss_x

    quietly count if missing(indPTRs)
    local nmissing = r(N)

    quietly count if !missing(indPTRs)
    local ndonors = r(N)

    if `nmissing' > 0 & `ndonors' >= 5 {

        mi set mlong
        mi stset, clear
        mi register imputed indPTRs

        local seed = 13345 + `y'

        mi impute pmm indPTRs `xvars_nowage', ///
            add(1) knn(5) rseed(`seed')

        mi extract 1, clear

        * Keep only originally missing PTRs
        keep if missing(indPTRs_orig)
        keep idperson stm indPTRs

        if `first' {
            save `results', replace
            local first = 0
        }
        else {
            append using `results'
            save `results', replace
        }
    }
}

*==============================================================================
* Merge imputed PTRs into original dataset
*==============================================================================

use `original', clear

merge 1:1 idperson stm using `results', ///
    update replace nogen

*==============================================================================
* Check results


* Overall imputation
count if missing(indPTRs_orig) & !missing(indPTRs) & dag >= $age_seek_employment
count if missing(indPTRs) & dag >= $age_seek_employment

* J1 sample
count if missing(indPTRs_orig) & !missing(indPTRs) & ${j1_if_condition}
count if missing(indPTRs) & ${j1_if_condition}

* Compare original and completed PTR distributions
summarize indPTRs_orig indPTRs, detail

* Distribution of imputed PTRs only
summarize indPTRs if missing(indPTRs_orig), detail

* Number and share of zero imputations
count if missing(indPTRs_orig) & indPTRs == 0

count if missing(indPTRs_orig) & !missing(indPTRs)

* Zero imputations by year
tab stm if missing(indPTRs_orig) & indPTRs == 0
tab stm if indPTRs_orig== 0
*==============================================================================
*/

*==============================================================================
* Predict individual PTRs for everyone, by year
* Separate specifications depending on predicted wage availability
*==============================================================================

* Preserve original PTRs
gen double indPTRs_orig = indPTRs

* Initialise predicted PTRs
gen double indPTRs_pred = .

* Predictors: predicted wage available
local xvars_wage ///
    demMaleFlag demAge demAgeSq ///
    eduHighestC4Medium eduHighestC4Low ///
    labStatusC5Retired ///
    healthPhysicalPcs healthMentalMcs healthDsblLongtermFlag ///
    demCompHhC82 demCompHhC83 demCompHhC84 ///
    demCompHhC85 demCompHhC86 demCompHhC87 demCompHhC88 ///
    demNChild demNChild0to2 ///
    labWageHrly $regions $ethnicity

* Predictors: predicted wage missing
local xvars_nowage ///
    demMaleFlag demAge demAgeSq ///
    eduHighestC4Medium eduHighestC4Low ///
    labStatusC5Retired ///
    healthPhysicalPcs healthMentalMcs healthDsblLongtermFlag ///
    demCompHhC82 demCompHhC83 demCompHhC84 ///
    demCompHhC85 demCompHhC86 demCompHhC87 demCompHhC88 ///
    demNChild demNChild0to2 ///
    $regions $ethnicity

	* Identify years
levelsof stm if dag >= $age_seek_employment, local(years)

foreach y of local years {

    display "Predicting PTRs for year `y'"

    *----------------------------------------------------------------------
    * STEP 1: Predicted wage available
    *----------------------------------------------------------------------

    egen nmiss_x = rowmiss(`xvars_wage')

    quietly regress indPTRs_orig `xvars_wage' ///
        if stm == `y' & dag >= $age_seek_employment & ///
        !missing(indPTRs_orig) & nmiss_x == 0

    if e(N) > 0 {

        predict double ptr_hat if stm == `y' & ///
            dag >= $age_seek_employment & ///
            !missing(labWageHrly) & nmiss_x == 0, xb

        replace indPTRs_pred = ptr_hat if !missing(ptr_hat)

        drop ptr_hat
    }

    drop nmiss_x

    *----------------------------------------------------------------------
    * STEP 2: Predicted wage missing
    *----------------------------------------------------------------------

    egen nmiss_x = rowmiss(`xvars_nowage')

    quietly regress indPTRs_orig `xvars_nowage' ///
        if stm == `y' & dag >= $age_seek_employment & ///
        !missing(indPTRs_orig) & missing(labWageHrly) & nmiss_x == 0

    if e(N) > 0 {

        predict double ptr_hat if stm == `y' & ///
            dag >= $age_seek_employment & ///
            missing(labWageHrly) & nmiss_x == 0, xb

        replace indPTRs_pred = ptr_hat if !missing(ptr_hat)

        drop ptr_hat
    }

    drop nmiss_x
}

* Replace observed and missing PTRs with predicted PTRs
gen indPTRsObserved = indPTRs_orig if dag >= $age_seek_employment
replace indPTRsObserved = indPTRs_pred if missing(indPTRsObserved) & dag >= $age_seek_employment

gen indPTRsPredicted = indPTRs_pred if dag >= $age_seek_employment


*==============================================================================
* Check results
*==============================================================================
count if missing(indPTRs_orig) & dag >= $age_seek_employment
count if missing(indPTRsObserved) & dag >= $age_seek_employment
count if missing(indPTRsPredicted) & dag >= $age_seek_employment
summarize indPTRs_orig indPTRsObserved indPTRsPredicted if dag >= $age_seek_employment, detail

/******************************************************************************/

* Set data
xtset idperson swv
sort idperson swv

gen labPTRsObservedL1 = L1.indPTRsObserved
gen labPTRsPredictedL1 = L1.indPTRsPredicted


cap drop in_sample 
/********************************** ESTIMATION ********************************/

* Run Stata programs to produce Excel file 
do "${dir_do}/programs.do" 


/****************** J1: PROBABILITY OF UNEMPLOYMENT, NO PTRs ********************/
// Baseline used in SimPaths: PTRs cannot yet be produced in the simulation.
// Same specification as J1_PTRs without labPTRsPredictedL1.
display "${j1_if_condition}"
probit unemp01 ///
	   realGDPGrowthL1 ///
	   demMaleFlag ///
	   demAge demAgeSq demAge_demMaleFlag ///
       eduHighestC4Medium eduHighestC4Low ///
	   labStatusC5StudentL1 labStatusC5InactiveL1 labStatusC5UnemployedL1 labStatusC5RetiredL1 ///
	   healthPhysicalPcsL1 healthMentalMcsL1 healthDsblLongtermFlagL1 ///
       demPartnerStatusPartneredL1 ///
	   demNChildL1 demNChildL1_demMaleFlag ///
	   demNChild0to2L1 demNChild0to2L1_demMaleFlag ///
	   $regions  demYear2020 demYear2021 $ethnicity ///
	if ${j1_if_condition} [pw=${weight}], vce(robust)

process_regression, domain("unemployment") process("J1") sheet("J1") ///
	title("Process J1: Prob. of unemployment (no PTRs)") ///
	gofrow(3) goflabel("J1 - Unemployment, no PTRs") ///
	ifcond("${j1_if_condition}") probit

	
/*
/****************** J1_PTRs: PROBABILITY OF UNEMPLOYMENT, PREDICTED PTRs ********************/
//with predicted PTRs for everyone (backup: PTRs cannot yet be produced in SimPaths)
display "${j1_if_condition}"
//labWageHrlyL1 eduHighestParentC3Medium eduHighestParentC3Low ///
probit unemp01 ///
       labPTRsPredictedL1 ///
	   realGDPGrowthL1 ///
	   demMaleFlag ///
	   demAge demAgeSq demAge_demMaleFlag ///  
       eduHighestC4Medium eduHighestC4Low ///
	   labStatusC5StudentL1 labStatusC5InactiveL1 labStatusC5UnemployedL1 labStatusC5RetiredL1 ///
	   healthPhysicalPcsL1 healthMentalMcsL1 healthDsblLongtermFlagL1 ///
       demPartnerStatusPartneredL1 ///
	   demNChildL1 demNChildL1_demMaleFlag /// 
	   demNChild0to2L1 demNChild0to2L1_demMaleFlag ///
	   $regions  demYear2020 demYear2021 $ethnicity /// 
	if ${j1_if_condition} [pw=${weight}], vce(robust)

	//demYearTransformed 	

process_regression, domain("unemployment") process("J1_PTRs") sheet("J1_PTRs") ///
	title("Process J1: Prob. of unemployment (predicted PTRs)") ///
	gofrow(7) goflabel("J1_PTRs - Unemployment, predicted PTRs") ///
	ifcond("${j1_if_condition}") probit	
	
	
/****************** J1_PTRsObserved: PROBABILITY OF UNEMPLOYMENT, OBSERVED PTRs ********************/
//with observed PTRs if available , predicted if not available (backup)
display "${j1_if_condition}"
//labWageHrlyL1 eduHighestParentC3Medium eduHighestParentC3Low ///
probit unemp01 ///
       labPTRsObservedL1 ///
	   realGDPGrowthL1 ///
	   demMaleFlag ///
	   demAge demAgeSq demAge_demMaleFlag ///  
       eduHighestC4Medium eduHighestC4Low ///
	   labStatusC5StudentL1 labStatusC5InactiveL1 labStatusC5UnemployedL1 labStatusC5RetiredL1 ///
	   healthPhysicalPcsL1 healthMentalMcsL1 healthDsblLongtermFlagL1 ///
       demPartnerStatusPartneredL1 ///
	   demNChildL1 demNChildL1_demMaleFlag /// 
	   demNChild0to2L1 demNChild0to2L1_demMaleFlag ///
	   $regions  demYear2020 demYear2021 $ethnicity /// 
	if ${j1_if_condition} [pw=${weight}], vce(robust)

	//demYearTransformed 	

process_regression, domain("unemployment") process("J1_PTRsObserved") sheet("J1_PTRsObserved") ///
	title("Process J1: Prob. of unemployment (observed PTRs, predicted if missing)") ///
	gofrow(11) goflabel("J1_PTRsObserved - Unemployment, observed PTRs") ///
	ifcond("${j1_if_condition}") probit	
	
	
/****************** J1_WageL1: PROBABILITY OF UNEMPLOYMENT, LAGGED WAGE ********************/
//with lagged predicted hourly wage instead of PTRs (backup)
display "${j1_if_condition}"
//labWageHrlyL1 eduHighestParentC3Medium eduHighestParentC3Low ///
probit unemp01 ///
       labWageHrlyL1 ///
	   realGDPGrowthL1 ///
	   demMaleFlag ///
	   demAge demAgeSq demAge_demMaleFlag ///  
       eduHighestC4Medium eduHighestC4Low ///
	   labStatusC5StudentL1 labStatusC5InactiveL1 labStatusC5UnemployedL1 labStatusC5RetiredL1 ///
	   healthPhysicalPcsL1 healthMentalMcsL1 healthDsblLongtermFlagL1 ///
       demPartnerStatusPartneredL1 ///
	   demNChildL1 demNChildL1_demMaleFlag /// 
	   demNChild0to2L1 demNChild0to2L1_demMaleFlag ///
	   $regions  demYear2020 demYear2021 $ethnicity /// 
	if ${j1_if_condition} [pw=${weight}], vce(robust)

	//demYearTransformed 	

process_regression, domain("unemployment") process("J1_WageL1") sheet("J1_WageL1") ///
	title("Process J1: Prob. of unemployment (lagged wage)") ///
	gofrow(15) goflabel("J1_WageL1 - Unemployment, lagged wage") ///
	ifcond("${j1_if_condition}") probit

/*******************************************************************************************/
*/
	 
display "Unemployment analysis complete!"
		 		 
capture log close
