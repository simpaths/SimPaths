****************************************************************
*			Labour supply estimation for couples 
****************************************************************

global file_log="${log}/UK_couples_elast"   

*Housekeeping
capture log close

log using "$file_log", replace
cd "${path}/data"


*=======================================================================
*           estimate hours of work for couples with female and male partners
*   Note: it is fine to use temp_idorigperson2 to be the couple's identifier 
*         as this is cross-sectional data and the partner does not vary
*=======================================================================
use UK_couples_wage$impmethod,clear

****************************************************************************************************************************************************
#delimit ;
global vars 
hhcon_100 
hhcon2_10000 
leisure 
sp_leisure 
leisure2 
sp_leisure2 
lei_sp_lei 
lei_hhcon_100 
sp_lei_hhcon_100 

hrs_36plus 
sp_hrs_36plus 

fixc_temp_disabled2 
sp_fixc_temp_disabled2 
hrs_below36_temp_disabled2 
sp_hrs_below36_temp_disabled2 

fixc_temp_pensioner2
sp_fixc_temp_pensioner2
hrs_below36_temp_pensioner2 
sp_hrs_below36_temp_pensioner2

hrs_below36_temp_dhe_pcs 
sp_hrs_below36_temp_dhe_pcs 
hrs_below36_temp_dhe_mcs
sp_hrs_below36_temp_dhe_mcs

	;
#delimit cr // cr stands for carriage return
/*

fixc_temp_dhe_pcs 
sp_fixc_temp_dhe_pcs 

fixc_temp_dhe_mcs 
sp_fixc_temp_dhe_mcs 

hrs_36plus_temp_dhe_pcs 
sp_hrs_36plus_temp_dhe_pcs 
hrs_36plus_temp_dhe_mcs
sp_hrs_36plus_temp_dhe_mcs

*/

asclogit temp_choicehh $vars,  case(temp_idorigperson2) alt(temp_seq)  basealternative(0) casevars(/*liwwh sp_liwwh liwwh2 sp_liwwh2*/ temp_l1_lhw sp_temp_l1_lhw ) nocons 
*****************************************************************************************************************************************************

estat alt

/*******************************************************************/
* Eigenvalue stability check 

matrix V = e(V)

preserve
clear
svmat double V

forvalues r = 1/2 {
    egen rowsum = rowtotal(*)
    drop if rowsum == 0
    drop rowsum
    xpose, clear
}

mkmat *, matrix(V_trimmed)
matrix list V_trimmed
restore

matrix symeigen X lambda = V_trimmed

scalar max_eig   = lambda[1,1]
scalar min_eig   = lambda[1, colsof(lambda)]
scalar min_ratio = min_eig / max_eig

if max_eig < 1.0e-12 {
    display as error "CRITICAL ERROR: asclogit VCV near singular"
    display as error "Max eigenvalue = " max_eig
    exit 999
}
display "  Max eigenvalue      = " max_eig

if min_ratio < 1.0e-12 {
    display as error "ERROR: asclogit VCV ill-conditioned"
    display as error "Min/Max eigenvalue ratio = " min_ratio
    exit 506
}
display "  Min eigenvalue      = " min_eig
display "  Min/Max eigen ratio = " min_ratio

display "asclogit VCV stability check passed"


/*******************************************************************/

gen ll = (e(ll))

eststo couples_wage$impmethod
capture drop sample_couples
gen sample_couples=(e(sample))


//version 13

//////////////////////////////
//output estimation results //
//////////////////////////////
* output labels 
putexcel set "$results/reg_labourSupplyUtility", sheet("Couples") modify

//////////////////////////////
// output estimation results //
//////////////////////////////
* output labels 
putexcel set "$results/reg_labourSupplyUtility", sheet("Couples") modify

* Row headers
putexcel A1  = "REGRESSOR"
putexcel A2  = "IncomeDiv100"
putexcel A3  = "IncomeSqDiv10000"
putexcel A4  = "MaleLeisure"
putexcel A5  = "FemaleLeisure"
putexcel A6  = "MaleLeisureSq"
putexcel A7  = "FemaleLeisureSq"
putexcel A8  = "MaleLeisure_FemaleLeisure"
putexcel A9  = "MaleLeisure_IncomeDiv100"
putexcel A10 = "FemaleLeisure_IncomeDiv100"
putexcel A11 = "Hrs36Plus_Male"
putexcel A12 = "Hrs36Plus_Female"

* Disability interactions
putexcel A13 = "FixedCost_Disabled_Male"
putexcel A14 = "FixedCost_Disabled_Female"
putexcel A15 = "HrsBelow36_Disabled_Male"
putexcel A16 = "HrsBelow36_Disabled_Female"

* Pensioner interactions
putexcel A17 = "FixedCost_Pensioner_Male"
putexcel A18 = "FixedCost_Pensioner_Female"
putexcel A19 = "HrsBelow36_Pensioner_Male"
putexcel A20 = "HrsBelow36_Pensioner_Female"

* Health interactions
putexcel A21 = "HrsBelow36_HealthPhysicalPcs_Male"
putexcel A22 = "HrsBelow36_HealthPhysicalPcs_Female"
putexcel A23 = "HrsBelow36_HealthMentalMcs_Male"
putexcel A24 = "HrsBelow36_HealthMentalMcs_Female"

* Labour supply interactions
putexcel A25  = "labHrsWorkWeekL1_Male_01"
putexcel A26  = "labHrsWorkWeekL1_Female_01"
putexcel A27  = "labHrsWorkWeekL1_Male_02"
putexcel A28  = "labHrsWorkWeekL1_Female_02"
putexcel A29  = "labHrsWorkWeekL1_Male_03"
putexcel A30  = "labHrsWorkWeekL1_Female_03"
putexcel A31  = "labHrsWorkWeekL1_Male_04"
putexcel A32  = "labHrsWorkWeekL1_Female_04"
putexcel A33  = "labHrsWorkWeekL1_Male_05"
putexcel A34  = "labHrsWorkWeekL1_Female_05"
putexcel A35  = "labHrsWorkWeekL1_Male_06"
putexcel A36  = "labHrsWorkWeekL1_Female_06"

