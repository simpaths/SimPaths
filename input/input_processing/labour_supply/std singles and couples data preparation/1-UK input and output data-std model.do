**************************************************************************
* 			Labour supply estimation for singles and couples 
*************************************************************************

*=================================================================================
*                    FILE DESCRIPTION
*=================================================================================
/*
This .do file prepares data for labour supply estimation, i.e. generates UKMOD input and output data using the latest currently available version of UKHLS input data for UKMOD (2019).
(1) Household composition adjustment
(2) Assign tags of "temp_singles" (only one flexible worker with or without a partner),"temp_couples" (both partners are flexible workers), 
"temp_not_flexible" (labour supply not_flexible person).
(3) Estimate wages using Heckman selectivity model and assign predicted wages in two ways, i.e. to everyone OR to only non-workers (this is done using all available waves of data).
(4) Expand each obs to get labour supply alternatives.
(5) Benefit counterfactual allocations (correction of benefits values).
(6) Run UKMOD to get post-tax and benefit disposable income.
(7) Split sample to get "singles" and "couples" samples for labour supply estimation.
***************************
// @@@ DATA FILTER -"singles" @@@:

1. "singles" means either (1) those who do not have partners (idpartner==.) 
or (2) those whose partners are student 
or (3)those whose partners are sick or disabled 
or (4)those whose partners are out of working age (<16 or >75) 
or (5) those whose partners are pensioners.
In essense, for "singles" we only target at the labour supply flexible individuals who satisfy another two criteria below.
2. at working age (dag>=16 & dag <=75), 
3. not student (les!=6), not sick or disabled (les!=8).

// @@@ DATA FILTER -"couples"@@@:
Both partners in the couples satisfy the flexible worker conditions as defined in "singles".

// @@@ DATA FILTER -"not_flexible"@@@:
Individuals who are neither "singles" nor "couples".

(for labour supply not flexible individuals- "not_flexible")
// @@@ BENEFITS COUNTERFACTUAL ALLOCATION: ASSUMPTION  #1 @@@ 
For the “singles” who has a student partner or sick or disabled partner, the benefits assigned to the student partner 
or the sick or disabled partner are kept and replicated to all choices. 
This point is necessary because UKMOD accounts for the information of other household members (of the other rows/observations) 
where this is the policy rule. 
For example, 
(i) national insurance contributions in the UK are levied on the individual's income. 
That is only the individual's characteristics and earnings matter. 
The circumstances of other household members are irrelevant for the calculations. 
(ii) However, housing benefit or universal credit are calculated based on the family's circumstances and incomes, 
so UKMOD accounts for that.

(for labour supply flexible individuals- "singles" or "couples")
// @@@ BENEFITS COUNTERFACTUAL ALLOCATION: ASSUMPTION #2(A)  @@@
SIMULATED BENEFITS:
Do not worry about them as UKMOD calculates 
the right amount in all choices, given other variables are set correctly.
DP:Note that by default UKMOD models partial take-up based on observed data, and this assumption is used in this version of LS models, but the preferred option is using FULL TAKE-UP 

// @@@ BENEFITS COUNTERFACTUAL ALLOCATION: ASSUMPTION #2(B1) @@@
BENEFITS NOT SIMULATED, COMPATIBLE WITH A WORKING CONDITION BUT DEPEND ON YEM\LHW:
Set them to zero (Otherwise they are positive only in the observed choice and not modelled in the other choices, 
and this creates a bias in the estimates of the uitlity function).

// @@@ BENEFITS COUNTERFACTUAL ALLOCATION: ASSUMPTION #2(B2) @@@
BENEFITS NOT SIMULATED, NOT COMPATIBLE WITH A WORKING CONDITION AND DO NOT DEPEND ON YEM\LHW:
Set them equal to the amount in the observed choice.

NB: Decision 6 Feb 2026: Treat disability benefits as compatible with work and keep them equal to the amount observed in the data. 

// @@@ BENEFITS COUNTERFACTUAL ALLOCATION: ASSUMPTION #2(B3)  @@@
BENEFITS NOT SIMULATED, NOT COMPATIBLE WITH A WORKING CONDITION AND AN INDIVIDUAL RECEIVES THEM IN THE OBSERVED CHOICE (E.G. A DISABILITY BENEFIT):
Exclude this individual from the sample used for labour supply estimates because it means that, in the observed choice, the individual
has some charateristics incompatible with a working condition

// @@@ INCOMES COUNTERFACTUAL ALLOCATION: ASSUMPTION @@@
For workers' counterfacual states, assume all income are employed income or self-employed income depending which is their major income source in actual state; 
If yem=yse in actual state, make all income in counterfactual state to be yem.
For non-workers' counterfactual states, assume income to be employed income) 

// @@@ WAGE IMPUTATION METHOD #wage1 @@@
Using predicted wages for everyone.

// @@@ WAGE IMPUTATION METHOD #wage2 @@@
Using predicted wages for non-workers only.
*/

global file_log="${log}/UK_input_output_data"

cd "$local_data"
pwd

*version 13
capture log close

log using "$file_log", replace

clear all
set seed 1																//same seed gives same results	


**********************************************
*Create a pooled dataset for wage estimations*
**********************************************
* convert outputs to stata stata  
forvalues year=2010/2023 {  
insheet using "$em_original/uk_`year'_c2.txt", clear
gen stm=`year'
save "uk_`year'_c2.dta", replace  
} 

count
  *2019 dataset has 27,414 obs 
  
use "uk_2010_c2.dta", clear
append using "uk_2011_c2.dta" ///
             "uk_2012_c2.dta" ///
			 "uk_2013_c2.dta" ///
			 "uk_2014_c2.dta" ///
			 "uk_2015_c2.dta" ///
			 "uk_2016_c2.dta" ///
			 "uk_2017_c2.dta" ///
			 "uk_2018_c2.dta" ///
			 "uk_2019_c2.dta" /// 
             "uk_2020_c2.dta" /// 
	         "uk_2021_c2.dta" /// 		 
	         "uk_2022_c2.dta" /// 		 
		     "uk_2023_c2.dta" 	 
			 
			 
fre stm
gen fiscal_yr = stm
duplicates report idperson fiscal_yr 

save temp_panel.dta, replace 

***********
*clean up *
***********
dir 

#delimit ;
local files_to_drop 
uk_2010_c2.dta    
uk_2011_c2.dta    
uk_2012_c2.dta    
uk_2013_c2.dta    
uk_2014_c2.dta    
uk_2015_c2.dta    
uk_2016_c2.dta    
uk_2017_c2.dta    
uk_2018_c2.dta    
uk_2019_c2.dta
uk_2020_c2.dta
uk_2021_c2.dta
uk_2022_c2.dta
uk_2023_c2.dta   
;
#delimit cr // cr stands for carriage return


