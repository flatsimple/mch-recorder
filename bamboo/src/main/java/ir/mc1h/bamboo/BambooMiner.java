package ir.mc1h.bamboo;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashSet;
import java.util.List;
import java.util.Random;
import java.util.Set;
import net.minecraft.client.Minecraft;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.tags.ItemTags;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;
import net.minecraft.world.phys.shapes.VoxelShape;

/**
 * Replaces Baritone's own mining while its mine task asks only for bamboo: holds the attack button,
 * aims and moves. Baritone stays paused meanwhile and takes over again when nothing is left nearby.
 */
final class BambooMiner {
    private static final int SCAN_RADIUS = 5;
    private static final int WALK_RADIUS = 10;
    private static final int WALK_HEIGHT = 3;
    private static final int MAX_VISIBILITY_CHECKS = 80;
    private static final int RESUME_DELAY_TICKS = 4;
    private static final int GIVE_BACK_TICKS = 200;
    private static final int REPORT_TICKS = 200;
    private static final double TELEPORT_DISTANCE = 8.0;
    private static final double LEASH_DISTANCE = 16.0;
    private static final double HALF_WIDTH = 0.3;
    private static final double LOOK_AHEAD = 0.6;
    private static final double DISTANCE_WEIGHT = 4.0;

    private enum Path { CLEAR, STEP_UP, BLOCKED }

    private record Aim(BlockPos pos, Vec3 point) {
    }

    private record Candidate(BlockPos pos, double score) {
    }

    private final Minecraft client;
    private final RunLog log;
    private final Baritone baritone;
    private final Random random = new Random();
    private final AimModel aim = new AimModel(random);
    private final RotationPlan rotation = new RotationPlan();
    private final Set<BlockPos> farm = new HashSet<>();

    private boolean enabled = true;
    private boolean engaged;
    private boolean driving;
    private Set<Block> wanted = Set.of();
    private String lastFilter = "";
    private Aim target;
    private BlockPos attacked;
    private Vec3 lastPosition;
    private Vec3 origin;
    private int resumeDelay;
    private int emptyTicks;
    private int reportTicks;
    private int broken;
    private int strafeTicks;
    private int strafeSide = 1;
    private int untilStrafe;
    private int untilHop;
    private boolean loggedSpeed;
    private boolean warnedMouse;
    private boolean warnedAxe;

    BambooMiner(Minecraft client, RunLog log, Baritone baritone) {
        this.client = client;
        this.log = log;
        this.baritone = baritone;
    }

    boolean engaged() {
        return engaged;
    }

    boolean enabled() {
        return enabled;
    }

    void setEnabled(boolean on) {
        enabled = on;
    }

    /** Before the game picks its crosshair block: finish the rotation, then decide on the button. */
    void startTick() {
        if (!driving) {
            return;
        }
        LocalPlayer player = client.player;
        if (player == null || client.gameMode == null || client.screen != null) {
            release();
            return;
        }
        turn(rotation.flush());
        baritone.clearInputs();

        if (attacked != null && !isWanted(attacked)) {
            broken++;
        }
        attacked = null;
        boolean hold = true;
        HitResult hit = player.pick(player.blockInteractionRange(), 1.0f, false);
        if (hit instanceof BlockHitResult block && block.getType() == HitResult.Type.BLOCK) {
            BlockPos pos = block.getBlockPos();
            // Never touch anything that is not bamboo, or the block being stood on.
            hold = isWanted(pos) && !supports(player, pos);
            if (hold) {
                attacked = pos;
            }
        }
        client.options.keyAttack.setDown(hold);
        if (!warnedMouse && !client.mouseHandler.isMouseGrabbed()) {
            warnedMouse = true;
            log.add("miner: the game reports the mouse as not grabbed, held attack may do nothing");
        }
    }

    /** Every rendered frame. */
    void frame() {
        if (driving && client.player != null && client.screen == null) {
            turn(rotation.advance(System.nanoTime()));
        }
    }

