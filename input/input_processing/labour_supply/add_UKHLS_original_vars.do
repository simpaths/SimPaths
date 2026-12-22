********************************************************************************
* PROJECT:              UKMOD-UKHLS
* DESCRIPTION:          This file imports additional variables from UKHLS that 
*                       are not included in the baseline UKMOD UKHLS input data.
* AUTHORS:              Daria Popova
* LAST UPDATE:          27 Oct 2026 
*
* NOTES:
*                       This do-file imports and constructs the following 
*                       interview-based variables:
*                         - General health
*                         - Subjective well-being
*                         - SF-12 mental and physical health components (MCS, PCS)
*                         - Ethnicity
*
*********************************************************************************

* Load UKHLS survey data
/* 
UKMOD input data used for labour supply estimation covers 2010-2019 fiscal years. 
Therefore want to obtain all observations from the UKHLS main survey that cover 
April 1st 2010 to March 31st 2020. 
*/

global UKHLSwaves "a b c d e f g h i j k l m n o" /*all waves*/
global UKHLS_panel_waves "b c d e f g h i j k l m n o"

//global UKHLS_orig_data "D:\Dasha\UK-original-data\USoc\UKDA-6614-stata\stata\stata14_se\ukhls"
global UKHLS_orig_data "C:\Dasha\UK-original-data\UKDA-6614-stata\stata\stata14_se\ukhls"

//global local_data "D:\Dasha\ESSEX\_SimPaths\_SimPaths_UK\input_processing\labour_supply\data"
global local_data "C:\Dasha\ESSEX\_Simpaths\_Simpaths_UK\input_processing\labour_supply\data"

cd "$local_data"

**********************************************************
* Load UKHLS individual household grid data data (indall)
**********************************************************
foreach wave in $UKHLSwaves {
	use "$UKHLS_orig_data/`wave'_indall.dta", clear

	rename `wave'_* *
	
	keep pidp hidp sex_dv gor_dv age_dv ppid intdatm_dv intdatd_dv intdaty_dv ethn_dv 
	gen wave = strpos("abcdefghijklmnopqrstuvwxyz", "`wave'") 
	label var wave "Wave"
	
	save temp_`wave'_indall, replace
}

* Append waves 
use temp_a_indall, clear 

foreach wave in  $UKHLS_panel_waves {
	append using temp_`wave'_indall	
}
duplicates report pidp wave
save temp_indall, replace


******************************************************
* Load UKHLS individual response data (indresp)
******************************************************
* scsf1        // General health (wave b+)
* scghq1_dv    // Subjective wellbeing (GHQ): Likert
* scghq2_dv    // Subjective wellbeing (GHQ): Caseness 
* sf12mcs_dv   // SF-12 Mental Component Summary
* sf12pcs_dv   // SF-12 Physical Component Summary
* aidhrs       // Care hours
* jbhas	       // Did paid work last week, as an employee or self-employed: 1 = yes, 2 = no. 
* jboff	       // Had a job but was away from work last week: 1 = yes, 2 = no, 3 = waiting to take up a job. 
* julk4wk	   // Looked for paid work or a government training scheme in the last four weeks: 1 = yes, 2 = no. 
* jubgn	       // Could have started a job or government training scheme within two weeks: 1 = yes, 2 = no. 
* pbnft4       // in receipt of unemployment benefits.

foreach wave in $UKHLSwaves {
    use "$UKHLS_orig_data/`wave'_indresp.dta", clear

    rename `wave'_* *

    * Build list of variables that actually exist
    local keepvars pidp
    foreach v in scsf1 scghq1_dv scghq2_dv sf12mcs_dv sf12pcs_dv aidhrs jbstat jbhas jboff julk4wk jubgn pbnft4 {
        capture confirm variable `v'
        if _rc == 0 {
            local keepvars `keepvars' `v'
        }
    }

    keep `keepvars'

    gen wave = strpos("abcdefghijklmnopqrstuvwxyz", "`wave'")
    label var wave "Wave"

    save temp_`wave'_indresp, replace
}

* Append waves
use temp_a_indresp, clear

foreach wave in $UKHLS_panel_waves {
    append using temp_`wave'_indresp
}

duplicates report pidp wave
save temp_indresp, replace


********************** 
* Merge variables 
**********************
use temp_indall, clear

merge 1:1 pidp wave using temp_indresp, keep(1 3) nogen

save temp_UKHLS_panel, replace


************
* Tidy up 
************
erase temp_indall.dta
erase temp_indresp.dta

