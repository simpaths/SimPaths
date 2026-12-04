**************************************************************************************************************************************
* 			Project: Simpaths_UK 
*			Labour supply estimation for singles (predicted wage for everyone)
**************************************************************************************************************************************
global file_log="${log}/UK_input_output_data-dropped sample"

cd "${path}/data"

pwd

version 13

capture log close
log using "$file_log", replace

clear all
set seed 1																//same seed gives same results	


use beforeReshape.dta, clear

keep temp_idorigperson2

 
rename temp_idorigperson2 idperson
//try changing "double" to "long" for idperson
gen long idperson2=idperson
drop idperson
rename idperson2 idperson
gen stm=${income_year}-2000
fre stm

merge 1:1 stm idperson using afterheckman  //after Heckman data has all the waves so stm is needed //
assert _merge!=1  //beforeReshape sample is a subsample of afterheckman
fre _merge 

keep if _merge==2   //keep only those obs dropped from the std model but keep all waves 
drop _merge

fre stm
count 


*add the hh split code here 
*=======================================================================
*           Household composition
*=======================================================================
gen long temp_before_idperson=idperson		 			//save id's before the artificial hh split. 
gen long temp_before_idpartner=idpartner
gen long temp_before_idhh=idhh
gen long temp_before_idmother=idmother
gen long temp_before_idfather=idfather
	format temp_before_id*  %16.0g
	format id*  %16.0g
	format temp_before_id*  %16.0g
	format id*  %16.0g

	*------------------------------------------------------------------------------------------------------
	* "Adjust" households: each household will only be comprised of one or two partners (male and female), and their children 
	* dgn: 0 (female); 1 (male)
	*------------------------------------------------------------------------------------------------------

// count same-sex partner
    add_partner_variables2 "dgn"
	tab dgn partner_dgn , m //436 female couples,  268 male couples//

// assign "virtual" sex to same-sex partners (first record: male; second record: female)
	
	* female senior partner turned into "virtual" male
	gen dgn2 = 1 if dgn == 0 & partner_dgn == 0 & idperson < idpartner 
	replace dgn = 1 if dgn2 == 1

    add_mother_variables2 "dgn2" 
	replace idfather = idmother if mother_dgn2 == 1   // these are the mothers who have been turned into "virtual" males
	replace idmother = 0 		if mother_dgn2 == 1
	drop mother_dgn2
	drop dgn2
	
	* male junior partner turned into "virtual" female
	gen dgn2 = 0 if dgn == 1 & partner_dgn == 1 & idperson > idpartner
	replace dgn = 0 if dgn2 == 0
 	
    add_father_variables2 "dgn2" 
	replace idmother = idfather if father_dgn2 == 0   // these are the fathers who have been turned into "virtual" females
	replace idfather = 0 		if father_dgn2 == 0
	drop father_dgn2
	drop dgn2

	
// check no more same-sex partners
    drop partner_dgn
    add_partner_variables2 "dgn"

    tab dgn partner_dgn , m  
	assert dgn != partner_dgn //added "if dgn!=."
	drop if dgn==.  //added
	drop partner_dgn
	
