package hackathon.web;

import com.google.gson.*;
import hackathon.FinanceManager;
import java.io.IOException;
import java.time.*;
import java.util.Locale;

/** Website-shaped JSON adapter around the team's Java finance domain. */
public final class FinanceService {
    public static final ZoneId ZONE = ZoneId.of("Asia/Kuala_Lumpur");
    private final WebStore store;
    private static final String[] INCOME_CATEGORIES =
            {"allowance", "scholarship", "part-time", "internship", "freelance", "other"};
    private static final String[] COLORS =
            {"#10b981", "#3b82f6", "#8b5cf6", "#f59e0b", "#ec4899", "#06b6d4", "#ef4444", "#64748b", "#14b8a6"};

    public FinanceService(WebStore store) {
        this.store = store;
        store.manager(""); // Fail at startup on invalid data; never replace it with demo values.
    }

    public JsonObject meta() {
        JsonObject labels = new JsonObject();
        JsonObject colors = new JsonObject();
        JsonArray expenses = store.rows("categories").deepCopy();
        for (int i = 0; i < expenses.size(); i++) {
            String key = expenses.get(i).getAsString();
            labels.addProperty(key, Character.toUpperCase(key.charAt(0)) + key.substring(1));
            colors.addProperty(key, COLORS[i % COLORS.length]);
        }
        labels.addProperty("food", "Food & Beverages");
        for (String cat : INCOME_CATEGORIES) labels.addProperty(cat, cat);
        return Json.object("currency", "MYR", "unit", "sen", "dateFormat", "YYYY-MM-DD",
                "incomeCategories", INCOME_CATEGORIES, "expenseCategories", expenses, "labels", labels, "colors", colors);
    }

    public JsonArray categories() {
        JsonArray result = new JsonArray();
        JsonArray categories = store.rows("categories");
        for (int i = 0; i < categories.size(); i++)
            result.add(Json.object("id", i + 1, "name", categories.get(i).getAsString()));
        return result;
    }

    public JsonObject addCategory(JsonObject body) {
        String name = Json.required(body, "name").toLowerCase(Locale.ROOT);
        if (!name.matches("[a-z][a-z0-9 -]{0,39}")) throw Json.bad("Use a short category name with letters, digits, spaces or hyphens.");
        FinanceManager fm = store.manager("");
        if (fm.isValidCategory(name)) throw new ApiException(409, "CATEGORY_EXISTS", "Category already exists.");
        if (!fm.addCategory(name)) throw Json.bad("The category limit (50) has been reached.");
        store.rows("categories").add(name);
        return Json.object("id", store.rows("categories").size(), "name", name);
    }

    public JsonArray list(String kind, String owner, JsonObject filters) {
        String month = Json.text(filters, "month", "");
        if (!month.isEmpty()) month(month);
        String category = Json.text(filters, "category", "");
        String search = Json.text(filters, "search", "").toLowerCase(Locale.ROOT);
        String type = Json.text(filters, "type", "");
        if (!type.isEmpty() && !type.equals("essential") && !type.equals("discretionary"))
            throw Json.bad("Unknown expense type.");
        JsonArray mine = store.owned(kind, owner);
        JsonArray result = new JsonArray();
        for (int i = 0; i < mine.size(); i++) {
            JsonObject r = mine.get(i).getAsJsonObject();
            if (!month.isEmpty() && !r.get("date").getAsString().startsWith(month)) continue;
            if (!category.isEmpty() && !r.get("category").getAsString().equals(category)) continue;
            if (!type.isEmpty() && r.get("essential").getAsBoolean() != type.equals("essential")) continue;
            String title = r.get(kind.equals("income") ? "source" : "description").getAsString();
            if (!search.isEmpty() && !(title + " " + r.get("notes").getAsString()).toLowerCase(Locale.ROOT).contains(search)) continue;
            result.add(publicRow(r));
        }
        // Insertion sort: preserves the course's plain-loop approach, newest date first.
        for (int i = 1; i < result.size(); i++) {
            for (int j = i; j > 0; j--) {
                String a = result.get(j).getAsJsonObject().get("date").getAsString();
                String b = result.get(j - 1).getAsJsonObject().get("date").getAsString();
                if (a.compareTo(b) <= 0) break;
                JsonElement old = result.get(j - 1);
                result.set(j - 1, result.get(j));
                result.set(j, old);
            }
        }
        return result;
    }

