package com.pmdeveloper.qtax;

import org.json.JSONArray;
import org.json.JSONException;
import org.json.JSONObject;

import java.text.NumberFormat;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.UUID;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * Editable 2D spreadsheet grid parsed from QTensor Hybrid OCR + PP-DocLayout-M + SLANet+ output.
 */
public final class TableGrid {

    private static final Pattern HTML_TABLE_PAT = Pattern.compile("(?is)<table\\b[^>]*>(.*?)</table>");
    private static final Pattern HTML_TR_PAT = Pattern.compile("(?is)<tr\\b[^>]*>(.*?)</tr>");
    private static final Pattern HTML_CELL_PAT = Pattern.compile("(?is)<(th|td)\\b([^>]*)>(.*?)</\\1>");
    private static final Pattern COLSPAN_PAT = Pattern.compile("(?is)\\bcolspan\\s*=\\s*[\"']?(\\d+)");
    private static final Pattern TAG_STRIP_PAT = Pattern.compile("(?is)</?[^>]+>");
    private static final Pattern PIPE_SEP_PAT = Pattern.compile("^\\|(?:\\s*:?-{2,}:?\\s*\\|)+\\s*$");
    private static final Pattern COMMENT_PAT = Pattern.compile("(?is)<!--.*?-->");
    private static final Pattern NUMERIC_PAT = Pattern.compile("^-?\\d{1,3}(?:,\\d{3})*(?:\\.\\d+)?$|^-?\\d+(?:\\.\\d+)?$");

    public final String id;
    public String title;
    public boolean firstRowHeader;
    public long updatedAtMs;
    public final List<List<String>> rows;

    public TableGrid(String id, String title, boolean firstRowHeader, long updatedAtMs, List<List<String>> rows) {
        this.id = (id == null || id.trim().isEmpty()) ? UUID.randomUUID().toString() : id;
        this.title = (title == null || title.trim().isEmpty()) ? "QSlip" : title.trim();
        this.firstRowHeader = firstRowHeader;
        this.updatedAtMs = updatedAtMs;
        this.rows = rows != null ? rows : new ArrayList<>();
        normalize();
    }

    public static TableGrid fromAiOutput(String rawText, String fallbackTitle) {
        List<List<String>> parsed = parseRows(rawText);
        if (parsed.isEmpty()) {
            List<String> empty = new ArrayList<>();
            empty.add("");
            parsed.add(empty);
        }
        return new TableGrid(UUID.randomUUID().toString(), fallbackTitle, parsed.size() > 1, System.currentTimeMillis(), parsed);
    }

    private static List<List<String>> parseRows(String raw) {
        List<List<String>> out = new ArrayList<>();
        if (raw == null || raw.trim().isEmpty()) return out;

        String cleaned = COMMENT_PAT.matcher(raw).replaceAll("\n").trim();

        // 1. HTML <table> extraction (SLANet+ / Hybrid fusion output)
        Matcher tm = HTML_TABLE_PAT.matcher(cleaned);
        while (tm.find()) {
            String tBody = tm.group(1);
            Matcher rm = HTML_TR_PAT.matcher(tBody);
            while (rm.find()) {
                String trHtml = rm.group(1);
                Matcher cm = HTML_CELL_PAT.matcher(trHtml);
                List<String> row = new ArrayList<>();
                while (cm.find()) {
                    String attrs = cm.group(2);
                    String body = cleanCellHtml(cm.group(3));
                    row.add(body);
                    int span = 1;
                    if (attrs != null) {
                        Matcher sm = COLSPAN_PAT.matcher(attrs);
                        if (sm.find()) {
                            try {
                                span = Math.max(1, Math.min(12, Integer.parseInt(sm.group(1))));
                            } catch (NumberFormatException ignored) {}
                        }
                    }
                    for (int s = 1; s < span; s++) row.add("");
                }
                if (!row.isEmpty()) out.add(row);
            }
        }
        if (!out.isEmpty()) return out;

        // 2. Markdown pipe table extraction
        String[] lines = cleaned.replace("\r\n", "\n").split("\n");
        for (String line : lines) {
            String t = line.trim();
            if (t.isEmpty()) continue;
            if (t.startsWith("|") && t.endsWith("|")) {
                if (PIPE_SEP_PAT.matcher(t).matches()) continue;
                String inner = t.substring(1, t.length() - 1);
                String[] parts = inner.split("\\|", -1);
                List<String> row = new ArrayList<>();
                for (String p : parts) row.add(p.trim());
                if (!row.isEmpty()) out.add(row);
            }
        }
        if (!out.isEmpty()) return out;

        // 3. Tab-delimited or multi-space columnar fallback
        for (String line : lines) {
            String t = line.trim();
            if (t.isEmpty()) continue;
            String[] parts = t.contains("\t") ? t.split("\t", -1) : t.split("\\s{2,}");
            List<String> row = new ArrayList<>();
            for (String p : parts) row.add(p.trim());
            if (!row.isEmpty()) out.add(row);
        }
        return out;
    }

