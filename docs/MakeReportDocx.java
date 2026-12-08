import java.io.*;
import java.nio.charset.StandardCharsets;
import java.nio.file.*;
import java.util.*;
import java.util.zip.*;

/**
 * Builds REPORT_MEMBER2.docx (OOXML) directly — no external libraries needed.
 * Content source: docs/REPORT_MEMBER2_DRAFT.md
 */
public class MakeReportDocx {

    static final String FONT = "Times New Roman";
    static final String W = "http://schemas.openxmlformats.org/wordprocessingml/2006/main";
    static final StringBuilder BODY = new StringBuilder();

    public static void main(String[] args) throws Exception {
        bodyTitle("FOP Report — Member 2's Sections");
        bodyPara("Member 2's module: Transaction management, arrays + counters, inheritance and polymorphism, custom exceptions, text-file storage. Classes owned: Transaction, Income, Expense, FileManager, UserStore, the five exception classes, and the storage side of FinanceManager's arrays.");
        bodyPara("Fill in matric number / names in the cover and Section 8 of the template.");

        h1("2.1  Class Diagram");
        bodyPara("Draw a UML diagram from the 20 classes (draw.io / diagrams.net is fine). The structure to draw: Transaction is the parent of Income (adds source) and Expense (adds category); User is the parent of Admin; and five custom exception classes extend the JDK Exception class in a flat fan. Standalone classes: FinanceManager, FileManager, UserStore, Menu, Hackathon, Budget, SavingsGoal, Category, ReportGenerator, AHelper.");
        bodyPara("Show fields, methods and the inheritance arrows (Transaction -> Income/Expense, User -> Admin, and the five exception classes -> Exception). Mark Transaction and User with the inheritance arrow style; the exceptions form a flat fan under the JDK Exception class.");

        h1("2.2  Class Descriptions");
        table3(new String[]{"Class Name", "Type", "Purpose / Responsibility"}, CLASSES);

        h1("2.3  Inheritance and Polymorphism");
        h2("1. Transaction -> Income and Expense");
        bodyPara("The parent stores what every record shares (owner, date, description, amount). Each child adds one distinguishing attribute and overrides displayDetails():");
        codeBlock(new String[]{
            "// Expense.java \u2014 overrides the parent's method",
            "@Override",
            "public void displayDetails() {",
            "    super.displayDetails();            // prints date, description, amount first",
            "    System.out.println(\"Category: \" + category);   // then the child-specific part",
            "}"});
        bodyPara("Because every child \u201cis a\u201d Transaction, the manager stores both kinds in one Transaction[]-compatible array and the menu can call displayDetails() without knowing which type it is \u2014 Java picks the correct override at runtime (dynamic dispatch).");

        h2("2. User -> Admin");
        bodyPara("The login system returns a User, and the menu uses instanceof Admin to decide who sees the admin menu:");
        codeBlock(new String[]{
            "// Menu.java \u2014 polymorphic type check gates the admin role",
            "if (!(currentUser instanceof Admin)) {",
            "    System.out.println(\"Admins only!\");",
            "    return;",
            "}"});
        bodyPara("This mirrors how the web frontend checks role === \"admin\" \u2014 same rule, two interfaces. In getMyExpenses()-style owner filtering, all records \u2014 regardless of subclass \u2014 are compared by the inherited getOwner(), which is exactly why the owner attribute lives in the parent.");

        h2("3. Five custom exceptions -> Exception");
        bodyPara("Each exception extends the JDK's Exception class, carrying only a descriptive message. They are thrown by the xChecked business methods and caught in the menu \u2014 the standard checked-exception pattern, which lets the UI print a specific rule failure (\u201cCategory \u201cNoCat\u201d does not exist!\u201d) instead of a generic failure flag. Full table in Section 3.3.");

        h1("2.4  Data Files");
        bodyPara("The authoritative format block also lives in FileManager.java's class javadoc \u2014 this table must match it (CODING_STANDARDS rule 3: update both in the same commit).");
        table3(new String[]{"File Name", "Format", "Example Line"}, DATA_FILES);
        bodyPara("Dates are dd/mm/yyyy; amounts are plain decimal Ringgit in the files. The owner field (first column) is what keeps each user's records separate after reload \u2014 every load method reads it and stamps the record before adding it to the shared arrays.");

        h1("3.1  Use of Arrays (No Collections)");
        bodyPara("Every record type is a plain array with an integer counter \u2014 no ArrayList anywhere (assignment restriction). FinanceManager, for example:");
        codeBlock(new String[]{
            "private Expense[] expenses = new Expense[100];  // fixed capacity",
            "private int expenseCount = 0;                   // how many slots are real",
            "",
            "public boolean addExpense(Expense expense) {",
            "    if (expenseCount >= expenses.length) return false;  // full",
            "    expenses[expenseCount] = expense;",
            "    expenseCount++;",
            "    return true;",
            "}"});
        bodyPara("Deletion shifts everything after the removed slot down and clears the last slot, then decrements the counter:");
        codeBlock(new String[]{
            "public boolean deleteExpense(int position) {",
            "    int realIndex = myExpenseIndex(position);",
            "    if (realIndex == -1) return false;",
            "    for (int i = realIndex; i < expenseCount - 1; i++) {",
            "        expenses[i] = expenses[i + 1];",
            "    }",
            "    expenses[expenseCount - 1] = null;",
            "    expenseCount--;",
            "    return true;",
            "}"});
        bodyPara("The critical rule we learned from a real bug: every loop must run to the counter, never array.length. The arrays are fixed-capacity (100/50 slots); the trailing slots are null, and iterating them throws a NullPointerException. This bug occurred three times before the rule was written into CODING_STANDARDS.md (hard rule 1). The .length exception: the getMyIncomes() / getMyExpenses() views return exact-size trimmed arrays, so .length is correct only there.");

        h1("3.3  Custom Exception Handling");
        bodyPara("Implemented and regression-tested (updated 29/11/2026 \u2014 this section now reflects the shipped code). Five custom exception classes were designed, each extending Exception, thrown by the menu-facing xChecked methods in FinanceManager/UserStore, and caught in the matching Menu submenu where a friendly message is shown and the loop continues:");
        table3(new String[]{"Exception", "When It Is Thrown", "Where It Is Caught / Handled"}, EXCEPTIONS);
        bodyPara("Example throw-and-catch pair (the real code):");
        codeBlock(new String[]{
            "// FinanceManager \u2014 menu-facing path throws instead of returning false",
            "public void addExpenseChecked(Expense expense)",
            "        throws InvalidAmountException, CategoryNotFoundException {",
            "    if (expense == null || expense.getAmount() <= 0) {",
            "        throw new InvalidAmountException(\"Amount must be greater than RM0!\");",
            "    }",
            "    if (!isValidCategory(expense.getCategory())) {",
            "        throw new CategoryNotFoundException(",
            "                \"Category \\\"\" + expense.getCategory() + \"\\\" does not exist!\");",
            "    }",
            "    addExpense(expense);",
            "}",
            "",
            "// Menu \u2014 caught, message shown, program continues",
            "try {",
            "    fm.addExpenseChecked(expense);",
            "    System.out.println(\"Expense recorded!\");",
            "} catch (InvalidAmountException e) {",
            "    System.out.println(\"Cannot add expense: \" + e.getMessage());",
            "} catch (CategoryNotFoundException e) {",
            "    System.out.println(\"Cannot add expense: \" + e.getMessage()",
            "            + \" Ask an Admin to add categories.\");",
            "}"});
        bodyPara("Testing evidence: scripts/smoke-test.sh (also run in CI on every push) drives the real console app through a scripted session and asserts every exception message is produced and caught \u2014 16 assertions, all passing. Capture screenshots of these messages for report Section 4 and the video's error-handling part. The boolean addX() signatures remain untouched: they are the API the future frontend HTTP layer will call (dual-path rule, CODING_STANDARDS.md hard rule 4).");

        h1("3.4  File Input and Output");
        bodyPara("FileManager owns all persistence. On save (menu option 9, and the savings submenu), saveAll(fm) rewrites each .txt from the live arrays, one line per record with | as the field separator:");
        codeBlock(new String[]{
            "// FileManager.saveExpenses \u2014 counter-bounded, owner-first format",
            "PrintWriter output = new PrintWriter(new FileWriter(\"expenses.txt\"));",
            "for (int i = 0; i < fm.getExpenseCount(); i++) {",
            "    output.println(expenses[i].getOwner() + \"|\" + expenses[i].getDate() + \"|\"",
            "            + expenses[i].getDescription() + \"|\" + expenses[i].getAmount() + \"|\"",
            "            + expenses[i].getCategory());",
            "}",
            "output.close();"});
        bodyPara("On startup, Hackathon.main calls fileMgr.loadAll(fm) before the menu appears, so the program restores its state: categories first (expenses need valid categories), then income, expenses, budgets and goals. Each load method reads line by line, splits on | back into fields, reconstructs the object, and re-adds it through the manager's normal addX() methods so validation and budget syncing still apply. Missing files are treated as a first run (empty records), not a crash \u2014 openReader returns null.");
        bodyPara("Per-user isolation survives restart because the owner field is the first column of every record file: the loader reads data[0], stamps the record with it, and everything else (the getMyX() owner filters) works unchanged.");

        h1("6.  Individual Contribution \u2014 Member 2's Row");
        table(new String[]{"Member Name", "Matric No.", "Tasks / Classes Completed"}, CONTRIBUTION, new int[]{18, 14, 68});

        h1("7.  Challenges Faced \u2014 Member 2's Row");
        table2(new String[]{"Challenge", "How It Was Solved"}, CHALLENGES);

        writeDocx("C:\\Users\\USER\\Documents\\NetBeansProjects\\Hackathon\\docs\\REPORT_MEMBER2.docx");
        System.out.println("DONE");
    }

