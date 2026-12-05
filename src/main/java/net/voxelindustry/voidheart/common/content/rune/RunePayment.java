package net.voxelindustry.voidheart.common.content.rune;

import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.voxelindustry.voidheart.common.content.research.VoidGrafts;
import net.voxelindustry.voidheart.common.curse.Corruption;
import net.voxelindustry.voidheart.common.energy.VoidEnergy;
import org.jspecify.annotations.Nullable;

import java.util.Locale;

/**
 * What a rune costs each time it answers. The four essence elements draw their charge from what carries them. Void draws its charge too, which only void
 * energy refills, and answers only where the void reaches: inside a pylon's field, by a Walking Pylon, or in the void itself. Offering holds no charge and is
 * paid in its user's own experience as it gives. Hunger draws Suffering's charge, as the ley glyph it doubles does. A rune holding profane glyphs, Fouled or the
 * Deities', also corrupts its user each time, and a Hunger rune gnaws at its user's own food.
 */
public final class RunePayment
{
    public enum Shortfall
    {
        /** Its carrier's charge is too low. */
        SPENT,
        /** Its user has too little experience to give. */
        UNGIVEN,
        /** It is Void, and the void does not reach where its user stands. */
        UNFOLDED;

        public String key()
        {
            return name().toLowerCase(Locale.ROOT);
        }
    }

    private RunePayment()
    {
    }

    /**
     * Why the holder can't pay this cost now, or null when they can. Whether the void reaches is only known on the server.
     */
    public static @Nullable Shortfall shortfall(Player holder, ItemStack carrier, Glyph element, int cost)
    {
        if (element == Glyph.VOID && holder.level() instanceof ServerLevel level && !voidReaches(level, holder.blockPosition()))
            return Shortfall.UNFOLDED;
        if (holder.hasInfiniteMaterials())
            return null;
        if (element == Glyph.OFFERING)
            return experienceHeld(holder) < experience(cost) ? Shortfall.UNGIVEN : null;
        return RuneHolders.charge(carrier) < cost ? Shortfall.SPENT : null;
    }

    /**
     * Takes the cost from the carrier's charge, or from the holder's experience for an Offering, and what a profane rune asks of its user.
     *
     * @return whether it was paid; nothing is taken when it can't be
     */
    public static boolean pay(Player holder, ItemStack carrier, Rune rune, Glyph element, int cost)
    {
        if (shortfall(holder, carrier, element, cost) != null)
            return false;
        if (!holder.hasInfiniteMaterials())
        {
            if (element == Glyph.OFFERING)
                holder.giveExperiencePoints(-experience(cost));
            else
                RuneHolders.setCharge(carrier, element, RuneHolders.charge(carrier) - cost);
        }
        foul(holder, rune);
        return true;
    }

    /**
     * A rune holding profane glyphs corrupts whoever uses it, each time, however its answer was paid, and Hunger gnaws at its user's food.
     */
    public static void foul(Player holder, Rune rune)
    {
        if (!(holder instanceof ServerPlayer player) || player.isCreative())
            return;
        int corruption = RuneBalance.corruption(rune);
        if (corruption > 0)
            Corruption.raise(player, corruption);
        if (rune.has(Glyph.HUNGER))
            player.causeFoodExhaustion(RuneBalance.HUNGER_GNAW);
    }

    /**
     * Experience points an Offering answer takes, for what another element's answer would draw in charge.
     */
    public static int experience(int cost)
    {
        return (int) Math.ceil(cost * RuneBalance.OFFERING_POINTS_PER_CHARGE);
    }

    /**
     * The experience points the holder has now, from their level and its progress. Unlike {@code totalExperience}, it falls when levels are spent on
     * enchanting or at an anvil.
     */
    public static int experienceHeld(Player holder)
    {
        int points = 0;
        for (int level = 0; level < holder.experienceLevel; level++)
            points += pointsForLevel(level);
        return points + Math.round(holder.experienceProgress * pointsForLevel(holder.experienceLevel));
    }

    private static int pointsForLevel(int level)
    {
        return level >= 30 ? 112 + (level - 30) * 9 : level >= 15 ? 37 + (level - 15) * 5 : 7 + level * 2;
    }

    /**
     * Whether the void reaches a place: in the void itself, or where void energy could be drawn.
     */
    public static boolean voidReaches(ServerLevel level, BlockPos pos)
    {
        return VoidGrafts.isVoid(level.dimension()) || VoidEnergy.available(level, pos) > 0;
    }
}
