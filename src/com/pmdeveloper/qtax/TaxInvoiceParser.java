package com.pmdeveloper.qtax;

import org.json.JSONArray;
import org.json.JSONObject;

import java.text.SimpleDateFormat;
import java.util.ArrayList;
import java.util.Date;
import java.util.List;
import java.util.Locale;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * Offline Thai Personal (ภ.ง.ด.90/91) + SME (ภ.พ.30 / ภ.ง.ด.3-53) invoice & tax document analyzer.
 * Strictly strips JSON, HTML/BBOX comments, Markdown, and technical tags (KAIZEN-016).
 */
public final class TaxInvoiceParser {
    private static final Pattern AMOUNT_PATTERN = Pattern.compile(
            "(?:THB|฿|USD|\\$|บาท|จำนวนเงินที่จ่าย|จำนวนเงิน|จำนวน|ยอดรวมสุทธิ|รวมทั้งสิ้น|ยอดสุทธิ|ภาษีมูลค่าเพิ่ม|ภาษีที่หักและนำส่งไว้|ยอดก่อนภาษี|หัก ณ ที่จ่าย|เบี้ยประกัน|ดอกเบี้ย|บริจาค|VAT|SUBTOTAL|TOTAL|WHT)?\\s*([0-9]{1,3}(?:,[0-9]{3})*(?:\\.[0-9]{1,2})?|[0-9]+\\.[0-9]{2})",
            Pattern.CASE_INSENSITIVE);
    private static final Pattern TAX_ID_PATTERN = Pattern.compile(
            "(?:(?:Tax\\s*ID|TIN|TAX|เลขประจำตัวผู้เสียภาษี(?:อากร)?|เลขผู้เสียภาษี)[:\\s#\\r\\n-]*)?(\\d[\\s\\-]?\\d{4}[\\s\\-]?\\d{5}[\\s\\-]?\\d{2}[\\s\\-]?\\d|\\d{13})",
            Pattern.CASE_INSENSITIVE);
    private static final Pattern BRANCH_PATTERN = Pattern.compile(
            "(?:สาขา(?:ที่)?|Branch)[:\\s#]*(\\d{1,5})", Pattern.CASE_INSENSITIVE);
    private static final Pattern INV_PATTERN = Pattern.compile(
            "(?:Inv(?:oice)?\\s*(?:No\\.?|#)?|Tax\\s*Inv(?:oice)?\\s*(?:No\\.?)?|เลขที่ใบกำกับ(?:ภาษี)?|เลขที่เอกสาร|เลขที่(?:รายการ)?)[:\\s#\\r\\n]*([A-Z0-9][A-Z0-9\\-/]{3,28})",
            Pattern.CASE_INSENSITIVE);
    private static final Pattern DATE_PATTERN = Pattern.compile(
            "(\\d{1,2}[\\s/\\-](?:ม\\.ค\\.|ก\\.พ\\.|มี\\.ค\\.|เม\\.ย\\.|พ\\.ค\\.|มิ\\.ย\\.|ก\\.ค\\.|ส\\.ค\\.|ก\\.ย\\.|ต\\.ค\\.|พ\\.ย\\.|ธ\\.ค\\.|Jan|Feb|Mar|Apr|May|Jun|Jul|Aug|Sep|Oct|Nov|Dec|\\d{1,2})[\\s/\\-]\\d{2,4}(?:\\s+\\d{1,2}[:.]\\d{2}(?:\\s*น\\.)?)?)",
            Pattern.CASE_INSENSITIVE);
    private static final Pattern BBOX_COMMENT_PATTERN = Pattern.compile("<!--[\\s\\S]*?-->");
    private static final Pattern JSON_TEXT_FALLBACK = Pattern.compile("\"text\"\\s*:\\s*\"((?:[^\"\\\\]|\\\\.)*)\"");
    private static final Pattern NOISE_PREFIX_TITLE = Pattern.compile(
            "^[A-Za-z0-9]{1,6}\\s+(?=(?:นาย|นางสาว|นาง|น\\.ส\\.|บริษัท|บจก\\.|หจก\\.|ร้าน))");
    private static final Pattern CURRENCY_TYPO = Pattern.compile("(\\d[0-9,]*\\.\\d{2})\\s*พท\\b");