foreach wave in $UKHLSwaves {
	erase temp_`wave'_indall.dta
	erase temp_`wave'_indresp.dta
}

**********************
* Tidy up variables 
**********************

* Idenitifer *******************************************************
rename pidp idperson

* Wave *************************************************************
rename wave swv

* Gender ***********************************************************
gen dgn = sex_dv
replace dgn = . if sex_dv < 0 
label var dgn "Gender" 
recode dgn 2 = 0 	//dgn = 0 is female, 1 is male
label define dgn 1 "men" 0 "women"
label val dgn dgn 

* Imputation
forvalues i = 1/12 {
    replace dgn = l`i'.dgn if dgn == .  & (l`i'.dgn != .) & ///
		idperson == l`i'.idperson
}
	
forvalues i = 1/12 {
    replace dgn = f`i'.dgn if dgn == . & (f`i'.dgn != .) & ///
		idperson == f`i'.idperson
}

drop sex_dv

* Age *************************************************************
gen dag = age_dv
replace dag = . if age_dv < 0  
label var dag "Age"

sort idperson swv 

* Imputation 
forvalues i = 1/12 {
	replace dag = l`i'.dag + (swv - l`i'.swv) if dag == . & ///
		(l`i'.dag != .) & idperson == l`i'.idperson
}
	