    public JsonObject write(String kind, String owner, int id, JsonObject body) {
        JsonArray rows = store.rows(kind);
        int index = id > 0 ? find(kind, owner, id) : -1;
        if (index < 0 && rows.size() >= (kind.equals("income") || kind.equals("expenses") ? 100 : 50))
            throw Json.bad("The coursework record capacity has been reached.");
        JsonObject row = index >= 0 ? rows.get(index).getAsJsonObject().deepCopy()
                : Json.object("id", store.nextId(), "owner", owner);
        if (kind.equals("income") || kind.equals("expenses")) {
            String title = kind.equals("income") ? "source" : "description";
            row.addProperty(title, Json.required(body, title));
            row.addProperty("amount", Json.positive(body, "amount"));
            row.addProperty("date", date(Json.required(body, "date")));
            row.addProperty("notes", Json.text(body, "notes", ""));
            String category = Json.required(body, "category").toLowerCase(Locale.ROOT);
            checkCategory(category, kind.equals("income"));
            row.addProperty("category", category);
            String flag = kind.equals("income") ? "recurring" : "essential";
            row.addProperty(flag, Json.bool(body, flag, false));
        } else if (kind.equals("budgets")) {
            String category = Json.required(body, "category").toLowerCase(Locale.ROOT);
            checkCategory(category, false);
            row.addProperty("category", category);
            row.addProperty("limit", Json.positive(body, "limit"));
            for (int i = 0; i < rows.size(); i++) {
                JsonObject other = rows.get(i).getAsJsonObject();
                if (other.get("owner").getAsString().equals(owner) && other.get("category").getAsString().equals(category)) {
                    if (id > 0 && other.get("id").getAsInt() != id)
                        throw new ApiException(409, "BUDGET_EXISTS", "A budget already exists for this category.");
                    row.add("id", other.get("id"));
                    index = i;
                    break;
                }
            }
        } else if (kind.equals("savings")) {
            row.addProperty("name", Json.required(body, "name"));
            long target = Json.positive(body, "target");
            long saved = Json.number(body, "saved", 0);
            if (saved > target) throw Json.bad("Saved amount cannot exceed the target.");
            row.addProperty("target", target);
            row.addProperty("saved", saved);
            row.addProperty("targetDate", date(Json.required(body, "targetDate")));
            if (index < 0) row.addProperty("createdAt", LocalDate.now(ZONE).toString());
        }
        if (index >= 0) rows.set(index, row); else rows.add(row);
        store.manager(owner); // Enforce the existing domain's amount/category/capacity rules.
        return kind.equals("savings") ? goal(row) : publicRow(row);
    }

    public void delete(String kind, String owner, int id) {
        store.rows(kind).remove(find(kind, owner, id));
    }

    public int find(String kind, String owner, int id) {
        JsonArray all = store.rows(kind);
        for (int i = 0; i < all.size(); i++) {
            JsonObject row = all.get(i).getAsJsonObject();
            if (row.get("id").getAsInt() == id && row.get("owner").getAsString().equals(owner)) return i;
        }
        throw new ApiException(404, "RECORD_NOT_FOUND", "Record not found.");
    }

    public void monthlyLimit(String owner, JsonObject body) {
        store.settings(owner).addProperty("monthlyLimit", Json.positive(body, "limit"));
    }

    public JsonObject budgets(String owner) {
        JsonArray expense = monthRows("expenses", owner, currentMonth());
        JsonArray source = store.owned("budgets", owner);
        JsonArray categories = new JsonArray();
        for (int i = 0; i < source.size(); i++) {
            JsonObject b = publicRow(source.get(i).getAsJsonObject());
            long spent = 0;
            for (int j = 0; j < expense.size(); j++) {
                JsonObject e = expense.get(j).getAsJsonObject();
                if (e.get("category").getAsString().equals(b.get("category").getAsString()))
                    spent += e.get("amount").getAsLong();
            }
            JsonObject computed = budgetNumbers(b.get("limit").getAsLong(), spent);
            for (String key : computed.keySet()) b.add(key, computed.get(key));
            categories.add(b);
        }
        long limit = store.settings(owner).get("monthlyLimit").getAsLong();
        return Json.object("monthly", budgetNumbers(limit, sum(expense, "amount")), "categories", categories);
    }