    private static final String[] TH_MONTHS = {
            "ม.ค.", "ก.พ.", "มี.ค.", "เม.ย.", "พ.ค.", "มิ.ย.",
            "ก.ค.", "ส.ค.", "ก.ย.", "ต.ค.", "พ.ย.", "ธ.ค."
    };
    private static final String[] EN_MONTHS = {
            "jan", "feb", "mar", "apr", "may", "jun",
            "jul", "aug", "sep", "oct", "nov", "dec"
    };

    private TaxInvoiceParser() {}

    public static TaxRecord parse(String rawOcr) {
        return parse(rawOcr, "", "");
    }

    public static TaxRecord parse(String rawOcr, String nlpJson, String imagePath) {
        String cleanText = extractCleanOcrText(rawOcr);
        NlpSignals nlp = parseNlp(nlpJson);

        TaxRecord r = new TaxRecord();
        r.id = String.valueOf(System.currentTimeMillis());
        r.imagePath = imagePath != null ? imagePath : "";
        r.dateText = extractDate(cleanText, nlp.dates);
        r.taxPeriod = deriveTaxPeriod(r.dateText);
        r.taxId = extractTaxId(cleanText);
        r.branchCode = extractBranchCode(cleanText);
        r.invoiceNo = extractInvoiceNo(cleanText);
        r.vendorName = detectVendor(cleanText, nlp);
        classifyDocument(cleanText, r);
        extractFinancials(cleanText, nlp.moneyValues, r);
        r.detailText = formatHumanDetails(cleanText);
        return r;
    }

    public static String extractCleanOcrText(String rawOutput) {
        if (rawOutput == null) return "";
        String trimmed = rawOutput.trim();
        if (trimmed.isEmpty()) return "";

        String extracted = trimmed;
        if (trimmed.startsWith("{")) {
            boolean parsedOk = false;
            try {
                JSONObject obj = new JSONObject(trimmed);
                String t = obj.optString("text", "").trim();
                if (t.isEmpty()) t = obj.optString("markdown", "").trim();
                if (!t.isEmpty()) {
                    extracted = t;
                    parsedOk = true;
                }
            } catch (Exception ignored) {
            }
            if (!parsedOk) {
                Matcher jm = JSON_TEXT_FALLBACK.matcher(trimmed);
                if (jm.find()) extracted = unescapeJsonString(jm.group(1));
            }
        }

        extracted = extracted.replace("\\r\\n", "\n").replace("\\n", "\n").replace("\\t", " ");
        extracted = BBOX_COMMENT_PATTERN.matcher(extracted).replaceAll(" ");
        extracted = extracted.replaceAll("(?m)^\\s*#{1,6}\\s*", "");
        extracted = extracted.replaceAll("(?m)^\\s*[-*_]{3,}\\s*$", "");
        extracted = extracted.replace("**", "").replace("__", "").replace("`", "").replace("|", " ");

        List<String> cleaned = new ArrayList<>();
        for (String line : extracted.split("\\r?\\n")) {
            String s = line.replaceAll("\\s+", " ").trim();
            if (s.isEmpty()) continue;
            s = NOISE_PREFIX_TITLE.matcher(s).replaceFirst("");
            s = CURRENCY_TYPO.matcher(s).replaceAll("$1 บาท");
            s = s.replaceAll("\\s*(?:สแกนตรวจสอบสลิป|ตรวจสอบสลิป|ต้นฉบับ / ORIGINAL)\\s*$", "").trim();
            if (s.isEmpty() || isUiNoiseLine(s)) continue;
            cleaned.add(s);
        }
        return String.join("\n", cleaned);
    }

    public static String sanitizeStoredDetail(String stored) {
        if (stored == null) return "";
        String s = stored.trim();
        if (s.isEmpty()) return "";
        int nlpIdx = s.lastIndexOf("\n\nNLP:");
        if (nlpIdx >= 0) s = s.substring(0, nlpIdx).trim();
        if (s.startsWith("NLP:")) s = "";
        return formatHumanDetails(extractCleanOcrText(s));
    }

