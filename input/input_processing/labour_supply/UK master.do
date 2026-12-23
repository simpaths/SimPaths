***************************************************************************************
* 			UKMOD-UKHLS 
*			Master file using std model plus single adult chidren (split) hhs for UK
*            
*           Author: Zhechun He, Daria Popova   
*           Credit: Matteo Richiardi, Francesco Figari, David Rodriguez, Ashley Burdett  
*           Last revision: Daria Popova 18 Dec 2026   
***************************************************************************************
/*
Notes:
1/ Aidhrs (=hours of care provided) are subtracted from leisure for everyone in this version of estimates 
2/ This version uses 7 LS alternatives (0 hours + 6 positive hours)

* Decision made on 6 Feb 2026 
Labour supply estimates should include disabled people (in the wider definition) and should control for disability status
There is a (relatively minor) issue here in that UKMOD does not simulate disability benefits. 
Hence, when expanding the data to estimate LS, individuals who are observed as disabled and not in work 
would still receive disability benefits even in options involving work - including full-time work. 
In reality, it is likely that these people would lose at least some of their benefits if they chose to work. 

- This inconsistency is likely to put more explanatory power to the 'disability' flag - 
as in reality individuals might choose not to work because they are disabled and 
because they would lose (part of) their benefits otherwise, 
but the model only considers the first explanation. 
*/

clear all
set more off
set type double
set maxvar 30000
set matsize 1000
discard

*=======================================================================
*directories
*global main_path "D:\Dasha\ESSEX\_SimPaths\_SimPaths_UK\input_processing" /*MAIN: ADJUST IF NECESSARY */
global main_path "C:\Dasha\ESSEX\_Simpaths\_Simpaths_UK\input_processing" /*MAIN: ADJUST IF NECESSARY */

global path "${main_path}\labour_supply" 

global do_files "${path}/do" 
global do_files_std "${path}/do/std singles and couples data preparation" 
global do_files_adult_ch "${path}/do/adult children data preparation"
global do_files_specifications "${path}/do/model specifications"

adopath ++ "${do_files}/ADO" // Give project ADO folder priority

global local_data "${path}/data" //folder to store data produced

global log "${path}/log"
 
global results_wi "${path}/results/wage imputation" //folder to store wage imputation results and graphs 

global results "${path}/results" //folder to store results 

global results_hours "${path}/results/hours" //folder to store original hours distribution 

global summary_table "${path}/results/summary_table" //folder to store general summary tables for all models 

*=======================================================================
* UKMOD paths 
global em_models "${path}/UKMOD-PRIVATE"  //folder with the input, output etc. EUROMOD folders
global em_exe "C:\Program Files\EUROMOD\Executable\EM_ExecutableCaller.exe"  //executable for EUROMOD

global em_original "${em_models}/Input/Original" //EUROMOD original data folder

global em_input "${em_models}/Input/" //EUROMOD input folder
global em_output "${em_models}/Output/"  //EUROMOD output folder


global file_input = "UK_2019_c2"
global file_output="uk_2019_std"
global policy_year ="UK_2019"
global income_year "2019" 

*=======================================================================
* Globals used in Simpaths   

do "${main_path}\00_master_conditions.do"

*=======================================================================
* globals for additional UKHLS vars 
global UKHLSwaves "a b c d e f g h i j k l m n o" /*all waves*/
global UKHLS_panel_waves "b c d e f g h i j k l m n o"
global UKHLS_orig_data "D:\Dasha\UK-original-data\USoc\UKDA-6614-stata\stata\stata14_se\ukhls"
//global UKHLS_orig_data "D:\Dasha\UK-original-data\USoc\UKDA-6931-stata\stata\stata14_se\ukhls"

*=======================================================================
global time_series_factor = "${path}/external_data/time_series_factor.xlsx"

global impmethod "1" //predicted wages for everyone 
*global impmethod "2" //predicted wages for non-working, observed wages for working  
*=======================================================================

