package com.esoterra.spires.world;

import com.esoterra.spires.Spires;
import com.esoterra.spires.city.City;
import com.esoterra.spires.net.Channel;
import net.minecraft.core.particles.ParticleType;
import net.minecraft.core.particles.SimpleParticleType;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.MobCategory;
import net.minecraft.world.entity.MobSpawnType;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.event.entity.EntityJoinLevelEvent;
import net.minecraftforge.event.entity.living.MobSpawnEvent;
import net.minecraftforge.event.entity.player.PlayerEvent;
import net.minecraftforge.eventbus.api.IEventBus;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;
import net.minecraftforge.registries.DeferredRegister;
import net.minecraftforge.registries.ForgeRegistries;
import net.minecraftforge.registries.RegistryObject;

import java.util.HashMap;
import java.util.Map;
import java.util.UUID;

/** What keeps a city quiet: nothing hostile comes into being in it, and those who walk in are told where they are. */
@Mod.EventBusSubscriber(modid = Spires.MOD_ID)
public final class Calm {
    private Calm() {}

    private static final DeferredRegister<SoundEvent> SOUNDS = DeferredRegister.create(ForgeRegistries.SOUND_EVENTS, Spires.MOD_ID);
    private static final DeferredRegister<ParticleType<?>> PARTICLES = DeferredRegister.create(ForgeRegistries.PARTICLE_TYPES, Spires.MOD_ID);
    public static final RegistryObject<SoundEvent> WIND = sound("ambient.city.wind"), RINGS = sound("ambient.city.rings"), GLASS = sound("ambient.city.glass");
    public static final RegistryObject<SimpleParticleType> MOTE = PARTICLES.register("mote", () -> new SimpleParticleType(false));

    private static RegistryObject<SoundEvent> sound(String id) { return SOUNDS.register(id, () -> SoundEvent.createVariableRangeEvent(new ResourceLocation(Spires.MOD_ID, id))); }

    public static void register(IEventBus bus) {
        SOUNDS.register(bus);
        PARTICLES.register(bus);
    }

    /** The city a place is in or close to, as far as that can be told without its plan: by the square it stands in. */
    @javax.annotation.Nullable
    private static Cities.Cell round(ServerLevel level, double x, double z, double out) {
        Cities.World w = Cities.world(level);
        if (w == null || !level.structureManager().shouldGenerateStructures()) return null;
        int bx = (int) Math.floor(x), bz = (int) Math.floor(z);
        Cities.Cell c = w.known(bx, bz);
        return c != null && c.reaches(bx, bz, (int) out) ? c : null;
    }

    /** The city whose air a place is in: within its walls or close outside them, and not down in the caves under it. */
    @javax.annotation.Nullable
    static Cities.Cell at(ServerLevel level, double x, double y, double z, double out, double under) {
        Cities.Cell c = round(level, x, z, out);
        City city = c == null ? null : c.ready();
        return city != null && city.outside(x, z) < out && y > city.level((int) Math.floor(x), (int) Math.floor(z)) - under ? c : null;
    }

    /** Whether a place is in a city on the land or in one of those below. While a city's plan is not at hand all of its square counts. */
    private static boolean in(ServerLevel level, double x, double y, double z) {
        Cities.Cell c = round(level, x, z, 20);
        return c != null && (c.ready() == null || at(level, x, y, z, 20, 12) != null) || DeepCities.at(level, x, y, z, 6) != null;
    }

    private static boolean uncalled(@javax.annotation.Nullable MobSpawnType why) {
        return why == MobSpawnType.NATURAL || why == MobSpawnType.CHUNK_GENERATION || why == MobSpawnType.PATROL || why == MobSpawnType.REINFORCEMENT;
    }

    /**
     * No monster is born of the dark here, whichever mod wants it: neither by the night's own spawning nor from a patrol or a sleepless player's sky.
     * Spawners, eggs and commands are somebody's will and stay as they are, and so do the wardens of the ancient cities: those are called.
     */
    @SubscribeEvent
    public static void spawn(MobSpawnEvent.FinalizeSpawn e) {
        if (uncalled(e.getSpawnType()) && e.getEntity().getType().getCategory() == MobCategory.MONSTER && in(e.getLevel().getLevel(), e.getX(), e.getY(), e.getZ())) e.setSpawnCancelled(true);
    }

    /** Those that a mod sets down by itself, past the game's own asking, such as the crawlers of the Blue Reaches. */
    @SubscribeEvent
    public static void join(EntityJoinLevelEvent e) {
        if (e.loadedFromDisk() || !(e.getLevel() instanceof ServerLevel l) || !(e.getEntity() instanceof Mob m) || !uncalled(m.getSpawnType()) || m.getType().getCategory() != MobCategory.MONSTER) return;
        if (in(l, m.getX(), m.getY(), m.getZ())) e.setCanceled(true);
    }

    /** The city each player is in: a cell of those on the land, or the place of one below. */
    private static final Map<UUID, Object> IN = new HashMap<>();

    @SubscribeEvent
    public static void walk(TickEvent.PlayerTickEvent e) {
        if (e.phase != TickEvent.Phase.END || !(e.player instanceof ServerPlayer p) || (p.tickCount + p.getId()) % 20 != 0) return;
        Cities.Cell near = round(p.serverLevel(), p.getX(), p.getZ(), 8);
        // its plan will be at hand in a moment
        if (near != null && near.ready() == null) return;
        Object was = IN.get(p.getUUID()), now = at(p.serverLevel(), p.getX(), p.getY(), p.getZ(), was == null ? 0 : 8, 8);
        if (now == null) now = DeepCities.at(p.serverLevel(), p.getX(), p.getY(), p.getZ(), was == null ? 0 : 6);
        if (java.util.Objects.equals(was, now)) return;
        if (now == null) IN.remove(p.getUUID());
        else IN.put(p.getUUID(), now);
        if (now instanceof Cities.Cell c) Channel.tell(p, Channel.Air.LAND, Names.of(c.found.seed()));
        else if (now instanceof DeepCities.Place d) Channel.tell(p, d.kind() == DeepCities.Kind.GARDENS ? Channel.Air.GARDENS : Channel.Air.REACHES, Names.of(d.seed()));
        else Channel.tell(p, Channel.Air.NONE, "");
    }

    @SubscribeEvent
    public static void rest(TickEvent.ServerTickEvent e) {
        if (e.phase == TickEvent.Phase.END && e.getServer().getTickCount() % 600 == 0) DeepCities.rest();
    }

    @SubscribeEvent
    public static void gone(PlayerEvent.PlayerLoggedOutEvent e) { IN.remove(e.getEntity().getUUID()); }
}
