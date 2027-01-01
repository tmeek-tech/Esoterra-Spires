package com.esoterra.spires;

import com.esoterra.spires.lizard.Lizards;
import com.esoterra.spires.net.Channel;
import com.esoterra.spires.world.Before;
import com.esoterra.spires.world.Calm;
import com.esoterra.spires.world.Cities;
import com.esoterra.spires.world.DepthsLand;
import com.esoterra.spires.world.DevLand;
import com.esoterra.spires.world.Lands;
import com.esoterra.spires.world.SpiresStructures;
import com.mojang.logging.LogUtils;
import net.minecraftforge.common.MinecraftForge;
import net.minecraftforge.event.RegisterCommandsEvent;
import net.minecraftforge.event.server.ServerStoppedEvent;
import net.minecraftforge.eventbus.api.IEventBus;
import net.minecraftforge.fml.ModLoadingContext;
import net.minecraftforge.fml.common.Mod;
import net.minecraftforge.fml.config.ModConfig;
import net.minecraftforge.fml.event.lifecycle.FMLLoadCompleteEvent;
import net.minecraftforge.fml.javafmlmod.FMLJavaModLoadingContext;
import org.slf4j.Logger;

/** Esoterra: Spires. */
@Mod(Spires.MOD_ID)
public final class Spires {
    public static final String MOD_ID = "esoterra_spires";
    public static final Logger LOGGER = LogUtils.getLogger();

    public Spires() {
        IEventBus bus = FMLJavaModLoadingContext.get().getModEventBus();
        SpiresStructures.register(bus);
        Calm.register(bus);
        Lizards.register(bus);
        Channel.register();
        bus.addListener((FMLLoadCompleteEvent e) -> e.enqueueWork(DepthsLand::meet));
        ModLoadingContext.get().registerConfig(ModConfig.Type.CLIENT, SpiresConfig.CLIENT);
        MinecraftForge.EVENT_BUS.addListener(Lands::listen);
        MinecraftForge.EVENT_BUS.addListener(Before::listen);
        MinecraftForge.EVENT_BUS.addListener((ServerStoppedEvent e) -> Cities.forget());
        MinecraftForge.EVENT_BUS.addListener((RegisterCommandsEvent e) -> DevLand.register(e.getDispatcher()));
    }
}
