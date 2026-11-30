package dev.physicspro;

import dev.physicspro.physics.CollisionWorld;
import dev.physicspro.physics.Ragdoll;
import net.minecraft.core.BlockPos;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.tags.FluidTags;

import java.util.HashMap;
import java.util.Iterator;
import java.util.Map;
import java.util.UUID;

/**
 * Server-side player ragdoll. Ports the Bedrock behaviour:
 *  - simulate a skeleton, follow its pelvis with the player
 *  - fall damage from impact speed
 *  - auto-recover once the body is at rest (or after a max duration)
 * Controls are locked by re-teleporting the player each tick (Java has no input-permission API).
 */
public final class PlayerRagdollManager {
    private static final int MIN_TICKS = 10;        // Bedrock: MIN_RAGDOLL_TICKS
    private static final int MAX_TICKS = 20 * 15;   // Bedrock: MAX_ACTIVE_TIME
    private static final Map<UUID, Session> SESSIONS = new HashMap<>();

    private record Session(Ragdoll body, int[] age) {}

    private PlayerRagdollManager() {}

    public static boolean isActive(ServerPlayer p) { return SESSIONS.containsKey(p.getUUID()); }

    public static void start(ServerPlayer p) {
        Ragdoll r = new Ragdoll(p.getX(), p.getY(), p.getZ(), p.getYRot());
        var v = p.getDeltaMovement();                 // blocks/tick -> blocks/second
        r.addVelocity(v.x * 20 * 1.5, v.y * 20 * 1.5, v.z * 20 * 1.5);
        SESSIONS.put(p.getUUID(), new Session(r, new int[]{0}));
    }

    public static void stop(ServerPlayer p) { SESSIONS.remove(p.getUUID()); }

    public static void tick(MinecraftServer server) {
        Iterator<Map.Entry<UUID, Session>> it = SESSIONS.entrySet().iterator();
        while (it.hasNext()) {
            var e = it.next();
            ServerPlayer p = server.getPlayerList().getPlayer(e.getKey());
            if (p == null || !p.isAlive()) { it.remove(); continue; }
            Session s = e.getValue();
            ServerLevel level = (ServerLevel) p.level();
            CollisionWorld world = (x, y, z) -> {
                BlockPos pos = new BlockPos(x, y, z);
                return level.getBlockState(pos).isCollisionShapeFullBlock(level, pos);
            };
            s.body().setInLiquid(level.getFluidState(BlockPos.containing(s.body().pelvis().x(),
                    s.body().pelvis().y(), s.body().pelvis().z())).is(FluidTags.WATER));
            s.body().tick(world);
            s.age()[0]++;

            // fall damage: same formula as vanilla (distance - 3), distance from v^2 / 2g
            double impact = s.body().consumeImpactSpeed();
            double fallBlocks = impact * impact / (2 * Ragdoll.GRAVITY);
            int dmg = (int) Math.floor(fallBlocks - 3);
            if (dmg > 0) p.hurtServer(level, level.damageSources().fall(), dmg);

            // follow the pelvis (feet are ~0.9 below it)
            var pel = s.body().pelvis();
            p.connection.teleport(pel.x(), pel.y() - 0.9, pel.z(), p.getYRot(), p.getXRot());
            p.setDeltaMovement(0, 0, 0);
            p.fallDistance = 0;

            if (s.age()[0] > MAX_TICKS || (s.age()[0] > MIN_TICKS && s.body().isResting())) it.remove();
        }
    }
}
