package com.esoterra.spires.world;

import com.esoterra.spires.Spires;
import com.esoterra.spires.city.City;
import com.esoterra.spires.lizard.Lizards;
import com.esoterra.spires.lizard.Sunback;
import com.esoterra.spires.lizard.climb.ClimbNodeEvaluator;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.util.RandomSource;
import net.minecraft.world.entity.MobSpawnType;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.level.GameRules;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.event.entity.living.LivingDeathEvent;
import net.minecraftforge.event.server.ServerStoppedEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;

import java.util.HashMap;
import java.util.Map;

/**
 * Who lives in the cities on the land. The great lizards are not set down when a city is built, but come into it while somebody is near and out of his sight,
 * so that those have them too which were built before there were any.
 */
@Mod.EventBusSubscriber(modid = Spires.MOD_ID)
public final class Dwellers {
    private Dwellers() {}

    /** How many there are round a player, and how far round; how near him none appears. */
    private static final int MANY = 8, ROUND = 100, HIDDEN = 36;
    /** How long a city stays short of one that was killed, ticks. */
    private static final long GRIEF = 24000;
    private static final Map<Cities.Cell, Long> KILLED = new HashMap<>();

    @SubscribeEvent
    public static void look(TickEvent.PlayerTickEvent e) {
        if (e.phase != TickEvent.Phase.END || !(e.player instanceof ServerPlayer p) || (p.tickCount + p.getId() * 7) % 40 != 0 || p.isSpectator()) return;
        ServerLevel level = p.serverLevel();
        if (!level.getGameRules().getBoolean(GameRules.RULE_DOMOBSPAWNING)) return;
        Cities.Cell c = Calm.at(level, p.getX(), p.getY(), p.getZ(), 60, 24);
        if (c == null) return;
        // whoever lives here has to be back in the world before anybody is missed
        int cx = p.chunkPosition().x, cz = p.chunkPosition().z, far = Math.min(ROUND >> 4, level.getServer().getPlayerList().getViewDistance() - 1);
        for (int i = -far; i <= far; i++) for (int k = -far; k <= far; k++) if (!level.areEntitiesLoaded(ChunkPos.asLong(cx + i, cz + k))) return;
        int near = level.getEntitiesOfClass(Sunback.class, p.getBoundingBox().inflate(ROUND, 120, ROUND)).size();
        Long killed = KILLED.get(c);
        int many = MANY;
        if (killed != null) {
            if (level.getGameTime() - killed < GRIEF) many -= 2;
            else KILLED.remove(c);
        }
        // the first few come at once, the last take their time
        if (near >= many || level.random.nextInt(1 + 3 * near) != 0) return;
        City city = c.ready();
        if (city != null) settle(level, p, city);
    }

    private static void settle(ServerLevel level, ServerPlayer p, City city) {
        RandomSource r = level.random;
        BlockPos.MutableBlockPos at = new BlockPos.MutableBlockPos();
        for (int n = 0; n < 24; n++) {
            double a = r.nextDouble() * Math.PI * 2, d = HIDDEN + r.nextDouble() * (ROUND - HIDDEN - 8);
            int x = (int) (p.getX() + Math.cos(a) * d), z = (int) (p.getZ() + Math.sin(a) * d);
            if (city.outside(x, z) > 0 || !level.isPositionEntityTicking(at.set(x, 0, z))) continue;
            int y = level.getHeight(Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, x, z);
            if (y < city.level(x, z) - 6 || ClimbNodeEvaluator.classify(level, x, y, z, 3, 2, 3) != ClimbNodeEvaluator.FLOOR) continue;
            if (level.getNearestPlayer(x, y, z, HIDDEN, false) != null) continue;
            if (seen(level, new Vec3(x + 1.5, y + 1.2, z + 1.5))) continue;
            Sunback s = Lizards.SUNBACK.get().create(level);
            if (s == null) return;
            s.moveTo(x + 1.5, y, z + 1.5, r.nextFloat() * 360, 0);
            if (!level.noCollision(s) || !level.getEntitiesOfClass(Sunback.class, s.getBoundingBox().inflate(12)).isEmpty()) continue;
            s.finalizeSpawn(level, level.getCurrentDifficultyAt(at.set(x, y, z)), MobSpawnType.STRUCTURE, null, null);
            level.addFreshEntity(s);
            return;
        }
    }

    /** Whether anybody looks that way with nothing between. */
    private static boolean seen(ServerLevel level, Vec3 at) {
        for (ServerPlayer p : level.players()) {
            if (p.isSpectator() || p.position().distanceToSqr(at) > 160 * 160) continue;
            if (level.clip(new ClipContext(p.getEyePosition(), at, ClipContext.Block.VISUAL, ClipContext.Fluid.NONE, p)).getType() == HitResult.Type.MISS) return true;
        }
        return false;
    }

    @SubscribeEvent
    public static void died(LivingDeathEvent e) {
        if (!(e.getEntity() instanceof Sunback s) || !(s.level() instanceof ServerLevel level)) return;
        Cities.Cell c = Calm.at(level, s.getX(), s.getY(), s.getZ(), 60, 40);
        if (c != null) KILLED.put(c, level.getGameTime());
    }

    @SubscribeEvent
    public static void stopped(ServerStoppedEvent e) { KILLED.clear(); }
}
