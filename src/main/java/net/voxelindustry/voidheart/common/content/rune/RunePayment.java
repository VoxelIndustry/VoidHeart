package net.voxelindustry.voidheart.common.content.rune;

import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.voxelindustry.voidheart.common.content.repair.ExperienceSkullTile;
import net.voxelindustry.voidheart.common.content.research.VoidGrafts;
import net.voxelindustry.voidheart.common.curse.Corruption;
import net.voxelindustry.voidheart.common.energy.VoidEnergy;
import org.jspecify.annotations.Nullable;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Locale;

/**
 * What a rune costs each time it answers. The four essence elements draw their charge from what carries them. Void draws its charge too, which only void
 * energy refills, and answers only where the void reaches: inside a pylon's field, by a Walking Pylon, or in the void itself. Offering holds no charge and is
 * paid in experience as it gives: first from Experience Skulls near its user, then from their own levels. Hunger draws Suffering's charge, as the ley glyph
 * it doubles does. A rune holding profane glyphs, Fouled or the Deities', also corrupts its user each time, and a Hunger rune gnaws at its user's own food.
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
            return experienceGivable(holder) < experience(cost) ? Shortfall.UNGIVEN : null;
        return RuneHolders.charge(carrier) < cost ? Shortfall.SPENT : null;
    }

    /**
     * Takes the cost from the carrier's charge, or for an Offering from the skulls near the holder and then their own experience, and what a profane rune
     * asks of its user.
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
                giveUp(holder, experience(cost));
            else
                RuneHolders.setCharge(carrier, element, RuneHolders.charge(carrier) - cost);
        }
        foul(holder, rune);
        return true;
    }

    /**
     * A rune holding profane glyphs corrupts whoever uses it, each time, however its answer was paid, and a soul is heard leaving with it; Hunger gnaws at its
     * user's food.
     */
    public static void foul(Player holder, Rune rune)
    {
        if (!(holder instanceof ServerPlayer player))
            return;
        int corruption = RuneBalance.corruption(rune);
        if (corruption > 0)
            fouledSound(player.level(), player.getX(), player.getY() + player.getEyeHeight() * 0.7, player.getZ());
        if (player.isCreative())
            return;
        if (corruption > 0)
            Corruption.raise(player, corruption);
        if (rune.has(Glyph.HUNGER))
            player.causeFoodExhaustion(RuneBalance.HUNGER_GNAW);
    }

    /** The soul escape heard each time a profane rune answers. */
    public static void fouledSound(Level level, double x, double y, double z)
    {
        level.playSound(null, x, y, z, SoundEvents.SOUL_ESCAPE.value(), SoundSource.PLAYERS, 1.2F, 0.8F + level.getRandom().nextFloat() * 0.3F);
    }

    /**
     * Experience points an Offering answer takes, for what another element's answer would draw in charge.
     */
    public static int experience(int cost)
    {
        return (int) Math.ceil(cost * RuneBalance.OFFERING_POINTS_PER_CHARGE);
    }

    /**
     * The experience an Offering can take from the holder: what the skulls near them hold and their own.
     */
    public static int experienceGivable(Player holder)
    {
        long points = experienceHeld(holder);
        for (var skull : skullsNear(holder))
            points += skull.getExperience();
        return (int) Math.min(Integer.MAX_VALUE, points);
    }

    /**
     * Takes experience for an Offering from the skulls near the holder, the emptiest first so full ones stay whole for the altar, then the rest from the holder.
     */
    private static void giveUp(Player holder, int points)
    {
        for (var skull : skullsNear(holder))
        {
            if (points <= 0)
                return;
            int taken = Math.min(points, skull.getExperience());
            skull.setExperience(skull.getExperience() - taken);
            skull.setChanged();
            points -= taken;
        }
        if (points > 0)
            holder.giveExperiencePoints(-points);
    }

    /**
     * The Experience Skulls that hold something within reach of the holder, as the altar finds them around itself, emptiest first.
     */
    public static List<ExperienceSkullTile> skullsNear(Player holder)
    {
        int radius = RuneBalance.OFFERING_SKULL_RADIUS;
        var origin = holder.blockPosition();
        var skulls = new ArrayList<ExperienceSkullTile>();
        for (var pos : BlockPos.betweenClosed(origin.offset(-radius, -2, -radius), origin.offset(radius, 3, radius)))
            if (holder.level().getBlockEntity(pos) instanceof ExperienceSkullTile skull && skull.getExperience() > 0)
                skulls.add(skull);
        skulls.sort(Comparator.comparingInt(ExperienceSkullTile::getExperience));
        return skulls;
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
