# FOP Report — Member 2's Sections (draft to paste into the template)

**Member 2's module:** Transaction management, arrays + counters,
inheritance & polymorphism, custom exceptions, text-file storage.
**Classes owned:** `Transaction`, `Income`, `Expense`, `FileManager`,
`UserStore`, the five exception classes (+ the storage side of
`FinanceManager` arrays).

Fill in matric number / names in the cover and section 8 of the template.

---

## 2.1 Class Diagram

Draw a UML diagram from the 20 classes (draw.io / diagrams.net is fine).
The structure to draw:

```
                    ┌──────────────┐
                    │ Transaction  │  (parent: owner, date, description, amount)
                    └──┬───────┬───┘
             extends ┌─┘       └─┐ extends
        ┌────────────┴──┐      ┌─┴────────────┐
        │    Income     │      │   Expense    │
        │ +source       │      │ +category    │
        └───────────────┘      └──────────────┘

        ┌──────────────┐
        │     User     │  (username, password, fullName, role)
        └──┬───────────┘
     extends│
        ┌──┴───────────┐
        │    Admin     │  (overrides role behaviour; passes instanceof checks)
        └──────────────┘

        ┌─────────────┐
        │  Exception  │  (JDK parent — 5 custom subclasses extend it)
        └──┬──────────┘
   extends ├─ InvalidAmountException
           ├─ CategoryNotFoundException
           ├─ DuplicateUsernameException
           ├─ DuplicateCategoryException
           └─ RecordNotFoundException

Standalone: FinanceManager, FileManager, UserStore, Menu, Hackathon,
Budget, SavingsGoal, Category, ReportGenerator, AHelper
```

Show fields, methods and the inheritance arrows (`Transaction →
Income/Expense`, `User → Admin`, and the five exception classes →
`Exception`). Mark `Transaction` and `User` with the inheritance arrow
style; the exceptions form a flat fan under the JDK `Exception` class.

## 2.2 Class Descriptions

| Class Name | Type | Purpose / Responsibility |
|---|---|---|
| `Transaction` | Parent class | Holds the attributes shared by every money record: `owner`, `date`, `description`, `amount`. Provides the base `displayDetails()`. |
| `Income` | Subclass of `Transaction` | A money-in record. Adds `source` (who paid, e.g. Aunt, Company). Overrides `displayDetails()` to also print the source. |
| `Expense` | Subclass of `Transaction` | A money-out record. Adds `category` (Food, Transport…). Overrides `displayDetails()` to also print the category. Every expense also updates the matching budget's spent amount. |
| `Budget` | Standalone | A per-user monthly limit for one category; tracks `spent` and computes remaining/usage. |
| `SavingsGoal` | Standalone | One savings goal: name, target amount, saved amount, target date. |
| `Category` | Standalone | One expense category name; managed by admins. |
| `User` | Parent class | One registered account: username, password, full name, role. |
| `Admin` | Subclass of `User` | The administrator role; identified at runtime with `instanceof Admin`, which gates the admin menu (same rule the web frontend mirrors). |
| `FinanceManager` | Standalone | Holds ALL users' records in plain arrays with counters; all add/search/update/delete operations; owner-filtered `getMyX()` views. |
| `FileManager` | Standalone | Saves all records to `.txt` files and reloads them at startup. Owns the authoritative file-format documentation in its class javadoc. |
| `UserStore` | Standalone | The user account array + counter; registration, lookup (`findUser`), login verification, and `users.txt` load/save. |
| `Menu` | Standalone | The console UI: login/register screen, main menu and all submenus; reads input with `Scanner`. |
| `Hackathon` | Standalone | Entry point (`main`): creates the manager, calls `loadAll`, starts the menu loop. |
| `ReportGenerator` | Standalone | Builds the financial reports (totals, category breakdown) from the owner-filtered views. |
| `AHelper` | Standalone | The AI advisor: rule-based savings tips and spending analysis (Member 4 connects the real AI API). |
| `InvalidAmountException` | Custom exception | Thrown when any money amount is ≤ 0, or a deposit exceeds a goal's remaining target. |
| `CategoryNotFoundException` | Custom exception | Thrown when an expense or budget references a category that doesn't exist. |
| `DuplicateUsernameException` | Custom exception | Thrown when registering a username already present in `users.txt`. |
| `DuplicateCategoryException` | Custom exception | Thrown when an admin adds a category that already exists (or an empty name). |
| `RecordNotFoundException` | Custom exception | Thrown when update/delete/search targets a record missing from MY records. |

## 2.3 Inheritance and Polymorphism

Three hierarchies, used with runtime polymorphism:

**1. `Transaction` → `Income` and `Expense`.** The parent stores what every
record shares (`owner`, `date`, `description`, `amount`). Each child adds
one distinguishing attribute and **overrides `displayDetails()`**:

```java
// Expense.java — overrides the parent's method
@Override
public void displayDetails() {
    super.displayDetails();            // prints date, description, amount first
    System.out.println("Category: " + category);   // then the child-specific part
}
```

