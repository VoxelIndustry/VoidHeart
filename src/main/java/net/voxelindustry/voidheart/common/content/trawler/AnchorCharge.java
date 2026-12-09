package net.voxelindustry.voidheart.common.content.trawler;

import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import net.minecraft.core.GlobalPos;

/**
 * What a trawl anchor carries: the trawler that made it, which of its anchors it is, and the Contravoid charged into it.
 * <p>
 * A trawler only answers to the last anchor it made, so making a new one leaves an older one dead wherever it lies. One lost in lava or left in a bubble
 * never holds the trawler back.
 *
 * @param serial     counted up by its trawler with each anchor made
 * @param contravoid charged into it in the bay, which sets how deep a bubble it can be set in
 */
public record AnchorCharge(GlobalPos trawler, int serial, int contravoid)
{
    public static final Codec<AnchorCharge> CODEC = RecordCodecBuilder.create(instance -> instance.group(
            GlobalPos.CODEC.fieldOf("trawler").forGetter(AnchorCharge::trawler),
            Codec.INT.fieldOf("serial").forGetter(AnchorCharge::serial),
            Codec.intRange(0, TrawlBalance.MAX_CONTRAVOID).optionalFieldOf("contravoid", 0).forGetter(AnchorCharge::contravoid)
    ).apply(instance, AnchorCharge::new));

    /** The deepest bubble it can be set in, 0 while it can't be set anywhere. */
    public int depth()
    {
        return TrawlBalance.depthOf(contravoid);
    }

    public AnchorCharge charged(int contravoid)
    {
        return new AnchorCharge(trawler, serial, Math.clamp(contravoid, 0, TrawlBalance.MAX_CONTRAVOID));
    }
}