// check fathers are males and mothers are females
    add_father_variables2 "dgn"
    add_mother_variables2 "dgn"
		

	* Identify households with inconsistent parent gender
    gen byte bad_parent = (father_dgn == 0 | mother_dgn == 1) ///
    if !missing(father_dgn) | !missing(mother_dgn)

    replace bad_parent = 0 if missing(bad_parent)

    * Count affected households
    bysort stm idhh: egen byte bad_household = max(bad_parent)

    * Report exclusions
    egen byte tag_bad = tag(stm idhh) if bad_household == 1
    count if tag_bad == 1 //43 obs ==> possibly fix these cases in the construction of UKMOD-UKHLS data 

    * Drop entire households
    drop if bad_household == 1 //(147 observations deleted)
	
	
    * Check consistency
    assert father_dgn != 0 
    assert mother_dgn != 1 
    drop bad_parent bad_household tag_bad
	drop father_dgn mother_dgn 
	

	// check that parents' id are within the household
	*DP: this is not going to work with UKHLS input data - idhh is different but all personal idntifiers seem to be properly linked together */
	/*
	gen long idhh_father = floor(idfather/100)
	gen long idhh_mother = floor(idmother/100)
	assert idhh_father == idhh if idhh_father != 0
	assert idhh_mother == idhh if idhh_mother != 0
	drop idhh_father idhh_mother 
	*/
	
 	
	// assert rule for creating idperson
	drop if idhh==.  //added
	*assert idperson == idhh * 100 + idorigperson
	
	scalar lambda = 10000000
	gen long new_idhh = idhh
	gen long new_idperson = idperson
	gen long new_idpartner = idpartner
	gen long new_idmother = idmother
	gen long new_idfather = idfather
	format id* new_* %16.0g

	/////////////////////////////////////////////////////////////////////////////////////////////////////////////
	// single individuals aged 16+ (anyone aged >= 16 whose idpartner=0 forms a new household on his/her own)
	/////////////////////////////////////////////////////////////////////////////////////////////////////////////
	gen byte d_single = (dag >= 16 & idpartner == 0 )
	replace new_idhh = lambda + idperson if d_single //new_idhh created for those with idpartner=0
	replace new_idperson = new_idhh * 100 + idorigperson if d_single  //corresponding idperson for those with idpartner=0
	replace new_idmother = 0 if d_single  //because they are 16+
	replace new_idfather = 0 if d_single  //because they are 16+
	*Note that new_idpartner does not need to be changed for singles because they are equal to the old idpartner which is 0.
	//bys stm: fre d_single 
	drop d_single 
	
	//////////////////////////////////////////////////////////////////////////////////////////////////////////////////
	// males in couples aged 16+ ... (anyone aged >= 16 whose idpartner>0 forms a new household with his/her partner)
	//////////////////////////////////////////////////////////////////////////////////////////////////////////////////
	gen byte d_malepartner = (dag >= 16 & idpartner > 0 & dgn == 1)
	replace new_idhh = lambda + idperson if d_malepartner     //new_idhh created for male partners
	replace new_idperson = new_idhh*100+idorigperson if d_malepartner    //corresponding new_idperson for male partners
	* new_idpartner will be imputed below (female id have not been reset yet)
	replace new_idmother = 0 if d_malepartner  //because they are 16+
	replace new_idfather = 0 if d_malepartner  //because they are 16+
	fre d_malepartner 
	// ... and their female partners
	
    add_partner_variables2 "new_idhh new_idperson"   // first round: impute the new ids of the male partners to their female partners
 
	gen byte d_femalepartner = (dag >= 16 & idpartner > 0 & dgn == 0)
	replace new_idhh = partner_new_idhh if d_femalepartner  //new_idhh=new_idhh of their partners
	replace new_idperson = new_idhh * 100 + idorigperson if d_femalepartner //corresponding new_idperson for female partners
	replace new_idpartner = partner_new_idperson if d_femalepartner
	replace new_idmother = 0 if d_femalepartner  //because they are 16+
	replace new_idfather = 0 if d_femalepartner  //because they are 16+
	fre d_femalepartner
	drop d_femalepartner
	drop partner_new*

    //////////////////////////////////////////////////////////////////////////////////////////
	// now that female partners have their new id, this can be imputed to their male partners
	//////////////////////////////////////////////////////////////////////////////////////////
    add_partner_variables2 "new_idperson" // second round: impute the new ids of the female partners to their male partners

	replace new_idpartner = partner_new_idperson if d_malepartner
	drop d_malepartner
	drop partner_new*
 	
	**Note: Up to this point, everyone aged >=16 (whether have a partner or not) has 
	**been assigned a new_idhh, new_idperson,new_idpartner, new_idmother, new_idfather.
	
	///////////////////////////////////////////////////////////////////
	// add dependent children (<16) to their father's hh if no mother
	//////////////////////////////////////////////////////////////////
    add_father_variables2 "new_idhh new_idperson" 

	gen byte d_childfather = (dag < 16 & idfather > 0 & idmother == 0)  //children who have a father but no mother
	replace new_idhh = father_new_idhh if d_childfather  //assgin new_idhh of their father to them
	replace new_idperson = new_idhh * 100 + idorigperson if d_childfather  //corresponding new_idperson for these children
	replace new_idfather = father_new_idperson if d_childfather	  //corresponding new_idfather
	fre d_childfather 
	drop d_childfather

	///////////////////////////////////////////////////////////////
	// add dependent children (<16) to their mother's hh, if any
	///////////////////////////////////////////////////////////////
    add_mother_variables2 "new_idhh new_idperson"  

	gen byte d_childmother = (dag < 16 & idmother > 0)  //children who have a mother (whether they have a father or not)
	replace new_idhh = mother_new_idhh if d_childmother   //assgin new_idhh of their mother to them (overwritten for those children have both parents)
	replace new_idperson = new_idhh * 100 + idorigperson if d_childmother
	replace new_idfather = father_new_idperson if d_childmother
	replace new_idfather = 0 if new_idfather == .		// children with no father have missing father_new_idperson
	replace new_idmother = mother_new_idperson if d_childmother  //corresponding new_idmother
	fre d_childmother 
	drop d_childmother
	
	**Note: Up to this point, everyone aged <16 has 
	**been assigned a new_idhh, new_idperson,new_idpartner, new_idmother, new_idfather.

	
	/////////////////////////////////////////////////////////////////
	// repeat for children of under-age fathers (eg. idhh == 661)
	/////////////////////////////////////////////////////////////////
	drop father_new*
    add_father_variables2 "new_idhh new_idperson"
	
	gen byte d_childfather = (dag < 16 & idfather > 0 & idmother == 0) 
	replace new_idhh = father_new_idhh if d_childfather
	replace new_idperson = new_idhh * 100 + idorigperson if d_childfather
	replace new_idfather = father_new_idperson if d_childfather	
	fre d_childfather 
	drop d_childfather
	
	///////////////////////////////////////////////////////////////
	// repeat for children of under-age mothers (eg. idhh == 661)
	///////////////////////////////////////////////////////////////
	drop mother_new*
    add_mother_variables2 "new_idhh new_idperson" 

	gen byte d_childmother = (dag < 16 & idmother > 0) 
	replace new_idhh = mother_new_idhh if d_childmother
	replace new_idperson = new_idhh * 100 + idorigperson if d_childmother
	replace new_idfather = father_new_idperson if d_childmother
	replace new_idfather = 0 if new_idfather == .		// children with no father have missing father_new_idperson
	replace new_idmother = mother_new_idperson if d_childmother
	fre d_childmother 
	drop d_childmother

	
	drop father_new* mother_new*

	///////////////////////////////////////////////////////////
	// drop dependent children (<16) with no mother nor father
	///////////////////////////////////////////////////////////
	drop if dag < 16 & idmother == 0 & idfather == 0 //(849 observations deleted)
		
	replace idhh = new_idhh
	replace idperson = new_idperson
	replace idpartner = new_idpartner
	replace idpartner = 0 if idpartner == .
	replace idmother = new_idmother
	replace idfather = new_idfather
	drop new_*
	drop if idperson==.  //added
	duplicates report idperson stm 
	duplicates drop idperson stm, force
	assert idfather>0 | idmother>0 if dag<16 
	assert idfather==0 & idmother==0 if dag>16 

	order idhh idperson idpartner idmother idfather, last
	sort idhh idperson
	

