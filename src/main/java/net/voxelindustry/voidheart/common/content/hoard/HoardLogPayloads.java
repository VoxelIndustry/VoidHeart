package net.voxelindustry.voidheart.common.content.hoard;

import net.fabricmc.fabric.api.networking.v1.PayloadTypeRegistry;
import net.fabricmc.fabric.api.networking.v1.ServerPlayNetworking;
import net.fabricmc.fabric.api.transfer.v1.item.ItemVariant;
import net.minecraft.core.UUIDUtil;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.Identifier;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

import static net.voxelindustry.voidheart.VoidHeart.MODID;

/**
 * A covenant's log as its members read it in the hoard screen: whether there is one to read, and its events, newest first, sent a page at a time as
 * the reader scrolls further down.
 */
public final class HoardLogPayloads
{
    /**
     * One kind of move of one thing. An item the reader doesn't know comes as neither item nor aspect, so it is never sent to them.
     *
     * @param aspect the essence's aspect id, when the thing is essence
     */
    public record Line(HoardLedger.Kind kind, Optional<ItemVariant> item, Optional<Identifier> aspect, long count)
    {
        static final StreamCodec<RegistryFriendlyByteBuf, Line> STREAM_CODEC = StreamCodec.composite(
                ByteBufCodecs.VAR_INT.map(index -> HoardLedger.Kind.values()[index], HoardLedger.Kind::ordinal), Line::kind,
                ByteBufCodecs.optional(ItemVariant.PACKET_CODEC), Line::item,
                ByteBufCodecs.optional(Identifier.STREAM_CODEC), Line::aspect,
                ByteBufCodecs.VAR_LONG, Line::count,
                Line::new);

        public boolean veiled()
        {
            return item.isEmpty() && aspect.isEmpty();
        }
    }

    /**
     * One member's moves in one period, or a whole day.
     *
     * @param name the member's name, empty when the server knows none
     */
    public record Event(long start, boolean day, UUID member, String name, List<Line> lines)
    {
        static final StreamCodec<RegistryFriendlyByteBuf, Event> STREAM_CODEC = StreamCodec.composite(
                ByteBufCodecs.VAR_LONG, Event::start,
                ByteBufCodecs.BOOL, Event::day,
                UUIDUtil.STREAM_CODEC, Event::member,
                ByteBufCodecs.STRING_UTF8, Event::name,
                Line.STREAM_CODEC.apply(ByteBufCodecs.list()), Event::lines,
                Event::new);

        public HoardLedger.Cursor cursor()
        {
            return new HoardLedger.Cursor(start, member);
        }
    }

    /**
     * Events of the log, the newest first when fresh, else the next ones after those already sent.
     *
     * @param available whether the reader has a covenant's log to read here
     * @param more      whether older events are left to send
     */
    public record Entries(int containerId, boolean available, boolean fresh, List<Event> events, boolean more) implements CustomPacketPayload
    {
        public static final Type<Entries> TYPE = new Type<>(Identifier.fromNamespaceAndPath(MODID, "hoard_log_entries"));

        public static final StreamCodec<RegistryFriendlyByteBuf, Entries> STREAM_CODEC = StreamCodec.composite(
                ByteBufCodecs.VAR_INT, Entries::containerId,
                ByteBufCodecs.BOOL, Entries::available,
                ByteBufCodecs.BOOL, Entries::fresh,
                Event.STREAM_CODEC.apply(ByteBufCodecs.list()), Entries::events,
                ByteBufCodecs.BOOL, Entries::more,
                Entries::new);

        @Override
        public Type<? extends CustomPacketPayload> type()
        {
            return TYPE;
        }
    }

    /**
     * Asks for the log's newest events, or for the next ones after the last the reader holds.
     */
    public record Ask(int containerId, Optional<Long> afterStart, Optional<UUID> afterMember) implements CustomPacketPayload
    {
        public static final Type<Ask> TYPE = new Type<>(Identifier.fromNamespaceAndPath(MODID, "hoard_log_ask"));

        public static final StreamCodec<RegistryFriendlyByteBuf, Ask> STREAM_CODEC = StreamCodec.composite(
                ByteBufCodecs.VAR_INT, Ask::containerId,
                ByteBufCodecs.optional(ByteBufCodecs.VAR_LONG), Ask::afterStart,
                ByteBufCodecs.optional(UUIDUtil.STREAM_CODEC), Ask::afterMember,
                Ask::new);

        public static Ask newest(int containerId)
        {
            return new Ask(containerId, Optional.empty(), Optional.empty());
        }

        public static Ask after(int containerId, HoardLedger.Cursor cursor)
        {
            return new Ask(containerId, Optional.of(cursor.start()), Optional.of(cursor.member()));
        }

        Optional<HoardLedger.Cursor> cursor()
        {
            return afterStart.flatMap(start -> afterMember.map(member -> new HoardLedger.Cursor(start, member)));
        }

        @Override
        public Type<? extends CustomPacketPayload> type()
        {
            return TYPE;
        }

        static void handle(Ask ask, ServerPlayNetworking.Context context)
        {
            if (context.player().containerMenu instanceof HoardMenu menu && menu.containerId == ask.containerId() && menu.log() != null)
                menu.log().ask(ask.cursor().orElse(null));
        }
    }

    private HoardLogPayloads()
    {
    }

    static void register()
    {
        PayloadTypeRegistry.clientboundPlay().register(Entries.TYPE, Entries.STREAM_CODEC);
        PayloadTypeRegistry.serverboundPlay().register(Ask.TYPE, Ask.STREAM_CODEC);
        ServerPlayNetworking.registerGlobalReceiver(Ask.TYPE, Ask::handle);
    }
}
