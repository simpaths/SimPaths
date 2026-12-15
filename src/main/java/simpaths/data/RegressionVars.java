package simpaths.data;

import java.util.List;
import java.util.Objects;
import java.util.function.Function;
import java.util.function.Predicate;
import java.util.regex.Pattern;

import org.apache.commons.math3.util.FastMath;

import simpaths.model.enums.*;
import simpaths.model.Person;

public class RegressionVars {
    private static Pattern EXACT_AGE_PTN = Pattern.compile("\\AAge(?<age>\\p{Digit}+)\\z");
    private static Pattern LOWER_AGE_PTN = Pattern.compile("\\A(?:Age|demAge)(?<age>\\p{Digit}+)plus\\z");
    private static Pattern AGE_RANGE_PTN = Pattern
            .compile("\\A(?:Age|demAge)(?<low_age>\\p{Digit}+)to(?<high_age>\\p{Digit}+)\\z");
    private static Pattern YEAR_PTN = Pattern.compile("\\A(?:Year|Y|demYear)(?<year>\\p{Digit}+)\\z");
    private static Pattern CUT_PTN = Pattern.compile("\\ACut\\p{Digit}+\\z");

    private static List<String> IGNORED_SUFFIXES = List.of("_Mixed", "_Formal", "_Fair", "_Good", "_Low", "_Medium",
            "_Poor", "_VeryGood");

    private static <T> Function<T, Double> test(Predicate<T> pred) {
        return t -> pred.test(t) ? 1.0 : 0.0;
    }

    private static <T, U> Function<T, Double> testEq(Function<T, U> get, U to) {
        return t -> to.equals(get.apply(t)) ? 1.0 : 0.0;
    }

    private static <T> Function<T, Double> ensurePositive(Function<T, Double> get) {
        return t -> {
            var value = get.apply(t);
            return Objects.isNull(value) ? 0.0 : Double.max(value, 0.0);
        };
    }

    private static Function<Person, Double> onPartner(Function<Person, Double> f) {
        return p -> {
            var partner = p.getPartner();
            return Objects.isNull(partner) ? 0.0 : f.apply(partner);
        };
    }

    private static String rmIgnoredSuffix(String str) {
        for (var suffix : IGNORED_SUFFIXES) {
            if (str.endsWith(suffix)) {
                return str.substring(0, str.length() - suffix.length());
            }
        }
        return str;
    }

