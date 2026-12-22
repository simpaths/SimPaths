**************************************************************************************************************************************
* 			Project: Simpaths_UK    
*			Labour supply estimation-get sample for couple and generate the vbls needed for ls (std couples)  
**************************************************************************************************************************************

cd "${path}/data"

global file_log="${log}/UK_couples_sample-std model"

capture log close
log using "$file_log", replace
pwd

*estimation of labour supply-loop through :wage1, wage2; hours of work estimation  (double loop)
foreach i in 1 2{   //loop begin for wage imputation method 
//local i=1
use "UK_individuals_output_wage`i'",clear

*use UK_individuals_output_wage2,clear //note that temp_idorigperson2 and other temp vbls are not in the EM output file
replace bunct_s=0 if bunct_s>0 
assert bunct_s==0 //making sure unemployment benefit (JSA): bunct_s=0 for all alternatives for everyone

merge 1:1 idperson using "temp_file.dta"												//add additional information
assert _merge==3
drop _merge


*add lagged hours of work choice *********************************** 
merge m:1 temp_idorigperson2 using "temp_choicehh_19.dta"												//add additional information
//assert _merge==3
keep if _merge==1 | _merge==3
drop _merge
sum l1_temp_choicehh*
********************************************************************
 
//get the original les (les was made to be 5 before running EM for bunct_s=0)
merge 1:1 idperson using les_bunct.dta
keep if _merge==3
drop _merge
label variable temp_les "economic status"   //temp_les=4: pensioner
gen d_se=(temp_les==2)  //dummy of being self-employed
label variable d_se "1(self-employed)"   


*******************************
* Household disposable income *
*******************************
bysort idhh: egen hhcon=sum(ils_dispy) //hh income, should be done before keeping only the target sample

//target sample 		
keep if temp_couples==1 &temp_choicehh!=. //target sample: flexible couples
//check data structure
bysort temp_idorigperson2: egen double mean_choicehh=mean(temp_choicehh)  //compute the mean of flag of hh choice for the same individual
assert mean_choicehh==1/($n_choices)^2  //for an individual in flexible couples, 1 option is chosen from ($n_choices)^2 options
assert lhw!=. & yem!=. & yse!=. if temp_singles==1 //make sure lhw, yse, yse are not missing for sample to be included in labour supply estimation

************
* Leisure  *
************
gen leisure=24*7-lhw - temp_aidhrs	
replace leisure=0 if leisure<0 														//define leisure for utility function		
label variable leisure "male leisure"

**************************
* generation of vbls     *
**************************
gen d50=(dag>=50)
lab var d50 "1(male age>=50)"
bysort temp_idorighh:egen d_with_elderly50=total(d50)  //up to here d_with_elderly60=the no. of elderly in hh* $n_choices
replace d_with_elderly50=(d_with_elderly50>0)
label variable d_with_elderly50 "1(living with people aged 50+)"

gen d55=(dag>=55)
lab var d55 "1(male age>=55)"

bysort temp_idorighh:egen d_with_elderly55=total(d55)  //up to here d_with_elderly60=the no. of elderly in hh* $n_choices
replace d_with_elderly55=(d_with_elderly55>0)
label variable d_with_elderly55 "1(living with people aged 55+)"

gen d60=(dag>=60)
lab var d60 "1(male age>=60)"

bysort temp_idorighh:egen d_with_elderly60=total(d60)  //up to here d_with_elderly60=the no. of elderly in hh* $n_choices
replace d_with_elderly60=(d_with_elderly60>0)
label variable d_with_elderly60 "1(living with people aged 60+)"

//dummy of living with elderly (aged>=65), including themselves
gen d65=(dag>=65)
lab var d65 "1(male age>=65)"

bysort temp_idorighh:egen d_with_elderly65=total(d65)  //up to here d_with_elderly60=the no. of elderly in hh* $n_choices
replace d_with_elderly65=(d_with_elderly65>0)
label variable d_with_elderly65 "1(living with people aged 65+)"

//dummy of living with elderly (aged>=70), including themselves
gen d70=(dag>=70)
lab var d70 "1(male age>=70)"

bysort temp_idorighh:egen d_with_elderly70=total(d70)  //up to here d_with_elderly60=the no. of elderly in hh* $n_choices
replace d_with_elderly70=(d_with_elderly70>0)
label variable d_with_elderly70 "1(living with people aged 70+)"

	label variable temp_d_ch "1(children aged 0-17)"
	label variable temp_d_ch2 "1(children aged 0-2)"
	label variable temp_d_ch6 "1(children aged 3-6)"
	label variable temp_d_ch12 "1(children aged 7-12)"
	label variable temp_d_ch17 "1(children aged 13-17)"

	
	label variable temp_n_ch "number of children aged 0-17"
	label variable temp_n_ch2 "number of children aged 0-2"
	label variable temp_n_ch6 "number of children aged 3-6"
	label variable temp_n_ch12 "number of children aged 7-12"
	label variable temp_n_ch17 "number of children aged 13-17"

gen d_owner=(amrtn==1|amrtn==2)  
label variable d_owner "house owner (on mortgage or outright)"

gen d_owner_out=(amrtn==2)  //own outright
label variable d_owner_out "house owner (outright)"

gen d_owner_mort=(amrtn==1)  //own on mortgage
label variable d_owner_out "house owner (on mortgage)"

gen d_renter_social=(amrtn==5)  //own on mortgage
label variable d_renter_social "house renter (social rented)"

*****************************************************************
add_partner_variables "dag"
******************************************************************
   
***********************************		
* Generation of variables squared *
***********************************
		foreach var in leisure  hhcon  {
			gen `var'2=(`var'^2) 
			label variable `var'2 "`var'^2"
		}
label variable leisure2 "male leisure^2"
  
gen temp_mean_age=(dag+sp_dag)/2   //partners' mean age
label variable temp_mean_age "partners' mean age"
gen temp_mean_age2=temp_mean_age^2  //partners' mean age squared
label variable temp_mean_age2 "partners' mean age^2"

//rescale partners' mean age and age^2
gen mean_age_100=temp_mean_age/100
label variable mean_age_100 "partners' mean age/100"

gen mean_age2_10000=temp_mean_age2/10000
label variable mean_age2_10000 "partners' mean age^2/10000"
		
//rescale male age and age^2
gen age_100=dag/100
label variable age_100 "male age/100"

gen age2_10000= temp_age2/10000
label variable age2_10000 "male age^2/10000"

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
label variable fixc_`x' "fixed cost for labour#`varlabel'"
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


******************************************************************************************************************
#delimit ;
global partner_variables
lhw
liwwh_1 
liwwh_2 
liwwh_3 
ln_liwwh 
liwwh 
liwwh2 
age_100
age2_10000 
lowas 
temp_les 
temp_l1_lhw 
temp_l1_lhw_dobs  
dgn 
ils_dispy 
leisure 
leisure2 
temp_dot_1 
temp_dot_2 
temp_dot_3 
temp_dot_4 

lei_hhcon_100 
lei_age_100 
lei_age2_10000 
lei_temp_n_ch 
lei_temp_d_ch2 
lei_temp_d_deh_H 
lei_temp_d_deh_M 
lei_temp_d_deh_L 
lei_temp_hhsize 
lei_temp_l1_lhw 
lei_temp_dot_1 
lei_temp_dot_2 
lei_temp_dot_3 
lei_temp_dot_4 

fixed_cost 
hrs_36plus 
hrs_below36 

fixc_temp_n_ch 
fixc_temp_d_ch2 
fixc_temp_d_deh_H 
fixc_temp_d_deh_M 
fixc_temp_d_deh_L 
 
temp_d_deh_H 
temp_d_deh_M 
temp_d_deh_L 

temp_disabled2 
fixc_temp_disabled2 
lei_temp_disabled2 
hrs_36plus_temp_disabled2 
hrs_below36_temp_disabled2

temp_dagpns 
fixc_temp_dagpns 
lei_temp_dagpns
hrs_36plus_temp_dagpns 
hrs_below36_temp_dagpns

temp_pensioner2 
fixc_temp_pensioner2 
lei_temp_pensioner2
hrs_36plus_temp_pensioner2 
hrs_below36_temp_pensioner2

temp_dhe_pcs 
fixc_temp_dhe_pcs 
lei_temp_dhe_pcs 
hrs_36plus_temp_dhe_pcs 
hrs_below36_temp_dhe_pcs 

temp_dhe_mcs 
fixc_temp_dhe_mcs 
lei_temp_dhe_mcs 
hrs_36plus_temp_dhe_mcs 
hrs_below36_temp_dhe_mcs 

	;
#delimit cr // cr stands for carriage return

******************************************************************************************************************
add_partner_variables "$partner_variables"
******************************************************************************************************************

label variable ils_dispy "male disposable income"
*change labels for the female partners ("male"-> "female")

foreach x in $partner_variables {
local varlabel : var label `x'
label variable sp_`x' "fe`varlabel'"
}

*****************************************************
* generating interactions of male amnd female vars  *
*****************************************************
gen lei_sp_lei=leisure*sp_leisure
label variable lei_sp_lei "male leisure#female leisure"    

cap drop  hrs36_sp_hrs36
gen hrs36_sp_hrs36 = hrs_36plus*sp_hrs_36plus 

cap drop  fixedc_sp_fixedc
gen fixedc_sp_fixedc = fixed_cost*sp_fixed_cost

cap drop  hrs36_sp_hrsbelow36
gen hrs36_sp_hrsbelow36 = hrs_36plus*sp_hrs_below36

lab var hrs36_sp_hrs36 "male hours over 36 * female hours over 36"
lab var fixedc_sp_fixedc "male work * female work"
lab var hrs36_sp_hrsbelow36 "male hours over 36 * female hours below 36"	

cap drop int_l1_lhw
gen int_l1_lhw = temp_l1_lhw * sp_temp_l1_lhw	
lab var int_l1_lhw "male lagged hours * female lagged hours" 	

cap drop int_liwwh 
gen int_liwwh = liwwh * sp_liwwh	
lab var int_liwwh "male liwwh * female liwwh" 	


* labels 

label variable sp_lei_age_100 "female leisure#female age/100"
label variable sp_lei_age2_10000 "female leisure#female age^2/10000"

label variable lei_temp_d_deh_H "male leisure#male high education (tertuary; deh = 5)"
label variable lei_temp_d_deh_M "male leisure#male middle education (up to post secondary; deh = 2-4)"
label variable lei_temp_d_deh_L "male leisure#male low education (up to lower secondary; deh = 0-1)"

label variable sp_lei_temp_d_deh_H "female leisure#female high education (tertuary; deh = 5)"
label variable sp_lei_temp_d_deh_M "female leisure#female middle education (up to post secondary; deh = 2-4)"
label variable sp_lei_temp_d_deh_L "female leisure#female low education (up to lower secondary; deh = 0-1)"
                         
label variable sp_hrs_36plus "1(female's weekly working hours>=36)"
label variable sp_hrs_below36 "1(female's weekly working hours<36)"

lab var hrs_36plus_temp_disabled2 "1(male's weekly working hours>=36)#1(disabled)"
lab var hrs_below36_temp_disabled2 "1(male's weekly working hours<36)#1(disabled)"
lab var fixc_temp_disabled2 "1(male's fixed cost)#1(disabled)"
lab var lei_temp_disabled2 "male leisure#1(disabled)"

lab var hrs_36plus_temp_dagpns "1(male's weekly working hours>=36)#1(retirement age)"
lab var hrs_below36_temp_dagpns "1(male's weekly working hours<36)#1(retirement age)"
lab var fixc_temp_dagpns "1(male's fixed cost)#1(retirement age)"
lab var lei_temp_dagpns "male leisure#1(retirement age)"

label variable sp_hrs_36plus_temp_disabled2 "1(female's weekly working hours>=36)#1(disabled)"
label variable sp_hrs_below36_temp_disabled2 "1(female's weekly working hours<36)#1(disabled)"
label variable sp_fixc_temp_disabled2 "1(female's fixed cost)#1(disabled)"
label variable sp_lei_temp_disabled2 "female leisure#1(disabled)"
			
label variable sp_hrs_36plus_temp_dagpns "1(female's weekly working hours>=36)#1(retirement age)"
label variable sp_hrs_below36_temp_dagpns "1(female's weekly working hours<36)#1(retirement age)"
label variable sp_fixc_temp_dagpns "1(female's fixed cost)#1(retirement age)"
label variable sp_lei_temp_dagpns "female leisure#1(retirement age)"			

label variable sp_hrs_36plus_temp_pensioner2 "1(female's weekly working hours>=36)#1(pensioner)"
label variable sp_hrs_below36_temp_pensioner2 "1(female's weekly working hours<36)#1(pensioner)"
label variable sp_fixc_temp_pensioner2 "1(female's fixed cost)#1(pensioner)"
label variable sp_lei_temp_pensioner2 "female leisure#1(pensioner)"			


	
*-------------------------------------------------------------------------------------------------------------
*couples working regimes: lhw*sp_lhw (5*5=25 choices)
*-------------------------------------------------------------------------------------------------------------	
gsort temp_idorigperson2 lhw sp_lhw //Place observations in ascending order of lhw sp_lhw within ascending order of person
bysort temp_idorigperson2:egen temp_hh_alt=seq() //give each working regime a label for the purpose
label var temp_hh_alt "household working regimes"

/*
label define temp_lab_hh_alt 1 "(0,0)" 2 " (0,10)" 3 "(0,20)" 4 "(0,30)" 5 "(0,40)" ///
6 "(10,0)" 7 "(10,10)" 8 "(10,20)" 9 "(10,30)" 10 "(10,40)" ///
11 "(20,0)" 12 "(20,10)" 13 "(20,20)" 14 "(20,30)" 15 "(20,40)" ///
16 "(30,0)" 17 "(30,10)" 18 "(30,20)" 19 "(30,30)" 20 "(30,40)" ///
21 "(40,0)" 22 "(40,10)" 23 "(40,20)" 24 "(40,30)" 25 "(40,40)"
*/
label define temp_lab_hh_alt ///
1 "(0,0)"    2 "(0,10)"    3 "(0,20)"    4 "(0,30)"    5 "(0,38)"    6 "(0,45)"    7 "(0,55)" ///
8 "(10,0)"   9 "(10,10)"  10 "(10,20)"  11 "(10,30)"  12 "(10,38)"  13 "(10,45)"  14 "(10,55)" ///
15 "(20,0)" 16 "(20,10)"  17 "(20,20)"  18 "(20,30)"  19 "(20,38)"  20 "(20,45)"  21 "(20,55)" ///
22 "(30,0)" 23 "(30,10)"  24 "(30,20)"  25 "(30,30)"  26 "(30,38)"  27 "(30,45)"  28 "(30,55)" ///
29 "(38,0)" 30 "(38,10)"  31 "(38,20)"  32 "(38,30)"  33 "(38,38)"  34 "(38,45)"  35 "(38,55)" ///
36 "(45,0)" 37 "(45,10)"  38 "(45,20)"  39 "(45,30)"  40 "(45,38)"  41 "(45,45)"  42 "(45,55)" ///
43 "(55,0)" 44 "(55,10)"  45 "(55,20)"  46 "(55,30)"  47 "(55,38)"  48 "(55,45)"  49 "(55,55)"


label values temp_hh_alt temp_lab_hh_alt
keep if dgn==1
drop if sp_dgn==. //drop obs with unmatched spouse data (1,300 observations deleted)
drop if sp_dgn==1  //(400 observations deleted), same sex couples???
assert dgn==1 &sp_dgn==0 //assert partners are of different genders
bysort temp_idorigperson2: egen min_hhcon=min(hhcon)
drop if min_hhcon<=0                        //consumption is not allowed to be 0 or negative for lslogit (9,700 observations deleted)
gen sim_flag=0  //new in v8

/* Create clean labels 
gen IncomeDiv100 = hhcon_100 
gen IncomeSqDiv10000 = hhcon2_10000 
gen MaleLeisure = leisure 
gen FemaleLeisure = sp_leisure 
gen MaleLeisureSq = leisure2 
gen FemaleLeisureSq = sp_leisure2 
gen MaleLeisure_FemaleLeisure = lei_sp_lei 
gen MaleLeisure_IncomeDiv100 = lei_hhcon_100 
gen FemaleLeisure_IncomeDiv100 = sp_lei_hhcon_100 
gen Hrs_36plus_Male = hrs_36plus 
gen Hrs_36plus_Female = sp_hrs_36plus 
gen Liwwh_Male = liwwh 
gen Liwwh_Female = sp_liwwh 
gen FixedCost_Disabled_Male = fixc_temp_disabled2
gen FixedCost_Disabled_Female = sp_fixc_temp_disabled2 
gen Hrs_below36_Disabled_Male = hrs_below36_disabled 
gen Hrs_below36_Disabled_Female = sp_hrs_below36_disabled 
gen FixedCost_Retirement_Age_Male = fixc_temp_dagpns
gen FixedCost_Retirement_Age_Female = sp_fixc_temp_dagpns
gen Hrs_below36_Retirement_Age_Male = hrs_below36_temp_dagpns
gen Hrs_below36_Retirement_Age_Female = sp_hrs_below36_temp_dagpns
*/

save UK_couples_wage`i',replace
}  //loop end for wage imputation method
log close
