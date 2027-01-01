package com.esoterra.spires.world;

import com.esoterra.spires.Spires;
import net.minecraft.core.registries.Registries;
import net.minecraft.world.level.levelgen.feature.Feature;
import net.minecraft.world.level.levelgen.structure.StructureType;
import net.minecraft.world.level.levelgen.structure.pieces.StructurePieceType;
import net.minecraft.world.level.levelgen.structure.placement.StructurePlacementType;
import net.minecraftforge.eventbus.api.IEventBus;
import net.minecraftforge.registries.DeferredRegister;
import net.minecraftforge.registries.RegistryObject;

/** The cities as the game knows them. */
public final class SpiresStructures {
    private SpiresStructures() {}

    private static final DeferredRegister<StructureType<?>> TYPES = DeferredRegister.create(Registries.STRUCTURE_TYPE, Spires.MOD_ID);
    private static final DeferredRegister<StructurePieceType> PIECES = DeferredRegister.create(Registries.STRUCTURE_PIECE, Spires.MOD_ID);
    private static final DeferredRegister<StructurePlacementType<?>> PLACEMENTS = DeferredRegister.create(Registries.STRUCTURE_PLACEMENT, Spires.MOD_ID);
    private static final DeferredRegister<Feature<?>> FEATURES = DeferredRegister.create(Registries.FEATURE, Spires.MOD_ID);

    public static final RegistryObject<StructureType<CityStructure>> CITY = TYPES.register("city", () -> () -> CityStructure.CODEC);
    public static final RegistryObject<StructureType<GardensStructure>> GARDENS = TYPES.register("gardens_city", () -> () -> GardensStructure.CODEC);
    public static final RegistryObject<StructurePieceType> PIECE = PIECES.register("city", () -> (StructurePieceType.ContextlessType) CityPiece::new);
    public static final RegistryObject<StructurePieceType> DEEP_PIECE = PIECES.register("deep_city", () -> (StructurePieceType.ContextlessType) DeepPiece::new);
    public static final RegistryObject<StructurePlacementType<CityPlacement>> PLACEMENT = PLACEMENTS.register("city", () -> () -> CityPlacement.CODEC);
    public static final RegistryObject<CityFeature> BUILDER = FEATURES.register("city", CityFeature::new);
    public static final RegistryObject<DustFeature> DUST = FEATURES.register("dust", DustFeature::new);

    public static void register(IEventBus bus) {
        TYPES.register(bus);
        PIECES.register(bus);
        PLACEMENTS.register(bus);
        FEATURES.register(bus);
    }
}
