**************************************************************************************************************************************
* 			Project: Simpaths_UK 
*           run EM to get the ils_dispy for sample of singles resulting from a 10% increase in gross wage
**************************************************************************************************************************************
global file_log="${log}/EM_UK_singles_elast-adult_ch"

cd "${path}/data"

capture log close
log using "$file_log", replace
pwd

foreach i in 1 2{   //loop begin for wage imputation method 
//local i=1  //only do for wage1
use UK_individuals_wage`i'-dropped_sample,clear
merge 1:1 idperson using temp_file-dropped_sample												//add additional information
drop _merge
keep if temp_alt_n==1  //reduce EUROMOD burden

replace yivwg=1.1*yivwg  //to be safe (new)
replace yem=1.1*yem    //increase gross wage by 10%
replace yse=1.1*yse    //increase gross wage by 10%
drop temp*  
sort idhh idperson

outsheet using "$em_input/$file_input.txt", replace nolabel  //create input data for UKMOD 
************************************************************
*						Run UKMOD with Stata
************************************************************
version 13
* Call EUROMOD 

capture erase "${em_output}/$file_output.txt"        //erase previous output file, this is done in case EUROMOD call from Stata fails, to be sure we are not opening an early run of the model
                                                           
shell "${em_exe}" -emPath "${em_models}" -sys "${policy_year}" -data "${file_input}"  -extSwitch "PAA=off"    //call EUROMOD 1:Program to call 2: path for folder 3: system name 4: dataset to use

*import EUROMOD RUN
insheet using "${em_output}/$file_output.txt", clear                                                            //import data from txt file in output folder 


gen sim_flag=1  //to indicate that these are simulated observations
rename ils_dispy sim_ils_dispy
rename yem sim_yem
rename yse sim_yse
bysort idhh: egen sim_hhcon=sum(sim_ils_dispy) //hh income, should be done before keeping only the target sample
keep idperson sim_ils_dispy sim_hhcon sim_yem sim_yse
save sim_1.1_UK_individuals_output_wage`i'-dropped_sample,replace
}  //loop end for wage imputation method


*=======================================================================
*           Extract the sample of "singles" and define variables
*=======================================================================
foreach i in 1 2{   //loop begin for wage imputation method 
local i=1
use sim_1.1_UK_individuals_output_wage`i'-dropped_sample,clear
merge 1:1 idperson using "uk_singles_wage`i'-dropped_sample.dta"
keep if _merge==3
drop _merge
su hhcon sim_hhcon
replace hhcon=sim_hhcon  //make hhcon=simulated hhcon
assert sim_hhcon==hhcon
//replace income-based regressors 
replace hhcon_100 = hhcon/100
replace hhcon2_10000 = hhcon_100^2
replace lei_hhcon_100 = leisure*hhcon_100

replace yem=sim_yem
replace yse=sim_yse

drop sim_*
gen sim_flag=1
preserve
keep if temp_singles_indep==1  /*& temp_adultchildflag==1*/ 
save sim_singles_indep_110_UK_individuals_output_wage`i'-dropped_sample,replace
restore

//sim_singles_dep_110_UK_individuals_output_wage`i'-dropped_sample
preserve
keep if temp_singles_dep==1
save sim_singles_dep_110_UK_individuals_output_wage`i'-dropped_sample,replace
restore

}  //loop end for wage imputation method

log close
