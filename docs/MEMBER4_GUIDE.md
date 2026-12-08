# Member 4 — run, understand and demonstrate your work

## What was added

Your teammates' Java models and existing HTML/CSS/JavaScript website are retained.
Your part connects them:

**Browser → HTTP request → Java WebServer → FinanceService → FinanceManager / WebStore → JSON response → Browser**

For the advisor:

**Browser question → authenticated Java endpoint → server-computed summary → OpenAI → Java → answer on screen**

No AI key is sent to the browser. The advisor is educational, not professional financial advice.

## Try it in Replit

Open the SmartSpend preview. The login screen should say **Live Java backend**.

- The original sample student is `ali` / `1234`.
- The original sample administrator is `admin` / `admin`.
- Register a new student to start with empty records.
- Student accounts manage their own income, expenses, budgets and savings.
- Administrators manage categories and accounts, not personal finances.

These are public coursework demo credentials, not accounts for real financial data.
The sample transactions are your team's original fixtures, not current bank information.
Only the sample student has those imported fixtures; new accounts are empty.

## Run on your own Windows computer

You need **JDK 17 or newer** and **Apache Maven** installed. JDK means Java
Development Kit, not just a Java browser extension. Open a terminal and check:

```powershell
java -version
javac -version
mvn -version
```

If a command is not recognized, install that tool and reopen the terminal.

1. Open the `smartspend` folder containing `pom.xml`.
2. Open a PowerShell terminal in that folder.
3. Run:

```powershell
powershell -ExecutionPolicy Bypass -File scripts/run-web.ps1
```

4. Keep the terminal open.
5. Open **http://localhost:8080** in your browser.
6. Press **Ctrl+C** in the terminal when you want to stop.

The execution-policy override applies to this command's process; it is not a
permanent system setting. Only run scripts you trust.

## Run on macOS or Linux

Install JDK 17+ and Maven, then from the `smartspend` folder:

```bash
bash scripts/run-web.sh
```

Open **http://localhost:8080**. Press **Ctrl+C** to stop.

The first run downloads Gson, the JSON parsing library, using Maven.
Subsequent runs can reuse downloaded dependencies. You do not need Node,
Python, React, a database, or a separate frontend server to run the app locally.
Python 3 is needed only for the optional automated API checks.

## What the important files do

| File under `smartspend/` | Plain-language purpose |
|---|---|
| `src/hackathon/web/WebServer.java` | Starts the Java server, serves the website and routes API requests |
| `src/hackathon/web/FinanceService.java` | Validates website inputs, calls the team's domain objects and calculates responses |
| `src/hackathon/web/WebStore.java` | Imports the original files once, then saves web records with stable IDs |
| `src/hackathon/web/Sessions.java` | Creates unpredictable login tokens, expires them and invalidates logout |
| `src/hackathon/web/Advisor.java` | Sends a safe, server-derived financial summary and question to OpenAI |
| `src/hackathon/web/Json.java` | Reads and validates JSON fields and creates escaped JSON responses |
| `src/hackathon/PasswordSecurity.java` | Hashes passwords rather than saving new passwords as readable text |
| `frontend/js/api.js` | Connects the existing website to `/api` in live mode |
| `pom.xml` | Tells Maven which Java version and JSON library the project needs |

The web adapter uses JDK infrastructure (`HttpServer`, `HttpClient`, threads),
Gson for JSON and the team's existing classes. The team's financial records
remain backed by plain arrays and counters in `FinanceManager`; JSON arrays
are used at the HTTP/storage boundary. Networking code is more advanced than
the original console exercises. Read it with the request flow above in mind.

## API means “the agreed way the website talks to Java”

Examples:

| Action | HTTP request |
|---|---|
| Log in | `POST /api/auth/login` |
| Load my income | `GET /api/income` |
| Add an expense | `POST /api/expenses` |
| Edit expense 7 | `PUT /api/expenses/7` |
| Delete expense 7 | `DELETE /api/expenses/7` |
| Load budgets | `GET /api/budgets` |
| Set monthly limit | `PUT /api/budgets/monthly-limit` |
| Load savings goals | `GET /api/savings` |
| Load monthly report | `GET /api/reports?month=2026-12` |
| Ask the advisor | `POST /api/advice` |

`GET` reads, `POST` creates/submits, `PUT` updates, `DELETE` removes.
The server responds with JSON, a structured text format JavaScript understands.
Money crosses the API in **integer sen**: RM12.50 is `1250`.
API dates use `YYYY-MM-DD`. The server uses Kuala Lumpur time for monthly totals.
Other users' record IDs return 404, even when that record exists for its owner.
See `API_CONTRACT.md` for field shapes and `AUTHENTICATION_INTEGRATION.md` for
the original team authentication design.

## Where saved records live

By default the startup scripts create a private **`.runtime`** folder:

- `users.txt`: accounts; new passwords use salted PBKDF2 hashes.
- `web-state.txt`: the canonical web app text-file snapshot.
- The old finance fixture files are copied in only if missing, for the first import.

`web-state.txt` is JSON-formatted UTF-8 text. It retains fields that the original
console format could not store: stable record IDs, categories/notes, essential/
recurring flags, savings dates, monthly limits and alert acknowledgements.
IDs never change just because a different record is deleted.

