**************************************************************************************************************************************
* 			Project: Simpaths_UK 
*			Labour supply estimation-creation of sample of adult children
**************************************************************************************************************************************

cd "${path}/data"

global file_log="${log}/UK_singles_sample-dropped sample"

capture log close
log using "$file_log", replace
pwd
clear all
set seed 1																//same seed gives same results	

*version 15


*loop through wage1, wage2: hours of work estimation for each gender (triple loop)

//loop over wage1, wage2
foreach i in 1 2{   //loop begin for wage imputation method
//local i=1 //for testing 
use "UK_individuals_output_wage`i'-dropped_sample",clear
assert bunct_s==0 //making sure unemployment benefit (JSA): bunct_s=0 for every alternatives for everyone
gen sim_flag=0  //needed because this should contain the same variables as in dataset to be appended

merge m:1 idperson using "temp_file-dropped_sample.dta"												//add additional information
assert _merge==3
drop _merge

merge m:1 temp_before_idperson using "full_info-dropped_sample.dta", keepusing (temp_l1*) 	//add additional information
assert _merge!=1
keep if _merge==3
drop _merge

merge m:1 temp_before_idperson using parent_adult_ch  //get the dummy of being an adult child and the dummy of being a parent of adult child
assert _merge!=1
keep if _merge==3
drop _merge

gen stm=19 
*add lagged hours of work choice *********************************** 
merge m:1 temp_idorigperson2 using "temp_choicehh_adultch_19.dta"												//add additional information
//assert _merge==3
keep if _merge==1 | _merge==3
drop _merge
sum l1_temp_choicehh*
********************************************************************

//get the original les (les was made to be 5 before running EM for bunct_s=0)
merge 1:1 idperson using les_bunct-dropped_sample.dta
keep if _merge==3
drop _merge
label variable temp_les "economic status"   //temp_les=4: pensioner
gen d_se=(temp_les==2)  //dummy of being self-employed
label variable d_se "1(self-employed)"   


*******************************
* Household disposable income *
*******************************
bysort idhh: egen hhcon=sum(ils_dispy) //hh income, should be done before keeping only the target sample
//assert hhcon==. if sim_flag==1
label variable hhcon "income"

//target sample 
keep if temp_singles==1 &temp_choicehh!=. //target sample: "singles", and keep only $n_choices rows for each individual

//check data structure
bysort temp_idorigperson2: egen double mean_choicehh=mean(temp_choicehh)  //compute the mean of flag of hh choice for the same individual
assert mean_choicehh==1/($n_choices) if temp_singles==1  //for an individual in "singles", 1 option is chosen from $n_choices options
assert lhw!=. & yem!=. & yse!=. if temp_singles==1 //make sure lhw, yse, yse are not missing for sample to be included in labour supply estimation


************
* Leisure  *
************

gen leisure=24*7-lhw - temp_aidhrs		
replace leisure=0 if leisure<0 										//define leisure for utility function		
label variable leisure "leisure"

************************
*generation of vbls    *
************************
gen d50=(dag>=50)
bysort temp_idorighh:egen d_with_elderly50=total(d50)  //up to here d_with_elderly60=the no. of elderly in hh* $n_choices
replace d_with_elderly50=(d_with_elderly50>0)
label variable d_with_elderly50 "1(living with people aged 50+)"

gen d55=(dag>=55)
bysort temp_idorighh:egen d_with_elderly55=total(d55)  //up to here d_with_elderly60=the no. of elderly in hh* $n_choices
replace d_with_elderly55=(d_with_elderly55>0)
label variable d_with_elderly55 "1(living with people aged 55+)"

//dummy of living with elderly (aged>=60), including themselves
gen d60=(dag>=60)
bysort temp_idorighh:egen d_with_elderly60=total(d60)  //up to here d_with_elderly60=the no. of elderly in hh* $n_choices
replace d_with_elderly60=(d_with_elderly60>0)
label variable d_with_elderly60 "1(living with people aged 60+)"

//dummy of living with elderly (aged>=65), including themselves
gen d65=(dag>=65)
bysort temp_idorighh:egen d_with_elderly65=total(d65)  //up to here d_with_elderly60=the no. of elderly in hh* $n_choices
replace d_with_elderly65=(d_with_elderly65>0)
label variable d_with_elderly65 "1(living with people aged 65+)"

//dummy of living with elderly (aged>=70), including themselves
gen d70=(dag>=70)
bysort temp_idorighh:egen d_with_elderly70=total(d70)  //up to here d_with_elderly60=the no. of elderly in hh* $n_choices
replace d_with_elderly70=(d_with_elderly70>0)
label variable d_with_elderly70 "1(living with people aged 70+)"

//dummy of living with elderly (aged>=75), including themselves
gen d75=(dag>=75)
bysort temp_idorighh:egen d_with_elderly75=total(d75)  //up to here d_with_elderly60=the no. of elderly in hh* $n_choices
replace d_with_elderly75=(d_with_elderly75>0)
label variable d_with_elderly75 "1(living with people aged 75+)"

//house ownership
gen d_owner=(amrtn==1|amrtn==2)  
label variable d_owner "house owner (on mortgage or outright)"

gen d_owner_out=(amrtn==2)  //own outright
label variable d_owner_out "house owner (outright)"

gen d_owner_mort=(amrtn==1)  //own on mortgage
label variable d_owner_out "house owner (on mortgage)"

gen d_renter_social=(amrtn==5)  //own on mortgage
label variable d_renter_social "house renter (social rented)"

***********************************		
* Generation of variables squared *
***********************************
		foreach var in leisure  hhcon {
			gen `var'2=(`var'^2) 
			label variable `var'2 "`var'^2"
		}

//rescale age and age^2
gen age_100=dag/100
label variable age_100 "age/100"

gen age2_10000= temp_age2/10000
label variable age2_10000 "age^2/10000"

//rescale hhcon and hhcon^2
gen hhcon_100=hhcon/100
label variable hhcon_100 "income/100"

gen hhcon2_10000= hhcon2/10000
label variable hhcon2_10000 "income^2/10000"

***********************
* experience variable *
***********************
//gen liwwh_0 = (liwwh==0) //zero experience 
gen liwwh_1 = (liwwh>=0 & liwwh<1) //less than a year experience  
gen liwwh_2 = (liwwh>=1 & liwwh<5) //1 to 5 years experience 
gen liwwh_3 = (liwwh>=5) //5+ years experience 
//lab var liwwh_0 "no experience"
lab var liwwh_1 "0-1 years (new entrants)"
lab var liwwh_2 "1-5 years (some experience)"
lab var liwwh_3 "5+ years (highly experienced)"

gen ln_liwwh = ln(liwwh + 1)

foreach var in liwwh  {
			gen `var'2=(`var'^2) 
			label variable `var'2 "`var'^2"
		}
		
************************
* fixed costs dummies  *
************************
gen fixed_cost=(lhw>0)																//define a fixed-cost of work (dummy)
label variable fixed_cost "1(fixed cost)"

//full-time work dummy 
gen hrs_36plus=(lhw>=36)
label var hrs_36plus "1(weekly working hours>=36)"

//part-time work dummy 
gen hrs_below36=(lhw>0 & lhw<36)
label var hrs_below36 "1(weekly working hours<36)"


* interactions with gender 

gen fixc_dgn=fixed_cost*dgn
lab var fixc_dgn "1(fixed cost for labour)$\times$1(male)"

gen hrs_36plus_dgn=hrs_36plus*dgn
lab var hrs_36plus_dgn "1(weekly working hours>=36)\times$1(male)"

gen hrs_below36_dgn=hrs_below36*dgn
lab var hrs_below36_dgn "1(weekly working hours<36)\times$1(male)"


*****************************************************
* generation of interactions with household income  *
*****************************************************
#delimit ;
global incomex 
age_100 
age2_10000 
temp_n_ch 
temp_d_ch2 
d_owner_out 
d_owner_mort 
d_renter_social 
temp_hhsize 
temp_d_deh_H 
temp_d_deh_M 
temp_d_deh_L 
temp_l1_lhw 
temp_dhe_pcs 
temp_dhe_mcs 
temp_dot_1 
temp_dot_2 
temp_dot_3 
temp_dot_4 
temp_disabled2
temp_dagpns
temp_pensioner2
	;
#delimit cr // cr stands for carriage return

foreach x of varlist $incomex{
gen hhcon_100_`x'=hhcon_100*`x'
local varlabel : var label `x'
label variable hhcon_100_`x' "income/100#`varlabel'"
}


******************************************
*generation of interactions with leisure *
******************************************
#delimit ;
global lx 
hhcon_100
hhcon2_10000
age_100 
age2_10000 
temp_n_ch 
temp_d_ch2 
d_owner_out 
d_owner_mort 
d_renter_social 
temp_hhsize 
temp_d_deh_H 
temp_d_deh_M 
temp_d_deh_L 
temp_l1_lhw 
temp_dhe_pcs 
temp_dhe_mcs 
temp_dot_1 
temp_dot_2 
temp_dot_3 
temp_dot_4 
temp_disabled2
temp_dagpns
temp_pensioner2
	;
#delimit cr // cr stands for carriage return

foreach x of varlist $lx{
gen lei_`x'=leisure*`x'
local varlabel : var label `x'
label variable lei_`x' "leisure#`varlabel'"
}


*********************************************************
*generation of interactions with fixed cost for labour  *
*********************************************************
#delimit ;
global fixedcostx 
temp_n_ch 
temp_d_ch2 
temp_d_deh_H 
temp_d_deh_M 
temp_d_deh_L 
temp_dhe_pcs 
temp_dhe_mcs 
temp_disabled2 
temp_dagpns
temp_pensioner2
	;
#delimit cr // cr stands for carriage return

foreach x of varlist $fixedcostx{
gen fixc_`x'=fixed_cost*`x'
local varlabel : var label `x'
label variable fixc_`x' "fixed cost#`varlabel'"
}

*********************************************
*generation of interactions with hours >=36 *
*********************************************
#delimit ;
global hrs_36plus  
temp_n_ch 
temp_d_ch2 
temp_d_deh_H 
temp_d_deh_M 
temp_d_deh_L 
temp_dhe_pcs 
temp_dhe_mcs 
temp_disabled2 
temp_dagpns
temp_pensioner2
	;
#delimit cr // cr stands for carriage return

foreach x of varlist $hrs_36plus {
gen hrs_36plus_`x'=hrs_36plus  *`x'
local varlabel : var label `x'
label variable hrs_36plus_`x' "hrs36+#`varlabel'"
}


*********************************************
*generation of interactions with hours <36 *
*********************************************
#delimit ;
global hrs_below36  
temp_n_ch 
temp_d_ch2 
temp_d_deh_H 
temp_d_deh_M 
temp_d_deh_L 
temp_dhe_pcs 
temp_dhe_mcs 
temp_disabled2 
temp_dagpns
temp_pensioner2

	;
#delimit cr // cr stands for carriage return

foreach x of varlist $hrs_below36 {
gen hrs_below36_`x'=hrs_below36  *`x'
local varlabel : var label `x'
label variable hrs_below36_`x' "hrs<36#`varlabel'"
}

* labels 
lab var fixc_temp_disabled2 "1(fixed cost)#1(disabled)"
lab var hrs_36plus_temp_disabled2 "1(weekly working hours>=36)#1(disabled)"
lab var hrs_below36_temp_disabled2 "1(weekly working hours<36)#1(disabled)"
lab var lei_temp_disabled2 "leisure#1(disabled)"

lab var fixc_temp_dagpns "1(fixed cost)#1(reached retirement age)"
lab var hrs_36plus_temp_dagpns "1(weekly working hours>=36)#1(reached retirement age)"
lab var hrs_below36_temp_dagpns "1(weekly working hours<36)#1(reached retirement age)"
lab var lei_temp_dagpns "leisure#1(reached retirement age)"

lab var fixc_temp_pensioner2 "1(fixed cost)#1(pensioner)"
lab var hrs_36plus_temp_pensioner2 "1(weekly working hours>=36)#1(pensioner)"
lab var hrs_below36_temp_pensioner2 "1(weekly working hours<36)#1(pensioner)"
lab var lei_temp_pensioner2 "leisure#1(pensioner)"


// check how many are adult children 
fre temp_adultchildflag if temp_singles_indep==1 

*estimate labour supply model and compute predicted choices
// LS model of choices (0,20,40, 60). By default assumes quadratic utility. verbose shows more detail

bysort temp_idorigperson2: egen min_hhcon=min(hhcon)
drop if min_hhcon<=0                        //consumption is not allowed to be 0 or negative for lslogit 

/* Create clean labels 
gen IncomeDiv100 = hhcon_100 
gen IncomeSqDiv10000 = hhcon2_10000 
gen FemaleLeisure = leisure if dgn==0
gen MaleLeisure = leisure if dgn==1
gen FemaleLeisureSq = leisure2 if dgn==0
gen MaleLeisureSq = leisure2 if dgn==1
gen FemaleLeisure_IncomeDiv100 = lei_hhcon_100 if dgn==0
gen MaleLeisure_IncomeDiv100 = lei_hhcon_100 if dgn==1
gen Hrs_36plus_Female = hrs_36plus if dgn==0
gen Hrs_36plus_Male = hrs_36plus if dgn==1
gen Liwwh = liwwh 
gen FixedCost_Disabled = fixc_temp_disabled2
gen Hrs_below36_Disabled = hrs_below36_disabled
gen FixedCost_Retirement_Age = fixc_temp_dagpns
gen Hrs_below36_Retirement_Age = hrs_below36_temp_dagpns
*/

* Divide this sample into two subsamples:
* Independent singles : UK_singles_indep_wage`i'-dropped_sample
preserve
keep if temp_singles_indep==1 /*& temp_adultchildflag==1 ==> coded out because filter added in 4d */ 
duplicates report temp_idorigperson2  //count how many unique individuals there are
di r(unique_value)
save UK_singles_indep_wage`i'-dropped_sample,replace
restore

* Singles with a dependent : UK_singles_dep_wage`i'-dropped_sample
preserve
keep if temp_singles_dep==1
save UK_singles_dep_wage`i'-dropped_sample,replace
restore

* Save the whole sample as this as will be used in EM sample (1.1wage)
save UK_singles_wage`i'-dropped_sample,replace 

}  //loop end for wage imputation method
log close
