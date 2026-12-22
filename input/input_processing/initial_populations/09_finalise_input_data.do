***************************************************************************************
* PROJECT:              SimPaths UK: construct initial populations for SimPaths using UKHLS data 
* DO-FILE NAME:         09_finalise_input_data.do
* DESCRIPTION:          This file drops hholds and generates data for importing into SimPaths
***************************************************************************************
* COUNTRY:              UK
* DATA:         	    UKHLS EUL version - UKDA-6614-stata [to wave o]
* AUTHORS: 				Daria Popova, Justin van de Ven
* LAST UPDATE:          16 Dec 2026 DP 
* NOTE:					Called from 00_master.do - see master file for further details
***************************************************************************************

********************************************************************************
cap log close 
log using "${dir_log}/09_finalise_input_data.log", replace
********************************************************************************

***************************************************************************************
* pool all waves
***************************************************************************************
forvalues year = $firstSimYear/$lastSimYear {
// load pooled data with missing values removed  
	
	if (`year'==$firstSimYear) {
		use "$dir_data/population_initial_fs_UK_`year'.dta", clear
	}
	else {
		append using "$dir_data/population_initial_fs_UK_`year'.dta"
	}
}
save "$dir_data\ukhls_pooled_all_obs_09.dta", replace


***************************************************************************************
* start
***************************************************************************************
use "$dir_data\ukhls_pooled_all_obs_09.dta", clear


***************************************************************************************
* limit sample
***************************************************************************************

// If any person in the household has missing values, drop the whole household:
drop if dropHH == 1 

drop dropObs dropHH 
	
// Drop if hh weight = 0:
count if dwt==0 
drop if dwt==0 

//Final check for same sex households
assert ssscp!=1 
assert dgn!=dgnsp if idpartner>0

//Final check for number of adults 
drop adult child //drop old vars 
gen child = dag<${age_becomes_responsible} 
gen adult = 1 - child 
bys stm idhh: egen adult_count = sum(adult)
bys stm idbenefitunit: egen adult_count2 = sum(adult)
drop if adult_count==0 
drop if adult_count2==0 
drop if ((dag>0 & dag<${age_becomes_responsible}) & (idfather == -9 & idmother == -9)) 
assert adult_count>0 
assert adult_count2>0 
 
//Final check for orphans 
assert  (idfather>0 | idmother>0) if (dag>0 & dag<${age_becomes_responsible} )

//Final check for single adults with nonmissing idpartner 
bys stm idbenefitunit : egen na = sum(adult)
gen chk = (na==1 & dcpst==1 & adult==1) 
bys stm idbenefitunit : egen chk2 = max(chk)
fre chk2 
//two adults in benunit but not partnered 
gen chk3 = (na==2 & dcpst!=1 & adult==1) 
bys stm idbenefitunit : egen chk4 = max(chk3)
fre chk4 
drop if chk2==1 
drop if chk4==1  
drop na chk chk2 chk3 chk4


//check for duplicates in terms of stm and idperson
cap drop duplicate 
duplicates tag stm idperson , generate(duplicate)
assert duplicate==0 

cap drop duplicate 
duplicates tag swv idperson , generate(duplicate)
assert duplicate==0 


		
***************************************************************************************
* save limited samplee                                                                                                
***************************************************************************************
save "$dir_data\UKHLS_pooled_ipop.dta", replace /*panel dataset with missing values removed*/

*************************************************************************************************
* generate frequency weights
* The numbers below come from the total number of individuals recorded in the FRS data for which 
* grossing weights are provided by DWP 
*************************************************************************************************
use "$dir_data\UKHLS_pooled_ipop.dta", clear 

