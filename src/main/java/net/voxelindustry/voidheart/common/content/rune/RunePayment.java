package net.voxelindustry.voidheart.common.content.rune;

import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.voxelindustry.voidheart.common.content.research.VoidGrafts;
import net.voxelindustry.voidheart.common.curse.Corruption;
import net.voxelindustry.voidheart.common.energy.VoidEnergy;
import org.jspecify.annotations.Nullable;

import java.util.Locale;

/**
 * What a rune costs each time it answers. Every element draws its charge from what carries it, poured in as its essence. Void answers only where the void
 * reaches: inside a pylon's field, by a Walking Pylon, or in the void itself. Hunger draws Suffering's charge, as the ley glyph it doubles does. A rune holding profane glyphs, Fouled or the Deities', also corrupts its user each time, and a Hunger rune gnaws at its user's own food.
 */
public final class RunePayment
{
    public enum Shortfall
    {
        /** Its carrier's charge is too low. */
        SPENT,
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
        return shortfall(holder, holder, carrier, element, cost);
    }

    /**
     * Why the holder can't pay for an answer let go from {@code from}, themselves or a creature answering for them, or null when they can: Void answers only
     * where the void reaches {@code from}.
     */
    public static @Nullable Shortfall shortfall(LivingEntity from, Player holder, ItemStack carrier, Glyph element, int cost)
    {
        if (element == Glyph.VOID && from.level() instanceof ServerLevel level && !voidReaches(level, from.blockPosition()))
            return Shortfall.UNFOLDED;
        if (holder.hasInfiniteMaterials())
            return null;
        return RuneHolders.charge(carrier) < cost ? Shortfall.SPENT : null;
    }

    /**
     * Takes the cost from the carrier's charge, and what a profane rune asks of its user.
     *
     * @return whether it was paid; nothing is taken when it can't be
     */
    public static boolean pay(Player holder, ItemStack carrier, Rune rune, Glyph element, int cost)
    {
        return pay(holder, holder, carrier, rune, element, cost);
    }

    /**
     * Takes the cost of an answer let go from {@code from}, the holder or a creature answering for them, from the carrier's charge, and what a profane rune
     * asks of the holder.
     *
     * @return whether it was paid; nothing is taken when it can't be
     */
    public static boolean pay(LivingEntity from, Player holder, ItemStack carrier, Rune rune, Glyph element, int cost)
    {
        if (shortfall(from, holder, carrier, element, cost) != null)
            return false;
        if (!holder.hasInfiniteMaterials())
            RuneHolders.spendCharge(carrier, element, cost);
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
     * Whether the void reaches a place: in the void itself, or where void energy could be drawn.
     */
    public static boolean voidReaches(ServerLevel level, BlockPos pos)
    {
        return VoidGrafts.isVoid(level.dimension()) || VoidEnergy.available(level, pos) > 0;
    }
}