*------------------------------------------------------------CHECK below
bysort stm idhh: egen temp_with_singles=total(temp_singles), missing  //missing as 0
replace temp_with_singles=(temp_with_singles>0)   //dummy of at least one family member is "singles" 
//(0 real changes made)

bysort stm idhh: egen temp_with_couples=total(temp_couples), missing
replace temp_with_couples=(temp_with_couples>0)   //dummy of at least one family member is "couples"

count if temp_singles==1 & temp_n_ch>0

//check whether a not flexible individual can have temp_with_couples=1 and temp_with_singles=1 at the same time (asnwer: no)
*su dag if temp_with_singles==1 &temp_with_couples==1 &temp_not_flexible==1  //they are <18 and either pre-school or student
*tab les if temp_with_singles==1 &temp_with_couples==1 &temp_not_flexible==1  //they are <18 and either pre-school or student
***
*su temp_singles temp_couples temp_not_flexible if temp_with_singles==1 &temp_with_couples==1  //this shows singles, couples, and not flexible individuals can all live together

count if temp_with_singles==1 &temp_with_couples==1  
//count if there are more than one flexible workers (lone parent+child aged between 16 and 18 and not student) in a "singles" household
gen worker_count=(temp_not_flexible==0)
bysort stm idhh: egen number_workers_singleshh=total(worker_count) if temp_singles==1, missing
su number_workers_singles
count if number_workers_singleshh>1 & temp_singles==1
*duplicates report idhh if number_workers_singleshh>1 & temp_singles==1  

