# Member 1 — Video Presentation Script

**Your module:** Financial / budget / savings calculations & analysis (Java).
**Total speaking time:** ~90 seconds. Your segment covers the *business
rules and calculations* — the plan's section 9.x rules live in your code,
so frame your part as "the numbers engine".

**Golden rule:** show the calculation running, not just the code. Every
section below has a live demo that takes 5 seconds.

---

## 1. Budget calculation engine — `Budget` (~25s)

**Show on screen:** `src/hackathon/Budget.java` — `getUsagePercent`
(line 70) and `getStatus` (line 79). Then live: Budget Management →
option 3 "Check Budget Status" on a budget that's over 80%.

> "I handled the financial calculations. The clearest example is the budget
> engine. `Budget` computes utilisation as spent divided by limit times a
> hundred, and `getStatus` turns that number into four states — within,
> approaching at seventy-five percent, reached, and exceeded. The menu and
> the alerts both call this one method, so the console and the web app show
> identical budget health. Nothing is stored: status is always *calculated
> on demand*, never cached — a lesson from an early bug where a stored value
> went stale. That's also a course requirement: calculated values must never
> sit in fields."

## 2. Budget backfill + owner-filtered totals (~25s)

**Show on screen:** `src/hackathon/FinanceManager.java` — `setBudget`
backfill loop (~line 454), `getTotalIncome` (line 578), `getBalance`
(line 600).

> "Two rules worth highlighting. First, when a user sets a budget *after*
> already spending, `setBudget` backfills — it walks their expenses for that
> category and pre-loads the spent amount, so the budget starts in sync
> instead of showing zero. Second, every total — income, expenses, balance —
> is computed through owner-filtered views: `getBalance` is simply income
> minus expenses, but both come from *my* records only. That per-user
> isolation is enforced everywhere, and our smoke test checks it every push."

**Demo option:** add two expenses, then set the budget — it already shows
the spent amount. Or: two users, show one dashboard total is not the other's.

## 3. Savings goal progress (~20s)

**Show on screen:** `src/hackathon/SavingsGoal.java` — `getRemaining`
(line 69) and the progress percent method. Then live: Savings → option 4
"Check Progress".

> "Savings goals are the same pattern: remaining is target minus saved,
> progress is saved over target, and the deposit path validates that saved
> can never go negative or exceed the target — that validation throws our
> custom `InvalidAmountException` with the remaining amount in the message."

**Demo option:** deposit past the target on camera — show the rejected
message.

## 4. Reports and report file (~15s)

**Show on screen:** `src/hackathon/ReportGenerator.java` — `showTotals`
(line 34) and `saveReportToFile` (line 135).

> "Reports reuse the same owner-filtered views — totals, category
> breakdown, ranking. `saveReportToFile` writes the full report to
> report.txt, which is also one of our generated-output requirements."

**Demo option (required by the video spec — "show the output files being
created"):** generate the report on camera, then open `report.txt`.

## 5. Handover line (~5s)

> "All of these calculations are what [Member 4]'s web server calls through
> the same `FinanceManager` — the numbers you see in the browser come from
> the exact methods I just showed."

---

## If the lecturer asks follow-ups — quick answers

| Likely question | Your answer |
|---|---|
| Why calculate status instead of storing it? | Stored values go stale when records change underneath them — this caused a real desync bug early on. Now every derived value (status, remaining, progress) is computed on demand. Documented in `CODING_STANDARDS.md`. |
| What is backfill? | When a budget is created after expenses exist, `setBudget` sums the user's existing expenses in that category so the budget's spent starts correct. Without it, a new budget would falsely look untouched. |
| Where do the web dashboard numbers come from? | `FinanceService.dashboard` calls the same `FinanceManager` getters; the web layer converts to integer sen for the API but the math is unchanged. |
| How are alerts decided? | Alert conditions come from the same budget status thresholds — at 80% a warning, at 100% exceeded — computed in Java, never in the browser. |
| Why is the balance owner-filtered? | The arrays hold all users' records (course constraint: shared plain arrays), so every sum filters by `getOwner().equals(currentOwner)` — unfiltered loops would leak other users' money. |

## Pre-recording checklist

- [ ] `javac` zero errors + `bash scripts/smoke-test.sh` 16/16 before recording
- [ ] Console app running with a budget above 80% pre-set for the status demo
- [ ] A savings goal near its target for the progress demo
- [ ] `report.txt` deleted beforehand so you can show it being *created*
- [ ] `FinanceManager.java`, `Budget.java`, `SavingsGoal.java`, `ReportGenerator.java` open in the IDE, fonts enlarged