    private static String cleanCellHtml(String html) {
        if (html == null) return "";
        String s = html.replaceAll("(?is)<br\\s*/?>", " ");
        s = TAG_STRIP_PAT.matcher(s).replaceAll("");
        s = s.replace("&nbsp;", " ")
                .replace("&amp;", "&")
                .replace("&lt;", "<")
                .replace("&gt;", ">")
                .replace("&quot;", "\"")
                .replace("&#39;", "'");
        return s.replaceAll("\\s+", " ").trim();
    }

    public void normalize() {
        if (rows.isEmpty()) {
            List<String> r = new ArrayList<>();
            r.add("");
            rows.add(r);
        }
        int maxCols = 1;
        for (List<String> r : rows) {
            if (r.size() > maxCols) maxCols = r.size();
        }
        for (List<String> r : rows) {
            for (int i = 0; i < r.size(); i++) {
                if (r.get(i) == null) r.set(i, "");
            }
            while (r.size() < maxCols) {
                r.add("");
            }
        }
    }

    public int getRowCount() {
        return rows.size();
    }

    public int getColCount() {
        return rows.isEmpty() ? 0 : rows.get(0).size();
    }

    public String getCell(int r, int c) {
        if (r < 0 || r >= rows.size()) return "";
        List<String> row = rows.get(r);
        if (c < 0 || c >= row.size()) return "";
        String v = row.get(c);
        return v != null ? v : "";
    }

    public void setCell(int r, int c, String value) {
        if (r < 0 || r >= rows.size()) return;
        List<String> row = rows.get(r);
        if (c < 0 || c >= row.size()) return;
        row.set(c, value != null ? value.trim() : "");
        updatedAtMs = System.currentTimeMillis();
    }

    public void addRow() {
        int cols = Math.max(1, getColCount());
        List<String> nr = new ArrayList<>(cols);
        for (int i = 0; i < cols; i++) nr.add("");
        rows.add(nr);
        updatedAtMs = System.currentTimeMillis();
    }

    public void deleteRow(int r) {
        if (rows.size() <= 1 || r < 0 || r >= rows.size()) return;
        rows.remove(r);
        updatedAtMs = System.currentTimeMillis();
    }

    public void addColumn() {
        for (List<String> r : rows) {
            r.add("");
        }
        updatedAtMs = System.currentTimeMillis();
    }

    public void deleteColumn(int c) {
        int cols = getColCount();
        if (cols <= 1 || c < 0 || c >= cols) return;
        for (List<String> r : rows) {
            r.remove(c);
        }
        updatedAtMs = System.currentTimeMillis();
    }

    public int removeEmptyRows() {
        int removed = 0;
        for (int i = rows.size() - 1; i >= 0 && rows.size() > 1; i--) {
            boolean allBlank = true;
            for (String cell : rows.get(i)) {
                if (cell != null && !cell.trim().isEmpty()) {
                    allBlank = false;
                    break;
                }
            }
            if (allBlank) {
                rows.remove(i);
                removed++;
            }
        }
        if (removed > 0) updatedAtMs = System.currentTimeMillis();
        return removed;
    }

    public void toggleHeader() {
        firstRowHeader = !firstRowHeader;
        updatedAtMs = System.currentTimeMillis();
    }

