package ir.mc1h.bamboo;

import java.lang.reflect.InvocationHandler;
import java.lang.reflect.Method;
import java.lang.reflect.Proxy;

/**
 * Pauses Baritone without cancelling its task, the way Baritone's own InventoryPauserProcess does:
 * a temporary, top-priority process that answers REQUEST_PAUSE while active. Reached by reflection,
 * so the mod also loads without Baritone. Checked against baritone-meteor 1.21.11.
 */
final class Baritone {
    private static final double PRIORITY = 100.0;

    private final RunLog log;
    private boolean paused;
    private boolean failed;
    private Object instance;
    private Object pauseProcess;
    private Class<?> api;

    Baritone(RunLog log) {
        this.log = log;
        try {
            api = Class.forName("baritone.api.BaritoneAPI");
        } catch (ClassNotFoundException e) {
            log.add("Baritone not installed");
        }
    }

    boolean present() {
        return api != null && !failed;
    }

    void setPaused(boolean pause) {
        paused = pause;
        if (pause) {
            register();
        }
    }

    /** A mine or goto task is running. */
    boolean working() {
        if (instance == null) {
            return false;
        }
        try {
            return active("getMineProcess") || active("getCustomGoalProcess");
        } catch (ReflectiveOperationException e) {
            disable(e);
            return false;
        }
    }

    private boolean active(String getter) throws ReflectiveOperationException {
        Object process = call("baritone.api.IBaritone", instance, getter);
        return (boolean) call("baritone.api.process.IBaritoneProcess", process, "isActive");
    }

    private static Object call(String type, Object target, String name) throws ReflectiveOperationException {
        return Class.forName(type).getMethod(name).invoke(target);
    }

    private void register() {
        if (!present()) {
            return;
        }
        try {
            Object provider = api.getMethod("getProvider").invoke(null);
            Object primary = call("baritone.api.IBaritoneProvider", provider, "getPrimaryBaritone");
            if (primary == instance) {
                return;
            }
            Class<?> processType = Class.forName("baritone.api.process.IBaritoneProcess");
            pauseProcess = Proxy.newProxyInstance(processType.getClassLoader(),
                    new Class<?>[] {processType}, handler());
            Object manager = call("baritone.api.IBaritone", primary, "getPathingControlManager");
            Class.forName("baritone.api.pathing.calc.IPathingControlManager")
                    .getMethod("registerProcess", processType)
                    .invoke(manager, pauseProcess);
            instance = primary;
            log.add("Baritone pause process registered");
        } catch (ReflectiveOperationException | RuntimeException e) {
            disable(e);
        }
    }

    private InvocationHandler handler() throws ReflectiveOperationException {
        Class<?> commandType = Class.forName("baritone.api.process.PathingCommandType");
        Object requestPause = commandType.getField("REQUEST_PAUSE").get(null);
        Object command = Class.forName("baritone.api.process.PathingCommand")
                .getConstructor(Class.forName("baritone.api.pathing.goals.Goal"), commandType)
                .newInstance(null, requestPause);
        return (Object proxy, Method method, Object[] args) -> switch (method.getName()) {
            case "isActive" -> paused;
            case "onTick" -> command;
            case "isTemporary" -> true;
            case "onLostControl" -> null;
            case "priority" -> PRIORITY;
            case "displayName0", "toString" -> "mc1h pause";
            case "hashCode" -> System.identityHashCode(proxy);
            case "equals" -> proxy == args[0];
            default -> InvocationHandler.invokeDefault(proxy, method, args);
        };
    }

    private void disable(Exception e) {
        failed = true;
        log.add("Baritone control failed: " + e);
    }
}
