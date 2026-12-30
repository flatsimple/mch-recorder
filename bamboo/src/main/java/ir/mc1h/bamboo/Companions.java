package ir.mc1h.bamboo;

import java.lang.reflect.Field;
import net.minecraft.client.Minecraft;
import net.minecraft.world.phys.Vec3;

/** Coordinates Baritone and Pameska's Auto Eat and macro with the converter. */
final class Companions {
    private static final double STILL_DISTANCE = 0.003;
    private static final int RESUME_DELAY_TICKS = 5;
    private static final int EAT_START_TIMEOUT_TICKS = 200;
    private static final int EAT_GIVE_UP_TICKS = 600;

    private final Minecraft client;
    private final RunLog log;
    private final Baritone baritone;
    private final AutoEat autoEat;
    private final MacroGate macro = new MacroGate();
    private boolean macroHeld;
    private Vec3 lastPosition;
    private int stillTicks;
    private int resumeDelay;
    private int waitingToEat;
    private int ignoreFood;
    private boolean foodPause;
    private boolean paused;

    Companions(Minecraft client, RunLog log) {
        this.client = client;
        this.log = log;
        this.baritone = new Baritone(log);
        this.autoEat = new AutoEat(client, log);
    }

    Baritone baritone() {
        return baritone;
    }

    int stillTicks() {
        return stillTicks;
    }

    boolean eating() {
        return foodPause;
    }

    boolean holdAutoEat(boolean converting) {
        if (autoEat.eatingNow()) {
            return false;
        }
        return converting || foodPause && baritone.present() && stillTicks < Converter.STILL_TICKS;
    }

    /** Asked before every tick of Pameska's macro playback. */
    boolean holdMacro(Object module, boolean converting) {
        if (client.player == null) {
            return false;
        }
        boolean grounded = client.player.onGround() || client.player.isInWater()
                || client.player.getAbilities().flying || client.player.onClimbable();
        boolean hold = macro.hold(converting || foodPause || resumeDelay > 0, grounded);
        if (hold != macroHeld) {
            macroHeld = hold;
            log.add((hold ? "macro paused at frame " : "macro resumed at frame ") + frame(module));
        }
        return hold;
    }

    private static String frame(Object module) {
        try {
            Field index = module.getClass().getDeclaredField("idx");
            index.setAccessible(true);
            return String.valueOf(index.getInt(module));
        } catch (ReflectiveOperationException e) {
            return "?";
        }
    }

    void beforeConverter(boolean converting) {
        Vec3 position = client.player.position();
        // A macro may stand and hold attack, so standing only counts once it is paused.
        boolean still = lastPosition != null && position.distanceTo(lastPosition) < STILL_DISTANCE
                && !(baritone.working() && client.gameMode.isDestroying())
                && !macro.moving();
        macro.tick();
        lastPosition = position;
        stillTicks = still ? stillTicks + 1 : 0;

        boolean wantsFood = !converting && autoEat.wantsToEat();
        if (ignoreFood > 0) {
            ignoreFood--;
            wantsFood = false;
        }
        // Never hold everything forever for a meal that does not start.
        waitingToEat = wantsFood && !autoEat.eatingNow() ? waitingToEat + 1 : 0;
        if (waitingToEat > EAT_START_TIMEOUT_TICKS) {
            log.add("Auto Eat did not start, resuming");
            ignoreFood = EAT_GIVE_UP_TICKS;
            waitingToEat = 0;
            wantsFood = false;
        }
        if (wantsFood != foodPause) {
            log.add(wantsFood ? "food needed, pausing" : "eating finished");
        }
        foodPause = wantsFood;
    }

    void afterConverter(boolean converting, boolean mining) {
        boolean needed = converting || foodPause;
        if (needed) {
            resumeDelay = converting ? RESUME_DELAY_TICKS : 0;
        } else if (resumeDelay > 0) {
            resumeDelay--;
            needed = true;
        }
        needed |= mining;
        if (needed != paused) {
            paused = needed;
            log.add(needed ? "Baritone pause on" : "Baritone pause off");
        }
        baritone.setPaused(needed);
    }

    void reset() {
        lastPosition = null;
        stillTicks = 0;
        resumeDelay = 0;
        waitingToEat = 0;
        ignoreFood = 0;
        foodPause = false;
        paused = false;
        macro.reset();
        macroHeld = false;
        baritone.setPaused(false);
    }
}
