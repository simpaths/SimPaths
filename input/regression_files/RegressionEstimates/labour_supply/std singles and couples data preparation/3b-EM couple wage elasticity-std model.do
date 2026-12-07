**************************************************************************************************************************************
* 			Project: Simpaths_UK    
*run EM to get the ils_dispy for sample of singles resulting from a 10% increase in gross wage          
**************************************************************************************************************************************
global file_log="${log}/EM_UK_couples_elast-std model"

cd "${path}/data"

capture log close
log using "$file_log", replace
pwd

foreach i in 1 2{   //loop begin for wage imputation method 
local i=1  //only for wage1
foreach gender in 0 1{
//local gender =0 //just for testing 
use UK_individuals_wage`i',clear
merge 1:1 idperson using temp_file.dta												//add additional information
drop _merge
keep if temp_alt_nsq==1  //reduce UKMOD burden
replace yivwg=1.1*yivwg  if dgn==`gender' & temp_couples==1  //to be safe (new)
replace yem=1.1*yem if dgn==`gender' & temp_couples==1 //increase gross wage by 10%
replace yse=1.1*yse if dgn==`gender' & temp_couples==1   //increase gross wage by 10%
drop temp*
sort idhh idperson
outsheet using "$em_input/$file_input.txt", replace nolabel //create input data for UKMOD 
************************************************************
*						Run EUROMOD with Stata
************************************************************
version 13
* Call EUROMOD 
*DP: note that to produce correct results PAA should be switched off otherwise lhw is overwritten by this extension 

capture erase "${em_output}/$file_output.txt"        //erase previous output file, this is done in case EUROMOD call from Stata fails, to be sure we are not opening an early run of the model
                                                           
shell "${em_exe}" -emPath "${em_models}" -sys "${policy_year}" -data "${file_input}"  -extSwitch "PAA=off"   //call EUROMOD 1:Program to call 2: path for folder 3: system name 4: dataset to use

*import EUROMOD RUN

insheet using "${em_output}/$file_output.txt", clear                                 //import data from txt file in output folder 
gen sim_flag=1  //to indicate that these are simulated observations
rename ils_dispy sim_ils_dispy
rename yem sim_yem
rename yse sim_yse
bysort idhh: egen sim_hhcon=sum(sim_ils_dispy) //hh income, should be done before keeping only the target sample
keep if dgn==`gender'  //important for couples' data

keep idperson idpartner sim_ils_dispy sim_hhcon sim_yem sim_yse
if (`gender' == 0){
save sim_1.1female_UK_individuals_output_wage`i',replace
}
else{
save sim_1.1male_UK_individuals_output_wage`i',replace
}

} //loop end for gender
}  //loop end for wage imputation method

*=======================================================================
*           Extract the sample of couples and define variables (with simulated female wage) 
*=======================================================================
foreach i in 1 2{   //loop begin for wage imputation method 
local i=1  //only for wage1
use sim_1.1female_UK_individuals_output_wage`i',clear
drop idperson
rename idpartner idperson //for the puropose of merging with their partners
merge m:1 idperson using "uk_couples_wage`i'.dta"
keep if _merge==3  //only keep the target sample of couples
drop _merge
su hhcon sim_hhcon
replace hhcon=sim_hhcon  //make hhcon=simulated hhcon
assert sim_hhcon==hhcon
//replace income-based regressors 
replace hhcon_100 = hhcon/100
replace hhcon2_10000 = hhcon_100^2
replace lei_hhcon_100 = leisure*hhcon_100
replace sp_lei_hhcon_100 = sp_leisure*hhcon_100

drop sim_yem sim_yse  //there is no such vbls for female partners in uk_couples.dta
*replace sp_yem=sim_yem
*replace sp_yse=sim_yse

drop sim_*
gen sim_flag=10  //indicate that this is with simulated female partners wage
duplicates report idperson  //no duplicates
save sim_couples_1.1female_UK_output_wage`i',replace
}  //loop end for wage imputation method


*=======================================================================
*           Extract the sample of couples and define variables (with simulated male wage) 
*=======================================================================
foreach i in 1 2{   //loop begin for wage imputation method 
local i=1  //only for wage1
use sim_1.1male_UK_individuals_output_wage`i',clear
merge 1:1 idperson using "uk_couples_wage`i'.dta"
keep if _merge==3  //only keep the target sample of couples
drop _merge
su hhcon sim_hhcon
replace hhcon=sim_hhcon  //make hhcon=simulated hhcon
assert sim_hhcon==hhcon
//replace income-based regressors 
replace hhcon_100 = hhcon/100
replace hhcon2_10000 = hhcon_100^2
replace lei_hhcon_100 = leisure*hhcon_100
replace sp_lei_hhcon_100 = sp_leisure*hhcon_100

replace yem=sim_yem
replace yse=sim_yse

drop sim_*
gen sim_flag=11   //indicate that this is with simulated male partners wage
save sim_couples_1.1male_UK_output_wage`i',replace
}  //loop end for wage imputation method

log close