    private static String unescapeJsonString(String s) {
        return s.replace("\\\"", "\"")
                .replace("\\/", "/")
                .replace("\\r\\n", "\n")
                .replace("\\n", "\n")
                .replace("\\t", " ")
                .replace("\\\\", "\\");
    }

    private static boolean isUiNoiseLine(String s) {
        String low = s.toLowerCase(Locale.US);
        return low.equals("in+") || low.equals("in") || low.equals("qr")
                || s.equals("สแกน") || s.equals("ตรวจสอบสลิป")
                || s.equals("สแกนตรวจสอบสลิป") || low.equals("scan") || low.equals("verify slip");
    }

    private static final class NlpSignals {
        final List<String> orgs = new ArrayList<>();
        final List<String> persons = new ArrayList<>();
        final List<String> dates = new ArrayList<>();
        final List<Double> moneyValues = new ArrayList<>();
    }

    private static NlpSignals parseNlp(String nlpJson) {
        NlpSignals sig = new NlpSignals();
        if (nlpJson == null || nlpJson.trim().isEmpty()) return sig;
        try {
            JSONObject root = new JSONObject(nlpJson);
            if (!root.optBoolean("ok", false)) return sig;
            JSONArray arr = root.optJSONArray("entities");
            if (arr == null) return sig;
            for (int i = 0; i < arr.length(); i++) {
                JSONObject eo = arr.optJSONObject(i);
                if (eo == null) continue;
                String lbl = eo.optString("label", "").trim().toUpperCase(Locale.US);
                String txt = eo.optString("text", "").trim();
                if (lbl.isEmpty() || txt.isEmpty()) continue;
                if ("ORGANIZATION".equals(lbl)) sig.orgs.add(txt);
                else if ("PERSON".equals(lbl)) sig.persons.add(txt);
                else if ("DATE".equals(lbl)) sig.dates.add(txt);
                else if ("MONEY".equals(lbl)) {
                    double v = parseFirstNumber(txt);
                    if (v > 0 && v < 100_000_000.0) sig.moneyValues.add(v);
                }
            }
        } catch (Exception ignored) {
        }
        return sig;
    }

    private static String extractTaxId(String text) {
        Matcher m = TAX_ID_PATTERN.matcher(text);
        while (m.find()) {
            String digits = m.group(1).replaceAll("[^0-9]", "");
            if (digits.length() == 13) return digits;
        }
        return "";
    }

    private static String extractBranchCode(String text) {
        Matcher m = BRANCH_PATTERN.matcher(text);
        if (m.find()) {
            String d = m.group(1).trim();
            while (d.length() < 5) d = "0" + d;
            return d;
        }
        return "00000";
    }

    private static String extractInvoiceNo(String text) {
        Matcher m = INV_PATTERN.matcher(text);
        while (m.find()) {
            String tok = m.group(1).trim();
            String digitsOnly = tok.replaceAll("[^0-9]", "");
            if (digitsOnly.length() != 13 && tok.length() >= 4) return tok;
        }
        return "";
    }

    private static String detectVendor(String text, NlpSignals nlp) {
        for (String line : text.split("\\r?\\n")) {
            if (line.contains("บริษัท") || line.contains("หจก.") || line.contains("ห้างหุ้นส่วน")
                    || line.contains("มูลนิธิ") || line.contains("โรงพยาบาล") || line.contains("โรงเรียน")) {
                String clean = cleanLabel(line);
                if (clean.length() >= 4 && clean.length() <= 64) return clean;
            }
        }
        String low = text.toLowerCase(Locale.US);
        if (low.contains("makro") || text.contains("แม็คโคร")) return "Makro";
        if (low.contains("7-eleven") || text.contains("ซีพี ออลล์")) return "CP ALL / 7-Eleven";
        if (low.contains("lotus") || text.contains("โลตัส")) return "Lotus's";
        if (low.contains("big c") || text.contains("บิ๊กซี")) return "Big C";
        if (low.contains("ptt") || text.contains("ปตท")) return "PTT Station";
        if (low.contains("aia")) return "AIA";
        if (low.contains("scb") && text.contains("ประกัน")) return "SCB Protect / Life";
        if (low.contains("mea") || text.contains("การไฟฟ้านครหลวง")) return "MEA";
        if (low.contains("pea") || text.contains("การไฟฟ้าส่วนภูมิภาค")) return "PEA";
        if (low.contains("ais")) return "AIS";
        if (low.contains("true")) return "True";
        if (low.contains("kbank") || text.contains("กสิกร")) return "KBank / K+";

        if (!nlp.orgs.isEmpty()) {
            String org = cleanLabel(nlp.orgs.get(0));
            if (org.length() >= 2 && org.length() <= 55) return org;
        }
        if (!nlp.persons.isEmpty()) {
            String person = cleanLabel(nlp.persons.get(0));
            if (person.length() >= 2 && person.length() <= 55) return person;
        }
        for (String line : text.split("\\r?\\n")) {
            String clean = cleanLabel(line);
            if (clean.length() >= 3 && clean.length() <= 48
                    && !clean.matches("^[0-9.,:\\-/\\s]+$")
                    && !clean.contains("ใบกำกับภาษี") && !clean.contains("TAX INVOICE")) {
                return clean;
            }
        }
        return "Document / Tax";
    }

