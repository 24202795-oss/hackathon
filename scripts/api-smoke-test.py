#!/usr/bin/env python3
"""HTTP integration checks in a temporary directory. Never changes the app's saved records.
Run after Maven compile: python3 scripts/api-smoke-test.py
No browser or paid AI requests are used. Python 3 standard library only.
"""
import datetime
import json
import os
import pathlib
import socket
import subprocess
import tempfile
import time
import urllib.error
import urllib.request

ROOT = pathlib.Path(__file__).resolve().parents[1]
COUNT = 0
TOKEN = None
SERVER = None


def check(condition, label):
    global COUNT
    if not condition:
        raise AssertionError(label)
    COUNT += 1
    print("  ok  " + label)


def request(method, path, body=None, token=None, expected=200, origin=None):
    data = None if body is None else json.dumps(body).encode()
    headers = {}
    if data is not None:
        headers["Content-Type"] = "application/json"
    if token:
        headers["Authorization"] = "Bearer " + token
    if origin:
        headers["Origin"] = origin
    req = urllib.request.Request(BASE + path, data=data, headers=headers, method=method)
    try:
        response = urllib.request.urlopen(req, timeout=10)
    except urllib.error.HTTPError as error:
        response = error
    raw = response.read()
    # Never include response tokens, account data or passwords in failure output.
    check(response.status == expected, method + " " + path + " -> " + str(expected))
    value = json.loads(raw) if raw else None
    if expected >= 400:
        check(isinstance(value.get("error", {}).get("message"), str), "Structured error response")
    return value


def start(work, log):
    env = os.environ.copy()
    env["SMARTSPEND_ROOT"] = str(ROOT)
    env["PORT"] = str(PORT)
    # Test failure behavior rather than make a paid provider call.
    for name in ("AI_INTEGRATIONS_OPENAI_BASE_URL", "AI_INTEGRATIONS_OPENAI_API_KEY",
                 "OPENAI_BASE_URL", "OPENAI_API_KEY"):
        env.pop(name, None)
    process = subprocess.Popen(
        ["java", "-cp", str(ROOT / "build/classes") + os.pathsep +
         str(ROOT / "build/dependency/*"), "hackathon.web.WebServer"],
        cwd=work, env=env, stdout=log, stderr=log,
    )
    for _ in range(100):
        if process.poll() is not None:
            raise RuntimeError("Test server exited before becoming ready.")
        try:
            with urllib.request.urlopen(BASE + "/api/healthz", timeout=0.2) as response:
                if response.status == 200:
                    return process
        except (OSError, urllib.error.URLError):
            pass
        time.sleep(0.1)
    process.terminate()
    raise RuntimeError("Test server did not start within ten seconds.")


with socket.socket() as sock:
    sock.bind(("127.0.0.1", 0))
    PORT = sock.getsockname()[1]
BASE = "http://127.0.0.1:" + str(PORT)
TODAY = datetime.date.today().isoformat()
MONTH = TODAY[:7]

