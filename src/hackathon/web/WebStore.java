package hackathon.web;

import com.google.gson.*;
import hackathon.*;
import java.io.IOException;
import java.nio.ByteBuffer;
import java.nio.channels.FileChannel;
import java.nio.charset.StandardCharsets;
import java.nio.file.*;
import java.time.LocalDate;
import java.time.format.DateTimeFormatter;

/**
 * Web persistence: web-state.txt is a UTF-8 JSON text document, schemaVersion 1.
 * Collections: income[], expenses[], budgets[], savings[], categories[].
 * Each financial row has a stable integer id and server-assigned owner.
 * settings[owner] holds monthlyLimit and alertReadSignature (not computed money).
 * nextId is monotonic. Writes replace ONE document atomically.
 *
 * First run imports the team's owner-first legacy files with FileManager;
 * later runs read only this snapshot. Legacy fixtures are never overwritten.
 * This adapter stores the extra website fields without changing the team's
 * console file formats. Do not run console and web as two writers to one store.
 */
public final class WebStore {
    private final Path path = Path.of("web-state.txt");
    private JsonObject state;

    public WebStore() throws IOException {
        if (Files.exists(path)) {
            try {
                state = JsonParser.parseString(Files.readString(path)).getAsJsonObject();
                if (state.get("schemaVersion").getAsInt() != 1)
                    throw new IllegalStateException("Unsupported snapshot version");
                String[] names = {"income", "expenses", "budgets", "savings", "categories"};
                for (String name : names) state.getAsJsonArray(name).size();
                state.getAsJsonObject("settings").size();
                state.get("nextId").getAsLong();
            } catch (RuntimeException e) {
                throw new IOException("web-state.txt is invalid. Refusing to overwrite saved records.", e);
            }
        } else {
            state = Json.object("schemaVersion", 1, "nextId", 1, "income", new JsonArray(),
                    "expenses", new JsonArray(), "budgets", new JsonArray(),
                    "savings", new JsonArray(), "categories", new JsonArray(), "settings", new JsonObject());
            importLegacy();
            save();
        }
    }

    public JsonObject state() { return state; }
    public JsonArray rows(String kind) { return state.getAsJsonArray(kind); }
    public JsonObject copy() { return state.deepCopy(); }
    public void restore(JsonObject before) { state = before; }

    public int nextId() {
        int id = state.get("nextId").getAsInt();
        state.addProperty("nextId", id + 1);
        return id;
    }

    public JsonArray owned(String kind, String owner) {
        JsonArray result = new JsonArray();
        JsonArray all = rows(kind);
        for (int i = 0; i < all.size(); i++) {
            JsonObject r = all.get(i).getAsJsonObject();
            if (owner.equals(r.get("owner").getAsString())) result.add(r);
        }
        return result;
    }

    public JsonObject settings(String owner) {
        JsonObject settings = state.getAsJsonObject("settings");
        if (!settings.has(owner)) settings.add(owner, Json.object("monthlyLimit", 0, "alertReadSignature", ""));
        return settings.getAsJsonObject(owner);
    }

    public void save() throws IOException {
        byte[] data = Json.GSON.toJson(state).getBytes(StandardCharsets.UTF_8);
        Path temp = path.resolveSibling("web-state.txt.tmp");
        try (FileChannel out = FileChannel.open(temp, StandardOpenOption.CREATE,
                StandardOpenOption.TRUNCATE_EXISTING, StandardOpenOption.WRITE)) {
            ByteBuffer buffer = ByteBuffer.wrap(data);
            while (buffer.hasRemaining()) out.write(buffer);
            out.force(true);
        }
        try {
            Files.move(temp, path, StandardCopyOption.REPLACE_EXISTING, StandardCopyOption.ATOMIC_MOVE);
        } catch (AtomicMoveNotSupportedException e) {
            Files.move(temp, path, StandardCopyOption.REPLACE_EXISTING);
        }
    }