Because every child "is a" `Transaction`, the manager stores both kinds in
one `Transaction[]`-compatible array and the menu can call
`displayDetails()` without knowing which type it is — Java picks the
correct override at runtime (dynamic dispatch).

**2. `User` → `Admin`.** The login system returns a `User`, and the menu
uses `instanceof Admin` to decide who sees the admin menu:

```java
// Menu.java — polymorphic type check gates the admin role
if (!(currentUser instanceof Admin)) {
    System.out.println("Admins only!");
    return;
}
```

This mirrors how the web frontend checks `role === "admin"` — same rule,
two interfaces. In `getMyExpenses()`-style owner filtering, all records —
regardless of subclass — are compared by the inherited `getOwner()`, which
is exactly why the owner attribute lives in the parent.

**3. Five custom exceptions → `Exception`.** Each exception extends the
JDK's `Exception` class, carrying only a descriptive message. They are
`throw`n by the `xChecked` business methods and `catch`ed in the menu —
the standard checked-exception pattern, which lets the UI print a
*specific* rule failure ("Category \"NoCat\" does not exist!") instead of a
generic failure flag. Full table in section 3.3 below.

## 2.4 Data Files

The authoritative format block also lives in `FileManager.java`'s class
javadoc — this table must match it (CODING_STANDARDS rule 3: update both in
the same commit).

| File Name | Format | Example Line |
|---|---|---|
| `users.txt` | `username\|password\|fullName\|role` | `ali\|1234\|Ali bin Ahmad\|user` |
| `income.txt` | `owner\|date\|description\|amount\|source` | `ali\|28/11/2027\|Pocket money\|50.0\|Aunt` |
| `expenses.txt` | `owner\|date\|description\|amount\|category` | `ali\|05/12/2026\|Lunch\|15.0\|Food` |
| `budgets.txt` | `owner\|category\|limit\|spent` | `ali\|Food\|300.0\|15.0` |
| `savings.txt` | `owner\|goalName\|target\|saved` | `siti\|Travel Fund\|500.0\|0.0` |
| `categories.txt` | one category name per line | `Food` |

Dates are `dd/mm/yyyy`; amounts are plain decimal Ringgit in the files.
The `owner` field (first column) is what keeps each user's records separate
after reload — every load method reads it and stamps the record before
adding it to the shared arrays.

## 3.1 Use of Arrays (No Collections)

Every record type is a **plain array with an integer counter** — no
`ArrayList` anywhere (assignment restriction). `FinanceManager` for example:

```java
private Expense[] expenses = new Expense[100];  // fixed capacity
private int expenseCount = 0;                   // how many slots are real

public boolean addExpense(Expense expense) {
    if (expenseCount >= expenses.length) return false;  // full
    expenses[expenseCount] = expense;
    expenseCount++;
    return true;
}
```

Deletion shifts everything after the removed slot down and clears the last
slot, then decrements the counter:

```java
public boolean deleteExpense(int position) {
    int realIndex = myExpenseIndex(position);
    if (realIndex == -1) return false;
    for (int i = realIndex; i < expenseCount - 1; i++) {
        expenses[i] = expenses[i + 1];
    }
    expenses[expenseCount - 1] = null;
    expenseCount--;
    return true;
}
```

**The critical rule we learned from a real bug:** every loop must run to
the *counter*, never `array.length`. The arrays are fixed-capacity (100/50
slots); the trailing slots are `null`, and iterating them throws a
`NullPointerException`. This bug occurred three times before the rule was
written into `CODING_STANDARDS.md` (hard rule 1). The `.length` exception:
the `getMyIncomes()` / `getMyExpenses()` views return exact-size trimmed
arrays, so `.length` is correct only there.

## 3.3 Custom Exception Handling

✅ **Implemented and regression-tested** (updated 29/11/2026 — this section
now reflects the shipped code). Five custom exception classes were designed,
each extending `Exception`, thrown by the menu-facing `xChecked` methods in
`FinanceManager`/`UserStore`, and caught in the matching `Menu` submenu
where a friendly message is shown and the loop continues:

| Exception | When It Is Thrown | Where It Is Caught / Handled |
|---|---|---|
| `InvalidAmountException` | Amount ≤ 0 on add income/expense, budget limit, goal target, goal deposit; deposit exceeding a goal's remaining target | `Menu.incomeMenu` / `expenseMenu` / `budgetMenu` / `savingsMenu` try/catch |
| `CategoryNotFoundException` | Expense added with a category that doesn't exist; budget set for an unknown category | `Menu.expenseMenu` / `budgetMenu` |
| `DuplicateUsernameException` | Registration with a username already in `users.txt` | `UserStore.registerChecked` throws → caught in `Menu.doRegister` |
| `DuplicateCategoryException` | Admin adds a category that already exists (or an empty name) | `FinanceManager.addCategoryChecked` throws → caught in `Menu.adminMenu` |
| `RecordNotFoundException` | Update/delete on a position or search key that doesn't exist in MY records; unknown goal name on deposit | `Menu` income/expense/savings submenus |