    // ------------------------------------------------------------------
    // Content data
    // ------------------------------------------------------------------

    static final String[][] CLASSES = {
        {"Transaction", "Parent class", "Holds the attributes shared by every money record: owner, date, description, amount. Provides the base displayDetails()."},
        {"Income", "Subclass of Transaction", "A money-in record. Adds source (who paid, e.g. Aunt, Company). Overrides displayDetails() to also print the source."},
        {"Expense", "Subclass of Transaction", "A money-out record. Adds category (Food, Transport...). Overrides displayDetails() to also print the category. Every expense also updates the matching budget's spent amount."},
        {"Budget", "Standalone", "A per-user monthly limit for one category; tracks spent and computes remaining/usage."},
        {"SavingsGoal", "Standalone", "One savings goal: name, target amount, saved amount, target date."},
        {"Category", "Standalone", "One expense category name; managed by admins."},
        {"User", "Parent class", "One registered account: username, password, full name, role."},
        {"Admin", "Subclass of User", "The administrator role; identified at runtime with instanceof Admin, which gates the admin menu (same rule the web frontend mirrors)."},
        {"FinanceManager", "Standalone", "Holds ALL users' records in plain arrays with counters; all add/search/update/delete operations; owner-filtered getMyX() views."},
        {"FileManager", "Standalone", "Saves all records to .txt files and reloads them at startup. Owns the authoritative file-format documentation in its class javadoc."},
        {"UserStore", "Standalone", "The user account array + counter; registration, lookup (findUser), login verification, and users.txt load/save."},
        {"Menu", "Standalone", "The console UI: login/register screen, main menu and all submenus; reads input with Scanner."},
        {"Hackathon", "Standalone", "Entry point (main): creates the manager, calls loadAll, starts the menu loop."},
        {"ReportGenerator", "Standalone", "Builds the financial reports (totals, category breakdown) from the owner-filtered views."},
        {"AHelper", "Standalone", "The AI advisor: rule-based savings tips and spending analysis (Member 4 connects the real AI API)."},
        {"InvalidAmountException", "Custom exception", "Thrown when any money amount is <= 0, or a deposit exceeds a goal's remaining target."},
        {"CategoryNotFoundException", "Custom exception", "Thrown when an expense or budget references a category that doesn't exist."},
        {"DuplicateUsernameException", "Custom exception", "Thrown when registering a username already present in users.txt."},
        {"DuplicateCategoryException", "Custom exception", "Thrown when an admin adds a category that already exists (or an empty name)."},
        {"RecordNotFoundException", "Custom exception", "Thrown when update/delete/search targets a record missing from MY records."},
    };

