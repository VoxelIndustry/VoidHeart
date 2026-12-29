package net.voxelindustry.voidheart.common.invasion.overgrowth;

import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import io.netty.buffer.ByteBuf;
import net.fabricmc.fabric.api.attachment.v1.AttachmentRegistry;
import net.fabricmc.fabric.api.attachment.v1.AttachmentSyncPredicate;
import net.fabricmc.fabric.api.attachment.v1.AttachmentType;
import net.minecraft.core.BlockPos;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.resources.Identifier;
import net.minecraft.world.level.block.state.BlockState;
import net.voxelindustry.voidheart.common.content.glebe.Genome;
import net.voxelindustry.voidheart.common.content.glebe.GlebeCodecs;
import net.voxelindustry.voidheart.common.content.glebe.herbal.HerbalCodecs;

import java.util.HashMap;
import java.util.List;
import java.util.Map;

import static net.voxelindustry.voidheart.VoidHeart.MODID;

/**
 * Whose Verdure grows in a chunk, which no block of it tells, so that every client draws it as that strain's.
 *
 * @param strain the overgrowth's founder
 * @param from   where the overgrowth stands
 */
public record VerdureSown(Genome strain, BlockPos from)
{
    private static final Codec<VerdureSown> CODEC = RecordCodecBuilder.create(instance -> instance.group(
            GlebeCodecs.GENOME.fieldOf("strain").forGetter(VerdureSown::strain),
            BlockPos.CODEC.fieldOf("from").forGetter(VerdureSown::from)
    ).apply(instance, VerdureSown::new));

    private static final StreamCodec<ByteBuf, VerdureSown> SENT = StreamCodec.composite(
            HerbalCodecs.STRAIN_SENT, VerdureSown::strain,
            ByteBufCodecs.VAR_LONG.map(BlockPos::of, BlockPos::asLong), VerdureSown::from,
            VerdureSown::new);

    /** On a chunk. */
    public static final AttachmentType<VerdureSown> SOWN = AttachmentRegistry.create(Identifier.fromNamespaceAndPath(MODID, "verdure_sown"),
            builder -> builder.persistent(CODEC).syncWith(SENT, AttachmentSyncPredicate.all()));

    private record Under(BlockPos at, BlockState plant)
    {
        private static final Codec<Under> CODEC = RecordCodecBuilder.create(instance -> instance.group(
                BlockPos.CODEC.fieldOf("at").forGetter(Under::at),
                BlockState.CODEC.fieldOf("plant").forGetter(Under::plant)
        ).apply(instance, Under::new));
    }

    /** The plants of a chunk the Verdure grew over, by where they stood, for it to leave as they were. */
    static final AttachmentType<Map<BlockPos, BlockState>> BENEATH = AttachmentRegistry.create(Identifier.fromNamespaceAndPath(MODID, "verdure_beneath"),
            builder -> builder.initializer(HashMap::new).persistent(Under.CODEC.listOf().xmap(VerdureSown::byPlace, VerdureSown::listed)));

    private static Map<BlockPos, BlockState> byPlace(List<Under> plants)
    {
        var beneath = new HashMap<BlockPos, BlockState>();
        plants.forEach(under -> beneath.put(under.at, under.plant));
        return beneath;
    }

    private static List<Under> listed(Map<BlockPos, BlockState> beneath)
    {
        return beneath.entrySet().stream().map(under -> new Under(under.getKey(), under.getValue())).toList();
    }

    /** Loads the attachments with the mod: a client is only ever sent those known before it joined. */
    static void register()
    {
    }
}