//check there are no more than TWO flexible workers in a "COUPLES" household
bysort stm idhh: egen number_workers_coupleshh=total(worker_count) if temp_couples==1, missing
su number_workers_couples 
count if number_workers_coupleshh>2 & temp_couples==1 
drop if number_workers_coupleshh!=2 & temp_couples==1 //new in "using original hhs"
assert number_workers_coupleshh==2 if temp_couples==1 

count if temp_p_student  
//dropping
drop if temp_with_singles==1 &temp_with_couples==1  

*Given the no. of hhs (lone parent+child aged between 16 and 18 and not student) is small, drop them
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
drop if temp_drop==1  //to reduce the burden of UKMOD 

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
// Due to the way to construct fake id* to cheat EUROMOD, the treatment to "singles" and not flexible individuals is only for the purpose of linking with flexible people in the same hh 
// to provide info for EUROMOD.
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



*********************
* choice conversion *
*********************
// for flexible couples, flag for choice_`m'`f' is switched on only when the male partner chooses `m' and the female partner chooses `f'
// for second type of "singles", the inflexible partner always chooses 1st bracket (ie. 0 hours)
// for first type of "singles" (without a partner), we assume that their virtual partner chooses 1st bracket (ie. 0 hours).
// first index refers to male choice, second index refers to female choice

add_partner_variables2 "temp_bracket"

replace partner_temp_bracket = 0 if idpartner>0 &(temp_p_workage==0 | temp_p_student==1 | temp_p_unemp01==1) //second type of "singles"' partner must not work


