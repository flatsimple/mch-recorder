package ir.mc1h.bamboo;

import java.lang.reflect.Field;
import java.lang.reflect.Method;
import net.minecraft.client.Minecraft;

/** Read-only view of Pameska's Auto Eat module. Checked against pameska-client 3.2. */
final class AutoEat {
    private final Minecraft client;
    private final RunLog log;
    private Field instance;
    private Field eating;
    private Method isEnabled;
    private Method needsFood;
    private Method bestFood;

    AutoEat(Minecraft client, RunLog log) {
        this.client = client;
        this.log = log;
        try {
            Class<?> type = Class.forName("dev.pameska.client.module.impl.AutoEat");
            eating = accessible(type.getDeclaredField("eating"));
            needsFood = type.getDeclaredMethod("needsFood");
            needsFood.setAccessible(true);
            bestFood = type.getDeclaredMethod("bestFood");
            bestFood.setAccessible(true);
            isEnabled = type.getMethod("isEnabled");
            instance = accessible(type.getDeclaredField("instance"));
        } catch (ReflectiveOperationException e) {
            instance = null;
            log.add("Pameska Auto Eat not found: " + e);
        }
    }

    private static Field accessible(Field field) {
        field.setAccessible(true);
        return field;
    }

    boolean eatingNow() {
        Object module = module();
        try {
            return module != null && eating.getBoolean(module);
        } catch (IllegalAccessException e) {
            return disable(e);
        }
    }

    /** Eating, or hungry by the module's own settings with food on the hotbar. */
    boolean wantsToEat() {
        Object module = module();
        if (module == null || client.screen != null) {
            return false;
        }
        try {
            return eating.getBoolean(module)
                    || (boolean) needsFood.invoke(module) && (int) bestFood.invoke(module) >= 0;
        } catch (ReflectiveOperationException e) {
            return disable(e);
        }
    }

    /** The module when it exists and is switched on. */
    private Object module() {
        if (instance == null) {
            return null;
        }
        try {
            Object module = instance.get(null);
            return module != null && (boolean) isEnabled.invoke(module) ? module : null;
        } catch (ReflectiveOperationException e) {
            disable(e);
            return null;
        }
    }

    private boolean disable(Exception e) {
        instance = null;
        log.add("Auto Eat check failed: " + e);
        return false;
    }
}
