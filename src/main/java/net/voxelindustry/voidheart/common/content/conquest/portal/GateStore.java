package net.voxelindustry.voidheart.common.content.conquest.portal;

import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import net.minecraft.util.Mth;

/** The two essences a portal keeps for its world, which only drinks them in equal parts. Pure and unit tested. */
public final class GateStore
{
    public static final Codec<GateStore> CODEC = RecordCodecBuilder.create(instance -> instance.group(
            Codec.DOUBLE.fieldOf("void").forGetter(store -> store.dark),
            Codec.DOUBLE.fieldOf("lacking").forGetter(store -> store.lacking),
            Codec.INT.fieldOf("room").forGetter(store -> store.room)
    ).apply(instance, GateStore::new));

    private double dark, lacking;
    private int    room;

    /** @param blocks how many are open */
    public static GateStore of(int blocks)
    {
        return new GateStore(0, 0, roomFor(blocks));
    }

    private static int roomFor(int blocks)
    {
        return GateBalance.pour(blocks) / 2 * GateBalance.STORES_SECONDS;
    }

    /** Has the room of so many open blocks from now on. What it holds past that is kept until it is drunk. */
    public void fit(int blocks)
    {
        room = roomFor(blocks);
    }

    private GateStore(double dark, double lacking, int room)
    {
        this.dark = dark;
        this.lacking = lacking;
        this.room = room;
    }

    /** How much of each it has room for in all. */
    public int room()
    {
        return room;
    }

    /** @param isVoid whether it is of Void rather than of what the land lacks */
    public int held(boolean isVoid)
    {
        return Mth.floor(isVoid ? dark : lacking);
    }

    public int space(boolean isVoid)
    {
        return Math.max(0, room - Mth.ceil(isVoid ? dark : lacking));
    }

    public int take(boolean isVoid, int amount)
    {
        int taken = Math.clamp(amount, 0, space(isVoid));
        if (isVoid)
            dark += taken;
        else
            lacking += taken;
        return taken;
    }

    /** What it can pass on in a second of the most it might. */
    public double pours(double most)
    {
        return Math.min(most, 2 * Math.min(dark, lacking));
    }

    public void pay(double drunk)
    {
        dark = Math.max(0, dark - drunk / 2);
        lacking = Math.max(0, lacking - drunk / 2);
    }

    /** Whether it holds less than a second's worth of one of them. */
    public boolean starves(boolean isVoid, double pour)
    {
        return (isVoid ? dark : lacking) < pour / 2;
    }
}