putexcel A37  = "labHrsWorkWeekL1_Male_10"
putexcel A38  = "labHrsWorkWeekL1_Female_10"
putexcel A39  = "labHrsWorkWeekL1_Male_11"
putexcel A40  = "labHrsWorkWeekL1_Female_11"
putexcel A41  = "labHrsWorkWeekL1_Male_12"
putexcel A42  = "labHrsWorkWeekL1_Female_12"
putexcel A43  = "labHrsWorkWeekL1_Male_13"
putexcel A44  = "labHrsWorkWeekL1_Female_13"
putexcel A45  = "labHrsWorkWeekL1_Male_14"
putexcel A46  = "labHrsWorkWeekL1_Female_14"
putexcel A47  = "labHrsWorkWeekL1_Male_15"
putexcel A48  = "labHrsWorkWeekL1_Female_15"
putexcel A49  = "labHrsWorkWeekL1_Male_16"
putexcel A50  = "labHrsWorkWeekL1_Female_16"

putexcel A51  = "labHrsWorkWeekL1_Male_20"
putexcel A52  = "labHrsWorkWeekL1_Female_20"
putexcel A53  = "labHrsWorkWeekL1_Male_21"
putexcel A54  = "labHrsWorkWeekL1_Female_21"
putexcel A55  = "labHrsWorkWeekL1_Male_22"
putexcel A56  = "labHrsWorkWeekL1_Female_22"
putexcel A57  = "labHrsWorkWeekL1_Male_23"
putexcel A58  = "labHrsWorkWeekL1_Female_23"
putexcel A59  = "labHrsWorkWeekL1_Male_24"
putexcel A60  = "labHrsWorkWeekL1_Female_24"
putexcel A61  = "labHrsWorkWeekL1_Male_25"
putexcel A62  = "labHrsWorkWeekL1_Female_25"
putexcel A63  = "labHrsWorkWeekL1_Male_26"
putexcel A64  = "labHrsWorkWeekL1_Female_26"

putexcel A65  = "labHrsWorkWeekL1_Male_30"
putexcel A66  = "labHrsWorkWeekL1_Female_30"
putexcel A67  = "labHrsWorkWeekL1_Male_31"
putexcel A68  = "labHrsWorkWeekL1_Female_31"
putexcel A69  = "labHrsWorkWeekL1_Male_32"
putexcel A70  = "labHrsWorkWeekL1_Female_32"
putexcel A71  = "labHrsWorkWeekL1_Male_33"
putexcel A72  = "labHrsWorkWeekL1_Female_33"
putexcel A73  = "labHrsWorkWeekL1_Male_34"
putexcel A74  = "labHrsWorkWeekL1_Female_34"
putexcel A75  = "labHrsWorkWeekL1_Male_35"
putexcel A76  = "labHrsWorkWeekL1_Female_35"
putexcel A77  = "labHrsWorkWeekL1_Male_36"
putexcel A78  = "labHrsWorkWeekL1_Female_36"

putexcel A79  = "labHrsWorkWeekL1_Male_40"
putexcel A80  = "labHrsWorkWeekL1_Female_40"
putexcel A81  = "labHrsWorkWeekL1_Male_41"
putexcel A82  = "labHrsWorkWeekL1_Female_41"
putexcel A83  = "labHrsWorkWeekL1_Male_42"
putexcel A84  = "labHrsWorkWeekL1_Female_42"
putexcel A85  = "labHrsWorkWeekL1_Male_43"
putexcel A86  = "labHrsWorkWeekL1_Female_43"
putexcel A87  = "labHrsWorkWeekL1_Male_44"
putexcel A88  = "labHrsWorkWeekL1_Female_44"
putexcel A89  = "labHrsWorkWeekL1_Male_45"
putexcel A90  = "labHrsWorkWeekL1_Female_45"
putexcel A91  = "labHrsWorkWeekL1_Male_46"
putexcel A92  = "labHrsWorkWeekL1_Female_46"

putexcel A93  = "labHrsWorkWeekL1_Male_50"
putexcel A94  = "labHrsWorkWeekL1_Female_50"
putexcel A95  = "labHrsWorkWeekL1_Male_51"
putexcel A96  = "labHrsWorkWeekL1_Female_51"
putexcel A97  = "labHrsWorkWeekL1_Male_52"
putexcel A98  = "labHrsWorkWeekL1_Female_52"
putexcel A99  = "labHrsWorkWeekL1_Male_53"
putexcel A100 = "labHrsWorkWeekL1_Female_53"
putexcel A101 = "labHrsWorkWeekL1_Male_54"
putexcel A102 = "labHrsWorkWeekL1_Female_54"
putexcel A103 = "labHrsWorkWeekL1_Male_55"
putexcel A104 = "labHrsWorkWeekL1_Female_55"
putexcel A105 = "labHrsWorkWeekL1_Male_56"
putexcel A106 = "labHrsWorkWeekL1_Female_56"