    public static Function<Person, Double> person(String name) {
        {
            var ageMatcher = EXACT_AGE_PTN.matcher(name);
            if (ageMatcher.matches()) {
                var age = Integer.valueOf(ageMatcher.group("age"));
                return testEq(Person::getDemAge, age);
            }
        }

        {
            var ageMatcher = LOWER_AGE_PTN.matcher(name);
            if (ageMatcher.matches()) {
                var age = Integer.valueOf(ageMatcher.group("age"));
                return test(p -> p.getDemAge() >= age);
            }
        }

        {
            var ageMatcher = AGE_RANGE_PTN.matcher(name);
            if (ageMatcher.matches()) {
                var low = Integer.valueOf(ageMatcher.group("low_age"));
                var high = Integer.valueOf(ageMatcher.group("high_age"));
                return test(p -> p.getDemAge() >= low && p.getDemAge() <= high);
            }
        }

        {
            var yearMatcher = YEAR_PTN.matcher(name);
            if (yearMatcher.matches()) {
                var year = Integer.valueOf(yearMatcher.group("year"));
                return testEq(Person::getYear, year);
            }
        }

        if (CUT_PTN.matcher(name).matches()) {
            // ordered probit/logit cut points ignored when calculating score
            return p -> 0.0;
        }

        return switch (name) {
            case "Constant" -> p -> 1.0;
            case "Dag", "demAge" -> p -> (double) p.getDemAge();
            case "Dag_L1" -> p -> (double) (p.getDemAge() - 1);
            case "Dag_sq", "demAgeSq" -> p -> (double) (p.getDemAge() * p.getDemAge());
            case "demAge_demMaleFlag", "Dgn_Dag" -> p -> Gender.Male.equals(p.getDemMaleFlag()) ? p.getDemAge() : 0.0;
            case "Dag_sq_L1" -> p -> (double) (p.getDemAge() - 1) * (p.getDemAge() - 1);
            case "Log_GDP_per_capita" ->
                p -> Math.log(Parameters.getTimeSeriesValue(p.getYear(), TimeSeriesVariable.GDPperCapita));

            case "NeedCare", "careNeedFlag" -> testEq(Person::getCareNeedFlag, Indicator.True);
            case "ReceiveCare" -> test(p -> p.getHoursFormalSocialCare() + p.getCareHrsInformalWeek() > 0.01);
            case "CareMarketMixed", "careMarketMixed" ->
                test(p -> p.getHoursFormalSocialCare() > 0.01 && p.getCareHrsInformalWeek() > 0.01);
            case "CareMarketMixed_L1", "careMarketMixedL1" ->
                test(p -> p.getCareHrsFormalWeekL1() > 0.01 && p.getCareHrsInformalWeekL1() > 0.01);
            case "CareMarketInformal_L1", "careMarketInformalL1" ->
                test(p -> p.getCareHrsFormalWeekL1() < 0.01 && p.getCareHrsInformalWeekL1() > 0.01);
            case "CareMarketInformalPartner", "careMarketInformalPartner" ->
                onPartner(test(p -> p.getHoursFormalSocialCare() < 0.01 && p.getCareHrsInformalWeek() > 0.01));
            case "CareMarketFormal_L1", "careMarketFormalL1" ->
                test(p -> p.getCareHrsFormalWeekL1() > 0.01 && p.getCareHrsInformalWeekL1() < 0.01);
            case "CareMarketFormalPartner", "careMarketFormalPartner" ->
                onPartner(test(p -> p.getHoursFormalSocialCare() > 0.01 && p.getCareHrsInformalWeek() < 0.01));

            case "Dcpst_Single", "demPartnerStatusSingle" -> testEq(Person::getDemPartnerStatus, Dcpst.Single);
            case "Partnered", "demPartnerStatusPartnered" -> testEq(Person::getDemPartnerStatus, Dcpst.Partnered);
            case "Dcpst_Single_L1", "demPartnerStatusSingleL1" -> testEq(Person::getDemPartnerStatusL1, Dcpst.Single);

            case "demDChild" -> test(p -> p.getNumberChildrenAll() > 0);
            case "Dnc_L1", "demNChildL1" -> p -> p.getNumberChildrenAllL1().doubleValue();
            case "Dnc02_L1", "demNChild0to2L1" -> p -> p.getNumberChildren02L1().doubleValue();
            case "Dgn", "demMaleFlag" -> testEq(Person::getDemMaleFlag, Gender.Male);

            case "Dhe" -> Person::getHealthSelfRatedValue;
            case "Dhe_Excellent" -> testEq(Person::getHealthSelfRated, Dhe.Excellent);
            case "Dhe_VeryGood" -> testEq(Person::getHealthSelfRated, Dhe.VeryGood);
            case "Dhe_Good" -> testEq(Person::getHealthSelfRated, Dhe.Good);
            case "Dhe_Fair" -> testEq(Person::getHealthSelfRated, Dhe.Fair);
            case "Dhesp_VeryGood" -> onPartner(testEq(Person::getHealthSelfRated, Dhe.VeryGood));
            case "Dhesp_Good" -> onPartner(testEq(Person::getHealthSelfRated, Dhe.Good));
            case "Dhesp_Fair" -> onPartner(testEq(Person::getHealthSelfRated, Dhe.Fair));
            case "Dhm_L1" -> ensurePositive(Person::getHealthWbScore0to36L1);
            case "Dhe_mcs" -> Person::getHealthMentalMcs;
            case "Dhe_mcs_L1", "L_Dhe_mcs", "healthMentalMcsL1" -> ensurePositive(Person::getHealthMentalMcsL1);
            case "Dhe_mcs_sq" -> p -> {
                // Used to calculate he_eq5d in regHealthEQ5D
                var mcs = p.getHealthMentalMcs();
                return mcs * mcs;
            };
            // Used to calculate he_eq5d in regHealthEQ5D
            case "Dhe_mcs_c" -> p -> p.getHealthMentalMcs() - 51.5;
            case "Dhe_mcs_c_sq" -> p -> {
                // Used to calculate he_eq5d in regHealthEQ5D
                var mcs_c = p.getHealthMentalMcs() - 51.5;
                return mcs_c * mcs_c;
            };
            case "Dhe_mcs_times_pcs" -> p -> {
                // Used to calculate he_eq5d in regHealthEQ5D
                return p.getHealthMentalMcs() * p.getHealthPhysicalPcs();
            };
            case "Dhe_mcs_c_times_pcs_c" -> p -> {
                // Used to calculate he_eq5d in regHealthEQ5D
                return (p.getHealthMentalMcs() - 51.5) * (p.getHealthPhysicalPcs() - 49.9);
            };
            case "Dhe_pcs" -> Person::getHealthPhysicalPcs;
            case "Dhe_pcs_L1", "L_Dhe_pcs", "healthPhysicalPcsL1" -> ensurePositive(Person::getHealthPhysicalPcsL1);
            case "Dhe_pcs_sq" -> p -> {
                // Used to calculate he_eq5d in regHealthEQ5D
                var pcs = p.getHealthPhysicalPcs();
                return pcs * pcs;
            };
            case "Dhe_pcs_cb" -> p -> {
                // Used to calculate he_eq5d in regHealthEQ5D
                var pcs = p.getHealthPhysicalPcs();
                return pcs * pcs * pcs;
            };
            // Used to calculate he_eq5d in regHealthEQ5D
            case "Dhe_pcs_c" -> p -> p.getHealthPhysicalPcs() - 49.9;
            case "Dhe_pcs_c_sq" -> p -> {
                // Used to calculate he_eq5d in regHealthEQ5D
                var pcs_c = p.getHealthPhysicalPcs() - 49.9;
                return pcs_c * pcs_c;
            };
            case "Dls_L1" -> ensurePositive(Person::getDemLifeSatScore0to10L1);
            case "Dhmghq_L1" -> Person::gethealthPsyDstrss_lag1;

            case "Ded_Dcpst_Single" ->
                test(p -> Indicator.True.equals(p.getEduSpellFlag()) && Dcpst.Single.equals(p.getDemPartnerStatus()));
            case "Deh_c3_High", "eduHighestC4High" -> testEq(Person::getEduHighestC4, Education.High);
            case "Deh_c3_Medium", "Deh_c4_Medium", "eduHighestC4Medium" ->
                testEq(Person::getEduHighestC4, Education.Medium);
            case "Deh_c3_Low" -> test(p -> {
                var edu = p.getEduHighestC4();
                return Education.Low.equals(edu) || Education.InEducation.equals(edu);
            });
            case "Deh_c4_Low", "eduHighestC4Low" -> testEq(Person::getEduHighestC4, Education.Low);
            case "Deh_c4_Na", "eduHighestC4Na" -> test(p -> Education.InEducation.equals(p.getEduHighestC4())
                    || Indicator.True.equals(p.getEduSpellFlag()));
            case "Dhhtp_c4_CoupleChildren_L1", "demCompHhC4CoupleChL1" ->
                testEq(Person::getDemCompHhC4L1, Dhhtp_c4.CoupleChildren);
            case "Dhhtp_c4_CoupleNoChildren_L1" -> testEq(Person::getDemCompHhC4L1, Dhhtp_c4.CoupleNoChildren);
            case "Dhhtp_c4_SingleChildren_L1", "demCompHhC4SingleChL1" ->
                testEq(Person::getDemCompHhC4L1, Dhhtp_c4.SingleChildren);
            case "Dhhtp_c8_2_L1", "demCompHhC82L1" -> test(p -> {
                // Couple with no children, spouse student
                var partner = p.getPartner();
                return partner != null && Les_c4.Student.equals(partner.getLabC4L1())
                        && Dhhtp_c4.CoupleNoChildren.equals(p.getDemCompHhC4L1());
            });
            case "Dhhtp_c8_3_L1", "demCompHhC83L1" -> test(p -> {
                // Couple with no children, spouse not employed
                var partner = p.getPartner();
                return partner != null
                        && (Les_c4.NotEmployed.equals(partner.getLabC4L1())
                                || Les_c4.Retired.equals(partner.getLabC4L1()))
                        && Dhhtp_c4.CoupleNoChildren.equals(p.getDemCompHhC4L1());
            });
            case "Current_op_memb" -> test(p -> p.getPrivatePension().isWealthPensOpMemberFlag());
            case "Lnop_all" -> p -> {
                var pp = p.getPrivatePension();
                return pp.isWealthPensOpMemberFlag()
                        ? Math.log(
                                pp.getWealthPensOpEeContRate() + pp.getWealthPensOpErContRate())
                        : 0.0;
            };
            case "Earnings_Q2" -> testEq(Person::getEmploymentEarningsQuintile, Quintiles.Q2);
            case "Earnings_Q3" -> testEq(Person::getEmploymentEarningsQuintile, Quintiles.Q3);
            case "Earnings_Q4" -> testEq(Person::getEmploymentEarningsQuintile, Quintiles.Q4);
            case "Earnings_Q5" -> testEq(Person::getEmploymentEarningsQuintile, Quintiles.Q5);
            case "Employee_cont_0" -> test(p -> p.getPrivatePension().getWealthPensOpEeContRate() < 0.005);
            case "Employee_cont_3" -> test(p -> {
                var pRate = p.getPrivatePension().getWealthPensOpEeContRate();
                return pRate > 0.025 && pRate < 0.035;
            });
            case "Employee_cont_5" -> test(p -> {
                var pRate = p.getPrivatePension().getWealthPensOpEeContRate();
                return pRate > 0.045 && pRate < 0.055;
            });
            case "Asinhop_empee" -> p -> FastMath.asinh(p.getPrivatePension().getWealthPensOpEeContRate() * 100.0);
            case "Dhhtp_c8_4_L1", "demCompHhC84L1" -> test(p -> {
                // Couple with children, spouse employed
                var partner = p.getPartner();
                return partner != null && Les_c4.EmployedOrSelfEmployed.equals(partner.getLabC4L1())
                        && Dhhtp_c4.CoupleChildren.equals(p.getDemCompHhC4L1());
            });
            case "Dhhtp_c8_5_L1", "demCompHhC85L1" -> test(p -> {
                // Couple with children, spouse student
                var partner = p.getPartner();
                return partner != null && Les_c4.Student.equals(partner.getLabC4L1())
                        && Dhhtp_c4.CoupleChildren.equals(p.getDemCompHhC4L1());
            });
            case "Dhhtp_c8_6_L1", "demCompHhC86L1" -> test(p -> {
                // Couple with children, spouse not employed
                var partner = p.getPartner();
                return partner != null
                        && (Les_c4.NotEmployed.equals(partner.getLabC4L1())
                                || Les_c4.Retired.equals(partner.getLabC4L1()))
                        && Dhhtp_c4.CoupleChildren.equals(p.getDemCompHhC4L1());
            });
            case "Dhhtp_c8_7_L1", "demCompHhC4SingleNoChL1", "demCompHhC87L1" ->
                testEq(Person::getDemCompHhC4L1, Dhhtp_c4.SingleNoChildren);
            case "Dhhtp_c8_8_L1", "demCompHhC88L1" -> testEq(Person::getDemCompHhC4L1, Dhhtp_c4.SingleChildren);
            case "L_Dlltsd01", "healthDsblLongtermFlagL1" ->
                testEq(Person::getHealthDsblLongtermFlagL1, Indicator.True);
            case "FertilityRate", "fertilityRate" -> p -> Parameters.getFertilityF1Rate(p.getYear());
            case "Female" -> testEq(Person::getDemMaleFlag, Gender.Female);
            case "FinancialDistress" -> test(Person::getYFinDstrssFlag);
            case "InvMillsRatio" -> Person::getInverseMillsRatio;
            case "labStatusPartnerC3NotEmployedL1" -> test(p -> {
                // A person who was not active but has become active in this year should have an
                // employment_status_lag == null. In this case, "we" assume this means 0
                // for the Employment regression, where Lemployed is used.
                var partner = p.getPartner();
                return partner != null && (Les_c4.NotEmployed.equals(partner.getLabC4L1())
                        || Les_c4.Retired.equals(partner.getLabC4L1()));
            });
            case "NotEmployed_L1", "labStatusC4NotEmployedL1" -> testEq(Person::getLabC4L1, Les_c4.NotEmployed);
            // Other incomes "correspond to partner's and other family members' income as
            // well as capital income of various sources."
            case "UnemploymentRate" -> p -> Parameters.getUnemploymentRateByGenderEducationAgeYear(p.getDemMaleFlag(),
                    p.getEduHighestC4(), p.getDemAge(), p.getYear());
            // J1 uses the national UK unemployment-rate index constructed
            // in 14_reg_unemployment.do, not the legacy U1a-U1d series.
            case "unemploymentRate" -> p -> Parameters.getNationalUnemploymentRate(p.getYear());
            case "Year" -> p -> {
                return (Parameters.isFixTimeTrend && p.getYear() >= Parameters.timeTrendStopsIn)
                        ? (double) Parameters.timeTrendStopsIn
                        : (double) p.getYear();
            };
            case "Year_transformed", "demYearTransformed" -> p -> {
                return (Parameters.isFixTimeTrend && p.getYear() >= Parameters.timeTrendStopsIn)
                        ? (double) Parameters.timeTrendStopsIn - 2000
                        : (double) p.getYear() - 2000;
            };
            // Note: this returns base price year - 2000 (e.g. 17 for 2017 as base price
            // year) and monetary variables are then uprated from 2017 level to the
            // simulated year
            case "Ydses_c5_Q2_L1", "L_Ydses_c5_Q2" -> testEq(Person::getYBuQuintilesMonthC5L1, Ydses_c5.Q2);
            case "Ydses_c5_Q3_L1", "L_Ydses_c5_Q3" -> testEq(Person::getYBuQuintilesMonthC5L1, Ydses_c5.Q3);
            case "Ydses_c5_Q4_L1", "L_Ydses_c5_Q4" -> testEq(Person::getYBuQuintilesMonthC5L1, Ydses_c5.Q4);
            case "Ydses_c5_Q5_L1", "L_Ydses_c5_Q5" -> testEq(Person::getYBuQuintilesMonthC5L1, Ydses_c5.Q5);
            case "Ypncp_L1", "L_Ypncp", "yCapitalPersMonthL1" -> Person::getYCapitalPersMonthL1;
            case "Ypncp_L2", "yCapitalPersMonthL2" -> Person::getYCapitalPersMonthL2;
            case "L_Ypnoab", "yPensPersGrossMonthL1" -> Person::getYPensPersGrossMonthL1;
            case "Yplgrs_dv_L1", "yEmpPersGrossMonthL1" -> Person::getYEmpPersGrossMonthL1;
            case "Yplgrs_dv_L2", "yEmpPersGrossMonthL2" -> Person::getYEmpPersGrossMonthL2;
            case "Reached_Retirement_Age", "demPensAgeFlag" -> test(Person::hasReachedRetirementAge);
            case "Reached_Retirement_Age_Sp", "demPensPartnerAgeFlag" ->
                onPartner(test(Person::hasReachedRetirementAge));

            case "EmployedToUnemployed" -> test(
                    p -> Les_c4.EmployedOrSelfEmployed.equals(p.getLabC4L1()) && Les_c4.NotEmployed.equals(p.getLabC4())
                            && Indicator.False.equals(p.getHealthDsblLongtermFlag()));
            case "UnemployedToEmployed" -> test(p -> Les_c4.NotEmployed.equals(p.getLabC4L1())
                    && Indicator.False.equals(p.getHealthDsblLongtermFlagL1())
                    && Les_c4.EmployedOrSelfEmployed.equals(p.getLabC4()));
            case "PersistentUnemployed" ->
                test(p -> Les_c4.NotEmployed.equals(p.getLabC4()) && Les_c4.NotEmployed.equals(p.getLabC4L1())
                        && Indicator.False.equals(p.getHealthDsblLongtermFlag())
                        && Indicator.False.equals(p.getHealthDsblLongtermFlagL1()));
            case "NonPovertyToPoverty" -> test(p -> {
                var pf = p.getYPvrtyFlagL1();
                return pf != null && pf == 0 && p.getBenefitUnit().getYPvrtyFlag() == 1;
            });
            case "PovertyToNonPoverty" -> test(p -> {
                var pf = p.getYPvrtyFlagL1();
                return pf != null && pf == 1 && p.getBenefitUnit().getYPvrtyFlag() == 0;
            });
            case "PersistentPoverty" -> test(p -> {
                var pf = p.getYPvrtyFlagL1();
                return pf != null && pf == 1 && p.getBenefitUnit().getYPvrtyFlag() == 1;
            });
            // The updated FinDis workbook uses the Stata name
            // RealIncomeDecrease_D for D.log_income. This is a
            // continuous log-income change, not the binary decrease flag.
            case "RealIncomeChange", "RealIncomeDecrease_D" -> Person::getYearlyChangeInLogEDI;
            case "RealIncomeDecreaseFlag" -> test(Person::isDecreaseInYearlyEquivalisedDisposableIncome);
            case "D_Econ_benefits" -> test(Person::isReceivesBenefitsFlag_L1);
            // demPrptyFlagL1 has no personal history for newborns/immigrants (never
            // captured by @Lag yet); default to non-owner rather than NPE on unboxing.
            // Evaluated at the level of a benefit unit. If required, can be changed to
            // individual-level homeownership status.
            case "Dhh_owned_L1", "wealthPrptyFlagL1" -> test(Person::getDemPrptyFlagL1);
            // Evaluated at the level of a benefit unit. If required, can be changed to
            // individual-level homeownership status.
            case "labWageHrlyLogL1" -> p -> Math.log(p.getLabWageFullTimeHrlyL1());
            // Regressors used in the Covid-19 labour market module below:
            case "Employmentsonfullfurlough" -> p -> Parameters.getEmploymentsFurloughedFullForMonthYear(
                    p.getLabourMarket().getCovid19TransitionsMonth(), p.getYear());
            case "Employmentsonflexiblefurlough" -> p -> Parameters.getEmploymentsFurloughedFlexForMonthYear(
                    p.getLabourMarket().getCovid19TransitionsMonth(), p.getYear());
            case "CovidTransitionsMonth" -> p -> (double) p.getLabourMarket().getMonthForRegressor();
            case "Lhw_L1" -> p -> Objects.requireNonNullElse(p.getLabHrsWorkNewL1(), 0).doubleValue();
            case "Dgn_Lhw_L1" -> p -> {
                var out = p.getLabHrsWorkNewL1();
                return !Objects.isNull(out) && Gender.Male.equals(p.getDemMaleFlag()) ? out.doubleValue() : 0.0;
            };
            case "Lhw_10" -> testEq(Person::getLabourSupplyWeekly, Labour.TEN);
            case "Lhw_20" -> testEq(Person::getLabourSupplyWeekly, Labour.TWENTY);
            case "Lhw_30" -> testEq(Person::getLabourSupplyWeekly, Labour.THIRTY);
            case "Lhw_40" -> testEq(Person::getLabourSupplyWeekly, Labour.THIRTY_EIGHT);
            case "Covid19GrossPayMonthly_L1" -> Person::getCovidYLabGrossL1;
            case "Covid19ReceivesSEISS_L1" -> testEq(Person::getCovidSEISSReceivedFlag, Indicator.True);
            case "Les_c7_Covid_Furlough_L1" -> test(p -> {
                var furlough = p.getLabC7CovidL1();
                return Les_c7_covid.FurloughedFlex.equals(furlough) || Les_c7_covid.FurloughedFull.equals(furlough);
            });
            case "Blpay_Q2" -> testEq(Person::getCovidYLabGrossXt5, Quintiles.Q2);
            case "Blpay_Q3" -> testEq(Person::getCovidYLabGrossXt5, Quintiles.Q3);
            case "Blpay_Q4" -> testEq(Person::getCovidYLabGrossXt5, Quintiles.Q4);
            case "Blpay_Q5" -> testEq(Person::getCovidYLabGrossXt5, Quintiles.Q5);
            // Note: the values provided to the wage regression must be rebased to 2015, the
            // default BASE_PRICE_YEAR.
            case "realWageGrowth" -> p -> Parameters.getTimeSeriesIndex(p.getYear(), UpratingCase.Earnings);
            // Parameters stores the GDP series rebased to 2015=1.0; J1 uses the
            // equivalent UK real-GDP index on a 2015=100 scale.
            case "realGDPGrowth" -> p -> 100.0 * Parameters.getTimeSeriesValue(p.getYear(), TimeSeriesVariable.GDP);

            case "yBuQuintilesMonthC5Q2" -> testEq(Person::getYBuQuintilesMonthC5Current, Ydses_c5.Q2);
            case "yBuQuintilesMonthC5Q2L1" -> testEq(Person::getYBuQuintilesMonthC5L1, Ydses_c5.Q2);
            case "yBuQuintilesMonthC5Q3" -> testEq(Person::getYBuQuintilesMonthC5Current, Ydses_c5.Q3);
            case "yBuQuintilesMonthC5Q3L1" -> testEq(Person::getYBuQuintilesMonthC5L1, Ydses_c5.Q3);
            case "yBuQuintilesMonthC5Q4" -> testEq(Person::getYBuQuintilesMonthC5Current, Ydses_c5.Q4);
            case "yBuQuintilesMonthC5Q4L1" -> testEq(Person::getYBuQuintilesMonthC5L1, Ydses_c5.Q4);
            case "yBuQuintilesMonthC5Q5" -> testEq(Person::getYBuQuintilesMonthC5Current, Ydses_c5.Q5);
            case "yBuQuintilesMonthC5Q5L1" -> testEq(Person::getYBuQuintilesMonthC5L1, Ydses_c5.Q5);

            case "L_FinancialDistress" -> test(Person::getYFinDstrssFlag);
            case "labWageHrlyL1" -> p -> Double.max(p.getLabWageFullTimeHrlyL1(), 0.0);
            case "indPTRsL1" -> Person::getIndPTRsL1;
            case "yMiscPersGrossMonthL1" -> Person::getYMiscPersGrossMonthL1;
            case "yNonBenPersGrossMonthL1" -> Person::getYNonBenPersGrossMonthL1;
            case "yNonBenParentsGrossMonthL1" -> Person::getyNonBenParentsGrossMonthL1;
            case "yPensPersGrossMonthL2" -> Person::getYPensPersGrossMonthL2;
            case "yPersAndPartnerGrossDiffMonthL1" -> Person::getYPersAndPartnerGrossDiffMonthL1;

            // -----------------------------------------------------------------------
            // Pre-existing enum values used in estimation files (missing cases)
            // -----------------------------------------------------------------------
            case "careHrsFormalIhsL1" -> p -> FastMath.asinh(p.getCareHrsFormalWeekL1());
            case "careHrsInformalIhsL1" -> p -> FastMath.asinh(p.getCareHrsInformalWeekL1());
            case "careHrsProvidedWeekIhsL1" -> p -> FastMath.asinh(Double.max(p.getCareHrsProvidedWeekL1(), 0.0));
            case "careNeedFlagL1" -> testEq(Person::getCareNeedFlagL1, Indicator.True);
            case "careProvidedFlagL1" -> testEq(Person::getCareProvidedFlagL1, Indicator.True);
            case "careReceivedFlag" -> test(p -> {
                var cr = p.getCareReceivedFlag();
                return SocialCareReceipt.Formal.equals(cr) || SocialCareReceipt.Informal.equals(cr)
                        || SocialCareReceipt.Mixed.equals(cr);
            });
            case "careReceivedFlagL1" -> test(p -> p.getCareHrsTotalWeekL1() > 0.01);
            case "careReceivedPartnerFlag" ->
                onPartner(test(p -> p.getHoursFormalSocialCare() + p.getCareHrsInformalWeek() > 0.01));
            case "demAgePartnerDiffL1" -> p -> (double) p.getDemAgePartnerDiffL1();
            case "demParentsKnownFlagL1" -> testEq(Person::getDemParentsKnownFlagL1, Indicator.True);
            case "demParentsKnownFlag_yQ1L1", "demParentsKnownFlag_yQ2L1",
                    "demParentsKnownFlag_yQ3L1", "demParentsKnownFlag_yQ4L1",
                    "demParentsKnownFlag_yQ5L1" ->
                test(
                        p -> {
                            if (!Indicator.True.equals(p.getDemParentsKnownFlagL1())) {
                                return false;
                            }
                            var quintile = p.getYBuQuintilesMonthC5L1();
                            return switch (name) {
                                case "demParentsKnownFlag_yQ1L1" -> Ydses_c5.Q1.equals(quintile);
                                case "demParentsKnownFlag_yQ2L1" -> Ydses_c5.Q2.equals(quintile);
                                case "demParentsKnownFlag_yQ3L1" -> Ydses_c5.Q3.equals(quintile);
                                case "demParentsKnownFlag_yQ4L1" -> Ydses_c5.Q4.equals(quintile);
                                case "demParentsKnownFlag_yQ5L1" -> Ydses_c5.Q5.equals(quintile);
                                default -> false;
                            };
                        });
            case "demEnterPartnerFlagL1" -> test(p -> {
                if (!Objects.isNull(p.getDemEnterPartnerFlagL1())) {
                    return Indicator.True.equals(p.getDemEnterPartnerFlagL1());
                }
                var status1 = p.getDemPartnerStatusL1();
                var status2 = p.getDemPartnerStatusL2();
                return status1 != null && status2 != null && Dcpst.Partnered.equals(status1)
                        && !Dcpst.Partnered.equals(status2);
            });
            case "demEthnC4Asian" -> testEq(Person::getDemEthnC6, Ethnicity.Asian);
            case "demEthnC4Black" -> testEq(Person::getDemEthnC6, Ethnicity.Black);
            case "demEthnC4Other" -> test(p -> {
                var eth = p.getDemEthnC6();
                return Ethnicity.Other.equals(eth) || Ethnicity.Missing.equals(eth);
            });
            case "demNChildL1_demMaleFlag" ->
                p -> Gender.Male.equals(p.getDemMaleFlag()) ? p.getNumberChildrenAllL1().doubleValue() : 0.0;
            case "demNChild0to2L1_demMaleFlag" ->
                p -> Gender.Male.equals(p.getDemMaleFlag()) ? p.getNumberChildren02L1().doubleValue() : 0.0;
            case "demPartnerNYearL1" -> p -> (double) p.getDemPartnerNYearL1();
            case "demPartnerStatusPartneredL1" -> testEq(Person::getDemPartnerStatusL1, Dcpst.Partnered);
            case "demPensAgeFlag_NotEmployedL1" ->
                test(p -> p.hasReachedRetirementAge() && Les_c4.NotEmployed.equals(p.getLabC4L1()));
            case "demPensAgeFlag_Inactive", "demPensAgeFlag_InactiveL1" ->
                test(p -> p.hasReachedRetirementAge() && Les_c5.Inactive.equals(p.getLaggedLabourStatusC5()));
            case "demPensAgeFlag_Unemployed", "demPensAgeFlag_UnemployedL1" ->
                test(p -> p.hasReachedRetirementAge() && Les_c5.Unemployed.equals(p.getLaggedLabourStatusC5()));

            case "demRgnUKC", "UKC" -> testEq(Person::getRegion, Region.UKC);
            case "demRgnUKD", "UKD" -> testEq(Person::getRegion, Region.UKD);
            case "demRgnUKE", "UKE" -> testEq(Person::getRegion, Region.UKE);
            case "demRgnUKF", "UKF" -> testEq(Person::getRegion, Region.UKF);
            case "demRgnUKG", "UKG" -> testEq(Person::getRegion, Region.UKG);
            case "demRgnUKH", "UKH" -> testEq(Person::getRegion, Region.UKH);
            case "demRgnUKJ", "UKJ" -> testEq(Person::getRegion, Region.UKJ);
            case "demRgnUKK", "UKK" -> testEq(Person::getRegion, Region.UKK);
            case "demRgnUKL", "UKL" -> testEq(Person::getRegion, Region.UKL);
            case "demRgnUKM", "UKM" -> testEq(Person::getRegion, Region.UKM);
            case "demRgnUKN", "UKN" -> testEq(Person::getRegion, Region.UKN);

            case "eduHighestC4HighL1" -> testEq(Person::getEduHighestC4L1, Education.High);
            case "eduHighestC4LowL1" -> testEq(Person::getEduHighestC4L1, Education.Low);
            case "eduHighestC4Low_demAge" -> p -> Education.Low.equals(p.getEduHighestC4()) ? p.getDemAge() : 0.0;
            case "eduHighestC4MediumL1" -> testEq(Person::getEduHighestC4L1, Education.Medium);
            case "eduHighestC4Medium_demAge" -> p -> Education.Medium.equals(p.getEduHighestC4()) ? p.getDemAge() : 0.0;
            case "eduHighestC4NaL1" -> test(p -> Education.InEducation.equals(p.getEduHighestC4L1())
                    || Indicator.True.equals(p.getEduSpellFlagL1()));
            case "eduHighestParentC3Low", "eduHighestParentC3LowL1" ->
                test(p -> p.checkHighestParentalEducationEquals(Education.Low)
                        || p.checkHighestParentalEducationEquals(Education.InEducation));
            case "eduHighestParentC3Medium", "eduHighestParentC3MediumL1" ->
                test(p -> p.checkHighestParentalEducationEquals(Education.Medium));
            case "eduHighestPartnerC3LowL1" -> test(p -> Education.Low.equals(p.getEduHighestPartnerC4L1())
                    || Education.InEducation.equals(p.getEduHighestPartnerC4L1()));
            case "eduHighestPartnerC3MediumL1" -> testEq(Person::getEduHighestPartnerC4L1, Education.Medium);
            case "eduSampleFlag" -> testEq(Person::getEduSpellFlag, Indicator.True);
            case "eduSampleFlagL1" -> testEq(Person::getEduSpellFlagL1, Indicator.True);
            case "eduSampleFlag_Male" ->
                test(p -> Indicator.True.equals(p.getEduSpellFlag()) && Gender.Male.equals(p.getDemMaleFlag()));
            case "eduSampleFlag_McsL1" ->
                p -> Indicator.True.equals(p.getEduSpellFlag()) ? ensurePositive(Person::getHealthMentalMcsL1).apply(p)
                        : 0.0;
            case "eduSampleFlag_PcsL1" -> p -> Indicator.True.equals(p.getEduSpellFlag())
                    ? ensurePositive(Person::getHealthPhysicalPcsL1).apply(p)
                    : 0.0;
            case "eduSampleFlag_Q2L1" -> test(p -> Indicator.True.equals(p.getEduSpellFlag())
                    && Ydses_c5.Q2.equals(p.getYBuQuintilesMonthC5L1()));
            case "eduSampleFlag_Q3L1" -> test(p -> Indicator.True.equals(p.getEduSpellFlag())
                    && Ydses_c5.Q3.equals(p.getYBuQuintilesMonthC5L1()));
            case "eduSampleFlag_Q4L1" -> test(p -> Indicator.True.equals(p.getEduSpellFlag())
                    && Ydses_c5.Q4.equals(p.getYBuQuintilesMonthC5L1()));
            case "eduSampleFlag_Q5L1" -> test(p -> Indicator.True.equals(p.getEduSpellFlag())
                    && Ydses_c5.Q5.equals(p.getYBuQuintilesMonthC5L1()));
            case "eduSampleFlag_Single" ->
                test(p -> Indicator.True.equals(p.getEduSpellFlag()) && Dcpst.Single.equals(p.getDemPartnerStatus()));
            case "eduSampleFlag_demMaleFlag" ->
                test(p -> Indicator.True.equals(p.getEduSpellFlag()) && Gender.Male.equals(p.getDemMaleFlag()));
            case "eduSampleFlag_demNChild0to2L1" ->
                p -> Indicator.True.equals(p.getEduSpellFlag()) ? (double) p.getNumberChildren02L1() : 0.0;
            case "eduSampleFlag_demNChildL1" ->
                p -> Indicator.True.equals(p.getEduSpellFlag()) ? (double) p.getNumberChildrenAllL1() : 0.0;
            case "eduSampleFlag_yCapitalPersL1" ->
                p -> Indicator.True.equals(p.getEduSpellFlag()) ? p.getYCapitalPersMonthL1() : 0.0;
            case "eduSampleFlag_yCapitalPersL2" ->
                p -> Indicator.True.equals(p.getEduSpellFlag()) ? p.getYCapitalPersMonthL2() : 0.0;
            case "healthDsblLongtermFlag" -> testEq(Person::getHealthDsblLongtermFlag, Indicator.True);
            case "healthMentalPartnerMcsL1" -> onPartner(Person::getHealthMentalMcsL1);
            case "healthPhysicalPartnerPcsL1" -> onPartner(Person::getHealthPhysicalPcsL1);
            case "labPt" -> test(p -> Person.isPartTimeHours(p.getLabourSupplyHoursWeekly()));
            case "labStatusC3NotEmployedL1" ->
                test(p -> Les_c4.NotEmployed.equals(p.getLabC4L1()) || Les_c4.Retired.equals(p.getLabC4L1()));
            case "labStatusC3StudentL1", "labStatusC4StudentL1" -> testEq(Person::getLabC4L1, Les_c4.Student);
            case "labStatusC4NotEmployed_MaleL1" ->
                test(p -> Les_c4.NotEmployed.equals(p.getLabC4L1()) && Gender.Male.equals(p.getDemMaleFlag()));
            case "labStatusC4RetiredL1" -> testEq(Person::getLabC4L1, Les_c4.Retired);
            case "labStatusC4Student_MaleL1" ->
                test(p -> Les_c4.Student.equals(p.getLabC4L1()) && Gender.Male.equals(p.getDemMaleFlag()));
            case "labStatusC4Retired_MaleL1" ->
                test(p -> Les_c4.Retired.equals(p.getLabC4L1()) && Gender.Male.equals(p.getDemMaleFlag()));
            case "labStatusC5EmployedL1" -> testEq(Person::getLaggedLabourStatusC5, Les_c5.EmployedOrSelfEmployed);
            case "labStatusC5StudentL1" -> testEq(Person::getLaggedLabourStatusC5, Les_c5.Student);
            case "labStatusC5InactiveL1" -> testEq(Person::getLaggedLabourStatusC5, Les_c5.Inactive);
            case "labStatusC5UnemployedL1" -> testEq(Person::getLaggedLabourStatusC5, Les_c5.Unemployed);
            case "labStatusC5RetiredL1" -> testEq(Person::getLaggedLabourStatusC5, Les_c5.Retired);
            case "labStatusC5Student_MaleL1" ->
                test(p -> Les_c5.Student.equals(p.getLaggedLabourStatusC5()) && Gender.Male.equals(p.getDemMaleFlag()));
            case "labStatusC5Inactive_MaleL1" -> test(
                    p -> Les_c5.Inactive.equals(p.getLaggedLabourStatusC5()) && Gender.Male.equals(p.getDemMaleFlag()));
            case "labStatusC5Unemployed_MaleL1" -> test(p -> Les_c5.Unemployed.equals(p.getLaggedLabourStatusC5())
                    && Gender.Male.equals(p.getDemMaleFlag()));
            case "labStatusC5Retired_MaleL1" ->
                test(p -> Les_c5.Retired.equals(p.getLaggedLabourStatusC5()) && Gender.Male.equals(p.getDemMaleFlag()));
            case "labStatusPartnerC5InactiveL1" -> onPartner(testEq(Person::getLaggedLabourStatusC5, Les_c5.Inactive));
            case "labStatusPartnerC5UnemployedL1" ->
                onPartner(testEq(Person::getLaggedLabourStatusC5, Les_c5.Unemployed));
            case "labStatusPartnerAndOwnC42L1" ->
                testEq(Person::getLabStatusPartnerAndOwnC4L1, Lesdf_c4.EmployedSpouseNotEmployed);
            case "labStatusPartnerAndOwnC43L1" ->
                testEq(Person::getLabStatusPartnerAndOwnC4L1, Lesdf_c4.NotEmployedSpouseEmployed);
            case "labStatusPartnerAndOwnC44L1" ->
                testEq(Person::getLabStatusPartnerAndOwnC4L1, Lesdf_c4.BothNotEmployed);

            default -> {
                // Some suffixes are no longer used and ignored.
                var truncatedName = rmIgnoredSuffix(name);
                if (truncatedName != name) {
                    yield RegressionVars.person(truncatedName);
                }
                throw new RuntimeException("unknown Person regression variable " + name);
            }
        };
    }
}
