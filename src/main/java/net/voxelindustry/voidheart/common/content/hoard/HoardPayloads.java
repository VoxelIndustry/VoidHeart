package net.voxelindustry.voidheart.common.content.hoard;

import io.netty.buffer.ByteBuf;
import net.fabricmc.fabric.api.networking.v1.PayloadTypeRegistry;
import net.fabricmc.fabric.api.networking.v1.ServerPlayNetworking;
import net.fabricmc.fabric.api.transfer.v1.item.ItemVariant;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.Identifier;
import net.minecraft.util.ByIdMap;

import java.util.List;
import java.util.function.IntFunction;

import static net.voxelindustry.voidheart.VoidHeart.MODID;

/**
 * The hoard view's traffic: the server sends what the hoard holds, in pages, with its essence reserve, whenever it changes; the client asks to take a stack or put back what
 * it carries.
 */
public final class HoardPayloads
{
    /** Kinds sent per page, so a large hoard never makes one packet too big. */
    static final int PAGE_SIZE = 512;

    public record Entry(ItemVariant variant, long count)
    {
        public static final StreamCodec<RegistryFriendlyByteBuf, Entry> STREAM_CODEC = StreamCodec.composite(
                ItemVariant.PACKET_CODEC, Entry::variant,
                ByteBufCodecs.VAR_LONG, Entry::count,
                Entry::new);
    }

    /**
     * One essence of a hoard's reserve: how much it holds, and the room of the vessels attuned to it.
     */
    public record Essence(Identifier aspect, long amount, long capacity)
    {
        static final StreamCodec<RegistryFriendlyByteBuf, Essence> STREAM_CODEC = StreamCodec.composite(
                Identifier.STREAM_CODEC, Essence::aspect,
                ByteBufCodecs.VAR_LONG, Essence::amount,
                ByteBufCodecs.VAR_LONG, Essence::capacity,
                Essence::new);
    }

    /**
     * Which of the viewer's hoards a page or a hand reaches: their own, or their covenant's. Every hoard screen shows both, the one its block opens onto
     * among them.
     */
    public static final int PERSONAL = 0;
    public static final int COVENANT = 1;
    public static final int SECTIONS = 2;

    /**
     * What one section shows besides its kinds: whether the viewer has it at all, whether it is the hoard the block opens onto, and the covenant's name.
     */
    public record Heading(boolean shown, boolean opened, String name)
    {
        static final StreamCodec<RegistryFriendlyByteBuf, Heading> STREAM_CODEC = StreamCodec.composite(
                ByteBufCodecs.BOOL, Heading::shown,
                ByteBufCodecs.BOOL, Heading::opened,
                ByteBufCodecs.STRING_UTF8, Heading::name,
                Heading::new);
    }

    /**
     * One page of what a section's hoard holds. The first page starts a new listing.
     */
    public record Page(int containerId, int section, Heading heading, int page, int pages, long total, long capacity, List<Entry> entries,
                       List<Essence> reserve, long freeRoom)
            implements CustomPacketPayload
    {
        public static final Type<Page> TYPE = new Type<>(Identifier.fromNamespaceAndPath(MODID, "hoard_page"));

        public static final StreamCodec<RegistryFriendlyByteBuf, Page> STREAM_CODEC = StreamCodec.composite(
                ByteBufCodecs.VAR_INT, Page::containerId,
                ByteBufCodecs.VAR_INT, Page::section,
                Heading.STREAM_CODEC, Page::heading,
                ByteBufCodecs.VAR_INT, Page::page,
                ByteBufCodecs.VAR_INT, Page::pages,
                ByteBufCodecs.VAR_LONG, Page::total,
                ByteBufCodecs.VAR_LONG, Page::capacity,
                Entry.STREAM_CODEC.apply(ByteBufCodecs.list()), Page::entries,
                Essence.STREAM_CODEC.apply(ByteBufCodecs.list()), Page::reserve,
                ByteBufCodecs.VAR_LONG, Page::freeRoom,
                Page::new);

        @Override
        public Type<? extends CustomPacketPayload> type()
        {
            return TYPE;
        }
    }

    /**
     * How much a click takes: onto the cursor a stack, half of one or a single item, or into the inventory a stack or as much as it has room for.
     */
    public enum Grab
    {
        STACK, HALF, ONE, BAG, FILL;

