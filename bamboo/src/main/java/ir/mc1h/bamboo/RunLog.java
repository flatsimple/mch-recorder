package ir.mc1h.bamboo;

import java.time.LocalTime;
import java.time.format.DateTimeFormatter;
import java.util.ArrayDeque;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

/** The last few hundred lines of what the mod did, for the Copy log button and latest.log. */
final class RunLog {
    private static final Logger LOGGER = LoggerFactory.getLogger("mc1hbamboo");
    private static final DateTimeFormatter TIME = DateTimeFormatter.ofPattern("HH:mm:ss.SSS");
    private static final int MAX_LINES = 400;

    private final ArrayDeque<String> lines = new ArrayDeque<>();

    void add(String text) {
        LOGGER.info(text);
        if (lines.size() >= MAX_LINES) {
            lines.removeFirst();
        }
        lines.addLast(LocalTime.now().format(TIME) + " " + text);
    }

    String text() {
        return "mc1h-bamboo 1.0.0\n" + String.join("\n", lines);
    }
}
