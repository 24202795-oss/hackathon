#!/usr/bin/env bash
# Smoke test for the SmartSpend console app.
# Builds the fixture, drives the real app with scripted input, and asserts
# that every custom exception is caught with its friendly message plus a
# positive path per module. Exit 0 = pass, 1 = fail.
#
# Usage:  bash scripts/smoke-test.sh            (from repo root, or anywhere)
# This is the CODING_STANDARDS.md "smoke-run one scripted session" check,
# executable. CI runs it after javac.
set -eu

REPO_ROOT="$(cd "$(dirname "${BASH_SOURCE[0]}")/.." && pwd)"
SRC_DIR="$REPO_ROOT/src"
WORK="$(mktemp -d)"
CP="$SRC_DIR"
PASS=0
FAIL=0

cleanup() { rm -rf "$WORK"; }
trap cleanup EXIT

run_app() {  # run_app <<input>  — runs the app in the fixture dir
  (cd "$WORK" && java -cp "$CP" hackathon.Hackathon)
}

expect() {   # expect <label> <output> <pattern-to-grep>
  local label="$1" output="$2" pattern="$3"
  if echo "$output" | grep -qE "$pattern"; then
    PASS=$((PASS+1)); echo "  ok   $label"
  else
    FAIL=$((FAIL+1)); echo "  FAIL $label  (expected pattern: $pattern)"
  fi
}

# ---------- fixture: two users, two categories, one ali income ----------
printf "ali|1234|Ali bin Ahmad|user\nsiti|2222|Siti binti Ali|user\nadmin|admin|System Administrator|admin\n" > "$WORK/users.txt"
printf "Food\nTransport\n" > "$WORK/categories.txt"
printf "ali|28/11/2027|Pocket money|50.0|Aunt\n" > "$WORK/income.txt"
: > "$WORK/expenses.txt"; : > "$WORK/budgets.txt"; : > "$WORK/savings.txt"

echo "== building fixture and compiling =="
javac -d "$WORK/classes" "$SRC_DIR"/hackathon/*.java || { echo "COMPILE FAILED"; exit 1; }
CP="$WORK/classes"

echo "== custom exceptions =="
out=$(run_app <<'IN'
1
ali
1234
2
1
05/12/2026
Bad income
0.0
Nobody
6
3
1
05/12/2026
Bad expense
0.0
NoCat
6
3
1
05/12/2026
Bad cat expense
5.0
NoCat
6
10
IN
)
expect "InvalidAmountException (income)"   "$out" "Cannot add income: Amount must be greater than RM0!"
expect "InvalidAmountException (expense)"  "$out" "Cannot add expense: Amount must be greater than RM0!"
expect "CategoryNotFoundException"         "$out" 'Category "NoCat" does not exist!'

out=$(run_app <<'IN'
1
ali
1234
2
4
Ghost
50.0
5
99
6
10
IN
)
expect "RecordNotFoundException (update)"   "$out" 'No income from "Ghost" found!'
expect "RecordNotFoundException (delete)"   "$out" "Income record 98 does not exist!"

out=$(run_app <<'IN'
2
ali
Ali again
pw
1234
user
3
IN
)
expect "DuplicateUsernameException"         "$out" 'Username "ali" is already taken!'

out=$(run_app <<'IN'
1
ali
1234
4
1
Food
0.0
4
10
IN
)
expect "InvalidAmountException (budget)"    "$out" "Monthly limit must be greater than RM0!"

out=$(run_app <<'IN'
1
ali
1234
5
1
Fund
100.0
1
Fund
0.0
3
Fund
0.0
3
Nope
10.0
3
Fund
9999.0
3
Fund
50.0
5
10
IN
)
expect "InvalidAmountException (goal target)" "$out" "Target amount must be greater than RM0!"
expect "InvalidAmountException (goal save)"   "$out" "Amount to save must be greater than RM0!"
expect "RecordNotFoundException (goal)"       "$out" 'Goal "Nope" not found!'
expect "over-target rejection"                "$out" "Saved amount cannot exceed the target"
expect "valid goal deposit works"             "$out" "Savings added!"

out=$(run_app <<'IN'
1
admin
admin
8
1
Food
5
8
1
Travel
5
10
IN
)
expect "DuplicateCategoryException"          "$out" 'Category "Food" already exists!'
expect "valid category add works"            "$out" "Category added!"

echo "== owner isolation (per-user money) =="
out=$(run_app <<'IN'
1
siti
2222
2
2
6
10
IN
)
if echo "$out" | grep -q "Pocket money"; then
  FAIL=$((FAIL+1)); echo "  FAIL siti sees ali's income (isolation broken)"
else
  PASS=$((PASS+1)); echo "  ok   siti does not see ali's income"
fi

echo "== file persistence =="
grep -q "^ali|28/11/2027|Pocket money|50.0|Aunt$" "$WORK/income.txt" \
  && { PASS=$((PASS+1)); echo "  ok   income.txt keeps owner-first format"; } \
  || { FAIL=$((FAIL+1)); echo "  FAIL income.txt format"; }

echo
echo "smoke-test: $PASS passed, $FAIL failed"
[ "$FAIL" -eq 0 ]
