package com.esoterra.spires.lizard;

import com.esoterra.spires.Spires;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.MobCategory;
import net.minecraft.world.item.CreativeModeTabs;
import net.minecraft.world.item.Item;
import net.minecraftforge.common.ForgeSpawnEggItem;
import net.minecraftforge.event.BuildCreativeModeTabContentsEvent;
import net.minecraftforge.event.entity.EntityAttributeCreationEvent;
import net.minecraftforge.eventbus.api.IEventBus;
import net.minecraftforge.registries.DeferredRegister;
import net.minecraftforge.registries.RegistryObject;

/** The lizards of the cities as the game knows them. */
public final class Lizards {
    private Lizards() {}

    private static final DeferredRegister<EntityType<?>> ENTITIES = DeferredRegister.create(Registries.ENTITY_TYPE, Spires.MOD_ID);
    private static final DeferredRegister<Item> ITEMS = DeferredRegister.create(Registries.ITEM, Spires.MOD_ID);
    private static final DeferredRegister<SoundEvent> SOUNDS = DeferredRegister.create(Registries.SOUND_EVENT, Spires.MOD_ID);

    public static final RegistryObject<EntityType<Sunback>> SUNBACK = ENTITIES.register("sunback", () -> EntityType.Builder.<Sunback>of(Sunback::new, MobCategory.CREATURE)
            .sized(2.85F, 1.95F).clientTrackingRange(10).updateInterval(2).build("sunback"));
    public static final RegistryObject<Item> EGG = ITEMS.register("sunback_spawn_egg", () -> new ForgeSpawnEggItem(SUNBACK, 0x6E6B49, 0xD89A3E, new Item.Properties()));

    static final RegistryObject<SoundEvent> RUMBLES = sound("ambient"), HURT = sound("hurt"), DIES = sound("death");

    private static RegistryObject<SoundEvent> sound(String of) {
        String id = "entity.sunback." + of;
        return SOUNDS.register(id, () -> SoundEvent.createVariableRangeEvent(new ResourceLocation(Spires.MOD_ID, id)));
    }

    public static void register(IEventBus bus) {
        SOUNDS.register(bus);
        ENTITIES.register(bus);
        ITEMS.register(bus);
        bus.addListener((EntityAttributeCreationEvent e) -> e.put(SUNBACK.get(), Sunback.attributes().build()));
        bus.addListener((BuildCreativeModeTabContentsEvent e) -> {
            if (e.getTabKey() == CreativeModeTabs.SPAWN_EGGS) e.accept(EGG);
        });
    }
}