    void endTick(boolean suspended) {
        LocalPlayer player = client.player;
        Set<Block> filter = enabled ? baritone.mineFilter() : null;
        if (!isBambooOnly(filter)) {
            disengage("mine task ended");
            lastPosition = null;
            return;
        }
        wanted = filter;

        Vec3 position = player.position();
        boolean teleported = engaged && lastPosition != null
                && position.distanceTo(lastPosition) > TELEPORT_DISTANCE;
        lastPosition = position;
        if (teleported) {
            baritone.cancelMine();
            disengage("teleported, mine task cancelled");
            return;
        }
        // Menus and eating need the player standing still with the button released.
        if (suspended || client.screen != null) {
            release();
            resumeDelay = RESUME_DELAY_TICKS;
            return;
        }
        if (resumeDelay > 0) {
            resumeDelay--;
            return;
        }
        if (!engaged) {
            if (player.onGround() && pickTarget(player) != null) {
                engage(player);
            }
            return;
        }
        // Baritone finishes the movement it is in before it honours the pause.
        if (baritone.pathing()) {
            release();
            return;
        }
        drive(player);
    }

    void reset() {
        disengage("world changed");
        lastPosition = null;
        lastFilter = "";
        resumeDelay = 0;
    }

    private void engage(LocalPlayer player) {
        engaged = true;
        origin = player.position();
        emptyTicks = 0;
        reportTicks = 0;
        broken = 0;
        untilStrafe = 20 + random.nextInt(40);
        untilHop = 60 + random.nextInt(160);
        target = null;
        loggedSpeed = false;
        baritone.clearInputs();
        log.add("miner: taking over from Baritone");
    }

    private void disengage(String reason) {
        release();
        farm.clear();
        if (engaged) {
            engaged = false;
            log.add("miner: off, " + reason);
        }
    }

    /** Lets go of everything this class pressed, and only that. */
    private void release() {
        if (!driving) {
            return;
        }
        driving = false;
        attacked = null;
        target = null;
        rotation.cancel();
        aim.stop();
        client.options.keyAttack.setDown(false);
        press(new Steering.Keys(false, false, false, false));
        client.options.keyJump.setDown(false);
    }

    private void drive(LocalPlayer player) {
        driving = true;
        equipAxe(player);
        Aim next = keepOrPick(player);
        if (next != null) {
            if (target == null || !target.pos().equals(next.pos())) {
                aim.newTarget();
            }
            target = next;
            emptyTicks = 0;
            if (!loggedSpeed) {
                loggedSpeed = true;
                BlockState state = client.level.getBlockState(next.pos());
                log.add("miner: break progress per tick "
                        + state.getDestroyProgress(player, client.level, next.pos())
                        + " (1 or more means one hit)");
            }
            lookAt(player, next.point());
            strafe(player, next.pos());
        } else {
            target = null;
            if (++emptyTicks > GIVE_BACK_TICKS) {
                disengage("nothing to mine nearby, back to Baritone");
                return;
            }
            walkToBamboo(player);
        }
        if (++reportTicks >= REPORT_TICKS) {
            log.add("miner: " + broken + " bamboo broken in the last " + REPORT_TICKS / 20 + " s");
            reportTicks = 0;
            broken = 0;
        }
    }

    private boolean isBambooOnly(Set<Block> filter) {
        if (filter == null || filter.isEmpty()) {
            return false;
        }
        boolean bamboo = filter.stream().allMatch(block -> block == Blocks.BAMBOO_BLOCK
                || block == Blocks.STRIPPED_BAMBOO_BLOCK || block == Blocks.BAMBOO
                || block == Blocks.BAMBOO_SAPLING);
        String names = filter.stream()
                .map(block -> BuiltInRegistries.BLOCK.getKey(block).toString())
                .sorted().toList().toString();
        if (!names.equals(lastFilter)) {
            lastFilter = names;
            log.add("miner: mine task " + names + (bamboo ? "" : " is left to Baritone"));
        }
        return bamboo;
    }

    private boolean isWanted(BlockPos pos) {
        return wanted.contains(client.level.getBlockState(pos).getBlock());
    }

