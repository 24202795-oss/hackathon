package hackathon.web;

import hackathon.User;
import java.security.SecureRandom;
import java.util.Base64;

/** Bounded, server-side sessions. Restarting the server deliberately signs everyone out. */
public final class Sessions {
    private final Entry[] entries = new Entry[256];
    private final SecureRandom random = new SecureRandom();
    private static final long LIFETIME = 8L * 60 * 60 * 1000;
    private final String[] loginNames = new String[100];
    private final long[] loginWindows = new long[100];
    private final int[] loginCounts = new int[100];

    public static final class Entry {
        public String token;
        public User user;
        public long expires;
        public long lastAdvice;
        public boolean advising;
    }

    public synchronized Entry issue(User user) {
        long now = System.currentTimeMillis();
        for (int i = 0; i < entries.length; i++) {
            if (entries[i] == null || entries[i].expires <= now) {
                byte[] token = new byte[32];
                random.nextBytes(token);
                Entry e = new Entry();
                e.token = Base64.getUrlEncoder().withoutPadding().encodeToString(token);
                e.user = user;
                e.expires = now + LIFETIME;
                entries[i] = e;
                return e;
            }
        }
        throw new ApiException(503, "SESSION_CAPACITY", "Too many active sessions. Please try again later.");
    }

    public synchronized Entry find(String header) {
        if (header == null || !header.startsWith("Bearer ")) return null;
        String token = header.substring(7);
        for (int i = 0; i < entries.length; i++) {
            Entry e = entries[i];
            if (e != null && e.token.equals(token)) {
                if (e.expires <= System.currentTimeMillis()) { entries[i] = null; return null; }
                return e;
            }
        }
        return null;
    }

    public synchronized void logout(Entry session) {
        for (int i = 0; i < entries.length; i++) if (entries[i] == session) entries[i] = null;
    }

    public synchronized void beginAdvice(Entry session) {
        long now = System.currentTimeMillis();
        for (Entry e : entries) {
            if (e != null && e.user.getUsername().equals(session.user.getUsername())
                    && (e.advising || now - e.lastAdvice < 10000))
                throw new ApiException(429, "ADVICE_RATE_LIMIT", "Please wait ten seconds between advice questions.");
        }
        session.advising = true;
        session.lastAdvice = now;
    }

    public synchronized void endAdvice(Entry session) { session.advising = false; }

    public synchronized void checkLoginRate(String username) {
        long now = System.currentTimeMillis();
        int free = -1;
        for (int i = 0; i < loginNames.length; i++) {
            if (loginNames[i] != null && loginNames[i].equals(username)) {
                if (now - loginWindows[i] > 60000) { loginCounts[i] = 0; loginWindows[i] = now; }
                if (++loginCounts[i] > 10) throw new ApiException(429, "LOGIN_RATE_LIMIT", "Too many attempts. Wait one minute.");
                return;
            }
            if (loginNames[i] == null || now - loginWindows[i] > 60000) free = i;
        }
        if (free < 0) throw new ApiException(429, "LOGIN_RATE_LIMIT", "Too many attempts. Wait one minute.");
        loginNames[free] = username;
        loginWindows[free] = now;
        loginCounts[free] = 1;
    }
}
