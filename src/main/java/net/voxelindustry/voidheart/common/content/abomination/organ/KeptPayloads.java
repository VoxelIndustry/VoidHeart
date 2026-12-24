package net.voxelindustry.voidheart.common.content.abomination.organ;

import net.fabricmc.fabric.api.networking.v1.PayloadTypeRegistry;
import net.fabricmc.fabric.api.networking.v1.ServerPlayNetworking;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.Identifier;
import net.minecraft.server.level.ServerPlayer;
import net.voxelindustry.voidheart.common.content.abomination.Abomination;
import net.voxelindustry.voidheart.common.content.abomination.AbominationRoster;
import net.voxelindustry.voidheart.common.content.abomination.RosterPlace;

import static net.voxelindustry.voidheart.VoidHeart.MODID;

/** What the organ's Kept roster sends besides its plates' presses, which carry no text. */
public final class KeptPayloads
{
    /** A name given from the roster to the viewer's creature in this place, empty to take its name away. */
    public record Rename(RosterPlace place, String name) implements CustomPacketPayload
    {
        public static final Type<Rename> TYPE = new Type<>(Identifier.fromNamespaceAndPath(MODID, "kept_rename"));

        public static final StreamCodec<RegistryFriendlyByteBuf, Rename> STREAM_CODEC = StreamCodec.composite(
                ByteBufCodecs.fromCodec(RosterPlace.CODEC), Rename::place,
                ByteBufCodecs.stringUtf8(AbominationRoster.NAME_LENGTH * 4), Rename::name,
                Rename::new);

        @Override
        public Type<? extends CustomPacketPayload> type()
        {
            return TYPE;
        }

        public static void handle(Rename rename, ServerPlayNetworking.Context context)
        {
            KeptPayloads.rename(context.player(), rename.place(), rename.name());
        }
    }

    private KeptPayloads()
    {
    }

    /** Names the viewer's creature in this place from an organ they have open: at once if it is loaded anywhere, else the next time it is found. */
    static void rename(ServerPlayer viewer, RosterPlace place, String name)
    {
        if (!(viewer.containerMenu instanceof AmalgamationOrganMenu))
            return;
        var server = viewer.level().getServer();
        AbominationRoster.get(server).rename(viewer.getUUID(), place, name).ifPresent(body ->
        {
            for (var level : server.getAllLevels())
                if (level.getEntity(body) instanceof Abomination creature && creature.isAlive())
                    creature.rename(name);
        });
    }

    public static void register()
    {
        PayloadTypeRegistry.serverboundPlay().register(Rename.TYPE, Rename.STREAM_CODEC);
        ServerPlayNetworking.registerGlobalReceiver(Rename.TYPE, Rename::handle);
    }
}