    /** Rebuild the team's array-backed domain objects from the canonical API rows. */
    public FinanceManager manager(String owner) {
        FinanceManager fm = new FinanceManager();
        JsonArray cats = rows("categories");
        for (int i = 0; i < cats.size(); i++) fm.addCategory(cats.get(i).getAsString());
        JsonArray income = rows("income");
        for (int i = 0; i < income.size(); i++) {
            JsonObject r = income.get(i).getAsJsonObject();
            fm.setCurrentOwner(r.get("owner").getAsString());
            if (!fm.addIncome(new Income(fm.getCurrentOwner(), r.get("date").getAsString(),
                    r.get("source").getAsString(), r.get("amount").getAsLong() / 100.0,
                    r.get("category").getAsString()))) throw new IllegalStateException("Invalid stored income");
        }
        JsonArray expenses = rows("expenses");
        for (int i = 0; i < expenses.size(); i++) {
            JsonObject r = expenses.get(i).getAsJsonObject();
            fm.setCurrentOwner(r.get("owner").getAsString());
            if (!fm.addExpense(new Expense(fm.getCurrentOwner(), r.get("date").getAsString(),
                    r.get("description").getAsString(), r.get("amount").getAsLong() / 100.0,
                    r.get("category").getAsString()))) throw new IllegalStateException("Invalid stored expense");
        }
        JsonArray budgets = rows("budgets");
        for (int i = 0; i < budgets.size(); i++) {
            JsonObject r = budgets.get(i).getAsJsonObject();
            fm.setCurrentOwner(r.get("owner").getAsString());
            if (!fm.setBudget(r.get("category").getAsString(), r.get("limit").getAsLong() / 100.0))
                throw new IllegalStateException("Invalid stored budget");
        }
        JsonArray savings = rows("savings");
        for (int i = 0; i < savings.size(); i++) {
            JsonObject r = savings.get(i).getAsJsonObject();
            fm.setCurrentOwner(r.get("owner").getAsString());
            SavingsGoal g = new SavingsGoal(fm.getCurrentOwner(), r.get("name").getAsString(),
                    r.get("target").getAsLong() / 100.0);
            if (r.get("saved").getAsLong() > 0 && !g.addSavings(r.get("saved").getAsLong() / 100.0))
                throw new IllegalStateException("Invalid stored savings amount");
            if (!fm.addGoal(g)) throw new IllegalStateException("Too many stored savings goals");
        }
        fm.setCurrentOwner(owner);
        return fm;
    }

    private void importLegacy() {
        FinanceManager fm = new FinanceManager();
        new FileManager().loadAll(fm);
        for (int i = 0; i < fm.getCategoryCount(); i++)
            addInitialCategory(fm.getCategories()[i].getName().toLowerCase(java.util.Locale.ROOT));
        String[] defaults = {"food", "transport", "education", "accommodation", "shopping",
                "entertainment", "healthcare", "utilities", "other"};
        for (String category : defaults) addInitialCategory(category);
        for (int i = 0; i < fm.getIncomeCount(); i++) {
            Income r = fm.getIncomes()[i];
            // The console Income has no category of its own: the source
            // (Aunt, Company, ...) is preserved in the notes so nothing the
            // user typed is discarded by the import.
            rows("income").add(Json.object("id", nextId(), "owner", r.getOwner(), "source", r.getDescription(),
                    "category", "other", "amount", sen(r.getAmount()), "date", iso(r.getDate()),
                    "recurring", false, "notes", "Imported from console. Source: " + r.getSource()));
        }
        for (int i = 0; i < fm.getExpenseCount(); i++) {
            Expense r = fm.getExpenses()[i];
            rows("expenses").add(Json.object("id", nextId(), "owner", r.getOwner(),
                    "description", r.getDescription(), "category", r.getCategory().toLowerCase(java.util.Locale.ROOT),
                    "amount", sen(r.getAmount()), "date", iso(r.getDate()), "essential", false, "notes", ""));
        }
        for (int i = 0; i < fm.getBudgetCount(); i++) {
            Budget r = fm.getBudgets()[i];
            rows("budgets").add(Json.object("id", nextId(), "owner", r.getOwner(),
                    "category", r.getCategory().toLowerCase(java.util.Locale.ROOT), "limit", sen(r.getLimit())));
        }
        for (int i = 0; i < fm.getGoalCount(); i++) {
            SavingsGoal r = fm.getGoals()[i];
            // The console SavingsGoal has no target date; derive one from the
            // actual progress (months needed at the current average pace)
            // instead of a blind +1 year. Fully-funded goals get today.
            long monthsNeeded = Math.max(1, Math.round(
                    (r.getTargetAmount() - r.getSavedAmount()) / Math.max(1.0, r.getSavedAmount())));
            String targetDate = r.getSavedAmount() >= r.getTargetAmount()
                    ? LocalDate.now(FinanceService.ZONE).toString()
                    : LocalDate.now(FinanceService.ZONE).plusMonths(monthsNeeded).toString();
            rows("savings").add(Json.object("id", nextId(), "owner", r.getOwner(), "name", r.getGoalName(),
                    "target", sen(r.getTargetAmount()), "saved", sen(r.getSavedAmount()),
                    "targetDate", targetDate,
                    "createdAt", LocalDate.now(FinanceService.ZONE).toString()));
        }
    }

    private void addInitialCategory(String name) {
        JsonArray cats = rows("categories");
        for (int i = 0; i < cats.size(); i++) if (cats.get(i).getAsString().equals(name)) return;
        cats.add(name);
    }

    private String iso(String value) {
        if (value.matches("\\d{4}-\\d{2}-\\d{2}")) return LocalDate.parse(value).toString();
        return LocalDate.parse(value, DateTimeFormatter.ofPattern("dd/MM/uuuu")
                .withResolverStyle(java.time.format.ResolverStyle.STRICT)).toString();
    }

    public static long sen(double amount) {
        return java.math.BigDecimal.valueOf(amount).movePointRight(2)
                .setScale(0, java.math.RoundingMode.HALF_UP).longValueExact();
    }
}