    public JsonArray savings(String owner) {
        JsonArray result = new JsonArray();
        JsonArray source = store.owned("savings", owner);
        for (int i = 0; i < source.size(); i++) result.add(goal(source.get(i).getAsJsonObject()));
        return result;
    }

    public JsonObject dashboard(String owner) {
        FinanceManager fm = store.manager(owner);
        String month = currentMonth();
        JsonArray exp = monthRows("expenses", owner, month);
        JsonObject report = reports(owner, month);
        JsonObject totals = Json.object("income", WebStore.sen(fm.getTotalIncome()),
                "expenses", WebStore.sen(fm.getTotalExpenses()), "balance", WebStore.sen(fm.getBalance()),
                "savings", WebStore.sen(fm.getTotalSaved()), "monthIncome", sum(monthRows("income", owner, month), "amount"),
                "monthExpenses", sum(exp, "amount"));
        JsonArray breakdown = report.getAsJsonArray("breakdown");
        long discretionary = 0;
        for (int i = 0; i < exp.size(); i++) {
            JsonObject r = exp.get(i).getAsJsonObject();
            if (!r.get("essential").getAsBoolean()) discretionary += r.get("amount").getAsLong();
        }
        long total = sum(exp, "amount");
        int discretionaryPercent = percent(discretionary, total);
        JsonObject sdg = Json.object("discretionaryPercent", discretionaryPercent, "discretionaryTotal", discretionary,
                "essentialTotal", total - discretionary, "tips", new String[]{
                    total == 0 ? "Add expenses to see your essential and discretionary spending."
                            : "Review your discretionary purchases and choose a realistic amount to reduce.",
                    "Wait 24 hours before a non-essential purchase; reuse or repair when practical."});
        return Json.object("totals", totals, "trend", report.get("trend"), "breakdown", breakdown,
                "essentialVsDiscretionary", report.get("essentialVsDiscretionary"),
                "topCategory", breakdown.size() == 0 ? null : breakdown.get(0),
                "budgets", budgets(owner), "goals", savings(owner), "recentTransactions", recent(owner),
                "alerts", alerts(owner), "sdg", sdg, "demo", false,
                "aiInsight", "Your figures are calculated by Java from saved records. Open AI Advisor for personalised educational tips.");
    }

    public JsonObject reports(String owner, String selectedMonth) {
        YearMonth selected = month(selectedMonth.isEmpty() ? currentMonth() : selectedMonth);
        String m = selected.toString();
        JsonArray expenses = monthRows("expenses", owner, m);
        long expense = sum(expenses, "amount");
        long income = sum(monthRows("income", owner, m), "amount");
        long essential = 0;
        JsonObject largest = null;
        for (int i = 0; i < expenses.size(); i++) {
            JsonObject r = expenses.get(i).getAsJsonObject();
            if (r.get("essential").getAsBoolean()) essential += r.get("amount").getAsLong();
            if (largest == null || r.get("amount").getAsLong() > largest.get("amount").getAsLong()) largest = publicRow(r);
        }
        JsonArray breakdown = new JsonArray();
        JsonArray cats = store.rows("categories");
        for (int i = 0; i < cats.size(); i++) {
            String cat = cats.get(i).getAsString();
            long amount = 0;
            for (int j = 0; j < expenses.size(); j++) {
                JsonObject r = expenses.get(j).getAsJsonObject();
                if (r.get("category").getAsString().equals(cat)) amount += r.get("amount").getAsLong();
            }
            if (amount > 0) breakdown.add(Json.object("category", cat, "amount", amount, "percent", percent(amount, expense)));
        }
        for (int i = 0; i < breakdown.size(); i++) {
            for (int j = i + 1; j < breakdown.size(); j++) {
                if (breakdown.get(j).getAsJsonObject().get("amount").getAsLong()
                        > breakdown.get(i).getAsJsonObject().get("amount").getAsLong()) {
                    JsonElement old = breakdown.get(i);
                    breakdown.set(i, breakdown.get(j));
                    breakdown.set(j, old);
                }
            }
        }
        JsonArray trend = new JsonArray();
        for (int offset = -5; offset <= 0; offset++) {
            String ym = selected.plusMonths(offset).toString();
            trend.add(Json.object("month", ym, "income", sum(monthRows("income", owner, ym), "amount"),
                    "expenses", sum(monthRows("expenses", owner, ym), "amount")));
        }
        String prev = selected.minusMonths(1).toString();
        long prevExpense = sum(monthRows("expenses", owner, prev), "amount");
        long prevIncome = sum(monthRows("income", owner, prev), "amount");
        return Json.object("month", m, "totals", Json.object("income", income, "expenses", expense,
                    "balance", income - expense, "savings", sum(store.owned("savings", owner), "saved")),
                "breakdown", breakdown, "essentialVsDiscretionary", Json.object("essential", essential, "discretionary", expense - essential),
                "largestExpense", largest, "averageExpense", expenses.size() == 0 ? 0 : Math.round((double) expense / expenses.size()),
                "expenseCount", expenses.size(), "comparison", Json.object(
                    "expensesChangePercent", change(expense, prevExpense), "incomeChangePercent", change(income, prevIncome)),
                "trend", trend, "demo", false);
    }