foreach file of local files_to_drop { 
erase `file'
}

*----------------------------------------------------------------------
*           Correct anomalies
*----------------------------------------------------------------------
// indviduals aged < 18 in couples
tab dag if dag < 18 & idpartner > 0
replace dag = 18 if dag < 18 & idpartner > 0
//(3 real changes made)


	*----------------------------------------------------------------------------------------------------------------
	* Number of children in the household and dummies for presence of children of different age groups. 
	*----------------------------------------------------------------------------------------------------------------
	
	// RMK: these flag names do not follow convention but vbles are then dropped
	gen byte ch = (dag < 18)  // In microsim individuals aged 18+ form a new household
	gen byte ch2 = (dag <= 2)                            
	gen byte ch6 = (dag >= 3 & dag <= 6)                  
	gen byte ch12 = (dag >= 7 & dag <= 12)                
	gen byte ch17 = (dag >= 13 & dag <= 17)               

	sum ch*
	
	sort stm idhh idperson
	tempfile input
	save `input'

	foreach childgr of varlist ch* {
		noi di  "Children age group: `childgr'", _newline 

		keep if `childgr' == 1
		keep stm idhh idmother idfather dag 
		gen long temp_parent = idmother  //assign idmother to be temp_parent
		replace temp_parent = idfather if temp_parent == 0  //if no mother, assign idfather as temp_parent
		rename temp_parent idperson
		bysort stm idperson: gen int temp_n_`childgr' = _N
		bysort stm idperson: gen int temp_d_`childgr' = (temp_n_`childgr' > 0)
		duplicates drop stm idperson, force
		drop dag idmother idfather
		sort stm idhh idperson
		merge m:1 stm idhh idperson using `input'

		drop if _merge == 1   // these are individuals with no link to a parent (id of parent = 0, which is then transformed in idperson=0, and remain unmatched)
		drop _merge
		recode temp_n_`childgr' (. = 0)
		recode temp_d_`childgr' (. = 0)
		save `input', replace

	} // foreach childgr

    drop ch*
	
	
	sum temp_d_ch* temp_n_ch* 

	*----------------------------------------------------------------------------------
	* Assign to each partner the sum of his/her children and his/her partner's children
	* Create dummies for children, by age group
	*----------------------------------------------------------------------------------

	// Problem 1: children variables are attributed only to one parent
	// Problem 2: two partners might have different children variables
	
	// Attribute the same values of the children variables to the partner
	foreach var of varlist temp_n_ch* temp_d_ch* {
		rename `var' partner_`var'
	} 
	
	keep stm idhh idpartner partner_temp_n_ch* partner_temp_d_ch*
	rename idpartner idperson   // this overwrites the original idperson - used for linkage, vble names have been changed with 'partner' prefix
	sort stm idhh idperson
	
	// Merge the new dataset with the old one. Now each person has variables both for his/her own kids, and for the partner
	merge m:1 stm idhh idperson using `input'

	drop if _merge == 1   // these are individuals with no partner (idpartner == 0, now idperson == 0)
	drop _merge
	
	foreach var of varlist temp_n_ch* temp_d_ch* {
		assert `var' != .
		recode partner_`var' (. = 0)
		replace `var' = `var' + partner_`var'  /*the variables are summed because each kid is preferentially "attached" to the mother, 
		and to the father only if there is no mother id. Hence, the same child cannot be attributed to both parents, 
		so no risk of double counting*/
	} 

	drop partner_temp_n_ch* partner_temp_d_ch*

	egen test = rowtotal(temp_n_ch?*)
	noi di in y "Check number of children: these vbls should be equal" 
	noi compare test temp_n_ch
	drop if test!= temp_n_ch //3 obs deleted//
	assert test == temp_n_ch
	drop test 
	
	assert temp_d_ch !=.

	label variable temp_d_ch "children aged 0-17"
	label variable temp_d_ch2 "children aged 0-2"
	label variable temp_d_ch6 "children aged 3-6"
	label variable temp_d_ch12 "children aged 7-12"
	label variable temp_d_ch17 "children aged 13-17"

	
	label variable temp_n_ch "number of children aged 0-17"
	label variable temp_n_ch2 "number of children aged 0-2"
	label variable temp_n_ch6 "number of children aged 3-6"
	label variable temp_n_ch12 "number of children aged 7-12"
	label variable temp_n_ch17 "number of children aged 13-17"
	
*------------------------------------------------------------
*   Education
*------------------------------------------------------------
label define temp_lab_deh 0 "Not completed Primary" 1 "Primary" 2 "Lower Secondary" 3 "Upper Secondary" 4 "Post Secondary" 5 "Tertiary"
label values deh temp_lab_deh

gen byte temp_d_deh_L = (deh == 0 | deh == 1)
label variable temp_d_deh_L "low education (up to lower secondary School)"
gen byte temp_d_deh_M = (deh == 2 | deh == 3 | deh == 4)      
label variable temp_d_deh_M "medium education (up to post secondary school)"
gen byte temp_d_deh_H = (deh == 5)
label variable temp_d_deh_H "high education (tertiary school; deh = 5)"


*--------------------------------------------------------------------------------------------------------------------------
* Economic status
* 
*--------------------------------------------------------------------------------------------------------------------------
label var les "economic status"
label define temp_lab_les 0 " 0 - Children <=16 years" 1 " 1 - Farmer" 2 "2 - Employer or self-employed" 3 "3 - Employee" ///
4 "4 - Pensioner" 5 "5 - Unemployed" 6 "6 - Student" 7 "7 - Inactive" 8 "8 - Sick or disabled" 9 "9 - Other"
label values les temp_lab_les
 
recode les (1 2 = 1 "Employed or self-employed") ///
	       (0 6 = 2 "Student") ///
	       (4 5 7 8 9 = 3 "Not employed") ///
	, into(les_c3)
la var les_c3 "Activity status"
fre les_c3

gen les_c3_notemployed = (les_c3==3)
xtset idperson stm 
gen l1_les_c3_notemployed = l1.les_c3_notemployed 


*---------------------------------------------------------------
*In continuous education
*---------------------------------------------------------------
xtset idperson stm  
gen ded=0 
replace ded = 1 if (les==0 | les==6) & (l1.les==0 | l1.les==6)  
/*is a full-time student now and was full-time student in previous wave*/
la var ded "In Continuous Education"

*----------------------------------------------------------------
*Long term sick or disabled 
*----------------------------------------------------------------
gen dlltsd = 0
replace dlltsd = 1 if les==8 
la var dlltsd "Longterm sick or disabled"

*--------------------------------------------------------------------------------------------------------------------------
* Marital status
* 
*--------------------------------------------------------------------------------------------------------------------------
//DP: dms is useful to distinguish singles and previously partnered, otherwise living with a partner should prevail over civil status  
label var dms "marital status"
label def lab_dms 1 "single" 2 "married" 3 "separated" 4 "divorced" 5 "widowed"
label val dms lab_dms
*marital status dummies
tab dms   
gen partnered=(idpartner>0)
tab2 dms partnered

//Single  
gen temp_single=((dms==1) & idpartner==0) //define dummy of single
label variable temp_single "single"

//Cohabiting/married
gen temp_partnered=( idpartner>0)     //(include all those who have a partner in hh)
label variable temp_partnered "partnered (married & partner in hh)"

//Separated / Divorced / Widowed to Previously partnered 
gen temp_pre_partnered=((dms==2|dms==3|dms==4|dms==5) & idpartner==0) //define dummy of previously partnered (this is not useful when the target is singles)
label variable temp_pre_partnered "previously partnered"

tab2 temp_single temp_partnered
tab2 temp_single temp_pre_partnered
tab2 temp_partnered temp_pre_partnered

*--------------------------------------------------------------------------------------------------------------------------
* Regions
* 
*--------------------------------------------------------------------------------------------------------------------------
label define temp_lab_region ///
1	"North East" ///
2	"North West" ///
4	"Yorks and the Humber" ///
5	"East Midlands" ///
6	"West Midlands" ///
7	"East of England" ///
8	"London" ///
9	"South East" ///
10	"South West" ///
11	"Wales" ///
12	"Scotland" ///
13	"Northern Ireland" 
label values drgn1 temp_lab_region

tab drgn1, gen(temp_region)

label variable temp_region1	"North East"
label variable temp_region2	"North West" 
label variable temp_region3	"Yorks and the Humber"
label variable temp_region4 "East Midlands" 
label variable temp_region5	"West Midlands" 
label variable temp_region6 "East of England" 
label variable temp_region7 "London"
label variable temp_region8 "South East"
label variable temp_region9 "South West"
label variable temp_region10 "Wales" 
label variable temp_region11 "Scotland" 
label variable temp_region12 "Northern Ireland" 



*-------------------------------------------------------------
*Reached state retirement age    
*-------------------------------------------------------------
/*cap gen bdt = mdy(1, 15, birthy) /*month of birth is available in special license only */
State Retirement Ages for Men in the UK (2009-2023):
2009-2010: 65
2010-2011: 65
2011-2012: 65
2012-2013: 65
2013-2014: 65
2014-2015: 65
2015-2016: 65
2016-2017: 65
2017-2018: 65
2018-2019: 65
2019-2020: 65
2020-2021: 66
2021-2022: 66
2022-2023: 66
State Retirement Ages for Women in the UK (2009-2023):
2009-2010: 60
2010-2011: 60
2011-2012: 60
2012-2013: 61
2013-2014: 61
2014-2015: 62
2015-2016: 62
2016-2017: 63
2017-2018: 63
2018-2019: 64
2019-2020: 65
2020-2021: 65
2021-2022: 66
2022-2023: 66
*/ 

gen temp_dagpns = 0
//for men
replace temp_dagpns = 1 if dgn==1 & dag>=65 & stm>=2009 & stm<2020 
replace temp_dagpns = 1 if dgn==1 & dag>=66 & stm>=2020 
//for women 
replace temp_dagpns = 1 if dgn==0 & dag>=60 & stm>=2009 & stm<2012
replace temp_dagpns = 1 if dgn==0 & dag>=61 & stm>=2012 & stm<2014
replace temp_dagpns = 1 if dgn==0 & dag>=62 & stm>=2014 & stm<2016
replace temp_dagpns = 1 if dgn==0 & dag>=63 & stm>=2016 & stm<2018
replace temp_dagpns = 1 if dgn==0 & dag>=64 & stm>=2018 & stm<2019
replace temp_dagpns = 1 if dgn==0 & dag>=65 & stm>=2019 & stm<2021
replace temp_dagpns = 1 if dgn==0 & dag>=66 & stm>=2021 
fre temp_dagpns

*--------------------------------------------------------------------------------------------------------------------------
* Adult child flag 
* 
*--------------------------------------------------------------------------------------------------------------------------
/*
Decision 24/10/25: Agreed that to be an adult child the following conditions 
have to hold: 
    - 18+ years old
    - Not in a partnership 
    - Lives with at least one parent
    - Is at least 15 years younger than both of their parents
    - At least one parent in the hh is working age and not retired. 
*/

/* Retirement status */
gen retired = (les == 4)
//fre retired


/* Merge in mother/father information */
add_mother_variables2 "retired temp_dagpns dag"
add_father_variables2 "retired temp_dagpns dag"

* check
sum idmother 
sum idfather 
sum idpartner 
fre mother_temp_dagpns
fre father_temp_dagpns
fre mother_retired
fre father_retired

* compute adultchildflag as in initial populations 
gen temp_adultchildflag = 0

replace temp_adultchildflag = 1 if (idmother > 0 | idfather > 0) ///
    & dag >= 17 & idpartner <= 0    

/* Exclude if both parents retired or at statutory retirement age */
replace temp_adultchildflag = 0 if mother_temp_dagpns == 1 & father_temp_dagpns == .
replace temp_adultchildflag = 0 if mother_temp_dagpns == . & father_temp_dagpns == 1
replace temp_adultchildflag = 0 if mother_temp_dagpns == 1 & father_temp_dagpns == 1

replace temp_adultchildflag = 0 if mother_retired == 1 & father_retired == .
replace temp_adultchildflag = 0 if mother_retired == . & father_retired == 1
replace temp_adultchildflag = 0 if mother_retired == 1 & father_retired == 1

replace temp_adultchildflag = 0 if mother_retired == 1 & father_temp_dagpns == 1
replace temp_adultchildflag = 0 if father_retired == 1 & mother_temp_dagpns == 1

/* Exclude if both parents < 15 years older than child */
replace temp_adultchildflag = 0 if father_dag - dag <= 15 & mother_dag == .
replace temp_adultchildflag = 0 if father_dag == . & mother_dag - dag <= 15
replace temp_adultchildflag = 0 if father_dag - dag <= 15 & mother_dag - dag <= 15

* Age cap 
replace temp_adultchildflag = 0 if dag > ${adult_child_age_cap} 

//fre temp_adultchildflag


*--------------------------------------------------------------------------------------------------------------------------
* work history
* 
*--------------------------------------------------------------------------------------------------------------------------
/* 
liwivwh：	LABOUR MARKET : In work : Work history (length of time in months) : 
imputed value	imputed working history by matching procedure for pensioners under SPAfem in relevant year	
*/
/* liwwh： LABOUR MARKET : In work : Work history (length of time in months) Number of months spent in employment*/
replace liwwh =liwwh /12 
label variable liwwh "work history, years"


*------------------------------------------------------------
* Hours worked
*------------------------------------------------------------	
	
/*
		lhw			labour market : hours worked per week
		lhw00		labour market : hours worked per week : main/basic -	Hours per week as employee
		lhw01		labour market : hours worked per week : 01 -	Hours worked as selfemp
		lhw02		labour market : hours worked per week : 02 -	Hours worked related to yot02
		lhwiv00		labour market : hours worked per week : imputed value : main/basic -	Imputed lhw00 for previously pensioners
		lhwiv01		labour market : hours worked per week : imputed value : 01 -	Imputed lhw01 for previously pensioners
*/

*Update in v6:define discritized hours of work as median hours in the choice category 
*update in v7: define discritized hours of work as a particular no. (close to mid-point)
*Update in v6: discritize lhw before generating hourly wages, in order to reduce the "division bias"
label var lhw "weekly hours of work"
fre lhw 
replace lhw = $max_lhw if lhw > $max_lhw //ensure lhw doesn't go above weekly max 168 minus 42=(6*7) hours of sleep.
//(11 real changes made)

*------------------------------------------------------------
* Observed mopnthly wages  
*------------------------------------------------------------
bys stm: fre yse if yse<0
fre yse if yse<0
fre yem if yem<0

gen temp_y=yse+yem

*-------------------------------------------------------------------------------------------
* Address contradictions/missing information in hourly wages, hours and employment status
*-------------------------------------------------------------------------------------------

*-------------------------------------------------------------------------------------------
* 1. Investigate inconsistent observations
*-------------------------------------------------------------------------------------------

* Missing information
count if missing(lhw)
count if missing(temp_y)

* Negative monthly labour income
sum temp_y if temp_y < 0

* Positive hours but no positive labour income
count if lhw > 0 & temp_y <= 0
count if lhw > 0 & temp_y == 0

tab les if temp_y == 0 & lhw > 0

* Positive labour income but zero hours
count if temp_y > 0 & lhw == 0

sum lhw yse yem if temp_y == 0 & lhw > 0

* Positive hours or income despite non-employed status
count if !inlist(les, 2, 3) & (lhw > 0 | temp_y > 0)

* Employed/self-employed with zero hours and zero income
count if inlist(les, 2, 3) & lhw == 0 & temp_y == 0


*-------------------------------------------------------------------------------------------
* 2. Flag observations to drop and hours requiring imputation
*-------------------------------------------------------------------------------------------

* Negative monthly labour income
gen byte flag_neg_income = (temp_y < 0)
label variable flag_neg_income "Negative monthly labour income"

* Positive hours or income among people not classified as employed
* les==2: employer or self-employed
* les==3: employee
gen byte flag_nonemployed_positive_work = ///
    !inlist(les, 2, 3) & (lhw > 0 | temp_y > 0)

label variable flag_nonemployed_positive_work ///
    "Non-employed status but positive hours or labour income"

* Employed/self-employed with zero hours and zero income
gen byte flag_employed_zerozero = ///
    inlist(les, 2, 3) & lhw == 0 & temp_y == 0

label variable flag_employed_zerozero ///
    "Employed/self-employed with zero hours and income"

* Positive hours but no positive labour income:
* keep these observations because wages are imputed in the analysis.

* Set hours and earnings to zero for people with non-employed status
* but positive hours or labour income, following the Spain approach.
replace lhw = 0 if flag_nonemployed_positive_work == 1
replace temp_y = 0 if flag_nonemployed_positive_work == 1
replace yem = 0 if flag_nonemployed_positive_work == 1
replace yse = 0 if flag_nonemployed_positive_work == 1

* Positive income, non-positive hours, and employed status:
* impute hours using hot-deck matching.
gen byte temp_imp_lhw = ///
    (lhw <= 0 & temp_y > 0 & inlist(les, 2, 3))

label variable temp_imp_lhw ///
    "Hours imputed: positive income, employed but non-positive hours"

count if temp_imp_lhw == 1


*-------------------------------------------------------------------------------------------
* 3. Matching
*-------------------------------------------------------------------------------------------

* Broad age groups
gen byte temp_agegroup = .
replace temp_agegroup = 1 if inrange(dag, 16, 24)
replace temp_agegroup = 2 if inrange(dag, 25, 34)
replace temp_agegroup = 3 if inrange(dag, 35, 44)
replace temp_agegroup = 4 if inrange(dag, 45, 54)
replace temp_agegroup = 5 if inrange(dag, 55, 64)
replace temp_agegroup = 6 if dag >= 65 & dag < .

* Log monthly labour income
gen double temp_lny = ln(temp_y) if temp_y > 0

* Unique observation identifier
gen long temp_obsid = _n

* Donors: positive income, positive hours, employed
preserve

    keep if lhw > 0 & temp_y > 0 & les_c3 == 1

    keep temp_obsid dgn temp_agegroup les temp_lny lhw stm drgn1

    rename temp_obsid donor_obsid
    rename temp_lny donor_lny
    rename lhw donor_lhw

    tempfile donors
    save `donors'

restore

* Recipients: employed individuals requiring hours imputation
preserve

    keep if temp_imp_lhw == 1

    keep temp_obsid dgn temp_agegroup les temp_lny stm drgn1

    tempfile recipients
    save `recipients'

restore

* First iteration: match on sex, age group, status, year and region
preserve

    use `recipients', clear

    joinby dgn temp_agegroup les stm drgn1 using `donors'

    gen double temp_dist = abs(temp_lny - donor_lny)

    * Select the closest donor; break ties by donor ID
    bysort temp_obsid (temp_dist donor_obsid): keep if _n == 1

    * Reject matches with an income ratio above 1.3
    gen double temp_income_ratio = exp(temp_dist)
    replace donor_lhw = . if temp_income_ratio > 1.3

    keep temp_obsid donor_lhw
    rename donor_lhw temp_lhw_imp1

    tempfile match1
    save `match1'

restore

merge 1:1 temp_obsid using `match1', keep(master match) nogen

count if temp_imp_lhw == 1 & !missing(temp_lhw_imp1)
count if temp_imp_lhw == 1 & missing(temp_lhw_imp1)


* Second iteration: relax the region restriction

preserve

    keep if temp_imp_lhw == 1 & missing(temp_lhw_imp1)

    keep temp_obsid dgn temp_agegroup les stm temp_lny

    tempfile recipients2
    save `recipients2'

restore

preserve

    use `donors', clear

    keep donor_obsid dgn temp_agegroup les stm donor_lny donor_lhw

    tempfile donors2
    save `donors2'

restore

preserve

    use `recipients2', clear

    joinby dgn temp_agegroup les stm using `donors2'

    gen double temp_dist = abs(temp_lny - donor_lny)

    bysort temp_obsid (temp_dist donor_obsid): keep if _n == 1

    gen double temp_income_ratio = exp(temp_dist)
    replace donor_lhw = . if temp_income_ratio > 1.3

    keep temp_obsid donor_lhw
    rename donor_lhw temp_lhw_imp2

    tempfile match2
    save `match2'

restore

merge 1:1 temp_obsid using `match2', keep(master match) nogen

count if temp_imp_lhw == 1 & ///
    missing(temp_lhw_imp1) & missing(temp_lhw_imp2)


* Third iteration: relax the year restriction

preserve

    keep if temp_imp_lhw == 1 & ///
        missing(temp_lhw_imp1) & missing(temp_lhw_imp2)

    keep temp_obsid dgn temp_agegroup les temp_lny

    tempfile recipients3
    save `recipients3'

restore

preserve

    use `donors', clear

    keep donor_obsid dgn temp_agegroup les donor_lny donor_lhw

    tempfile donors3
    save `donors3'

restore

preserve

    use `recipients3', clear

    joinby dgn temp_agegroup les using `donors3'

    gen double temp_dist = abs(temp_lny - donor_lny)

    bysort temp_obsid (temp_dist donor_obsid): keep if _n == 1

    gen double temp_income_ratio = exp(temp_dist)
    replace donor_lhw = . if temp_income_ratio > 1.3

    keep temp_obsid donor_lhw
    rename donor_lhw temp_lhw_imp3

    tempfile match3
    save `match3'

restore

merge 1:1 temp_obsid using `match3', keep(master match) nogen

* Check recipients still unmatched
count if temp_imp_lhw == 1 & ///
    missing(temp_lhw_imp1) & ///
    missing(temp_lhw_imp2) & ///
    missing(temp_lhw_imp3)

tab dgn if temp_imp_lhw == 1 & ///
    missing(temp_lhw_imp1) & ///
    missing(temp_lhw_imp2) & ///
    missing(temp_lhw_imp3), missing

tab les if temp_imp_lhw == 1 & ///
    missing(temp_lhw_imp1) & ///
    missing(temp_lhw_imp2) & ///
    missing(temp_lhw_imp3), missing

sum temp_y if temp_imp_lhw == 1 & ///
    missing(temp_lhw_imp1) & ///
    missing(temp_lhw_imp2) & ///
    missing(temp_lhw_imp3), detail

* Apply imputed hours, using the first successful match
gen double temp_lhw_imputed = temp_lhw_imp1

replace temp_lhw_imputed = temp_lhw_imp2 ///
    if missing(temp_lhw_imputed)

replace temp_lhw_imputed = temp_lhw_imp3 ///
    if missing(temp_lhw_imputed)

* Inspect hours before and after imputation
histogram lhw

replace lhw = temp_lhw_imputed if ///
    temp_imp_lhw == 1 & !missing(temp_lhw_imputed)

histogram lhw
graph drop _all

sum lhw if temp_imp_lhw == 1 & !missing(temp_lhw_imputed)
sum lhw if temp_imp_lhw == 1 & missing(temp_lhw_imputed)

* Flag employed individuals whose hours could not be imputed
gen byte flag_hours_unmatched = ///
    temp_imp_lhw == 1 & missing(temp_lhw_imputed)

label variable flag_hours_unmatched ///
    "Positive income but hours could not be imputed"

count if flag_hours_unmatched == 1


*-------------------------------------------------------------------------------------------
* 4. Drop entire households containing flagged individuals
*-------------------------------------------------------------------------------------------

* Household-level flags for each exclusion reason
bysort idhh stm: egen byte flag_hh_negative_income = max(flag_neg_income)

bysort idhh stm: egen byte flag_hh_employed_zerozero = ///
    max(flag_employed_zerozero)

bysort idhh stm: egen byte flag_hh_hours_unmatched = ///
    max(flag_hours_unmatched)

label variable flag_hh_negative_income ///
    "Household exclusion: negative labour income"

label variable flag_hh_employed_zerozero ///
    "Household exclusion: employed person with zero hours and income"

label variable flag_hh_hours_unmatched ///
    "Household exclusion: unsuccessful hours imputation"

* Overall household exclusion flag
gen byte flag_hh_drop = ///
    flag_hh_negative_income == 1 | ///
    flag_hh_employed_zerozero == 1 | ///
    flag_hh_hours_unmatched == 1

label variable flag_hh_drop "Household excluded from analysis"

* Individual-level flag: identifies people triggering exclusion
gen byte flag_drop_individual = ///
    flag_neg_income == 1 | ///
    flag_employed_zerozero == 1 | ///
    flag_hours_unmatched == 1

label variable flag_drop_individual ///
    "Individual triggers household exclusion"

* Summarise exclusions by reason
* Counts may overlap when households have multiple exclusion reasons
count if flag_hh_negative_income == 1
count if flag_hh_employed_zerozero == 1
count if flag_hh_hours_unmatched == 1
count if flag_hh_drop == 1

* Save observations from excluded households for auditing
preserve

    keep if flag_hh_drop == 1

    save "inconsistent_info_dropped_audit.dta", replace

restore

* Drop entire households containing flagged individuals
drop if flag_hh_drop == 1


*-------------------------------------------------------------------------------------------
* Clean up temporary variables
*-------------------------------------------------------------------------------------------

* Retain all flag_* variables for auditing
drop temp_imp_lhw temp_lhw_imputed ///
    temp_lhw_imp1 temp_lhw_imp2 temp_lhw_imp3 ///
    temp_agegroup temp_lny temp_obsid


***************
* Final check *
***************

* Employed/self-employed with zero hours and zero income
count if inlist(les, 2, 3) & lhw == 0 & temp_y == 0

* Positive income with non-positive hours
count if inlist(les, 2, 3) & temp_y > 0 & lhw <= 0

* Zero income despite positive hours
count if inlist(les, 2, 3) & temp_y == 0 & lhw > 0

* Check flags in the retained sample
tab flag_neg_income
tab flag_nonemployed_positive_work
tab flag_employed_zerozero
tab flag_hours_unmatched
tab flag_hh_drop

drop flag_*


*-----------------------------------------------------------------------------------------------
* lhw discretisation (this has to be done after hours are imputed) 
*-----------------------------------------------------------------------------------------------

gen byte temp_bracket = 0
replace temp_bracket = 1 if lhw >= $min_hours_1
replace temp_bracket = 2 if lhw >= $min_hours_2
replace temp_bracket = 3 if lhw >= $min_hours_3
replace temp_bracket = 4 if lhw >= $min_hours_4 
replace temp_bracket = 5 if lhw >= $min_hours_5 
replace temp_bracket = 6 if lhw >= $min_hours_6 & lhw<. 

gen temp_lhw_dobs=0
replace temp_lhw_dobs=$hours_1 if temp_bracket == 1 
replace temp_lhw_dobs=$hours_2 if temp_bracket == 2 
replace temp_lhw_dobs=$hours_3 if temp_bracket == 3 
replace temp_lhw_dobs=$hours_4 if temp_bracket == 4 
replace temp_lhw_dobs=$hours_5 if temp_bracket == 5 
replace temp_lhw_dobs=$hours_6 if temp_bracket == 6 
bys dgn: fre temp_lhw_dobs

*------------------------------------------------------------
* Distribution of discretised hours worked, by gender
*------------------------------------------------------------
preserve

keep if inlist(temp_lhw_dobs, 10, 20, 30, 38, 45, 55) & ///
    inlist(dgn, 0, 1)

contract dgn temp_lhw_dobs
bysort dgn: egen total = total(_freq)
gen percent = 100 * _freq / total

gen bracket = .
replace bracket = 1 if temp_lhw_dobs == 10
replace bracket = 2 if temp_lhw_dobs == 20
replace bracket = 3 if temp_lhw_dobs == 30
replace bracket = 4 if temp_lhw_dobs == 38
replace bracket = 5 if temp_lhw_dobs == 45
replace bracket = 6 if temp_lhw_dobs == 55

* Women
twoway bar percent bracket if dgn == 0, ///
    barwidth(1) ///
    xlabel(1 "10" 2 "20" 3 "30" 4 "38" 5 "45" 6 "55") ///
    xscale(range(.5 6.5)) ///
    xline($graph_singles_women, lcolor(gs10) lpattern(dash)) ///
    title("Women") ///
    xtitle("Discretised weekly hours worked") ///
    ytitle("Percent") ///
    legend(off) name(lhw0, replace)

* Men
twoway bar percent bracket if dgn == 1, ///
    barwidth(1) ///
    xlabel(1 "10" 2 "20" 3 "30" 4 "38" 5 "45" 6 "55") ///
    xscale(range(.5 6.5)) ///
    title("Men") ///
    xtitle("Discretised weekly hours worked") ///
    ytitle("Percent") ///
    legend(off) name(lhw1, replace)

graph combine lhw0 lhw1, cols(2) ycommon ///
    imargin(0 0 0 0) ///
    title("Distribution of discretised hours (before reshape)")

graph export "$results_hours/lhw-discretised-by-gender.png", ///
    as(png) replace

graph drop lhw0 lhw1
restore



*-------------------------------------------------------------------------------------------
* Observed hourly wage
*-------------------------------------------------------------------------------------------

/*
Wages are winsorised (not trimmed), so no individuals are dropped and households
stay complete for UKMOD.
Percentiles are computed separately for each year (stm), weighted by dwt, using
workers with positive earnings only. Wages are nominal, so by-year percentiles
avoid pooling different price levels.
Workers with positive hours but zero/negative earnings are not winsorised
(temp_work = 0 for them later, so they have no observed wage in the Heckman).
The log hourly wage used in the Heckman (temp_lnwage) is built below from the
winsorised wage, so the same capping applies to it.

Previous approach (trimming, pooled unweighted p1/p99) deleted 1,490 observations:
    summarize temp_obs_wage if lhw > 0  -> before: N 235,505, mean 15.26, max 40258.63
                                        -> after:  N 233,150, mean 12.58, max 68.22
*/

gen double temp_obs_wage = temp_y / (lhw * 4.3) if lhw > 0

duplicates report stm idperson

count if lhw > 0 & !missing(lhw) & temp_y <= 0		// hours but no positive earnings: not winsorised

summarize temp_obs_wage if !missing(temp_obs_wage) & temp_y > 0, detail		// before

levelsof stm, local(wins_years)

* Set up file to collect the summary (one row per year)
tempname wins_post
tempfile wins_results
postfile `wins_post' str16 variable int year double(n_positive p1 p99 n_wins_low n_wins_high ///
	min_before max_before min_after max_after) using `wins_results', replace

foreach yr of local wins_years {

	// Weighted percentiles, workers with positive earnings only
	quietly summarize temp_obs_wage [aw = dwt] if !missing(temp_obs_wage) & temp_y > 0 & stm == `yr', detail
	local n_pos      = r(N)
	local wageMin    = r(p1)
	local wageMax    = r(p99)
	local min_before = r(min)
	local max_before = r(max)

	// Number of observations to be winsorised
	quietly count if temp_obs_wage < `wageMin' & !missing(temp_obs_wage) & temp_y > 0 & stm == `yr'
	local n_low = r(N)
	quietly count if temp_obs_wage > `wageMax' & !missing(temp_obs_wage) & temp_y > 0 & stm == `yr'
	local n_high = r(N)

	// Winsorise
	replace temp_obs_wage = `wageMin' if temp_obs_wage < `wageMin' & !missing(temp_obs_wage) & temp_y > 0 & stm == `yr'
	replace temp_obs_wage = `wageMax' if temp_obs_wage > `wageMax' & !missing(temp_obs_wage) & temp_y > 0 & stm == `yr'

	// Min and max after winsorisation
	quietly summarize temp_obs_wage if !missing(temp_obs_wage) & temp_y > 0 & stm == `yr'

	display "Hourly wage `yr': p1 = `wageMin', p99 = `wageMax', N bottom-coded = `n_low', N top-coded = `n_high'"

	post `wins_post' ("temp_obs_wage") (`yr') (`n_pos') (`wageMin') (`wageMax') (`n_low') (`n_high') ///
		(`min_before') (`max_before') (r(min)) (r(max))
}

