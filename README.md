# SmartSpend 💰

## Prerequisites (check first)

- **JDK 17+** (`java -version`) — both console and web.
- **Maven** (`mvn -v`) — required to build/run the web server (`scripts/run-web.ps1|.sh`); the console app needs only the JDK. If `mvn` is not found, that is why the web build fails.
- Node.js (optional, local only) — CI runs the JS syntax checks.

## Integrated Java website — Member 4

The website is now connected to a Java HTTP API, saved text-file records,
the existing student/admin account model and a server-side AI advisor.

**Beginner instructions: [Member 4 guide](docs/MEMBER4_GUIDE.md).**

- Windows: `powershell -ExecutionPolicy Bypass -File scripts/run-web.ps1`
- macOS/Linux: `bash scripts/run-web.sh`
- Open **http://localhost:8080**. Requires JDK 17+ and Maven.
- In Replit, open the SmartSpend preview.
- Use sample accounts only for coursework, never real financial information.

The older static frontend preview instructions below describe the original
pre-integration setup. **The default is now live mode**: opening `index.html`
alone or using the old static `serve.ps1` is no longer sufficient.
Use the Java startup script above so the website and `/api` share one server.

Personal finance manager for Malaysian university students (MYR).
**WIX1002 Fundamentals of Programming · ILMUcode Hackathon · Track 8 — Fintech & Personal Finance · SDG 12**

> Track income, expenses, budgets and savings goals, understand spending habits and practise responsible consumption.

## Quick start (frontend)

```powershell
# Windows: serve the frontend at http://localhost:8090
powershell -ExecutionPolicy Bypass -File serve.ps1
```

or any static server from `frontend/` (`python -m http.server 8080` / `npx serve .`), then open the printed URL. The app currently runs on clearly-labelled **demo data** until the Java backend is connected (one-line switch in `frontend/js/api.js`).

## Team modules

| Member | Module |
|---|---|
| 1 | Financial / budget / savings calculations & analysis (Java) |
| 2 | Transaction management, arrays+counters, inheritance & polymorphism, custom exceptions, text-file storage (Java) |
| 3 | **Frontend: UI/UX, dashboard, forms, charts, navigation, responsive design, testing** ← this repository part |
| 4 | Java web server, API endpoints, AI API integration, final system integration |

## Documentation (in `docs/`)

- `MEMBER4_GUIDE.md` — how the integrated website works and how to run/demo it
- `FRONTEND_README.md` — run instructions & file structure
- `API_CONTRACT.md` — endpoints, JSON shapes, sen/ISO-date conventions (now implemented)
- `INTEGRATION_GUIDE.md` — integration history for Member 4
- `FEATURE_CHECKLIST.md` — what's done, what awaits backend
- `TESTING_REPORT.md` — tests performed, bugs fixed, limitations
- `FRONTEND_CODE_EXPLANATION.md` — beginner-friendly + 中文 explanation, lecturer Q&A, report draft, presentation script

## University requirements respected

Backend in Java · all calculations in Java · plain arrays + counters · inheritance & polymorphism · custom exceptions · text-file persistence · GUI (this web frontend) · AI feature via backend · frontend ↔ backend communication. The frontend computes nothing financial itself and stores nothing permanently in the browser.

## Status

✅ Frontend complete and browser-tested·
