package simpaths.model.benefitunit;

import microsim.statistics.IDoubleSource;
import simpaths.data.ManagerRegressions;
import simpaths.data.Parameters;
import simpaths.data.RegressionName;
import simpaths.model.BenefitUnit;
import simpaths.model.enums.TimeVaryingRate;

public class WealthHousing {

    private double wealthPrptyValue;            // value of the property
    private double inYearAccrualPty;            // accrued property wealth in the year
    private double inYearAccrualMtg;            // accrued mortgage debt in the year
    private double wealthMortgageDebtValue;     // value of outstanding mortgage debt
    private double wealthNetInnovation;         // persistent residual state for net housing wealth
    private double wealthMortgageDebtInnovation; // persistent residual state for mortgage debt


    /******************************************************
     * CONSTRUCTORS
     ******************************************************/

    public WealthHousing() {
        // used to initialise to zero
        wealthPrptyValue = 0.0;
        wealthMortgageDebtValue = 0.0;
        inYearAccrualPty = 0.0;
        inYearAccrualMtg = 0.0;
        wealthNetInnovation = 0.0;
        wealthMortgageDebtInnovation = 0.0;
    }

    public WealthHousing(WealthHousing original) {
        // used to generate lag objects
        wealthPrptyValue = original.wealthPrptyValue;
        wealthMortgageDebtValue = original.wealthMortgageDebtValue;
        inYearAccrualPty = original.inYearAccrualPty;
        inYearAccrualMtg = original.inYearAccrualMtg;
        wealthNetInnovation = original.wealthNetInnovation;
        wealthMortgageDebtInnovation = original.wealthMortgageDebtInnovation;
    }

    public WealthHousing(double wealthPrptyValue, double wealthMortgageDebtValue) {
        // used for initial population
        this.wealthPrptyValue = wealthPrptyValue;
        this.wealthMortgageDebtValue = wealthMortgageDebtValue;
        wealthNetInnovation = 0.0;
        wealthMortgageDebtInnovation = 0.0;
    }


    /******************************************************
     * UTILITY METHODS
     ******************************************************/

    public double projectReturnAnnual(int year) {
        // projects returns - see BenefitUnit.setInvestmentIncomeAnnual()
        if (isHomeOwner()) {
            inYearAccrualPty = wealthPrptyValue * Parameters.getTimeSeriesRate(year, TimeVaryingRate.RealHousingReturn);
            if (isMortgageHolder())
                inYearAccrualMtg = wealthMortgageDebtValue * Parameters.getTimeSeriesRate(year, TimeVaryingRate.RealMortgageRate);
        }
        return inYearAccrualPty - inYearAccrualMtg;
    }

    public void projectValues(BenefitUnit benefitUnit, WealthHousing wealthHousingL1, double innovHomeownership, double innovNetValue,
                              double innovMortgageIncidence, double innovMortgageValue) {
        // projects values - see BenefitUnit.updateNonPensionWealth()

        boolean homeOwner = ManagerRegressions.getAnnualEventFromBiennial(benefitUnit, wealthHousingL1.isHomeOwner(), innovHomeownership, RegressionName.WealthHousingHW1a, RegressionName.WealthHousingHW1b);
        if (homeOwner) {

            double netHousing;
            double score, rmse, gauss;
            boolean continuingHomeOwner = wealthHousingL1.isHomeOwner();
            RegressionName housingValueRegression = continuingHomeOwner
                    ? RegressionName.WealthHousingHW1c
                    : RegressionName.WealthHousingHW1d;
            score = ManagerRegressions.getLinearRegression(housingValueRegression)
                    .getScore(benefitUnit, BenefitUnit.Variables.class);
            rmse = ManagerRegressions.getRmse(housingValueRegression);
            gauss = Parameters.getStandardNormalDistribution().inverseCumulativeProbability(innovNetValue);
            double shock = gauss * rmse;
            double transformedNetHousing = score + shock;
            if (continuingHomeOwner) {
                double persistence = ManagerRegressions
                        .getLinearRegression(RegressionName.WealthHousingHW1c)
                        .getCoefficient("HousingPersistence");
                wealthNetInnovation = persistence * wealthHousingL1.getWealthNetInnovation() + shock;
            } else {
                double continuationScore = ManagerRegressions
                        .getLinearRegression(RegressionName.WealthHousingHW1c)
                        .getScore(benefitUnit, BenefitUnit.Variables.class);
                wealthNetInnovation = transformedNetHousing - continuationScore;
            }
            netHousing = Math.sinh(transformedNetHousing);
            if (!Parameters.isFinite(netHousing))
                throw new RuntimeException("projec" +
                        "tion for net housing value is not finite");

            wealthMortgageDebtValue = 0.0;
            wealthPrptyValue = netHousing;

            // Until the mortgage is known, wealthPrptyValue holds equity, not gross
            // property value. Use the ownership transition already drawn by HW1.
            boolean newHomeOwner = !continuingHomeOwner;
            IDoubleSource mortgageRegressors = variable ->
                    variable == BenefitUnit.Variables.NewHomeowner
                            ? (newHomeOwner ? 1.0 : 0.0)
                            : benefitUnit.getDoubleValue(variable);
            boolean mortgageHolder;
            if (netHousing <= 0.0) {
                // An outright owner must have strictly positive equity.
                mortgageHolder = true;
            } else if (newHomeOwner && !wealthHousingL1.isMortgageHolder()) {
                mortgageHolder = innovMortgageIncidence < ManagerRegressions
                        .getBinomialRegression(RegressionName.WealthHousingHW2a)
                        .getProbability(mortgageRegressors, BenefitUnit.Variables.class);
            } else {
                mortgageHolder = ManagerRegressions.getAnnualEventFromBiennial(
                        benefitUnit, wealthHousingL1.isMortgageHolder(), innovMortgageIncidence,
                        RegressionName.WealthHousingHW2a, RegressionName.WealthHousingHW2b);
            }
            if (mortgageHolder) {
                boolean continuingMortgage = wealthHousingL1.isMortgageHolder();
                RegressionName mortgageValueRegression = continuingMortgage
                        ? RegressionName.WealthHousingHW2c
                        : RegressionName.WealthHousingHW2d;
                score = ManagerRegressions.getLinearRegression(mortgageValueRegression)
                        .getScore(mortgageRegressors, BenefitUnit.Variables.class);
                rmse = ManagerRegressions.getRmse(mortgageValueRegression);
                shock = mortgageShock(innovMortgageValue, score, rmse, netHousing);
                double transformedMortgageDebt = score + shock;
                double mortgageDebt = Math.exp(transformedMortgageDebt);
                if (!Double.isFinite(mortgageDebt) || mortgageDebt <= 0.0 || mortgageDebt <= -netHousing)
                    throw new IllegalStateException("Mortgage projection must leave positive gross property");

                if (continuingMortgage) {
                    double persistence = ManagerRegressions
                            .getLinearRegression(RegressionName.WealthHousingHW2c)
                            .getCoefficient("MortgagePersistence");
                    wealthMortgageDebtInnovation = persistence * wealthHousingL1.getWealthMortgageDebtInnovation() + shock;
                } else {
                    double continuationScore = ManagerRegressions
                            .getLinearRegression(RegressionName.WealthHousingHW2c)
                            .getScore(benefitUnit, BenefitUnit.Variables.class);
                    wealthMortgageDebtInnovation = transformedMortgageDebt - continuationScore;
                }
                wealthMortgageDebtValue = mortgageDebt;
            }
            wealthPrptyValue = netHousing + wealthMortgageDebtValue;
        }
    }