cap gen uk_pop = .
replace uk_pop = 61559551 if stm == 2010
replace uk_pop = 62439661 if stm == 2011
replace uk_pop = 62841669 if stm == 2012
replace uk_pop = 62856741 if stm == 2013
replace uk_pop = 63413165 if stm == 2014
replace uk_pop = 63907072 if stm == 2015
replace uk_pop = 64421005 if stm == 2016 
replace uk_pop = 64641350 if stm == 2017
replace uk_pop = 65478555 if stm == 2018
replace uk_pop = 65614604 if stm == 2019
replace uk_pop = 66004521 if stm == 2020
replace uk_pop = 66332792 if stm == 2021
replace uk_pop = 66758330 if stm == 2022
replace uk_pop = 67512211 if stm == 2023
replace uk_pop = 68251110 if stm == 2024
replace uk_pop = 68251110 if stm == 2025


format uk_pop %15.0fc

cap drop surv_pop
bys stm: egen surv_pop = total(dwt)
bys stm: sum surv_pop

cap drop  multiplier
gen multiplier = uk_pop / surv_pop 

cap drop dwtfq
gen dwtfq = round(dwt * multiplier) 
bys stm: sum dwt if dwt>0

replace dwt = dwtfq 

//display totals 
bys stm: egen total_dwt = total(dwt)
format total_dwt %20.0fc
cap drop tag
egen tag = tag(stm)
list stm total_dwt if tag, sepby(stm)

/*
	
stm    total_dwt 
-
1.      2010   61,559,526 
-
36018.  2011   62,439,710 
-
94590.  2012   62,841,569 
-
149766.  2013   62,856,780 
-
201769.  2014   63,413,176 
-
249754.  2015   63,907,225 
-
293662.  2016   64,421,107 
-
334573.  2017   64,641,308 
-
371004.  2018   65,478,817 
-
404970.  2019   65,614,690 
-
437235.  2020   66,004,360 
-
466165.  2021   66,332,862 
-
492581.  2022   66,758,402 
-
519885.  2023   67,512,269 
-
550588.  2024   68,251,182 
*/


/***********************************Recalculate Benefit Unit income Quintiles ************************************************/
/*Problem: Quintiles are recaculated here to remove distortion due to 
dropping of incomplete households and people with zero weight . We can now use the adjusted dwt. 

. fre ydses_c5

ydses_c5 -- Benefit	unit income quintiles
					
		Freq.	Percent	Valid	Cum.
					
Val	1	80860	14.36	14.36	14.36
	2	105991	18.82	18.82	33.17
	3	117308	20.83	20.83	54.00
	4	128675	22.84	22.84	76.84
	5	130430	23.16	23.16	100.00
	Total	563264	100.00	100.00	          
*/
drop ydses_c5
levelsof stm if !missing(stm) & stm>0, local(years)

local ydses_vars

foreach yr of local years {
    xtile ydses_c5_`yr' = ybunb_asinh if dag >= ${age_becomes_responsible} & stm == `yr' [pw = dwt], nq(5)
    bys idbenefitunit: egen ydses_c5_tmp_`yr' = max(ydses_c5_`yr') if stm == `yr'
    replace ydses_c5_`yr' = ydses_c5_tmp_`yr' if missing(ydses_c5_`yr')
 
 // Check that all members of the same benefit unit have the same quintile
    bys idbenefitunit: egen ydses_c5_min_`yr' = min(ydses_c5_`yr') if stm == `yr'
    bys idbenefitunit: egen ydses_c5_max_`yr' = max(ydses_c5_`yr') if stm == `yr'
    assert ydses_c5_min_`yr' == ydses_c5_max_`yr' if stm == `yr'
    drop ydses_c5_tmp_`yr' ydses_c5_min_`yr' ydses_c5_max_`yr'

    local ydses_vars `ydses_vars' ydses_c5_`yr'
}

