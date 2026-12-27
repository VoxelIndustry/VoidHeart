package net.voxelindustry.voidheart.common.content.hoard.shelf;

import net.fabricmc.fabric.api.networking.v1.PayloadTypeRegistry;
import net.fabricmc.fabric.api.networking.v1.ServerPlayNetworking;
import net.fabricmc.fabric.api.transfer.v1.item.ItemVariant;
import net.minecraft.core.BlockPos;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.Identifier;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.phys.Vec3;
import net.voxelindustry.voidheart.common.content.hoard.HoardPayloads;

import java.util.List;

import static net.voxelindustry.voidheart.VoidHeart.MODID;

/** What passes between a Hoard Shelf's screen and the shelf. What it shows and keeps its places for is on its tile already. */
public final class ShelfPayloads
{
    /**
     * What is told of a shelf.
     *
     * @param opens    whether this opens the screen, rather than bringing one that stands open up to date
     * @param reached  whether it reaches a hoard at all
     * @param mayWiden whether the viewer may turn it to their covenant's hoard, or back
     * @param kinds    every kind of the hoard it could show
     */
    public record Told(BlockPos shelf, boolean opens, boolean reached, boolean mayWiden, List<HoardPayloads.Entry> kinds) implements CustomPacketPayload
    {
        public static final Type<Told> TYPE = new Type<>(Identifier.fromNamespaceAndPath(MODID, "shelf_told"));

        public static final StreamCodec<RegistryFriendlyByteBuf, Told> STREAM_CODEC = StreamCodec.composite(
                BlockPos.STREAM_CODEC, Told::shelf,
                ByteBufCodecs.BOOL, Told::opens,
                ByteBufCodecs.BOOL, Told::reached,
                ByteBufCodecs.BOOL, Told::mayWiden,
                HoardPayloads.Entry.STREAM_CODEC.apply(ByteBufCodecs.list()), Told::kinds,
                Told::new);

        @Override
        public Type<? extends CustomPacketPayload> type()
        {
            return TYPE;
        }
    }

    public enum Act
    {
        /** Only asks how it stands now. */
        ASK,
        /** Keeps the place numbered for the kind, or for none when it is blank. */
        KEEP,
        /** Follows the category numbered. */
        FOLLOW,
        /** Turns it to its placer's covenant's hoard, or back. */
        WIDEN
    }

    /** @param number a place or a category, as the act has it */
    public record Change(BlockPos shelf, Act act, int number, ItemVariant kind) implements CustomPacketPayload
    {
        public static final Type<Change> TYPE = new Type<>(Identifier.fromNamespaceAndPath(MODID, "shelf_change"));

        public static final StreamCodec<RegistryFriendlyByteBuf, Change> STREAM_CODEC = StreamCodec.composite(
                BlockPos.STREAM_CODEC, Change::shelf,
                ByteBufCodecs.idMapper(index -> Act.values()[Math.floorMod(index, Act.values().length)], Act::ordinal), Change::act,
                ByteBufCodecs.VAR_INT, Change::number,
                ItemVariant.PACKET_CODEC, Change::kind,
                Change::new);

        @Override
        public Type<? extends CustomPacketPayload> type()
        {
            return TYPE;
        }
    }

    /** How far from it a shelf's screen still answers. */
    public static final double REACH = 8;

    private ShelfPayloads()
    {
    }

    public static void register()
    {
        PayloadTypeRegistry.clientboundPlay().register(Told.TYPE, Told.STREAM_CODEC);
        PayloadTypeRegistry.serverboundPlay().register(Change.TYPE, Change.STREAM_CODEC);
        ServerPlayNetworking.registerGlobalReceiver(Change.TYPE, (change, context) -> answer(context.player(), change));
    }

    private static void answer(ServerPlayer player, Change change)
    {
        var level = player.level();
        if (player.isSpectator() || !level.isLoaded(change.shelf()) || !player.position().closerThan(Vec3.atCenterOf(change.shelf()), REACH)
                || !(level.getBlockEntity(change.shelf()) instanceof HoardShelfTile shelf) || !shelf.serves(player))
            return;
        int number = change.number();
        switch (change.act())
        {
            case ASK ->
            {
            }
            case KEEP ->
            {
                if (number >= 0 && number < ShelfLayout.PLACES)
                    shelf.keep(player, number, change.kind());
            }
            case FOLLOW ->
            {
                if (number >= 0 && number < ShelfCategory.values().length)
                    shelf.follow(ShelfCategory.values()[number]);
            }
            case WIDEN -> shelf.toggleWidening(player);
        }
        shelf.tell(player, false);
    }
}