    public JsonArray alerts(String owner) {
        JsonArray alerts = new JsonArray();
        JsonObject allBudgets = budgets(owner);
        JsonObject monthly = allBudgets.getAsJsonObject("monthly");
        if (monthly.get("limit").getAsLong() > 0 && !monthly.get("status").getAsString().equals("within"))
            addBudgetAlert(alerts, monthly, "Monthly spending", 1);
        JsonArray categories = allBudgets.getAsJsonArray("categories");
        for (int i = 0; i < categories.size(); i++) {
            JsonObject b = categories.get(i).getAsJsonObject();
            if (!b.get("status").getAsString().equals("within"))
                addBudgetAlert(alerts, b, b.get("category").getAsString(), 1000 + b.get("id").getAsInt());
        }
        JsonArray goals = savings(owner);
        for (int i = 0; i < goals.size(); i++) {
            JsonObject g = goals.get(i).getAsJsonObject();
            if (g.get("completed").getAsBoolean())
                alerts.add(Json.object("id", 2000 + g.get("id").getAsInt(), "severity", "success", "type", "goal_completed",
                        "title", "Savings goal completed", "message", g.get("name").getAsString() + " is fully funded.",
                        "date", LocalDate.now(ZONE).toString(), "read", false));
        }
        String signature = signature(alerts);
        boolean read = signature.equals(store.settings(owner).get("alertReadSignature").getAsString());
        for (int i = 0; i < alerts.size(); i++) alerts.get(i).getAsJsonObject().addProperty("read", read);
        return alerts;
    }

    public void readAlerts(String owner) {
        store.settings(owner).addProperty("alertReadSignature", signature(alerts(owner)));
    }

    /** Only aggregate amounts/categories/goals; never passwords, tokens or transaction descriptions. */
    public JsonObject adviceContext(String owner) {
        JsonObject report = reports(owner, currentMonth());
        JsonArray goals = savings(owner);
        JsonArray safeGoals = new JsonArray();
        for (int i = 0; i < goals.size(); i++) {
            JsonObject g = goals.get(i).getAsJsonObject();
            safeGoals.add(Json.object("target", g.get("target"), "saved", g.get("saved"),
                    "remaining", g.get("remaining"), "targetDate", g.get("targetDate")));
        }
        return Json.object("currency", "MYR", "unit", "sen", "month", currentMonth(),
                "totals", report.get("totals"), "breakdown", report.get("breakdown"),
                "essentialVsDiscretionary", report.get("essentialVsDiscretionary"),
                "budgets", budgets(owner), "goals", safeGoals);
    }

    public JsonObject publicRow(JsonObject row) {
        JsonObject out = row.deepCopy();
        out.remove("owner");
        return out;
    }

    private JsonObject goal(JsonObject row) {
        JsonObject out = publicRow(row);
        long target = row.get("target").getAsLong(), saved = row.get("saved").getAsLong();
        out.addProperty("remaining", Math.max(0, target - saved));
        out.addProperty("progressPercent", Math.min(100, percent(saved, target)));
        out.addProperty("completed", saved >= target);
        return out;
    }

    private JsonArray monthRows(String kind, String owner, String month) {
        JsonArray mine = store.owned(kind, owner);
        JsonArray result = new JsonArray();
        for (int i = 0; i < mine.size(); i++)
            if (mine.get(i).getAsJsonObject().get("date").getAsString().startsWith(month)) result.add(mine.get(i));
        return result;
    }