egen ydses_c5 = rowtotal(`ydses_vars')
recode ydses_c5 (0 = -9)
la var ydses_c5 "Benefit unit income quintiles"

drop ydses_c5_* 
/*
fre ydses_c5

ydses_c5 -- Benefit	unit income quintiles
			
	Freq.    Percent	Valid	Cum.
			
Valid   1	110982      19.70	19.70	19.70
2	119456      21.21	21.21	40.91
3	117162      20.80	20.80	61.71
4	115688      20.54	20.54	82.25
5	99976      17.75	17.75	100.00
Total	563264     100.00	100.00	          
	*/
/**************************************************************************************************************************/

/***********************************Winsorise wages & incomes ***********************************************/
/*
Each variable is winsorised separately for each year (stm), using weighted (dwt)
percentiles of positive, non-missing values:
- hourly wages (obs_earnings_hourly): bottom-coded at p1 and top-coded at p99
- capital income (ypncp_lvl): top-coded at p99 (low capital income is possible)
- private pension income (ypnoab_lvl): top-coded at p99
For each variable and year we record N winsorised and min/max before and after.
The summary table is exported to "${dir_work}/winsorisation_by_year.xlsx" at the end.
*/

count if missing(stm) | stm <= 0 	// these observations are not winsorised

levelsof stm if !missing(stm) & stm > 0, local(wins_years)

* Set up file to collect the summary (one row per variable and year)
tempname wins_post
tempfile wins_results
postfile `wins_post' str24 variable int year double(n_positive p1 p99 n_wins_low n_wins_high ///
	min_before max_before min_after max_after) using `wins_results', replace


* -------------------------------------------------------------------------------
* Hourly wages: bottom-code at p1, top-code at p99, by year
* -------------------------------------------------------------------------------
sum obs_earnings_hourly if obs_earnings_hourly > 0, detail		// before

foreach yr of local wins_years {

	// Weighted percentiles, positive non-missing wages only
	quietly summarize obs_earnings_hourly [aw = dwt] if obs_earnings_hourly > 0 & !missing(obs_earnings_hourly) & stm == `yr', detail
	local n_pos      = r(N)
	local wageMin    = r(p1)
	local wageMax    = r(p99)
	local min_before = r(min)
	local max_before = r(max)

	// Number of observations to be winsorised
	quietly count if obs_earnings_hourly > 0 & obs_earnings_hourly < `wageMin' & stm == `yr'
	local n_low = r(N)
	quietly count if obs_earnings_hourly > `wageMax' & !missing(obs_earnings_hourly) & stm == `yr'
	local n_high = r(N)

	// Winsorise
	quietly replace obs_earnings_hourly = `wageMin' if obs_earnings_hourly > 0 & obs_earnings_hourly < `wageMin' & stm == `yr'
	quietly replace obs_earnings_hourly = `wageMax' if obs_earnings_hourly > `wageMax' & !missing(obs_earnings_hourly) & stm == `yr'

	// Min and max after winsorisation
	quietly summarize obs_earnings_hourly if obs_earnings_hourly > 0 & !missing(obs_earnings_hourly) & stm == `yr'

	display "Wages `yr': p1 = `wageMin', p99 = `wageMax', N bottom-coded = `n_low', N top-coded = `n_high'"

	post `wins_post' ("obs_earnings_hourly") (`yr') (`n_pos') (`wageMin') (`wageMax') (`n_low') (`n_high') ///
		(`min_before') (`max_before') (r(min)) (r(max))
}

sum obs_earnings_hourly if obs_earnings_hourly > 0, detail		// after

* Recalculate Gross personal employment income following winsorisation of hourly wages

cap drop yplgrs yplgrs_dv
gen yplgrs = obs_earnings_hourly * (lhw*4.33)

// Already adjusted for inflation, as hourly wages have been adjusted by CPI
assert yplgrs >= 0 if !missing(yplgrs)

// Inverse hyperbolic sine transformation
gen yplgrs_dv = asinh(yplgrs)
la var yplgrs_dv "Gross personal employment income"

// Check missing values
count if yplgrs_dv == .
fre les_c5 if yplgrs_dv == .

assert yplgrs_dv == 0 if les_c5 == 2 | les_c5 == 3 | les_c5 == 5
assert obs_earnings_hourly == 0 if les_c5 == 2 | les_c5 == 3 | les_c5 == 5