forvalues m=0/$n_workchoices {
	forvalues f=0/$n_workchoices {
		gen byte temp_choicehh_`m'`f' = .
		// males
		replace temp_choicehh_`m'`f' = (temp_bracket == `m' & partner_temp_bracket == `f') 	if dgn == 1 & temp_couples==1  	 //male partner in flexible couples
		replace temp_choicehh_`m'`f' = (temp_bracket == `m') 							if dgn == 1 & temp_singles==1 & `f' == 0   	//male "singles"
		// femalesdo "D:\Dasha\ESSEX\_SimPaths\_SimPaths_UK\input_processing\labour_supply\do-files\UK master.do"

		replace temp_choicehh_`m'`f' = (temp_bracket == `f' & partner_temp_bracket == `m') 	if dgn == 0 & temp_couples==1  	 //female partner in flexible couples
		replace temp_choicehh_`m'`f' = (temp_bracket == `f') 							if dgn == 0 & temp_singles==1 & `m' == 0   	//female "singles"
	}
}


drop partner_temp_bracket
*------------------------------------------------------------
* Earnings
*------------------------------------------------------------	
/*
gen temp_em=(yem>yse |(yem==yse & yem!=0))  //assign income to be employed income or self-employed income depending on whether yem>=yse for workers
gen temp_se=(yse>yem)   //assign income to be employed income or self-employed income depending on whether yem>yse for workers

assert temp_em==(1-temp_se) if yem!=0|yse!=0 //checking that non-zero hours working regimes either belong to temp_em or temp_se category
gen temp_nonworker=(yem==0 & yse==0)
assert (temp_em+temp_se+temp_nonworker==1) //checking that all regimes belong to one of the following: temp_em, temp_se, temp_nonworker
//for workers' all states, assume all income are employed income or self-employed income depending which is their major income source in their actual state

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
gen temp_yem=yem
gen temp_yse=yse
drop yem yse
*NOTE: for both the actual and counter-factural states, yem and yse are computed using wage*discretised hours of work. This now holds automatically because wage is generated as income/discritized hours
*/
sum temp_yivwg_pt

gen temp_em=(yem>yse | (yem==yse & yem!=0))  //assign income to be employed income or self-employed income depending on whether yem>=yse for workers
gen temp_se=(yse>yem)   //assign income to be employed income or self-employed income depending on whether yem>yse for workers

assert temp_em==(1-temp_se) if yem!=0|yse!=0 //checking that non-zero hours working regimes either belong to temp_em or temp_se category
gen temp_nonworker=(yem==0 & yse==0)

assert (temp_em+temp_se+temp_nonworker==1) //checking that all regimes belong to one of the following: temp_em, temp_se, temp_nonworker

// For workers' all states, use their observed hourly wage
// For non-workers' counterfactual states, apply the part-time wage adjustment for 10- and 20-hour alternatives

forvalues m=0/$n_workchoices {
    forvalues f=0/$n_workchoices {

        gen yem_`m'`f' = .
        gen yse_`m'`f' = .

        // Workers: use observed/predicted wage as before
        replace yem_`m'`f'=yivwg*lhw_`m'`f'*4.3 if temp_em==1
        replace yse_`m'`f'=0 if temp_em==1 

        replace yse_`m'`f'=yivwg*lhw_`m'`f'*4.3 if temp_se==1
        replace yem_`m'`f'=0 if temp_se==1 

        // Non-workers: use part-time adjusted wage for 10- and 20-hour alternatives
        replace yem_`m'`f'=cond(inlist(lhw_`m'`f',10,20),temp_yivwg_pt,yivwg)*lhw_`m'`f'*4.3 if temp_nonworker==1
        replace yse_`m'`f'=0 if temp_nonworker==1
    }
}

gen temp_yem=yem
gen temp_yse=yse
drop yem yse

*NOTE: for both the actual and counterfactual states, yem and yse are computed using wage*discretised hours of work. This now holds automatically because wage is generated as income/discretised hours



/////////////////////////////////////////////////
//save hours of work choice from previous waves//
/////////////////////////////////////////////////
preserve 
keep stm idperson temp_choicehh_* 
save temp_choicehh_adultch, replace 
 
use temp_choicehh_adultch, clear 
keep stm idperson temp_choicehh_*
xtset idperson stm 

ds temp_choicehh_*
local varlist `r(varlist)'

foreach var of local varlist {
gen l1_`var' = l1.`var'
}
keep stm idperson l1_*
gen double temp_idorigperson2=idperson 
gen double temp_before_idperson=idperson 

keep if stm==(${income_year}-2000)  
duplicates report idperson
duplicates report temp_idorigperson2
duplicates report temp_before_idperson
format temp_idorigperson2 temp_before_idperson %16.0g

save temp_choicehh_adultch_19, replace 
restore  
//////////////////////end/////////////////////////


*****************************
* now keep only 2019 dataset 
*****************************
keep if stm==(${income_year}-2000) 

save beforeReshape-dropped_sample.dta,replace
count
duplicates report idperson
***************************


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
			gen double `var'_`m'`f' = `var' * 100 + `m'*10 + `f'  //fake id to cheat EUROMOD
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

format temp_id* %16.0g 
duplicates r temp_idorigperson2

/*
foreach var of varlist idhh idperson idpartner idfather idmother lhw yem yse {
	quietly rename `var' obs_`var'
}

*/
preserve
drop idhh_* idperson_* idpartner_* idfather_* idmother_*  lhw_* yem_* yse_* temp_choicehh_*  
save full_info-dropped_sample,replace
restore

save beforeReshape-dropped_sample.dta,replace


*=======================================================================
*            Reshaping data 
*=======================================================================

use beforeReshape-dropped_sample.dta, clear

keep  temp_idorigperson2 idhh_* idperson_* idpartner_* idfather_* idmother_*  lhw_* yem_* yse_* temp_choicehh_* 

local reshapevbles = "idhh_ idperson_ idpartner_ idfather_ idmother_  lhw_ yem_ yse_ temp_choicehh_"
reshape long `reshapevbles', i(temp_idorigperson2) j(temp_option) string


format id* %16.0g 
		foreach var in idhh idperson idpartner idfather idmother  lhw yem yse temp_choicehh  {
		rename `var'_ `var'
}
duplicates report idperson	// no duplicates
duplicates report idhh		

