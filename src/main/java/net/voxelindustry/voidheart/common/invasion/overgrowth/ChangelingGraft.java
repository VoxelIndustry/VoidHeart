package net.voxelindustry.voidheart.common.invasion.overgrowth;

import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import io.netty.buffer.ByteBuf;
import net.fabricmc.fabric.api.attachment.v1.AttachmentRegistry;
import net.fabricmc.fabric.api.attachment.v1.AttachmentSyncPredicate;
import net.fabricmc.fabric.api.attachment.v1.AttachmentType;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.resources.Identifier;
import net.minecraft.util.StringRepresentable;
import net.voxelindustry.voidheart.common.content.glebe.Genome;
import net.voxelindustry.voidheart.common.content.glebe.GlebeCodecs;
import net.voxelindustry.voidheart.common.content.glebe.herbal.HerbalCodecs;

import java.util.Locale;
import java.util.Optional;

import static net.voxelindustry.voidheart.VoidHeart.MODID;

/**
 * What makes a creature a Changeling: a strain rooted in its nape that walks it in its sleep. The creature stays itself under it, so that cutting the graft
 * out gives it back.
 *
 * @param seed  what its lean and its leaves are drawn from, so that no two of a herd stand alike
 * @param mood  what it is doing, and {@code from} what it did before, which it is drawn easing out of
 * @param since the game time its mood changed, and {@code rooted} that the strain rooted, which only the server knows
 */
public record ChangelingGraft(Genome strain, int seed, Mood from, Mood mood, long since, long rooted)
{
    public ChangelingGraft(Genome strain, int seed, Mood from, Mood mood, long since)
    {
        this(strain, seed, from, mood, since, since);
    }

    public enum Mood implements StringRepresentable
    {
        /** Its host asleep on its feet, walked wherever the strain wants. */
        WALKING,
        /** Its bud drawn back with its petals wide, about to strike or charging. */
        ROUSED,
        /** Leaning toward someone it spares. */
        REGARDING,
        /** Beaten down, its stem slumped off the collar for a sickle to cut. */
        KNEELING,
        /** Cut: the plant withers and falls while its host wakes. */
        CUT,
        /** Asleep in an {@link Espalier}'s arm, which does the moving. */
        BORNE,
        /** Beaten in that arm, which hangs down for a sickle to cut. */
        DROOPING;

        private static final Codec<Mood> CODEC = StringRepresentable.fromEnum(Mood::values);
        private static final StreamCodec<ByteBuf, Mood> SENT = ByteBufCodecs.idMapper(id -> values()[Math.clamp(id, 0, values().length - 1)], Mood::ordinal);

        @Override
        public String getSerializedName()
        {
            return name().toLowerCase(Locale.ROOT);
        }
    }

    private static final Codec<ChangelingGraft> CODEC = RecordCodecBuilder.create(instance -> instance.group(
            GlebeCodecs.GENOME.fieldOf("strain").forGetter(ChangelingGraft::strain),
            Codec.INT.fieldOf("seed").forGetter(ChangelingGraft::seed),
            Mood.CODEC.fieldOf("from").forGetter(ChangelingGraft::from),
            Mood.CODEC.fieldOf("mood").forGetter(ChangelingGraft::mood),
            Codec.LONG.fieldOf("since").forGetter(ChangelingGraft::since),
            Codec.LONG.optionalFieldOf("rooted").forGetter(graft -> Optional.of(graft.rooted))
    ).apply(instance, (strain, seed, from, mood, since, rooted) -> new ChangelingGraft(strain, seed, from, mood, since, rooted.orElse(since))));

    private static final StreamCodec<ByteBuf, ChangelingGraft> SENT = StreamCodec.composite(
            HerbalCodecs.STRAIN_SENT, ChangelingGraft::strain,
            ByteBufCodecs.INT, ChangelingGraft::seed,
            Mood.SENT, ChangelingGraft::from,
            Mood.SENT, ChangelingGraft::mood,
            ByteBufCodecs.VAR_LONG, ChangelingGraft::since,
            ChangelingGraft::new);

    public static final AttachmentType<ChangelingGraft> GRAFT = AttachmentRegistry.create(
            Identifier.fromNamespaceAndPath(MODID, "changeling_graft"),
            builder -> builder.persistent(CODEC).syncWith(SENT, AttachmentSyncPredicate.all()));

    /** Loads the attachment with the mod: a client is only ever sent those known before it joined. */
    static void register()
    {
    }

    /** A strain newly rooted in a host. */
    public static ChangelingGraft rooted(Genome strain, int seed, long now)
    {
        return new ChangelingGraft(strain, seed, Mood.WALKING, Mood.WALKING, now);
    }

    public ChangelingGraft turned(Mood to, long now)
    {
        return new ChangelingGraft(strain, seed, mood, to, now, rooted);
    }

    /** Whether the strain still has its host, which a cut one has lost though it is still falling. */
    public boolean holds()
    {
        return mood != Mood.CUT;
    }

    /** Whether it is beaten, on its knees or in an arm that hangs: a sickle can cut it, and one more blow too many kills it. */
    public boolean down()
    {
        return mood == Mood.KNEELING || mood == Mood.DROOPING;
    }

    /** Whether an Espalier bears its host. */
    public boolean borne()
    {
        return mood == Mood.BORNE || mood == Mood.DROOPING;
    }

    /** The same creature under another strain, as an Espalier's arms are of a lineage each. */
    ChangelingGraft of(Genome other)
    {
        return new ChangelingGraft(other, seed, from, mood, since, rooted);
    }
}
