**************************************************************************
*         Relationship in hh  
************************************************************************

cd "${path}/data"
pwd
capture confirm file "$em_original/$file_input.txt"				//confirm file exists in folder original
insheet using "$em_original/$file_input.txt", clear //import UKMOD input data

preserve
drop if idmother==0
drop if dag<18  //drop non-adults
keep idmother 
capture duplicates drop	  //just keep one copy of idmother for each mother of adult child(ren)
rename idmother idperson  //for the purpose of merging to identify the mother
save id_mother_of_adult_ch,replace
restore

preserve
drop if idfather==0
drop if dag<18  //drop non-adults
keep idfather 
capture duplicates drop	  //just keep one copy of idfather for each father of adult child(ren)
rename idfather idperson //for the purpose of merging to identify the father
save id_father_of_adult_ch,replace
restore

gen d_adult_ch=((idmother>0|idfather>0) & dag>=18) //dummy of being a adult child living with their parent(s)
label variable d_adult_ch "1(adult child living with parents)"
su d_adult_ch


//gen the dummy of being a mother of adult child
merge 1:1 idperson using id_mother_of_adult_ch
*assert _merge!=2 //59 contradictions in 27,473 observations
gen d_mother_of_adult_ch = (_merge == 3) 
drop _merge
//gen the dummy of being a father of adult child
merge 1:1 idperson using id_father_of_adult_ch
*assert _merge!=2 //59 contradictions in 27,473 observations
gen d_father_of_adult_ch = (_merge == 3) 
drop _merge

//gen the dummy of being a parent of adult child
gen d_parent_adult_ch=(d_mother_of_adult_ch==1|d_father_of_adult_ch==1)
label variable d_parent_adult_ch "1(parent of adult child(ren))"

keep d_adult_ch d_parent_adult_ch idperson
rename idperson temp_before_idperson  //for the purpose of merging with the dropped sample
save parent_adult_ch,replace