summarize temp_obs_wage if !missing(temp_obs_wage) & temp_y > 0, detail		// after

* Flag top-coded wages (at the p99 cap in their year): excluded from the Heckman
* (trimming top 1%), but kept in the data for UKMOD
bys stm: egen double temp_wage_max_yr = max(temp_obs_wage) if temp_y > 0
gen byte temp_wage_topcoded = (temp_obs_wage == temp_wage_max_yr) & !missing(temp_obs_wage) & temp_y > 0
drop temp_wage_max_yr
tab stm temp_wage_topcoded

* Export winsorisation summary to Excel
postclose `wins_post'

preserve
	use `wins_results', clear
	label variable n_positive  "N workers with positive earnings"
	label variable p1          "Weighted p1 (bottom-coding threshold)"
	label variable p99         "Weighted p99 (top-coding threshold)"
	label variable n_wins_low  "N bottom-coded"
	label variable n_wins_high "N top-coded"
	list, noobs abbreviate(12)
	export excel using "${results_wi}/wage_winsorisation_by_year.xlsx", firstrow(varlabels) sheet("winsorisation", replace)
restore


*------------------------------------------------------------
* Log hourly wage
*------------------------------------------------------------

* Calculate log hourly wage
* yem: monthly employment income
* temp_lhw_dobs: discretised hours worked per week
* 4.3 = 365 / (7 * 12)
* Built from the winsorised hourly wage, keeping discretised hours:
* temp_obs_wage * lhw = temp_y / 4.3 for workers who were not winsorised, so for
* them this equals log(temp_y / (temp_lhw_dobs * 4.3)) as before; winsorised
* workers get the log wage implied by their capped earnings.
//gen temp_lnwage = log(temp_y / (temp_lhw_dobs * 4.3)) if temp_y > 0  // before winsorisation
gen temp_lnwage = log(temp_obs_wage * lhw / temp_lhw_dobs) if temp_y > 0
label variable temp_lnwage "Log hourly wage"

* Check log hourly wage by observed hours worked
summarize temp_lnwage if lhw == .
summarize temp_lnwage if lhw == 0
summarize temp_lnwage if lhw > 0 & lhw < .


*------------------------------------------------------------
* lagged wages and hours of work 
*------------------------------------------------------------	
* Set panel
xtset idperson stm

* Save original hours of work
gen temp_lhw = lhw
label variable temp_lhw "Weekly hours of work (before discretisation)"

* Lagged hours of work
gen temp_l1_lhw = L1.lhw
label variable temp_l1_lhw "Lagged weekly hours of work (before discretisation)"

fre temp_l1_lhw  // Missing values indicate no observation at t-1

*------------------------------------------------------------
* Lagged discretised hours of work
*------------------------------------------------------------

cap drop temp_l1_lhw_dobs
gen temp_l1_lhw_dobs = .

replace temp_l1_lhw_dobs = $hours_0 if temp_l1_lhw == 0

