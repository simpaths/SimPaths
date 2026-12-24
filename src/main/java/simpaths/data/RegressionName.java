package simpaths.data;


import microsim.statistics.regression.RegressionType;

public enum RegressionName {

    ChildcareC1b(RegressionType.Linear),

    EducationE1a(RegressionType.Probit),
    EducationE1b(RegressionType.Probit),
    EducationE2(RegressionType.GenOrderedLogit),

    FertilityF1(RegressionType.Probit),
    FertilityF1b(RegressionType.Probit),

    PartnershipU1(RegressionType.Probit),
    // PartnershipU1b(RegressionType.Probit),
    PartnershipU2(RegressionType.Probit),

    HealthH1(RegressionType.GenOrderedLogit),
    // HealthH1b(RegressionType.GenOrderedLogit),
    HealthH2(RegressionType.Probit),

    HealthHM1Level(RegressionType.Linear),
    HealthHM2LevelMales(RegressionType.Linear),
    HealthHM2LevelFemales(RegressionType.Linear),
    HealthHM1Case(RegressionType.OrderedLogit),
    HealthHM2CaseMales(RegressionType.Linear),
    HealthHM2CaseFemales(RegressionType.Linear),

    HealthMCS1(RegressionType.Linear),
    HealthMCS2Males(RegressionType.Linear),
    HealthMCS2Females(RegressionType.Linear),

    HealthPCS1(RegressionType.Linear),
    HealthPCS2Males(RegressionType.Linear),
    HealthPCS2Females(RegressionType.Linear),

    LifeSatisfaction1(RegressionType.Linear),
    LifeSatisfaction2Males(RegressionType.Linear),
    LifeSatisfaction2Females(RegressionType.Linear),

    HealthEQ5D(RegressionType.Linear),

    RMSE(RegressionType.Linear),

    SocialCareS1b(RegressionType.Linear),
    SocialCareS2a(RegressionType.Probit),
    SocialCareS2b(RegressionType.Probit),
    SocialCareS2c(RegressionType.MultinomialLogit),
    SocialCareS2d(RegressionType.Linear),
    SocialCareS2e(RegressionType.Linear),
    SocialCareS2f(RegressionType.MultinomialLogit),
    SocialCareS2g(RegressionType.Linear),
    SocialCareS2h(RegressionType.Linear),
    SocialCareS2i(RegressionType.Linear),
    SocialCareS2j(RegressionType.Linear),
    SocialCareS2k(RegressionType.Linear),
    SocialCareS3a(RegressionType.Probit),
    SocialCareS3b(RegressionType.Probit),
    SocialCareS3c(RegressionType.OrderedLogit),
    SocialCareS3d(RegressionType.OrderedLogit),
    SocialCareS3e(RegressionType.Linear),

    WealthPensionPW1a(RegressionType.Logit),
    WealthPensionPW1b(RegressionType.Logit),
    WealthPensionPW1c(RegressionType.MultinomialLogit),
    WealthPensionPW1d(RegressionType.Linear),
    WealthPensionPW1e(RegressionType.MultinomialLogit),
    WealthPensionPW1f(RegressionType.Linear),
    WealthPensionPW2a(RegressionType.Logit),
    WealthPensionPW2b(RegressionType.Logit),
    WealthPensionPW2c(RegressionType.Linear),

    WealthHousingHW1a(RegressionType.Logit),
    WealthHousingHW1b(RegressionType.Logit),
    WealthHousingHW1c(RegressionType.Linear),
    WealthHousingHW1d(RegressionType.Linear),
    WealthHousingHW2a(RegressionType.Logit),
    WealthHousingHW2b(RegressionType.Logit),
    WealthHousingHW2c(RegressionType.Linear),
    WealthHousingHW2d(RegressionType.Linear),

    WealthFinancialFW2a(RegressionType.Logit),
    WealthFinancialFW2b(RegressionType.Logit),
    WealthFinancialFW2c(RegressionType.Linear),
    WealthFinancialFW2d(RegressionType.Linear),

    UnemploymentJ1(RegressionType.Probit),
    // Legacy names retained for compatibility with saved regression metadata.
    UnemploymentU1a(RegressionType.Probit),
    UnemploymentU1b(RegressionType.Probit),
    UnemploymentU1c(RegressionType.Probit),
    UnemploymentU1d(RegressionType.Probit),

    WagesMales(RegressionType.Linear),
    WagesMalesE(RegressionType.Linear),
    WagesMalesNE(RegressionType.Linear),
    WagesFemales(RegressionType.Linear),
    WagesFemalesE(RegressionType.Linear),
    WagesFemalesNE(RegressionType.Linear);

    private final RegressionType type;

    RegressionName(RegressionType tt) {
        type = tt;
    }

    public RegressionType getType() {
        return type;
    }
}
