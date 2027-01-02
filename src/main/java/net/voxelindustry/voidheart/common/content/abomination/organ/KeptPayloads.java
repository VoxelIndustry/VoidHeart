package net.voxelindustry.voidheart.common.content.abomination.organ;

import net.fabricmc.fabric.api.networking.v1.PayloadTypeRegistry;
import net.fabricmc.fabric.api.networking.v1.ServerPlayNetworking;
import net.minecraft.core.UUIDUtil;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.chat.Component;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.Identifier;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;
import net.voxelindustry.voidheart.common.content.abomination.Abomination;
import net.voxelindustry.voidheart.common.content.abomination.AbominationLegacy;
import net.voxelindustry.voidheart.common.content.abomination.AbominationMemoir;
import net.voxelindustry.voidheart.common.content.abomination.AbominationRoster;
import net.voxelindustry.voidheart.common.content.abomination.RosterPlace;
import net.voxelindustry.voidheart.common.content.conquest.factory.ScoreWriting;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

import static net.voxelindustry.voidheart.VoidHeart.MODID;

/** What the organ's Kept and Legacy lists send besides their plates' presses, which carry only a number. */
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

    /** Asks the organ open to lay the making of this lost creature of the viewer's again. */
    public record Recreate(UUID body) implements CustomPacketPayload
    {
        public static final Type<Recreate> TYPE = new Type<>(Identifier.fromNamespaceAndPath(MODID, "legacy_recreate"));

        public static final StreamCodec<RegistryFriendlyByteBuf, Recreate> STREAM_CODEC = UUIDUtil.STREAM_CODEC.<RegistryFriendlyByteBuf>cast()
                .map(Recreate::new, Recreate::body);

        @Override
        public Type<? extends CustomPacketPayload> type()
        {
            return TYPE;
        }

        public static void handle(Recreate recreate, ServerPlayNetworking.Context context)
        {
            var viewer = context.player();
            if (viewer.containerMenu instanceof AmalgamationOrganMenu menu && menu.stillValid(viewer))
                AbominationLegacy.get(viewer.level().getServer()).find(viewer.getUUID(), recreate.body()).ifPresent(entry -> menu.layAgain(viewer, entry.design()));
        }
    }

    /** Asks the organ open to write this lost creature of the viewer's out as a soldier's score. */
    public record Write(UUID body) implements CustomPacketPayload
    {
        public static final Type<Write> TYPE = new Type<>(Identifier.fromNamespaceAndPath(MODID, "legacy_write"));

        public static final StreamCodec<RegistryFriendlyByteBuf, Write> STREAM_CODEC = UUIDUtil.STREAM_CODEC.<RegistryFriendlyByteBuf>cast()
                .map(Write::new, Write::body);

        @Override
        public Type<? extends CustomPacketPayload> type()
        {
            return TYPE;
        }

        public static void handle(Write write, ServerPlayNetworking.Context context)
        {
            var viewer = context.player();
            if (viewer.containerMenu instanceof AmalgamationOrganMenu menu && menu.stillValid(viewer))
                AbominationLegacy.get(viewer.level().getServer()).find(viewer.getUUID(), write.body())
                        .ifPresent(entry -> ScoreWriting.write(viewer, entry.design(), entry.name().orElse(""), menu.getPos()));
        }
    }

    /** What the viewer of an open organ has lost, sent again as they lose another or one grows back. */
    public record Legacy(List<AbominationLegacy.Entry> entries) implements CustomPacketPayload
    {
        public static final Type<Legacy> TYPE = new Type<>(Identifier.fromNamespaceAndPath(MODID, "legacy"));

        public static final StreamCodec<RegistryFriendlyByteBuf, Legacy> STREAM_CODEC = AbominationLegacy.Entry.LIST_STREAM_CODEC.map(Legacy::new, Legacy::entries);

        @Override
        public Type<? extends CustomPacketPayload> type()
        {
            return TYPE;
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
            var clean = AbominationRoster.cleanName(name);
            if (!clean.isEmpty())
                AbominationRoster.get(server).remember(viewer.getUUID(), body, new AbominationMemoir.Event(AbominationMemoir.Moment.NAMED,
                        viewer.level().getGameTime(), Optional.of(Component.literal(clean))));
            for (var level : server.getAllLevels())
                if (level.getEntity(body) instanceof Abomination creature && creature.isAlive())
                    creature.rename(name);
        });
    }

    /** Shows a maker's lost creatures as they now stand in the organ they have open, if any. */
    public static void refreshLegacy(MinecraftServer server, UUID maker)
    {
        if (server.getPlayerList().getPlayer(maker) instanceof ServerPlayer player && player.containerMenu instanceof AmalgamationOrganMenu)
            ServerPlayNetworking.send(player, new Legacy(AbominationLegacy.get(server).of(maker)));
    }

    public static void register()
    {
        PayloadTypeRegistry.serverboundPlay().register(Rename.TYPE, Rename.STREAM_CODEC);
        ServerPlayNetworking.registerGlobalReceiver(Rename.TYPE, Rename::handle);
        PayloadTypeRegistry.serverboundPlay().register(Recreate.TYPE, Recreate.STREAM_CODEC);
        ServerPlayNetworking.registerGlobalReceiver(Recreate.TYPE, Recreate::handle);
        PayloadTypeRegistry.serverboundPlay().register(Write.TYPE, Write.STREAM_CODEC);
        ServerPlayNetworking.registerGlobalReceiver(Write.TYPE, Write::handle);
        PayloadTypeRegistry.clientboundPlay().register(Legacy.TYPE, Legacy.STREAM_CODEC);
    }
}