*-----------------------------------------------------------------------------------------------
* HOURS DISCRETISATION – UK 2019 
*-----------------------------------------------------------------------------------------------

*-----------------------------------------------------------------------------------------------
* 7 choices: non-work + 6 work brackets
* Representative hours are shown below.
*-----------------------------------------------------------------------------------------------
global n_choices = 7           // 7 choices: no work, plus 6 hours brackets. 						   
global n_workchoices = $n_choices - 1     // 6 choices with positive supply of hours, 1 choice with 0 hours. 	
global n_draws        = 10  // modify when computing elasticity 100 

*-----------------------------------------------------------------------------------------------
* Minimum hours defining each bracket
*-----------------------------------------------------------------------------------------------

global min_hours_1 = 6		// min hrs for [6,15] low part-time
global min_hours_2 = 16		// min hrs for [16,25]
global min_hours_3 = 26     // min hrs for [26,35] 
global min_hours_4 = 36     // min hrs for [36, 40] full-time
global min_hours_5 = 41     // min hrs for [41, 49] 
global min_hours_6 = 50     // min hrs for [50, inf]

*-----------------------------------------------------------------------------------------------
* Representative hours
*-----------------------------------------------------------------------------------------------

global hours_0 = 0
global hours_1 = 10       // [6,15] 
global hours_2 = 20       // [16,25]
global hours_3 = 30       // [26,35]
global hours_4 = 38       // [36, 40]
global hours_5 = 45       // [41, 49]
global hours_6 = 55       // [50, inf]

* globals for graphs 
global graph_singles_women  "0 10 20 30 38 45 55"
global graph_singles_men    "0 10 20 30 38 45 55"

global graph_couples ""
local i = 1