putexcel A107 = "labHrsWorkWeekL1_Male_60"
putexcel A108 = "labHrsWorkWeekL1_Female_60"
putexcel A109 = "labHrsWorkWeekL1_Male_61"
putexcel A110 = "labHrsWorkWeekL1_Female_61"
putexcel A111 = "labHrsWorkWeekL1_Male_62"
putexcel A112 = "labHrsWorkWeekL1_Female_62"
putexcel A113 = "labHrsWorkWeekL1_Male_63"
putexcel A114 = "labHrsWorkWeekL1_Female_63"
putexcel A115 = "labHrsWorkWeekL1_Male_64"
putexcel A116 = "labHrsWorkWeekL1_Female_64"
putexcel A117 = "labHrsWorkWeekL1_Male_65"
putexcel A118 = "labHrsWorkWeekL1_Female_65"
putexcel A119 = "labHrsWorkWeekL1_Male_66"
putexcel A120 = "labHrsWorkWeekL1_Female_66"



* Column headers

putexcel B1  = "COEFFICIENT"
putexcel C1  = "IncomeDiv100"
putexcel D1  = "IncomeSqDiv10000"
putexcel E1  = "MaleLeisure"
putexcel F1  = "FemaleLeisure"
putexcel G1  = "MaleLeisureSq"
putexcel H1  = "FemaleLeisureSq"
putexcel I1  = "MaleLeisure_FemaleLeisure"
putexcel J1  = "MaleLeisure_IncomeDiv100"
putexcel K1  = "FemaleLeisure_IncomeDiv100"
putexcel L1  = "Hrs36Plus_Male"
putexcel M1  = "Hrs36Plus_Female"

* Disability interactions
putexcel N1  = "FixedCost_Disabled_Male"
putexcel O1  = "FixedCost_Disabled_Female"
putexcel P1  = "HrsBelow36_Disabled_Male"
putexcel Q1  = "HrsBelow36_Disabled_Female"

* Pensioner interactions
putexcel R1  = "FixedCost_Pensioner_Male"
putexcel S1  = "FixedCost_Pensioner_Female"
putexcel T1  = "HrsBelow36_Pensioner_Male"
putexcel U1  = "HrsBelow36_Pensioner_Female"

* Health interactions
putexcel V1  = "HrsBelow36_HealthPhysicalPcs_Male"
putexcel W1  = "HrsBelow36_HealthPhysicalPcs_Female"
putexcel X1  = "HrsBelow36_HealthMentalMcs_Male"
putexcel Y1  = "HrsBelow36_HealthMentalMcs_Female"

* Labour supply interactions
putexcel Z1  = "labHrsWorkWeekL1_Male_01"
putexcel AA1 = "labHrsWorkWeekL1_Female_01"
putexcel AB1 = "labHrsWorkWeekL1_Male_02"
putexcel AC1 = "labHrsWorkWeekL1_Female_02"
putexcel AD1 = "labHrsWorkWeekL1_Male_03"
putexcel AE1 = "labHrsWorkWeekL1_Female_03"
putexcel AF1 = "labHrsWorkWeekL1_Male_04"
putexcel AG1 = "labHrsWorkWeekL1_Female_04"
putexcel AH1 = "labHrsWorkWeekL1_Male_05"
putexcel AI1 = "labHrsWorkWeekL1_Female_05"
putexcel AJ1 = "labHrsWorkWeekL1_Male_06"
putexcel AK1 = "labHrsWorkWeekL1_Female_06"

putexcel AL1 = "labHrsWorkWeekL1_Male_10"
putexcel AM1 = "labHrsWorkWeekL1_Female_10"
putexcel AN1 = "labHrsWorkWeekL1_Male_11"
putexcel AO1 = "labHrsWorkWeekL1_Female_11"
putexcel AP1 = "labHrsWorkWeekL1_Male_12"
putexcel AQ1 = "labHrsWorkWeekL1_Female_12"
putexcel AR1 = "labHrsWorkWeekL1_Male_13"
putexcel AS1 = "labHrsWorkWeekL1_Female_13"
putexcel AT1 = "labHrsWorkWeekL1_Male_14"
putexcel AU1 = "labHrsWorkWeekL1_Female_14"
putexcel AV1 = "labHrsWorkWeekL1_Male_15"
putexcel AW1 = "labHrsWorkWeekL1_Female_15"
putexcel AX1 = "labHrsWorkWeekL1_Male_16"
putexcel AY1 = "labHrsWorkWeekL1_Female_16"

putexcel AZ1 = "labHrsWorkWeekL1_Male_20"
putexcel BA1 = "labHrsWorkWeekL1_Female_20"
putexcel BB1 = "labHrsWorkWeekL1_Male_21"
putexcel BC1 = "labHrsWorkWeekL1_Female_21"
putexcel BD1 = "labHrsWorkWeekL1_Male_22"
putexcel BE1 = "labHrsWorkWeekL1_Female_22"
putexcel BF1 = "labHrsWorkWeekL1_Male_23"
putexcel BG1 = "labHrsWorkWeekL1_Female_23"
putexcel BH1 = "labHrsWorkWeekL1_Male_24"
putexcel BI1 = "labHrsWorkWeekL1_Female_24"
putexcel BJ1 = "labHrsWorkWeekL1_Male_25"
putexcel BK1 = "labHrsWorkWeekL1_Female_25"
putexcel BL1 = "labHrsWorkWeekL1_Male_26"
putexcel BM1 = "labHrsWorkWeekL1_Female_26"

putexcel BN1 = "labHrsWorkWeekL1_Male_30"
putexcel BO1 = "labHrsWorkWeekL1_Female_30"
putexcel BP1 = "labHrsWorkWeekL1_Male_31"
putexcel BQ1 = "labHrsWorkWeekL1_Female_31"
putexcel BR1 = "labHrsWorkWeekL1_Male_32"
putexcel BS1 = "labHrsWorkWeekL1_Female_32"
putexcel BT1 = "labHrsWorkWeekL1_Male_33"
putexcel BU1 = "labHrsWorkWeekL1_Female_33"
putexcel BV1 = "labHrsWorkWeekL1_Male_34"
putexcel BW1 = "labHrsWorkWeekL1_Female_34"
putexcel BX1 = "labHrsWorkWeekL1_Male_35"
putexcel BY1 = "labHrsWorkWeekL1_Female_35"
putexcel BZ1 = "labHrsWorkWeekL1_Male_36"
putexcel CA1 = "labHrsWorkWeekL1_Female_36"