    private Aim keepOrPick(LocalPlayer player) {
        Vec3 eye = player.getEyePosition();
        BlockPos head = BlockPos.containing(eye);
        // Regrown around the head: break out first.
        if (player.isInWall() && isWanted(head)) {
            farm.add(head);
            return new Aim(head, Vec3.atCenterOf(head));
        }
        if (target != null && isWanted(target.pos()) && !supports(player, target.pos())
                && sees(player, eye, target.point(), target.pos())) {
            return target;
        }
        return pickTarget(player);
    }

    /** The visible bamboo closest to where the player already looks, near layers first. */
    private Aim pickTarget(LocalPlayer player) {
        Vec3 eye = player.getEyePosition();
        BlockPos center = BlockPos.containing(eye);
        List<Candidate> candidates = new ArrayList<>();
        for (BlockPos pos : BlockPos.betweenClosed(center.offset(-SCAN_RADIUS, -SCAN_RADIUS, -SCAN_RADIUS),
                center.offset(SCAN_RADIUS, SCAN_RADIUS, SCAN_RADIUS))) {
            if (!isWanted(pos)) {
                continue;
            }
            BlockPos found = pos.immutable();
            farm.add(found);
            if (supports(player, found)) {
                continue;
            }
            Vec3 to = Vec3.atCenterOf(found).subtract(eye);
            double yawError = AimModel.wrap(AimModel.yawTo(to.x, to.z) - player.getYRot());
            double pitchError = AimModel.pitchTo(to.x, to.y, to.z) - player.getXRot();
            double score = Math.hypot(yawError, pitchError) + DISTANCE_WEIGHT * to.length()
                    + random.nextDouble() * DISTANCE_WEIGHT;
            candidates.add(new Candidate(found, score));
        }
        candidates.sort(Comparator.comparingDouble(Candidate::score));
        for (int i = 0; i < candidates.size() && i < MAX_VISIBILITY_CHECKS; i++) {
            BlockPos pos = candidates.get(i).pos();
            Vec3 point = visiblePoint(player, eye, pos);
            if (point != null) {
                return new Aim(pos, point);
            }
        }
        return null;
    }

    /** A random spot, away from the edges, on a face that the eye can reach. */
    private Vec3 visiblePoint(LocalPlayer player, Vec3 eye, BlockPos pos) {
        VoxelShape shape = client.level.getBlockState(pos).getShape(client.level, pos);
        if (shape.isEmpty()) {
            return null;
        }
        AABB box = shape.bounds().move(pos);
        // The most front-on face first.
        Vec3 toEye = eye.subtract(box.getCenter());
        List<Direction> faces = new ArrayList<>(List.of(Direction.values()));
        faces.sort(Comparator.comparingDouble(face -> -(toEye.x * face.getStepX()
                + toEye.y * face.getStepY() + toEye.z * face.getStepZ())));
        for (Direction face : faces) {
            double u = 0.2 + random.nextDouble() * 0.6;
            double v = 0.2 + random.nextDouble() * 0.6;
            Vec3 point = switch (face) {
                case DOWN -> new Vec3(lerp(box.minX, box.maxX, u), box.minY, lerp(box.minZ, box.maxZ, v));
                case UP -> new Vec3(lerp(box.minX, box.maxX, u), box.maxY, lerp(box.minZ, box.maxZ, v));
                case NORTH -> new Vec3(lerp(box.minX, box.maxX, u), lerp(box.minY, box.maxY, v), box.minZ);
                case SOUTH -> new Vec3(lerp(box.minX, box.maxX, u), lerp(box.minY, box.maxY, v), box.maxZ);
                case WEST -> new Vec3(box.minX, lerp(box.minY, box.maxY, u), lerp(box.minZ, box.maxZ, v));
                case EAST -> new Vec3(box.maxX, lerp(box.minY, box.maxY, u), lerp(box.minZ, box.maxZ, v));
            };
            Vec3 outward = new Vec3(face.getStepX(), face.getStepY(), face.getStepZ());
            if (eye.subtract(point).dot(outward) > 0 && sees(player, eye, point, pos)) {
                return point;
            }
        }
        return null;
    }

