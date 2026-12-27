package net.voxelindustry.voidheart.common.content.star;

import net.fabricmc.fabric.api.networking.v1.PayloadTypeRegistry;
import net.fabricmc.fabric.api.networking.v1.ServerPlayNetworking;
import net.minecraft.core.UUIDUtil;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.Identifier;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;

import static net.voxelindustry.voidheart.VoidHeart.MODID;

/**
 * What a staff linked to a star shows of it, in a few steps: anyone may hold, drop or hang such a staff, so every client is told each lit star's, and again
 * only as it changes by a step.
 *
 * @param brightness how much of its brilliance it holds, from 0 to {@link #STEPS}
 * @param heat       from -{@link #HEAT_STEPS}, cold, to {@link #HEAT_STEPS}, hot
 */
public record StarGlimmer(int brightness, int heat)
{
    public static final int STEPS      = 8;
    public static final int HEAT_STEPS = 4;

    private static final int LOOKS_EVERY = 10;

    static final StreamCodec<RegistryFriendlyByteBuf, StarGlimmer> CODEC = StreamCodec.composite(
            ByteBufCodecs.VAR_INT, StarGlimmer::brightness,
            ByteBufCodecs.VAR_INT, StarGlimmer::heat,
            StarGlimmer::new);

    /** One star's glimmer, or none for a star that is gone. */
    public record Change(UUID owner, Optional<StarGlimmer> glimmer)
    {
        static final StreamCodec<RegistryFriendlyByteBuf, Change> CODEC = StreamCodec.composite(
                UUIDUtil.STREAM_CODEC, Change::owner,
                ByteBufCodecs.optional(StarGlimmer.CODEC), Change::glimmer,
                Change::new);
    }

    /** What changed since the last, or every lit star's for whoever just joined. */
    public record Told(List<Change> changes) implements CustomPacketPayload
    {
        public static final Type<Told> TYPE = new Type<>(Identifier.fromNamespaceAndPath(MODID, "star_glimmers"));

        public static final StreamCodec<RegistryFriendlyByteBuf, Told> STREAM_CODEC = StreamCodec.composite(
                Change.CODEC.apply(ByteBufCodecs.list()), Told::changes,
                Told::new);

        @Override
        public Type<Told> type()
        {
            return TYPE;
        }
    }

    /** As every client knows them. */
    private static final Map<UUID, StarGlimmer> TOLD = new HashMap<>();

    /** A star always refills, so one with only a cast or two in it shows as spent. */
    static StarGlimmer of(double brightness, double heat)
    {
        return new StarGlimmer(Math.clamp(Math.round(brightness * STEPS), 0, STEPS), Math.clamp(Math.round(heat * HEAT_STEPS), -HEAT_STEPS, HEAT_STEPS));
    }

    public static void register()
    {
        PayloadTypeRegistry.clientboundPlay().register(Told.TYPE, Told.STREAM_CODEC);
    }

    public static void onJoin(ServerPlayer player)
    {
        if (!TOLD.isEmpty())
            ServerPlayNetworking.send(player, new Told(TOLD.entrySet().stream().map(entry -> new Change(entry.getKey(), Optional.of(entry.getValue()))).toList()));
    }

    public static void tickServer(MinecraftServer server)
    {
        if (server.getTickCount() % LOOKS_EVERY != 0)
            return;
        long now = Stars.now(server);
        var changes = new ArrayList<Change>();
        var gone = new HashSet<>(TOLD.keySet());
        Stars.get(server).forEachLit((owner, star) ->
        {
            gone.remove(owner);
            var glimmer = of(star.brightness(now), star.trait(StarTrait.HEAT));
            if (!glimmer.equals(TOLD.put(owner, glimmer)))
                changes.add(new Change(owner, Optional.of(glimmer)));
        });
        for (var owner : gone)
        {
            TOLD.remove(owner);
            changes.add(new Change(owner, Optional.empty()));
        }
        if (changes.isEmpty())
            return;
        var told = new Told(changes);
        server.getPlayerList().getPlayers().forEach(player -> ServerPlayNetworking.send(player, told));
    }

    public static void clear()
    {
        TOLD.clear();
    }
}
