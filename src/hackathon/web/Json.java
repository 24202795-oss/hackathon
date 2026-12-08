package hackathon.web;

import com.google.gson.*;

/** Small JSON boundary helpers; Gson handles escaping and parsing, not hand-built JSON. */
public final class Json {
    public static final Gson GSON = new GsonBuilder().setPrettyPrinting().create();

    private Json() {}

    public static JsonObject object(Object... pairs) {
        JsonObject o = new JsonObject();
        for (int i = 0; i < pairs.length; i += 2) {
            o.add((String) pairs[i], GSON.toJsonTree(pairs[i + 1]));
        }
        return o;
    }

    public static String text(JsonObject o, String key, String fallback) {
        if (!o.has(key) || o.get(key).isJsonNull()) return fallback;
        if (!o.get(key).isJsonPrimitive() || !o.getAsJsonPrimitive(key).isString())
            throw bad(key + " must be text.");
        String value = o.get(key).getAsString();
        if (value.length() > 1000 || value.indexOf('|') >= 0 || value.indexOf('\n') >= 0
                || value.indexOf('\r') >= 0 || value.indexOf('\0') >= 0)
            throw bad(key + " is too long or contains unsupported characters.");
        return value;
    }

    public static String required(JsonObject o, String key) {
        String s = text(o, key, "").trim();
        if (s.isEmpty()) throw bad("Please provide " + key + ".");
        return s;
    }

    public static long number(JsonObject o, String key, long fallback) {
        if (!o.has(key)) return fallback;
        try {
            JsonPrimitive p = o.getAsJsonPrimitive(key);
            if (!p.isNumber()) throw new IllegalArgumentException();
            long value = p.getAsBigDecimal().longValueExact();
            if (value < 0 || value > 100_000_000_000L) throw new IllegalArgumentException();
            return value;
        } catch (RuntimeException e) {
            throw bad(key + " must be a non-negative whole number in sen.");
        }
    }

    public static long positive(JsonObject o, String key) {
        long n = number(o, key, 0);
        if (n <= 0) throw bad(key + " must be greater than zero.");
        return n;
    }

    public static boolean bool(JsonObject o, String key, boolean fallback) {
        if (!o.has(key)) return fallback;
        if (!o.get(key).isJsonPrimitive() || !o.getAsJsonPrimitive(key).isBoolean())
            throw bad(key + " must be true or false.");
        return o.get(key).getAsBoolean();
    }

    public static ApiException bad(String message) {
        return new ApiException(400, "VALIDATION_ERROR", message);
    }
}