    private static String cleanLabel(String s) {
        return s == null ? "" : s.replaceAll("[|#*`]", "").replaceAll("\\s+", " ").trim();
    }

    private static void classifyDocument(String text, TaxRecord r) {
        String low = text.toLowerCase(Locale.US);
        r.deductionType = "OTHER_DEDUCT";
        r.whtRate = 0.0;
        r.whtForm = "PND53";

        // 1. 50 Tavi (Withholding certificate for Personal Income Tax)
        if (text.contains("50 ทวิ") || text.contains("มาตรา 50 ทวิ")
                || text.contains("หนังสือรับรองการหักภาษี") || low.contains("tavi 50")) {
            r.docType = "TAVI_50";
            r.docReason = "50 ทวิ";
            r.whtForm = "PND91";
            return;
        }

        // 2. Personal Tax Deductions (Donation 2x, Insurance, Home Loan, RMF/ThaiESG, Easy E-Receipt)
        if (text.contains("อนุโมทนา") || low.contains("e-donation") || text.contains("บริจาค")
                || text.contains("มูลนิธิ") || low.contains("donation")) {
            r.docType = "DEDUCTION";
            r.deductionType = "DONATION_2X";
            r.docReason = text.contains("อนุโมทนา") ? "อนุโมทนา/บริจาค 2x" : "Donation 2x";
            return;
        }
        if (text.contains("เบี้ยประกัน") || text.contains("ประกันชีวิต") || text.contains("ประกันสุขภาพ")
                || text.contains("ประกันบำนาญ") || low.contains("life insurance") || low.contains("health insurance")) {
            r.docType = "DEDUCTION";
            r.deductionType = "INSURANCE";
            r.docReason = text.contains("ประกัน") ? "เบี้ยประกัน" : "Insurance";
            return;
        }
        if (text.contains("ดอกเบี้ยเงินกู้") || text.contains("สินเชื่อที่อยู่อาศัย") || text.contains("สินเชื่อบ้าน")
                || low.contains("mortgage interest") || low.contains("housing loan")) {
            r.docType = "DEDUCTION";
            r.deductionType = "HOME_LOAN";
            r.docReason = text.contains("ดอกเบี้ย") ? "ดอกเบี้ยบ้าน" : "Home Loan";
            return;
        }
        if (low.contains("thaiesg") || low.contains("rmf") || low.contains("ssf")
                || text.contains("ประกันสังคม") || text.contains("กองทุนสำรอง") || low.contains("social security")) {
            r.docType = "DEDUCTION";
            r.deductionType = "FUND_SSO";
            r.docReason = low.contains("rmf") ? "RMF/ThaiESG" : "Fund / SSO";
            return;
        }
        if (low.contains("easy e-receipt") || low.contains("e-receipt") || text.contains("ลดหย่อน")) {
            r.docType = "DEDUCTION";
            r.deductionType = "E_RECEIPT";
            r.docReason = "Easy E-Receipt";
            return;
        }

        // 3. SME Withholding Tax (PND.3 / PND.53: 1%, 2%, 3%, 5%)
        if (text.contains("หัก ณ ที่จ่าย") || text.contains("ภ.ง.ด.3") || text.contains("ภ.ง.ด.53")
                || low.contains("withholding") || low.contains("wht") || low.contains("pnd3") || low.contains("pnd53")) {
            r.docType = "WHT";
            r.docReason = text.contains("หัก ณ ที่จ่าย") ? "หัก ณ ที่จ่าย" : "WHT";
            if (text.contains("ภ.ง.ด.3") || low.contains("pnd3") || text.contains("บุคคลธรรมดา")) {
                r.whtForm = "PND3";
            } else {
                r.whtForm = (text.contains("บริษัท") || text.contains("หจก.") || text.contains("ภ.ง.ด.53")) ? "PND53" : "PND3";
            }
            if (low.contains("1%") || text.contains("ขนส่ง")) r.whtRate = 1.0;
            else if (low.contains("2%") || text.contains("โฆษณา")) r.whtRate = 2.0;
            else if (low.contains("5%") || text.contains("ค่าเช่า") || text.contains("รางวัล")) r.whtRate = 5.0;
            else r.whtRate = 3.0;
            return;
        }

        // 4. Output VAT (Sales Tax Invoice)
        if (text.contains("ภาษีขาย") || text.contains("ใบกำกับภาษีขาย")
                || low.contains("output vat") || low.contains("sales invoice")) {
            r.docType = "OUTPUT_VAT";
            r.docReason = text.contains("ภาษีขาย") ? "ภาษีขาย" : "Output VAT";
            return;
        }

        // 5. Non-VAT Expense (ABB tax invoice / Cash bill / Toll / Plain slip without full VAT)
        if (text.contains("อย่างย่อ") || text.contains("บิลเงินสด") || text.contains("ทางด่วน")
                || low.contains("abb") || low.contains("cash bill")) {
            r.docType = "NON_VAT_EXPENSE";
            r.docReason = text.contains("อย่างย่อ") ? "ใบกำกับอย่างย่อ" : "บิลไม่มี VAT";
            return;
        }

        // 6. Full Tax Invoice (Input VAT) vs plain receipt
        boolean hasFullVat = text.contains("ใบกำกับภาษี") || text.contains("ภาษีมูลค่าเพิ่ม")
                || low.contains("tax invoice") || low.contains("vat");
        if (hasFullVat) {
            r.docType = "INPUT_VAT";
            r.docReason = text.contains("ใบกำกับภาษี") ? "ใบกำกับภาษี" : "Tax Invoice";
        } else {
            r.docType = "NON_VAT_EXPENSE";
            r.docReason = "บิลทั่วไปไม่มี VAT";
        }
    }

