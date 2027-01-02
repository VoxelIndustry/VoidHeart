package net.voxelindustry.voidheart.common.content.conquest.war;

import net.voxelindustry.voidheart.common.content.essence.EssenceRegistry;
import net.voxelindustry.voidheart.common.content.essence.EssenceType;

import org.jspecify.annotations.Nullable;

import java.util.function.Supplier;

/** What a player may pour on a territory of a war from over the table, one rite to an essence. */
public enum Aid
{
    FIERY(() -> EssenceRegistry.FIERY, 100_000, 60),
    STILLNESS(() -> EssenceRegistry.STILLNESS, 100_000, 180),
    SUFFERING(() -> EssenceRegistry.SUFFERING, 100_000, 180),
    OFFERING(() -> EssenceRegistry.OFFERING, 100_000, 20),
    VOID(() -> EssenceRegistry.VOID, 100_000, 300),
    CONTRAVOID(() -> EssenceRegistry.CONTRAVOID, 10_000, 20);

    /** Seconds before a territory takes another. */
    public static final int REST = 600;

    public enum Taking
    {
        TAKES,
        RESTS,
        /** Nobody has seen it, and it borders on nothing the army holds. */
        UNKNOWN,
        OVER
    }

    private final Supplier<EssenceType> essence;
    public final int                    price;
    /** Seconds it goes on for. */
    public final int                    lasts;

    Aid(Supplier<EssenceType> essence, int price, int lasts)
    {
        this.essence = essence;
        this.price = price;
        this.lasts = lasts;
    }

    public EssenceType essence()
    {
        return essence.get();
    }

    public static @Nullable Aid of(EssenceType essence)
    {
        for (var aid : values())
            if (aid.essence() == essence)
                return aid;
        return null;
    }

    /** @param rest seconds the land still rests for */
    public boolean works(int rest)
    {
        return rest >= REST - lasts;
    }
}
