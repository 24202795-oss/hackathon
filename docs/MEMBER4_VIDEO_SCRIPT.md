# Member 4 — Video Presentation Script

**Your module:** Java web server, API endpoints, AI API integration, final
system integration.
**Total speaking time:** ~90 seconds. Your segment closes the video and must
show the thing the template demands most: **"the frontend connects to the
Java backend"** — and you have the strongest evidence in the group: the
system runs live on Render.

---

## 1. The architecture — one server, two jobs (~25s)

**Show on screen:** `src/hackathon/web/WebServer.java` — `main` (line 29)
and the route dispatch (~line 70). Optionally the architecture diagram from
`docs/MEMBER4_GUIDE.md` line 9.

> "I integrated everything. The whole system runs on one Java HTTP server —
> the JDK's built-in `HttpServer`, no external web framework. It serves the
> website files *and* the API on the same port, so there's no CORS problem.
> The flow is: browser sends a request → my WebServer authenticates the
> session → FinanceService validates it against the team's finance engine →
> the response comes back as JSON. The team's existing classes —
> FinanceManager, UserStore, FileManager — are all reused unchanged behind
> it."

## 2. The API + persistence (~25s)

**Show on screen:** `src/hackathon/web/FinanceService.java` — `write`
(line 89) and `dashboard` (line 181); then `WebStore.save` (~line 78).

> "The API implements the contract in `API_CONTRACT.md`: authentication,
> income, expenses, budgets, savings, reports, alerts and categories —
> GET to read, POST to create, PUT to update, DELETE to remove. Every
> response is filtered by the session owner, so users only ever see their
> own money — same rule as the console app. Persistence: the first run
> imports the team's original `.txt` files, then everything is saved to a
> text-file snapshot — written through a temp file and an atomic move, so a
> crash can never corrupt it. A corrupted file makes the server refuse to
> start rather than overwrite your data."

**Demo option (required by the video spec):** restart the server on camera
and show records survive.

## 3. Security (~15s)

**Show on screen:** `src/hackathon/web/PasswordSecurity.java` (PBKDF2 line ~19)
and `Sessions.java` (`SecureRandom` token, line ~28).

> "Security is real, not decorative: passwords are salted PBKDF2 hashes —
> legacy plaintext fixtures upgrade automatically on first login — session
> tokens come from a cryptographically secure random generator, logins are
> rate-limited, and the AI key lives only in server environment variables.
> Other users' record IDs return 404 even though the record exists."

## 4. AI advisor — hybrid (~15s)

**Show on screen:** `src/hackathon/web/Advisor.java` — `ask` (line 27),
the fallback method. Then live: AI Advisor page on the deployed site.

> "The AI feature: the server computes the student's financial summary and
> sends it with the question to OpenAI — server-side only, the key never
> reaches the browser, and the prompt treats user input as untrusted data.
> If no key is configured, or the provider fails, it falls back to the
> team's rule-based AHelper expert system — same engine as the console —
> and the answer is labelled with which engine produced it. So the advisor
> works everywhere, and it never fakes an AI answer."

**Demo option:** ask the advisor a question on the live site
(https://smartspend-x1sk.onrender.com) — rules-based answer if no key is set.

## 5. Closing the whole video (~10s)

> "The result: a deployed, integrated system — Java backend, text-file
> persistence, custom exceptions, plain arrays — connected to a real web
> GUI, running at smartspend-x1sk.onrender.com. Every requirement on our
> checklist is demonstrated in this video. Thank you."

---

## If the lecturer asks follow-ups — quick answers

| Likely question | Your answer |
|---|---|
| Why the JDK HttpServer and not Spring? | Course constraints: plain Java, no heavyweight frameworks. `com.sun.net.httpserver` is built into the JDK — zero dependencies for the server itself; only JSON serialisation (Gson) is external. |
| Why Gson if Collections are banned? | The ban is on storing *objects* in `java.util.*` collections. Domain records are stored in the team's plain arrays; Gson is only the wire format for API responses. |
| How do you prevent race conditions? | Finance requests are serialised on a data lock because the team's `FinanceManager` has a mutable `currentOwner`; AI network calls run outside the lock so they can't block saves. |
| What happens if the JSON data file is corrupted? | The server refuses to start and never overwrites it — fail-safe, not fail-destructive. |
| Why does the AI answer sometimes come from "rules"? | Hybrid design: no key configured or provider failure → the labelled rule-based fallback (AHelper). Never a fake canned "AI" answer. |
| Where is this deployed? | Render (Docker, `render.yaml`), free tier — it sleeps after inactivity, so first load takes ~30–60 seconds. |

## Pre-recording checklist

- [ ] Confirm the Render deployment is running the **latest commit** (Manual Deploy if unsure) and the AI page shows rule-based answers, not the 503 error
- [ ] Wake the site once before recording (free tier sleep)
- [ ] `mvn -v` works locally; `scripts/run-web.ps1` boots for the restart-persistence demo
- [ ] `WebServer.java`, `FinanceService.java`, `WebStore.java`, `Advisor.java`, `PasswordSecurity.java` open in the IDE
- [ ] `API_CONTRACT.md` open for the endpoint-overview cut-in
- [ ] You are the last speaker — end with the closing line above
