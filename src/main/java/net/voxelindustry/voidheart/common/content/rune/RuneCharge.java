package net.voxelindustry.voidheart.common.content.rune;

import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;

/**
 * The essence a Rune Staff holds, of the element it was drunk for. Charge of another element than the slate now set in the staff counts for nothing, so
 * swapping slates never turns one essence into another.
 */
public record RuneCharge(Glyph element, int amount)
{
    public static final Codec<RuneCharge> CODEC = RecordCodecBuilder.create(instance -> instance.group(
            Glyph.CODEC.fieldOf("element").forGetter(RuneCharge::element),
            Codec.intRange(0, Math.max(RuneBalance.STAFF_CHARGE, Math.max(RuneBalance.WEAPON_CHARGE, RuneBalance.ARMOR_CHARGE))).fieldOf("amount").forGetter(RuneCharge::amount)
    ).apply(instance, RuneCharge::new));

    public int amountFor(Glyph element)
    {
        return this.element == element ? amount : 0;
    }
}
