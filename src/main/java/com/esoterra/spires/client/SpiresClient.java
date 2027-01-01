package com.esoterra.spires.client;

import com.esoterra.spires.Spires;
import com.esoterra.spires.lizard.Lizards;
import com.esoterra.spires.world.Calm;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.client.event.EntityRenderersEvent;
import net.minecraftforge.client.event.RegisterParticleProvidersEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;

/** What only a player's own game needs: the motes in the air, and how the lizards are drawn. */
@Mod.EventBusSubscriber(modid = Spires.MOD_ID, bus = Mod.EventBusSubscriber.Bus.MOD, value = Dist.CLIENT)
public final class SpiresClient {
    private SpiresClient() {}

    @SubscribeEvent
    public static void particles(RegisterParticleProvidersEvent e) { e.registerSpriteSet(Calm.MOTE.get(), MoteParticle.Maker::new); }

    @SubscribeEvent
    public static void renderers(EntityRenderersEvent.RegisterRenderers e) { e.registerEntityRenderer(Lizards.SUNBACK.get(), SunbackRenderer::new); }
}