        private static final IntFunction<Grab> BY_ID = ByIdMap.continuous(Grab::ordinal, values(), ByIdMap.OutOfBoundsStrategy.ZERO);

        static final StreamCodec<ByteBuf, Grab> STREAM_CODEC = ByteBufCodecs.idMapper(BY_ID, Grab::ordinal);

        /**
         * @return whether what it takes goes into the inventory rather than onto the cursor
         */
        public boolean toInventory()
        {
            return this == BAG || this == FILL;
        }
    }

    /**
     * Takes some of one kind from a section's hoard, onto the cursor or into the inventory.
     */
    public record Take(int containerId, int section, ItemVariant variant, Grab grab) implements CustomPacketPayload
    {
        public static final Type<Take> TYPE = new Type<>(Identifier.fromNamespaceAndPath(MODID, "hoard_take"));

        public static final StreamCodec<RegistryFriendlyByteBuf, Take> STREAM_CODEC = StreamCodec.composite(
                ByteBufCodecs.VAR_INT, Take::containerId,
                ByteBufCodecs.VAR_INT, Take::section,
                ItemVariant.PACKET_CODEC, Take::variant,
                Grab.STREAM_CODEC, Take::grab,
                Take::new);

        @Override
        public Type<? extends CustomPacketPayload> type()
        {
            return TYPE;
        }

        static void handle(Take take, ServerPlayNetworking.Context context)
        {
            if (context.player().containerMenu instanceof HoardMenu menu && menu.containerId == take.containerId())
                menu.take(take.section(), take.variant(), take.grab());
        }
    }

    /**
     * Puts what the cursor carries into a section's hoard.
     */
    public record Put(int containerId, int section) implements CustomPacketPayload
    {
        public static final Type<Put> TYPE = new Type<>(Identifier.fromNamespaceAndPath(MODID, "hoard_put"));

        public static final StreamCodec<RegistryFriendlyByteBuf, Put> STREAM_CODEC = StreamCodec.composite(
                ByteBufCodecs.VAR_INT, Put::containerId,
                ByteBufCodecs.VAR_INT, Put::section,
                Put::new);

        @Override
        public Type<? extends CustomPacketPayload> type()
        {
            return TYPE;
        }

        static void handle(Put put, ServerPlayNetworking.Context context)
        {
            if (context.player().containerMenu instanceof HoardMenu menu && menu.containerId == put.containerId())
                menu.putCarried(put.section());
        }
    }

    private HoardPayloads()
    {
    }

    /**
     * The bag key: opens the hoard of a player wearing a Hoard Bag in its slot.
     */
    public record OpenBag() implements CustomPacketPayload
    {
        public static final Type<OpenBag> TYPE = new Type<>(Identifier.fromNamespaceAndPath(MODID, "hoard_bag_open"));

        public static final StreamCodec<RegistryFriendlyByteBuf, OpenBag> STREAM_CODEC = StreamCodec.unit(new OpenBag());

        @Override
        public Type<? extends CustomPacketPayload> type()
        {
            return TYPE;
        }

        static void handle(OpenBag open, ServerPlayNetworking.Context context)
        {
            var player = context.player();
            if (HoardBagItem.wearing(player) && !(player.containerMenu instanceof HoardMenu))
                HoardBagItem.open(player, HoardBagItem.wearing(player, true));
        }
    }

    static void register()
    {
        PayloadTypeRegistry.clientboundPlay().register(Page.TYPE, Page.STREAM_CODEC);
        PayloadTypeRegistry.serverboundPlay().register(Take.TYPE, Take.STREAM_CODEC);
        PayloadTypeRegistry.serverboundPlay().register(Put.TYPE, Put.STREAM_CODEC);
        ServerPlayNetworking.registerGlobalReceiver(Take.TYPE, Take::handle);
        ServerPlayNetworking.registerGlobalReceiver(Put.TYPE, Put::handle);
        PayloadTypeRegistry.serverboundPlay().register(OpenBag.TYPE, OpenBag.STREAM_CODEC);
        ServerPlayNetworking.registerGlobalReceiver(OpenBag.TYPE, OpenBag::handle);
    }
}