forvalues i = 1/5 {
    local j = `i' + 1

    replace temp_l1_lhw_dobs = ${hours_`i'} ///
        if temp_l1_lhw >= ${min_hours_`i'} & ///
           temp_l1_lhw <  ${min_hours_`j'}
}

replace temp_l1_lhw_dobs = $hours_6 ///
    if temp_l1_lhw >= $min_hours_6 & temp_l1_lhw < .

bysort dgn: fre temp_l1_lhw_dobs

*------------------------------------------------------------
* Lagged observed hourly wage
*------------------------------------------------------------
sort idperson stm
cap drop temp_l1_obs_wage
gen temp_l1_obs_wage = L1.temp_obs_wage
label variable temp_l1_obs_wage "Lagged observed hourly wage"

sum temp_l1_obs_wage if missing(temp_l1_lhw)
sum temp_l1_obs_wage if temp_l1_lhw == 0
sum temp_l1_obs_wage if temp_l1_lhw > 0 & temp_l1_lhw < .

*------------------------------------------------------------
* Lagged log hourly wage
*------------------------------------------------------------

cap drop temp_l1_lnwage
gen temp_l1_lnwage = L1.temp_lnwage
label variable temp_l1_lnwage "Lagged log hourly wage"

sum temp_l1_lnwage if missing(temp_l1_lhw)
sum temp_l1_lnwage if temp_l1_lhw == 0
sum temp_l1_lnwage if temp_l1_lhw > 0 & temp_l1_lhw < .


*------------------------------------------------------------
* part-time hours 
*------------------------------------------------------------	
gen pt = (lhw> 0 & lhw<.) * (lhw<= 25)
lab var pt "part-time employed (<25 hours per week)"

*------------------------------------------------------------
* participation (binary: work and not work)
*------------------------------------------------------------	
gen temp_work=1 if temp_y>0  //worker, either employed or self-employed
replace temp_work=0 if temp_y==0  //non-worder

*------------------------------------------------------------
* age squared
*------------------------------------------------------------
label variable dag "age"
	
gen temp_age2=dag^2 
label variable temp_age2 "age^2"

*------------------------------------------------------------
* household size
*------------------------------------------------------------
gen sizecount=1
bysort stm idhh:egen temp_hhsize=total(sizecount)
label variable temp_hhsize "household size"
drop sizecount 


*------------------------------------------------------------
* ethnicity 4 cat - as in regression estimates 
*------------------------------------------------------------
/*fre dot 
DEMOGRAPHIC : Other - Ethnic group
-1 missing
1 White - English/Welsh/Scottish/Northern Irish/British
2 White - Irish
3 White - Gypsy or Irish Traveller
4 Any other white background

5 Mixed - White and Black Caribbean
6 Mixed - White and Black African
7 Mixed - White and Asian
8 Any other mixed multiple ethnic background

9 Asian or Asian British - Indian
10 Asian or Asian British - Pakistani
11 Asian or Asian British - Bangladeshi
12 Chinese
13 Any other Asian/Asian British background

14 Black or Black British - African
15 Black or black British Caribbean
16 Any other black/African/Caribbean background

17 Arab
18 Any other
*/  
* definition used in regression estimates 
recode dot (1/4= 1) (9/13=2) (14/16=3) (17/18=4) (97=4) (-9/-1=4) (5/8=4) (56=4), gen (temp_dot)
lab var temp_dot "Ethnicity"
cap label define temp_dot 1 "White" 2 "Asian or Asian British" 3 "Black, Black British, Caribbean, or African" 4 "Other or missing ethnic group"
label values temp_dot temp_dot
fre temp_dot

add_partner_variables2 "temp_dot"
replace temp_dot=partner_temp_dot if dot==-1 &  (partner_temp_dot>=1 & partner_temp_dot<=3)
//(360 real changes made)

tab temp_dot, gen (temp_dot_)
lab var temp_dot_1 "White" 
lab var temp_dot_2 "Asian/Asian British"
lab var temp_dot_3 "Black/Black British"
lab var temp_dot_4 "Other/Missing"
save beforeheckman,replace


*-------------------------------------------------------------
*add variables from original UKHLS data not available in UKMOD
*-------------------------------------------------------------
*-------------------------------------------------------------
*health  
*-------------------------------------------------------------
run "${do_files}\add_UKHLS_original_vars.do" //this is a do-file that prepares extra vars from the UKHLS data and creates fiscal year id. 

use beforeheckman,clear 
fre dsw 
gen swv = dsw 

sort idperson swv 
duplicates report idperson swv  
merge 1:1 idperson swv using "temp_UKHLS_panel_extra.dta", keepusing (dhe_mcs dhe_pcs aidhrs jbstat jbhas jboff julk4wk jubgn pbnft4)

/*
    Result                           # of obs.
    -----------------------------------------
    not matched                       309,677
        from master                    35,546  (_merge==1) ==> about 4% unmatched 
        from using                    274,131  (_merge==2)

    matched                           598,988  (_merge==3)
    -----------------------------------------
*/
		
keep if _merge == 1 | _merge == 3 
drop _merge 

* SF-12 mental health (MCS)
eststo predict_dhe_mcs: reg dhe_mcs c.dag i.dgn i.stm, vce(robust)
predict dhe_mcs_prediction

gen temp_dhe_mcs = dhe_mcs
gen byte imputed_dhe_mcs = missing(dhe_mcs)
replace temp_dhe_mcs = round(dhe_mcs_prediction) if imputed_dhe_mcs

sum imputed_dhe_mcs
display "MCS imputed: " %5.2f (100*r(mean)) "%"
//MCS imputed:  5.60%

* SF-12 physical health (PCS)
eststo predict_dhe_pcs: reg dhe_pcs c.dag i.dgn i.stm, vce(robust)
predict dhe_pcs_prediction

gen temp_dhe_pcs = dhe_pcs
gen byte imputed_dhe_pcs = missing(dhe_pcs)
replace temp_dhe_pcs = round(dhe_pcs_prediction) if imputed_dhe_pcs

sum imputed_dhe_pcs
display "PCS imputed: " %5.2f (100*r(mean)) "%"
//PCS imputed:  5.60%

*create lagged health vars 
sort idperson stm 
gen temp_l1_dhe_pcs = l1.temp_dhe_pcs 
gen temp_l1_dhe_mcs = l1.temp_dhe_mcs 
lab var temp_l1_dhe_pcs "L1 Physical health score"
lab var temp_l1_dhe_mcs "L1 Mental health score"


*-------------------------------------------------------------
*care provided   
*-------------------------------------------------------------
/*aidhrs -- Hours per week spent caring 
-8 inapplicable		
-7 proxy		
-2 refusal		
-1 don't know		
1  0 - 4 hours per week		
2  5 - 9 hours per week		
3  10 - 19 hours per week		
4  20 - 34 hours per week		
5  35 - 49 hours per week		
6  50 - 99 hours per week		
7  100 or more hours per week/continuous care	
8  Varies under 20 hours	
9  Varies 20 hours or more	
97 Other	
*/
		
gen temp_aidhrs = 0
replace temp_aidhrs = 2 if (aidhrs==1)
replace temp_aidhrs = 7 if (aidhrs==2)
replace temp_aidhrs = 14.5 if (aidhrs==3)
replace temp_aidhrs = 27.5 if (aidhrs==4)
replace temp_aidhrs = 42 if (aidhrs==5)
replace temp_aidhrs = 74.5 if (aidhrs==6)
replace temp_aidhrs = 120 if (aidhrs==7)
replace temp_aidhrs = 5.48 if (aidhrs==8) //weighted average of 1 to 3
replace temp_aidhrs = 71.5 if (aidhrs==9) //weighted average of 4 to 7
fre temp_aidhrs

//cap aid hours 
gen max_possible_aidhrs = $max_lhw - lhw //subrtact work hours from max work hours (126) 
//fre max_possible_aidhrs
gen aidhrs_excess = (temp_aidhrs - max_possible_aidhrs) if temp_aidhrs > max_possible_aidhrs
//list temp_aidhrs lhw max_possible_aidhrs aidhrs_excess if aidhrs_excess <. 
count if aidhrs_excess <. 
replace temp_aidhrs = max_possible_aidhrs if temp_aidhrs > max_possible_aidhrs & temp_aidhrs <. 
assert temp_aidhrs <= max_possible_aidhrs
assert temp_aidhrs + lhw + 42 <=168 


*-------------------------------------------------------------
* Unemployment based on jbstat  
*-------------------------------------------------------------
gen temp_unemp = (jbstat==3)
replace temp_unemp = -9 if jbstat<0 | jbstat >=. 
replace temp_unemp = -9 if dag < $age_seek_employment 

lab var temp_unemp "Unemployed dummy"
fre temp_unemp 
 
*-------------------------------------------------------------
* Unemployment based on ILO definition   
*------------------------------------------------------------- 
/*The ILO definition of unemployment requires a person to meet three criteria simultaneously: 
1. Not in employment: did not work for pay or profit during the reference week.
2. Actively seeking work: took specific steps to find employment or establish a business during the previous four weeks (or one month).
3. Available for work: could start working, generally within the reference week or the following two weeks.

fre jbhas //did paid work last week
fre jboff //no work last week but has paid job
fre julk4wk //looked for work last 4 weeks
fre jubgn //able to start work within 2 weeks
*/

* ILO unemployment: basic criteria
gen unemp_ilo = .
replace unemp_ilo = 1 if jbhas==2 & jboff==2 & julk4wk==1 & jubgn==1

replace unemp_ilo = 0 if jbhas==1 | jboff==1 | (jbhas==2 & jboff==2 & julk4wk==2) ///
    | (jbhas==2 & jboff==2 & julk4wk==1 & jubgn==2)
fre unemp_ilo 

*check if in receipt of unemployment benefits  
/*pbnft4 -- Income types received: Job Seekers Allowance (Unemployment) and/or Income Suppor
*/
gen unempben1 = (pbnft4 == 1) if !missing(pbnft4)
fre unempben1
*second check: unemployment benefit income based on ficode (income is computed in 01_prepare_ukhls_pooled_data)
gen unempben2 = (bunct > 0) 
fre unempben2

* Combined unemployment indicator 
gen temp_unemp01 = (unemp_ilo == 1 | unempben1 == 1 | unempben2 == 1)
replace temp_unemp01 = -9 if dag < $age_seek_employment 
label var temp_unemp01 "Unemployed (ILO or receives JSA)"
fre temp_unemp01

fre temp_unemp temp_unemp01
tab temp_unemp temp_unemp01, m
tab temp_unemp temp_unemp01, r nof

drop unemp_ilo unempben1 unempben2 jbstat jbhas jboff julk4wk jubgn pbnft4

*create lagged unemployment vars 
sort idperson stm 
gen temp_l1_unemp01 = l1.temp_unemp01
lab var temp_l1_unemp01 "L1 Unemployed (ILO)"

*-------------------------------------------------------------
*time trend 
*-------------------------------------------------------------
replace stm = stm - 2000
save beforeheckman,replace

import excel "${time_series_factor}", ///
sheet("UK_wage_growth") firstrow clear // Import real wage growth rates
rename Year stm
rename Value real_wage_growth
replace stm = stm - 2000
sum real_wage_growth if stm == 15
gen base = r(mean)
replace real_wage_growth = real_wage_growth / base // Note: switching from 100 base to 1 base as that's what happens in the simulation when rebasing indices
lab var real_wage_growth "real wage growth (2015=1)"
drop base
save growth_rates, replace

use beforeheckman, clear 
merge m:1 stm using "growth_rates", keep(3) nogen keepusing(real_wage_growth)

save beforeheckman, replace  


*=======================================================================
*           Target samples classification
*           
*=======================================================================
*keep working age people only (aged 16-75) ==> currently upper bound is not used =set to 110 years
gen temp_workage=(dag>=$age_seek_employment & dag <= $age_force_retire)  
count if temp_workage==1 

fre les

* Student dummy  
gen temp_student=0 
replace temp_student=1 if (les==6) //dummy of being a student 
replace temp_student=1 if (les==0 & dag<${age_max_dep_child}) //dummy of being a student 
label variable temp_student "1(student (self-defined))"

* Pensioner dummy 
gen temp_pensioner1=0 
replace temp_pensioner1=1 if les==4 //dummy of being a pensioner  

gen temp_pensioner2=0 
replace temp_pensioner2=1 if ypp>0 //private pension 
replace temp_pensioner2=1 if boact00>0 // State pension
replace temp_pensioner2=1 if boactcm>0 //Occupational Pension 
replace temp_pensioner2=1 if boawr>0 //War pension 
replace temp_pensioner2=1 if bsuwd>0 //Widow's pension 

label variable temp_pensioner1 "1(Pensioner (self-defined))"
label variable temp_pensioner2 "1(Pensioner (has pension income))"

tab2 temp_pensioner1 temp_pensioner2
tab2 temp_pensioner1 temp_pensioner2, nof r

* Disability dummy 
//this is analogous to dlltsd in initial populations 
gen temp_disabled1 = 0 
replace temp_disabled1 = 1 if les==8

//this is analogous to dlltsd01 in initial populations 
gen temp_disabled2 = 0 
* add individuals receiving any of the specified benefits
replace temp_disabled2 = 1 if bdioa>0  //Attendance allowance
replace temp_disabled2 = 1 if bdisc>0  //Disability living allowance
*replace temp_disabled2 = 1 if bdimb>0 //Disability living (mobility) allowance ==> included in bdisc  
replace temp_disabled2 = 1 if bdiscwa>0 //PIP living allowance 
*replace temp_disabled2 = 1 if bdimbwa>0 // PIP mobility ==> included in PIP 
replace temp_disabled2 = 1 if bdict01>0  //Incapacity Benefit 2021 
replace temp_disabled2 = 1 if bdict02>0  //Contributory ESA 2021
replace temp_disabled2 = 1 if bdiwi>0  //Industrial injuries pension 
replace temp_disabled2 = 1 if bdisv>0  //Severe disablement allowance
replace temp_disabled2 = 1 if les==8

lab var temp_disabled1 "Disabled (self-defined)"
lab var temp_disabled2 "Disabled (self-defined or on benefits)"

tab2 temp_disabled1 temp_disabled2
tab2 temp_disabled1 temp_disabled2, nof r
/*
* Output descriptives 
levelsof stm, local(stmvals)
local first = 1

foreach s of local stmvals {

    * --- denominator: working-age ---
    count if stm==`s' & temp_workage==1
    scalar N_workage = r(N)

    * --- temp_disabled1 ---
    count if stm==`s' & temp_disabled1==1 & temp_workage==1
    scalar N_dis1 = r(N)
    scalar P_dis1_workage = cond(N_workage>0, 100 * N_dis1 / N_workage, .)

    count if stm==`s' & temp_disabled1==1 & lhw>0 & temp_workage==1
    scalar N1_work = r(N)
    scalar P1 = cond(N_dis1>0, 100 * N1_work / N_dis1, .)

	count if stm==`s' & temp_disabled1==1 & lhw>0 & lhw<36 & temp_workage==1
    scalar N12_work = r(N)
    scalar P12 = cond(N_dis1>0, 100 * N12_work / N_dis1, .)

    summarize lhw if stm==`s' & temp_disabled1==1 & lhw>0 & temp_workage==1, meanonly
    scalar M1 = r(mean)
		
    * --- temp_disabled2 ---
    count if stm==`s' & temp_disabled2==1 & temp_workage==1
    scalar N_dis2 = r(N)
    scalar P_dis2_workage = cond(N_workage>0, 100 * N_dis2 / N_workage, .)

    count if stm==`s' & temp_disabled2==1 & lhw>0 & temp_workage==1
    scalar N2_work = r(N)
    scalar P2 = cond(N_dis2>0, 100 * N2_work / N_dis2, .)
	
	count if stm==`s' & temp_disabled2==1 & (lhw>0 & lhw<36) & temp_workage==1
    scalar N22_work = r(N)
    scalar P22 = cond(N_dis2>0, 100 * N22_work / N_dis2, .)

    summarize lhw if stm==`s' & temp_disabled2==1 & lhw>0 & temp_workage==1, meanonly
    scalar M2 = r(mean)

    * --- combine into one row ---
    matrix row = (`s', P_dis1_workage, P1, P12, M1, P_dis2_workage, P2, P22, M2)

    * --- create or append ---
    if `first' {
        matrix results = row
        local first = 0
    }
    else {
        matrix results = (results \ row)
    }
}

matrix colnames results = stm pct_dis1_workage pct_dis1_work pct_dis1_work_parttime mean_lhw_dis1 pct_dis2_workage pct_dis2_work pct_dis2_work_parttime mean_lhw_dis2
matrix list results

* Export to Excel
putexcel set "$results/disabled_lhw_stats.xlsx", replace
putexcel A1=matrix(results), names
putexcel B1=("Year") C1=("Share of work-age (narrow definition)") D1=("Share of disabled in work") ///
    E1=("Share of disaboled in part-time work") F1=("Mean work hours") G1=("Share of work-age (wide definition)") ///
    H1=("Share in work dis2") I1=("Share part-time dis2") J1=("Mean hours (dis2)")
putexcel B2=matrix(results)
*/

*============================================================

//@@@ DATA FILTER -"singles" @@@
********************************************************************************
add_partner_variables2 "les temp_workage dag temp_unemp01" 

gen temp_p_workage=(partner_temp_workage==1) //dummy of having a partner of working age 

gen temp_p_student=(partner_les==6 | (partner_les==0 & partner_dag<${age_max_dep_child}) ) //dummy of having a student partner. Update: include aged<17 who have les==0
label variable temp_p_student "1(with a student partner)"

gen temp_p_unemp01=(partner_temp_unemp01==1) //dummy of having a partner who is unemployed 
label variable temp_p_unemp01 "1(with unemployed partner (ILO))"

drop partner_les partner_temp_workage partner_dag partner_temp_unemp01

/*--------------------------------------------------------------------------------------------------------------------------
* Inclusion in the "singles" sample: 
- single member in the household 
- working age 
- not student (les!=6)
- not unemployed (temp_unemp01!=1) ==> updated 27 Oct 2026
- not sick or disabled (les!=8) ==> updated 6 Feb 2026 ==> keep disabled in sample  
- not pensioner (les!=4)  ==> updated 27 Oct 2026 ==> keep pensioners in sample  

* Note: temp_singles includes two mutually exclulsive groups: temp_singles_indep and temp_singles_dep
*--------------------------------------------------------------------------------------------------------------------------*/
/*
gen byte temp_singles = ( (idpartner==0|(idpartner>0&(temp_p_student==1|temp_p_sick_dis==1|temp_p_workage==0|temp_p_pensioner==1)) ) ///
& temp_workage==1  & les !=6 & les !=8 & les !=4)  //dummy of target sample
gen byte temp_singles = ( (idpartner==0|(idpartner>0 &(temp_p_student==1|temp_p_workage==0|temp_p_pensioner==1)) ) ///
& temp_workage==1  & les !=6 & les !=4)  //dummy of target sample
*/
gen byte temp_singles = ( (idpartner==0|(idpartner>0 &(temp_p_workage==0 | temp_p_student==1 | temp_p_unemp01==1)) ) ///
& temp_workage==1  & temp_student!=1 & temp_unemp01!=1)  //dummy of target sample

label variable temp_singles "flag: Heckman sample (singles, working age, not student, not unemployed)"
tab les temp_singles
qui count if temp_singles==1

noi di in y "Target sample singles: number of observations, i.e  singles of working age, not student, not unemployed: " r(N)  //Notice they can be of any marital status

/*Note that here the definition of "singles" is either those with no partners (not the same as marital status),
 or with a partner who is not labour supply flexible*/
tab2 les temp_singles
tab2 dms temp_singles 
tab2 partnered temp_singles
 

/*--------------------------------------------------------------------------------------------------------------------------
* Inclusion in the "singles_indep" sample: 
- single member in the household 
- working age
- not student (les!=6)
- not unemployed (temp_unemp01!=1) ==> updated 27 Oct 2026

- not sick or disabled (les!=8) ==> updated 6 Feb 2026 ==> keep disabled in sample  
- not pensioner (les!=4) ==> updated 27 Oct 2026 ==> keep pensioners in sample  
*
*--------------------------------------------------------------------------------------------------------------------------*/
/*cap gen temp_singles_indep=(idpartner==0 & temp_workage == 1  & les != 6 & les != 8 & les != 4) 
gen temp_singles_indep=(idpartner==0 & temp_workage == 1  & les != 6 & les != 4)*/
gen temp_singles_indep=(idpartner==0 & temp_workage == 1  & temp_student!=1  & temp_unemp01!=1)

label variable temp_singles_indep "flag: Heckman sample (independent singles, working age, not student, not unemployed)"
count if temp_singles_indep==1 

bys temp_singles_indep: fre temp_lhw_dobs
bys temp_singles_indep: fre les 
bys temp_singles_indep: fre lhw 
tab2 partnered temp_singles_indep
tab2 dms temp_singles_indep 

duplicates report stm idperson  //count how many unique individuals there are

/*--------------------------------------------------------------------------------------------------------------------------
* Inclusion in the "singles_dep" sample: 
- within work age 
- not student (les!=6) 
- not unemployed (temp_unemp01!=1) ==> updated 27 Oct 2026
- with a partner who is student or out of working age or unemployed ==> updated 6 Feb 2026   

- not sick or disabled (les!=8)==> updated 6 Feb 2026 ==> keep disabled in sample 
- not pensioner (les!=4)==> updated 27 Oct 2026 ==> keep pensioners in sample  
* 
*--------------------------------------------------------------------------------------------------------------------------*/
/* gen temp_singles_dep=(idpartner>0&(temp_p_student==1|temp_p_sick_dis==1|temp_p_workage==0|temp_p_pensioner==1) & temp_workage == 1  & les != 6 & les != 8 & les != 4)  //update 16/2/2021
gen temp_singles_dep=(idpartner>0&(temp_p_student==1|temp_p_workage==0|temp_p_pensioner==1) & temp_workage == 1  & les != 6 & les != 4)  
*/
gen temp_singles_dep=(idpartner>0 & (temp_p_workage==0 | temp_p_student==1 | temp_p_unemp01==1) & temp_workage == 1  & temp_student!=1  & temp_unemp01!=1)  

label variable temp_singles "flag: Heckman sample (singles with non-flexible partner, working age, not student, not unemployed)"
count if temp_singles_dep==1  

tab les if temp_singles_dep==1
tab dms	if temp_singles_dep==1

//double check temp_singles includes two mutually exclulsive groups: temp_singles_indep and temp_singles_dep
assert temp_singles==temp_singles_indep+temp_singles_dep


//@@@ DATA FILTER -"couples" @@@
/*--------------------------------------------------------------------------------------------------------------------------
* Inclusion in the sample: 
- individuals in couples with both partners at working age, 
- not student (les!=6),  
- not unemployed (temp_unemp01!=1) ==> updated 27 Oct 2026

- not sick or disabled (les!=8)==> updated 6 Feb 2026 ==> keep disabled in sample 
- not pensioner (les!=4)==> updated 27 Oct 2026 ==> keep pensioners in sample  
* (Both partners are flexible in labour supply)
*--------------------------------------------------------------------------------------------------------------------------*/
/*gen byte temp_couples = (idpartner>0 & temp_p_student==0 & temp_p_sick_dis==0 & temp_p_workage==1 &temp_p_pensioner==0 & temp_workage == 1  & les != 6 & les != 8& les != 4)  //dummy of target sample for "couples"
gen byte temp_couples = (idpartner>0 & temp_p_student==0 & temp_p_workage==1 & temp_p_pensioner==0) & (temp_workage == 1 & les != 6 & les != 4)  
*/
gen byte temp_couples = (idpartner>0 & temp_p_workage==1 & temp_p_student!=1 & temp_p_unemp01!=1) & (temp_workage == 1 & temp_student!=1 & temp_unemp01!=1)  

label variable temp_couples "flag: Heckman sample (couples, working age, not student, not unempployed)"
count if temp_couple==1 

tab les temp_couples
qui count if temp_couples==1

noi di in y "Target sample couples: number of observations, i.e  couples at working age, not student, not unemployed: " r(N)  //Notice they can be of any marital status

tab2 les temp_couples
tab2 dms temp_couples


//@@@ DATA FILTER -"not_flexible" @@@
gen temp_not_flexible=(temp_singles==0 & temp_couples==0)

tab lhw if temp_not_flexible==1
assert temp_singles+temp_couples+temp_not_flexible==1  //check the 3 categories are exclusive
save beforeheckman,replace


*------------------------------------------------------------
* Heckman wage equations for male and female, respectively
*------------------------------------------------------------	
use beforeheckman,clear

* Estimation sample: only individuals also observed in the previous year, so that
* "not previously working" means observed last year without a wage (as in
* regression_estimates\do\08_reg_wages.do).
* Note: this is already implied by the lagged health covariates (temp_l1_dhe_pcs/mcs
* are missing if not observed last year); the flag makes the restriction explicit.
* It is applied in the heckman if-conditions only, so wages are still predicted for everyone.
xtset idperson stm
cap drop observed_l1
gen observed_l1 = !missing(L1.stm)
fre observed_l1

* Flag to distinguish the two samples
cap drop previouslyWorking
gen previouslyWorking = (temp_l1_lnwage != .)
fre previouslyWorking

/*
 fre previouslyWorking

previouslyWorking
-----------------------------------------------------------
              |      Freq.    Percent      Valid       Cum.
--------------+--------------------------------------------
Valid   0     |     469947      72.03      72.03      72.03
        1     |     182493      27.97      27.97     100.00
        Total |     652440     100.00     100.00           
-----------------------------------------------------------
      
*/
bys previouslyWorking: fre temp_l1_lhw 
bys previouslyWorking: sum temp_l1_obs_wage 
bys previouslyWorking: sum temp_l1_lnwage

*************************************************************************************************************
*** 1) Heckman estimated on the sub-sample of individuals who were not observed working in previous period. 
****   Wage equation does not control for lagged wage
*************************************************************************************************************
//Note that the wage regression used as input by Simpaths also includes parental education
//dlltsd is omitted - too few cases in general 
//ded is omitted - too few people who are still in education have wages 
//add interactions of education with age 
gen temp_int_dehM_dag = temp_d_deh_M*dag 
gen temp_int_dehL_dag = temp_d_deh_L*dag 
lab var temp_int_dehM_dag "medium education*age"
lab var temp_int_dehL_dag "low education*age"