    private boolean sees(LocalPlayer player, Vec3 eye, Vec3 point, BlockPos pos) {
        double distance = eye.distanceTo(point);
        if (distance > player.blockInteractionRange() - 0.1) {
            return false;
        }
        Vec3 end = eye.add(point.subtract(eye).scale((distance + 0.05) / distance));
        BlockHitResult hit = client.level.clip(new ClipContext(
                eye, end, ClipContext.Block.OUTLINE, ClipContext.Fluid.NONE, player));
        return hit.getType() == HitResult.Type.BLOCK && hit.getBlockPos().equals(pos);
    }

    private static double lerp(double from, double to, double t) {
        return from + (to - from) * t;
    }

    private void lookAt(LocalPlayer player, Vec3 point) {
        Vec3 to = point.subtract(player.getEyePosition());
        double yawError = AimModel.wrap(AimModel.yawTo(to.x, to.z) - player.getYRot());
        double pitchError = AimModel.pitchTo(to.x, to.y, to.z) - player.getXRot();
        double[] step = aim.step(yawError, pitchError);
        rotation.plan(step[0], step[1], mouseStep() * 0.15, System.nanoTime());
    }

    /** What one mouse count is worth at the player's sensitivity, as MouseHandler computes it. */
    private double mouseStep() {
        double f = client.options.sensitivity().get() * 0.6 + 0.2;
        return f * f * f * 8.0;
    }

    private void turn(int[] counts) {
        if (counts[0] != 0 || counts[1] != 0) {
            double step = mouseStep();
            client.player.turn(counts[0] * step, counts[1] * step);
        }
    }

    /** Short sidesteps and the odd hop, only where they cost no mining speed and cannot drop us. */
    private void strafe(LocalPlayer player, BlockPos mining) {
        if (strafeTicks > 0) {
            strafeTicks--;
        } else if (--untilStrafe <= 0) {
            strafeSide = random.nextBoolean() ? 1 : -1;
            strafeTicks = 3 + random.nextInt(8);
            untilStrafe = 15 + random.nextInt(50);
        }
        Steering.Keys keys = new Steering.Keys(false, false, false, false);
        if (strafeTicks > 0) {
            Steering.Keys side = new Steering.Keys(false, false, strafeSide < 0, strafeSide > 0);
            double[] heading = Steering.heading(player.getYRot(), side);
            if (path(player, heading[0], heading[1]) == Path.CLEAR) {
                keys = side;
            } else {
                strafeSide = -strafeSide;
            }
        }
        press(keys);
        // Mining in the air is five times slower, so hop only when a block still breaks in one hit.
        BlockState state = client.level.getBlockState(mining);
        boolean instantInAir = state.getDestroyProgress(player, client.level, mining) >= 5.0f;
        client.options.keyJump.setDown(instantInAir && hopDue(player));
    }

    private boolean hopDue(LocalPlayer player) {
        if (--untilHop > 0 || !player.onGround()) {
            return false;
        }
        untilHop = 80 + random.nextInt(200);
        return true;
    }

    private void walkToBamboo(LocalPlayer player) {
        BlockPos feet = BlockPos.containing(player.position());
        BlockPos nearest = null;
        double best = Double.MAX_VALUE;
        for (BlockPos pos : BlockPos.betweenClosed(feet.offset(-WALK_RADIUS, 0, -WALK_RADIUS),
                feet.offset(WALK_RADIUS, WALK_HEIGHT, WALK_RADIUS))) {
            if (!isWanted(pos) || Vec3.atCenterOf(pos).distanceTo(origin) > LEASH_DISTANCE) {
                continue;
            }
            double distance = Vec3.atCenterOf(pos).distanceToSqr(player.getEyePosition());
            if (distance < best) {
                best = distance;
                nearest = pos.immutable();
            }
        }
        Steering.Keys keys = new Steering.Keys(false, false, false, false);
        boolean jump = false;
        if (nearest != null) {
            Vec3 center = Vec3.atCenterOf(nearest);
            lookAt(player, center);
            double dx = center.x - player.getX();
            double dz = center.z - player.getZ();
            double length = Math.hypot(dx, dz);
            if (length > 1.0) {
                Steering.Keys wantedKeys = Steering.toward(player.getYRot(), dx, dz);
                double[] heading = Steering.heading(player.getYRot(), wantedKeys);
                Path path = path(player, heading[0], heading[1]);
                if (path != Path.BLOCKED) {
                    keys = wantedKeys;
                    jump = path == Path.STEP_UP && player.onGround();
                }
            }
        } else {
            aim.stop();
        }
        press(keys);
        client.options.keyJump.setDown(jump);
    }