putexcel CB1 = "labHrsWorkWeekL1_Male_40"
putexcel CC1 = "labHrsWorkWeekL1_Female_40"
putexcel CD1 = "labHrsWorkWeekL1_Male_41"
putexcel CE1 = "labHrsWorkWeekL1_Female_41"
putexcel CF1 = "labHrsWorkWeekL1_Male_42"
putexcel CG1 = "labHrsWorkWeekL1_Female_42"
putexcel CH1 = "labHrsWorkWeekL1_Male_43"
putexcel CI1 = "labHrsWorkWeekL1_Female_43"
putexcel CJ1 = "labHrsWorkWeekL1_Male_44"
putexcel CK1 = "labHrsWorkWeekL1_Female_44"
putexcel CL1 = "labHrsWorkWeekL1_Male_45"
putexcel CM1 = "labHrsWorkWeekL1_Female_45"
putexcel CN1 = "labHrsWorkWeekL1_Male_46"
putexcel CO1 = "labHrsWorkWeekL1_Female_46"

putexcel CP1 = "labHrsWorkWeekL1_Male_50"
putexcel CQ1 = "labHrsWorkWeekL1_Female_50"
putexcel CR1 = "labHrsWorkWeekL1_Male_51"
putexcel CS1 = "labHrsWorkWeekL1_Female_51"
putexcel CT1 = "labHrsWorkWeekL1_Male_52"
putexcel CU1 = "labHrsWorkWeekL1_Female_52"
putexcel CV1 = "labHrsWorkWeekL1_Male_53"
putexcel CW1 = "labHrsWorkWeekL1_Female_53"
putexcel CX1 = "labHrsWorkWeekL1_Male_54"
putexcel CY1 = "labHrsWorkWeekL1_Female_54"
putexcel CZ1 = "labHrsWorkWeekL1_Male_55"
putexcel DA1 = "labHrsWorkWeekL1_Female_55"
putexcel DB1 = "labHrsWorkWeekL1_Male_56"
putexcel DC1 = "labHrsWorkWeekL1_Female_56"

putexcel DD1 = "labHrsWorkWeekL1_Male_60"
putexcel DE1 = "labHrsWorkWeekL1_Female_60"
putexcel DF1 = "labHrsWorkWeekL1_Male_61"
putexcel DG1 = "labHrsWorkWeekL1_Female_61"
putexcel DH1 = "labHrsWorkWeekL1_Male_62"
putexcel DI1 = "labHrsWorkWeekL1_Female_62"
putexcel DJ1 = "labHrsWorkWeekL1_Male_63"
putexcel DK1 = "labHrsWorkWeekL1_Female_63"
putexcel DL1 = "labHrsWorkWeekL1_Male_64"
putexcel DM1 = "labHrsWorkWeekL1_Female_64"
putexcel DN1 = "labHrsWorkWeekL1_Male_65"
putexcel DO1 = "labHrsWorkWeekL1_Female_65"
putexcel DP1 = "labHrsWorkWeekL1_Male_66"
putexcel DQ1 = "labHrsWorkWeekL1_Female_66"


* output coefficients 
matrix results=e(b)'
putexcel B2 = matrix(results /*, names*/ ) //names nformat(number_d2)  //write in Excel from cell B2 

* output variance-covariance matrix 
matrix results=e(V)
putexcel C2 = matrix(results /*, names*/ ) //names nformat(number_d2)  //write e(V) in Excel from cell C2 

******************
*Predict choices *
******************

*predictions from the model, we store epsilons required for counterfactuals and predicted probabilities
predict double pred_prob 											//predicted probabilities (deterministic)
predict double pred_utility , xb										//deterministic component of utility
sum pred_utility 

/*
*method 1 															
*the highest deterministic utility is chosen
bys temp_idorigperson2: egen double max_utility1=max(pred_utility)		//for each agent var with highest utility 
gen pred_choicehh1=(max_utility1==pred_utility)						//dummy for predicted choices

gen pred_lhw1=lhw if pred_choicehh1==1									//male predicted hours of work pred_lhw
gen pred_sp_lhw1=sp_lhw if pred_choicehh1==1									//female predicted hours of work pred_lhw

bys temp_idorigperson2: egen temp_pred_lhw1=total(pred_lhw1)				//expand pred_lhw to all alternatives
replace pred_lhw1=temp_pred_lhw1									//expand pred_lhw to all alternatives

bys temp_idorigperson2: egen temp_pred_sp_lhw1=total(pred_sp_lhw1)				//expand pred_sp_lhw to all alternatives
replace pred_sp_lhw1=temp_pred_sp_lhw1									//expand pred_sp_lhw to all alternatives
*/

*method 2

*the highest utility=deterministic+stochastic is chosen

set seed 339487731
gen double epsilon2= -log(-log(runiform()))	 						//random draw from an extreme value distribution (required for counterfactual)
gen double pred_utility2= pred_utility+epsilon2 					//utility=deterministic utility+stochastic utility
bys temp_idorigperson2: egen double max_utility2=max(pred_utility2) 		//for each agent highest utility 
gen pred_choicehh2=(max_utility2==pred_utility2) 					//dummy for predicted choices

gen pred_lhw2=lhw if pred_choicehh2==1							//male predicted hours of work
gen pred_sp_lhw2=sp_lhw if pred_choicehh2==1							//female predicted hours of work

