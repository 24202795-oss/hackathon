# Coding Standards — Personal Finance System

Read during code review. These rules come from bugs that actually occurred in
this project; each one exists because violating it broke the program.

## Hard rules (violations = must fix)

### 1. Loop to the counter, never the capacity

Every loop over a record array uses the counter (`expenseCount`,
`incomeCount`, `budgetCount`, `goalCount`, `categoryCount`, or the
`getMyXCount()` variants) — never `array.length`. The arrays are
fixed-capacity (100/50 slots); trailing slots are `null` and iterating them
crashes with a NullPointerException.

This bug occurred three times (test displays, `AHelper.giveTips`,
near-miss elsewhere). Any `for (int i = 0; i < x.length; i++)` over a record
array in this repo is a bug unless the loop is provably over a
trimmed/filtered array (`getMyIncomes()` etc. return exact-size arrays, so
`.length` is correct *only* there).

### 2. Owner-filter every record loop in views, reports and analysis

The FinanceManager arrays hold **all users'** records. Anything that
displays, sums, ranks, or deletes records must filter by
`getOwner().equals(currentOwner)` — or use the pre-filtered accessors
(`getMyIncomes()`, `getMyExpenses()`, `getMyBudgets()`, `getMyGoals()` and
their counts). Unfiltered loops leak other users' financial data, which is
both a correctness bug (per-user isolation requirement) and a privacy bug.

Two real bugs came from this (View-All screens, ReportGenerator mixing
users' finances).

### 3. Update the file-format docs in the same commit as any save/load change

The authoritative file-format block lives in `FileManager.java`'s class
javadoc (and `UserStore.java` for users.txt). Any change to what a save or
load method writes/reads must update that block in the same commit. The
owner field was added to all five files but not the docs; the spec review
caught the drift.

### 4. Two validation paths: boolean for the API, Checked-throw for the menu

Every business operation in `FinanceManager`/`UserStore` has two entry
points: the **boolean method** (`addExpense`, `setBudget`, …) that returns
`false` on invalid input — this is what the future frontend HTTP layer
calls — and the **`xChecked` method** (`addExpenseChecked`, …) that throws
one of our custom exceptions (`InvalidAmountException`,
`CategoryNotFoundException`, `DuplicateUsernameException`,
`DuplicateCategoryException`, `RecordNotFoundException`). The Menu must
call only the `Checked` variants inside try/catch; when you add a new
operation, write both paths and wire the menu to the `Checked` one.
`bash scripts/smoke-test.sh` asserts every exception is still caught — run
it after touching business logic or the menu.

### 5. New persistence files update the format docs — including web ones

Rule 3 extends beyond the console: when `src/hackathon/web/` writes a new
store format (`web-state.txt`) or extends `users.txt` (pbkdf2 entries), the
authoritative documentation (`FileManager.java` javadoc, the format tables
in `docs/project-plan.md` and `docs/MEMBER4_GUIDE.md`) must change in the
same commit. The web layer's rebuild path (`WebStore.manager`) may throw
`IllegalStateException` on capacity/corruption — this is the documented
exception mapping for the HTTP layer; any *validation* failure it reports
to users must be an `ApiException` with a code, never a raw stack trace.

## Judgement-call rules

- **Frontend: compute nothing financial, store nothing permanent.** All
  calculations belong to the Java backend; the frontend renders API results
  only (matching the API contract in `docs/API_CONTRACT.md`). sessionStorage
  holds only the lightweight session token. Mock mode in `frontend/js/api.js`
  must stay behaviourally identical to live mode (same endpoints, same error
  shapes incl. `error.code`), because the demo is what reviewers see.
- **Frontend: single auth gate.** Session checks live in one bootstrap path
  (`bootstrap()` in `app.js`); do not duplicate the gate in additional
  handlers — duplicated gates double-navigate and drift (this actually
  happened in the auth commit, caught by review).
- **Menu exit numbers**: submenus currently use inconsistent Back/Exit
  numbers (income/expense: 6; budget/savings/reports/AHelper: their own;
  main menu: 10). If you change one submenu's numbering, consider aligning
  them all — consistency here is a UX judgement, not a mechanical rule.
- **Calculated, not stored**: values that can be computed from records
  (balance, remaining budget, progress percent) must be computed on demand,
  never cached in a field. Storing them invites stale-data bugs (this was
  the root cause of the budget-backfill desync bug).
- **Beginner-scope refactoring**: this is a Weeks 1–10 course project. Known
  duplication (five save/load shapes, repeated owner-filter loops, the
  AHelper/ReportGenerator twin ranking logic) is deliberately left
  un-refactored; do not introduce patterns beyond the course scope
  (interfaces, generics, lambdas, streams) to fix it. Note known duplication
  in documentation instead.

## Pre-commit check (mandatory before every commit)

```
cd src
javac hackathon/*.java
```

Compile must succeed with zero errors. Frontend changes must also pass
`node --check frontend/js/app.js && node --check frontend/js/api.js`
(CI runs both checks on every push; Node is not required locally, but if
installed, run them). Then run `bash scripts/smoke-test.sh` — it drives the
real app through a scripted session and asserts every custom exception is
caught, per-user isolation holds, and the `.txt` files keep their format.
Committing code that does not compile is the single most disruptive failure
this project can have for a group working in parallel.