    /** Whether one step in this direction stays on ground and out of places where bamboo regrows. */
    private Path path(LocalPlayer player, double dx, double dz) {
        double x = player.getX() + dx * LOOK_AHEAD;
        double z = player.getZ() + dz * LOOK_AHEAD;
        int y = (int) Math.floor(player.getY() + 0.01);
        BlockPos below = BlockPos.containing(x, y - 1, z);
        if (!solid(below) && !solid(below.below())) {
            return Path.BLOCKED;
        }
        boolean stepUp = false;
        for (double ox = -HALF_WIDTH; ox <= HALF_WIDTH; ox += 2 * HALF_WIDTH) {
            for (double oz = -HALF_WIDTH; oz <= HALF_WIDTH; oz += 2 * HALF_WIDTH) {
                BlockPos feet = BlockPos.containing(x + ox, y, z + oz);
                if (regrows(player, feet) || regrows(player, feet.above()) || solid(feet.above())) {
                    return Path.BLOCKED;
                }
                if (solid(feet)) {
                    if (solid(feet.above(2)) || regrows(player, feet.above(2))) {
                        return Path.BLOCKED;
                    }
                    stepUp = true;
                }
            }
        }
        return stepUp ? Path.STEP_UP : Path.CLEAR;
    }

    private boolean regrows(LocalPlayer player, BlockPos pos) {
        return farm.contains(pos) && !player.getBoundingBox().intersects(new AABB(pos));
    }

    private boolean solid(BlockPos pos) {
        return !client.level.getBlockState(pos).getCollisionShape(client.level, pos).isEmpty();
    }

    private static boolean supports(LocalPlayer player, BlockPos pos) {
        int feet = (int) Math.floor(player.getY() + 0.01);
        return pos.getY() < feet && pos.getY() >= feet - 2
                && pos.getX() < player.getX() + HALF_WIDTH && pos.getX() + 1 > player.getX() - HALF_WIDTH
                && pos.getZ() < player.getZ() + HALF_WIDTH && pos.getZ() + 1 > player.getZ() - HALF_WIDTH;
    }

    private void press(Steering.Keys keys) {
        client.options.keyUp.setDown(keys.forward());
        client.options.keyDown.setDown(keys.back());
        client.options.keyLeft.setDown(keys.left());
        client.options.keyRight.setDown(keys.right());
    }

    /** Baritone may have left a building block in the hand. */
    private void equipAxe(LocalPlayer player) {
        Inventory inventory = player.getInventory();
        if (inventory.getItem(inventory.getSelectedSlot()).is(ItemTags.AXES)) {
            return;
        }
        int best = -1;
        float bestScore = 0;
        for (int slot = 0; slot < Inventory.getSelectionSize(); slot++) {
            ItemStack stack = inventory.getItem(slot);
            if (!stack.is(ItemTags.AXES)) {
                continue;
            }
            float score = stack.getDestroySpeed(Blocks.BAMBOO_BLOCK.defaultBlockState())
                    + (stack.isEnchanted() ? 100 : 0);
            if (score > bestScore) {
                best = slot;
                bestScore = score;
            }
        }
        if (best >= 0) {
            inventory.setSelectedSlot(best);
        } else if (!warnedAxe) {
            warnedAxe = true;
            log.add("miner: no axe on the hotbar, mining with the held item");
        }
    }
}