    private JsonObject budgetNumbers(long limit, long spent) {
        String status = limit == 0 ? "within" : spent > limit ? "exceeded" : spent == limit ? "reached"
                : spent * 100 >= limit * 75 ? "approaching" : "within";
        return Json.object("limit", limit, "spent", spent, "remaining", limit - spent,
                "utilisationPercent", percent(spent, limit), "status", status);
    }

    private void addBudgetAlert(JsonArray alerts, JsonObject b, String label, int id) {
        boolean exceeded = b.get("status").getAsString().equals("exceeded");
        alerts.add(Json.object("id", id, "severity", exceeded ? "exceeded" : "warning",
                "type", exceeded ? "budget_exceeded" : "budget_approaching",
                "title", label + (exceeded ? ": budget exceeded" : ": budget reminder"),
                "message", "Spent RM " + String.format(Locale.ROOT, "%.2f", b.get("spent").getAsLong() / 100.0)
                    + " of RM " + String.format(Locale.ROOT, "%.2f", b.get("limit").getAsLong() / 100.0)
                    + " (" + b.get("utilisationPercent").getAsInt() + "%).",
                "date", LocalDate.now(ZONE).toString(), "read", false));
    }

    private String signature(JsonArray alerts) {
        StringBuilder result = new StringBuilder(currentMonth());
        for (int i = 0; i < alerts.size(); i++) {
            JsonObject a = alerts.get(i).getAsJsonObject();
            result.append('|').append(a.get("id")).append(':').append(a.get("message"));
        }
        return result.toString();
    }

    private JsonArray recent(String owner) {
        JsonArray combined = new JsonArray();
        String[] kinds = {"income", "expenses"};
        for (String kind : kinds) {
            JsonArray rows = store.owned(kind, owner);
            for (int i = 0; i < rows.size(); i++) {
                JsonObject r = rows.get(i).getAsJsonObject();
                JsonObject tx = Json.object("id", r.get("id"), "kind", kind.equals("income") ? "income" : "expense",
                        "name", r.get(kind.equals("income") ? "source" : "description"), "amount", r.get("amount"),
                        "date", r.get("date"), "category", r.get("category"));
                if (kind.equals("expenses")) tx.add("essential", r.get("essential"));
                combined.add(tx);
            }
        }
        for (int i = 0; i < combined.size(); i++) {
            for (int j = i + 1; j < combined.size(); j++) {
                if (combined.get(j).getAsJsonObject().get("date").getAsString()
                        .compareTo(combined.get(i).getAsJsonObject().get("date").getAsString()) > 0) {
                    JsonElement old = combined.get(i);
                    combined.set(i, combined.get(j));
                    combined.set(j, old);
                }
            }
        }
        JsonArray result = new JsonArray();
        for (int i = 0; i < Math.min(8, combined.size()); i++) result.add(combined.get(i));
        return result;
    }

    private void checkCategory(String category, boolean income) {
        if (income) {
            for (String allowed : INCOME_CATEGORIES) if (category.equals(allowed)) return;
        } else if (store.manager("").isValidCategory(category)) return;
        throw Json.bad("Category does not exist.");
    }

    public static String date(String s) {
        try {
            if (!s.matches("\\d{4}-\\d{2}-\\d{2}")) throw new IllegalArgumentException();
            LocalDate date = LocalDate.parse(s);
            if (date.getYear() < 1900 || date.getYear() > 2200) throw new IllegalArgumentException();
            return date.toString();
        } catch (RuntimeException e) { throw Json.bad("Use a valid date in YYYY-MM-DD format."); }
    }

    public static YearMonth month(String s) {
        try {
            if (!s.matches("\\d{4}-\\d{2}")) throw new IllegalArgumentException();
            YearMonth m = YearMonth.parse(s);
            if (m.getYear() < 1900 || m.getYear() > 2200) throw new IllegalArgumentException();
            return m;
        } catch (RuntimeException e) { throw Json.bad("Use a valid month in YYYY-MM format."); }
    }

    private static String currentMonth() { return YearMonth.now(ZONE).toString(); }
    private static int percent(long value, long base) { return base > 0 ? (int) Math.round(value * 100.0 / base) : 0; }
    private static int change(long current, long previous) { return previous > 0 ? (int) Math.round((current - previous) * 100.0 / previous) : 0; }
    private static long sum(JsonArray rows, String field) {
        long total = 0;
        for (int i = 0; i < rows.size(); i++) total += rows.get(i).getAsJsonObject().get(field).getAsLong();
        return total;
    }
}
