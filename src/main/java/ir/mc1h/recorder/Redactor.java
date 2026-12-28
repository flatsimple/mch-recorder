package ir.mc1h.recorder;

import java.util.Locale;
import java.util.Set;

/** Removes passwords from anything that goes into the report. */
final class Redactor {
    private static final Set<String> SECRET_COMMANDS = Set.of(
            "login", "l", "log", "register", "reg", "unregister",
            "changepassword", "changepass", "changepw", "cp", "2fa", "totp", "email");

    private Redactor() {
    }

    /** Takes a command with or without the leading slash. */
    static String command(String command) {
        String text = command.strip();
        String body = text.startsWith("/") ? text.substring(1) : text;
        String[] parts = body.split("\\s+", 2);
        String name = parts[0].toLowerCase(Locale.ROOT);
        name = name.substring(name.indexOf(':') + 1);
        if (parts.length < 2 || !SECRET_COMMANDS.contains(name)) {
            return "/" + body;
        }
        return "/" + parts[0] + " <redacted>";
    }

    static boolean looksLikeAuth(String text) {
        String lower = text.toLowerCase(Locale.ROOT);
        return lower.contains("login") || lower.contains("register")
                || lower.contains("auth") || lower.contains("pass");
    }
}
