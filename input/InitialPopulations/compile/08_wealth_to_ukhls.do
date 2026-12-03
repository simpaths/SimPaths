**********************************************************************************************************
* PROJECT:              SimPaths UK: construct initial populations for SimPaths using UKHLS data 
* DO-FILE NAME:         08_wealth_to_ukhls.do
* DESCRIPTION:          MANAGES IMPUTATION OF WEALTH DATA FROM WAS TO UKHLS FOR SIMPATHS INPUT DATA 
**********************************************************************************************************
* COUNTRY:              UK
* DATA:         	    UKHLS EUL version - UKDA-6614-stata [to wave o]
*                       WAS EUL version - UKDA-7215-stata [to wave 7]
* AUTHORS: 				Justin van de Ven, Daria Popova
* LAST UPDATE:          02/12/2026 (JV)
* NOTE:					Called from 00_master.do - see master file for further details
*
*********************************************************************/

********************************************************************************
cap log close 
log using "${dir_log}/08_wealth_to_ukhls.log", replace
********************************************************************************

/**********************************************************************
*	start analysis
*********************************************************************/
cd "${dir_data}"
disp "imputing wealth data"
//global yearWealth = 2019

/**********************************************************************
*	preliminaries
*********************************************************************/
* define seed to ensure replicatability of results
global seedBase = 3141592
global seedAdjust = 0


/**********************************************************************
*	adjust UKHLS data to facilitate imputation
*********************************************************************/
use "population_initial_fs_UK_$yearWealth", clear
sort idperson
drop total_wealth total_pensions housing_wealth mortgage_debt unsecured_low_debt unsecured_high_debt contRateOPEe contRateOPEr contRatePP smp rnk mtc


/**********************************************************************
*	align variable definitions
*********************************************************************/
gen dvage17 = 0
forval ii = 1/16 {
	
	replace dvage17 = `ii' if (dag>=5*(`ii'-1) & dag<5*`ii')
}
replace dvage17 = 17 if (dag>79)

gen year = stm

gen gor = drgn1
/* Northern Ireland recoded to East Midlands for imputing wealth. This reflects
the omission of Northern Ireland from the WAS, and the observation that the 
GDP per capita of NI (25981) was closest to that of East Midlands (25946) in 
2018, as reported by Office for National Statistics - Regional economic activity 
by gross domestic product, UK: 1998 to 2018 */
gen gor2 = gor
replace gor2 = 5 if (gor==13)

gen sex = 1
replace sex=2 if (dgn==0)

gen nk = dnc

gen na = 1
replace na = 2 if (idpartner>0)

/*
dhe2 = 1 very good / excellent - reference
dhe2 = 2 good
dhe2 = 3 fair
dhe2 = 4 poor
*/
gen dhe2=0
replace dhe2=1 if (dhe>3)
replace dhe2=2 if (dhe==3)
replace dhe2=3 if (dhe==2)
replace dhe2=4 if (dhe==1)
gen dhesp2=0
replace dhesp2=4 if (dhesp>3)
replace dhesp2=3 if (dhesp==3)
replace dhesp2=2 if (dhesp==2)
replace dhesp2=1 if (dhesp==1)

gen grad = 0
replace grad=1 if (deh_c3==1)
gen gradsp = 0
replace gradsp=1 if (dehsp_c3==1)

gen emp = (les_c3==1)
gen empsp = (lessp_c3==1)

gen inci = sinh(ypnbihs_dv)
sort idbenefitunit
by idbenefitunit: egen inc = sum(inci)
replace inc = inc * 12

gen nk04i = (dag<5)
by idbenefitunit: egen nk04 = sum(nk04i)