    static final String[][] DATA_FILES = {
        {"users.txt", "username|password|fullName|role", "ali|1234|Ali bin Ahmad|user"},
        {"income.txt", "owner|date|description|amount|source", "ali|28/11/2027|Pocket money|50.0|Aunt"},
        {"expenses.txt", "owner|date|description|amount|category", "ali|05/12/2026|Lunch|15.0|Food"},
        {"budgets.txt", "owner|category|limit|spent", "ali|Food|300.0|15.0"},
        {"savings.txt", "owner|goalName|target|saved", "siti|Travel Fund|500.0|0.0"},
        {"categories.txt", "one category name per line", "Food"},
    };

    static final String[][] EXCEPTIONS = {
        {"InvalidAmountException", "Amount <= 0 on add income/expense, budget limit, goal target, goal deposit; deposit exceeding a goal's remaining target", "Menu.incomeMenu / expenseMenu / budgetMenu / savingsMenu try/catch"},
        {"CategoryNotFoundException", "Expense added with a category that doesn't exist; budget set for an unknown category", "Menu.expenseMenu / budgetMenu"},
        {"DuplicateUsernameException", "Registration with a username already in users.txt", "UserStore.registerChecked throws \u2192 caught in Menu.doRegister"},
        {"DuplicateCategoryException", "Admin adds a category that already exists (or an empty name)", "FinanceManager.addCategoryChecked throws \u2192 caught in Menu.adminMenu"},
        {"RecordNotFoundException", "Update/delete on a position or search key that doesn't exist in MY records; unknown goal name on deposit", "Menu income/expense/savings submenus"},
    };