* -------------------------------------------------------------------------------
* Gross personal non-employment capital income: top-code at p99, by year
*    (allow for low capital income, so no bottom-coding)
* -------------------------------------------------------------------------------
summarize ypncp_lvl if ypncp_lvl > 0, detail		// before

foreach yr of local wins_years {

	// Weighted percentiles, positive non-missing values only
	quietly summarize ypncp_lvl [aw = dwt] if ypncp_lvl > 0 & !missing(ypncp_lvl) & stm == `yr', detail
	local n_pos      = r(N)
	local incomeMax  = r(p99)
	local min_before = r(min)
	local max_before = r(max)

	// Number of observations to be winsorised
	quietly count if ypncp_lvl > `incomeMax' & !missing(ypncp_lvl) & stm == `yr'
	local n_high = r(N)

	// Winsorise
	quietly replace ypncp_lvl = `incomeMax' if ypncp_lvl > `incomeMax' & !missing(ypncp_lvl) & stm == `yr'

	// Min and max after winsorisation
	quietly summarize ypncp_lvl if ypncp_lvl > 0 & !missing(ypncp_lvl) & stm == `yr'

	display "Capital income `yr': p99 = `incomeMax', N top-coded = `n_high'"

	post `wins_post' ("ypncp_lvl") (`yr') (`n_pos') (.) (`incomeMax') (0) (`n_high') ///
		(`min_before') (`max_before') (r(min)) (r(max))
}

// Recalculate IHS version
replace ypncp = asinh(ypncp_lvl)

// Check distributions
summarize ypncp_lvl if ypncp_lvl>0, detail		// after
summarize ypncp if ypncp >0 , detail


* -------------------------------------------------------------------------------
* Gross personal private pension income: top-code at p99, by year
* -------------------------------------------------------------------------------
summarize ypnoab_lvl if ypnoab_lvl > 0, detail		// before

foreach yr of local wins_years {

	// Weighted percentiles, positive non-missing values only
	quietly summarize ypnoab_lvl [aw = dwt] if ypnoab_lvl > 0 & !missing(ypnoab_lvl) & stm == `yr', detail
	local n_pos      = r(N)
	local incomeMax  = r(p99)
	local min_before = r(min)
	local max_before = r(max)

	// Number of observations to be winsorised
	quietly count if ypnoab_lvl > `incomeMax' & !missing(ypnoab_lvl) & stm == `yr'
	local n_high = r(N)

	// Winsorise
	quietly replace ypnoab_lvl = `incomeMax' if ypnoab_lvl > `incomeMax' & !missing(ypnoab_lvl) & stm == `yr'

	// Min and max after winsorisation
	quietly summarize ypnoab_lvl if ypnoab_lvl > 0 & !missing(ypnoab_lvl) & stm == `yr'

	display "Pension income `yr': p99 = `incomeMax', N top-coded = `n_high'"

	post `wins_post' ("ypnoab_lvl") (`yr') (`n_pos') (.) (`incomeMax') (0) (`n_high') ///
		(`min_before') (`max_before') (r(min)) (r(max))
}

// Recalculate IHS version
replace ypnoab = asinh(ypnoab_lvl)

// Check distributions
summarize ypnoab_lvl if ypnoab_lvl > 0, detail		// after
summarize ypnoab if ypnoab > 0, detail


* -------------------------------------------------------------------------------
* Export winsorisation summary to Excel
* -------------------------------------------------------------------------------
postclose `wins_post'

preserve
	use `wins_results', clear
	label variable n_positive  "N positive non-missing values"
	label variable p1          "Weighted p1 (bottom-coding threshold, wages only)"
	label variable p99         "Weighted p99 (top-coding threshold)"
	label variable n_wins_low  "N bottom-coded"
	label variable n_wins_high "N top-coded"
	list, sepby(variable) noobs abbreviate(12)
	export excel using "${dir_work}/winsorisation_by_year.xlsx", firstrow(varlabels) sheet("winsorisation", replace)