bys temp_idorigperson2: egen temp_pred_lhw2=total(pred_lhw2) 				//expand pred_lhw2 to all alternatives
replace pred_lhw2=temp_pred_lhw2 								//expand pred_lhw2 to all alternatives

bys temp_idorigperson2: egen temp_pred_sp_lhw2=total(pred_sp_lhw2) 				//expand pred_sp_lhw2 to all alternatives
replace pred_sp_lhw2=temp_pred_sp_lhw2 								//expand pred_sp_lhw2 to all alternatives


**hours fit (histograms for two genders with 2 utility prediction methods)


*foreach j in 1 2{ //loop begin for utility prediction method 

//////////////////////////////////////////
/// Hours fit graph (histogram, couples) //
//////////////////////////////////////////
/*
twoway ///
    (histogram temp_hh_alt if temp_choicehh==1, ///
        discrete ///
        xlabel(1(1)49, valuelabel angle(45) labsize(tiny) noticks) ///
        percent ///
        barwidth(1) ///
        color(green)) ///
    (histogram temp_hh_alt if pred_choicehh2==1, ///
        discrete ///
        percent ///
        barwidth(1) ///
        fcolor(none) lcolor(black)), ///
    legend(order(1 "observed" 2 "predicted")) ///
    subtitle("Couples, both LS flexible") ///
    note("(male hours, female hours)") ///
    xtitle("discretised weekly hours worked")

// Save and export
graph save "$results_ls/couples/his_hoursfit.gph", replace
graph export "$results_ls/couples/his_hoursfit_couples.png", as(png) replace
*/

twoway (histogram temp_hh_alt if temp_choicehh==1, ///
        xlabel(${graph_couples}, noticks angle(45)) ///
        percent width(0.8) color(green)) ///
       (histogram temp_hh_alt if pred_choicehh2==1, ///
        percent width(0.8) fcolor(none) lcolor(black)), ///
       legend(order(1 "observed" 2 "predicted")) ///
       subtitle("Couples, both LS flexible") ///
       note("(men hours, women hours)") xtitle("weekly hours worked (men/women)")

	
graph save "$results_ls/couples/his_hoursfit.gph", replace		   
graph export "$results_ls/couples/his_hoursfit_couples.png", as(png) replace

*}  //loop end for utility prediction method

*method 1
//tab pred_lhw1 lhw if temp_choicehh==1 , m  //hours fit confusion matrix
//tab pred_sp_lhw1 sp_lhw if temp_choicehh==1 , m  //hours fit confusion matrix

*method 2	
//tab pred_lhw2 lhw if temp_choicehh==1 , m  //hours fit confusion matrix
//tab pred_sp_lhw2 sp_lhw if temp_choicehh==1 , m  //hours fit confusion matrix


sum ils_dispy hhcon
//save temp_file2_wage2.dta, replace

///////////////////////////////////////
//export estimation results to Excel //
///////////////////////////////////////
//capture erase couples_lslogit.csv
//esttab  couples_wage$impmethod using couples_clogit.csv, replace label cells(b(star fmt(a3)) t(par fmt(2)))
esttab  couples_wage$impmethod using "$results_ls/couples/ls_couples.tex", replace label cells(b(star fmt(3))) stats(ll r2_p N ) nonumbers  ///
collabels(none) ///
title(Labour supply (utility function) estimation: Couples. ///
		Notes: Income in hundreds of British Pounds. ///
\label{tab:hours-couples}) ///
varlabels(r2_p pseudo-R^2) ///
addnote("*** Results significant at 0.1\%, ** 1\%, * 5\%.") //for writing tex including female and male(including at least three non-zero digits)


esttab  couples_wage$impmethod using "$results_ls/couples/ls_couples.csv", replace label cells(b(star fmt(3))) stats(ll r2_p N ) nonumbers  ///
collabels(none) ///
title(Labour supply (utility function) estimation: Couples. ///
		Notes: Income in hundreds of British Pounds. ///
\label{tab:hours-couples}) ///
varlabels(r2_p pseudo-R^2) ///
addnote("*** Results significant at 0.1\%, ** 1\%, * 5\%.") //for writing csv including female and male(including at least three non-zero digits)
***************************************

*********************
*Marginal utilities *
*********************
capture drop dU_c
capture drop dU_lei*
capture drop dU2_c
capture drop dU2_lei*

			*-----------------------------------------------------------------
			* First differential of utility w.r.t. disposable income
			*-----------------------------------------------------------------
			gen dU_c=_b[hhcon_100]+2*hhcon_100*_b[hhcon2_10000] +leisure*_b[lei_hhcon_100] +sp_leisure*_b[sp_lei_hhcon_100]
            su dU_c if temp_choicehh==1 &e(sample)
			
			
			*-----------------------------------------------------------------
			* Second differential of utility w.r.t. disposable income
			*-----------------------------------------------------------------
            gen dU2_c=2*_b[hhcon2_10000]
			su dU2_c if temp_choicehh==1 &e(sample)

			*-----------------------------------------------------------------
			* First differential of utility w.r.t. leisure of male partner
			*-----------------------------------------------------------------
			gen double dU_lei_male    =_b[leisure]  +2*leisure   *_b[leisure2]  +hhcon_100*_b[lei_hhcon_100] ///
			/*+age_100*_b[lei_age_100] + age2_10000*_b[lei_age2_10000] */
			
			su dU_lei_male if temp_choicehh==1 &e(sample)	
						
			*-----------------------------------------------------------------
			* Second differential of utility w.r.t. leisure of male partner
			*-----------------------------------------------------------------
		    gen dU2_lei_male=2*_b[leisure2]
			su dU2_lei_male if temp_choicehh==1 &e(sample)
			
			*-----------------------------------------------------------------
			* First differential of utility w.r.t. leisure of female partner
			*-----------------------------------------------------------------
			gen double   dU_lei_female=_b[sp_leisure]+2*sp_leisure*_b[sp_leisure2]+hhcon_100*_b[sp_lei_hhcon_100] ///
			/*+sp_age_100*_b[sp_lei_age_100] + sp_age2_10000*_b[sp_lei_age2_10000] */
			
			su dU_lei_female if temp_choicehh==1 &e(sample)
			
			*-----------------------------------------------------------------
			* Second differential of utility w.r.t. leisure of female partner
			*-----------------------------------------------------------------
		    gen dU2_lei_female=2*_b[sp_leisure2]
			su dU2_lei_female if temp_choicehh==1 &e(sample)


