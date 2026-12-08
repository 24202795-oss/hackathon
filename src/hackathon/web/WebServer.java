package hackathon.web;

import com.google.gson.*;
import com.sun.net.httpserver.*;
import hackathon.*;
import java.io.*;
import java.net.*;
import java.nio.charset.StandardCharsets;
import java.nio.file.*;
import java.util.Locale;
import java.util.concurrent.*;

/**
 * Member 4 entry point. A JDK HTTP server serves both the original website and
 * /api routes, so local users need only ONE server, not Python/Node/CORS.
 * The synchronized data section is intentional: FinanceManager has a mutable
 * currentOwner and the original arrays are not thread-safe. AI networking is
 * outside that lock so it cannot block saves or switch another request's owner.
 */
public final class WebServer implements HttpHandler {
    private final Object dataLock = new Object();
    private final WebStore store;
    private final FinanceService finance;
    private final UserStore users = new UserStore();
    private final Sessions sessions = new Sessions();
    private final Advisor advisor = new Advisor();
    private final Path frontend;

    public static void main(String[] args) throws Exception {
        Path root = Path.of(env("SMARTSPEND_ROOT", ".")).toAbsolutePath().normalize();
        // Initialize only missing runtime fixtures. Never copy over saved user data.
        String[] names = {"users.txt", "categories.txt", "income.txt", "expenses.txt", "budgets.txt", "savings.txt"};
        for (String name : names) {
            Path target = Path.of(name);
            Path source = root.resolve(name);
            if (!Files.exists(target) && Files.exists(source)) Files.copy(source, target);
        }
        WebServer application = new WebServer(root.resolve("frontend"));
        int port = Integer.parseInt(env("PORT", "8080"));
        HttpServer server = HttpServer.create(new InetSocketAddress("0.0.0.0", port), 64);
        server.createContext("/", application);
        server.setExecutor(new ThreadPoolExecutor(4, 8, 60, TimeUnit.SECONDS,
                new ArrayBlockingQueue<Runnable>(64), new ThreadPoolExecutor.CallerRunsPolicy()));
        Runtime.getRuntime().addShutdownHook(new Thread(new Runnable() {
            public void run() { server.stop(2); }
        }));
        server.start();
        System.out.println("SmartSpend Java server ready at http://localhost:" + port);
        System.out.println("Data directory: " + Path.of(".").toAbsolutePath().normalize());
    }

    public WebServer(Path frontend) throws IOException {
        this.frontend = frontend.toAbsolutePath().normalize();
        users.loadUsers();
        store = new WebStore();
        finance = new FinanceService(store);
    }

