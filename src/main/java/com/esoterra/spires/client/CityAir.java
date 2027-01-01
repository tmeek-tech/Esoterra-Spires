package com.esoterra.spires.client;

import com.esoterra.spires.Spires;
import com.esoterra.spires.SpiresConfig;
import com.esoterra.spires.net.Channel.Air;
import com.esoterra.spires.world.Calm;
import net.minecraft.client.Minecraft;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.client.resources.sounds.AbstractTickableSoundInstance;
import net.minecraft.client.resources.sounds.SimpleSoundInstance;
import net.minecraft.client.resources.sounds.SoundInstance;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.util.Mth;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.LightLayer;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.client.event.ClientPlayerNetworkEvent;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;

/**
 * The air of a city, for a player who stands in one. On the land: a quiet wind in the stones, now and then one of the old rings humming far off, dust in the
 * light. In the Deep Gardens: hardly a sound, a glass singing somewhere once in a while, and sparks that rise from the beds. The ancient cities have none:
 * there one listens.
 */
@Mod.EventBusSubscriber(modid = Spires.MOD_ID, value = Dist.CLIENT)
public final class CityAir {
    private CityAir() {}

    /** Esoterra: Depths has a wind of its own over open land since 0.49.2: two would be one too many. */
    private static final boolean OTHER_WIND = net.minecraftforge.fml.ModList.get().getModContainerById("esoterra_depths")
            .map(m -> m.getModInfo().getVersion().compareTo(new org.apache.maven.artifact.versioning.DefaultArtifactVersion("0.49.2")) >= 0).orElse(false);
    /** The city the server says we are in, by its air. */
    private static Air air = Air.NONE;
    private static Wind wind;
    private static int untilRing = 200, untilGlass = 700;
    private static String lastName = "";
    private static long lastShown = Long.MIN_VALUE;

    /** The server's word: in a city, whose name it was, or out of it again. */
    public static void tell(Air of, String name) {
        air = of;
        Minecraft m = Minecraft.getInstance();
        if (of == Air.NONE || m.level == null || !SpiresConfig.NAMES.get()) return;
        long now = m.level.getGameTime();
        if (name.equals(lastName) && now - lastShown < 24000) return;
        lastName = name;
        lastShown = now;
        m.gui.setTimes(40, 70, 50);
        m.gui.setSubtitle(Component.literal(name).withStyle(s -> s.withColor(of == Air.GARDENS ? 0xEBA8F2 : of == Air.REACHES ? 0x8CC6D2 : 0xE9DFC4)));
        m.gui.setTitle(Component.empty());
    }

    @SubscribeEvent
    public static void left(ClientPlayerNetworkEvent.LoggingOut e) {
        air = Air.NONE;
        wind = null;
        lastShown = Long.MIN_VALUE;
        lastName = "";
    }

    @SubscribeEvent
    public static void tick(TickEvent.ClientTickEvent e) {
        Minecraft m = Minecraft.getInstance();
        if (e.phase != TickEvent.Phase.END || m.level == null || m.player == null || m.isPaused()) return;
        RandomSource r = m.level.random;
        if (air == Air.GARDENS) {
            if (SpiresConfig.SOUNDS.get() && --untilGlass <= 0) {
                untilGlass = 1400 + r.nextInt(2600);
                far(m, r, Calm.GLASS.get(), 0.45F, 3);
            }
            if (SpiresConfig.MOTES.get()) sparks(m, r);
        }
        if (air != Air.LAND) return;
        if (SpiresConfig.SOUNDS.get()) {
            if (!OTHER_WIND && (wind == null || !m.getSoundManager().isActive(wind) && wind.isStopped())) m.getSoundManager().play(wind = new Wind(m.player));
            if (--untilRing <= 0) {
                untilRing = 500 + r.nextInt(1100);
                far(m, r, Calm.RINGS.get(), 0.5F, 14);
            }
        }
        if (SpiresConfig.MOTES.get()) motes(m, r);
    }

    /** A sound from somewhere round about: one of the rings overhead, or a glass behind the walls. */
    private static void far(Minecraft m, RandomSource r, SoundEvent sound, float loud, double up) {
        double a = r.nextDouble() * Math.PI * 2, d = 24 + r.nextDouble() * 20;
        m.getSoundManager().play(new SimpleSoundInstance(sound, net.minecraft.sounds.SoundSource.AMBIENT, loud, 1, r, m.player.getX() + Math.cos(a) * d, m.player.getY() + up, m.player.getZ() + Math.sin(a) * d));
    }

    /** A few sparks in the colours of the Gardens, over whatever glows there. */
    private static void sparks(Minecraft m, RandomSource r) {
        if (r.nextInt(3) != 0) return;
        Level l = m.level;
        LocalPlayer p = m.player;
        double x = p.getX() + (r.nextDouble() - 0.5) * 30, y = p.getY() + r.nextDouble() * 10 - 4, z = p.getZ() + (r.nextDouble() - 0.5) * 30;
        BlockPos at = BlockPos.containing(x, y, z);
        if (l.getBlockState(at).isAir() && l.getBrightness(LightLayer.BLOCK, at) > 5) l.addParticle(Calm.MOTE.get(), x, y, z, 2 + r.nextInt(3), 0, 0);
    }

    private static void motes(Minecraft m, RandomSource r) {
        Level l = m.level;
        LocalPlayer p = m.player;
        boolean night = l.getSkyDarken() > 5 || l.dimensionType().hasFixedTime();
        if (l.isRaining() || r.nextInt(night ? 5 : 2) != 0) return;
        double x = p.getX() + (r.nextDouble() - 0.5) * 34, y = p.getY() + r.nextDouble() * 9 - 2, z = p.getZ() + (r.nextDouble() - 0.5) * 34;
        BlockPos at = BlockPos.containing(x, y, z);
        if (!l.getBlockState(at).isAir() || l.getBrightness(LightLayer.SKY, at) < 9) return;
        l.addParticle(Calm.MOTE.get(), x, y, z, night ? 1 : 0, 0, 0);
    }

    /** The wind: it comes up slowly as one enters and dies away outside; under a roof there is less of it. */
    private static final class Wind extends AbstractTickableSoundInstance {
        private final LocalPlayer player;
        private float to;

        Wind(LocalPlayer player) {
            super(Calm.WIND.get(), net.minecraft.sounds.SoundSource.AMBIENT, SoundInstance.createUnseededRandom());
            this.player = player;
            looping = true;
            delay = 0;
            volume = 0.01F;
            relative = true;
            attenuation = Attenuation.NONE;
        }

        @Override
        public void tick() {
            if (player.isRemoved() || Minecraft.getInstance().player != player) {
                stop();
                return;
            }
            int sky = player.level().getBrightness(LightLayer.SKY, player.blockPosition());
            to = air == Air.LAND && SpiresConfig.SOUNDS.get() ? 0.1F + 0.32F * Mth.clamp((sky - 3) / 12F, 0, 1) : 0;
            volume = Mth.lerp(0.02F, volume, to);
            if (to == 0 && volume < 0.005F) stop();
        }

        @Override
        public boolean canStartSilent() { return true; }
    }
}
