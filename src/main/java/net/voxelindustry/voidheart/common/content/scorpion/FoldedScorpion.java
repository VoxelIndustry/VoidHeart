package net.voxelindustry.voidheart.common.content.scorpion;

import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import net.minecraft.core.UUIDUtil;

import java.util.Optional;
import java.util.UUID;

/** What a folded scorpion keeps: whose it is and which of their bodies, none for one never unfolded, and what is left in its store. */
public record FoldedScorpion(Optional<UUID> owner, Optional<UUID> body, int charge)
{
    public static final FoldedScorpion NEW = new FoldedScorpion(Optional.empty(), Optional.empty(), 0);

    public static final Codec<FoldedScorpion> CODEC = RecordCodecBuilder.create(instance -> instance.group(
            UUIDUtil.CODEC.optionalFieldOf("owner").forGetter(FoldedScorpion::owner),
            UUIDUtil.CODEC.optionalFieldOf("body").forGetter(FoldedScorpion::body),
            Codec.INT.optionalFieldOf("charge", 0).forGetter(FoldedScorpion::charge)).apply(instance, FoldedScorpion::new));

    public float charged()
    {
        return Math.clamp((float) charge / ScorpionBalance.CAPACITY, 0, 1);
    }
}