    static final String[][] CONTRIBUTION = {
        {"[Name]", "[Matric No.]",
         "Transaction/Income/Expense record classes and the Transaction inheritance hierarchy with overridden displayDetails(); FileManager save/load for all six .txt files including the authoritative file-format docs; UserStore account storage and users.txt; owner-stamping on save/load so each user's data stays separate after restart; array + counter storage patterns (no Collections); five custom exception classes with menu-facing xChecked throw paths wired into every submenu (InvalidAmountException, CategoryNotFoundException, DuplicateUsernameException, DuplicateCategoryException, RecordNotFoundException); scripted smoke test (scripts/smoke-test.sh, 16 assertions, runs in CI)."},
    };

    static final String[][] CHALLENGES = {
        {"Adding the owner field to all five data files: the first save/load cycle wrote records without it, and after a restart every user saw everyone's records (records defaulted to the wrong owner).",
         "Owner was made the first column of every record file, stamped on both save (getOwner()) and load (data[0]); documented in FileManager's javadoc and locked in by a coding standard that requires the format docs to be updated in the same commit as any save/load change."},
        {"Loops iterated array.length instead of the counter, crashing with NullPointerException on the empty trailing slots of the fixed-capacity arrays.",
         "All record loops now iterate the integer counter (expenseCount, etc.); exact-size filtered views (getMyIncomes()) are the only .length exceptions. Rule recorded in CODING_STANDARDS.md after the bug occurred three times."},
        {"Savings-goal deposit overflowed the target: addSavings() mutated the saved amount before its overflow check could matter, so RM9999 was accepted against a RM100 target.",
         "The menu-facing addToGoalChecked now validates saved + amount <= target before any mutation, throwing InvalidAmountException with the remaining amount; regression-tested in the smoke test."},
        {"Validation returned booleans only, so the UI could not show which rule failed, and the rubric required custom exceptions.",
         "Introduced the dual-path pattern: boolean methods kept for the API layer, xChecked throw variants for the menu (rule 4 in CODING_STANDARDS.md); every exception message is asserted by scripts/smoke-test.sh."},
    };

    // ------------------------------------------------------------------
    // OOXML builders
    // ------------------------------------------------------------------

    static String esc(String s) {
        return s.replace("&", "&amp;").replace("<", "&lt;").replace(">", "&gt;");
    }

