# Member 2 — Video Presentation Script

**Your module:** Transaction management, arrays + counters, inheritance &
polymorphism, custom exceptions, text-file storage.
**Total speaking time:** ~90 seconds (fits the group's 5–7 minute video with
each member taking a segment). Practise with the files open and switch
screens as you talk — the order below is also the order to show code on
screen.

**Golden rule for the video:** for every point, show the code file, then
(show it working if time allows). The video requirements say the backend
walk-through must cover: the inheritance hierarchy, arrays+counters vs
ArrayList, custom exceptions, and file I/O — the four sections below are
exactly those, in that order.

---

## 1. Inheritance & polymorphism — `Transaction → Income/Expense` (~20s)

**Show on screen:** `src/hackathon/Transaction.java`, then `Expense.java`
lines 31–37.

> "I handled the record classes. `Transaction` is the parent — it holds what
> every money record shares: the owner, date, description and amount.
> `Income` and `Expense` extend it. Each child adds one attribute and
> overrides `displayDetails()`. Here in `Expense`, `super.displayDetails()`
> prints the shared fields first, then the category is added — and because
> Java picks the override at runtime, the manager can store both kinds in
> one array and print them correctly without knowing which type it is."

**Why it matters (say this if asked):** there's a second hierarchy too —
`User → Admin`, gated by `instanceof Admin` in `Menu.java` — same pattern.

## 2. Arrays + counters, no Collections (~20s)

**Show on screen:** `src/hackathon/FinanceManager.java` — the fields near
line 22, `addExpense` near line 252, `deleteExpense` near line 325.

> "Storage is plain Java arrays with integer counters — no ArrayList, as the
> project rules require. `expenses` is a fixed 100-slot array and
> `expenseCount` tracks how many slots are real. Adding is just a bounds
> check, assign, increment. Deleting shifts everything after the slot down
> and decrements the counter. One rule we learned the hard way: every loop
> must run to the counter, never `array.length` — the trailing slots are
> null, and iterating them crashes with a NullPointerException. That bug
> happened three times before we wrote it into our coding standards."

**Demo option:** delete the last record, then view all — no crash, list is
exact.

## 3. Custom exceptions (~20s)

**Show on screen:** the five `*Exception.java` files (they're tiny — flash
them), then `FinanceManager.addExpenseChecked` (~line 349) and the
try/catch in `Menu.expenseMenu` (~line 323, catch at ~line 358).

> "Validation uses five custom exception classes I designed —
> InvalidAmount, CategoryNotFound, DuplicateUsername, DuplicateCategory and
> RecordNotFound. The menu-facing methods throw them — for example
> `addExpenseChecked` rejects zero amounts and unknown categories — and the
> menu catches each one and prints a friendly message, so the program keeps
> running. All six failure scenarios are asserted by our scripted smoke
> test, which also runs in CI on every push."

**Demo option (required by the video spec — do this):** type a 0 amount,
then an unknown category, on camera; show the messages.

## 4. File I/O — save/reload (~20s)

**Show on screen:** `src/hackathon/FileManager.java` — `saveExpenses`
(~line 59) and `loadExpenses` (~line 171).

> "Persistence is `FileManager`. Saving rewrites each text file from the
> live arrays, one record per line with pipe separators — owner first.
> On startup, `loadAll` reads them back, splits each line, and re-adds the
> records through the normal add methods so validation still applies. The
> owner field is the first column, which is what keeps each user's data
> separate after a restart. Missing files are treated as a first run —
> empty records, not a crash."

**Demo option (required — show it):** add a record, exit, restart the
program, show the record is still there; then open the `.txt` file in a
text editor and point at the owner column.

## 5. Handover line (~5s)

> "That connects to [Member 4]'s part — my `FileManager` and `UserStore`
> are what the web server imports on first run, and my owner-filtered
> `getMyX()` views are what keep each user's money separate in the web app
> too."

---

## If the lecturer asks follow-ups — quick answers

| Likely question | Your answer |
|---|---|
| Why `owner` in the parent class? | Every record type needs per-user isolation; one field in `Transaction` means one `getOwner()` for Income, Expense and future types — the owner filters in `FinanceManager` all use it. |
| Why two validation paths (boolean and Checked)? | Boolean methods are the API for the web layer; `xChecked` throwing methods give the console menu specific error messages. Documented as hard rule 4 in `CODING_STANDARDS.md`. |
| Why pipe-separated text files? | Course requirement is `.txt` persistence; the format is documented in `FileManager`'s class javadoc — and the docs must change in the same commit as any format change (hard rule 3). |
| How do passwords survive the web version? | `UserStore` upgrades plaintext fixtures to salted PBKDF2 hashes on first web login — backwards-compatible with the console fixtures. (That's Member 4's `PasswordSecurity`, but my `UserStore` carries it.) |
| Where does the web app's data come from? | First run imports my `.txt` files via `FileManager` into `web-state.txt`; console and web stores are independent after that (documented in `MEMBER4_GUIDE.md`). |

## Pre-recording checklist

- [ ] `javac hackathon/*.java` zero errors and `bash scripts/smoke-test.sh` 16/16 — never record on a broken build
- [ ] Console app running for the live demos (sections 2, 3, 4)
- [ ] IDE open at the four files above (your section order = code order)
- [ ] Fonts enlarged in the IDE so code is readable on camera
- [ ] Your contribution row in the report (section 8) matches what you say — it lists exactly these classes
