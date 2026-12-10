package net.voxelindustry.voidheart.common.invasion;

import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;

/**
 * What a closed breach left on its node: how often it was closed, and the mass and ribs of the last breach there, which the next one is weaker than.
 */
public record BreachScar(long node, int closes, double mass, int ribs)
{
    public static final Codec<BreachScar> CODEC = RecordCodecBuilder.create(instance -> instance.group(
            Codec.LONG.fieldOf("node").forGetter(BreachScar::node),
            Codec.INT.optionalFieldOf("closes", 1).forGetter(BreachScar::closes),
            Codec.DOUBLE.optionalFieldOf("mass", 0D).forGetter(BreachScar::mass),
            Codec.INT.optionalFieldOf("ribs", 0).forGetter(BreachScar::ribs)
    ).apply(instance, BreachScar::new));

    public BreachScar
    {
        closes = Math.max(1, closes);
        mass = Double.isFinite(mass) ? Math.max(0, mass) : 0;
        ribs = Math.clamp(ribs, 0, InvasionBalance.RIBS);
    }

    /**
     * The scar after closing another breach on the same node.
     */
    BreachScar closedAgain(double mass, int ribs)
    {
        return new BreachScar(node, closes + 1, mass, ribs);
    }
}