On the first run only, `FileManager` imports the original owner-first records.
For fields not present in the old format, imported income uses category `other`,
flags are false, and imported savings goals get a provisional date one year away.
Review imported goals and set the actual target date. The original fixtures are
not overwritten. Later web changes are saved in `web-state.txt`, **not synced
back to the console files**. Do not use console mode as a second web editor.

A save writes a temporary file and atomically replaces the snapshot. Failed
financial writes restore the in-memory snapshot and return an error instead
of reporting success. The server refuses to overwrite unreadable saved JSON.
The server serializes finance requests to avoid cross-user races in the
team's mutable `currentOwner` design. AI calls run outside that lock.

Server restart preserves saved records but signs users out. Sign in again.
Closing the browser does not erase saved records.

## AI setup

In this Replit project, OpenAI access is already configured through Replit AI
Integrations. No personal API key is needed here. Usage consumes Replit credits.
There is no AI call just from opening the dashboard: only sending a question
uses the AI service.

Outside Replit, the app reads `OPENAI_API_KEY` from the server's environment.
An optional `OPENAI_BASE_URL` selects an OpenAI-compatible provider. Do not put
keys in Java source, HTML, GitHub, screenshots, reports, or chat. Configure them
using your environment's secure secret facilities. The optional
`SMARTSPEND_AI_MODEL` environment variable overrides `gpt-5-mini`.

**No key configured? The advisor still answers.** Since December 2026, when
no AI key is set (or the provider fails), `/api/advice` falls back to the
team's rule-based `AHelper` expert system (spending analysis, budget
prediction, personalised tips — the same engine as the console app). The
answer is prefixed with "[Built-in rule-based advisor — no AI key is
configured on this server]" and the JSON response carries `"source"`:
`"ai"` (OpenAI) or `"rules"` (fallback). Ordinary finance features always
work; provider failures never produce a fake canned "AI" answer — they
produce clearly-labelled rule-based advice instead.

Only the signed-in student's server-computed totals, category amounts, budgets
and numerical savings progress/dates are sent, along with their question.
Password, token, username, full name, transaction descriptions and goal names
are excluded from the context. Do not type personal information into a question.
The server ignores financial context or owner names supplied by the browser.
There is a ten-second cooldown between advisor questions and a 75-second
provider timeout. Provider failures never produce a fake canned “AI” answer.

## A short demonstration for your lecturer

1. Register a student and show the empty dashboard.
2. Add RM500 income and RM12.50 food expense dated today.
3. Set a food budget, then show the recalculated budget and monthly report.
4. Create a savings goal and update the saved amount.
5. Sign out; sign in as a different student and show that the records are absent.
6. Sign back in and show that the original records remain.
7. Stop and restart the server, sign in again, and show persistence.
8. Ask “How can I save more this month?” and explain the Java-to-OpenAI request.
9. Sign in as admin, add a category, and show the account directory.

Suggested explanation:
“My part is the Java HTTP server and API. The website sends JSON requests.
Java checks the session and ownership, validates the data, and uses our finance
classes. Records are saved in text files. The AI endpoint sends only a financial
summary to OpenAI, and keeps its key on the server.”

## Automated checks

From the `smartspend` folder:

```bash
mvn -q compile dependency:copy-dependencies -DoutputDirectory=build/dependency
bash scripts/smoke-test.sh
python3 scripts/api-smoke-test.py
```

On Windows, `py scripts/api-smoke-test.py` may replace `python3`.
The Bash console test requires Git Bash or WSL on Windows.
The API script starts an isolated Java process with temporary files and checks
CRUD, validation, role/owner isolation, alerts, restart persistence and missing-AI
error handling. It never edits the app's records and does not make paid AI calls.
The live AI connection was checked separately. No automated browser test is
included in this first build.

## Coursework demo versus a public financial service

This is a **coursework integration**, not a production banking product.
Known sample credentials must not be used with private data or a public launch.
Limits deliberately follow the coursework arrays: 100 incomes, 100 expenses,
50 budgets, 50 goals, 50 categories and 50 accounts across the application.
Sessions are in memory and expire after eight hours or a restart.
There is no email verification, password-reset flow or bank integration.

Local text files persist across ordinary local restarts. A public cloud deployment
must separately provide durable storage and a single writer; do not assume its
filesystem preserves records across deployments or multiple instances.
Do not publish this as a place for real financial records without addressing
those storage, account and operational requirements.

## Deploying to Render (onrender.com)

This repository includes `Dockerfile`, `.dockerignore`, and `render.yaml` so you
can host both the website and Java API together as a single Render Web Service:

1. Push these files to GitHub.
2. In Render, click **New → Web Service** (or **New → Blueprint** to use `render.yaml`)
   and connect your GitHub repository.
3. Choose **Docker** as the runtime and select the branch containing Member 4's changes.
4. (Optional) Under **Environment Variables**, add `OPENAI_API_KEY` if you want
   the live AI advisor enabled on Render.
5. Click **Create Web Service**. Render automatically injects `PORT` and checks
   `/api/healthz`.

Once live, open your `https://<your-service>.onrender.com` URL — both the
frontend and `/api/*` backend run from that same link. On Render's free tier,
the server sleeps after inactivity and resets local text files on restart.
