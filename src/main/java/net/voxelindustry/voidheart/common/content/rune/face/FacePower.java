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
 * What a laid complex runs on: who laid it and the charge it holds of each of its runes' elements. Offering's charge is experience it drank, counted in
 * the charge another element would draw. Never decays, and a rune that can't pay is dark and waits.
 */
public final class FacePower
{
    public static final Codec<FacePower> CODEC = RecordCodecBuilder.create(instance -> instance.group(
            Codec.INT.fieldOf("complex").forGetter(FacePower::complex),
            UUIDUtil.CODEC.fieldOf("owner").forGetter(FacePower::owner),
            Codec.unboundedMap(Glyph.CODEC, Codec.INT).optionalFieldOf("charge", Map.of()).forGetter(power -> new HashMap<>(power.charge))
    ).apply(instance, FacePower::new));

    private final int                    complex;
    private final UUID                   owner;
    private final EnumMap<Glyph, Integer> charge = new EnumMap<>(Glyph.class);

    public FacePower(int complex, UUID owner, Map<Glyph, Integer> charge)
    {
        this.complex = complex;
        this.owner = owner;
        charge.forEach((element, amount) ->
        {
            if (element.role() == GlyphRole.ELEMENT && amount > 0)
                this.charge.put(element, amount);
        });
    }

    public FacePower withComplex(int id)
    {
        return new FacePower(id, owner, charge);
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

    public boolean canPay(Rune rune)
    {
        // A rune paid in what it takes from its container draws no charge
        if (Tending.paidInItems(rune))
            return true;
        var element = rune.single(GlyphRole.ELEMENT);
        return element.isPresent() && charge(element.get()) >= RuneBalance.castCost(rune);
    }

    public boolean pay(Rune rune)
    {
        if (!canPay(rune))
            return false;
        if (Tending.paidInItems(rune))
            return true;
        var element = rune.single(GlyphRole.ELEMENT).orElseThrow();
        charge.put(element, charge(element) - RuneBalance.castCost(rune));
        return true;
    }

    /** @return how much was taken in, never past {@code capacity} */
    public int fill(Glyph element, int amount, int capacity)
    {
        int taken = Math.max(0, Math.min(amount, capacity - charge(element)));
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
        return Math.max(0, capacity - charge(element));
    }
}