merge m:1 temp_idorigperson2 using full_info-dropped_sample
assert _merge==3
drop _merge

fre temp_l1_lhw_dobs


gen ind_option = substr(temp_option,1,1) if dgn==1  //alternative bracket for individual male
replace ind_option = substr(temp_option,2,1) if dgn==0 //alternative bracket for individual female
destring ind_option, replace

gen temp_choice=(ind_option==temp_bracket)   //dummy for individual choice
drop ind_option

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
drop if temp_choicehh==. & temp_singles==1   //drop invalid rows for singles (52,940 observations deleted)
bysort idhh: egen temp_with_singles2=total(temp_singles)  //the previously generated temp_with_singles may not be useful because up to this point some singles are dropped already 
drop if temp_with_singles2==0 & temp_with_couples==0 & temp_not_flexible==1  //delete not flexible people with no singles or couples to attach to
//(100 observations deleted)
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

*------------------------------------------------------------	

*etc

*+++++++++++++++++++++++++++++++++++++++++++++++++++++++++++++++++++++++++++++++++++++++
* Correct values for benefits 1/2
*+++++++++++++++++++++++++++++++++++++++++++++++++++++++++++++++++++++++++++++++++++++++
// @@@ BENEFITS COUNTERFACTUAL ALLOCATION: ASSUMPTION #2(A) @@@
*Notes about bunct_s (unemployment benefit (JSA)): PARTLY SIMULATED, i.e. IT IS SIMULATED BUT THE SIMULATION TAKES SOME VALUES FROM THE DATA. YOU CAN CONSIDER THAT AS "SIMULATED"
//check which variables are used to simulate and manipulate those variables rather than the bunct_s per se, to make bunct_s=0:
preserve
keep id* les bunct
rename les temp_les
rename bunct temp_bunct
save les_bunct-dropped_sample,replace //store the original les and bunct for future use if needed
restore         
replace les=5 if temp_singles==1|temp_couples==1 //5 - Unemployed.  DP: I think this is done to supress the simulation of bunct_s but actually not necessary as bunct_s is not being simulated even if les left as is  
replace bunct=0 if temp_singles==1|temp_couples==1


// @@@ BENEFITS COUNTERFACTUAL ALLOCATION: ASSUMPTION #2(B1) @@@
replace bot=0 if temp_singles==1|temp_couples==1   //other benefits


*drop if (bmaer>0|bmana>0)& lhw==0 & (temp_singles==1|temp_couples==1) // bmaer: Statutory maternity pay; bmana: Maternity Allowance (Only 40 obs are dropped from the original whole sample)
/*Notes about maternity leave:
Assume that one who receives at least one of the these benefits (Statutory maternity pay (bmaer) or Maternity Allowance (bmana)) 
as being on maternity leave but think of them as “working”.
DP: No need to drop them anymore as simulated variables are now used instead of these ones*/

// @@@ BENEFITS COUNTERFACTUAL ALLOCATION: ASSUMPTION #2(B2) @@@
/*BENEFITS NOT SIMULATED, NOT COMPATIBLE WITH A WORKING CONDITION AND DO NOT DEPEND ON YEM\LHW:
Set them equal to the amount in the observed choice.

NB: Decision 6 Feb 2026: Treat disability benefits as compatible with work and keep them equal to the amount observed in the data. 
*/