    /** Inline code / class-name run inside body text. */
    static String codeRun(String s) {
        return "<w:r><w:rPr><w:rFonts w:ascii=\"Consolas\" w:hAnsi=\"Consolas\"/><w:color w:val=\"1F4E79\"/></w:rPr><w:t xml:space=\"preserve\">" + esc(s) + "</w:t></w:r>";
    }

    /** Body paragraph: segments alternate plain text (even index) and inline-code runs (odd index). */
    static void bodyMixed(String... segments) {
        StringBuilder runs = new StringBuilder();
        for (int i = 0; i < segments.length; i++) {
            if (segments[i].isEmpty()) continue;
            if (i % 2 == 0) {
                runs.append("<w:r><w:rPr><w:color w:val=\"222222\"/></w:rPr><w:t xml:space=\"preserve\">").append(esc(segments[i])).append("</w:t></w:r>");
            } else {
                runs.append(codeRun(segments[i]));
            }
        }
        BODY.append("<w:p><w:pPr><w:spacing w:line=\"312\" w:lineRule=\"auto\" w:after=\"120\"/><w:jc w:val=\"both\"/></w:pPr>").append(runs).append("</w:p>");
    }

    /** Plain body paragraph. */
    static void bodyPara(String text) {
        bodyMixed(text);
    }

    static void bodyTitle(String text) {
        BODY.append("<w:p><w:pPr><w:spacing w:after=\"240\"/><w:jc w:val=\"center\"/></w:pPr>")
            .append("<w:r><w:rPr><w:b/><w:sz w:val=\"36\"/><w:color w:val=\"1A1A1A\"/><w:rFonts w:ascii=\"").append(FONT).append("\" w:hAnsi=\"").append(FONT).append("\"/></w:rPr><w:t xml:space=\"preserve\">").append(esc(text)).append("</w:t></w:r></w:p>");
    }

    static void h1(String text) {
        BODY.append("<w:p><w:pPr><w:pStyle w:val=\"Heading1\"/><w:spacing w:before=\"320\" w:after=\"160\"/></w:pPr>")
            .append("<w:r><w:rPr><w:b/><w:sz w:val=\"30\"/><w:color w:val=\"0B1C2C\"/><w:rFonts w:ascii=\"").append(FONT).append("\" w:hAnsi=\"").append(FONT).append("\"/></w:rPr><w:t xml:space=\"preserve\">").append(esc(text)).append("</w:t></w:r></w:p>");
    }

    static void h2(String text) {
        BODY.append("<w:p><w:pPr><w:pStyle w:val=\"Heading2\"/><w:spacing w:before=\"240\" w:after=\"120\"/></w:pPr>")
            .append("<w:r><w:rPr><w:b/><w:sz w:val=\"26\"/><w:color w:val=\"0B1C2C\"/><w:rFonts w:ascii=\"").append(FONT).append("\" w:hAnsi=\"").append(FONT).append("\"/></w:rPr><w:t xml:space=\"preserve\">").append(esc(text)).append("</w:t></w:r></w:p>");
    }

    static void codeBlock(String[] lines) {
        StringBuilder pPr = new StringBuilder("<w:pPr><w:pBdr>")
            .append("<w:top w:val=\"single\" w:sz=\"4\" w:space=\"6\" w:color=\"C8D0DA\"/>")
            .append("<w:bottom w:val=\"single\" w:sz=\"4\" w:space=\"6\" w:color=\"C8D0DA\"/>")
            .append("</w:pBdr><w:shd w:val=\"clear\" w:fill=\"F4F6F8\"/>")
            .append("<w:spacing w:after=\"0\" w:line=\"276\" w:lineRule=\"auto\"/>")
            .append("<w:ind w:left=\"360\" w:right=\"360\"/></w:pPr>");
        for (int i = 0; i < lines.length; i++) {
            boolean last = (i == lines.length - 1);
            BODY.append("<w:p>").append(last ? pPr.toString().replace("<w:spacing w:after=\"0\" w:line=\"276\" w:lineRule=\"auto\"/>",
                    "<w:spacing w:after=\"160\" w:line=\"276\" w:lineRule=\"auto\"/>") : pPr)
                .append("<w:r><w:rPr><w:rFonts w:ascii=\"Consolas\" w:hAnsi=\"Consolas\"/><w:sz w:val=\"19\"/><w:color w:val=\"1A1A1A\"/></w:rPr><w:t xml:space=\"preserve\">")
                .append(lines[i].isEmpty() ? " " : esc(lines[i]))
                .append("</w:t></w:r></w:p>");
        }
    }

