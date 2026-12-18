package net.voxelindustry.voidheart.common.content.research;

import net.fabricmc.fabric.api.networking.v1.PayloadTypeRegistry;
import net.fabricmc.fabric.api.networking.v1.ServerPlayConnectionEvents;
import net.fabricmc.fabric.api.networking.v1.ServerPlayNetworking;
import net.minecraft.ChatFormatting;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.Tag;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.chat.ClickEvent;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.ComponentUtils;
import net.minecraft.network.chat.HoverEvent;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.Identifier;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.util.ByIdMap;
import net.minecraft.world.item.ItemStack;
import net.voxelindustry.voidheart.common.content.rune.Litanies;

import java.util.Map;
import java.util.Optional;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;

import static net.voxelindustry.voidheart.VoidHeart.MODID;

/**
 * A research page sent to chat: the sender's client asks, the server names the page to everyone, and a click on the name opens it in the reader's own
 * research, if it is in their sight. The server never judges the reader's sight; their client reads its own tree, as the read key does.
 */
public final class SharedPages
{
    /** The click a shared page's name carries, which every client handles itself and never sends on. */
    public static final Identifier READ = Identifier.fromNamespaceAndPath(MODID, "read_shared_page");

    /** The guides a page may name, as the repository's guides are kept on the client. */
    public static final Identifier CRYSTAL_HABITS = Identifier.fromNamespaceAndPath(MODID, "crystal_habits");

    /** Ticks between two pages one player may send, so a held click cannot flood the chat. */
    private static final int COOLDOWN = 60;

    private static final Map<UUID, Integer> LAST_SENT = new ConcurrentHashMap<>();

    public enum Kind
    {
        ITEM,
        LITANY,
        GUIDE;

        /** A kind no client should send reads as an item, rather than failing the packet. */
        static final java.util.function.IntFunction<Kind> BY_ID = ByIdMap.continuous(Kind::ordinal, values(), ByIdMap.OutOfBoundsStrategy.ZERO);

        String key()
        {
            return name().toLowerCase(java.util.Locale.ROOT);
        }

        static Optional<Kind> of(String key)
        {
            for (var kind : values())
            {
                if (kind.key().equals(key))
                    return Optional.of(kind);
            }
            return Optional.empty();
        }
    }

    /** What a click on a shared page's name opens. */
    public record Link(Kind kind, Identifier id)
    {
        public Tag toTag()
        {
            var tag = new CompoundTag();
            tag.putString("kind", kind.key());
            tag.putString("id", id.toString());
            return tag;
        }

        public static Optional<Link> fromTag(Optional<Tag> payload)
        {
            if (payload.isEmpty() || !(payload.get() instanceof CompoundTag tag))
                return Optional.empty();
            var kind = tag.getString("kind").flatMap(Kind::of);
            var id = tag.getString("id").map(Identifier::tryParse);
            if (kind.isEmpty() || id.isEmpty())
                return Optional.empty();
            return Optional.of(new Link(kind.get(), id.get()));
        }
    }

    /** Asks the server to name a page to everyone. */
    public record Share(Kind kind, Identifier id) implements CustomPacketPayload
    {
        public static final Type<Share> TYPE = new Type<>(Identifier.fromNamespaceAndPath(MODID, "share_page"));

        public static final StreamCodec<RegistryFriendlyByteBuf, Share> STREAM_CODEC = StreamCodec.composite(
                ByteBufCodecs.idMapper(Kind.BY_ID, Kind::ordinal), Share::kind,
                Identifier.STREAM_CODEC, Share::id,
                Share::new);

        @Override
        public Type<? extends CustomPacketPayload> type()
        {
            return TYPE;
        }

        static void handle(Share share, ServerPlayNetworking.Context context)
        {
            share(context.player(), new Link(share.kind(), share.id()));
        }
    }

    private SharedPages()
    {
    }

    public static void register()
    {
        PayloadTypeRegistry.serverboundPlay().register(Share.TYPE, Share.STREAM_CODEC);
        ServerPlayNetworking.registerGlobalReceiver(Share.TYPE, Share::handle);
        ServerPlayConnectionEvents.DISCONNECT.register((handler, server) -> LAST_SENT.remove(handler.getPlayer().getUUID()));
    }

    static void share(ServerPlayer player, Link link)
    {
        var server = player.level().getServer();
        var name = nameOf(player, link);
        if (name.isEmpty())
            return;
        int now = server.getTickCount();
        var last = LAST_SENT.get(player.getUUID());
        if (last != null && now - last >= 0 && now - last < COOLDOWN)
            return;
        LAST_SENT.put(player.getUUID(), now);

        var shown = ComponentUtils.wrapInSquareBrackets(name.get()).withStyle(style -> style
                .withColor(ChatFormatting.DARK_AQUA)
                .withClickEvent(new ClickEvent.Custom(READ, Optional.of(link.toTag())))
                .withHoverEvent(new HoverEvent.ShowText(Component.translatable("voidheart.page.shared.read"))));
        server.getPlayerList().broadcastSystemMessage(Component.translatable("voidheart.page.shared", player.getDisplayName(), shown), false);
    }

    /** The page's name, or nothing for a page that does not exist. */
    private static Optional<Component> nameOf(ServerPlayer player, Link link)
    {
        return switch (link.kind())
        {
            case ITEM -> BuiltInRegistries.ITEM.getOptional(link.id())
                    .filter(item -> Knowledge.tree(player.level().registryAccess()).values().stream().anyMatch(research -> research.hasPageFor(link.id())))
                    .map(item -> new ItemStack(item).getHoverName());
            case LITANY -> player.level().registryAccess().lookup(Litanies.REGISTRY)
                    .flatMap(lookup -> lookup.get(ResourceKey.create(Litanies.REGISTRY, link.id())))
                    .map(found -> Litanies.name(link.id()));
            case GUIDE -> link.id().equals(CRYSTAL_HABITS) ? Optional.of(Component.translatable("voidheart.guide." + link.id().getPath())) : Optional.empty();
        };
    }
}