// @@@ BENEFITS COUNTERFACTUAL ALLOCATION: ASSUMPTION #2(B3) @@@
drop if bedes>0 & (temp_singles==1|temp_couples==1) //Student payments
*drop if bedsl>0 & (temp_singles==1|temp_couples==1) //Student Loan ==> can be compatible with employment 
drop if buntr>0 & (temp_singles==1|temp_couples==1) //Training allowance
drop if bcrdi>0 & (temp_singles==1|temp_couples==1) //Invalid care allowance = Renamed as Carer’s Allowance (CA) from 2003
*drop if bhlwk>0 & (temp_singles==1|temp_couples==1) //Statutory sick pay ==> compatible with employment 

/*
drop if bdioa>0 & (temp_singles==1|temp_couples==1) //Attendance allowance(10 observations deleted)
drop if bdisc>0 & (temp_singles==1|temp_couples==1) //Disability living allowance(1,400 observations deleted)
drop if bdimb>0 & (temp_singles==1|temp_couples==1) //Disability living (mobility) allowance
drop if bdiscwa>0 & (temp_singles==1|temp_couples==1) //PIP living allowance(950 observations deleted)
drop if bdimbwa>0 & (temp_singles==1|temp_couples==1) // PIP mobility

//These vars are policy year specific : 2019 is the last year where special adjustment is applied to IB 
//because some people were reporting it still  
if stm==17 {
drop if bdict0117>0 & (temp_singles==1|temp_couples==1) //Incapacity Benefit 2017
drop if bdict0118>0 & (temp_singles==1|temp_couples==1) //Incapacity Benefit 2018
drop if bdict0217>0  & (temp_singles==1|temp_couples==1) //Contributory ESA 2017
drop if bdict0218>0  & (temp_singles==1|temp_couples==1) //Contributory ESA 2018
} 

if stm==19 {
drop if bdict0119>0 & (temp_singles==1|temp_couples==1) //Incapacity Benefit 2019
drop if bdict0120>0 & (temp_singles==1|temp_couples==1) //Incapacity Benefit 2020
drop if bdict0219>0  & (temp_singles==1|temp_couples==1) //Contributory ESA 2019 
drop if bdict0220>0  & (temp_singles==1|temp_couples==1) //Contributory ESA 2020
} 

if stm==21 {
drop if bdict01>0 & (temp_singles==1|temp_couples==1) //Incapacity Benefit 2021 - no obs 
drop if bdict02>0  & (temp_singles==1|temp_couples==1) //Contributory ESA 2021
} 

//Notes on bdict01 and bidict02: refer to the section “Transitions from incapacity benefit to employment and support allowance” 
//on p.54 of an older UK Country Report (2016)https://www.euromod.ac.uk/sites/default/files/country-reports/year6/Y6_CR_UK_final_13-04-2016.pdf.  
//Incapacity benefit (IB) has been unavailable to new claimants since October 2008, 
//with adults who are unable to work through disability or ill-health having to claim employment and support allowance (ESA) instead.  
//By 2014 all those unable to work through disability or ill health should have been transferred from IB to ESA. 
//This is not the case and the FRS 2017/18 still records some individuals receiving IB instead of ESA. 
//In any case, what’s done in the data is that claimants are simulated to transition from IB to ESA. Based on reported receipt in FRS 2017/18, 
//IB  is recoded in variable bdict0117 and ESA in bdict0217. Then IB claimants are simulated to transition in t+1 (2018): 
//some lose their IB entitlements, some move to ESA. And so, no one is on IB in 2018 and after that (i.e. bdict0118 = 0) 
//and some are on ESA (bdict0218). 

drop if bdiwi>0 & (temp_singles==1|temp_couples==1) //Industrial injuries pension 
drop if bdisv>0 & (temp_singles==1|temp_couples==1) //Severe disablement allowance
*/

************************************************************************************************************************

