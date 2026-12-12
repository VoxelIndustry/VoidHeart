package net.voxelindustry.voidheart.common.content.trawler;

import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import net.minecraft.core.GlobalPos;
import net.minecraft.core.UUIDUtil;

import java.util.Optional;
import java.util.UUID;

/**
 * What a trawl anchor carries: the trawler that made it, which of its anchors it is, and the Contravoid charged into it. A trawler only answers to the
 * last anchor it made, so making a new one leaves an older one dead wherever it lies. One lost in lava or left in a bubble never holds the trawler back.
 *
 * @param crown      tells its crown from one built later in its place, which counts from 1 again; empty if made before crowns were told apart
 * @param serial     counted up by its trawler with each anchor made
 * @param contravoid charged into it in the bay, which sets how deep a bubble it can be set in
 */
public record AnchorCharge(GlobalPos trawler, Optional<UUID> crown, int serial, int contravoid)
{
    public static final Codec<AnchorCharge> CODEC = RecordCodecBuilder.create(instance -> instance.group(
            GlobalPos.CODEC.fieldOf("trawler").forGetter(AnchorCharge::trawler),
            UUIDUtil.CODEC.optionalFieldOf("crown").forGetter(AnchorCharge::crown),
            Codec.INT.fieldOf("serial").forGetter(AnchorCharge::serial),
            Codec.intRange(0, TrawlBalance.MAX_CONTRAVOID).optionalFieldOf("contravoid", 0).forGetter(AnchorCharge::contravoid)
    ).apply(instance, AnchorCharge::new));

    /** An anchor no particular crown made, for show and for commands. */
    public AnchorCharge(GlobalPos trawler, int serial, int contravoid)
    {
        this(trawler, Optional.empty(), serial, contravoid);
    }

    /** The deepest bubble it can be set in, 0 while it can't be set anywhere. */
    public int depth()
    {
        return TrawlBalance.depthOf(contravoid);
    }

    public AnchorCharge charged(int contravoid)
    {
        return new AnchorCharge(trawler, crown, serial, Math.clamp(contravoid, 0, TrawlBalance.MAX_CONTRAVOID));
    }
}
