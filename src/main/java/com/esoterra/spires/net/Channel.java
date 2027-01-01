package com.esoterra.spires.net;

import com.esoterra.spires.Spires;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.fml.DistExecutor;
import net.minecraftforge.network.NetworkDirection;
import net.minecraftforge.network.NetworkRegistry;
import net.minecraftforge.network.PacketDistributor;
import net.minecraftforge.network.simple.SimpleChannel;

import java.util.Optional;

/** The one thing the server tells players: that they came into a city, what kind of city it is and its name, or that they left it. */
public final class Channel {
    private Channel() {}

    /** The kinds of cities, by whose air they have. */
    public enum Air { NONE, LAND, REACHES, GARDENS }

    private static final String VERSION = "2";
    private static final SimpleChannel CHANNEL = NetworkRegistry.newSimpleChannel(new ResourceLocation(Spires.MOD_ID, "main"), () -> VERSION, VERSION::equals, VERSION::equals);

    public record InCity(Air air, String name) {
        static InCity read(FriendlyByteBuf b) { return new InCity(b.readEnum(Air.class), b.readUtf(64)); }

        void write(FriendlyByteBuf b) {
            b.writeEnum(air);
            b.writeUtf(name, 64);
        }
    }

    public static void register() {
        CHANNEL.registerMessage(0, InCity.class, InCity::write, InCity::read, (m, c) -> {
            c.get().enqueueWork(() -> DistExecutor.unsafeRunWhenOn(Dist.CLIENT, () -> () -> com.esoterra.spires.client.CityAir.tell(m.air, m.name)));
            c.get().setPacketHandled(true);
        }, Optional.of(NetworkDirection.PLAY_TO_CLIENT));
    }

    public static void tell(ServerPlayer p, Air air, String name) { CHANNEL.send(PacketDistributor.PLAYER.with(() -> p), new InCity(air, name)); }
}
