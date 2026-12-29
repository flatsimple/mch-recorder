package ir.mc1h.bamboo;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import net.fabricmc.loader.api.FabricLoader;

/** The auto on/off switch, kept in config/mc1h-bamboo.txt. */
final class Settings {
    private final Path file = FabricLoader.getInstance().getConfigDir().resolve("mc1h-bamboo.txt");
    private final RunLog log;

    Settings(RunLog log) {
        this.log = log;
    }

    boolean loadAuto() {
        try {
            return Files.exists(file) && Files.readString(file).strip().equals("auto=true");
        } catch (IOException e) {
            log.add("cannot read " + file + ": " + e);
            return false;
        }
    }

    void setAuto(boolean auto) {
        try {
            Files.writeString(file, "auto=" + auto + "\n");
        } catch (IOException e) {
            log.add("cannot write " + file + ": " + e);
        }
    }
}