    static void table3(String[] header, String[][] rows) {
        table(header, rows, new int[]{22, 22, 56});
    }

    static void table2(String[] header, String[][] rows) {
        table(header, rows, new int[]{42, 58});
    }

    static void table(String[] header, String[][] rows, int[] widthsPct) {
        // table grid in twips, content width ~ 9200
        StringBuilder grid = new StringBuilder("<w:tblGrid>");
        int[] tw = new int[widthsPct.length];
        for (int i = 0; i < widthsPct.length; i++) { tw[i] = 9200 * widthsPct[i] / 100; grid.append("<w:gridCol w:w=\"").append(tw[i]).append("\"/>"); }
        grid.append("</w:tblGrid>");
        BODY.append("<w:tbl><w:tblPr><w:tblStyle w:val=\"TableGrid\"/><w:tblW w:w=\"9200\" w:type=\"dxa\"/>")
            .append("<w:tblBorders>")
            .append("<w:top w:val=\"single\" w:sz=\"6\" w:color=\"9AA6B2\"/>")
            .append("<w:bottom w:val=\"single\" w:sz=\"6\" w:color=\"9AA6B2\"/>")
            .append("<w:insideH w:val=\"single\" w:sz=\"2\" w:color=\"D0D0D0\"/>")
            .append("</w:tblBorders></w:tblPr>").append(grid);

        // header row
        BODY.append("<w:tr><w:trPr><w:tblHeader/><w:cantSplit/></w:trPr>");
        for (int i = 0; i < header.length; i++) {
            BODY.append("<w:tc><w:tcPr><w:tcW w:w=\"").append(tw[i]).append("\" w:type=\"dxa\"/>")
                .append("<w:shd w:val=\"clear\" w:fill=\"EEF2F6\"/><w:tcMar><w:top w:w=\"80\"/><w:bottom w:w=\"80\"/><w:left w:w=\"120\"/><w:right w:w=\"120\"/></w:tcMar></w:tcPr>")
                .append("<w:p><w:r><w:rPr><w:b/><w:sz w:val=\"21\"/><w:color w:val=\"0B1C2C\"/></w:rPr><w:t xml:space=\"preserve\">").append(esc(header[i])).append("</w:t></w:r></w:p></w:tc>");
        }
        BODY.append("</w:tr>");

        for (String[] row : rows) {
            BODY.append("<w:tr><w:trPr><w:cantSplit/></w:trPr>");
            for (int i = 0; i < row.length; i++) {
                BODY.append("<w:tc><w:tcPr><w:tcW w:w=\"").append(tw[i % tw.length]).append("\" w:type=\"dxa\"/>")
                    .append("<w:tcMar><w:top w:w=\"80\"/><w:bottom w:w=\"80\"/><w:left w:w=\"120\"/><w:right w:w=\"120\"/></w:tcMar></w:tcPr>")
                    .append("<w:p><w:r><w:rPr><w:sz w:val=\"21\"/><w:color w:val=\"222222\"/></w:rPr><w:t xml:space=\"preserve\">").append(esc(row[i])).append("</w:t></w:r></w:p></w:tc>");
            }
            BODY.append("</w:tr>");
        }
        BODY.append("</w:tbl>");
        BODY.append("<w:p><w:pPr><w:spacing w:after=\"120\"/></w:pPr></w:p>"); // spacer after table
    }

    // ------------------------------------------------------------------
    // Packaging
    // ------------------------------------------------------------------

