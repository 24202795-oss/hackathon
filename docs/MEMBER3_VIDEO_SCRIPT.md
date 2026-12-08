# Member 3 — Video Presentation Script

**Your module:** Frontend — UI/UX, dashboard, forms, charts, navigation,
responsive design, testing.
**Total speaking time:** ~90 seconds. Your segment is the GUI requirement —
the template says "a console-only program is not accepted", so your part is
where the project earns its GUI marks. Point at the running **web app**
(https://smartspend-x1sk.onrender.com or localhost:8080), not the code,
for most of your segment.

---

## 1. The GUI + how it connects to Java (~25s)

**Show on screen:** the running web app — log in live as `ali / 1234`.

> "I built the entire frontend in HTML, CSS and vanilla JavaScript — no
> frameworks. This is the GUI the project requires, and it's fully connected
> to the Java backend: every value you see came over HTTP as JSON from our
> Java server. The frontend never computes any financial number itself — it
> only renders what Java calculates. Even the money is transmitted as
> integer sen — twelve fifty is twelve-fifty-zero — and converted to Ringgit
> only for display. Login uses Bearer-token sessions; there's a student
> role and an admin role, and the navigation changes by role."

## 2. Dashboard + hand-drawn charts (~25s)

**Show on screen:** the dashboard after login. Scroll slowly. Then briefly
open `frontend/js/charts.js` — `donut` (line 61), `hBars` (line 157),
`line` (line 183).

> "The dashboard shows four summary cards, a spending-breakdown donut, an
> income-versus-expenses view and a six-month trend line. All the charts
> are hand-written SVG — no chart library, zero external dependencies. The
> page loads with skeleton placeholders, fills with real data from
> `GET /api/dashboard`, and adapts to tablet and mobile widths with media
> queries."

## 3. Forms, validation, error handling (~20s)

**Show on screen:** Expenses → "Add expense" → submit with an empty amount,
then a valid one. Show the inline error, then the toast.

> "Every form does client-side validation with inline error messages, but
> Java is the authority — server validation errors come back as JSON with a
> code and message, and the form displays them too. Deletes ask for
> confirmation, actions show toast notifications, and empty states explain
> themselves instead of showing blank tables."

## 4. Testing + the AI page (~20s)

**Show on screen:** AI Advisor page → ask a question → show the answer.

> "I tested all eight pages in a real browser — every form, filter, role
> guard and error path — and documented it in the testing report. The AI
> Advisor page is a chat interface: your question goes to our Java server,
> which computes a summary of your figures and calls OpenAI server-side —
> your password never leaves the browser, and if no AI key is configured the
> server's built-in rule-based advisor answers instead. The page always
> tells you which engine answered."

## 5. Handover line (~5s)

> "Under the hood this all talks to [Member 4]'s Java HTTP server and the
> team's finance engine — I can hand over to them for how that side works."

---

## If the lecturer asks follow-ups — quick answers

| Likely question | Your answer |
|---|---|
| Why no framework (React etc.)? | Course scope: the code must be explainable at an introductory level. Vanilla JS also means zero dependencies — everything in the repo is ours. |
| How does the frontend know who is logged in? | sessionStorage holds only a session token and display name — no financial data. Every API request carries `Authorization: Bearer <token>`; a 401 returns the user to the login screen. |
| What stops a user opening another user's page? | Role-gated navigation plus server-side enforcement — the API itself rejects wrong-owner record IDs with 404 and admins with 403. The frontend guard is UX; the real security is in Java. |
| What is `guardSubmit`? | A wrapper that disables the submit button while a request is in flight — prevents double-submits creating duplicate records. |
| Where is mock mode still used? | `api.js` has a mock/demo mode with clearly-labelled per-user demo data, used for offline demos; live mode is one config switch. Demo accounts `ali/1234` and `admin/admin` match the backend fixtures. |

## Pre-recording checklist

- [ ] Site deployed and awake (visit once first — free tier sleeps; first load is slow)
- [ ] Logged-out browser (clean sessionStorage) so you can show the login screen
- [ ] `ali / 1234` and `admin / admin` ready; know which has data
- [ ] One test expense amount in mind for the validation demo
- [ ] Browser zoom ~110%, bookmarks bar hidden for clean screenshots
- [ ] `frontend/js/charts.js` open at the three chart functions for the code cut-in