    @Override
    public void handle(HttpExchange exchange) throws IOException {
        try {
            exchange.getResponseHeaders().set("X-Content-Type-Options", "nosniff");
            exchange.getResponseHeaders().set("Referrer-Policy", "same-origin");
            exchange.getResponseHeaders().set("X-Frame-Options", "SAMEORIGIN");
            String path = exchange.getRequestURI().getPath();
            if (!path.startsWith("/api/")) { serveStatic(exchange); return; }
            exchange.getResponseHeaders().set("Cache-Control", "no-store");
            String method = exchange.getRequestMethod();
            if (!method.equals("GET") && !method.equals("HEAD")) checkOrigin(exchange);
            if (path.equals("/api/healthz") && method.equals("GET")) {
                send(exchange, 200, Json.object("status", "ok", "backend", "Java", "storage", "text-files"));
                return;
            }
            JsonObject body = readBody(exchange);
            JsonElement answer;
            int status = 200;
            Sessions.Entry session;
            JsonObject adviceContext = null;
            FinanceManager adviceManager = null;
            String question = null;
            synchronized (dataLock) {
                session = sessions.find(exchange.getRequestHeaders().getFirst("Authorization"));
                if (path.equals("/api/auth/login") && method.equals("POST")) {
                    answer = login(body);
                } else if (path.equals("/api/auth/register") && method.equals("POST")) {
                    answer = register(body, session);
                    status = 201;
                } else {
                    requireSession(session);
                    String owner = session.user.getUsername();
                    if (session.user instanceof Admin && !path.startsWith("/api/auth/")
                            && !path.equals("/api/meta") && !path.equals("/api/categories")
                            && !path.equals("/api/users"))
                        throw new ApiException(403, "STUDENT_REQUIRED",
                                "Administrators manage users and categories. Use a student account for personal finances.");
                    if (path.equals("/api/advice") && method.equals("POST")) {
                        // Ignore the browser's context/owner; financial data comes ONLY from this session.
                        question = Json.required(body, "question");
                        adviceContext = finance.adviceContext(owner);
                        // Rebuilt manager for the rule-based fallback (used when no AI key is configured).
                        adviceManager = store.manager(owner);
                        sessions.beginAdvice(session);
                        answer = null;
                    } else {
                        JsonObject before = store.copy();
                        try {
                            answer = dispatch(method, path, query(exchange), body, session);
                            if (!method.equals("GET") && !method.equals("HEAD")) store.save();
                        } catch (IOException | RuntimeException e) {
                            store.restore(before);
                            throw e;
                        }
                        if (method.equals("DELETE") || path.equals("/api/auth/logout")
                                || path.equals("/api/alerts/read-all")) status = 204;
                        else if (method.equals("POST")) status = 201;
                    }
                }
            }
            if (adviceContext != null) {
                try { answer = advisor.ask(question, adviceContext, adviceManager); }
                finally { sessions.endAdvice(session); }
                status = 200;
            }
            send(exchange, status, answer);
        } catch (ApiException e) {
            send(exchange, e.status, Json.object("error", Json.object("code", e.code, "message", e.getMessage())));
        } catch (JsonParseException | IllegalArgumentException e) {
            send(exchange, 400, Json.object("error", Json.object("code", "INVALID_REQUEST", "message", "The request is not valid JSON or contains an invalid value.")));
        } catch (Exception e) {
            // Do not log bodies, tokens, questions or provider errors containing credentials.
            System.err.println("Request failed: " + e.getClass().getSimpleName());
            send(exchange, 500, Json.object("error", Json.object("code", "SERVER_ERROR",
                    "message", "The server could not complete the operation. No successful save was confirmed.")));
        } finally {
            exchange.close();
        }
    }

    private JsonElement dispatch(String method, String path, JsonObject query, JsonObject body, Sessions.Entry session) {
        String owner = session.user.getUsername();
        if (path.equals("/api/auth/me") && method.equals("GET")) return publicUser(session.user);
        if (path.equals("/api/auth/logout") && method.equals("POST")) { sessions.logout(session); return null; }
        if (path.equals("/api/meta") && method.equals("GET")) return finance.meta();
        if (path.equals("/api/dashboard") && method.equals("GET")) return finance.dashboard(owner);
        if (path.equals("/api/reports") && method.equals("GET")) return finance.reports(owner, Json.text(query, "month", ""));
        if (path.equals("/api/alerts") && method.equals("GET")) return finance.alerts(owner);
        if (path.equals("/api/alerts/read-all") && method.equals("PUT")) { finance.readAlerts(owner); return null; }
        if (path.equals("/api/categories")) {
            if (method.equals("GET")) return finance.categories();
            if (method.equals("POST")) { requireAdmin(session); return finance.addCategory(body); }
        }
        if (path.equals("/api/users") && method.equals("GET")) {
            requireAdmin(session);
            JsonArray result = new JsonArray();
            for (int i = 0; i < users.getUserCount(); i++) result.add(publicUser(users.getUserAt(i)));
            return result;
        }
        if (path.equals("/api/budgets/monthly-limit") && method.equals("PUT")) {
            finance.monthlyLimit(owner, body);
            return finance.budgets(owner).get("monthly");
        }
        String[] parts = path.split("/");
        if (parts.length >= 3) {
            String kind = parts[2];
            boolean transaction = kind.equals("income") || kind.equals("expenses");
            if (transaction || kind.equals("budgets") || kind.equals("savings")) {
                if (parts.length == 3) {
                    if (method.equals("GET")) {
                        if (transaction) return finance.list(kind, owner, query);
                        if (kind.equals("budgets")) return finance.budgets(owner);
                        return finance.savings(owner);
                    }
                    if (method.equals("POST")) return finance.write(kind, owner, 0, body);
                } else if (parts.length == 4) {
                    int id;
                    try { id = Integer.parseInt(parts[3]); }
                    catch (NumberFormatException e) { throw Json.bad("Record ID must be an integer."); }
                    if (id <= 0) throw Json.bad("Record ID must be positive.");
                    if (method.equals("PUT")) return finance.write(kind, owner, id, body);
                    if (method.equals("DELETE") && !kind.equals("budgets")) { finance.delete(kind, owner, id); return null; }
                }
            }
        }
        throw new ApiException(404, "ENDPOINT_NOT_FOUND", "This API endpoint does not exist.");
    }

