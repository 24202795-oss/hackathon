# Bug Diagnosis: "Different users share the same money"

**Date:** 29 November 2026
**Reported by:** Team (web frontend demo)
**Symptom:** In the SmartSpend web frontend, different user accounts see and
modify the same income, expenses, budgets and savings — one user's spending
shows up in everyone's totals.

---

## 1. How it was diagnosed

The real program was driven with a scripted two-user fixture
(`ali` and `siti`, each with their own records) in a temp directory, over the
actual `hackathon.Hackathon` console app, testing every screen:

| Test | Result |
|---|---|
| Siti's income view shows Ali's records? | ❌ No — correctly hidden |
| Siti's report totals include Ali's money? | ❌ No — RM240 = only her RM40+RM200 |
| Ali's budget "spent" changes when Siti spends? | ❌ No — stayed RM15 while Siti's showed RM50 |
| Siti sees Ali's savings goals? | ❌ No — "(no savings goals yet)" |
| AHelper tips mix users' expenses? | ❌ No — 100% Food (her own only) |

**Conclusion: the Java console app isolates users correctly.**

## 2. Root cause — the frontend demo layer

`frontend/js/mock-data.js` contains **no owner fields at all**. The whole
demo dataset is one global pool shared by every logged-in account, and the
mock API functions in `frontend/js/api.js` (`listIncome`, `createExpense`,
budgets, savings, dashboard, reports) never filter by the session user.

So in the browser:
- Any account sees the same demo income/expenses/budgets/savings as every
  other account.
- One user adding an expense or budget changes everyone's dashboard.

This is a **mock-mode-only bug**. The Java backend (once connected) filters
by owner and will isolate correctly — see `CODING_STANDARDS.md` hard rule 2,
and `FinanceManager.getMyIncomes()/getMyExpenses()/getMyBudgets()/getMyGoals()`,
all verified working.

## 3. What to do

### Fix A — mock-mode per-user data (do now, if demos happen before integration)

Scope the demo dataset per username so each account gets its own data:

1. In `frontend/js/api.js`, key the mock DB by the logged-in username:
   - Change `ensureDb()` from a single `db` object to a map:
     `mockDb[sessionUsername]`, seeded fresh from `MOCK_DATA` per user.
   - Every mock function reads/writes `ensureDb()[currentUser()]` instead of
     `ensureDb()`.
   - Reset the user's pool on logout (or keep it per-session — demo choice).
2. No changes to `mock-data.js`, `app.js`, `charts.js`, or `index.html`.
3. Test: log in as `ali`, add an expense; log out; log in as `admin` — the
   expense must not appear, and totals must differ.

### Fix B — real fix arrives with integration (automatic, no code needed)

When Member 4 connects the Java backend (`mode: "live"`), all data comes
from the server, which filters by `owner == session.username`
(`docs/AUTHENTICATION_INTEGRATION.md`). The frontend renders whatever the
server returns, so per-user isolation works with **zero frontend changes**.
The mock fix is only needed to make demos look right before that lands.

## 4. Related note for Member 4

When implementing the server, use the existing owner-filtered accessors
(`getMyIncomes()` etc.) in every `/api/income`, `/api/expenses`,
`/api/budgets`, `/api/savings`, `/api/dashboard`, `/api/reports`,
`/api/alerts` handler. Do **not** return the raw manager arrays — that
would reintroduce this bug in live mode. Admin users may see all, matching
the console admin menu.