    static String contentTypes() {
        return "<?xml version=\"1.0\" encoding=\"UTF-8\" standalone=\"yes\"?>"
            + "<Types xmlns=\"http://schemas.openxmlformats.org/package/2006/content-types\">"
            + "<Default Extension=\"rels\" ContentType=\"application/vnd.openxmlformats-package.relationships+xml\"/>"
            + "<Default Extension=\"xml\" ContentType=\"application/xml\"/>"
            + "<Override PartName=\"/word/document.xml\" ContentType=\"application/vnd.openxmlformats-officedocument.wordprocessingml.document.main+xml\"/>"
            + "<Override PartName=\"/word/styles.xml\" ContentType=\"application/vnd.openxmlformats-officedocument.wordprocessingml.styles+xml\"/>"
            + "</Types>";
    }

    static String rootRels() {
        return "<?xml version=\"1.0\" encoding=\"UTF-8\" standalone=\"yes\"?>"
            + "<Relationships xmlns=\"http://schemas.openxmlformats.org/package/2006/relationships\">"
            + "<Relationship Id=\"rId1\" Type=\"http://schemas.openxmlformats.org/officeDocument/2006/relationships/officeDocument\" Target=\"word/document.xml\"/>"
            + "</Relationships>";
    }

    static String docRels() {
        return "<?xml version=\"1.0\" encoding=\"UTF-8\" standalone=\"yes\"?>"
            + "<Relationships xmlns=\"http://schemas.openxmlformats.org/package/2006/relationships\">"
            + "<Relationship Id=\"rId1\" Type=\"http://schemas.openxmlformats.org/officeDocument/2006/relationships/styles\" Target=\"styles.xml\"/>"
            + "</Relationships>";
    }

    static String styles() {
        return "<?xml version=\"1.0\" encoding=\"UTF-8\" standalone=\"yes\"?>"
            + "<w:styles xmlns:w=\"" + W + "\">"
            + "<w:docDefaults><w:rPrDefault><w:rPr><w:rFonts w:ascii=\"" + FONT + "\" w:hAnsi=\"" + FONT + "\" w:cs=\"" + FONT + "\"/><w:sz w:val=\"22\"/><w:color w:val=\"222222\"/></w:rPr></w:rPrDefault>"
            + "<w:pPrDefault><w:pPr><w:spacing w:line=\"312\" w:lineRule=\"auto\"/></w:pPr></w:pPrDefault></w:docDefaults>"
            + "<w:style w:type=\"paragraph\" w:styleId=\"Heading1\"><w:name w:val=\"heading 1\"/><w:basedOn w:val=\"Normal\"/><w:pPr><w:outlineLvl w:val=\"0\"/></w:pPr></w:style>"
            + "<w:style w:type=\"paragraph\" w:styleId=\"Heading2\"><w:name w:val=\"heading 2\"/><w:basedOn w:val=\"Normal\"/><w:pPr><w:outlineLvl w:val=\"1\"/></w:pPr></w:style>"
            + "<w:style w:type=\"paragraph\" w:default=\"1\" w:styleId=\"Normal\"><w:name w:val=\"Normal\"/></w:style>"
            + "<w:style w:type=\"table\" w:styleId=\"TableGrid\"><w:name w:val=\"Table Grid\"/></w:style>"
            + "</w:styles>";
    }

    static void writeDocx(String outPath) throws IOException {
        String document = "<?xml version=\"1.0\" encoding=\"UTF-8\" standalone=\"yes\"?>"
            + "<w:document xmlns:w=\"" + W + "\"><w:body>"
            + BODY
            + "<w:sectPr><w:pgSz w:w=\"11906\" w:h=\"16838\"/><w:pgMar w:top=\"1440\" w:bottom=\"1440\" w:left=\"1701\" w:right=\"1417\"/></w:sectPr>"
            + "</w:body></w:document>";

        try (ZipOutputStream zos = new ZipOutputStream(new FileOutputStream(outPath), StandardCharsets.UTF_8)) {
            put(zos, "[Content_Types].xml", contentTypes());
            put(zos, "_rels/.rels", rootRels());
            put(zos, "word/_rels/document.xml.rels", docRels());
            put(zos, "word/styles.xml", styles());
            put(zos, "word/document.xml", document);
        }
    }

    static void put(ZipOutputStream zos, String name, String content) throws IOException {
        zos.putNextEntry(new ZipEntry(name));
        zos.write(content.getBytes(StandardCharsets.UTF_8));
        zos.closeEntry();
    }
}
