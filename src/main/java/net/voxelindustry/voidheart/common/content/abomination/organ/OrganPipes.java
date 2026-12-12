package net.voxelindustry.voidheart.common.content.abomination.organ;

import net.fabricmc.fabric.api.networking.v1.PayloadTypeRegistry;
import net.fabricmc.fabric.api.networking.v1.PlayerLookup;
import net.fabricmc.fabric.api.networking.v1.ServerPlayNetworking;
import net.minecraft.core.BlockPos;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.Identifier;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.phys.Vec3;

import java.util.List;

import static net.voxelindustry.voidheart.VoidHeart.MODID;

/** The notes an organ's keys press, sent with the hymn's tick to the players near it, whose clients sound them as far apart as they were struck. */
public final class OrganPipes
{
    /** Blocks from the console within which players are sent its notes, past the distance they fade out at. */
    public static final double REACH = 48;

    private OrganPipes()
    {
    }

    public static void register()
    {
        PayloadTypeRegistry.clientboundPlay().register(Payload.TYPE, Payload.CODEC);
    }

    static void send(ServerLevel level, BlockPos organ, int tick, int ranks, List<OrganHymn.Note> notes)
    {
        if (notes.isEmpty())
            return;
        var payload = new Payload(organ, tick, ranks, notes.stream().map(Key::of).toList());
        for (var player : PlayerLookup.around(level, Vec3.atCenterOf(organ), REACH))
            ServerPlayNetworking.send(player, payload);
    }

    public record Key(int voice, int semitone, int ticks)
    {
        static final StreamCodec<RegistryFriendlyByteBuf, Key> CODEC = StreamCodec.composite(
                ByteBufCodecs.VAR_INT, Key::voice,
                ByteBufCodecs.VAR_INT, Key::semitone,
                ByteBufCodecs.VAR_INT, Key::ticks,
                Key::new);

        static Key of(OrganHymn.Note note)
        {
            return new Key(note.voice().ordinal(), note.semitone(), note.heldTicks());
        }

        public OrganHymn.Note note()
        {
            var voices = OrganHymn.Voice.values();
            return new OrganHymn.Note(voices[Math.floorMod(voice, voices.length)], Math.clamp(semitone, 0, 24), Math.max(1, ticks));
        }
    }

    public record Payload(BlockPos organ, int tick, int ranks, List<Key> keys) implements CustomPacketPayload
    {
        public static final Type<Payload>                                TYPE  = new Type<>(Identifier.fromNamespaceAndPath(MODID, "organ_pipes"));
        public static final StreamCodec<RegistryFriendlyByteBuf, Payload> CODEC = StreamCodec.composite(
                BlockPos.STREAM_CODEC, Payload::organ,
                ByteBufCodecs.VAR_INT, Payload::tick,
                ByteBufCodecs.VAR_INT, Payload::ranks,
                Key.CODEC.apply(ByteBufCodecs.list()), Payload::keys,
                Payload::new);

        @Override
        public Type<Payload> type()
        {
            return TYPE;
        }
    }
}
