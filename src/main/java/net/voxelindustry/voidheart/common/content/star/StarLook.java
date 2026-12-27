package net.voxelindustry.voidheart.common.content.star;

import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import net.voxelindustry.voidheart.common.content.sin.Sin;

import java.util.ArrayList;
import java.util.List;

/**
 * What of a star or its seed shows, for the clients looking into its mouth. Kept to steps too small to see, so a star left alone is seldom sent again. Pure, so
 * it is unit tested.
 *
 * @param kindled how far a seed is kindled, whole once it is alight
 * @param tremble how near it is to flaring, 0 to 1
 * @param stains  its sins past a taste, the older first
 */
public record StarLook(boolean lit, float kindled, float heat, float weight, float voice, int size, float brightness, float tremble, List<Stain> stains)
{
    /** A sin that shows in it, and how deep it runs. */
    public record Stain(Sin sin, int step)
    {
        static final Codec<Stain> CODEC = RecordCodecBuilder.create(instance -> instance.group(
                Sin.CODEC.fieldOf("sin").forGetter(Stain::sin),
                Codec.INT.fieldOf("step").forGetter(Stain::step)
        ).apply(instance, Stain::new));
    }

    public static final Codec<StarLook> CODEC = RecordCodecBuilder.create(instance -> instance.group(
            Codec.BOOL.fieldOf("lit").forGetter(StarLook::lit),
            Codec.FLOAT.fieldOf("kindled").forGetter(StarLook::kindled),
            Codec.FLOAT.fieldOf("heat").forGetter(StarLook::heat),
            Codec.FLOAT.fieldOf("weight").forGetter(StarLook::weight),
            Codec.FLOAT.fieldOf("voice").forGetter(StarLook::voice),
            Codec.INT.fieldOf("size").forGetter(StarLook::size),
            Codec.FLOAT.fieldOf("brightness").forGetter(StarLook::brightness),
            Codec.FLOAT.fieldOf("tremble").forGetter(StarLook::tremble),
            Stain.CODEC.listOf().fieldOf("stains").forGetter(StarLook::stains)
    ).apply(instance, StarLook::new));

    private static final float STEPS = 64;

    private static final int SIZE_BITS  = 2;
    private static final int STEP_BITS  = 2;
    private static final int STAIN_BITS = 5;

    /** Its radius in blocks at each size while its weight is even, and how much of that a dense and a swollen one have. */
    private static final float[] RADII   = { 1.0F, 1.18F, 1.35F };
    private static final float   DENSE   = 0.75F;
    private static final float   SWOLLEN = 1.28F;
    /** A seed's, cold and fully kindled. */
    private static final float   BEAD    = 0.38F;
    private static final float   KINDLED = 0.45F;

    public static StarLook of(Star star, long now)
    {
        var stains = star.sins().stream().filter(borne -> borne.step() > 0).map(borne -> new Stain(borne.sin(), borne.step())).toList();
        return new StarLook(star.lit(), step(star.kindled()), step(star.trait(StarTrait.HEAT)), step(star.trait(StarTrait.WEIGHT)), step(star.trait(StarTrait.VOICE)), star.size(),
                step(star.brightness(now)), step(star.tremble(now)), stains);
    }

    /** A lit star from what {@link #marks} packed and the rest of it. */
    public static StarLook lit(float heat, float weight, float voice, float brightness, int marks)
    {
        var stains = new ArrayList<Stain>();
        for (int packed = marks >> SIZE_BITS; packed != 0; packed >>= STAIN_BITS)
            stains.add(new Stain(Sin.values()[(packed >> STEP_BITS) & (1 << STAIN_BITS - STEP_BITS) - 1], packed & (1 << STEP_BITS) - 1));
        return new StarLook(true, 1, heat, weight, voice, marks & (1 << SIZE_BITS) - 1, brightness, 0, List.copyOf(stains));
    }

    /** Its size and sins in one number. */
    public int marks()
    {
        int marks = 0;
        for (var stain : stains.reversed())
            marks = marks << STAIN_BITS | stain.sin().ordinal() << STEP_BITS | stain.step();
        return marks << SIZE_BITS | size;
    }

    private static float step(double value)
    {
        return Math.round(value * STEPS) / STEPS;
    }

    /** A seed's radius in blocks, a little larger the further it is kindled. */
    public float bead()
    {
        return BEAD + (KINDLED - BEAD) * kindled;
    }

    /** In blocks. */
    public float radius()
    {
        if (!lit)
            return bead();
        float even = RADII[Math.clamp(size, 0, RADII.length - 1)];
        return even * (1 + (weight > 0 ? weight * (DENSE - 1) : -weight * (SWOLLEN - 1)));
    }
}
