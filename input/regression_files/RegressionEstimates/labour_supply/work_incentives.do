*MTRs report the effective tax rate applied to the last unit of currency earned from employment. 
*NRRs report the proportional impact on disposable income of moving from employment to unemployment. 
*PTRs report the average effective tax rate applied to employment income. 
*All measures are calculated on data projected for each individual with some employment income described by the input data (ils_earns > 0).

clear
set more off
clear matrix
set type double
capture log close
set trace off

global project "D:\Dasha\ESSEX\_SimPaths\_SimPaths_UK\input_processing\labour_supply"
local pathinp "${project}\UKMOD-PRIVATE\Input\OriginalUKMOD_PRIVATE_B1.09\Input" 
local pathdat "${project}\UKMOD-PRIVATE\Output\NRR&MTR"
local pathwork "${project}\data"
local pathres "${project}\results\work incentives"


tempfile mtr_year ptr_year all_years
local first = 1

local year 2010 2011 2012 2013 2014 2015 2016 2017 2018 2019 2020 2021 2022 2023 2024  
foreach y of local year { //beginning of year loop 


***********************************************************************************
***MARGINAL EFFECTIVE TAX RATES
*mprpc = (1 - (ils_dispy_mtr - ils_dispy_base1#1) / ils_earns_diff) * 100 - mtrpc
***********************************************************************************
insheet using "`pathdat'\\uk_`y'_mtr.txt", clear

* Income deciles 

//supress negative values in employment income 	
replace yem=0 if yem<0 
replace yse=0 if yse<0 
//Equivalence scale
	bysort idhh: gen nopers= _N
	gen child_oecd = 0
	replace child_oecd = 1 if dag < 14
	by idhh: egen nochild_oecd = sum(child_oecd)
	gen uc=1+nochild_oecd*0.3+(nopers-1-nochild_oecd)*0.5

bysort idhh: egen sum_dispy = sum(ils_dispy)
gen eq_dispy= sum_dispy/uc
replace eq_disp=10E-1 if eq_disp< 10E-1

xtile d_dispy = eq_dispy, nq(10)


* HH types

gen bu = tu_bu_uk_headid
gen partner = 1 if idpartner == tu_bu_uk_headid
gen o65 = 1 if dag >= 65
gen earner = 1 if ils_earns > 0
bysort bu: egen partner_f = max(partner)
bysort bu: egen o65_f = max(o65)
bysort bu: egen earner_f = sum(earner)
gen single = 0
gen couple = 0
gen pensioner = 0
gen twoearner = 0
gen oneearner = 0
replace single = 1 if partner_f != 1
replace couple = 1 if partner_f == 1
replace pensioner = 1 if o65_f  >= 1
replace twoearner = 1 if couple == 1 & earner_f >= 2
replace oneearner = 1 if couple == 1 & earner_f <= 1
gen hhtype = .
replace hhtype = 1 if single==1
replace hhtype = 2 if oneearner==1
replace hhtype = 3 if twoearner==1

* Output

putexcel set "`pathres'\Work_incentives_UKHLS.xlsx", sheet(mtr`y') modify  

* Column headings
putexcel B1 = "Men", bold
putexcel J1 = "Women", bold

putexcel A3 = "Deciles of household disposable income", bold

putexcel A4 = "Decile 1"
putexcel A5 = "Decile 2"
putexcel A6 = "Decile 3"
putexcel A7 = "Decile 4"
putexcel A8 = "Decile 5"
putexcel A9 = "Decile 6"
putexcel A10 = "Decile 7"
putexcel A11 = "Decile 8"
putexcel A12 = "Decile 9"
putexcel A13 = "Decile 10"
putexcel A14 = "Total", bold

putexcel A15 = "Household types", bold
putexcel A16 = "Single"
putexcel A17 = "One-earner couple"
putexcel A18 = "Two-earner couple"
putexcel A19 = "Total", bold

* Variable headings
putexcel B2 = "Total", bold
putexcel C2 = "Pensions"
putexcel D2 = "Means-tested benefits"
putexcel E2 = "Non means-tested benefits"
putexcel F2 = "Tax"
putexcel G2 = "Social security - employee"
putexcel H2 = "Social security - self-employed"

putexcel J2 = "Total", bold
putexcel K2 = "Pensions"
putexcel L2 = "Means-tested benefits"
putexcel M2 = "Non means-tested benefits"
putexcel N2 = "Tax"
putexcel O2 = "Social security - employee"
putexcel P2 = "Social security - self-employed"


* Output by deciles

tabstat mtrpc mtrpc_pen mtrpc_benmt mtrpc_bennt mtrpc_tax mtrpc_sicee mtrpc_sicse ///
    if mtrpc != 0 & dgn == 1 & ils_earns > 0 [aw=dwt], by(d_dispy) save
tabstatmat m_`y'
sleep 1000
putexcel B4 = matrix(m_`y')

tabstat mtrpc mtrpc_pen mtrpc_benmt mtrpc_bennt mtrpc_tax mtrpc_sicee mtrpc_sicse ///
    if mtrpc != 0 & dgn == 0 & ils_earns > 0 [aw=dwt], by(d_dispy) save
tabstatmat f_`y'
sleep 1000
putexcel J4 = matrix(f_`y')


* Output by household types

tabstat mtrpc mtrpc_pen mtrpc_benmt mtrpc_bennt mtrpc_tax mtrpc_sicee mtrpc_sicse ///
    if mtrpc != 0 & dgn == 1 & ils_earns > 0 [aw=dwt], by(hhtype) save
tabstatmat m_`y'
sleep 1000
putexcel B16 = matrix(m_`y')

tabstat mtrpc mtrpc_pen mtrpc_benmt mtrpc_bennt mtrpc_tax mtrpc_sicee mtrpc_sicee ///
    if mtrpc != 0 & dgn == 0 & ils_earns > 0 [aw=dwt], by(hhtype) save
tabstatmat f_`y'
sleep 1000
putexcel J16 = matrix(f_`y')



* Save individual-level MTR indicators for this year

        preserve

        keep idperson dgn dag d_dispy hhtype ils_earns mtrpc mtrpc_pen mtrpc_benmt mtrpc_bennt ///
            mtrpc_tax mtrpc_sicee mtrpc_sicse

        gen stm = `y'
        order stm idperson

        save `mtr_year', replace

        restore


***********************************************************************************
* END 
***********************************************************************************

***********************************************************************************
*** PARTICIPATION TAX RATES
*ptrpc = (1-(ils_dispy_prep-ils_dispy_nrr)/ils_earns_prep) * 100 - ptrpc
***********************************************************************************
insheet using "`pathdat'\\uk_`y'_nrr.txt", clear

* Income deciles 

//supress negative values in employment income 	
replace yem=0 if yem<0 
replace yse=0 if yse<0 
//Equivalence scale
	bysort idhh: gen nopers= _N
	gen child_oecd = 0
	replace child_oecd = 1 if dag < 14
	by idhh: egen nochild_oecd = sum(child_oecd)
	gen uc=1+nochild_oecd*0.3+(nopers-1-nochild_oecd)*0.5

bysort idhh: egen sum_dispy = sum(ils_dispy)
gen eq_dispy= sum_dispy/uc
replace eq_disp=10E-1 if eq_disp< 10E-1

xtile d_dispy = eq_dispy, nq(10)


* HH types

gen bu = tu_bu_uk_headid
gen partner = 1 if idpartner == tu_bu_uk_headid
gen o65 = 1 if dag >= 65
gen earner = 1 if ils_earns > 0
bysort bu: egen partner_f = max(partner)
bysort bu: egen o65_f = max(o65)
bysort bu: egen earner_f = sum(earner)
gen single = 0
gen couple = 0
gen pensioner = 0
gen twoearner = 0
gen oneearner = 0
replace single = 1 if partner_f != 1
replace couple = 1 if partner_f == 1
replace pensioner = 1 if o65_f  >= 1
replace twoearner = 1 if couple == 1 & earner_f >= 2
replace oneearner = 1 if couple == 1 & earner_f <= 1
gen hhtype = .
replace hhtype = 1 if single==1
replace hhtype = 2 if oneearner==1
replace hhtype = 3 if twoearner==1


* Output

putexcel set "`pathres'\Work_incentives_UKHLS.xlsx", sheet(ptr`y') modify

* Column headings
putexcel B1 = "Men", bold
putexcel J1 = "Women", bold

putexcel A3 = "Deciles of household disposable income", bold

putexcel A4 = "Decile 1"
putexcel A5 = "Decile 2"
putexcel A6 = "Decile 3"
putexcel A7 = "Decile 4"
putexcel A8 = "Decile 5"
putexcel A9 = "Decile 6"
putexcel A10 = "Decile 7"
putexcel A11 = "Decile 8"
putexcel A12 = "Decile 9"
putexcel A13 = "Decile 10"
putexcel A14 = "Total", bold

putexcel A15 = "Household types", bold
putexcel A16 = "Single"
putexcel A17 = "One-earner couple"
putexcel A18 = "Two-earner couple"
putexcel A19 = "Total", bold

* Variable headings
putexcel B2 = "Total", bold
putexcel C2 = "Tax"
putexcel D2 = "Social security - employee"
putexcel E2 = "Social security - self-employed"
putexcel F2 = "Unemployment benefits"
putexcel G2 = "Family benefits"
putexcel H2 = "Social assistance"
putexcel I2 = "Pensions"

putexcel J2 = "Total", bold
putexcel K2 = "Tax"
putexcel L2 = "Social security - employee"
putexcel M2 = "Social security - self-employed"
putexcel N2 = "Unemployment benefits"
putexcel O2 = "Family benefits"
putexcel P2 = "Social assistance"
putexcel Q2 = "Pensions"


*** Trim PTRs (due to huge outliers in the bottom decile in some years)

foreach var in ptrpc ptrpc_tax ptrpc_sicee ptrpc_sicse ///
    ptrpc_benun ptrpc_benfa ptrpc_bensa ptrpc_benpendi {

    centile `var', centile(1 2 3 4 5 95 96 97 98 99)
    return list

    replace `var' = `r(c_1)' if `var' <= `r(c_1)'
    replace `var' = `r(c_10)' if `var' >= `r(c_10)'
}


* Output by deciles

tabstat ptrpc ptrpc_tax ptrpc_sicee ptrpc_sicse ///
    ptrpc_benun ptrpc_benfa ptrpc_bensa ptrpc_benpendi ///
    if ptrpc != 0 & dgn == 1 & ils_earns > 0 [aw=dwt], by(d_dispy) save

tabstatmat m_`y'
sleep 1000
putexcel B4 = matrix(m_`y')


tabstat ptrpc ptrpc_tax ptrpc_sicee ptrpc_sicse ///
    ptrpc_benun ptrpc_benfa ptrpc_bensa ptrpc_benpendi ///
    if ptrpc != 0 & dgn == 0 & ils_earns > 0 [aw=dwt], by(d_dispy) save

tabstatmat f_`y'
sleep 1000
putexcel J4 = matrix(f_`y')


* Output by household types

tabstat ptrpc ptrpc_tax ptrpc_sicee ptrpc_sicse ///
    ptrpc_benun ptrpc_benfa ptrpc_bensa ptrpc_benpendi ///
    if ptrpc != 0 & dgn == 1 & ils_earns > 0 [aw=dwt], by(hhtype) save

tabstatmat m_`y'
sleep 1000
putexcel B16 = matrix(m_`y')


tabstat ptrpc ptrpc_tax ptrpc_sicee ptrpc_sicse ///
    ptrpc_benun ptrpc_benfa ptrpc_bensa ptrpc_benpendi ///
    if ptrpc != 0 & dgn == 0 & ils_earns > 0 [aw=dwt], by(hhtype) save

tabstatmat f_`y'
sleep 1000
putexcel J16 = matrix(f_`y')

* Save individual-level PTR indicators for this year

        preserve

        keep idperson ptrpc ptrpc_tax ptrpc_sicee ptrpc_sicse ///
            ptrpc_benun ptrpc_benfa ptrpc_bensa ptrpc_benpendi

        gen stm = `y'
        order stm idperson 

        save `ptr_year', replace

        restore


***********************************************************************************
* END
***********************************************************************************

***********************************************************************************
*** COMBINE MTR AND PTR FOR THIS YEAR
***********************************************************************************

        use `mtr_year', clear

        merge 1:1 idperson stm using `ptr_year'
        drop _merge

        sort stm idperson 

        if `first' == 1 {
            save `all_years', replace
            local first = 0
        }
        else {
            append using `all_years'
            save `all_years', replace
        }

    } //end of year loop 



***********************************************************************************
*** SAVE FINAL INDIVIDUAL-LEVEL DATASET
***********************************************************************************

use `all_years', clear

order idperson stm dgn d_dispy hhtype  ///
    mtrpc mtrpc_pen mtrpc_benmt mtrpc_bennt ///
    mtrpc_tax mtrpc_sicee mtrpc_sicse ///
    ptrpc ptrpc_tax ptrpc_sicee ptrpc_sicse ///
    ptrpc_benun ptrpc_benfa ptrpc_bensa ptrpc_benpendi

sort stm idperson 

isid stm idperson 

save "`pathres'\work_incentives_UKHLS.dta", replace

**********************************************************************************
*** END
***********************************************************************************


*****************
* Graph by sex  *
*****************
local pathres "${project}\results\work incentives"
use "`pathres'\work_incentives_UKHLS.dta", clear
tab dgn
tabstat mtrpc ptrpc, by(dgn) statistics(n mean min p1 p5 p50 p95 p99 max)

* Calculate yearly averages by sex
collapse (mean) mtrpc ptrpc if ils_earns > 0 & stm<2024 , by(stm dgn) //earnings should be >0 because PTRs and MTRs are computed for working only

* Reshape to wide format
reshape wide mtrpc ptrpc, i(stm) j(dgn)

* Calculate overall yearly averages
preserve
use "`pathres'\work_incentives_UKHLS.dta", clear
collapse (mean) mtrpc ptrpc if ils_earns > 0 & stm<2024 , by(stm)
rename mtrpc mtrpc_all
rename ptrpc ptrpc_all
tempfile overall
save `overall'
restore

merge 1:1 stm using `overall'

* Plot all six lines
twoway ///
    (line mtrpc0 stm, lcolor(navy) lpattern(solid)) ///
    (line mtrpc1 stm, lcolor(navy) lpattern(dash)) ///
    (line mtrpc_all stm, lcolor(navy) lpattern(dot)) ///
    (line ptrpc0 stm, lcolor(maroon) lpattern(solid)) ///
    (line ptrpc1 stm, lcolor(maroon) lpattern(dash)) ///
    (line ptrpc_all stm, lcolor(maroon) lpattern(dot)), ///
    xlabel(2010(1)2023, angle(45)) ///
    xtitle("Year") ///
    ytitle("Average rate (%)") ///
    title("Average PTRs and MTRs by year") ///
    legend(order(1 "MTR women" 2 "MTR men" 3 "MTR overall" ///
                 4 "PTR women" 5 "PTR men" 6 "PTR overall") ///
           rows(2)) ///
    graphregion(color(white))

graph export "`pathres'\work_incentives_bysex.png", replace


*******************
* Graph by hhtype *
*******************
local pathres "${project}\results\work incentives"
use "`pathres'\work_incentives_UKHLS.dta", clear
tab hhtype
tabstat mtrpc ptrpc, by(hhtype) statistics(n mean min p1 p5 p50 p95 p99 max)

* Calculate yearly averages by household type
collapse (mean) mtrpc ptrpc if ils_earns > 0 & stm < 2024, ///
    by(stm hhtype)

* Reshape to wide format
reshape wide mtrpc ptrpc, i(stm) j(hhtype)

* Plot all six lines
twoway ///
    (line mtrpc1 stm, lcolor(navy) lpattern(solid)) ///
    (line mtrpc2 stm, lcolor(navy) lpattern(dash)) ///
    (line mtrpc3 stm, lcolor(navy) lpattern(dot)) ///
    (line ptrpc1 stm, lcolor(maroon) lpattern(solid)) ///
    (line ptrpc2 stm, lcolor(maroon) lpattern(dash)) ///
    (line ptrpc3 stm, lcolor(maroon) lpattern(dot)), ///
    xlabel(2010(1)2023, angle(45)) ///
    xtitle("Year") ///
    ytitle("Average rate (%)") ///
    title("Average PTRs and MTRs by household type") ///
    legend(order(1 "MTR single" 2 "MTR one-earner couple" ///
                 3 "MTR two-earner couple" ///
                 4 "PTR single" 5 "PTR one-earner couple" ///
                 6 "PTR two-earner couple") rows(2)) ///
    graphregion(color(white))

graph export "`pathres'\work_incentives_byhhtype.png", replace


********************
* Graph by decile  *
********************

local pathres "${project}\results\work incentives"
use "`pathres'\work_incentives_UKHLS.dta", clear

tab d_dispy
tabstat mtrpc ptrpc, by(d_dispy) ///
    statistics(n mean min p1 p5 p50 p95 p99 max)

* Calculate yearly averages by income decile
collapse (mean) mtrpc ptrpc if ils_earns > 0 & stm < 2024, ///
    by(stm d_dispy)

* Reshape to wide format
reshape wide mtrpc ptrpc, i(stm) j(d_dispy)

* MTR graph
twoway ///
    (line mtrpc1 stm, lcolor(navy)         lwidth(medium)) ///
    (line mtrpc2 stm, lcolor(blue)         lwidth(medium)) ///
    (line mtrpc3 stm, lcolor(eltblue)      lwidth(medium)) ///
    (line mtrpc4 stm, lcolor(teal)         lwidth(medium)) ///
    (line mtrpc5 stm, lcolor(forest_green) lwidth(medium)) ///
    (line mtrpc6 stm, lcolor(olive)        lwidth(medium)) ///
    (line mtrpc7 stm, lcolor(orange)       lwidth(medium)) ///
    (line mtrpc8 stm, lcolor(brown)        lwidth(medium)) ///
    (line mtrpc9 stm, lcolor(cranberry)    lwidth(medium)) ///
    (line mtrpc10 stm, lcolor(maroon)      lwidth(medium)), ///
    xlabel(2010(1)2023, angle(45)) ///
    xtitle("Year") ///
    ytitle("Average MTR (%)") ///
    title("MTRs by income decile") ///
    legend(order(1 "Decile 1" 2 "Decile 2" 3 "Decile 3" ///
                 4 "Decile 4" 5 "Decile 5" 6 "Decile 6" ///
                 7 "Decile 7" 8 "Decile 8" 9 "Decile 9" ///
                 10 "Decile 10") rows(2) size(small)) ///
    graphregion(color(white)) ///
    name(mtr_decile, replace)

* PTR graph
twoway ///
    (line ptrpc1 stm, lcolor(navy)         lwidth(medium)) ///
    (line ptrpc2 stm, lcolor(blue)         lwidth(medium)) ///
    (line ptrpc3 stm, lcolor(eltblue)      lwidth(medium)) ///
    (line ptrpc4 stm, lcolor(teal)         lwidth(medium)) ///
    (line ptrpc5 stm, lcolor(forest_green) lwidth(medium)) ///
    (line ptrpc6 stm, lcolor(olive)        lwidth(medium)) ///
    (line ptrpc7 stm, lcolor(orange)       lwidth(medium)) ///
    (line ptrpc8 stm, lcolor(brown)        lwidth(medium)) ///
    (line ptrpc9 stm, lcolor(cranberry)    lwidth(medium)) ///
    (line ptrpc10 stm, lcolor(maroon)      lwidth(medium)), ///
    xlabel(2010(1)2023, angle(45)) ///
    xtitle("Year") ///
    ytitle("Average PTR (%)") ///
    title("PTRs by income decile") ///
    legend(order(1 "Decile 1" 2 "Decile 2" 3 "Decile 3" ///
                 4 "Decile 4" 5 "Decile 5" 6 "Decile 6" ///
                 7 "Decile 7" 8 "Decile 8" 9 "Decile 9" ///
                 10 "Decile 10") rows(2) size(small)) ///
    graphregion(color(white)) ///
    name(ptr_decile, replace)

* Combine graphs
graph combine ptr_decile mtr_decile, ///
    cols(2) ///
    graphregion(color(white)) ///
    name(work_incentives_decile, replace)

* Export combined graph
graph export "`pathres'\work_incentives_bydecile.png", replace