    private JsonObject login(JsonObject body) throws IOException {
        String username = Json.required(body, "username");
        String password = Json.required(body, "password");
        sessions.checkLoginRate(username.toLowerCase(Locale.ROOT));
        User user = users.findUser(username);
        if (user == null || !user.login(password))
            throw new ApiException(401, "INVALID_CREDENTIALS", "Incorrect username or password.");
        if (!user.getPassword().startsWith("pbkdf2$")) {
            String old = user.getPassword();
            user.setPassword(PasswordSecurity.hash(password));
            if (!users.saveUsers()) { user.setPassword(old); throw new IOException("Could not save password upgrade"); }
        }
        JsonObject result = publicUser(user);
        result.addProperty("token", sessions.issue(user).token);
        return result;
    }

    private JsonObject register(JsonObject body, Sessions.Entry actor) {
        String username = Json.required(body, "username");
        if (!username.matches("[A-Za-z0-9_-]{2,32}"))
            throw Json.bad("Username must be 2–32 letters, digits, underscores or hyphens.");
        sessions.checkLoginRate(username.toLowerCase(Locale.ROOT));
        String password = Json.required(body, "password");
        if (password.length() < 4 || password.length() > 128)
            throw Json.bad("Password must contain 4–128 characters for this coursework app.");
        String fullName = Json.required(body, "fullName");
        if (fullName.length() > 100) throw Json.bad("Full name is too long.");
        String role = Json.text(body, "role", "user");
        if (!role.equals("user") && !role.equals("admin")) throw Json.bad("Unknown role.");
        if (role.equals("admin")) requireAdmin(actor);
        if (users.findUser(username) != null)
            throw new ApiException(409, "USERNAME_TAKEN", "Username already taken. Please choose another.");
        if (users.getUserCount() >= 50) throw Json.bad("The coursework account limit (50) has been reached.");
        if (!users.register(username, password, fullName, role.equals("admin")))
            throw new ApiException(500, "USER_SAVE_FAILED", "The account could not be saved.");
        User user = users.findUser(username);
        JsonObject result = publicUser(user);
        if (actor == null || !(actor.user instanceof Admin)) result.addProperty("token", sessions.issue(user).token);
        return result;
    }

    private JsonObject publicUser(User user) {
        return Json.object("username", user.getUsername(), "fullName", user.getFullName(),
                "role", user instanceof Admin ? "admin" : "user");
    }

    private void requireSession(Sessions.Entry session) {
        if (session == null) throw new ApiException(401, "NOT_AUTHENTICATED", "Please sign in again.");
    }

    private void requireAdmin(Sessions.Entry session) {
        if (session == null || !(session.user instanceof Admin))
            throw new ApiException(403, "ADMIN_REQUIRED", "Only administrators can do this.");
    }