    private static void extractFinancials(String text, List<Double> nlpMoney, TaxRecord r) {
        double sub = 0.0;
        double vat = 0.0;
        double wht = 0.0;
        double total = 0.0;
        double bestFallback = 0.0;

        for (String line : text.split("\\r?\\n")) {
            String low = line.toLowerCase(Locale.US);
            if (low.contains("ค่าธรรมเนียม") || low.contains("fee")
                    || low.contains("เงินทอน") || low.contains("change")
                    || low.contains("ผู้เสียภาษี") || low.contains("tax id") || low.contains("สาขา")) {
                continue;
            }
            double val = lastAmountOnLine(line);
            if (val <= 0 || val >= 100_000_000.0) continue;

            if (low.contains("หัก ณ ที่จ่าย") || low.contains("ภาษีที่หัก") || low.contains("นำส่งไว้")
                    || low.contains("withholding") || low.contains("wht")) {
                wht = Math.max(wht, val);
            } else if (low.contains("ภาษีมูลค่าเพิ่ม") || low.contains("vat 7") || low.contains("vat7")
                    || (low.contains("vat") && !low.contains("ก่อน vat") && !low.contains("exclude") && !low.contains("รวม vat"))) {
                vat = val;
            } else if (low.contains("ยอดก่อนภาษี") || low.contains("ก่อน vat") || low.contains("ก่อนภาษี")
                    || low.contains("subtotal") || low.contains("มูลค่าสินค้า") || low.contains("จำนวนเงินที่จ่าย")) {
                sub = Math.max(sub, val);
                if (low.contains("จำนวนเงินที่จ่าย")) total = Math.max(total, val);
            } else if (low.contains("ยอดรวมสุทธิ") || low.contains("รวมทั้งสิ้น") || low.contains("ยอดสุทธิ")
                    || low.contains("grand total") || low.contains("net total") || low.contains("total")
                    || low.contains("จำนวนเงิน") || low.contains("ยอดชำระ") || low.contains("เบี้ยประกัน")
                    || low.contains("ดอกเบี้ย") || low.contains("บริจาค")) {
                total = Math.max(total, val);
            } else if (line.contains(".") && val > bestFallback) {
                bestFallback = val;
            }
        }

        if (total == 0.0 && sub > 0.0 && vat > 0.0) total = round2(sub + vat);
        if (total == 0.0 && !nlpMoney.isEmpty()) {
            for (double v : nlpMoney) if (v > total) total = v;
        }
        if (total == 0.0 && bestFallback > 0.0) total = bestFallback;

        boolean vatClaimable = "INPUT_VAT".equals(r.docType) || "OUTPUT_VAT".equals(r.docType);
        if (vatClaimable && total > 0.0 && vat == 0.0) {
            vat = round2(total * 7.0 / 107.0);
        }
        if (!vatClaimable) {
            vat = 0.0;
        }
        if (total > 0.0 && sub == 0.0) {
            sub = round2(Math.max(0.0, total - vat));
        }

        if ("WHT".equals(r.docType)) {
            if (r.whtRate <= 0.0) r.whtRate = 3.0;
            if (wht == 0.0 && total > 0.0) {
                double base = sub > 0 ? sub : total;
                wht = round2(base * r.whtRate / 100.0);
            }
        } else if ("TAVI_50".equals(r.docType) && total > 0 && wht > 0 && r.whtRate == 0.0) {
            r.whtRate = round2((wht / total) * 100.0);
        }

        r.subtotal = round2(sub);
        r.vatAmount = round2(vat);
        r.vatRate = (vatClaimable && (vat > 0.0 || r.vatRate > 0.0)) ? 7.0 : 0.0;
        r.whtAmount = round2(wht);
        r.grandTotal = round2(total);
    }