restore
/***************************************************************************************************************************/

/****************************** Create lags for income vars *************************************************/

duplicates report idperson stm
xtset idperson stm

foreach var in yplgrs_dv ypncp ypnoab {
    gen l1_`var' = L.`var'
}

/***************************************************************************************************************************/


save "$dir_data\UKHLS_pooled_ipop.dta", replace /*panel dataset with missing values removed*/


***************************************************************************************
* slice the pooled dataset into intitial populations
***************************************************************************************
forvalues yy = $firstSimYear/$lastSimYear {
* load pooled data with missing values removed  
	use "$dir_data\ukhls_pooled_ipop.dta", clear
	
	* limit year
	global year = `yy'
	keep if stm == $year 

	*check for duplicates 
	duplicates report idhh idperson
	cap drop duplicate 
	duplicates tag idhh idperson , generate(duplicate)
	assert duplicate ==0 

	duplicates report idperson
	cap drop duplicate 
	duplicates tag idperson , generate(duplicate)
	assert duplicate ==0 

	*check for same sex couples 
	assert ssscp!=1 
	assert dgn!=dgnsp if dgn>=0 & dgnsp>=0

	* check for orphans
	cap drop adult child adult_count* //drop old vars 
	gen adult = dag>=${age_becomes_responsible} 
	gen child = 1 - adult
	bys idhh: egen adult_count = sum(adult)
	bys idbenefitunit: egen adult_count2 = sum(adult)
	drop if adult_count==0| adult_count2==0 
	assert adult_count>0
	assert adult_count2>0
	 
	*check weight is not zero and non-missing 
	drop if (dwt==0 | dwt>=.)
	assert dwt>0 & dwt<. 
	//sum of weights
	cap gen one =1
	sum one [w=dwt]
	
	* limit employment history to integer years
	replace liwwh = round(liwwh)
	
	*evaluate disposable income at the benefit unit level 
	gsort idhh idbenefitunit idperson
	by idhh idbenefitunit: egen disp_inc = sum(ydisp)

	*limit saved variables
	keep idhh idbenefitunit idperson idpartner idmother idfather swv dgn dag dnc02 dnc ded deh_c3 deh_c4 sedex dlltsd01 dhe ydses_c5 ///
	yplgrs_dv ypnbihs_dv yptciihs_dv dcpyy dcpagdf ynbcpdf_dv der dehm_c3 dehf_c3 dehmf_c3 stm dhm scghq2_dv dhh_owned lhw ///
	l1_lhw drgn1 les_c4  dhm_ghq adultchildflag dwt obs_earnings_hourly l1_obs_earnings_hourly total_wealth ///
	total_pensions housing_wealth mortgage_debt unsecured_low_debt unsecured_high_debt contRateOPEe contRateOPEr contRatePP demPensionerFlag ///
	need_socare formal_socare_hrs informal_socare_hrs formal_socare_cost ///
	careHoursProvidedWeekly econ_benefits econ_benefits_nonuc econ_benefits_uc disp_inc ypncp ypnoab dhe_mcs dhe_pcs dhe_mcssp ///
	dhe_pcssp dls dot dot01 unemp financial_distress liwwh les_c5 unemp01 ybunb parents_ypnb parents_known new_rel l1_yplgrs_dv l1_ypncp l1_ypnoab

	order idhh idbenefitunit idperson idpartner idmother idfather swv dgn dag dnc02 dnc ded deh_c3 deh_c4 sedex dlltsd01 dhe ydses_c5 ///
	yplgrs_dv ypnbihs_dv yptciihs_dv dcpyy dcpagdf ynbcpdf_dv der dehm_c3 dehf_c3 dehmf_c3 stm dhm scghq2_dv dhh_owned lhw ///
	l1_lhw drgn1 les_c4 dhm_ghq adultchildflag dwt obs_earnings_hourly l1_obs_earnings_hourly total_wealth ///
	total_pensions housing_wealth mortgage_debt unsecured_low_debt unsecured_high_debt contRateOPEe contRateOPEr contRatePP demPensionerFlag ///
	need_socare formal_socare_hrs informal_socare_hrs formal_socare_cost ///
	careHoursProvidedWeekly econ_benefits econ_benefits_nonuc econ_benefits_uc disp_inc ypncp ypnoab dhe_mcs dhe_pcs dhe_mcssp ///
	dhe_pcssp dls dot dot01 unemp financial_distress liwwh  les_c5 unemp01 ybunb parents_ypnb parents_known new_rel l1_yplgrs_dv l1_ypncp l1_ypnoab

	recode idhh idbenefitunit idperson idpartner idmother idfather swv dgn dag dnc02 dnc ded deh_c3 deh_c4 sedex dlltsd01 dhe ydses_c5 ///
	yplgrs_dv ypnbihs_dv yptciihs_dv dcpyy dcpagdf ynbcpdf_dv der dehm_c3 dehf_c3 dehmf_c3 stm dhm scghq2_dv dhh_owned lhw ///
	l1_lhw drgn1 les_c4 dhm_ghq adultchildflag dwt obs_earnings_hourly l1_obs_earnings_hourly total_wealth ///
	total_pensions housing_wealth mortgage_debt unsecured_low_debt unsecured_high_debt contRateOPEe contRateOPEr contRatePP demPensionerFlag ///
	need_socare formal_socare_hrs informal_socare_hrs formal_socare_cost ///
	careHoursProvidedWeekly econ_benefits econ_benefits_nonuc econ_benefits_uc disp_inc ypncp ypnoab dhe_mcs dhe_pcs dhe_mcssp ///
	dhe_pcssp dls dot dot01 unemp financial_distress liwwh  les_c5 unemp01 ybunb parents_ypnb parents_known new_rel l1_yplgrs_dv l1_ypncp l1_ypnoab (missing = -9)
	
	
/*Rename variables following the new Codebook */

	* --- Identifiers ---
rename idhh idHh
rename idbenefitunit idBu
rename idperson idPers
rename idpartner idPartner
rename idmother idMother
rename idfather idFather
rename swv statCollectionWave

* --- Demographics ---
rename dgn demMaleFlag
rename dag demAge
//rename dcpst demPartnerStatus
rename dnc02 demNChild0to2
rename dnc demNChild
rename ded eduSpellFlag
rename deh_c3 eduHighestC3
rename deh_c4 eduHighestC4
rename sedex eduExitSampleFlag
rename dlltsd01 healthDsblLongtermFlag
rename dhe healthSelfRated
rename new_rel demEnterPartnerFlag

//rename dhhtp_c4 demCompHhC4
//rename ssscp demPartnerSameSexFlag
//rename dcpen demEnterPartnerFlag
rename dcpyy demPartnerNYear
//rename dcpex demExitPartnerFlag
rename dcpagdf demAgePartnerDiff
rename ynbcpdf_dv yPersAndPartnerGrossDiffMonth
rename der eduReturnFlag
//rename sedag demAgeEduRangeFlag
//rename sprfm demFertFlag
//rename dchpd demNChild0
//rename dagsp demAgePartner
//rename dehsp_c3 eduHighestPartnerC3
//rename dhesp healthPartnerSelfRated
//rename lessp_c3 labStatusPartnerC3
rename dehm_c3 eduHighestMotherC3
rename dehf_c3 eduHighestFatherC3
rename dehmf_c3 eduHighestParentC3
rename parents_known demParentsKnownFlag 

rename stm statInterviewYear
//rename lesdf_c4 labStatusPartnerAndOwnC4
rename dhh_owned wealthPrptyFlag
rename lhw labHrsWorkWeek
rename l1_lhw labHrsWorkWeekL1
rename drgn1 demRgn
//rename dct demCountry
//rename les_c3 labStatusC3
rename les_c4 labC4
rename les_c5 labC5                               
//rename lessp_c4 labStatusPartnerC4
rename adultchildflag demAdultChildFlag
//demPensionerFlag doesn't need renaming 
//rename multiplier demPopSurveyShare
rename dwt wgtHhCross
rename dot demEthnC4
rename dot01 demEthnC6

* --- Income, labour, wealth ---
rename obs_earnings_hourly labWageHrly
rename l1_obs_earnings_hourly labWageHrlyL1

rename disp_inc yDispMonth //disposable income at the benefit unit level                 
rename total_wealth wealthTotValue   //total wealth net of liabilities of benefit unit including housing, business and
rename mortgage_debt wealthMortgageDebtValue  //total mortgage debt owed on main home of benefit unit
rename housing_wealth wealthPrptyValue //value of main home gross of mortgage debt of benefit unit
rename total_pensions wealthPensValue //value of all private (personal and occupational) pensions of benefit unit
rename unsecured_low_debt wealthUnsecuredDebtLowValue //value of low-cost unsecured debt of benefit unit
rename unsecured_high_debt wealthUnsecuredDebtHighValue //value of high-cost unsecured debt of benefit unit

rename econ_benefits yBenReceivedFlag
rename econ_benefits_nonuc yBenNonUCReceivedFlag
rename econ_benefits_uc yBenUCReceivedFlag

rename ypncp yCapitalPersMonth
rename l1_ypncp yCapitalPersMonthL1

rename ypnoab yPensPersGrossMonth
rename l1_ypnoab yPensPersGrossMonthL1

rename yplgrs_dv yEmpPersGrossMonth
rename l1_yplgrs_dv yEmpPersGrossMonthL1

rename ypnbihs_dv yNonBenPersGrossMonth
rename yptciihs_dv yMiscPersGrossMonth
rename ybunb yNonBenBuGrossMonth
rename parents_ypnb yNonBenParentsGrossMonth
rename ydses_c5 yBuQuintilesMonthC5

rename unemp labUnempFlag
rename unemp01 labUnempFlagILO
rename liwwh labEmpNyear

* --- Social care ---
rename need_socare careNeedFlag
rename formal_socare_hrs careHrsFormal
rename informal_socare_hrs careHrsInformal
rename formal_socare_cost careFormalX
rename careHoursProvidedWeekly careHrsProvidedWeek

* --- Health & wellbeing ---
rename dhm healthWbScore0to36
rename dhm_ghq healthPsyDstrss0to12
rename dhe_mcs healthMentalMcs
rename dhe_pcs healthPhysicalPcs
rename dhe_mcssp healthMentalPartnerMcs
rename dhe_pcssp healthPhysicalPartnerPcs
rename dls demLifeSatScore0to10
rename financial_distress yFinDstrssFlag	
rename scghq2_dv demWbScore0to12


save "$dir_data/population_initial_UK_$year.dta", replace /*panel dataset with missing values removed*/

recode demMaleFlag yDispMonth wealthTotValue  wealthMortgageDebtValue wealthUnsecuredDebtLowValue wealthUnsecuredDebtHighValue wealthPrptyValue wealthPensValue ///
	careNeedFlag careHrsFormal careHrsInformal careFormalX careHrsProvidedWeek (-9=0)

	export delimited using "$dir_data/population_initial_UK_$year.csv", nolabel replace

}


cap log close


/***************************************************************************************
* finalise
***************************************************************************************
#delimit ;
local files_to_drop 
	ukhls_wealthtemp.dta
	ukhls_wealthtemp1.dta
	ukhls_wealthtemp2.dta
	ukhls_wealthtemp3.dta
	was_wealthdata.dta
	;
#delimit cr // cr stands for carriage return

foreach file of local files_to_drop { 
	erase "$dir_data/`file'"
}