    private JsonObject readBody(HttpExchange exchange) throws IOException {
        String method = exchange.getRequestMethod();
        if (!method.equals("POST") && !method.equals("PUT") && !method.equals("PATCH")) return new JsonObject();
        byte[] bytes = exchange.getRequestBody().readNBytes(16385);
        if (bytes.length > 16384) throw new ApiException(413, "BODY_TOO_LARGE", "Request body is too large.");
        if (bytes.length == 0) return new JsonObject();
        String contentType = exchange.getRequestHeaders().getFirst("Content-Type");
        if (contentType == null || !contentType.toLowerCase(Locale.ROOT).startsWith("application/json"))
            throw new ApiException(415, "JSON_REQUIRED", "Use Content-Type: application/json.");
        JsonElement result = JsonParser.parseString(new String(bytes, StandardCharsets.UTF_8));
        if (!result.isJsonObject()) throw Json.bad("Send a JSON object.");
        return result.getAsJsonObject();
    }

    private JsonObject query(HttpExchange exchange) {
        JsonObject result = new JsonObject();
        String raw = exchange.getRequestURI().getRawQuery();
        if (raw != null) {
            for (String pair : raw.split("&")) {
                String[] parts = pair.split("=", 2);
                result.addProperty(URLDecoder.decode(parts[0], StandardCharsets.UTF_8),
                        parts.length == 1 ? "" : URLDecoder.decode(parts[1], StandardCharsets.UTF_8));
            }
        }
        return result;
    }

    private void checkOrigin(HttpExchange exchange) {
        // Browser requests are same-origin. No wildcard CORS and no cookies.
        String origin = exchange.getRequestHeaders().getFirst("Origin");
        if (origin == null) return; // CLI/API clients still need a valid bearer token.
        try {
            URI parsed = URI.create(origin);
            String host = exchange.getRequestHeaders().getFirst("Host");
            String forwarded = exchange.getRequestHeaders().getFirst("X-Forwarded-Host");
            String expected = forwarded != null ? forwarded.split(",")[0].trim() : host;
            if (!parsed.getRawAuthority().equalsIgnoreCase(expected))
                throw new IllegalArgumentException();
        } catch (RuntimeException e) {
            throw new ApiException(403, "ORIGIN_NOT_ALLOWED", "Use the website served with this API.");
        }
    }

    private void serveStatic(HttpExchange exchange) throws IOException {
        if (!exchange.getRequestMethod().equals("GET") && !exchange.getRequestMethod().equals("HEAD"))
            throw new ApiException(405, "METHOD_NOT_ALLOWED", "Method not allowed.");
        String request = exchange.getRequestURI().getPath();
        if (request.equals("/")) request = "/index.html";
        Path file = frontend.resolve(request.substring(1)).normalize();
        if (!file.startsWith(frontend) || !Files.isRegularFile(file) || !file.toRealPath().startsWith(frontend.toRealPath()))
            throw new ApiException(404, "NOT_FOUND", "File not found.");
        String name = file.getFileName().toString();
        String type = name.endsWith(".html") ? "text/html; charset=utf-8"
                : name.endsWith(".js") ? "application/javascript; charset=utf-8"
                : name.endsWith(".css") ? "text/css; charset=utf-8"
                : name.endsWith(".svg") ? "image/svg+xml" : Files.probeContentType(file);
        exchange.getResponseHeaders().set("Content-Type", type == null ? "application/octet-stream" : type);
        exchange.getResponseHeaders().set("Cache-Control", "no-cache");
        byte[] bytes = Files.readAllBytes(file);
        if (exchange.getRequestMethod().equals("HEAD")) { exchange.sendResponseHeaders(200, -1); return; }
        exchange.sendResponseHeaders(200, bytes.length);
        exchange.getResponseBody().write(bytes);
    }

    private void send(HttpExchange exchange, int status, JsonElement data) throws IOException {
        exchange.getResponseHeaders().set("Content-Type", "application/json; charset=utf-8");
        if (status == 204) { exchange.sendResponseHeaders(status, -1); return; }
        byte[] body = Json.GSON.toJson(data).getBytes(StandardCharsets.UTF_8);
        exchange.sendResponseHeaders(status, body.length);
        exchange.getResponseBody().write(body);
    }

    private static String env(String key, String fallback) {
        String value = System.getenv(key);
        return value == null || value.isBlank() ? fallback : value;
    }
}