    private static double lastAmountOnLine(String line) {
        if (line == null || line.isEmpty()) return 0.0;
        String safe = line
                .replaceAll("(?i)(?:ภ\\.ง\\.ด\\.|ภ\\.พ\\.|pnd|pp)\\.?\\s*\\d+", " ")
                .replaceAll("(?:มาตรา\\s*)?50\\s*ทวิ", " ")
                .replaceAll("40\\(\\d+\\)", " ")
                .replaceAll("\\d+(?:\\.\\d+)?\\s*%", " ")
                .replaceAll("(?i)7-eleven", " ");
        double found = 0.0;
        Matcher m = AMOUNT_PATTERN.matcher(safe);
        while (m.find()) {
            double v = parseNumToken(m.group(1));
            if (v > 0) found = v;
        }
        return found;
    }

    private static double parseFirstNumber(String s) {
        if (s == null) return 0.0;
        Matcher m = AMOUNT_PATTERN.matcher(s);
        while (m.find()) {
            double v = parseNumToken(m.group(1));
            if (v > 0) return v;
        }
        return 0.0;
    }

    private static double parseNumToken(String token) {
        if (token == null) return 0.0;
        try {
            return Double.parseDouble(token.replace(",", "").trim());
        } catch (Exception ignored) {
            return 0.0;
        }
    }

    public static double round2(double v) {
        return Math.round(v * 100.0) / 100.0;
    }

    private static String extractDate(String text, List<String> nlpDates) {
        if (nlpDates != null && !nlpDates.isEmpty()) {
            String nd = cleanLabel(nlpDates.get(0));
            if (nd.length() >= 4 && nd.length() <= 24) return nd;
        }
        Matcher d = DATE_PATTERN.matcher(text);
        if (d.find()) return cleanLabel(d.group(1));
        return new SimpleDateFormat("dd/MM/yyyy", Locale.US).format(new Date());
    }