foreach gender in 0 1{ //loop for women and men 
*local gender=0 //for debugging
capture drop temp_lnw_`gender'_nw 
capture drop temp_heckman_`gender'_nw
capture drop temp_u_`gender'_nw
capture drop temp_wage_`gender'_nw

#delimit ;
local covariates 
dag 
temp_age2 
temp_d_deh_M 
temp_d_deh_L 
temp_int_dehM_dag 
temp_int_dehL_dag 
temp_l1_dhe_pcs 
temp_l1_dhe_mcs 
temp_disabled2 
temp_dot_2 
temp_dot_3 
temp_dot_4 
pt 
real_wage_growth 
temp_region1 
temp_region2 
temp_region3 
temp_region4 
temp_region5 
temp_region6 
temp_region8 
temp_region9 
temp_region10 
temp_region11 
temp_region12
	;
#delimit cr // cr stands for carriage return

#delimit ;
local  selection 
dag 
temp_age2 
temp_d_deh_M 
temp_d_deh_L 
temp_int_dehM_dag 
temp_int_dehL_dag  
temp_l1_dhe_pcs 
temp_l1_dhe_mcs 
temp_disabled2 
temp_dot_2 
temp_dot_3 
temp_dot_4 
temp_single 
temp_pre_partnered 
temp_n_ch 
temp_d_ch2 
real_wage_growth 
temp_region1 
temp_region2 
temp_region3 
temp_region4 
temp_region5 
temp_region6 
temp_region8 
temp_region9 
temp_region10 
temp_region11 
temp_region12
	;
#delimit cr // cr stands for carriage return

heckman temp_lnwage `covariates' if dgn==`gender' & temp_not_flexible==0 & previouslyWorking==0 & observed_l1==1 & temp_wage_topcoded==0,	///
select(`selection')  twostep


* Save estimated part-time coefficient
scalar ptcoef_`gender'_nw = _b[pt]

****************
*output tables *
****************
version 13																

matrix results = r(table)
matrix results = results[1..6,1...]'   //extract the first six rows of results, and then transpose results
if (`gender' == 0){
putexcel set "$results_wi/uk_wage", sheet("female wage_nw") replace
}
else{
putexcel set "$results_wi/uk_wage", sheet("male wage_nw") modify
}
*putexcel set uk_gender`gender'_wages, replace
putexcel A3 = matrix(results, names) //names nformat(number_d2)  //write estimates in Excel from cell A3 (Stata 13)
//putexcel A3 = matrix(results), names nformat(number_d2)  //write in Excel from cell A3 (Stata 15)
putexcel A45=("sigma")
putexcel B45=(e(sigma))

putexcel A46=("rho")
putexcel B46=(e(rho))

//predicted log wage
//predict temp_lnw_`gender'_nw, ycon     //predict logwage (ycon option: expected value of the dependent variable conditional on the dependent variable being observed)
* Predict baseline log wage with pt=0
tempvar pt_original
gen `pt_original' = pt
replace pt = 0
predict temp_lnw_`gender'_nw, ycon
replace pt = `pt_original'
drop `pt_original'

gen temp_heckman_`gender'_nw=( e(sample)==1)
			                    
sum temp_lnwage temp_lnw_`gender'_nw if e(sample) & temp_lnwage != . // RMK: average predicted on observed only 
sum temp_lnwage temp_lnw_`gender'_nw if e(sample) // RMK: average predicted on all 
			                    
gen double temp_u_`gender'_nw = temp_lnwage - temp_lnw_`gender'_nw if e(sample)
sum temp_u_`gender'_nw

putexcel A47=("RMSE of wage eqn")  
putexcel B47=(r(sd))  //sd of the residuals of wage eqn

global heckmanwage "`covariates'"
global heckmanselection "`selection'"

macro list heckmanwage
//display labels for covariates of wage eqn & label for the dependent variable temp_lnwage (log(hourly wage))
global n_wagevars: word count $heckmanwage   //count the number of vars in list $heckmanwage

local row = 4
foreach x of varlist $heckmanwage{
describe `x'
local varlabel : var label `x'
putexcel B`row' = ("`varlabel'")
describe temp_lnwage
local ylabel: var label temp_lnwage
putexcel A`row' = ("`ylabel'")
local row = `row'+1
}
//for _cons
describe temp_lnwage
local ylabel: var label temp_lnwage
local n_wagevars=4+$n_wagevars
putexcel A`n_wagevars'= ("`ylabel'")


//display labels for covariates of selection eqn
macro list heckmanselection
local row = 4+$n_wagevars+1  //"+1" because need to leave a cell for _cons for the wage eqn
foreach x of varlist $heckmanselection {
describe `x'
local varlabel : var label `x'
putexcel B`row' = ("`varlabel'")

local row = `row'+1
}

//put in variance-covariance matrix of heckman
matrix results=e(V)
if (`gender' == 0){
putexcel set "$results_wi/uk_wage_eV", sheet("female wage e(V)_nw") replace
}
else{
putexcel set "$results_wi/uk_wage_eV", sheet("male wage e(V)_nw") modify
}
putexcel A3 = matrix(results, names) //names nformat(number_d2)  //write e(V) in Excel from cell A3 (Stata 13)

//display labels for e(V) matrix 
//Labels on the Excel rows (for e(V))
//-labels of covariates for wage eqn
local row = 5
foreach x of varlist $heckmanwage {
describe `x'
local varlabel : var label `x'
putexcel B`row' = ("`varlabel'")
local ylabel: var label temp_lnwage
putexcel A`row' = ("`ylabel'")
local row = `row'+1
}
//-(put the label of "temp_lnwage" for _cons in wage eqn)
local ylabel: var label temp_lnwage
local row=5+$n_wagevars
putexcel A`row'= ("`ylabel'")

//-labels of covariates for selection eqn
local row = 5+$n_wagevars+1  //"+1" because need to leave a cell for _cons for the wage eqn
foreach x of varlist $heckmanselection {
describe `x'
local varlabel : var label `x'
putexcel B`row' = ("`varlabel'")
local row = `row'+1
}

//Labels on the Excel columns (for e(V))
//-labels of covariates for wage eqn

local col=3
foreach x of varlist $heckmanwage {
describe `x'
local varlabel : var label `x'
excelcol `col'   //Convert a column index into a name of an Excel column (e.g. 3->C)
local colname `r(column)'    //`colname'is now the name of Excel column
putexcel B`row' = ("`varlabel'")
local ylabel: var label temp_lnwage
putexcel `colname'3 = ("`ylabel'")
putexcel `colname'4 = ("`varlabel'")
local col = `col'+1
}
//-(put the label of "temp_lnwage" for _cons in wage eqn)
local ylabel: var label temp_lnwage
local col=3+$n_wagevars
excelcol `col'   //Convert a column index into a name of an Excel column (e.g. 3->C)
local colname `r(column)'    //`colname'is now the name of Excel column
putexcel `colname'3= ("`ylabel'")
//-labels of covariates for selection eqn

local col=3+$n_wagevars+1  //"+1" because need to leave a cell for _cons for the wage eqn
foreach x of varlist $heckmanselection {
describe `x'
local varlabel : var label `x'
excelcol `col'   //Convert a column index into a name of an Excel column (e.g. 3->C)
local colname `r(column)'    //`colname'is now the name of Excel column
putexcel `colname'4 = ("`varlabel'")
local col = `col'+1
}
//for e(v) matrix row, put "_cons" as the last covariate for selection eqn (strangely, without this, the last covariate label will be the last covariate of the wage eqn, in this case "Northern Ireland". this does not happen in column labels)
//Also strangely, the following commands do not work if I put them before displaying labels for e(V) columns
if (`gender' == 0){
putexcel set "$results_wi/uk_wage_eV", sheet("female wage e(V)_nw") modify 
}
else{
putexcel set "$results_wi/uk_wage_eV", sheet("male wage e(V)_nw") modify
}
global n_selectionvars: word count $heckmanselection   //count the number of vars in list $heckmanselection
local n_selectionvars=5+$n_wagevars+1+$n_selectionvars
putexcel B`n_selectionvars'= ("_cons")
estimates save "$results_wi/heckman_`gender'_nw",replace  //to save .ster files


eststo heckman_`gender'_nw
//esttab heckman_`gender' using s_heckman_`gender'.csv, replace  label cells(b(fmt(20)) t(par fmt(2))) plain   //for simulation (plain, including all digits)
esttab heckman_`gender'_nw using "$results_wi/heckman_`gender'_nw.csv", replace label cells(b(star fmt(a3)) t(par fmt(2)))  //for writing (including at least three non-zero digits)

*anti-log transformation
//	gen double temp_u_`gender' = temp_lnwage - temp_lnw_`gender' if e(sample)  //this line was moved forward when entering Excel of RMSE
sum temp_u_`gender'_nw

gen temp_wage_`gender'_nw = exp(temp_lnw_`gender'_nw + rnormal(0,r(sd)))  // to avoid retransformation bias

//R^2
predict temp_lnw2_`gender'_nw if e(sample), ycon
corr temp_lnwage temp_lnw2_`gender'_nw if e(sample)
putexcel A48=("R^2")  
putexcel B48=(r(rho)^2)  //R^2 of wage eqn
gen temp_R2_lnwage_`gender'_nw=r(rho)^2  //store this variable for writing to tex later

estadd scalar R2=temp_R2_lnwage_`gender'_nw

}

//esttab heckman_0 heckman_1 using heckman_01.csv, replace label cells(b(star fmt(a3)) t(par fmt(2)))  //for writing (including at least three non-zero digits)
esttab  heckman_1_nw heckman_0_nw using "$results_wi/heckman_10_nw.tex", replace label cells(b(star fmt(3))) stats(R2 N) nonumbers mtitles("Men" "Women") ///
collabels(none) ///
title(Determinants of hourly wages, not previously working men and women aged 16-75. Source: UKMOD-UKHLS panel data 2010-2019 ///
\label{tab:wage-MF}) ///
addnote("*** Results significant at 0.1\%, ** 1\%, * 5\%.") //for writing tex including female and male(including at least three non-zero digits)

esttab  heckman_1_nw heckman_0_nw using "$results_wi/heckman_10_nw.csv", replace label cells(b(star fmt(3))) stats(R2 N) nonumbers mtitles("Men" "Women") ///
title(Determinants of hourly wages, not previously working men and women aged 16-75. Source: UKMOD-UKHLS panel data 2010-2019 ///
\label{tab:wage-MF}) ///
collabels(none) ///
addnote("*** Results significant at 0.1\%, ** 1\%, * 5\%.") //for writing csv including female and male(including at least three non-zero digits)

gen temp_heckman_nw =temp_heckman_0_nw  & previouslyWorking==0 //dummy of being included in the Heckman sample for not previosuly working female
replace temp_heckman_nw=temp_heckman_1_nw if dgn==1 & previouslyWorking==0  //dummy of being included in the Heckman sample for not previously working male


********************************************************************************************************
*** 2) Heckman estimated on the sub-sample of individuals who were observed working in previous period. 
***    Wage equation controls for lagged wage
********************************************************************************************************
foreach gender in 0 1{ //loop for women and men 
*local gender=0 //for debugging
capture drop temp_lnw_`gender'_w 
capture drop temp_heckman_`gender'_w
capture drop temp_u_`gender'_w
capture drop temp_wage_`gender'_w

#delimit ;
local covariates 
temp_l1_lnwage 
dag temp_age2 
temp_d_deh_M 
temp_d_deh_L 
temp_int_dehM_dag 
temp_int_dehL_dag 
temp_l1_dhe_pcs 
temp_l1_dhe_mcs 
temp_disabled2 
temp_dot_2 
temp_dot_3 
temp_dot_4 
pt 
real_wage_growth 
temp_region1 
temp_region2 
temp_region3 
temp_region4 
temp_region5 
temp_region6 
temp_region8 
temp_region9 
temp_region10 
temp_region11 
temp_region12
	;
#delimit cr // cr stands for carriage return

#delimit ;
local  selection 
dag 
temp_age2 
temp_d_deh_M 
temp_d_deh_L 
temp_int_dehM_dag
temp_int_dehL_dag 
temp_dhe_pcs 
temp_dhe_mcs 
temp_l1_dhe_pcs 
temp_l1_dhe_mcs 
temp_disabled2 
temp_dot_2 
temp_dot_3 
temp_dot_4 
temp_single 
temp_pre_partnered 
temp_n_ch 
temp_d_ch2 
real_wage_growth 
temp_region1 
temp_region2 
temp_region3 
temp_region4 
temp_region5 
temp_region6 
temp_region8 
temp_region9 
temp_region10 
temp_region11 
temp_region12
	;
#delimit cr // cr stands for carriage return

heckman temp_lnwage `covariates' if dgn==`gender' & temp_not_flexible==0 & previouslyWorking==1 & observed_l1==1 & temp_wage_topcoded==0,	///
select(`selection')  twostep

* Save estimated part-time coefficient
scalar ptcoef_`gender'_w = _b[pt]

****************
*output tables *
****************
version 13																

matrix results = r(table)
matrix results = results[1..6,1...]'   //extract the first six rows of results, and then transpose results
if (`gender' == 0){
putexcel set "$results_wi/uk_wage", sheet("female wage_w") modify
}
else{
putexcel set "$results_wi/uk_wage", sheet("male wage_w") modify
}
*putexcel set uk_gender`gender'_wages, replace
putexcel A3 = matrix(results, names) //names nformat(number_d2)  //write estimates in Excel from cell A3 (Stata 13)
//putexcel A3 = matrix(results), names nformat(number_d2)  //write in Excel from cell A3 (Stata 15)
putexcel A45=("sigma")
putexcel B45=(e(sigma))

putexcel A46=("rho")
putexcel B46=(e(rho))

//predicted log wage
//predict temp_lnw_`gender'_w, ycon     //predict logwage (ycon option: expected value of the dependent variable conditional on the dependent variable being observed)
* Predict baseline log wage, setting pt=0 for everyone
// Predict baseline log wage with pt=0
tempvar pt_original
gen `pt_original' = pt
replace pt = 0
predict temp_lnw_`gender'_w, ycon
replace pt = `pt_original'
drop `pt_original'

gen temp_heckman_`gender'_w=( e(sample)==1)
			                    
sum temp_lnwage temp_lnw_`gender'_w if e(sample) & temp_lnwage != . // RMK: average predicted on observed only 
sum temp_lnwage temp_lnw_`gender'_w if e(sample) // RMK: average predicted on all 
			                    
gen double temp_u_`gender'_w = temp_lnwage - temp_lnw_`gender'_w if e(sample)
sum temp_u_`gender'_w

putexcel A47=("RMSE of wage eqn")  
putexcel B47=(r(sd))  //sd of the residuals of wage eqn

global heckmanwage "`covariates'"
global heckmanselection "`selection'"

macro list heckmanwage
//display labels for covariates of wage eqn & label for the dependent variable temp_lnwage (log(hourly wage))
global n_wagevars: word count $heckmanwage   //count the number of vars in list $heckmanwage

local row = 4
foreach x of varlist $heckmanwage{
describe `x'
local varlabel : var label `x'
putexcel B`row' = ("`varlabel'")
describe temp_lnwage
local ylabel: var label temp_lnwage
putexcel A`row' = ("`ylabel'")
local row = `row'+1
}
//for _cons
describe temp_lnwage
local ylabel: var label temp_lnwage
local n_wagevars=4+$n_wagevars
putexcel A`n_wagevars'= ("`ylabel'")


//display labels for covariates of selection eqn
macro list heckmanselection
local row = 4+$n_wagevars+1  //"+1" because need to leave a cell for _cons for the wage eqn
foreach x of varlist $heckmanselection {
describe `x'
local varlabel : var label `x'
putexcel B`row' = ("`varlabel'")

local row = `row'+1
}


//put in variance-covariance matrix of heckman
matrix results=e(V)
if (`gender' == 0){
putexcel set "$results_wi/uk_wage_eV", sheet("female wage e(V)_w") modify
}
else{
putexcel set "$results_wi/uk_wage_eV", sheet("male wage e(V)_w") modify
}
putexcel A3 = matrix(results, names) //names nformat(number_d2)  //write e(V) in Excel from cell A3 (Stata 13)

//display labels for e(V) matrix 
//Labels on the Excel rows (for e(V))
//-labels of covariates for wage eqn
local row = 5
foreach x of varlist $heckmanwage {
describe `x'
local varlabel : var label `x'
putexcel B`row' = ("`varlabel'")
local ylabel: var label temp_lnwage
putexcel A`row' = ("`ylabel'")
local row = `row'+1
}
//-(put the label of "temp_lnwage" for _cons in wage eqn)
local ylabel: var label temp_lnwage
local row=5+$n_wagevars
putexcel A`row'= ("`ylabel'")

//-labels of covariates for selection eqn
local row = 5+$n_wagevars+1  //"+1" because need to leave a cell for _cons for the wage eqn
foreach x of varlist $heckmanselection {
describe `x'
local varlabel : var label `x'
putexcel B`row' = ("`varlabel'")
local row = `row'+1
}

//Labels on the Excel columns (for e(V))
//-labels of covariates for wage eqn

local col=3
foreach x of varlist $heckmanwage {
describe `x'
local varlabel : var label `x'
excelcol `col'   //Convert a column index into a name of an Excel column (e.g. 3->C)
local colname `r(column)'    //`colname'is now the name of Excel column
putexcel B`row' = ("`varlabel'")
local ylabel: var label temp_lnwage
putexcel `colname'3 = ("`ylabel'")
putexcel `colname'4 = ("`varlabel'")
local col = `col'+1
}
//-(put the label of "temp_lnwage" for _cons in wage eqn)
local ylabel: var label temp_lnwage
local col=3+$n_wagevars
excelcol `col'   //Convert a column index into a name of an Excel column (e.g. 3->C)
local colname `r(column)'    //`colname'is now the name of Excel column
putexcel `colname'3= ("`ylabel'")
//-labels of covariates for selection eqn

local col=3+$n_wagevars+1  //"+1" because need to leave a cell for _cons for the wage eqn
foreach x of varlist $heckmanselection {
describe `x'
local varlabel : var label `x'
excelcol `col'   //Convert a column index into a name of an Excel column (e.g. 3->C)
local colname `r(column)'    //`colname'is now the name of Excel column
putexcel `colname'4 = ("`varlabel'")
local col = `col'+1
}
//for e(v) matrix row, put "_cons" as the last covariate for selection eqn (strangely, without this, the last covariate label will be the last covariate of the wage eqn, in this case "Northern Ireland". this does not happen in column labels)
//Also strangely, the following commands do not work if I put them before displaying labels for e(V) columns
if (`gender' == 0){
putexcel set "$results_wi/uk_wage_eV", sheet("female wage e(V)_w") modify
}
else{
putexcel set "$results_wi/uk_wage_eV", sheet("male wage e(V)_w") modify
}
global n_selectionvars: word count $heckmanselection   //count the number of vars in list $heckmanselection
local n_selectionvars=5+$n_wagevars+1+$n_selectionvars
putexcel B`n_selectionvars'= ("_cons")
estimates save "$results_wi/heckman_`gender'_w",replace  //to save .ster files


eststo heckman_`gender'_w
//esttab heckman_`gender' using s_heckman_`gender'.csv, replace  label cells(b(fmt(20)) t(par fmt(2))) plain   //for simulation (plain, including all digits)
esttab heckman_`gender'_w using "$results_wi/heckman_`gender'_w.csv", replace label cells(b(star fmt(a3)) t(par fmt(2)))  //for writing (including at least three non-zero digits)

*anti-log transformation
//	gen double temp_u_`gender' = temp_lnwage - temp_lnw_`gender' if e(sample)  //this line was moved forward when entering Excel of RMSE
sum temp_u_`gender'_w

gen temp_wage_`gender'_w = exp(temp_lnw_`gender'_w + rnormal(0,r(sd)))  // to avoid retransformation bias

//R^2
predict temp_lnw2_`gender'_w if e(sample), ycon
corr temp_lnwage temp_lnw2_`gender'_w if e(sample)
putexcel A48=("R^2")  
putexcel B48=(r(rho)^2)  //R^2 of wage eqn
gen temp_R2_lnwage_`gender'_w=r(rho)^2  //store this variable for writing to tex later

estadd scalar R2=temp_R2_lnwage_`gender'_w

}

//esttab heckman_0 heckman_1 using heckman_01.csv, replace label cells(b(star fmt(a3)) t(par fmt(2)))  //for writing (including at least three non-zero digits)
esttab  heckman_1_w heckman_0_w using "$results_wi/heckman_10_w.tex", replace label cells(b(star fmt(3))) stats(R2 N) nonumbers mtitles("Men" "Women") ///
collabels(none) ///
title(Determinants of hourly wages, previously working men and women aged 16-75. Source: UKMOD-UKHLS panel data 2010-2019 ///
\label{tab:wage-MF}) ///
addnote("*** Results significant at 0.1\%, ** 1\%, * 5\%.") //for writing tex including female and male(including at least three non-zero digits)

esttab  heckman_1_w heckman_0_w using "$results_wi/heckman_10_w.csv", replace label cells(b(star fmt(3))) stats(R2 N) nonumbers mtitles("Men" "Women") ///
title(Determinants of hourly wages, previously working men and women aged 16-75. Source: UKMOD-UKHLS panel data 2010-2019 ///
\label{tab:wage-MF}) ///
collabels(none) ///
addnote("*** Results significant at 0.1\%, ** 1\%, * 5\%.") //for writing csv including female and male(including at least three non-zero digits)

gen temp_heckman_w =temp_heckman_0_w  & previouslyWorking==1 //dummy of being included in the Heckman sample for previosuly working female
replace temp_heckman_w=temp_heckman_1_w if dgn==1 & previouslyWorking==1  //dummy of being included in the Heckman sample for previously working male


 
*=======================================================================
*           Two ways of wage imputations
*=======================================================================


display "Women, not previously working: " ptcoef_0_nw
display "Men, not previously working: " ptcoef_1_nw
display "Women, previously working: " ptcoef_0_w
display "Men, previously working: " ptcoef_1_w


*------------------------------------------------------------
* // @@@ WAGE IMPUTATION METHOD #wage1 @@@
* make predicted wage=yivwg for everyone
*------------------------------------------------------------	
//make predicted wage=yivwg (yivwg: name for predicted hourly wage in UKMOD)
cap gen yivwg=temp_wage_0_nw if dgn==0 & previouslyWorking==0    
replace yivwg=temp_wage_1_nw if dgn==1 & previouslyWorking==0  
replace yivwg=temp_wage_0_w if dgn==0 & previouslyWorking==1    
replace yivwg=temp_wage_1_w if dgn==1 & previouslyWorking==1    
recode yivwg (.=-1)												//not-wages as -1

* Apply the estimated part-time wage coefficient
gen double temp_ptcoef = .
replace temp_ptcoef = ptcoef_0_nw if dgn==0 & previouslyWorking==0
replace temp_ptcoef = ptcoef_1_nw if dgn==1 & previouslyWorking==0
replace temp_ptcoef = ptcoef_0_w  if dgn==0 & previouslyWorking==1
replace temp_ptcoef = ptcoef_1_w  if dgn==1 & previouslyWorking==1

gen double temp_yivwg_pt = yivwg*exp(temp_ptcoef) if yivwg!=-1
replace temp_yivwg_pt = -1 if yivwg==-1

//gen temp_obs_wage=temp_y/(lhw*4.3)    
//observed wages vs predicted wages  
su temp_obs_wage yivwg temp_yivwg_pt if temp_work==1 & temp_heckman_nw==1 & yivwg!=-1
bysort dgn:su temp_obs_wage yivwg temp_yivwg_pt if temp_work==1 & temp_heckman_nw==1 & yivwg!=-1

//observed wages vs predicted wages  
su temp_obs_wage yivwg temp_yivwg_pt if temp_work==1 & temp_heckman_w==1 & yivwg!=-1
bysort dgn:su temp_obs_wage yivwg temp_yivwg_pt if temp_work==1 & temp_heckman_w==1 & yivwg!=-1


*********************************************
* Graph of predicted wage vs. observed wage *
*********************************************

**************
*scatterplot *
**************
foreach gender in 0 1 {
	twoway(scatter yivwg temp_obs_wage if dgn==`gender' & (temp_heckman_`gender'_nw == 1 | temp_heckman_`gender'_w==1) & yivwg>0) ///#
	(line temp_obs_wage temp_obs_wage if dgn==`gender' & temp_obs_wage < 50)
	graph export "$results_wi/wages_scatter_`gender'.png", as(png) replace

	
************	
*histogram *
************
if (`gender' == 0){
	
	twoway (histogram temp_obs_wage if dgn==`gender' & (temp_heckman_`gender'_nw == 1 | temp_heckman_`gender'_w==1) & temp_obs_wage != .& temp_obs_wage<100,  ///
	       percent color(green) start(0) width(1) ) ///
		   (histogram yivwg if dgn==`gender' & (temp_heckman_`gender'_nw == 1 | temp_heckman_`gender'_w==1) & temp_obs_wage != .& temp_obs_wage<100 & yivwg<100, ///
		   percent fcolor(none) lcolor(black)  start(0) width(1)), legend(order(1 "observed" 2 "predicted" )) ///
		   subtitle("Women") ///
		   ytitle("percent") ///
           xtitle("hourly wage, GBP") 
}
else{
	
	twoway (histogram temp_obs_wage if dgn==`gender' & (temp_heckman_`gender'_nw == 1 | temp_heckman_`gender'_w==1) & temp_obs_wage != .& temp_obs_wage<100, ///
	       percent color(green)  start(0) width(1)) ///
		   (histogram yivwg if dgn==`gender' & (temp_heckman_`gender'_nw == 1 | temp_heckman_`gender'_w==1) & temp_obs_wage != .& temp_obs_wage<100 & yivwg<100, ///
		   percent fcolor(none) lcolor(black) start(0) width(1) ), legend(order(1 "observed" 2 "predicted" )) ///
		   subtitle("Men") ///
		   ytitle("percent") ///
           xtitle("hourly wage, GBP") 
}

	graph export "$results_wi/obs_wage_`gender'.png", as(png) replace

}

sum temp_obs_wage if temp_obs_wage>0 & stm==19, d
sum yivwg if yivwg>0 & stm==19, d


		   
save afterheckman,replace

*--------------------------------------------------------------------------------------------------------------------------
*Drop individuals outside of flexible households (in 'singles' or 'couples' households)
*For the ease of running EUROMOD
*--------------------------------------------------------------------------------------------------------------------------
use afterheckman,clear

bysort stm idhh: egen temp_with_singles=total(temp_singles), missing  //missing as 0
replace temp_with_singles=(temp_with_singles>0)   //dummy of at least one household member is "singles"

bysort stm idhh: egen temp_with_couples=total(temp_couples), missing
replace temp_with_couples=(temp_with_couples>0)   //dummy of at least one family member is "couples"

bysort stm: count if temp_singles==1 & temp_n_ch>0
//check whether a not flexible individual can have temp_with_couples=1 and temp_with_singles=1 at the same time 
bysort stm: su dag if temp_with_singles==1 &temp_with_couples==1 &temp_not_flexible==1  
bysort stm: tab les if temp_with_singles==1 &temp_with_couples==1 &temp_not_flexible==1  //they are <18 and either pre-school or student  
***
bysort stm: su temp_singles temp_couples temp_not_flexible if temp_with_singles==1 &temp_with_couples==1  //this shows singles, couples, and not flexible individuals can all live together

bysort stm: count if temp_with_singles==1 &temp_with_couples==1  
//count if there are more than one flexible worker (lone parent+child aged between 16 and 18 and not student) in a "singles" household
gen worker_count=(temp_not_flexible==0)
bysort stm idhh: egen number_workers_singleshh=total(worker_count) if temp_singles==1, missing
bysort stm: su number_workers_singles
bysort stm: count if number_workers_singleshh>1 & temp_singles==1  //to be deleted from LS estimation  
duplicates report stm idhh if number_workers_singleshh>1 & temp_singles==1  

//check there are no more than TWO flexible workers in a "COUPLES" household
bysort  stm idhh: egen number_workers_coupleshh=total(worker_count) if temp_couples==1, missing
bysort stm: su number_workers_couples
bysort stm: count if number_workers_coupleshh>2 & temp_couples==1  //12 obs  
drop if number_workers_coupleshh!=2 & temp_couples==1 //new in "using original hhs" (710 observations deleted)
assert number_workers_coupleshh==2 if temp_couples==1 

bysort stm: count if temp_p_student 

//dropping obs in hholds with singles and couples 
drop if temp_with_singles==1 &temp_with_couples==1  

//dropping singles with 1+ workers in the hhold  
drop if number_workers_singleshh>1 & temp_singles==1  

assert number_workers_singles==1 if temp_singles==1

gen temp_alt_n=(temp_with_singles==1 & temp_with_couples==0) //dummy of individuals that should have n alternatives
gen temp_alt_nsq=(temp_with_couples==1)   //dummy of individuals that should have n^2 alternatives
gen temp_drop=(temp_with_singles==0 & temp_with_couples==0)  //dummy of individuals that can be dropped from UKMOD input data because they are neither singles nor couples and do not live with singles or couples
assert temp_not_flexible==1 if temp_drop==1  //check that all individuals who will be dropped are not flexible
assert temp_alt_n+temp_alt_nsq+temp_drop==1


*=======================================================================
*           Labour supply alternatives
*=======================================================================
drop if temp_drop==1  //to reduce the computation time of UKMOD (842 observations deleted)

* create columns with imputed alternatives (same for everyone who is labour supply flexible)
local i = 0
levelsof temp_lhw_dobs, local(levels)
foreach l in `r(levels)' {
	gen byte temp_lhw_dobs_`i' =  `l' if temp_not_flexible==0
	local i = `i' + 1
}
sum temp_lhw_dobs_*

/*

forvalues i = 1 (1) $n_workchoices{
	assert lhw != .
	replace temp_bracket = `i' if lhw > $min_hours_`i'
}
*/

* choice set: generation of $n_choices^2 columns
// first index refers to male choice, second index refers to female choice
// note: couples (both partners flexible) have access to all $n_choices^2 options, 
// note: Although "singles" have access only to $n_choices options, I replicate these $n_choices across all choices of their partners.
// note: not flexible individuals' all options =0 hrs 
// Due to the way to construct fake id* to cheat UKMOD, the treatment to "singles" and not flexible individuals is only for the purpose of linking with flexible people in the same hh 
// to provide info for UKMOD.
forvalues m=0/$n_workchoices  {
	forvalues f=0/$n_workchoices  {
	
		capture drop lhw_`m'`f'
		gen byte lhw_`m'`f' = .
		replace lhw_`m'`f'=0 if temp_not_flexible==1  //both genders of not flexible individuals
		// males
		replace lhw_`m'`f' = temp_lhw_dobs_`m' if dgn == 1 & (temp_couples==1 |temp_singles==1) 		 //male partner in flexible couples	and male individuals in "singles"	 
		
		// females
		replace lhw_`m'`f' = temp_lhw_dobs_`f' if dgn == 0 & (temp_couples==1 |temp_singles==1)  		 //female partner in flexible couples and female individuals in "singles" 	 
	}
}


* choice conversion
// for flexible couples, flag for choice_`m'`f' is switched on only when the male partner chooses `m' and the female partner chooses `f'
// for second type of "singles", the inflexible partner always chooses 1st bracket (ie. 0 hours)
// for first type of "singles" (without a partner), we assume that their virtual partner chooses 1st bracket (ie. 0 hours).
// first index refers to male choice, second index refers to female choice

*do "$extra_code/add-partner-variables" 
add_partner_variables2 "temp_bracket" 
replace partner_temp_bracket = 0 if idpartner>0 &(temp_p_workage==0  | temp_p_student==1 | temp_p_unemp01==1)  //second type of "singles"' partner must not work


forvalues m=0/$n_workchoices {
	forvalues f=0/$n_workchoices {
		gen byte temp_choicehh_`m'`f' = .
		// males
		replace temp_choicehh_`m'`f' = (temp_bracket == `m' & partner_temp_bracket == `f') 	if dgn == 1 & temp_couples==1  	 //male partner in flexible couples
		replace temp_choicehh_`m'`f' = (temp_bracket == `m') 							if dgn == 1 & temp_singles==1 & `f' == 0   	//male "singles"
		// females
		replace temp_choicehh_`m'`f' = (temp_bracket == `f' & partner_temp_bracket == `m') 	if dgn == 0 & temp_couples==1  	 //female partner in flexible couples
		replace temp_choicehh_`m'`f' = (temp_bracket == `f') 							if dgn == 0 & temp_singles==1 & `m' == 0   	//female "singles"
	}
}


drop partner_temp_bracket

*------------------------------------------------------------
* Earnings
*------------------------------------------------------------	
sum lhw_* temp_choicehh_*

gen temp_em=(yem>yse |(yem==yse & yem!=0))  //assign income to be employed income or self-employed income depending on whether yem>=yse for workers
gen temp_se=(yse>yem)   

assert temp_em==(1-temp_se) if yem!=0|yse!=0 //checking that non-zero hours working regimes either belong to temp_em or temp_se category
gen temp_nonworker=(yem==0 & yse==0)
assert (temp_em+temp_se+temp_nonworker==1) //checking that all regimes belong to one of the following: temp_em, temp_se, temp_nonworker

//for workers' all states, assume all income are employed income or self-employed income depending which is their major income source in their actual state
/*
forvalues m=0/$n_workchoices {
	forvalues f=0/$n_workchoices {
gen yem_`m'`f' = .
gen yse_`m'`f' = .

replace yem_`m'`f'=yivwg*lhw_`m'`f'*4.3 if temp_em==1		   
replace yse_`m'`f'=0 if temp_em==1 

replace yse_`m'`f'=yivwg*lhw_`m'`f'*4.3 if temp_se==1                     
replace yem_`m'`f'=0 if temp_se==1 

// for non-workers' counterfacual states, assume all income are employed income
replace yem_`m'`f'=yivwg*lhw_`m'`f'*4.3 if temp_nonworker==1	
replace yse_`m'`f'=0 if temp_nonworker==1	
  }
}
*/

forvalues m=0/$n_workchoices {
    forvalues f=0/$n_workchoices {
        gen yem_`m'`f' = .
        gen yse_`m'`f' = .

        // Select baseline or part-time adjusted predicted wage
        gen double temp_wage_`m'`f' = yivwg
        replace temp_wage_`m'`f' = temp_yivwg_pt if inlist(lhw_`m'`f',10,20)

        replace yem_`m'`f'=temp_wage_`m'`f'*lhw_`m'`f'*4.3 if temp_em==1
        replace yse_`m'`f'=0 if temp_em==1

        replace yse_`m'`f'=temp_wage_`m'`f'*lhw_`m'`f'*4.3 if temp_se==1
        replace yem_`m'`f'=0 if temp_se==1

        // For non-workers' counterfactual states, assume all income is employed income
        replace yem_`m'`f'=temp_wage_`m'`f'*lhw_`m'`f'*4.3 if temp_nonworker==1
        replace yse_`m'`f'=0 if temp_nonworker==1

        drop temp_wage_`m'`f'
    }
}

gen temp_yem=yem
gen temp_yse=yse
drop yem yse
*NOTE: for both the actual and counter-factural states, yem and yse are computed using wage*discretised hours of work. This now holds automatically because wage is generated as income/discritized hours


*------------------------------------------------------------
* CHECKS: PART-TIME WAGE IMPUTATION
*------------------------------------------------------------

* 1. Zero-hour alternatives must produce zero earnings
forvalues m=0/$n_workchoices {
    forvalues f=0/$n_workchoices {
        assert yem_`m'`f'==0 if lhw_`m'`f'==0
        assert yse_`m'`f'==0 if lhw_`m'`f'==0
    }
}

* 2. Alternatives other than 10 and 20 hours must use baseline wage
forvalues m=0/$n_workchoices {
    forvalues f=0/$n_workchoices {

        assert abs(yem_`m'`f' - yivwg*lhw_`m'`f'*4.3)<0.000001 ///
            if temp_em==1 & !inlist(lhw_`m'`f',10,20) & lhw_`m'`f'>0

        assert abs(yse_`m'`f' - yivwg*lhw_`m'`f'*4.3)<0.000001 ///
            if temp_se==1 & !inlist(lhw_`m'`f',10,20) & lhw_`m'`f'>0

        assert abs(yem_`m'`f' - yivwg*lhw_`m'`f'*4.3)<0.000001 ///
            if temp_nonworker==1 & !inlist(lhw_`m'`f',10,20) & lhw_`m'`f'>0
    }
}

* 3. Alternatives with 10 or 20 hours must use adjusted wage
forvalues m=0/$n_workchoices {
    forvalues f=0/$n_workchoices {

        assert abs(yem_`m'`f' - temp_yivwg_pt*lhw_`m'`f'*4.3)<0.000001 ///
            if temp_em==1 & inlist(lhw_`m'`f',10,20)

        assert abs(yse_`m'`f' - temp_yivwg_pt*lhw_`m'`f'*4.3)<0.000001 ///
            if temp_se==1 & inlist(lhw_`m'`f',10,20)

        assert abs(yem_`m'`f' - temp_yivwg_pt*lhw_`m'`f'*4.3)<0.000001 ///
            if temp_nonworker==1 & inlist(lhw_`m'`f',10,20)
    }
}

* 4. Inspect the size of the part-time wage adjustment
gen temp_pt_wage_diff = temp_yivwg_pt-yivwg
gen temp_pt_wage_pct = 100*(temp_yivwg_pt/yivwg-1) if yivwg>0 & yivwg!=-1

sum temp_pt_wage_diff temp_pt_wage_pct
bysort dgn previouslyWorking: sum temp_pt_wage_diff temp_pt_wage_pct

*------------------------------------------------------------
* END OF CHECKS
*------------------------------------------------------------

/////////////////////////////////////////////////
//save hours of work choice from previous waves//
/////////////////////////////////////////////////
preserve 
keep stm idperson temp_choicehh_* 
save temp_choicehh, replace 
 
use temp_choicehh, clear 
keep stm idperson temp_choicehh_*
xtset idperson stm 

ds temp_choicehh_*
local varlist `r(varlist)'

foreach var of local varlist {
gen l1_`var' = l1.`var'
}
keep stm idperson l1_*
keep if stm==19 
 
gen long temp_idorigperson2=idperson 
gen long temp_before_idperson=idperson 
save temp_choicehh_19, replace 
restore  
//////////////////////end/////////////////////////


*****************************
* now keep only 2019 dataset 
*****************************
keep if stm==19
sum bdict* //there are year specific dict variables in the UKMOD input, drop 
/*
if stm==19 {
*drop bdict0110 bdict0210 bdict0111 bdict0211 bdict0112 bdict0212 bdict0113 bdict0213 bdict0114 bdict0214 bdict0115 bdict0215 bdict0116 bdict0216 bdict0117 bdict0217 bdict0118 bdict0218
}
*/

foreach var of varlist _all {
    quietly count if missing(`var')
    if r(N) > 0 {
        display "`var': " r(N) " missing (" %5.2f (100*r(N)/_N) "%)"
    }
}

save file_input, replace //keep 2019 data only 

count
//  26843 
duplicates report idperson

bys dgn: fre temp_lhw_dobs //check Ns 

*-----------------------------------------------------------------------------------
* Generation of new identifiers for each LS alternative
*-----------------------------------------------------------------------------------
/*
foreach var in idhh idperson idpartner idfather idmother {
	capture drop `var'*
}
*/
forvalues m=0/$n_workchoices {
	forvalues f=0/$n_workchoices {
		foreach var in idhh idperson idpartner idfather idmother  {
			gen double `var'_`m'`f' = `var' * 100 + `m'*10 + `f'  //fake id to cheat UKMOD 
			replace `var'_`m'`f' = 0 if `var' == 0
		}
	}
}

*check idperson identifies persons uniquely
duplicates r idperson
gen double temp_idorigperson2=idperson		 			//save original id. idorigperson (within hh id) already existed and not the same as idperson
gen temp_idorigpartner=idpartner
gen temp_idorighh=idhh
gen temp_idorigmother=idmother
gen temp_idorigfather=idfather
drop idperson idpartner idhh idmother idfather

format temp_id* %15.0g 
duplicates r temp_idorigperson2
/*
foreach var of varlist idhh idperson idpartner idfather idmother lhw yem yse {
	quietly rename `var' obs_`var'
}
*/


preserve
drop idhh_* idperson_* idpartner_* idfather_* idmother_*  lhw_* yem_* yse_* temp_choicehh_*
save full_info,replace
restore

save beforeReshape.dta,replace

*=======================================================================
*            Reshaping data 
*=======================================================================

use beforeReshape.dta, clear

keep  temp_idorigperson2 idhh_* idperson_* idpartner_* idfather_* idmother_*  lhw_* yem_* yse_* temp_choicehh_*

local reshapevbles = "idhh_ idperson_ idpartner_ idfather_ idmother_  lhw_ yem_ yse_ temp_choicehh_"
reshape long `reshapevbles', i(temp_idorigperson2) j(temp_option) string


format id* %15.0g 
		foreach var in idhh idperson idpartner idfather idmother  lhw yem yse temp_choicehh  {
		rename `var'_ `var'
}
duplicates report idperson	// no duplicates
duplicates report idhh		

merge m:1 temp_idorigperson2 using full_info
assert _merge==3
drop _merge
gen ind_option = substr(temp_option,1,1) if dgn==1  //alternative bracket for individual male
replace ind_option = substr(temp_option,2,1) if dgn==0 //alternative bracket for individual female
destring ind_option, replace

gen temp_choice=(ind_option==temp_bracket)   //dummy for individual choice
//drop ind_option

destring temp_option, gen (temp_seq)
//check data structure 
gsort temp_idorigperson2 temp_seq //Place observations in ascending order of temp_seq within ascending order of original person id
bysort temp_idorigperson2:egen temp_seq2=seq() //give each working regime a label from 1 to $n_choice^2
assert lhw==0 if temp_not_flexible==1  //not flexible persons should have zero hours of work


bysort temp_idorigperson2: egen double mean_choicehh=mean(temp_choicehh)  //compute the mean of flag of hh choice for the same individual
assert mean_choicehh==1/($n_choices)^2 if temp_couples==1 //for an individual in a flexible couple, 1 option is chosen from ($n_choices)^2 options
assert mean_choicehh==1/($n_choices) if temp_singles==1  //for an individual in "singles", 1 option is chosen from $n_choices options
assert lhw!=. & yem!=. & yse!=. if temp_singles==1|temp_couples==1 //make sure lhw, yse, yse are not missing for sample to be included in labour supply estimation
drop mean_choicehh

assert temp_choicehh!=. if temp_couples==1
assert temp_choicehh==. if temp_not_flexible==1
//note: for each individual in "singles", $n_choices out of $n_choices^2 temp_choicehh are non-missing

gen count=1 
bysort temp_idorigperson2: egen sum_option=total(count)  //compute the sum of options
assert sum_option==$n_choices^2   //up to this point, every individual has $n_choices^2 alternatives
drop count sum_option

//update in v8
drop if temp_choicehh==. & temp_singles==1   //drop invalid rows for singles
bysort idhh: egen temp_with_singles2=total(temp_singles)  //the previously generated temp_with_singles may not be useful because up to this point some singles are dropped already 
drop if temp_with_singles2==0 & temp_with_couples==0 & temp_not_flexible==1  //delete not flexible people with no singles or couples to attach to

gen count=1
bysort temp_idorigperson2: egen sum_option=total(count)  //compute the sum of options

assert sum_option==$n_choices^2 if temp_alt_nsq==1  //yes
assert sum_option==$n_choices if temp_alt_n==1  
su temp_alt_nsq temp_with_singles temp_with_couples if temp_not_flexible==1
drop count sum_option
//check again
assert temp_choicehh!=. if temp_couples==1
assert temp_choicehh!=. if temp_singles==1  //this is new because now singles only have $n_choices kept, solved-contradiction: all aged 16,17,temp_alt_nsq==1, having 12 choices
assert temp_choicehh==. if temp_not_flexible==1

*+++++++++++++++++++++++++++++++++++++++++++++++++++++++++++++++++++++++++++++++++++++++
* Correct values for benefits 1/2
*+++++++++++++++++++++++++++++++++++++++++++++++++++++++++++++++++++++++++++++++++++++++
// @@@ BENEFITS COUNTERFACTUAL ALLOCATION: ASSUMPTION #2(A) @@@
/*SIMULATED BENEFITS: Do not worry about them as UKMOD calculates the right amount in all choices, given other variables are set correctly.
Notes about bunct_s (unemployment benefit (JSA)): PARTLY SIMULATED, i.e. IT IS SIMULATED BUT THE SIMULATION TAKES SOME VALUES FROM THE DATA. 
YOU CAN CONSIDER THAT AS "SIMULATED" */
//check which variables are used to simulate and manipulate those variables rather than the bunct_s per se, to make bunct_s=0:

preserve
keep id* les bunct
rename les temp_les
rename bunct temp_bunct
save les_bunct,replace //store the original les and bunct for future use if needed
restore         
replace les=5 if temp_singles==1|temp_couples==1 //5 - Unemployed 
replace bunct=0 if temp_singles==1|temp_couples==1 //not in receipt of JSA 


// @@@ BENEFITS COUNTERFACTUAL ALLOCATION: ASSUMPTION #2(B1) @@@
/*BENEFITS NOT SIMULATED, COMPATIBLE WITH A WORKING CONDITION BUT DEPEND ON YEM\LHW:
Set them to zero (Otherwise they are positive only in the observed choice and not modelled in the other choices, 
and this creates a bias in the estimates of the uitlity function).*/

replace bot=0 if temp_singles==1|temp_couples==1   //other benefits


// @@@ BENEFITS COUNTERFACTUAL ALLOCATION: ASSUMPTION #2(B2) @@@
/*BENEFITS NOT SIMULATED, NOT COMPATIBLE WITH A WORKING CONDITION AND DO NOT DEPEND ON YEM\LHW:
Set them equal to the amount in the observed choice.*/

*NB: Decision 6 Feb 2026: Treat disability benefits as compatible with work and keep them equal to the amount observed in the data. 
*    Same applies to pensions . 

// @@@ BENEFITS COUNTERFACTUAL ALLOCATION: ASSUMPTION #2(B3)  @@@
/*BENEFITS NOT SIMULATED, NOT COMPATIBLE WITH A WORKING CONDITION AND AN INDIVIDUAL RECEIVES THEM IN THE OBSERVED CHOICE:
Exclude this individual from the sample used for labour supply estimates because it means that, in the observed choice, the individual
has some charateristics incompatible with a working condition */

drop if bedes>0 & (temp_singles==1|temp_couples==1) //Student payments
*drop if bedsl>0 & (temp_singles==1|temp_couples==1) //Student Loan ==> can be compatible with employment 
drop if buntr>0 & (temp_singles==1|temp_couples==1) //Training allowance
drop if bcrdi>0 & (temp_singles==1|temp_couples==1) //Invalid care allowance = Renamed as Carer’s Allowance (CA) from 2003
*drop if bhlwk>0 & (temp_singles==1|temp_couples==1) //Statutory sick pay ==> compatible with employment 

/*
drop if bdioa>0 & (temp_singles==1|temp_couples==1) //Attendance allowance
drop if bdisc>0 & (temp_singles==1|temp_couples==1) //Disability living allowance
*drop if bdimb>0 & (temp_singles==1|temp_couples==1) //Disability living (mobility) allowance ==> included in bdisc
drop if bdiscwa>0 & (temp_singles==1|temp_couples==1) //PIP living allowance
*drop if bdimbwa>0 & (temp_singles==1|temp_couples==1) // PIP mobility ===> included in bdiscwa
drop if bdict01>0 & (temp_singles==1|temp_couples==1) //Incapacity Benefit 2021 - no obs 
drop if bdict02>0  & (temp_singles==1|temp_couples==1) //Contributory ESA 2021


//Notes on bdict01 and bdict02: refer to the section “Transitions from incapacity benefit to employment and support allowance” 
//on p.54 of an older UK Country Report (2016)https://www.euromod.ac.uk/sites/default/files/country-reports/year6/Y6_CR_UK_final_13-04-2016.pdf.  
//Incapacity benefit (IB) has been unavailable to new claimants since October 2008, 
//with adults who are unable to work through disability or ill-health having to claim employment and support allowance (ESA) instead.  
//By 2014 all those unable to work through disability or ill health should have been transferred from IB to ESA. 
//This is not the case and the FRS 2017/18 still records some individuals receiving IB instead of ESA. 
//In any case, what’s done in the data is that claimants are simulated to transition from IB to ESA. Based on reported receipt in FRS 2017/18, 
//IB  is recoded in variable bdict0117 and ESA in bdict0217. Then IB claimants are simulated to transition in t+1 (2018): 
//some lose their IB entitlements, some move to ESA. And so, no one is on IB in 2018 and after that (i.e. bdict0118 = 0) 
//and some are on ESA (bdict0218). 

drop if bdiwi>0 & (temp_singles==1|temp_couples==1) //Industrial injuries pension (150 observations deleted)
drop if bdisv>0 & (temp_singles==1|temp_couples==1) //Severe disablement allowance
*/


**************************************************************************************************
gen d=1
bysort temp_idorigperson2: egen count=total(d)
su count
drop if count!=($n_choices)^2 &temp_alt_nsq==1
drop if count!=($n_choices) &temp_alt_n==1
drop d count

//Now after benefit correction, check data structure again
gsort temp_idorigperson2 temp_seq //Place observations in ascending order of temp_seq within ascending order of original person id
assert lhw==0 if temp_not_flexible==1  //not flexible persons should have zero hours of work

bysort temp_idorigperson2: egen double mean_choicehh=mean(temp_choicehh)  //compute the mean of flag of hh choice for the same individual
assert mean_choicehh==1/($n_choices)^2 if temp_couples==1 //for an individual in a flexible couple, 1 option is chosen from ($n_choices)^2 options
assert mean_choicehh==1/($n_choices) if temp_singles==1  //for an individual in "singles", 1 option is chosen from $n_choices options
assert lhw!=. & yem!=. & yse!=. if temp_singles==1|temp_couples==1 //make sure lhw, yse, yse are not missing for sample to be included in labour supply estimation

drop mean_choicehh

*------------------------------------------------------------
* Store information not for UKMOD for later use
*------------------------------------------------------------	

preserve
keep id* temp*
save temp_file.dta, replace
restore
save UK_individuals.dta,replace


////////////////////////////////////////////
//hours graph (histograms for two genders)//
////////////////////////////////////////////
twoway (histogram temp_lhw_dobs if temp_workage==1 & dgn==1, percent bin(20) color(green)) ///
	   (histogram temp_lhw_dobs if temp_workage==1  & dgn==0, percent bin(20) color(none) lcolor(black)), ///
		   legend(order(1 "men" 2 "women" )) ///
		   subtitle("All working age individuals") xtitle("weekly hours worked") ylabel(0(5)40) xlabel(0(10)60)
  
	
//graph save "$results_hours/hours_all.gph", replace	
graph export "$results_hours/hours_all.png", as(png) replace


*=======================================================================
*           create UKMOD input data
*=======================================================================
*----------------------------------------------------------------------------------------------------
* UK_singles_wage1.dta as input data(Predicted wage for everyone), but not in the EM input folder yet
*-----------------------------------------------------------------------------------------------------	
use UK_individuals,clear
drop temp* worker_count number_* _est*         //This is because as per EUROMOD conventions, some variables should not appear in the input database.

//This is because as per EUROMOD conventions, some variables should not appear in the input database.
sort idhh idperson
save UK_individuals_wage1.dta, replace

*-------------------------------------------------------------------------------------------------------------
* UK_singles_wage2.dta as input data(Predicted wage for non-workers only), but not in the UKMOD input folder yet
*-------------------------------------------------------------------------------------------------------------	
use UK_individuals,clear

***************************************************
// @@@ WAGE IMPUTATION METHOD #wage2@@@
* make predicted wage=yivwg only for non-workers 
*(before this yivwg=predicted wage for everyone)
****************************************************	

replace yivwg=temp_obs_wage if temp_em==1|temp_se==1 //for workers used for the Heckman estimation, wages=actual wages

//for workers' all states, assume all income are employed income or self-employed income depending which is their major income source in their actual state

replace yem=yivwg*lhw*4.3 if temp_em==1		   
replace yse=0 if temp_em==1 

replace yse=yivwg*lhw*4.3 if temp_se==1                     
replace yem=0 if temp_se==1 

// for non-workers' counterfacual states, assume all income are employed income
//replace yem=yivwg*lhw*4.3 if temp_nonworker==1	&temp_choice==0  
replace yem=cond(inlist(lhw,10,20),temp_yivwg_pt,yivwg)*lhw*4.3 if temp_nonworker==1 & temp_choice==0 //apply the part-time wage adjustment when the alternative involves 10 or 20 hours.

tab lhw temp_choice  

drop temp* worker_count number_* _est*         //This is because as per EUROMOD conventions, some variables should not appear in the input database.
sort idhh idperson

save UK_individuals_wage2.dta, replace

*+++++++++++++++++++++++++++++++++++++++++++++++++++++++++++++++++++++++++++++++++++++++
* Correct values for benefits 2/2
*To be precise, no actual correction is done here, the point is to replicate benefits to 
*all alternatives to make a data set called special_partners.dta,
*and append this to the "singles" to make UKMOD input data
// @@@ BENEFITS COUNTERFACTUAL ALLOCATION: ASSUMPTION #1 @@@
*+++++++++++++++++++++++++++++++++++++++++++++++++++++++++++++++++++++++++++++++++++++++

*loop through wage1, wage2:export as em input file, then run EM, then save output in the result folder for labour supply estimation, 
*named "UK_individuals_output_wage`i'"

foreach i in 1 2 { 
//local i=2
use UK_individuals_wage`i',clear
sort idhh idperson
outsheet using "$em_input/$file_input.txt", replace nolabel //create input data for UKMOD 
 
************************************************************
*						Run UKMOD with Stata
************************************************************
*DP: note that to produce correct results PAA should be switched off otherwise lhw is overwritten by this extension 

version 13
* Call EUROMOD 

capture erase "${em_output}/$file_output.txt"        //erase previous output file, this is done in case EUROMOD call from Stata fails, to be sure we are not opening an early run of the model
                                                           
shell "${em_exe}" -emPath "${em_models}" -sys "${policy_year}" -data "${file_input}" -extSwitch "PAA=off"  //call EUROMOD 1:Program to call 2: path for folder 3: system name 4: dataset to use

*import EUROMOD RUN
insheet using "${em_output}/$file_output.txt", clear  //import data from txt file in output folder 
save UK_individuals_output_wage`i',replace


}


log close



***************************************************************************************
* Tidy up 
***************************************************************************************
dir "*.dta"
#delimit ;
local files_to_drop 
temp_father.dta   
temp_mother.dta   
temp_panel.dta    
temp_partner.dta 

	;
#delimit cr // cr stands for carriage return

foreach file of local files_to_drop { 
	erase `file'
}
//id_father_of_adult_ch.dta 
//id_mother_of_adult_ch.dta 
//parent_adult_ch.dta 