    // Preserve valid HW2 draws. Within the rejected interval, draw / F(cutoff)
    // is uniform, so it can be reused to sample the acceptable upper tail
    // without advancing any other innovation or changing the predicted equity.
    static double mortgageShock(double draw, double score, double rmse, double equity) {
        var normal = Parameters.getStandardNormalDistribution();
        double shock = normal.inverseCumulativeProbability(Math.max(draw, Math.ulp(1.0) / 2)) * rmse;
        if (equity >= 0.0 || Math.exp(score + shock) > -equity)
            return shock;
        if (!(rmse > 0.0))
            throw new IllegalStateException("No feasible mortgage draw for a deterministic amount");

        double cutoff = (Math.log(-equity) - score) / rmse;
        double rank = draw / normal.cumulativeProbability(cutoff);
        // Exact endpoints (including equality after rounding) have no interior rank.
        if (!(rank > 0.0 && rank < 1.0))
            rank = 0.5;
        double survival = (1.0 - rank) * normal.cumulativeProbability(-cutoff);
        // Invert the survival probability directly: 1 - survival can round to 1.
        if (!(survival > 0.0 && survival < 1.0))
            throw new IllegalStateException("Mortgage tail probability out of range at cutoff " + cutoff);
        return -cern.jet.stat.Probability.normalInverse(survival) * rmse;
    }

    /**************************************************************
     * GETTERS AND SETTERS
     **************************************************************/

    public double getWealthNetInnovation() {
        return wealthNetInnovation;
    }

    public double getWealthMortgageDebtInnovation() {
        return wealthMortgageDebtInnovation;
    }

    public void setWealthNetInnovation( double val ) {
        wealthNetInnovation = val;
    }

    public void setWealthMortgageDebtInnovation(double value) {
        wealthMortgageDebtInnovation = value;
    }

    public double getInYearAccrualNet() {
        return inYearAccrualPty - inYearAccrualMtg;
    }

    public double getInYearAccrualMtg() {
        return inYearAccrualMtg;
    }

    public double getInYearAccrualPty() {
        return inYearAccrualPty;
    }

    public boolean isHomeOwner() {
        return (wealthPrptyValue > 0.0);
    }

    public boolean isMortgageHolder() {
        return (wealthMortgageDebtValue > 0.0);
    }

    public double getWealthMortgageDebtValue() {
        return wealthMortgageDebtValue;
    }

    public void setWealthMortgageDebtValue(double val) {
        wealthMortgageDebtValue = val;
    }

    public double getWealthPrptyValue() {
        return wealthPrptyValue;
    }

    public void setWealthPrptyValue(double val) {
        wealthPrptyValue = val;
    }

    public double getWealthNetHousing() {
        return wealthPrptyValue - wealthMortgageDebtValue;
    }
}