gen d=1
bysort temp_idorigperson2: egen count=total(d)
su count
drop if count!=($n_choices)^2 &temp_alt_nsq==1
drop if count!=($n_choices) &temp_alt_n==1
drop d count
//Now after benefit correction, check data structure again
//CHECK HERE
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
save temp_file-dropped_sample.dta, replace
restore


*check the number of partners in hh
order idhh idperson idpartner idmother idfather, last

bys idhh: egen npartners = sum(idpartner>0)

count 

*drop year specific bdict varibales 
sum bdict* //if there are year specific bdict variables in the UKMOD input, drop 
/*
if stm==(${income_year}-2000)  {
drop bdict0110 bdict0210 bdict0111 bdict0211 bdict0112 bdict0212 bdict0113 bdict0213 bdict0114 bdict0214 bdict0115 bdict0215 bdict0116 bdict0216 bdict0117 bdict0217 bdict0118 bdict0218
}
*/
save UK_individuals-dropped_sample.dta,replace
sum bdict*

*=======================================================================
*           create UKMOD input data
*=======================================================================
*----------------------------------------------------------------------------------------------------
* UK_singles_wage1.dta as input data(Predicted wage for everyone), but not in the EM input folder yet
*-----------------------------------------------------------------------------------------------------	
use UK_individuals-dropped_sample,clear
drop temp* worker_count number_* _est*               //This is because as per EUROMOD conventions, some variables should not appear in the input database.
sort idhh idperson
save UK_individuals_wage1-dropped_sample.dta, replace


*-------------------------------------------------------------------------------------------------------------
* UK_singles_wage2.dta as input data(Predicted wage for non-workers only), but not in the EM input folder yet
*-------------------------------------------------------------------------------------------------------------	
use UK_individuals-dropped_sample,clear

***************************************************
* @@@ WAGE IMPUTATION METHOD #wage2@@@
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
replace yem=cond(inlist(lhw,10,20),temp_yivwg_pt,yivwg)*lhw*4.3 if temp_nonworker==1 & temp_choice==0 //apply part-time wage for part-time work choices 

*tab temp_choice lhw //too many values

drop temp* worker_count number_* _est*            //This is because as per EUROMOD conventions, some variables should not appear in the input database.
sort idhh idperson

save UK_individuals_wage2-dropped_sample.dta, replace


*+++++++++++++++++++++++++++++++++++++++++++++++++++++++++++++++++++++++++++++++++++++++
* Correct values for benefits 2/2
*To be precise, no actual correction is done here, the point is to replicate benefits to 
*all alternatives to make a data set called special_partners.dta,
*and append this to the "singles" to make EUROMOD input data
// @@@ BENEFITS COUNTERFACTUAL ALLOCATION: ASSUMPTION #1 @@@
*+++++++++++++++++++++++++++++++++++++++++++++++++++++++++++++++++++++++++++++++++++++++

*loop through wage1, wage2:export as em input file, then run EM, then save output in the result folder for labour supply estimation, 
*named "UK_individuals_output_wage`i'"

foreach i in 1 2{ 
*local i=1 //for testing 
use UK_individuals_wage`i'-dropped_sample,clear

outsheet using "$em_input/$file_input.txt", replace nolabel //create input data for EUROMOD

************************************************************
*						Run EUROMOD with Stata
************************************************************
*DP: note that to produce correct results PAA should be switched off otherwise lhw is overwritten by this extension 
*version 13
* Call EUROMOD 

capture erase "${em_output}/$file_output.txt"        //erase previous output file, this is done in case EUROMOD call from Stata fails, to be sure we are not opening an early run of the model
                                                           
shell "${em_exe}" -emPath "${em_models}" -sys "${policy_year}" -data "${file_input}"  -extSwitch "PAA=off"   //call EUROMOD 1:Program to call 2: path for folder 3: system name 4: dataset to use

*import EUROMOD RUN

insheet using "${em_output}/$file_output.txt", clear                                                            //import data from txt file in output folder 
save UK_individuals_output_wage`i'-dropped_sample,replace

}


log close




