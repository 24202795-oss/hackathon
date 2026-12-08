# SmartSpend — Authentication Integration Guide (for Member 4)

## What the frontend now has

The frontend includes a complete authentication interface:

- **Login page** (tabbed with Register on one screen) — shown automatically when no session exists; all app pages are protected behind it.
- **Registration page** — full name, username, password, confirm-password; duplicate-username and mismatch errors displayed.
- **Show/hide password** toggles on both forms.
- **Logout button** in the topbar.
- **User profile chip** — avatar initials, full name, role (Student / Administrator, from the backend's `user`/`admin` roles).
- **Session handling** — the session object (username, fullName, role, token) is kept in `sessionStorage`; it survives page reloads but ends when the tab closes. Only the token/session is stored — never passwords, never financial data.
- **401 handling** — in live mode, any `401` response clears the session and returns the user to the login screen.
- **Authorization header** — once logged in, every API request carries `Authorization: Bearer <token>`.

## Frontend ↔ Java mapping (backend is a console app today)

The existing Java code already has everything the auth endpoints need — Member 4 only needs to expose them over HTTP:

| Frontend call | Java method to wrap (already exists) | Notes |
|---|---|---|
| `POST /api/auth/login` `{username, password}` | `UserStore.findUser(username)` + `User.login(password)` | Returns `{username, fullName, role, token}` or `401`. `role` = `"admin"` if `users[i] instanceof Admin`, else `"user"` |
| `POST /api/auth/register` `{username, password, fullName}` | `UserStore.register(username, password, fullName, false)` | `409`-style error if username taken; newly registered users get role `"user"`. *(2026-12-08: `WebServer` currently also accepts `role: "admin"` on this endpoint from authenticated admins — if kept, restrict it to admin sessions only; self-registration must stay role `"user"`.)* |
| `POST /api/auth/logout` | (no server state needed if tokens are stateless) | Return `204` |
| `GET /api/auth/me` | `UserStore.findUser()` + the session token | Returns the current user's `{username, fullName, role}` |

**Proposed session response (both login and register):**

```json
{ "username": "ali", "fullName": "Ali bin Ahmad", "role": "user", "token": "<server-generated>" }
```

**Proposed error format (consistent with the rest of the API):**

```json
{ "error": { "code": "INVALID_PASSWORD", "message": "Incorrect password. Please try again." } }
```

The demo accounts that `UserStore.loadUsers()` creates when `users.txt` is absent (`ali/1234`, `admin/admin`) match the mock accounts the frontend uses in demo mode, so the UI behaviour is identical before and after integration.

## Per-user data isolation

`Transaction.getOwner()` already exists in the backend. Once authenticated, Member 4 should filter all `/api/income`, `/api/expenses`, `/api/budgets`, `/api/savings`, `/api/alerts`, `/api/dashboard`, `/api/reports` responses to `owner == session.username`. **Admins are blocked from the finance endpoints** (403, same rule as `Menu.isNormalUser()` in the console) and may use only `/api/meta`, `/api/categories`, `/api/users` and auth endpoints — consistent with the 2026-11-29 decision above where admins land on and stay on the Admin Panel. The frontend requires **no changes** for this — it simply renders whatever the server returns for the logged-in user. *(Updated 2026-12-08: this replaces the earlier "admins may see all" wording, which conflicted with the decision; `WebServer.java` already implements the stricter rule.)*

## Mock mode vs live mode

- Mock mode simulates the exact same session shape and error messages in memory (accounts `ali/1234`, `admin/admin`; new registrations are held in memory only and reset on reload).
- The yellow "Demo data — not live" chip remains visible in mock mode.
- Switching to live mode (`api.js` → `mode: "live"`) moves auth to the real endpoints automatically; no UI code changes.

## Update: role-based interface (round 3)

The frontend now renders **two role-specific experiences**, matching the Java console app exactly:

| Frontend | Java counterpart |
|---|---|
| Normal user: Dashboard, Income, Expenses, Budgets, Savings, Reports, Alerts, AI Advisor (unchanged) | `Menu.isNormalUser()` — admins are blocked from personal finance actions |
| Admin: **Admin Panel** only — overview counts, expense category add/list, registered-user list, register-user form | `Menu.adminMenu()` — add/view categories (`FinanceManager.addCategory`, `getCategories`), view users + register (`UserStore.displayAll`, `register`) |
| Nav visibility: finance links hidden for admins; Admin Panel link hidden for users | Role comes from the login session (`role: "admin"` when `instanceof Admin`) |
| URL guards: `#/admin` requires admin; finance pages redirect admins to the panel | Same intent as the console guards |

> **Decision (2026-11-29):** `docs/project-plan.md`'s roles table says admins
> may "View dashboard: Yes", which conflicts with this table's stricter
> redirect. **This table wins** — admins land on and stay on the Admin Panel,
> mirroring `Menu.isNormalUser()` in the console app. Change both docs
> together if the team revisits this.

**Additional live endpoints needed from Member 4** (frontend calls exist, mock implementations in place):

- `GET /api/categories` → category list (`FinanceManager.getCategories()`)
- `POST /api/categories` `{ "name": "..." }` → `FinanceManager.addCategory(name)` (reject duplicates)
- `GET /api/users` → registered users (`username`, `fullName`, `role`) — admin only

Note: mock admin features (categories/users) are demonstration data in memory only. Mock authentication is **not** real Java authentication — all verification happens in Java only after Member 4's HTTP layer exists.
