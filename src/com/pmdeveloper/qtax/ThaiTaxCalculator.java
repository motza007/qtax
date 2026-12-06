package com.pmdeveloper.qtax;

import java.util.List;

/**
 * Thai Personal Income Tax (ภ.ง.ด.90 / 91) progressive bracket calculator (0% - 35%)
 * combining manual annual income, 50 Tavi certificates, standard 40(1)/40(8) expense,
 * personal allowance, and capped itemized tax deductions (incl. 2x e-Donation).
 */
public final class ThaiTaxCalculator {

    public static final class PersonalTaxSummary {
        public double grossIncome;
        public double taviIncome;
        public double standardExpense;
        public double personalAllowance;
        public double itemizedDeductions;
        public double taxableIncome;
        public int topBracketPct;
        public double estimatedTax;
        public double taxAlreadyWithheld;
        public double netPayableOrRefund; // positive = payable, negative = refund
    }

    private static final double[] BRACKET_CAPS = {
            150_000.0, 300_000.0, 500_000.0, 750_000.0,
            1_000_000.0, 2_000_000.0, 5_000_000.0, Double.MAX_VALUE
    };
    private static final double[] BRACKET_RATES = {
            0.00, 0.05, 0.10, 0.15, 0.20, 0.25, 0.30, 0.35
    };

    private ThaiTaxCalculator() {}

    public static PersonalTaxSummary calculate(
            List<TaxRecord> records,
            double manualAnnualIncome,
            boolean merchant408) {
        PersonalTaxSummary s = new PersonalTaxSummary();
        double taviInc = 0.0;
        double withheld = 0.0;
        double ins = 0.0;
        double home = 0.0;
        double fund = 0.0;
        double eRec = 0.0;
        double don2xRaw = 0.0;
        double otherDed = 0.0;

        if (records != null) {
            for (TaxRecord r : records) {
                if (r == null) continue;
                if ("TAVI_50".equals(r.docType)) {
                    taviInc += Math.max(0.0, r.grandTotal);
                    withheld += Math.max(0.0, r.whtAmount);
                } else if ("DEDUCTION".equals(r.docType)) {
                    double amt = Math.max(0.0, r.grandTotal);
                    String dt = r.deductionType != null ? r.deductionType : "OTHER_DEDUCT";
                    switch (dt) {
                        case "INSURANCE": ins += amt; break;
                        case "HOME_LOAN": home += amt; break;
                        case "FUND_SSO": fund += amt; break;
                        case "E_RECEIPT": eRec += amt; break;
                        case "DONATION_2X": don2xRaw += amt; break;
                        default: otherDed += amt; break;
                    }
                }
            }
        }

        s.taviIncome = round2(taviInc);
        s.grossIncome = round2(Math.max(0.0, manualAnnualIncome) + taviInc);
        if (s.grossIncome <= 0.0) {
            s.taxAlreadyWithheld = round2(withheld);
            s.netPayableOrRefund = round2(-withheld);
            return s;
        }

        if (merchant408) {
            s.standardExpense = round2(s.grossIncome * 0.60);
        } else {
            s.standardExpense = round2(Math.min(100_000.0, s.grossIncome * 0.50));
        }

        s.personalAllowance = 60_000.0;
        double baseDed = Math.min(100_000.0, ins)
                + Math.min(100_000.0, home)
                + Math.min(300_000.0, fund)
                + Math.min(50_000.0, eRec)
                + otherDed;

        double beforeDonation = Math.max(0.0, s.grossIncome - s.standardExpense - s.personalAllowance - baseDed);
        double donationAllowed = Math.min(don2xRaw * 2.0, beforeDonation * 0.10);

        s.itemizedDeductions = round2(baseDed + donationAllowed);
        s.taxableIncome = round2(Math.max(0.0, s.grossIncome - s.standardExpense - s.personalAllowance - s.itemizedDeductions));
        s.estimatedTax = round2(computeProgressiveTax(s.taxableIncome));
        s.topBracketPct = topBracketPercent(s.taxableIncome);
        s.taxAlreadyWithheld = round2(withheld);
        s.netPayableOrRefund = round2(s.estimatedTax - s.taxAlreadyWithheld);
        return s;
    }

    public static double computeProgressiveTax(double taxableIncome) {
        if (taxableIncome <= 150_000.0) return 0.0;
        double tax = 0.0;
        double prevCap = 0.0;
        for (int i = 0; i < BRACKET_CAPS.length; i++) {
            double cap = BRACKET_CAPS[i];
            if (taxableIncome <= prevCap) break;
            double slice = Math.min(taxableIncome, cap) - prevCap;
            if (slice > 0) tax += slice * BRACKET_RATES[i];
            prevCap = cap;
        }
        return round2(tax);
    }

    public static int topBracketPercent(double taxableIncome) {
        if (taxableIncome <= 150_000.0) return 0;
        for (int i = 0; i < BRACKET_CAPS.length; i++) {
            if (taxableIncome <= BRACKET_CAPS[i]) return (int) Math.round(BRACKET_RATES[i] * 100.0);
        }
        return 35;
    }

    private static double round2(double v) {
        return Math.round(v * 100.0) / 100.0;
    }
}
