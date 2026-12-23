***************************************************************************************
* PROJECT:              SimPaths UK: construct initial populations for SimPaths using UKHLS data  
* DO-FILE NAME:         01_prepare_UKHLS_pooled_data.do
* DESCRIPTION:          Compiles pooled data from UKHLS for analysis
***************************************************************************************
* COUNTRY:              UK
* DATA:         	    UKHLS EUL version - UKDA-6614-stata [to wave o]
* AUTHORS: 				Daria Popova, Justin van de Ven
* LAST UPDATE:          22 Oct 2026 DP
* NOTE:					Called from 00_master.do - see master file for further details
***************************************************************************************

cd "${dir_ukhls_data}"


***************************************************************************************
cap log close 
log using "${dir_log}/01_prepare_UKHLS_pooled_data.log", replace
***************************************************************************************


/**************************************************************************************
* Select and merge UKHLS data 
*************************************************************************************/

*add variables from the all persons (Household grid) dataset
foreach w of global UKHLSwaves {

	// find the wave number
	local waveno=strpos("abcdefghijklmnopqrstuvwxyz","`w'")
	
	if (`waveno'<13) {
		use pidp `w'_ivfho `w'_ivfio `w'_hhorig `w'_memorig `w'_buno_dv `w'_dvage `w'_sex `w'_depchl `w'_hidp `w'_pno `w'_pns1pid `w'_pns2pid `w'_month `w'_intdaty_dv ///
		`w'_mnspid `w'_fnspid `w'_ppid `w'_ppno `w'_sppid `w'_sex_dv `w'_mastat_dv `w'_gor_dv `w'_age_dv  /* `w'_hgbioad1 `w'_hgbioad2 */ ///
		`w'_intdatd_dv `w'_intdatm_dv `w'_intdaty_dv `w'_ethn_dv using `w'_indall.dta, clear
	}
	else {
		use pidp `w'_ivfho `w'_ivfio `w'_hhorig `w'_memorig `w'_buno_dv `w'_dvage `w'_sex `w'_depchl `w'_hidp `w'_pno `w'_pns1pid `w'_pns2pid `w'_month `w'_intdaty_dv ///
		`w'_mnspid `w'_fnspid `w'_ppid `w'_ppno `w'_sppid `w'_sex_dv `w'_mastat_dv `w'_gor_dv `w'_age_dv  `w'_hgbioad1 `w'_hgbioad2 ///
		`w'_intdatd_dv `w'_intdatm_dv `w'_intdaty_dv `w'_ethn_dv using `w'_indall.dta, clear
	}

	gen swv = `waveno'
	rename `w'_* *
	if (`waveno'>1) {
		append using "$dir_data\add_vars_ukhls.dta"
	}
	save "$dir_data\add_vars_ukhls.dta", replace
}




*add variables from the Responding adults (16+) dataset
foreach w of global UKHLSwaves {

	// find the wave number
	local waveno=strpos("abcdefghijklmnopqrstuvwxyz","`w'")

	if (`waveno'==1) {
		use pidp `w'_hidp `w'_pno `w'_buno_dv `w'_jbhrs `w'_jbot `w'_jshrs `w'_scghq1_dv `w'_scghq2_dv `w'_fimngrs_dv `w'_fimnnet_dv `w'_fimnlabnet_dv ///
		`w'_fimnmisc_dv `w'_fimnprben_dv `w'_fimninvnet_dv `w'_fimnsben_dv `w'_fimnlabgrs_dv `w'_fimnpen_dv `w'_jbstat `w'_hiqual_dv `w'_jbhrs ///
		`w'_j2hrs `w'_jshrs /*`w'_scsfl*/ `w'_scghq1_dv `w'_scghq2_dv `w'_jbsic07_cc `w'_bendis* `w'_scghq1_dv `w'_scghq2_dv ///
		/*`w'_indinus_lw `w'_indscus_lw `w'_indpxub_xw `w'_indpxui_xw `w'_relup `w'_currpart* `w'_lmcbm* `w'_lmcby4* */ `w'_sf12mcs_dv `w'_sf12pcs_dv ///
        `w'_sclfsato `w'_finnow   `w'_jbhas `w'_jboff `w'_julk4wk `w'_jubgn `w'_pbnft4 ///
		using `w'_indresp.dta, clear
	}
	else if (`waveno'<6) {
		use pidp `w'_hidp `w'_pno `w'_buno_dv `w'_jbhrs `w'_jbot `w'_jshrs `w'_scghq1_dv `w'_scghq2_dv `w'_fimngrs_dv `w'_fimnnet_dv `w'_fimnlabnet_dv ///
		`w'_fimnmisc_dv `w'_fimnprben_dv `w'_fimninvnet_dv `w'_fimnsben_dv `w'_fimnlabgrs_dv `w'_fimnpen_dv `w'_jbstat `w'_hiqual_dv `w'_jbhrs ///
		`w'_j2hrs `w'_jshrs `w'_scsf1 `w'_scghq1_dv `w'_scghq2_dv `w'_jbsic07_cc `w'_bendis* `w'_scghq1_dv `w'_scghq2_dv ///
		`w'_indinus_lw `w'_indscus_lw `w'_indpxub_xw /*`w'_indpxui_xw*/ `w'_relup `w'_currpart* `w'_lmcbm* `w'_lmcby4* `w'_sf12mcs_dv `w'_sf12pcs_dv ///
        `w'_sclfsato `w'_finnow `w'_jbhas `w'_jboff `w'_julk4wk `w'_jubgn `w'_pbnft4 ///
		using `w'_indresp.dta, clear
	}
	else if (`waveno'<13) {
		use pidp `w'_hidp `w'_pno `w'_buno_dv `w'_jbhrs `w'_jbot `w'_jshrs `w'_scghq1_dv `w'_scghq2_dv `w'_fimngrs_dv `w'_fimnnet_dv `w'_fimnlabnet_dv ///
		`w'_fimnmisc_dv `w'_fimnprben_dv `w'_fimninvnet_dv `w'_fimnsben_dv `w'_fimnlabgrs_dv `w'_fimnpen_dv `w'_jbstat `w'_hiqual_dv `w'_jbhrs ///
		`w'_j2hrs `w'_jshrs `w'_scsf1 `w'_scghq1_dv `w'_scghq2_dv `w'_jbsic07_cc `w'_bendis* `w'_scghq1_dv `w'_scghq2_dv ///
		`w'_indinus_lw `w'_indscus_lw /*`w'_indpxub_xw*/ `w'_indpxui_xw `w'_relup `w'_currpart* `w'_lmcbm* `w'_lmcby4* `w'_sf12mcs_dv `w'_sf12pcs_dv ///
        `w'_sclfsato `w'_finnow `w'_jbhas `w'_jboff `w'_julk4wk `w'_jubgn `w'_pbnft4 ///
		using `w'_indresp.dta, clear
	} 

	else if (`waveno'==13) {
		use pidp `w'_hidp `w'_pno /*`w'_buno_dv*/ `w'_jbhrs `w'_jbot `w'_jshrs `w'_scghq1_dv `w'_scghq2_dv `w'_fimngrs_dv `w'_fimnnet_dv `w'_fimnlabnet_dv ///
		`w'_fimnmisc_dv `w'_fimnprben_dv `w'_fimninvnet_dv `w'_fimnsben_dv `w'_fimnlabgrs_dv `w'_fimnpen_dv `w'_jbstat `w'_hiqual_dv `w'_jbhrs ///
		/*`w'_j2hrs*/ `w'_jshrs `w'_scsf1 `w'_scghq1_dv `w'_scghq2_dv `w'_jbsic07_cc `w'_bendis* `w'_scghq1_dv `w'_scghq2_dv ///
		`w'_indinus_lw `w'_indscus_lw /*`w'_indpxub_xw `w'_indpxui_xw*/ `w'_relup `w'_currpart* `w'_lmcbm* `w'_lmcby4* `w'_indpxui_xw `w'_sf12mcs_dv `w'_sf12pcs_dv ///
        `w'_sclfsato `w'_finnow `w'_jbhas `w'_jboff `w'_julk4wk `w'_jubgn `w'_pbnft4 ///
		using `w'_indresp.dta, clear 
		gen m_j2hrs=-9 /*m_j2hrs not available in wave 13*/
	}
	
		else if (`waveno'==14) {
		use pidp `w'_hidp `w'_pno `w'_buno_dv `w'_jbhrs `w'_jbot `w'_jshrs `w'_scghq1_dv `w'_scghq2_dv `w'_fimngrs_dv `w'_fimnnet_dv `w'_fimnlabnet_dv ///
		`w'_fimnmisc_dv `w'_fimnprben_dv `w'_fimninvnet_dv `w'_fimnsben_dv `w'_fimnlabgrs_dv `w'_fimnpen_dv `w'_jbstat `w'_hiqual_dv `w'_jbhrs ///
		/*`w'_j2hrs*/ `w'_jshrs `w'_scsf1 `w'_scghq1_dv `w'_scghq2_dv `w'_jbsic07_cc `w'_bendis* `w'_scghq1_dv `w'_scghq2_dv ///
		`w'_indinus_lw `w'_indscus_lw /*`w'_indpxub_xw `w'_indpxui_xw*/ `w'_indpxg2_xw `w'_inding2_xw `w'_relup `w'_currpart* `w'_lmcbm* `w'_lmcby4* `w'_sf12mcs_dv `w'_sf12pcs_dv ///
		`w'_jbhas `w'_jboff `w'_julk4wk `w'_jubgn `w'_pbnft4 ///
		using `w'_indresp.dta, clear
		gen m_j2hrs=-9 /*m_j2hrs not available in wave 14*/
	} 
	
	else if (`waveno'==15) {
		use pidp `w'_hidp `w'_pno `w'_buno_dv `w'_jbhrs `w'_jbot `w'_jshrs `w'_scghq1_dv `w'_scghq2_dv `w'_fimngrs_dv `w'_fimnnet_dv `w'_fimnlabnet_dv ///
		`w'_fimnmisc_dv `w'_fimnprben_dv `w'_fimninvnet_dv `w'_fimnsben_dv `w'_fimnlabgrs_dv `w'_fimnpen_dv `w'_jbstat `w'_hiqual_dv `w'_jbhrs ///
		/*`w'_j2hrs*/ `w'_jshrs `w'_scsf1 `w'_scghq1_dv `w'_scghq2_dv `w'_jbsic07_cc `w'_bendis* `w'_scghq1_dv `w'_scghq2_dv ///
		`w'_indinus_lw `w'_indscus_lw /*`w'_indpxub_xw `w'_indpxui_xw `w'_indpxg2_xw*/ `w'_inding2_xw `w'_relup `w'_currpart* `w'_lmcbm* `w'_lmcby4* `w'_sf12mcs_dv `w'_sf12pcs_dv ///
		`w'_jbhas `w'_jboff `w'_julk4wk `w'_jubgn `w'_pbnft4 ///
		using `w'_indresp.dta, clear
		gen m_j2hrs=-9 /*m_j2hrs not available in wave 14*/
	} 
	
	
	gen swv = `waveno'
	rename `w'_* *
	if (`waveno'>1) {
		append using "$dir_data\add_vars_ukhls_indresp.dta"
	}
	save "$dir_data\add_vars_ukhls_indresp.dta", replace
}

*add variables from the Responding households dataset
foreach w of global UKHLSwaves {

	// find the wave number
	local waveno=strpos("abcdefghijklmnopqrstuvwxyz","`w'")

	if (`waveno'==1) {
		use `w'_hidp `w'_fihhmnnet1_dv `w'_fihhmngrs1_dv `w'_fihhmnsben_dv `w'_nch02_dv /*`w'_hhdenub_xw `w'_hhdenui_xw*/ `w'_hsownd using `w'_hhresp.dta, clear
	}
	else if (`waveno'<6) {
		use `w'_hidp `w'_fihhmnnet1_dv `w'_fihhmngrs1_dv `w'_fihhmnsben_dv `w'_nch02_dv `w'_hhdenub_xw /*`w'_hhdenui_xw*/ `w'_hsownd using `w'_hhresp.dta, clear
	}
	else if (`waveno'<=14) {
		use `w'_hidp `w'_fihhmnnet1_dv `w'_fihhmngrs1_dv `w'_fihhmnsben_dv `w'_nch02_dv /*`w'_hhdenub_xw*/ `w'_hhdenui_xw `w'_hsownd using `w'_hhresp.dta, clear
	} 
	else if (`waveno'>=15) {
		use `w'_hidp `w'_fihhmnnet1_dv `w'_fihhmngrs1_dv `w'_fihhmnsben_dv `w'_nch02_dv /*`w'_hhdenub_xw `w'_hhdenui_xw*/ `w'_hhdeng2_xw `w'_hsownd using `w'_hhresp.dta, clear
	}
	
	gen swv = `waveno'
	rename `w'_* *
	if (`waveno'>1) {
		append using "$dir_data\add_vars_ukhls_hhresp.dta"
	}
	save "$dir_data\add_vars_ukhls_hhresp.dta", replace
} 


/**************************************************************************************
* Prepare and merge income variables:
*************************************************************************************/
foreach w of global UKHLSwaves {

	// find the wave number
	local waveno=strpos("abcdefghijklmnopqrstuvwxyz","`w'")

	use pidp `w'_hidp `w'_frmnthimp_dv `w'_ficode `w'_fiseq  using `w'_income.dta, clear
	
	gen swv = `waveno'
	rename `w'_* *
	if (`waveno'>1) {
		append using "$dir_data\add_vars_ukhls_income.dta"
	}
	save "$dir_data\add_vars_ukhls_income.dta", replace
}

//check for duplicates 
sort swv pidp hidp fiseq
duplicates report swv pidp hidp fiseq

//now collapse variables 
preserve
gen inc_pp = frmnthimp_dv if ficode == 4 //A Private Pension/Annuity
gen inc_tu = frmnthimp_dv if ficode == 25 //Trade Union / Friendly Society Payment
gen inc_ma = frmnthimp_dv if ficode == 26 //Maintenance or Alimony
gen inc_fm = frmnthimp_dv if ficode == 27 //payments from a family member not living here
gen inc_oth = frmnthimp_dv if ficode == 38 //any other regular payment (not asked in Wave 1)
/*			          
8  Severe Disablement Allowance	
9  Industrial Injury Disablement Allowance	
10 Disability Living Allowance	
11 Attendance Allowance	
12 Carer's Allowance (formerly Invalid Care	Allowance)				          
13 War Disablement Pension	
14 Incapacity Benefit	
33 Employment and Support Allowance                  
34 Return to Work Credit                                  
35 Sickness and Accident Insurance                      
37 Other Disability Related Benefit or Payment          
41 Personal Independence Payments                       
43 Child Disability Payment                               
44 Adult Disability Payment                              
45 Pension Age Disability Payment                         
*/
gen inc_disab = frmnthimp_dv if (ficode>=8 & ficode<=14) | ficode==33 |  ficode==34 |  ficode==35  |  ficode==37 |  ficode==41 |  ficode==43 |  ficode==44 |  ficode==45 

gen inc_unemp = frmnthimp_dv if (ficode==16) //Job Seeker Allowance

keep swv pidp hidp inc_pp inc_tu inc_ma inc_fm inc_oth inc_disab inc_unemp
drop if missing(inc_pp) & missing(inc_tu) & missing(inc_ma) & missing(inc_fm) & missing(inc_oth) & missing(inc_disab)  & missing(inc_unemp)
collapse (sum) inc_pp inc_tu inc_ma inc_fm inc_oth inc_disab inc_unemp, by(swv pidp hidp)
save "$dir_data\tmp_income", replace
restore

/******************************Benefits receipt *****************************/

preserve
* Generate UC benefit marker
gen benefits_uc=(ficode==40)
label var benefits_uc "Universal Credit indicator"
gen benefits_lb=(ficode == 15 | ficode == 16 | ficode == 19 | ficode == 20 | ficode == 22 | ficode == 33)
label var benefits_lb "Legacy Benefits indicator"


keep hidp pidp swv benefits_uc benefits_lb
collapse (max) benefits_uc benefits_lb, by(hidp swv)
compress

save "$dir_data/tmp_ucrcpt", replace
restore



//merge variables from the youth dataset 9-18 years old * 
foreach w of global UKHLSwaves {

	// find the wave number
	local waveno=strpos("abcdefghijklmnopqrstuvwxyz","`w'")

	if (`waveno'>7 | mod(`waveno',2)==0) {
		use pidp `w'_hidp `w'_ypsrhlth  using  `w'_youth.dta, clear
		
		gen swv = `waveno'
		rename `w'_* *
		if (`waveno'>2) {
			append using "$dir_data\add_vars_ukhls_youth.dta"
		}
		save "$dir_data\add_vars_ukhls_youth.dta", replace
	}
}

//merge variables from the youth dataset 9-18 years old * 

foreach w of global UKHLSwaves {

	// find the wave number
	local waveno=strpos("abcdefghijklmnopqrstuvwxyz","`w'")

	if (`waveno'>7 | mod(`waveno',2)==0) {
		use pidp `w'_hidp `w'_ypsrhlth  using  `w'_youth.dta, clear
		
		gen swv = `waveno'
		rename `w'_* *
		if (`waveno'>2) {
			append using "$dir_data\add_vars_ukhls_youth.dta"
		}
		save "$dir_data\add_vars_ukhls_youth.dta", replace
	}
}



/**************************************************************************************
* merge all datasets together 
*************************************************************************************/
use "$dir_data\add_vars_ukhls.dta", clear
merge 1:1 pidp hidp swv using "$dir_data\add_vars_ukhls_indresp.dta", keep(1 3) nogen
merge m:1 hidp swv using "$dir_data\add_vars_ukhls_hhresp.dta", keep(1 3) nogen
merge m:1 hidp swv using "$dir_data\tmp_ucrcpt", keep(1 3) nogen
merge 1:1 pidp hidp swv using "$dir_data\tmp_income", keep(1 3) nogen
merge 1:1 pidp hidp swv using "$dir_data\add_vars_ukhls_youth.dta", keep(1 3) nogen

//Merge variables from cross-wave file (Stable characteristics of individuals)
merge m:1 pidp using "$dir_ukhls_data\xwavedat.dta" , keepusing(maedqf paedqf birthy) keep(1 3) nogen 


//Merge cohabitation variables from wave 1 (a) & 6 (f)
merge m:1 pidp using "$dir_ukhls_data\a_indresp.dta" , keepusing(a_ppid a_intdatd_dv a_intdatm_dv a_intdaty_dv a_lcmarm a_lcmary4 a_lcmcbm a_lcmcby4) keep(1 3) nogen 
merge m:1 pidp using "$dir_ukhls_data\f_indresp.dta" , keepusing(f_ppid f_intdatd_dv f_intdatm_dv f_intdaty_dv f_lcmarm f_lcmary4 f_lcmcbm f_lcmcby4) keep(1 3) nogen

replace month = 1 if month == -10 // month not available for IEMB (Ethnic Minority Boost) sample. Treat as month 1.//DP: IEMB is dropped later on


/**************************************************************************************
* save output
*************************************************************************************/
save "$dir_data\ukhls_pooled_all_obs_01.dta", replace
cap log close 


/**************************************************************************************
* clean-up and exit
*************************************************************************************/
#delimit ;
local files_to_drop 
	add_vars_ukhls.dta
	add_vars_ukhls_hhresp.dta 
	add_vars_ukhls_income.dta 
	add_vars_ukhls_indresp.dta 
	add_vars_ukhls_youth.dta
	tmp_income.dta
	;
#delimit cr // cr stands for carriage return

foreach file of local files_to_drop { 
	erase "$dir_data/`file'"
}