Example throw-and-catch pair (the real code):

```java
// FinanceManager — menu-facing path throws instead of returning false
public void addExpenseChecked(Expense expense)
        throws InvalidAmountException, CategoryNotFoundException {
    if (expense == null || expense.getAmount() <= 0) {
        throw new InvalidAmountException("Amount must be greater than RM0!");
    }
    if (!isValidCategory(expense.getCategory())) {
        throw new CategoryNotFoundException(
                "Category \"" + expense.getCategory() + "\" does not exist!");
    }
    addExpense(expense);
}

// Menu — caught, message shown, program continues
try {
    fm.addExpenseChecked(expense);
    System.out.println("Expense recorded!");
} catch (InvalidAmountException e) {
    System.out.println("Cannot add expense: " + e.getMessage());
} catch (CategoryNotFoundException e) {
    System.out.println("Cannot add expense: " + e.getMessage()
            + " Ask an Admin to add categories.");
}
```

**Testing evidence:** `scripts/smoke-test.sh` (also run in CI on every push)
drives the real console app through a scripted session and asserts every
exception message is produced and caught — 16 assertions, all passing.
Capture screenshots of these messages for report section 4 and the video's
error-handling part. The boolean `addX()` signatures remain untouched: they
are the API the future frontend HTTP layer will call (dual-path rule,
`CODING_STANDARDS.md` hard rule 4).

## 3.4 File Input and Output

`FileManager` owns all persistence. On **save** (menu option 9, and the
savings submenu), `saveAll(fm)` rewrites each `.txt` from the live arrays,
one line per record with `|` as the field separator:

```java
// FileManager.saveExpenses — counter-bounded, owner-first format
PrintWriter output = new PrintWriter(new FileWriter("expenses.txt"));
for (int i = 0; i < fm.getExpenseCount(); i++) {
    output.println(expenses[i].getOwner() + "|" + expenses[i].getDate() + "|"
            + expenses[i].getDescription() + "|" + expenses[i].getAmount() + "|"
            + expenses[i].getCategory());
}
output.close();
```

On **startup**, `Hackathon.main` calls `fileMgr.loadAll(fm)` **before** the
menu appears, so the program restores its state: categories first (expenses
need valid categories), then income, expenses, budgets and goals. Each load
method reads line by line, `split("\\|")` back into fields, reconstructs
the object, and re-adds it through the manager's normal `addX()` methods so
validation and budget syncing still apply. Missing files are treated as a
first run (empty records), not a crash — `openReader` returns `null`.

Per-user isolation survives restart because the `owner` field is the first
column of every record file: the loader reads `data[0]`, stamps the record
with it, and everything else (the `getMyX()` owner filters) works unchanged.

## 8. Individual Contribution — Member 2's row

| Member Name | Matric No. | Tasks / Classes Completed |
|---|---|---|
| [Name] | [Matric No.] | `Transaction`/`Income`/`Expense` record classes and the `Transaction` inheritance hierarchy with overridden `displayDetails()`; `FileManager` save/load for all six `.txt` files including the authoritative file-format docs; `UserStore` account storage and `users.txt`; owner-stamping on save/load so each user's data stays separate after restart; array + counter storage patterns (no Collections); five custom exception classes with menu-facing `xChecked` throw paths wired into every submenu (`InvalidAmountException`, `CategoryNotFoundException`, `DuplicateUsernameException`, `DuplicateCategoryException`, `RecordNotFoundException`); scripted smoke test (`scripts/smoke-test.sh`, 16 assertions, runs in CI) |

## 6. Challenges Faced — Member 2's row

| Challenge | How It Was Solved |
|---|---|
| Adding the `owner` field to all five data files: the first save/load cycle wrote records without it, and after a restart every user saw everyone's records (records defaulted to the wrong owner). | Owner was made the first column of every record file, stamped on both save (`getOwner()`) and load (`data[0]`); documented in `FileManager`'s javadoc and locked in by a coding standard that requires the format docs to be updated in the same commit as any save/load change. |
| Loops iterated `array.length` instead of the counter, crashing with `NullPointerException` on the empty trailing slots of the fixed-capacity arrays. | All record loops now iterate the integer counter (`expenseCount`, etc.); exact-size filtered views (`getMyIncomes()`) are the only `.length` exceptions. Rule recorded in `CODING_STANDARDS.md` after the bug occurred three times. |
| Savings-goal deposit overflowed the target: `addSavings()` mutated the saved amount *before* its overflow check could matter, so RM9999 was accepted against a RM100 target. | The menu-facing `addToGoalChecked` now validates `saved + amount <= target` before any mutation, throwing `InvalidAmountException` with the remaining amount; regression-tested in the smoke test. |
| Validation returned booleans only, so the UI could not show *which* rule failed, and the rubric required custom exceptions. | Introduced the dual-path pattern: boolean methods kept for the API layer, `xChecked` throw variants for the menu (rule 4 in `CODING_STANDARDS.md`); every exception message is asserted by `scripts/smoke-test.sh`. |