/* regression variables */
gen idnk04 = (nk04>0)
gen dhe2grad = dhe2 * grad
gen dhe2ngrad = dhe2 * (1-grad)
gen dlltsdgrad = dlltsd * grad
gen dlltsdngrad = dlltsd * (1-grad)
gen empage = emp * dvage17
gen single_woman = (na==1) * (sex==2) * (dag>17)
gen single_man = (na==1) * (sex==1) * (dag>17)
gen couple = (na==2)
gen single = (na==1)
local seed = $seedBase + $seedAdjust
global seedAdjust = $seedAdjust + 1
set seed `seed'
gen ee = rnormal()
gen ee2 = runiform()

gen pensioner = (ypnoab > 0.01)

gen was = 0

gen long bu = idbenefitunit

gen couple_ref = couple * (sex==1)
sort bu
by bu: egen chk2 = sum(couple_ref)
replace couple_ref = 0 if (chk2>1)
replace couple_ref = couple if (couple_ref==0 & chk2==0)
drop chk2

gen pct = .
gen dwt2 = round(dwt*10000)
xtile pct1 = inc [fweight=dwt2] if (single_woman & grad), nq(10)
replace pct = pct1 if (pct1<.)
drop pct1
xtile pct1 = inc [fweight=dwt2] if (single_man & grad), nq(10)
replace pct = pct1 if (pct1<.)
drop pct1
xtile pct1 = inc [fweight=dwt2] if (single_woman & grad==0), nq(10)
replace pct = pct1 if (pct1<.)
drop pct1
xtile pct1 = inc [fweight=dwt2] if (single_man & grad==0), nq(10)
replace pct = pct1 if (pct1<.)
drop pct1
xtile pct1 = inc [fweight=dwt2] if (couple_ref & grad), nq(10)
replace pct = pct1 if (pct1<.)
drop pct1
xtile pct1 = inc [fweight=dwt2] if (couple_ref & grad==0), nq(10)
replace pct = pct1 if (pct1<.)
drop pct1


/**********************************************************************
*	save working data
*********************************************************************/
save "ukhls_wealthtemp.dta", replace


/**********************************************************************
*	analyse sample
*********************************************************************/
/*
use "ukhls_wealthtemp.dta", clear
tab gor2 [fweight=dwt2]
tab dvage17 if (dvage17>4) [fweight=dwt2]
tab sex if (dvage17>4) [fweight=dwt2]
tab na if (single_woman + single_man + couple_ref > 0) [fweight=dwt2]
tab nk if (single_woman + single_man + couple_ref > 0) [fweight=dwt2]
tab nk04 if (single_woman + single_man + couple_ref > 0) [fweight=dwt2]
tab dhe if (dvage17>4) [fweight=dwt2]
tab dhe2 if (dvage17>4) [fweight=dwt2]
tab grad if (dvage17>4) [fweight=dwt2]
tab dlltsd if (dvage17>4) [fweight=dwt2]
tab emp if (dvage17>4) [fweight=dwt2]

gen chk = (inc<0.01)
tab chk if (single_woman + single_man + couple_ref > 0) [fweight=dwt2]
sum inc [fweight=dwt2] if (chk==0)
*/

/**********************************************************************
*	coarse exact matching
*
*	matching organised around 3 sets of ranking criteria, where rank 1
*	criteria are the most fine grained, and rank 3 are the most coarse
*	grained.
*********************************************************************/
* identify non-reference population and save for retrieval
use "ukhls_wealthtemp.dta", clear
gen treat = (single_woman + single_man + couple_ref)
gsort bu -treat
by bu: egen chk = sum(treat)
by bu: egen pensioners = sum(pensioner)
tab chk
drop chk
replace treat = 0 if (bu==bu[_n-1])
save "ukhls_wealthtemp1.dta", replace
keep if (treat==0)
save "ukhls_wealthtemp2.dta", replace

* identify reference population and append WAS data
use "ukhls_wealthtemp1.dta", clear
keep if (treat == 1)
keep if (year>=$yearWealth-1 & year<=$yearWealth+1)

// keep if _n <= 500

append using "was_wealthdata.dta"
drop if (bu_rp==0)
*keep if (year==$yearWealth)
if ($yearWealth < $wealthStartYear) {
	
	keep if (year<=$wealthStartYear)
}
else if ($yearWealth > $wealthEndYear) {
	
	keep if (year>=$wealthEndYear)
}
else {
	
	keep if (year>=$yearWealth-1 & year<=$yearWealth+1)
}


capture confirm variable unsec_debt_total
if _rc {
	di as error "was_wealthdata.dta must include unsec_debt_total for initial unsecured debt stocks"
	exit 111
}
capture confirm variable highcost_debt_proxy
if _rc {
	di as error "was_wealthdata.dta must include highcost_debt_proxy for initial unsecured debt stocks"
	exit 111
}
recode unsec_debt_total highcost_debt_proxy (missing=0)
gen unsec_high = highcost_debt_proxy
replace unsec_high = 0 if (unsec_high<0 | unsec_high>=.)
gen unsec_low = lowcost_debt
replace unsec_low = 0 if (unsec_low<0 | unsec_low>=.)

* limit sample
gen chk = 0
sort bu
replace chk = 1 if (bu==bu[_n-1] & treat==0)
keep if (chk == 0)
drop chk
recode treat dlltsdsp gradsp empsp (mis=0)

* adjust matching variables
gen tt = 0
replace tt = 1 if (single_woman)
replace tt = 2 if (single_man)
replace tt = 3 if (na==2)

/*
dhe3 = 1 good
dhe3 = 2 fair
dhe3 = 3 poor
*/
gen dhe3 = 0
replace dhe3 = 1 if (dhe2<3)
replace dhe3 = 2 if (dhe2==3)
replace dhe3 = 3 if (dhe2==4)
gen dhe4 = dhe3
replace dhe4 = 2 if dhe4==3

/*
dvage07: 
1 = under 30
2 = 30-39
3 = 40-49
4 = 50-59
5 = 60-69
6 = 70-79
7 = 80+
*/
gen dvage07 = 0
replace dvage07 = 1 if (dvage17<7)
replace dvage07 = 2 if (dvage17==7 | dvage17==8)
replace dvage07 = 3 if (dvage17==9 | dvage17==10)
replace dvage07 = 4 if (dvage17==11 | dvage17==12)
replace dvage07 = 5 if (dvage17==13 | dvage17==14)
replace dvage07 = 6 if (dvage17==15 | dvage17==16)
replace dvage07 = 7 if (dvage17==17)

/*
dnk2
0, 1, 2, 3+
*/
gen nk2 = nk
replace nk2 = 3 if (nk2>3)
gen nk3 = (nk2>0)

/*
gor3:
1: North East and West Midlands 
2: Yorkshire and North West
3: Scotland, East Midlands, Northern Ireland, Wales 
4: London, East of England
5: South West,
6: South East
*/
gen gor3 = 0
replace gor3 = 1 if (gor2==1 | gor2==6)
replace gor3 = 2 if (gor2==4 | gor2==2)
replace gor3 = 3 if (gor2==5 | gor2==11 | gor2==12 | gor2==13)
replace gor3 = 4 if (gor2==8 | gor2==7)
replace gor3 = 5 if (gor2==10)
replace gor3 = 6 if (gor2==9)
gen gor4 = gor3
replace gor4 = 5 if (gor4==6)

gen pct2 = 0
replace pct2 = 1 if (pct<3)
replace pct2 = 2 if (pct==3 | pct==4)
replace pct2 = 3 if (pct==5 | pct==6)
replace pct2 = 4 if (pct==7 | pct==8)
replace pct2 = 5 if (pct>8)

sort idhh bu

gen smp = 0
gen rnk = 0
gen mtc = 0
gen wealthi = -9
gen tot_peni = -9
gen housingi = -9
gen mortgagei = -9
gen unsec_lowi = -9
gen unsec_highi = -9
gen op_membui = -9
gen pp_membui = -9
qui {
	sum treat, mean
	local nn = r(mean) * r(N)
}
forval kk = 1/`nn' {
// loop over each reference person in dataset to match to 

	qui {
	// consider data points in "from" dataset

		gen chk = 1-treat
		local rnk = 1
		foreach vv in tt dhh_owned grad gradsp gor3 dhe3 idnk04 nk2 dvage07 pct emp empsp pensioners {
		// limit data point in from dataset to those with the same discrete characteristics
			replace chk = 0 if (`vv'!=`vv'[`kk'])  
		}
		sum chk, mean
	}
	if (r(mean)==0) {
	// no match obtained to rnk 1 coarse matching criteria - consider rnk 2 criteria

		qui {
			drop chk
			gen chk = 1-treat
			local rnk = 2
			foreach vv in tt dhh_owned grad gor3 nk3 dvage07 pct2 pensioners {
				replace chk = 0 if (`vv'!=`vv'[`kk'])
			}
			sum chk, mean
		}
		if (r(mean)==0) {
		// no match obtained to rnk 2 coarse matching criteria - consider rnk 3 criteria
			
			qui {
				drop chk
				gen chk = 1-treat
				local rnk = 3
				foreach vv in tt dhh_owned dvage07 pct2 {
					replace chk = 0 if (`vv'!=`vv'[`kk'])
				}
				sum chk, mean
			}
			if (r(mean)==0) {
			// no match obtained to rnk 3 coarse matching criteria - consider rnk 3 criteria
				
				qui {
					drop chk
					gen chk = 1-treat
					local rnk = 4
					foreach vv in tt dvage07 pct2 {
						replace chk = 0 if (`vv'!=`vv'[`kk'])
					}
					sum chk, mean
				}
				if (r(mean)==0) {
					disp "failed to find match"
					local rnk = 5
				}
			}
		}
	}
	qui {
		replace smp = r(mean)*r(N) if (_n==`kk')
		if (r(mean)>0) {
		// the matching pool is not empty
		
			local ee = ee2[`kk']
			preserve
			keep if (chk==1)
			if (r(mean)*r(N)>1) {
			// multiple matches - select random observation
				
				sum dwt
				gen smp_cdf = 0
				replace smp_cdf = dwt / r(sum) if (_n==1)
				replace smp_cdf = smp_cdf[_n-1] + dwt / r(sum) if (_n>1)
				gen switch = (smp_cdf>`ee')
				gen slct = 0
				disp `ee'
				replace slct = 1 if (switch==1 & _n==1)
				replace slct = 1 if (switch > switch[_n-1])
				keep if slct==1
			}
			local mtc = bu[1]
			local ww = wealth[1]
			local pw = tot_pen[1]
			local hw = dvhvalue[1]
			local mm = main_mort[1]
			local ul = unsec_low[1]
			local uh = unsec_high[1]
			local op = op_membu[1]
			local pp = pp_membu[1]
			restore
			replace mtc=`mtc' if (_n==`kk')
			replace wealthi = `ww' if (_n==`kk')
			replace tot_peni = `pw' if (_n==`kk')
			replace housingi = `hw' if (_n==`kk')
			replace mortgagei = `mm' if (_n==`kk')
			replace unsec_lowi = `ul' if (_n==`kk')
			replace unsec_highi = `uh' if (_n==`kk')
			replace op_membui = `op' if (_n==`kk')
			replace pp_membui = `pp' if (_n==`kk')
		}
		replace rnk=`rnk' if (_n==`kk')
		drop chk
	}
	if (mod(`kk',100)==0) disp "matched to observation `kk'"
}
keep if (treat)


/**********************************************************************
*	append non-reference population
*********************************************************************/
append using "ukhls_wealthtemp2.dta"
sort bu
recode wealthi (. -9 = 0)
recode tot_peni (. -9 = 0)
recode housingi (. -9 = 0)
recode mortgagei (. -9 = 0)
recode unsec_lowi (. -9 = 0)
recode unsec_highi (. -9 = 0)
recode op_membui (. -9 = 0)
recode pp_membui (. -9 = 0)
by bu: egen total_wealth = sum(wealthi)
by bu: egen total_pensions = sum(tot_peni)
by bu: egen housing_wealth = sum(housingi)
by bu: egen mortgage_debt = sum(mortgagei)
by bu: egen unsecured_low_debt = sum(unsec_lowi)
by bu: egen unsecured_high_debt = sum(unsec_highi)
drop op_membu pp_membu
by bu: egen op_membu = sum(op_membui)
by bu: egen pp_membu = sum(pp_membui)
gen contRateOPEe = 0
replace contRateOPEe = 0.05 if ((treat & op_membu==1) | (op_membu==2 & (dag>17)))
gen contRateOPEr = contRateOPEe
gen contRatePP = 0
replace contRatePP = 0.05 if ((treat & pp_membu==1) | (pp_membu==2 & (dag>17)))

// adjust for receipt of pension income
// from age 65, any receipt of pension income in benefit unit assume all adult members are pensioners
// under age 65, allow for mixed pensioner / non-pensioner benefit units
by bu: egen max_age = max(dag)
gen init_pensions = total_pensions
replace total_pensions = 0 if (pensioners>0 & max_age>=65)
replace total_pensions = total_pensions * max(0,(na-pensioners)/max(1,na)) if (max_age<65)
gen adj_wealth = total_pensions - init_pensions
replace total_wealth = total_wealth + adj_wealth if (adj_wealth < 0)

recode total_wealth (-9=0)
recode total_pensions (-9=0)
recode housing_wealth (-9=0)
recode mortgage_debt (-9=0)
recode unsecured_low_debt (-9=0)
recode unsecured_high_debt (-9=0)
recode op_membu (-9=0)
recode pp_membu (-9=0)
label var total_wealth "total wealth net of liabilities of benefit unit including housing, business and private (personal and occupational) pensions"
label var total_pensions "value of all private (personal and occupational) pensions of benefit unit"
label var housing_wealth "value of main home gross of mortgage debt of benefit unit"
label var mortgage_debt "total mortgage debt owed on main home of benefit unit"
label var unsecured_low_debt "low-cost unsecured debt of benefit unit"
label var unsecured_high_debt "high-cost unsecured debt of benefit unit"
label var contRateOPEe "Employee contribution rate to occupational pension"
label var contRateOPEr "Employer contribution rate to occupational pension"
label var contRatePP "Employee contribution rate to personal pension"
save ukhls_wealthtemp3, replace

/*
sum total_wealth [fweight=dwt2] if (single_woman & rnk<4), detail
sum total_wealth [fweight=dwt2] if (single_man & rnk<4), detail
sum total_wealth [fweight=dwt2] if (couple_ref & rnk<4), detail
sum total_wealth [fweight=dwt2] if (rnk<4), detail

sum total_wealth [fweight=dwt2] if (single_woman), detail
sum total_wealth [fweight=dwt2] if (single_man), detail
sum total_wealth [fweight=dwt2] if (couple_ref), detail
sum total_wealth [fweight=dwt2], detail
*/


/**********************************************************************
*	clean data and save
*********************************************************************/
use ukhls_wealthtemp3, clear
drop dvage17 year gor gor2 sex nk na dhe2 dhesp2 grad gradsp emp empsp inci inc nk04i nk04 idnk04 dhe2grad dhe2ngrad ///
dlltsdgrad dlltsdngrad empage single_woman single_man couple single ee ee2 was bu couple_ref pct dwt2 treat case person_id ///
p_healths dlltsdsp healths wealth bu_rp tt dhe3 dhe4 dvage07 nk2 nk3 gor3 gor4 pct2 ///
wealthi tot_peni housingi mortgagei unsec_low unsec_high unsec_lowi unsec_highi
recode rnk smp mtc (missing = -9)
label var rnk "matching level: 1 = most fine, 2, 3, 4 = most coarse, 5 = no match"
label var smp "matching sample - number of matched candidates to choose from"
label var mtc "benefit unit id (bu) of matched observation"
save "population_initial_fs_UK_$yearWealth", replace

cap log close 

/**************************************************************************************
* clean-up and exit
**************************************************************************************/
#delimit ;
local files_to_drop 
	ukhls_wealthtemp.dta
	ukhls_wealthtemp1.dta
	ukhls_wealthtemp2.dta
	ukhls_wealthtemp3.dta
	;
#delimit cr // cr stands for carriage return

foreach file of local files_to_drop { 
	erase "$dir_data/`file'"
}


