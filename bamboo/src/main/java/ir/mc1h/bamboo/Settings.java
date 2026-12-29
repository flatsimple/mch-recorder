package ir.mc1h.bamboo;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import net.fabricmc.loader.api.FabricLoader;

/** The on/off switches, kept in config/mc1h-bamboo.txt. */
final class Settings {
    private final Path file = FabricLoader.getInstance().getConfigDir().resolve("mc1h-bamboo.txt");
    private final RunLog log;

    Settings(RunLog log) {
        this.log = log;
    }

    boolean loadAuto() {
        return read("auto", false);
    }

    boolean loadMiner() {
        return read("miner", true);
    }

    void setAuto(boolean auto) {
        write(auto, loadMiner());
    }

    void setMiner(boolean miner) {
        write(loadAuto(), miner);
    }

    private boolean read(String key, boolean fallback) {
        try {
            if (Files.exists(file)) {
                for (String line : Files.readAllLines(file)) {
                    if (line.strip().startsWith(key + "=")) {
                        return line.strip().equals(key + "=true");
                    }
                }
            }
        } catch (IOException e) {
            log.add("cannot read " + file + ": " + e);
        }
        return fallback;
    }

    private void write(boolean auto, boolean miner) {
        try {
            Files.writeString(file, "auto=" + auto + "\nminer=" + miner + "\n");
        } catch (IOException e) {
            log.add("cannot write " + file + ": " + e);
        }
    }
}