    public static String deriveTaxPeriod(String dateText) {
        String nowPeriod = new SimpleDateFormat("MM/yyyy", Locale.US).format(new Date());
        if (dateText == null || dateText.trim().isEmpty()) return nowPeriod;
        String s = dateText.trim().toLowerCase(Locale.US);

        int month = 0;
        for (int i = 0; i < TH_MONTHS.length; i++) {
            if (dateText.contains(TH_MONTHS[i])) { month = i + 1; break; }
        }
        if (month == 0) {
            for (int i = 0; i < EN_MONTHS.length; i++) {
                if (s.contains(EN_MONTHS[i])) { month = i + 1; break; }
            }
        }
        Matcher numDm = Pattern.compile("(\\d{1,2})[\\s/\\-](\\d{1,2})[\\s/\\-](\\d{2,4})").matcher(dateText);
        if (month == 0 && numDm.find()) {
            try {
                int m = Integer.parseInt(numDm.group(2));
                if (m >= 1 && m <= 12) month = m;
                int y = normalizeYear(Integer.parseInt(numDm.group(3)));
                if (month > 0 && y >= 2000) return String.format(Locale.US, "%02d/%04d", month, y);
            } catch (Exception ignored) {}
        }
        Matcher yMatch = Pattern.compile("(?:^|[\\s/\\-])(\\d{2,4})(?:$|\\s)").matcher(dateText);
        int year = 0;
        while (yMatch.find()) {
            try {
                int cand = Integer.parseInt(yMatch.group(1));
                if (cand >= 20 && cand <= 2699) year = normalizeYear(cand);
            } catch (Exception ignored) {}
        }
        if (month >= 1 && month <= 12 && year >= 2000) {
            return String.format(Locale.US, "%02d/%04d", month, year);
        }
        return nowPeriod;
    }

    private static int normalizeYear(int rawYear) {
        if (rawYear >= 2500) return rawYear - 543; // Buddhist Era 2569 -> 2026
        if (rawYear >= 1900) return rawYear;
        if (rawYear >= 60) return (rawYear + 2500) - 543; // Thai 2-digit BE 69 -> 2026
        return 2000 + rawYear; // 2-digit CE 26 -> 2026
    }

    private static String formatHumanDetails(String cleanOcr) {
        if (cleanOcr == null || cleanOcr.trim().isEmpty()) return "";
        List<String> lines = new ArrayList<>();
        for (String line : cleanOcr.split("\\r?\\n")) {
            String t = line.trim();
            if (!t.isEmpty()) lines.add(t);
        }
        StringBuilder sb = new StringBuilder();
        for (int i = 0; i < lines.size(); i++) {
            String cur = lines.get(i);
            String formatted = cur;
            if (isPairableLabel(cur) && i + 1 < lines.size()) {
                String next = lines.get(i + 1);
                if (!isPairableLabel(next)) {
                    String lbl = cur.endsWith(":") ? cur : cur + ":";
                    formatted = lbl + " " + next;
                    i++;
                }
            }
            if (sb.length() > 0) sb.append('\n');
            sb.append(formatted);
            if (sb.length() >= 780) break;
        }
        String res = sb.toString().trim();
        return res.length() > 800 ? res.substring(0, 800) : res;
    }

    private static boolean isPairableLabel(String s) {
        if (s == null || s.isEmpty()) return false;
        if (s.endsWith(":") && s.length() <= 32) return true;
        String low = s.toLowerCase(Locale.US);
        return s.equals("เลขประจำตัวผู้เสียภาษี") || s.equals("เลขที่") || s.equals("เลขที่ใบกำกับ")
                || s.equals("ยอดก่อนภาษี") || s.equals("ภาษีมูลค่าเพิ่ม 7%") || s.equals("ภาษีมูลค่าเพิ่ม")
                || s.equals("ยอดรวมสุทธิ") || s.equals("รวมทั้งสิ้น") || s.equals("จำนวนเงิน")
                || s.equals("จำนวนเงินที่จ่าย") || s.equals("ภาษีที่หักและนำส่งไว้")
                || low.equals("tax id") || low.equals("invoice no") || low.equals("subtotal") || low.equals("total");
    }
}