    /** Returns formatted numeric total of the best numeric column (if >= 2 numbers), or empty string. */
    public String computeBestNumericSummary() {
        int cols = getColCount();
        int startRow = (firstRowHeader && rows.size() > 1) ? 1 : 0;
        int bestCol = -1;
        int bestCount = 0;
        double bestSum = 0.0;

        for (int c = 0; c < cols; c++) {
            int count = 0;
            double sum = 0.0;
            for (int r = startRow; r < rows.size(); r++) {
                Double parsed = tryParseAmount(getCell(r, c));
                if (parsed != null) {
                    count++;
                    sum += parsed;
                }
            }
            if (count >= 2 && count >= bestCount) {
                bestCount = count;
                bestCol = c;
                bestSum = sum;
            }
        }
        if (bestCol < 0) return "";
        String colName = (firstRowHeader && rows.size() > 1 && !getCell(0, bestCol).isEmpty())
                ? getCell(0, bestCol)
                : ("QSlip" + (bestCol + 1));
        NumberFormat nf = NumberFormat.getNumberInstance(Locale.US);
        nf.setMaximumFractionDigits(2);
        return "QSlip" + colName + ": " + nf.format(bestSum);
    }

    public static Double tryParseAmount(String raw) {
        if (raw == null) return null;
        String s = raw.trim().replace("เธฟ", "").replace("$", "").replace("เธเธฒเธ—", "").trim();
        if (s.isEmpty() || !NUMERIC_PAT.matcher(s).matches()) return null;
        try {
            return Double.parseDouble(s.replace(",", ""));
        } catch (NumberFormatException e) {
            return null;
        }
    }

    public String toCsvUtf8Bom() {
        StringBuilder sb = new StringBuilder("\uFEFF");
        for (int r = 0; r < rows.size(); r++) {
            List<String> row = rows.get(r);
            for (int c = 0; c < row.size(); c++) {
                if (c > 0) sb.append(',');
                String val = row.get(c) != null ? row.get(c) : "";
                if (val.contains(",") || val.contains("\"") || val.contains("\n") || val.contains("\r")) {
                    sb.append('"').append(val.replace("\"", "\"\"")).append('"');
                } else {
                    sb.append(val);
                }
            }
            sb.append("\r\n");
        }
        return sb.toString();
    }

    public String toTsv() {
        StringBuilder sb = new StringBuilder();
        for (int r = 0; r < rows.size(); r++) {
            List<String> row = rows.get(r);
            for (int c = 0; c < row.size(); c++) {
                if (c > 0) sb.append('\t');
                String val = row.get(c) != null ? row.get(c) : "";
                sb.append(val.replace("\t", " ").replace("\n", " "));
            }
            if (r + 1 < rows.size()) sb.append('\n');
        }
        return sb.toString();
    }

    public JSONObject toJson() throws JSONException {
        JSONObject obj = new JSONObject();
        obj.put("id", id);
        obj.put("title", title);
        obj.put("firstRowHeader", firstRowHeader);
        obj.put("updatedAtMs", updatedAtMs);
        JSONArray rArr = new JSONArray();
        for (List<String> r : rows) {
            JSONArray cArr = new JSONArray();
            for (String cell : r) cArr.put(cell != null ? cell : "");
            rArr.put(cArr);
        }
        obj.put("rows", rArr);
        return obj;
    }

    public static TableGrid fromJson(JSONObject obj) {
        if (obj == null) return null;
        String id = obj.optString("id", UUID.randomUUID().toString());
        String title = obj.optString("title", "QSlip");
        boolean header = obj.optBoolean("firstRowHeader", true);
        long ts = obj.optLong("updatedAtMs", System.currentTimeMillis());
        List<List<String>> rows = new ArrayList<>();
        JSONArray rArr = obj.optJSONArray("rows");
        if (rArr != null) {
            for (int i = 0; i < rArr.length(); i++) {
                JSONArray cArr = rArr.optJSONArray(i);
                if (cArr == null) continue;
                List<String> row = new ArrayList<>();
                for (int j = 0; j < cArr.length(); j++) {
                    row.add(cArr.optString(j, ""));
                }
                rows.add(row);
            }
        }
        return new TableGrid(id, title, header, ts, rows);
    }
}

