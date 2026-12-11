package net.voxelindustry.voidheart.common.content.sin.appetite;

import net.fabricmc.fabric.api.tag.convention.v2.ConventionalBlockTags;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.Identifier;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.monster.Enemy;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.enchantment.EnchantmentHelper;
import net.minecraft.world.item.enchantment.Enchantments;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.AABB;
import net.voxelindustry.voidheart.common.content.research.Knowledge;
import net.voxelindustry.voidheart.common.content.sin.RavenousBite;
import net.voxelindustry.voidheart.common.setup.VoidHeartDataComponents;
import net.voxelindustry.voidheart.common.setup.VoidHeartTags;

import java.util.function.IntConsumer;
import java.util.function.Predicate;

/**
 * A Ravenous tool's appetite at work: it grows with every block the tool breaks or bites, and what it has taken changes how the bite eats. Without the sin
 * it sleeps, kept on the tool for when it is fused again.
 */
public final class Appetites
{
    /** Opens the appetite screen on a slot of the player's inventory, set by the client. */
    public static IntConsumer openFromSlot = slot -> {};

    private Appetites()
    {
    }

    public static Appetite of(ItemStack tool)
    {
        return tool.getOrDefault(VoidHeartDataComponents.APPETITE, Appetite.EMPTY);
    }

    /** Whether a biting tool carries an upgrade. */
    public static boolean has(ItemStack tool, AppetiteUpgrade upgrade)
    {
        return RavenousBite.bites(tool) && of(tool).has(upgrade);
    }

    /** Whether a biting tool pays a price. */
    public static boolean pays(ItemStack tool, AppetitePrice price)
    {
        return RavenousBite.bites(tool) && of(tool).pays(price);
    }

    public static Predicate<Identifier> knowing(ServerPlayer player)
    {
        var server = player.level().getServer();
        return research -> Knowledge.hasCompleted(server, player.getUUID(), research);
    }

    /**
     * A block the tool broke or bit: it grows the appetite, and gold mends a tool that learned to feed on it. A belch tells the player once it has earned
     * an upgrade it can take.
     */
    public static void ate(ServerPlayer player, ItemStack tool, BlockState state, float hardness)
    {
        if (!RavenousBite.bites(tool) || hardness <= 0)
            return;

        var before = of(tool);
        var after = before.fed(hardness);
        tool.set(VoidHeartDataComponents.APPETITE, after);
        if (after.earned() > before.earned())
        {
            var known = knowing(player);
            if (!before.upgradeable(known) && after.upgradeable(known))
                player.level().playSound(null, player.blockPosition(), SoundEvents.PLAYER_BURP, SoundSource.PLAYERS, 0.6F, 0.8F);
        }

        if (after.has(AppetiteUpgrade.GOLD_HUNGER))
            mend(tool, state);
    }

    private static void mend(ItemStack tool, BlockState state)
    {
        var mended = state.is(Blocks.NETHER_GOLD_ORE) ? AppetiteBalance.NETHER_GOLD_MEND : state.is(ConventionalBlockTags.GOLD_ORES) ? AppetiteBalance.GOLD_MEND : 0;
        if (mended > 0 && tool.isDamaged())
            tool.setDamageValue(Math.max(0, tool.getDamageValue() - mended));
    }

    /** What is left of a bitten block's hunger. */
    public static float exhaustion(ItemStack tool, float exhaustion)
    {
        return has(tool, AppetiteUpgrade.LEAN_APPETITE) ? exhaustion * AppetiteBalance.LEAN_EXHAUSTION : exhaustion;
    }

    /**
     * Takes an upgrade, if the tool may.
     *
     * @return whether it was taken
     */
    public static boolean take(ServerPlayer player, ItemStack tool, AppetiteUpgrade upgrade)
    {
        if (!RavenousBite.bites(tool) || !of(tool).canTake(upgrade, knowing(player)))
            return false;
        tool.set(VoidHeartDataComponents.APPETITE, of(tool).with(upgrade));
        return true;
    }

    /**
     * Chewing carries: every hostile mob within reach hears the bite through the stone and comes for its wielder, crying out as it turns.
     */
    public static void chew(ServerLevel level, ServerPlayer player, ItemStack tool)
    {
        if (!pays(tool, AppetitePrice.CHEWING_CARRIES))
            return;

        var radius = AppetiteBalance.CHEWING_RADIUS;
        var reach = AABB.ofSize(player.position(), radius * 2, radius * 2, radius * 2);
        for (var mob : level.getEntitiesOfClass(Mob.class, reach, mob -> hears(mob, player, radius)))
        {
            mob.setTarget(player);
            mob.playAmbientSound();
        }
    }

    private static boolean hears(Mob mob, ServerPlayer player, double radius)
    {
        return mob instanceof Enemy && mob.isAlive() && !mob.isNoAi() && !mob.getType().builtInRegistryHolder().is(VoidHeartTags.DEAF_TO_CHEWING)
               && mob.getTarget() != player && mob.distanceToSqr(player) <= radius * radius;
    }

    /**
     * Tempered: the durability a change would cost, after one more level of Unbreaking than the tool has. Each point Unbreaking let through is spared
     * again with the chance that makes the two together count as one level more.
     */
    public static int tempered(ServerLevel level, ItemStack tool, int amount)
    {
        if (amount <= 0 || !has(tool, AppetiteUpgrade.TEMPERED))
            return amount;

        var unbreaking = level.registryAccess().lookupOrThrow(Registries.ENCHANTMENT).get(Enchantments.UNBREAKING)
                .map(holder -> EnchantmentHelper.getItemEnchantmentLevel(holder, tool)).orElse(0);
        var spared = sparedChance(unbreaking, AppetiteBalance.TEMPERED_LEVELS);
        int kept = 0;
        for (int point = 0; point < amount; point++)
        {
            if (level.getRandom().nextFloat() >= spared)
                kept++;
        }
        return kept;
    }

    /**
     * Unbreaking lets a point through one time in {@code level + 1}. To count as {@code extra} more levels, a point it let through is spared again with the
     * chance that brings that to one time in {@code level + extra + 1}.
     */
    public static float sparedChance(int level, int extra)
    {
        return 1 - (level + 1F) / (level + extra + 1F);
    }
}