forvalues i = 1/12 {
    replace dag = f`i'.dag - (f`i'.swv - swv) if dag == . & ///
		(f`i'.dag != .) & idperson == f`i'.idperson
}

* Age squared ****************************************************
gen dag_sq = dag^2
replace dag_sq = . if dag == .
label var dag_sq "Age squared"

drop age_dv

* Region of residence ********************************************
gen drgn1 = -9
replace drgn1 = 1 if gor_dv == 1 
replace drgn1 = 2 if gor_dv == 2 
replace drgn1 = 4 if gor_dv == 3  // following FRS, code 3 is not used
replace drgn1 = 5 if gor_dv == 4 
replace drgn1 = 6 if gor_dv == 5 
replace drgn1 = 7 if gor_dv == 6 
replace drgn1 = 8 if gor_dv == 7 
replace drgn1 = 9 if gor_dv == 8 
replace drgn1 = 10 if gor_dv == 9 
replace drgn1 = 11 if gor_dv == 10
replace drgn1 = 12 if gor_dv == 11
replace drgn1 = 13 if gor_dv == 12

label var drgn1 "Region"
label define drgn1 ///
	1 "North East" ///
	2 "North West" ///
	4 "Yorkshire and the Humber" ///
	5 "East Midlands" ///
	6 "West Midlands" ///
	7 "East of England" ///
	8 "London" ///
	9 "South East" ///
	10 "South West" ///
	11 "Wales" ///
	12 "Scotland" ///
	13 "Northern Ireland"
label values drgn1 drgn1

replace drgn1 = . if drgn1 < 0 
drop gor_dv

* Health status (dhe) *********************************************
replace scsf1 = . if scsf1 < 0

recode scsf1 (5 = 1 "Poor") ///
	(4 = 2 "Fair") ///
	(3 = 3 "Good") ///
	(2 = 4 "Very good") ///
	(1 = 5 "Excellent"), ///
	into(dhe)
	
label var dhe "Self-assessed general health status"
	
* Imputation
recode dgn dag dag_sq drgn1 (-9 = .) , gen (dgn2 dag2 dag_sq2 drgn12)
xi: oprobit dhe i.dgn2 dag2 dag_sq ib8.drgn12 i.swv if dhe < ., vce(robust)

predict p*, pr

// generate CDF
gen p1p2 = p1 + p2 
gen p1p2p3 = p1p2 + p3
gen p1p2p3p4 = p1p2p3 + p4

gen rnd = runiform()

gen imp_dhe = cond((rnd < p1), 1, cond(rnd < p1p2, 2, ///
		cond(rnd < p1p2p3, 3, cond(rnd < p1p2p3p4, 4, 5))))

cap gen dhe_flag = missing(dhe) 
label var dhe_flag "Self-assessed general health status imputation flag"

replace dhe = round(imp_dhe) if missing(dhe) 

drop dgn2 dag2 dag_sq2 drgn12 _Idgn2_1 _Iswv_* p1-p5 p1p2 p1p2p3 p1p2p3p4 ///
	rnd imp_dhe scsf1

* Subjective well-being (GHQ) (dhm) *************************************
gen dhm	= scghq1_dv 
replace dhm = . if scghq1_dv < 0
label var dhm "Subjective wellbeing (GHQ)"

histogram dhm, bin(25) 
	
* Imputation 
gen dhm_flag = missing(dhm)
label var dhm_flag "Subjective wellbeing imputation flag"

reg dhm c.dag i.dgn i.swv i.dhe, vce(robust)

predict pred_dhm, xb

gen epsilon = rnormal(0, e(rmse))
gen dhm_imputed = pred_dhm + epsilon 

replace dhm_imputed = cond(dhm_imputed < 0, 0, dhm_imputed)
replace dhm_imputed = cond(dhm_imputed > 36, 36, dhm_imputed)

replace dhm_imputed = dhm if dhm_flag == 0

histogram dhm, color(none) bin(25) lcolor(blue) ///
    addplot(histogram dhm_imputed, color(none) bin(25) lcolor(red)) ///
	title("Overlaid Histograms: Dhm vs. Imputed Dhm") ///
    legend(label(1 "Dhm") label(2 "Imputed Dhm"))

replace dhm = dhm_imputed if dhm_flag == 1

drop epsilon pred_dhm dhm_imputed scghq1_dv

	
* Subjective well-being caseness (GHQ) (dhm_ghq)******************************
recode scghq2_dv (-9/-1 . = .)
gen scghq2_dv_miss_flag = (scghq2_dv == .)

* Imputation 
gen drop_obs = (dgn < 0 | dag < 0 | dhe < 0) 
reg scghq2_dv c.dag i.dgn i.swv i.dhe if scghq2_dv >= 0 & drop_obs == 0, ///
	vce(robust)

predict pred_scghq2, xb

gen epsilon = rnormal(0, e(rmse))
gen scghq2_imputed = pred_scghq2 + epsilon	

replace scghq2_dv = scghq2_imputed if missing(scghq2_dv) 

* Create variable 
cap gen dhm_ghq	= . 
replace dhm_ghq = 0 if scghq2_dv >= 0 & scghq2_dv < 4
replace dhm_ghq = 1 if scghq2_dv >= 4 
lab var dhm_ghq "Subjective wellbeing (GHQ): Caseness"

drop epsilon pred_scghq2 scghq2_imputed

* SF-12 mental health (dhe_mcs) *************************************************
*Continuous scale with a range of 0 (low functioning) to 100 (high functioning)*/
cap gen dhe_mcs = sf12mcs_dv
replace dhe_mcs = . if sf12mcs_dv < 0
lab var dhe_mcs "Subjective Self-rated health - Mental (SF12 MCS)"

*Imputation for all:  
preserve
drop if dgn < 0 | dag<0 | dhe<0
eststo predict_dhe_mcs: reg dhe_mcs c.dag i.dgn i.swv i.dhe, vce(robust) // Physical health has a big impact, so included as covariate.  
restore
estimates restore predict_dhe_mcs
predict dhe_mcs_prediction

gen dhe_mcs_flag = missing(dhe_mcs)
replace dhe_mcs = round(dhe_mcs_prediction) if missing(dhe_mcs) 
bys dhe_mcs_flag : sum dhe_mcs


*SF-12 Physical Component Summary (PCS) (dhe_pcs)**********************************
*Continuous  scale with a range of 0 (low functioning) to 100 (high functioning)    
cap gen dhe_pcs = sf12pcs_dv
replace dhe_pcs = . if sf12pcs_dv < 0
lab var dhe_pcs "Subjective Self-rated health - Physical (SF12 PCS)"

*Imputation for all:  
preserve
drop if dgn < 0 | dag<0 | dhe<0
eststo predict_dhe_pcs: reg dhe_pcs c.dag i.dgn i.swv i.dhe, vce(robust) // Physical health has a big impact, so included as covariate.  
restore
estimates restore predict_dhe_pcs
predict dhe_pcs_prediction

gen dhe_pcs_flag = missing(dhe_pcs)
replace dhe_pcs = round(dhe_pcs_prediction) if missing(dhe_pcs) 
bys dhe_pcs_flag : sum dhe_pcs

* end of variable construction **********************************************************************


sort idperson swv 
save temp_UKHLS_panel_extra.dta, replace

* Tidy up 
erase temp_UKHLS_panel.dta

graph drop _all 


duplicates report idperson swv
/*
Duplicates in terms of idperson swv

--------------------------------------
   copies | observations       surplus
----------+---------------------------
        1 |       873119             0
--------------------------------------
*/