foreach w of global graph_singles_women {
    foreach m of global graph_singles_men {
        global graph_couples `"${graph_couples} `i' "`w'/`m'""'
        local ++i
    }
}


*=======================================================================
* Set Excel file

* Info sheet
putexcel set "$results/reg_labourSupplyUtility", sheet("Info") replace

* Description
putexcel A1  = ("Description:")
putexcel B1  = ("Regression estimates used by the UK labour supply process for the following subsamples:")
putexcel B2  = ("1- Singles, females ==> Single_Females")
putexcel B3  = ("2- Singles, males ==> Single_Males")
putexcel B4  = ("3- Couples with two labour flexible ==> Couples")
putexcel B5  = ("4- Singles with dependent, females ==> Single_Dep")
putexcel B6  = ("5- Singles with dependent, males ==> Single_Dep")
putexcel B7  = ("6- Adult children, females ==> SingleAC_Females")
putexcel B8  = ("7- Adult children, males ==> SingleAC_Males ")

* Labour supply alternatives used in this version (same for men and women)
putexcel A10 = ("This version uses 7 labour supply alternatives:")
putexcel B11 = ("Choice 0: 0 hours ==> non-employment alternative.")
putexcel B12 = ("Choice 1: 10 hours ==> 6–15 hours bracket.")
putexcel B13 = ("Choice 2: 20 hours ==> 16–25 hours bracket.")
putexcel B14 = ("Choice 3: 30 hours ==> 26–35 hours bracket.")
putexcel B15 = ("Choice 4: 38 hours ==> 36–40 hours bracket.")
putexcel B16 = ("Choice 5: 45 hours ==> 41–49 hours bracket.")
putexcel B17 = ("Choice 6: 55 hours ==> 50+ hours bracket.")

* Case-specific regressors
putexcel A20 = ("Case-specific regressors:")
putexcel B21 = ("Case-specific regressors are allowed to have different effects for different labour-supply choices.")
putexcel B22 = ("The number after the final underscore identifies the labour-supply choice (alternative) to which the coefficient applies.")
putexcel B23 = ("For example, eduDehC4Medium_Male_55 is the coefficient for medium male education for labour-supply choice 55.")
putexcel B24 = ("This is why the same variable may appear with different numbers, such as _1, _2, ... _55.")

* Notes
putexcel A27 = ("Notes:")
putexcel B28 = ("1/ Results for singles with dependent and adult children are based on a combined sample of two sexes.")
putexcel B29 = ("2/ Full leisure hours are used (without adjustments for care provided).")
putexcel B30 = ("3/ The subsample for single adult children is corrected to match the definition used in the initial populations (adultchildflag).")
putexcel B31 = ("4/ The disabled (incl those on disability benefits) are LS flexible, but controls for disability status are added to models.")
putexcel B32 = ("5/ Pensioners are also LS flexible, but controls for pensioner status are added to models.")
putexcel B33 = ("6/ Disability benefits & OA pensions are set equal to the amount in the observed choice (assumption B2)")

putexcel A35 = ("Last update: 18 Dec 2026 by Daria Popova")

*=======================================================================
*           std singles and couples
*=======================================================================

/*
//-input and output data 
do "$do_files_std\1-UK input and output data-std model.do"  //for std singles and couples, get wage estimates, impute wages in two ways, run UKMOD 

//-target samples
do "$do_files_std\2a-UK singles sample-std model.do"  //get sample for single and generate the vbls needed for ls (std singles)

do "$do_files_std\2b-UK couples sample-std model.do"  //get sample for couple and generate the vbls needed for ls (std couples)

//-run EM in preparation for computing elasticity
do "$do_files_std\3a-EM single wage elasticity-std model.do" //run UKMOD to get the ils_dispy for sample of singles resulting from a 10% increase in gross wage (std singles)*
do "$do_files_std\3b-EM couple wage elasticity-std model.do" //run UKMOD to get the ils_dispy for sample of couples resulting from a 10% increase in gross wage (std couples)


*=======================================================================
*           single adult children (split hhs)
*=======================================================================
//-input and output data 
do "$do_files_adult_ch\1-UK input and output data-dropped sample.do"  //for std singles and couples, get wage estimates, impute wages in two ways, run EM
do "$do_files_adult_ch\1a-relationship in hh.do"  //optional: relationship in hh

//-target samples
do "$do_files_adult_ch\2-UK singles sample-dropped sample.do"  //get sample for singles and generate the vbls needed for ls 

//-run UKMOD in preparation for computing elasticity
do "$do_files_adult_ch\3-EM single wage elasticity-adult_ch.do" //run UKMOD to get the ils_dispy for sample of singles resulting from a 10% increase in gross wage 
*/ 

/* 
*=======================================================================
*           LS models -clogit - 7 alternatives, final specification used for ESPON = baseline with full-time work dummies and liwwh 
*=======================================================================
*These globals have to be updated for the version of the LS model 
global results_ls "${path}/results\LS_vbaseline" //folder to store LS results - baseline model 
global sheet "LS_vbaseline"

//estimate ls for singles (std singles-indep), separately for women and men
do  "$do_files_specifications\4a-UK singles_indep_elast - baseline.do" 

//estimate ls for singles with dependent partner (std singles-dep), combined for women and men
do  "$do_files_specifications\4b-UK singles_dep_combined_genders_elast - baseline.do" 

//estimate ls for couples, both labour flexible 
do  "$do_files_specifications\4c-UK couples elast - baseline.do" 

//estimate ls for single adult children, combined for women and men    
do  "$do_files_specifications\4d-UK adult_ch_combined_genders_elast - baseline.do" 

*=======================================================================
*           LS models -clogit - 7 alternatives   
*=======================================================================
*These globals have to be updated for the version of the LS model 
global results_ls "${path}/results\LS_v1" //folder to store LS results - baseline model 
global sheet "LS_v1"

//estimate ls for singles (std singles-indep), separately for women and men
do  "$do_files_specifications\4a-UK singles_indep_elast - v1.do" 

//estimate ls for singles with dependent partner (std singles-dep), combined for women and men
do  "$do_files_specifications\4b-UK singles_dep_combined_genders_elast - v1.do" 

//estimate ls for couples, both labour flexible 
do  "$do_files_specifications\4c-UK couples elast - v1.do" 

//estimate ls for single adult children, combined for women and men    
do  "$do_files_specifications\4d-UK adult_ch_combined_genders_elast - v1.do" 


*=======================================================================
*           LS models -clogit - 7 alternatives   
*=======================================================================
*These globals have to be updated for the version of the LS model 
global results_ls "${path}/results\LS_v2" //folder to store LS results - baseline model 
global sheet "LS_v2"

//estimate ls for singles (std singles-indep), separately for women and men
do  "$do_files_specifications\4a-UK singles_indep_elast - v2.do" 

//estimate ls for singles with dependent partner (std singles-dep), combined for women and men
do  "$do_files_specifications\4b-UK singles_dep_combined_genders_elast - v2.do" 

//estimate ls for couples, both labour flexible 
do  "$do_files_specifications\4c-UK couples elast - v2.do" 

//estimate ls for single adult children, combined for women and men    
do  "$do_files_specifications\4d-UK adult_ch_combined_genders_elast - v2.do" 

*=======================================================================
*           LS models -clogit - 7 alternatives   
*=======================================================================
*These globals have to be updated for the version of the LS model 
global results_ls "${path}/results\LS_v3" //folder to store LS results - baseline model 
global sheet "LS_v3"

//estimate ls for singles (std singles-indep), separately for women and men
do  "$do_files_specifications\4a-UK singles_indep_elast - v3.do" 

//estimate ls for singles with dependent partner (std singles-dep), combined for women and men
do  "$do_files_specifications\4b-UK singles_dep_combined_genders_elast - v3.do" 

//estimate ls for couples, both labour flexible 
do  "$do_files_specifications\4c-UK couples elast - v3.do" 

//estimate ls for single adult children, combined for women and men    
do  "$do_files_specifications\4d-UK adult_ch_combined_genders_elast - v3.do" 

*=======================================================================
*           LS models -clogit - 7 alternatives  
*=======================================================================
*These globals have to be updated for the version of the LS model 
global results_ls "${path}/results\LS_v4" //folder to store LS results - baseline model 
global sheet "LS_v4"

//estimate ls for singles (std singles-indep), separately for women and men
do  "$do_files_specifications\4a-UK singles_indep_elast - v4.do" 

//estimate ls for singles with dependent partner (std singles-dep), combined for women and men
do  "$do_files_specifications\4b-UK singles_dep_combined_genders_elast - v4.do" 

//estimate ls for couples, both labour flexible 
do  "$do_files_specifications\4c-UK couples elast - v4.do" 

//estimate ls for single adult children, combined for women and men    
do  "$do_files_specifications\4d-UK adult_ch_combined_genders_elast - v4.do" 


*=======================================================================
*           LS models -clogit - 7 alternatives  
*=======================================================================
*These globals have to be updated for the version of the LS model 
global results_ls "${path}/results\LS_v5" //folder to store LS results - baseline model 
global sheet "LS_v5"

//estimate ls for singles (std singles-indep), separately for women and men
do  "$do_files_specifications\4a-UK singles_indep_elast - v5.do" 

//estimate ls for singles with dependent partner (std singles-dep), combined for women and men
do  "$do_files_specifications\4b-UK singles_dep_combined_genders_elast - v5.do" 

//estimate ls for couples, both labour flexible 
do  "$do_files_specifications\4c-UK couples elast - v5.do" 

//estimate ls for single adult children, combined for women and men    
do  "$do_files_specifications\4d-UK adult_ch_combined_genders_elast - v5.do" 


*=======================================================================
*           LS models -clogit - 7 alternatives   
*=======================================================================
*These globals have to be updated for the version of the LS model 
global results_ls "${path}/results\LS_v6" //folder to store LS results - baseline model 
global sheet "LS_v6"

//estimate ls for singles (std singles-indep), separately for women and men
do  "$do_files_specifications\4a-UK singles_indep_elast - v6.do" 

//estimate ls for singles with dependent partner (std singles-dep), combined for women and men
do  "$do_files_specifications\4b-UK singles_dep_combined_genders_elast - v6.do" 

//estimate ls for couples, both labour flexible 
do  "$do_files_specifications\4c-UK couples elast - v6.do" 

//estimate ls for single adult children, combined for women and men    
do  "$do_files_specifications\4d-UK adult_ch_combined_genders_elast - v6.do" 



*=======================================================================
*           LS models -clogit - 7 alternatives   
*=======================================================================
*These globals have to be updated for the version of the LS model 
global results_ls "${path}/results\LS_v7" //folder to store LS results - baseline model 
global sheet "LS_v7"

//estimate ls for singles (std singles-indep), separately for women and men
do  "$do_files_specifications\4a-UK singles_indep_elast - v7.do" 

//estimate ls for singles with dependent partner (std singles-dep), combined for women and men
do  "$do_files_specifications\4b-UK singles_dep_combined_genders_elast - v7.do" 

//estimate ls for couples, both labour flexible 
do  "$do_files_specifications\4c-UK couples elast - v7.do" 

//estimate ls for single adult children, combined for women and men    
do  "$do_files_specifications\4d-UK adult_ch_combined_genders_elast - v7.do" 



*=======================================================================
*           LS models -clogit - 7 alternatives   
*=======================================================================
*These globals have to be updated for the version of the LS model 
global results_ls "${path}/results\LS_v8" //folder to store LS results - baseline model 
global sheet "LS_v8"

//estimate ls for singles (std singles-indep), separately for women and men
do  "$do_files_specifications\4a-UK singles_indep_elast - v8.do" 

//estimate ls for singles with dependent partner (std singles-dep), combined for women and men
do  "$do_files_specifications\4b-UK singles_dep_combined_genders_elast - v8.do" 

//estimate ls for couples, both labour flexible 
do  "$do_files_specifications\4c-UK couples elast - v8.do" 

//estimate ls for single adult children, combined for women and men    
do  "$do_files_specifications\4d-UK adult_ch_combined_genders_elast - v8.do" 



*=======================================================================
*           LS models -clogit - 7 alternatives   
*=======================================================================
*These globals have to be updated for the version of the LS model 
global results_ls "${path}/results\LS_v9" //folder to store LS results - baseline model 
global sheet "LS_v9"

//estimate ls for singles (std singles-indep), separately for women and men
do  "$do_files_specifications\4a-UK singles_indep_elast - v9.do" 

//estimate ls for singles with dependent partner (std singles-dep), combined for women and men
do  "$do_files_specifications\4b-UK singles_dep_combined_genders_elast - v9.do" 

//estimate ls for couples, both labour flexible 
do  "$do_files_specifications\4c-UK couples elast - v9.do" 

//estimate ls for single adult children, combined for women and men    
do  "$do_files_specifications\4d-UK adult_ch_combined_genders_elast - v9.do" 


*=======================================================================
*           LS models -clogit - 7 alternatives   
*=======================================================================
*These globals have to be updated for the version of the LS model 
global results_ls "${path}/results\LS_v10" //folder to store LS results - baseline model 
global sheet "LS_v10"

//estimate ls for singles (std singles-indep), separately for women and men
do  "$do_files_specifications\4a-UK singles_indep_elast - v10.do" 

//estimate ls for singles with dependent partner (std singles-dep), combined for women and men
do  "$do_files_specifications\4b-UK singles_dep_combined_genders_elast - v10.do" 

//estimate ls for couples, both labour flexible 
do  "$do_files_specifications\4c-UK couples elast - v10.do" 

//estimate ls for single adult children, combined for women and men    
do  "$do_files_specifications\4d-UK adult_ch_combined_genders_elast - v10.do" 


*=======================================================================
*           LS models -clogit - 7 alternatives   
*=======================================================================
*These globals have to be updated for the version of the LS model 
global results_ls "${path}/results\LS_v11" //folder to store LS results - baseline model 
global sheet "LS_v11"

//estimate ls for singles (std singles-indep), separately for women and men
do  "$do_files_specifications\4a-UK singles_indep_elast - v11.do" 

//estimate ls for singles with dependent partner (std singles-dep), combined for women and men
do  "$do_files_specifications\4b-UK singles_dep_combined_genders_elast - v11.do" 

//estimate ls for couples, both labour flexible 
do  "$do_files_specifications\4c-UK couples elast - v11.do" 

//estimate ls for single adult children, combined for women and men    
do  "$do_files_specifications\4d-UK adult_ch_combined_genders_elast - v11.do" 


*=======================================================================
*           LS models -clogit - 7 alternatives   
*=======================================================================
*These globals have to be updated for the version of the LS model 
global results_ls "${path}/results\LS_v12" //folder to store LS results - baseline model 
global sheet "LS_v12"

//estimate ls for singles (std singles-indep), separately for women and men
do  "$do_files_specifications\4a-UK singles_indep_elast - v12.do" 

//estimate ls for singles with dependent partner (std singles-dep), combined for women and men
do  "$do_files_specifications\4b-UK singles_dep_combined_genders_elast - v12.do" 

//estimate ls for couples, both labour flexible 
do  "$do_files_specifications\4c-UK couples elast - v12.do" 

//estimate ls for single adult children, combined for women and men    
do  "$do_files_specifications\4d-UK adult_ch_combined_genders_elast - v12.do" 


*=======================================================================
*           LS models -clogit - 7 alternatives   
*=======================================================================
*These globals have to be updated for the version of the LS model 
global results_ls "${path}/results\LS_v13" //folder to store LS results - baseline model 
global sheet "LS_v13"

//estimate ls for singles (std singles-indep), separately for women and men
do  "$do_files_specifications\4a-UK singles_indep_elast - v13.do" 

//estimate ls for singles with dependent partner (std singles-dep), combined for women and men
do  "$do_files_specifications\4b-UK singles_dep_combined_genders_elast - v13.do" 

//estimate ls for couples, both labour flexible 
do  "$do_files_specifications\4c-UK couples elast - v13.do" 

//estimate ls for single adult children, combined for women and men    
do  "$do_files_specifications\4d-UK adult_ch_combined_genders_elast - v13.do" 


*=======================================================================
*           LS models -clogit - 7 alternatives   
*=======================================================================
*These globals have to be updated for the version of the LS model 
global results_ls "${path}/results\LS_v14" //folder to store LS results - baseline model 
global sheet "LS_v14"

//estimate ls for singles (std singles-indep), separately for women and men
do  "$do_files_specifications\4a-UK singles_indep_elast - v14.do" 

//estimate ls for singles with dependent partner (std singles-dep), combined for women and men
do  "$do_files_specifications\4b-UK singles_dep_combined_genders_elast - v14.do" 

//estimate ls for couples, both labour flexible 
do  "$do_files_specifications\4c-UK couples elast - v14.do" 

//estimate ls for single adult children, combined for women and men    
do  "$do_files_specifications\4d-UK adult_ch_combined_genders_elast - v14.do" 
*/

*=======================================================================
*           LS models -clogit - 7 alternatives  
*=======================================================================
*These globals have to be updated for the version of the LS model 
global results_ls "${path}/results\LS_vfinal" //folder to store LS results - baseline model 
global sheet "LS_vfinal"

//estimate ls for singles (std singles-indep), separately for women and men
do  "$do_files_specifications\4a-UK singles_indep_elast - vfinal.do" 

//estimate ls for singles with dependent partner (std singles-dep), combined for women and men
do  "$do_files_specifications\4b-UK singles_dep_combined_genders_elast - vfinal.do" 

//estimate ls for couples, both labour flexible 
do  "$do_files_specifications\4c-UK couples elast - vfinal.do" 

//estimate ls for single adult children, combined for women and men    
do  "$do_files_specifications\4d-UK adult_ch_combined_genders_elast - vfinal.do" 





