package net.voxelindustry.voidheart.common.content.rune.face;

import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import net.minecraft.core.UUIDUtil;
import net.voxelindustry.voidheart.common.content.rune.Glyph;
import net.voxelindustry.voidheart.common.content.rune.GlyphRole;
import net.voxelindustry.voidheart.common.content.rune.Rune;
import net.voxelindustry.voidheart.common.content.rune.RuneBalance;

import java.util.EnumMap;
import java.util.HashMap;
import java.util.Map;
import java.util.UUID;

/**
 * What a laid complex runs on: who laid it and the charge it holds of each of its runes' elements. An Offering rune also drinks experience orbs as
 * Offering. Never decays, and a rune that can't pay is dark and waits. Black blood graved over it is ink that any of its runes pays from first,
 * leaving the charge untouched until the ink is spent. A ruin's belongs to nobody and runs on what its makers left in it: it pays for every act, holds
 * nothing and takes nothing in.
 */
public final class FacePower
{
    public static final Codec<FacePower> CODEC = RecordCodecBuilder.create(instance -> instance.group(
            Codec.INT.fieldOf("complex").forGetter(FacePower::complex),
            UUIDUtil.CODEC.fieldOf("owner").forGetter(FacePower::owner),
            Codec.unboundedMap(Glyph.CODEC, Codec.INT).optionalFieldOf("charge", Map.of()).forGetter(power -> new HashMap<>(power.charge)),
            Codec.INT.optionalFieldOf("ink", 0).forGetter(FacePower::ink)
    ).apply(instance, FacePower::new));

    /** The owner of a ruin's complex, which no player is. */
    private static final UUID NOBODY = new UUID(0, 0);

    private final int                    complex;
    private final UUID                   owner;
    private final java.util.TreeMap<Glyph, Integer> charge = new java.util.TreeMap<>();
    private       int                    ink;

    public FacePower(int complex, UUID owner, Map<Glyph, Integer> charge)
    {
        this(complex, owner, charge, 0);
    }

    public FacePower(int complex, UUID owner, Map<Glyph, Integer> charge, int ink)
    {
        this.complex = complex;
        this.owner = owner;
        this.ink = Math.max(0, ink);
        charge.forEach((element, amount) ->
        {
            if (element.role() == GlyphRole.ELEMENT && amount > 0)
                this.charge.put(element, amount);
        });
    }

    /** What a complex found in a ruin runs on. */
    public static FacePower ruin()
    {
        return new FacePower(-1, NOBODY, Map.of());
    }

    public boolean ruined()
    {
        return owner.equals(NOBODY);
    }

    public FacePower withComplex(int id)
    {
        return new FacePower(id, owner, charge, ink);
    }

    public int complex()
    {
        return complex;
    }

    public UUID owner()
    {
        return owner;
    }

    public int charge(Glyph element)
    {
        return charge.getOrDefault(element, 0);
    }

    /** Charge is held per rune of an element: three Fiery runes hold three times one's. */
    public static int capacity(int runesOfElement)
    {
        return RuneBalance.FACE_CHARGE * runesOfElement;
    }

    public int ink()
    {
        return ink;
    }

    public boolean inked()
    {
        return ink > 0;
    }

    public static int inkCapacity(int runes)
    {
        return RuneBalance.BLOOD_INK * runes;
    }

    /** @return how much was taken in, never past {@code capacity} */
    public int fillInk(int amount, int capacity)
    {
        int taken = ruined() ? 0 : Math.max(0, Math.min(amount, capacity - ink));
        ink += taken;
        return taken;
    }

    public void setInk(int amount)
    {
        ink = Math.max(0, amount);
    }

    public boolean canPay(Rune rune)
    {
        // A rune paid in what it takes from its container draws no charge
        if (ruined() || Tending.paidInItems(rune) || ink >= RuneBalance.castCost(rune))
            return true;
        var element = rune.single(GlyphRole.ELEMENT);
        return element.isPresent() && charge(element.get()) >= RuneBalance.castCost(rune);
    }

    public boolean pay(Rune rune)
    {
        if (!canPay(rune))
            return false;
        if (ruined() || Tending.paidInItems(rune))
            return true;
        if (ink >= RuneBalance.castCost(rune))
        {
            ink -= RuneBalance.castCost(rune);
            return true;
        }
        var element = rune.single(GlyphRole.ELEMENT).orElseThrow();
        charge.put(element, charge(element) - RuneBalance.castCost(rune));
        return true;
    }

    /** @return how much was taken in, never past {@code capacity} */
    public int fill(Glyph element, int amount, int capacity)
    {
        int taken = Math.min(amount, spaceFor(element, capacity));
        if (taken > 0)
            charge.put(element, charge(element) + taken);
        return taken;
    }

    public void set(Glyph element, int amount)
    {
        if (amount > 0)
            charge.put(element, amount);
        else
            charge.remove(element);
    }

    public int spaceFor(Glyph element, int capacity)
    {
        return ruined() ? 0 : Math.max(0, capacity - charge(element));
    }
}
