package net.voxelindustry.voidheart.common.energy.distil;

import net.minecraft.resources.Identifier;
import net.minecraft.world.item.ItemStack;
import net.voxelindustry.voidheart.common.content.essence.EssenceRegistry;
import net.voxelindustry.voidheart.common.content.essence.EssenceType;
import net.voxelindustry.voidheart.common.energy.pearl.PearlContent;
import net.voxelindustry.voidheart.common.setup.VoidHeartItems;
import org.jspecify.annotations.Nullable;

import static net.voxelindustry.voidheart.VoidHeart.MODID;

/**
 * Ties the pure ladder to the game: each rung's essence and the research that opens its band, and each catalyst's item.
 */
public final class DistilKinds
{
    public static final Identifier DISTILLING_PIT        = Identifier.fromNamespaceAndPath(MODID, "distilling_pit");
    public static final Identifier DEEP_DISTILLATION     = Identifier.fromNamespaceAndPath(MODID, "deep_distillation");
    public static final Identifier CONTRARY_DISTILLATION = Identifier.fromNamespaceAndPath(MODID, "contrary_distillation");

    private DistilKinds()
    {
    }

    public static EssenceType essence(DistillRung rung)
    {
        return switch (rung)
        {
            case STILLNESS -> EssenceRegistry.STILLNESS;
            case FIERY -> EssenceRegistry.FIERY;
            case SUFFERING -> EssenceRegistry.SUFFERING;
            case OFFERING -> EssenceRegistry.OFFERING;
            case VOID -> EssenceRegistry.VOID;
            case CONTRAVOID -> EssenceRegistry.CONTRAVOID;
        };
    }

    /**
     * The research its placer must have finished for a band of this rung to run: the first three rungs with the pit, Offering and Void deeper,
     * Contravoid last.
     */
    public static Identifier research(DistillRung rung)
    {
        return switch (rung)
        {
            case STILLNESS, FIERY, SUFFERING -> DISTILLING_PIT;
            case OFFERING, VOID -> DEEP_DISTILLATION;
            case CONTRAVOID -> CONTRARY_DISTILLATION;
        };
    }

    public static @Nullable DistillCatalyst catalyst(ItemStack stack)
    {
        if (stack.isEmpty())
            return null;
        if (stack.is(VoidHeartItems.SALT))
            return DistillCatalyst.SALT;
        if (stack.is(VoidHeartItems.QUICKSILVER))
            return DistillCatalyst.QUICKSILVER;
        if (stack.is(VoidHeartItems.BLACK_BLOOD))
            return DistillCatalyst.BLACK_BLOOD;
        if (stack.is(PearlContent.FRACTAL_RUBRUM_SEED))
            return DistillCatalyst.FRACTAL_SEED;
        return null;
    }
}
