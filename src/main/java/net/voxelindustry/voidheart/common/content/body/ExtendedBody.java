package net.voxelindustry.voidheart.common.content.body;

import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import io.netty.buffer.ByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.voxelindustry.voidheart.common.content.body.unfinished.Organ;

import java.util.HashSet;
import java.util.List;
import java.util.Optional;
import java.util.Set;

/** What a player's body has become: the extensions eaten, whether their hands are let go far, and the organ their flesh was last made to grow. */
public record ExtendedBody(Set<BodyExtension> borne, boolean reaching, Optional<Organ> organ)
{
    public static final ExtendedBody PLAIN = new ExtendedBody(Set.of(), false, Optional.empty());

    private static final Codec<Set<BodyExtension>> BORNE = BodyExtension.CODEC.listOf().xmap(Set::copyOf, List::copyOf);

    public static final Codec<ExtendedBody> CODEC = RecordCodecBuilder.create(instance -> instance.group(
                    BORNE.fieldOf("borne").forGetter(ExtendedBody::borne),
                    Codec.BOOL.optionalFieldOf("reaching", false).forGetter(ExtendedBody::reaching),
                    Organ.CODEC.optionalFieldOf("organ").forGetter(ExtendedBody::organ))
            .apply(instance, ExtendedBody::new));

    public static final StreamCodec<ByteBuf, ExtendedBody> STREAM_CODEC = StreamCodec.composite(
            BodyExtension.STREAM_CODEC.apply(ByteBufCodecs.list()).map(Set::copyOf, List::copyOf), ExtendedBody::borne,
            ByteBufCodecs.BOOL, ExtendedBody::reaching,
            ByteBufCodecs.optional(Organ.STREAM_CODEC), ExtendedBody::organ,
            ExtendedBody::new);

    public boolean bears(BodyExtension extension)
    {
        return borne.contains(extension);
    }

    /** Whether nothing is left to make of it. */
    public boolean whole()
    {
        return borne.size() == BodyExtension.values().length;
    }

    /** This body with one more, at work from the moment it is borne. */
    public ExtendedBody with(BodyExtension extension)
    {
        var more = new HashSet<>(borne);
        more.add(extension);
        return new ExtendedBody(Set.copyOf(more), reaching || extension == BodyExtension.FAR_HAND, organ);
    }

    public ExtendedBody reaching(boolean reaching)
    {
        return new ExtendedBody(borne, reaching, organ);
    }

    public ExtendedBody growing(Optional<Organ> organ)
    {
        return new ExtendedBody(borne, reaching, organ);
    }
}