with tempfile.TemporaryDirectory(prefix="smartspend-api-test-") as work:
    # Deliberate fake coursework accounts, never real user credentials.
    pathlib.Path(work, "users.txt").write_text(
        "ali|1234|Test Student|user\nsiti|2222|Second Student|user\n"
        "admin|admin|Test Administrator|admin\n", encoding="utf-8"
    )
    pathlib.Path(work, "categories.txt").write_text("food\ntransport\n", encoding="utf-8")
    for name in ("income.txt", "expenses.txt", "budgets.txt", "savings.txt"):
        pathlib.Path(work, name).write_text("", encoding="utf-8")
    with tempfile.TemporaryFile() as log:
        try:
            SERVER = start(work, log)
            request("GET", "/api/dashboard", expected=401)
            request("POST", "/api/auth/login", {"username": "ali", "password": "wrong"}, expected=401)
            ali = request("POST", "/api/auth/login", {"username": "ali", "password": "1234"})["token"]
            siti = request("POST", "/api/auth/login", {"username": "siti", "password": "2222"})["token"]
            admin = request("POST", "/api/auth/login", {"username": "admin", "password": "admin"})["token"]
            request("GET", "/api/auth/me", token=ali)
            request("GET", "/api/meta", token=ali)
            request("POST", "/api/auth/register",
                    {"username": "outsider", "password": "test1234", "fullName": "Test", "role": "admin"}, expected=403)
            new_user = request("POST", "/api/auth/register",
                    {"username": "newstudent", "password": "test1234", "fullName": "New Student"}, expected=201)
            empty = request("GET", "/api/dashboard", token=new_user["token"])
            check(empty["totals"]["balance"] == 0, "New account starts empty")
            request("POST", "/api/auth/register",
                    {"username": "newstudent", "password": "test1234", "fullName": "Duplicate"}, expected=409)
            check(request("GET", "/api/dashboard", token=ali)["totals"]["balance"] == 0, "No seeded money invented")
            income = {"source": "Allowance", "category": "allowance", "amount": 50000,
                      "date": TODAY, "recurring": True, "notes": "Test"}
            first = request("POST", "/api/income", income, ali, 201)
            second = request("POST", "/api/income", {**income, "source": "Part time", "amount": 10000}, ali, 201)
            first_id, second_id = first["id"], second["id"]
            check("owner" not in first, "Server ownership field is not exposed")
            request("PUT", "/api/income/" + str(first_id), {**income, "amount": 55000}, ali)
            check(request("GET", "/api/income?search=Allowance&month=" + MONTH, token=ali)[0]["amount"] == 55000,
                  "Search, month filter and income update work")
            check(len(request("GET", "/api/income", token=siti)) == 0, "Another student cannot list Ali's income")
            request("PUT", "/api/income/" + str(first_id), income, siti, 404)
            request("DELETE", "/api/income/" + str(first_id), token=siti, expected=404)
            request("POST", "/api/income", {**income, "amount": 0}, ali, 400)
            request("POST", "/api/income", {**income, "amount": 12.5}, ali, 400)
            request("POST", "/api/income", {**income, "date": "2026-02-30"}, ali, 400)
            request("POST", "/api/income", {**income, "owner": "siti"}, ali, 201)
            check(len(request("GET", "/api/income", token=siti)) == 0, "Forged owner field is ignored")
            expense = {"description": "Lunch", "category": "food", "amount": 1200,
                       "date": TODAY, "essential": True, "notes": ""}
            exp = request("POST", "/api/expenses", expense, ali, 201)
            exp_id = exp["id"]
            request("POST", "/api/expenses", {**expense, "category": "not-a-category"}, ali, 400)
            request("POST", "/api/budgets", {"category": "food", "limit": 1500}, ali, 201)
            request("PUT", "/api/budgets/monthly-limit", {"limit": 1500}, ali)
            budget = request("GET", "/api/budgets", token=ali)
            check(budget["monthly"]["spent"] == 1200 and budget["categories"][0]["status"] == "approaching",
                  "Monthly and category budgets include existing current-month expenses")
            budget_id = budget["categories"][0]["id"]
            request("PUT", "/api/budgets/" + str(budget_id), {"category": "food", "limit": 1800}, ali)
            request("PUT", "/api/budgets/" + str(budget_id), {"category": "food", "limit": 1800}, siti, 404)
            alerts = request("GET", "/api/alerts", token=ali)
            check(any(not a["read"] for a in alerts), "Java creates an unread budget alert")
            request("PUT", "/api/alerts/read-all", token=ali, expected=204)
            check(all(a["read"] for a in request("GET", "/api/alerts", token=ali)), "Alert acknowledgement is applied")
            request("PUT", "/api/expenses/" + str(exp_id), {**expense, "amount": 2000}, ali)
            check(request("GET", "/api/budgets", token=ali)["monthly"]["status"] == "exceeded",
                  "Editing an expense immediately recalculates budgets")
            check(any(not a["read"] for a in request("GET", "/api/alerts", token=ali)), "Changed spending creates unread alerts")
            check(request("GET", "/api/expenses?type=essential&category=food", token=ali)[0]["amount"] == 2000,
                  "Expense filters and edits work")
            goal = {"name": "Emergency fund", "target": 20000, "saved": 5000, "targetDate": "2027-12-31"}
            saved_goal = request("POST", "/api/savings", goal, ali, 201)
            goal_id = saved_goal["id"]
            check(saved_goal["progressPercent"] == 25, "Java computes savings progress")
            request("PUT", "/api/savings/" + str(goal_id), {**goal, "saved": 25000}, ali, 400)
            check(request("GET", "/api/savings", token=ali)[0]["saved"] == 5000,
                  "Rejected over-target save leaves records unchanged")
            request("PUT", "/api/savings/" + str(goal_id), {**goal, "saved": 10000}, ali)
            request("DELETE", "/api/savings/" + str(goal_id), token=siti, expected=404)
            report = request("GET", "/api/reports?month=" + MONTH, token=ali)
            check(report["totals"]["expenses"] == 2000 and report["essentialVsDiscretionary"]["essential"] == 2000,
                  "Reports use stored records and essential status")
            previous = (datetime.date.today().replace(day=1) - datetime.timedelta(days=1)).strftime("%Y-%m")
            historical = request("GET", "/api/reports?month=" + previous, token=ali)
            check(historical["trend"][-1]["month"] == previous, "Historical trend ends at selected month, not today")
            request("GET", "/api/users", token=ali, expected=403)
            request("POST", "/api/categories", {"name": "books"}, ali, 403)
            request("GET", "/api/dashboard", token=admin, expected=403)
            directory = request("GET", "/api/users", token=admin)
            check(all("password" not in account and "token" not in account for account in directory),
                  "Admin directory exposes no password or token")
            request("POST", "/api/categories", {"name": "books"}, admin, 201)
            request("POST", "/api/categories", {"name": "books"}, admin, 409)
            request("POST", "/api/auth/register",
                    {"username": "secondadmin", "password": "test1234", "fullName": "Second Admin", "role": "admin"},
                    admin, 201)
            advice = request("POST", "/api/advice", {"question": "Help me budget"}, ali)
            # No AI key is configured in this test environment (all AI env vars
            # are popped in start()), so the server must fall back to the
            # rule-based AHelper advisor: 200 with source "rules" — the
            # advisor always answers, provider or not.
            check(advice.get("source") == "rules" and "Built-in rule-based advisor" in advice.get("answer", ""),
                  "Advice without AI key falls back to rule-based advisor")
            request("POST", "/api/income", income, ali, 403, origin="https://untrusted.example")
            request("GET", "/api/unknown-route", token=ali, expected=404)
            dashboard = request("GET", "/api/dashboard", token=ali)
            check(dashboard["totals"]["income"] == 115000 and dashboard["totals"]["balance"] == 113000,
                  "Java totals are accurate in integer sen")
            check(dashboard["demo"] is False, "Live dashboard is not labelled as demo data")
            request("DELETE", "/api/income/" + str(first_id), token=ali, expected=204)
            check(any(r["id"] == second_id for r in request("GET", "/api/income", token=ali)),
                  "Deleting a record does not renumber another record")
            check("pbkdf2$" in pathlib.Path(work, "users.txt").read_text(), "Successful login upgrades legacy password storage")
            SERVER.terminate()
            SERVER.wait(timeout=5)
            SERVER = start(work, log)
            request("GET", "/api/dashboard", token=ali, expected=401)
            ali = request("POST", "/api/auth/login", {"username": "ali", "password": "1234"})["token"]
            check(request("GET", "/api/savings", token=ali)[0]["targetDate"] == "2027-12-31",
                  "Savings values and target date survive a server restart")
            check(request("GET", "/api/budgets", token=ali)["monthly"]["limit"] == 1500,
                  "Monthly limit survives a server restart")
            check(any(r["id"] == second_id for r in request("GET", "/api/income", token=ali)),
                  "Stable transaction ID survives a server restart")
            request("DELETE", "/api/expenses/" + str(exp_id), token=ali, expected=204)
            check(request("GET", "/api/budgets", token=ali)["monthly"]["spent"] == 0,
                  "Deleting an expense recalculates budget spending")
            request("DELETE", "/api/savings/" + str(goal_id), token=ali, expected=204)
            request("POST", "/api/auth/logout", token=ali, expected=204)
            request("GET", "/api/auth/me", token=ali, expected=401)
            print("\nAPI integration checks passed:", COUNT)
        finally:
            if SERVER is not None and SERVER.poll() is None:
                SERVER.terminate()
                SERVER.wait(timeout=5)
