********************************************************************************
* PROJECT:  		SimPaths UK
* SECTION:			Unemployment   
* OBJECT: 			Probit Regresion Models 
* AUTHORS:			Daria Popova
* LAST UPDATE:		16 Nov 2026 (DP)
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
putexcel A3 = "Last edit: 16 Nov 2026 (DP)"

putexcel A5 = "Process:", bold
putexcel B5 = "Description:", bold

putexcel A6 = "J1"
putexcel B6 = "Prob of being unemployed"

putexcel A10 = "Notes:", bold
putexcel B10 = "Estimation sample: UK_ipop.dta with grossing up weight dwt" 
putexcel B11 = "Conditions for processes are defined as globals in 00_master_conditions.do"

putexcel set "$dir_results/reg_unemployment", sheet("Gof") modify
putexcel A1 = "Goodness of fit", bold		



/********************************* PREPARE DATA *******************************/

* Prepare data on unemployment rates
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

* Load data 
use "${estimation_sample2}", clear //use sample after wage prediction 

* Merge in unemployment rate 
merge m:1 stm using "$dir_external_data/unemployment_rates", keep(3) nogen ///
	keepusing(unemployment_rate)
gen unemploymentRate = unemployment_rate

* Set data 
xtset idperson swv
sort idperson swv 

* rename pedicted wage 
capture confirm variable labWageHrly
if _rc == 0 {
    gen labWageHrlyL1 = l.labWageHrly
	gen Hourly_wage = labWageHrly
}



* Adjust variables 
//do "${dir_do}/variable_update.do"


cap drop in_sample 
/********************************** ESTIMATION ********************************/

* Run Stata programs to produce Excel file 
do "${dir_do}/programs.do" 


/****************** R1a: PROBABILITY OF RETIREMENT, SINLGE ********************/
display "${j1_if_condition}"
//labWageHrlyL1 eduHighestParentC3Medium eduHighestParentC3Low ///
probit unemp01 ///
       unemploymentRate ///
	   demMaleFlag ///
	   demAge demAgeSq demAge_demMaleFlag ///  
       eduHighestC4Medium eduHighestC4Low ///
	   labStatusC5StudentL1 labStatusC5InactiveL1 labStatusC5UnemployedL1 labStatusC5RetiredL1 ///
	   healthPhysicalPcsL1 healthMentalMcsL1 healthDsblLongtermFlagL1 ///
       demPartnerStatusPartneredL1 ///
	   demNChildL1 demNChildL1_demMaleFlag /// 
	   demNChild0to2L1 demNChild0to2L1_demMaleFlag ///
	   $regions demYearTransformed demYear2020 demYear2021 $ethnicity /// 
	if ${j1_if_condition} [pw=${weight}], vce(robust)
//control for lagged unemployment 	
process_regression, domain("unemployment") process("J1") sheet("J1") ///
	title("Process J1: Prob. of unemployment") ///
	gofrow(3) goflabel("J1 - Unemployment") ///
	ifcond("${j1_if_condition}") probit	
	
		 
display "Unemployment analysis complete!"
		 		 
capture log close