version 13

/////////////////////////////////
//summary stats for covariates //
/////////////////////////////////
tabstat $vars if e(sample) & temp_choicehh==1, stat(n mean sd min max) save
return list
matlist r(StatTotal)
matrix results = r(StatTotal)'
putexcel set "$results_ls/couples/couple_sum.xlsx", replace
putexcel B3 = matrix(results,names)
//display labels for vbls 
local row = 4
foreach x of varlist $vars {
describe `x'
local varlabel : var label `x'
putexcel A`row' = ("`varlabel'")
local row = `row'+1
}

//summary stats for vbls of interest
label variable lhw "male weekly hours of work"
label variable sp_lhw "female weekly hours of work"
label variable temp_d_deh_M "male middle education (up to post secondary school; deh = 2-4)"
label variable temp_d_deh_L "male low education (up to lower secondary School; deh = 0-1)"
label variable sp_temp_d_deh_M "female middle education (up to post secondary school; deh = 2-4)"
label variable sp_temp_d_deh_L "female low education (up to lower secondary School; deh = 0-1)"
label variable hhcon "household disposable income"
label variable dag "male age"
label variable sp_dag "female age"
label variable fixed_cost "1(male works)"
label variable sp_fixed_cost "1(female works)"
global vars_long "hhcon lhw sp_lhw fixed_cost sp_fixed_cost dag sp_dag temp_mean_age temp_d_deh_M temp_d_deh_L sp_temp_d_deh_M sp_temp_d_deh_L temp_n_ch* temp_d_ch* temp_region1-temp_region12"
tabstat $vars_long if e(sample) & temp_choicehh==1, stat(n mean sd min max) save
return list
matlist r(StatTotal)
matrix results = r(StatTotal)'
version 13
putexcel set "$results_ls/couples/couple_sum2.xlsx", replace
putexcel A3 = matrix(results,names)
//display labels for vbls 
local row = 4
foreach x of varlist $vars_long {
describe `x'
local varlabel : var label `x'
putexcel A`row' = ("`varlabel'")  //let the labels overwrite the names (making it B`row' can keep names)
local row = `row'+1
}


*export estimation results to tex
//capture erase couples_lslogit.tex
esttab  couples_wage$impmethod using "$results_ls/couples/couples_clogit.tex", replace label cells(b(star fmt(a3)) t(par fmt(2)))


****************
*Elasticities  *
****************
*the highest utility=deterministic+stochastic is chosen
//firstly, append simulated hhcon resulting from an 10% increase of male partners' gross wage
append using "$local_data\sim_couples_1.1male_UK_output_wage$impmethod"   //get ils_dispy and hhcon resulting from 10% increase of male partners' gross wage
append using "$local_data\sim_couples_1.1female_UK_output_wage$impmethod"   //get sp_ils_dispy and hhcon resulting from 10% increase of female partners' gross wage
fre sim_flag 


capture drop pred_prob
capture drop de_pred_utility
predict double pred_prob if  sim_flag==0										//predicted probabilities (deterministic)
predict double de_pred_utility if  sim_flag==0, xb										//deterministic component of utility
sum de_pred_utility if  sim_flag==0
//v15 update
//combine the following gender loop with those below
foreach gender in 0 1{  //predict for simulated data, loop begin for gender (for own wage, cross wage elast)
capture drop pred_prob_`gender'wage
capture drop de_pred_utility_`gender'wage
predict double pred_prob_`gender'wage if  sim_flag==1`gender'										//predicted probabilities (deterministic)
predict double de_pred_utility_`gender'wage if  sim_flag==1`gender', xb										//for simulated hhcon, deterministic component of utility
su de_pred_utility_`gender'wage if  sim_flag==1`gender'
//}


capture drop part_* 
capture drop sim_part_*
capture drop in_*
capture drop out_*

set seed 339487731
//v15 update: loop for random draw
//add loop beginning
capture drop hrs_elas_`gender'wage*
capture drop sp_hrs_elas_`gender'wage*
capture drop mean_hrs_elas_`gender'wage
capture drop mean_sp_hrs_elas_`gender'wage

forvalues i = 1/$n_draws {
capture drop epsilon 
capture drop pred_utility
capture drop max_utility
capture drop pred_lhw
capture drop pred_sp_lhw
capture drop temp_pred_lhw
capture drop temp_pred_sp_lhw
*capture drop hrs_elas_`gender'wage_`i'
*capture drop sp_hrs_elas_`gender'wage_`i'

gen double epsilon= -log(-log(runiform()))	 						//random draw from an extreme value distribution (required for counterfactual)
gen double pred_utility= de_pred_utility+epsilon 	if sim_flag==0				//utility=deterministic utility+stochastic utility
//BUG! varlist not allowed
bys temp_idorigperson2: egen double max_utility=max(pred_utility) if sim_flag==0	//for each hh highest utility 
//gen pred_choice2_`gender'=(max_utility2_`gender'==pred_utility2_`gender') 						//dummy for predicted choices
//gen pred_lhw2_`gender'=lhw if pred_choice2_`gender'==1& dgn==`gender'							//predicted hours of work
gen pred_lhw=lhw if max_utility==pred_utility	& sim_flag==0 & pred_utility!=.					//predicted male partners' hours of work (only present in the chosen row)
gen pred_sp_lhw=sp_lhw if max_utility==pred_utility	& sim_flag==0 & pred_utility!=.						//predicted female partners' hours of work (only present in the chosen row)

//replace pred_lhw=0 if pred_lhw==.
//replace pred_sp_lhw=0 if pred_sp_lhw==.

bys temp_idorigperson2: egen temp_pred_lhw=total(pred_lhw) , missing				//expand pred_lhw to all alternatives (missing as 0)
bys temp_idorigperson2: egen temp_pred_sp_lhw=total(pred_sp_lhw) , missing				//expand pred_sp_lhw to all alternatives (missing as 0)

*replace pred_lhw_0=temp_pred_lhw_0 	& pred_lhw_0==.								//expand pred_lhw to all alternatives

capture drop pred_utility_`gender'wage
capture drop max_utility_`gender'wage
capture drop pred_lhw_`gender'wage
capture drop temp_pred_lhw_`gender'wage
capture drop pred_sp_lhw_`gender'wage
capture drop temp_pred_sp_lhw_`gender'wage

//v15 update: predict optimal hours for sim_hhcon
gen double pred_utility_`gender'wage= de_pred_utility_`gender'wage+epsilon 	if sim_flag==1`gender'				//utility=deterministic utility+stochastic utility
bys temp_idorigperson2: egen double max_utility_`gender'wage=max(pred_utility_`gender'wage) if sim_flag==1`gender'	//for each agent highest utility 
//gen pred_choice2_`gender'=(max_utility2_`gender'==pred_utility2_`gender') 						//dummy for predicted choices
//gen pred_lhw2_`gender'=lhw if pred_choice2_`gender'==1& dgn==`gender'							//predicted hours of work
gen pred_lhw_`gender'wage=lhw if max_utility_`gender'wage==pred_utility_`gender'wage &  sim_flag==1`gender'	& pred_utility_`gender'wage!=.						//predicted hours of work (only present in the chosen row)
gen pred_sp_lhw_`gender'wage=sp_lhw if max_utility_`gender'wage==pred_utility_`gender'wage &  sim_flag==1`gender' & pred_utility_`gender'wage!=.							//predicted hours of work (only present in the chosen row)

bys temp_idorigperson2: egen temp_pred_lhw_`gender'wage=total(pred_lhw_`gender'wage) , missing				//expand pred_lhw to all alternatives (missing as 0)
bys temp_idorigperson2: egen temp_pred_sp_lhw_`gender'wage=total(pred_sp_lhw_`gender'wage) , missing				//expand pred_lhw to all alternatives (missing as 0)

*elasticity
gen hrs_elas_`gender'wage_`i'=10*(temp_pred_lhw_`gender'wage-temp_pred_lhw)/temp_pred_lhw if  temp_choicehh==1
gen sp_hrs_elas_`gender'wage_`i'=10*(temp_pred_sp_lhw_`gender'wage-temp_pred_sp_lhw)/temp_pred_sp_lhw if  temp_choicehh==1
//male partner participation
gen part_`gender'wage_`i'=(temp_pred_lhw>0) if  temp_choicehh==1  //dummy of participation (positive working hours) 
gen sim_part_`gender'wage_`i'=(temp_pred_lhw_`gender'wage>0) if  temp_choicehh==1  //simulated dummy of participation (positive working hours)
gen in_`gender'wage_`i'= (sim_part_`gender'wage_`i'-part_`gender'wage_`i'==1) if  temp_choicehh==1  //dummy of switching from 0 hrs to positive hrs due to an increase of gross wage
drop sim_part_`gender'wage_`i' part_`gender'wage_`i'  //save space for Stata
//gen out_`gender'wage_`i'= (sim_part_`gender'wage_`i'-part_`gender'wage_`i'==-1) if  temp_choicehh==1  //dummy of switching from positive hrs to 0 hrs due to an increase of gross wage

//female partner participation
gen sp_part_`gender'wage_`i'=(temp_pred_sp_lhw>0) if  temp_choicehh==1  //dummy of participation (positive working hours) 
gen sp_sim_part_`gender'wage_`i'=(temp_pred_sp_lhw_`gender'wage>0) if  temp_choicehh==1  //simulated dummy of participation (positive working hours)
gen sp_in_`gender'wage_`i'= (sp_sim_part_`gender'wage_`i'-sp_part_`gender'wage_`i'==1) if  temp_choicehh==1  //dummy of switching from 0 hrs to positive hrs due to an increase of gross wage
drop sp_sim_part_`gender'wage_`i' sp_part_`gender'wage_`i'  //save space for Stata
//gen sp_out_`gender'wage_`i'= (sp_sim_part_`gender'wage_`i'-sp_part_`gender'wage_`i'==-1) if  temp_choicehh==1  //dummy of switching from positive hrs to 0 hrs due to an increase of gross wage

}  //loop end for random draw

*mean elastisities 
order hrs_elas_`gender'wage_*, last 
egen mean_hrs_elas_`gender'wage=rmean(hrs_elas_`gender'wage_1-hrs_elas_`gender'wage_$n_draws) if  temp_choicehh==1 & sample_couples==1  // male partners' own wage and cross wage hours elasticity (for each obs)

order sp_hrs_elas_`gender'wage_*, last 
egen sp_mean_hrs_elas_`gender'wage=rmean(sp_hrs_elas_`gender'wage_1-sp_hrs_elas_`gender'wage_$n_draws) if  temp_choicehh==1 & sample_couples==1  // male partners' own wage and cross wage hours elasticity (for each obs)

su mean_hrs_elas_`gender'wage if  temp_choicehh==1 & sample_couples==1,d  //summary of ale partners' own wage and cross wage hours elasticity across observations
su sp_mean_hrs_elas_`gender'wage if  temp_choicehh==1 & sample_couples==1,d  //summary of ale partners' own wage and cross wage hours elasticity across observations

}  //loop end for gender


/////////////////////////////////////////
//graph of elasticity for both genders //
/////////////////////////////////////////
twoway (histogram mean_hrs_elas_0wage if temp_choicehh==1 & sample_couples==1 ,  color(green) ) ///
	   (histogram mean_hrs_elas_1wage if temp_choicehh==1 & sample_couples==1, ///
		    fcolor(none) lcolor(black)), legend(order(1 "female" 2 "male" )) ///
		   subtitle("Hours elasticity")
graph export "$results_ls/couples/hrs_elas_couples.png", as(png) replace



///////////////////////////////
//histogram of du/dc, du/dlei//
///////////////////////////////
histogram dU_c if temp_choicehh==1,  fcolor(none) lcolor(black) subtitle("MU wrt income for couples")
		   graph export "$results_ls/couples/dUdc_couple.png", as(png) replace

twoway (histogram dU_lei_female if temp_choicehh==1 ,  color(green) ) ///
		   (histogram dU_lei_male if dgn==1 & temp_choicehh==1, ///
		    fcolor(none) lcolor(black)), legend(order(1 "female in couple" 2 "male in couple" )) ///
		   subtitle("MU wrt leisure")
		   graph export "$results_ls/couples/dUdlei_couple.png", as(png) replace
	   
	   
su dU_c  dU_lei_female dU_lei_male if e(sample) & temp_choicehh==1
su dU2_c dU2_lei_female dU2_lei_male if e(sample) & temp_choicehh==1

foreach i in dU_c dU_lei_female dU_lei_male{
gen `i'_positive=(`i'>0)
su `i'_positive if e(sample) & temp_choicehh==1
}

///////////////////
//Income deciles //
///////////////////
xtile dec_hhcon = hhcon if sample_couples==1 &temp_choicehh==1, nq(10)  //create decile variable
//own wage elasticity by decile
graph box mean_hrs_elas_1wage sp_mean_hrs_elas_0wage if temp_choicehh==1, ytitle(own wage elasticity) over(dec_hhcon) note("Income decile" ///
"Lines indicate upper adjacent value, 75th percentile, median, 25th percentile, lower adjacent value.") ///
subtitle("Couples, both LS flexible") legend(order(1 "male partner" 2 "female partner" )) 
//graph export own_wage_elas.png, as(png) replace
graph export "$results_ls/couples/wage_elas_couples.png", as(png) replace

//cross wage elasticity by decile
graph box mean_hrs_elas_0wage sp_mean_hrs_elas_1wage, ytitle(cross wage elasticity) over(dec_hhcon) ///
subtitle("cross wage elasticity by income decile") legend(order(1 "male partner" 2 "female partner" ))
graph export "$results_ls/couples/cross_wage_elas.png", as(png) replace

		
///////////////////
///summary stats //
///////////////////
*percent of obs with negative marginal utilities wrt to income 

foreach i in dU_c dU_lei_male dU_lei_female  {
cap drop `i'_negative
gen `i'_negative=(`i'<0)
sum `i'_negative if sample==1 & temp_choicehh==1 
} 

		

/////////////////////////////////////////////		
//output to Excel file with summary stats ///
/////////////////////////////////////////////
putexcel set "${summary_table}", sheet(${sheet}) modify	   

putexcel A2=("Wage elasticities of hours of work")
putexcel A6=("Couples both LS flexible, women")
putexcel A7=("Couples both LS flexible, men")
mean mean_hrs_elas_0wage if  temp_choicehh==1 & sample_couples==1
putexcel B6=matrix(e(b)')
mean mean_hrs_elas_1wage if  temp_choicehh==1 & sample_couples==1
putexcel B7=matrix(e(b)')

putexcel A9=("% obs with negative marginal utility wrt income")
putexcel A13=("Couples both LS flexible, men and women")
mean dU_c_negative if sample==1 & temp_choicehh==1 
putexcel B13=matrix(e(b)')

putexcel A15=("% obs with negative marginal utility wrt leisure")
putexcel A19=("Couples, male partner")
putexcel A20=("Couples, female partner")
mean dU_lei_male_negative if sample==1 & temp_choicehh==1 
putexcel B19=matrix(e(b)')
mean dU_lei_female_negative if sample==1 & temp_choicehh==1 
putexcel B20=matrix(e(b)')


*log likelihood 
putexcel A22=("Log likelihood")
putexcel A26=("Couples both LS flexible, men and women")
qui mean ll if sample==1 
putexcel B26=matrix(e(b)')


//obs vs predicted wages fit 
putexcel A28=("Mean hours")

putexcel A38=("Couples both LS flexible, men")
putexcel A39=("observed")
putexcel A40=("predicted")
qui mean lhw if temp_choicehh==1 & (temp_l1_lhw<. & sp_temp_l1_lhw<.)
putexcel B39=matrix(e(b)')
qui mean lhw if pred_choicehh2==1 & (temp_l1_lhw<. & sp_temp_l1_lhw<.)
putexcel B40=matrix(e(b)')

putexcel A41=("Couples both LS flexible, women")
putexcel A42=("observed")
putexcel A43=("predicted")
qui mean sp_lhw if temp_choicehh==1 & (temp_l1_lhw<. & sp_temp_l1_lhw<.)
putexcel B42=matrix(e(b)')
qui mean sp_lhw if pred_choicehh2==1 & (temp_l1_lhw<. & sp_temp_l1_lhw<.)
putexcel B43=matrix(e(b)')


log close



