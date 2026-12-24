package net.voxelindustry.voidheart.common.content.sin.appetite;

import net.fabricmc.fabric.api.tag.convention.v2.ConventionalBlockTags;
import net.fabricmc.fabric.api.networking.v1.ServerPlayNetworking;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.registries.Registries;
import net.minecraft.tags.FluidTags;
import net.minecraft.world.level.block.LiquidBlock;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import net.minecraft.resources.ResourceKey;
import net.minecraft.world.damagesource.DamageType;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.monster.Enemy;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.food.FoodProperties;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.enchantment.EnchantmentHelper;
import net.minecraft.world.item.enchantment.Enchantments;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.levelgen.structure.BoundingBox;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.AABB;
import net.voxelindustry.voidheart.common.content.research.Knowledge;
import net.voxelindustry.voidheart.common.content.sin.RavenousBite;
import net.voxelindustry.voidheart.common.setup.VoidHeartDataComponents;
import net.voxelindustry.voidheart.common.setup.VoidHeartTags;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import java.util.function.IntConsumer;
import java.util.function.Predicate;

import static net.voxelindustry.voidheart.VoidHeart.MODID;

/**
 * A Ravenous tool's appetite at work: it grows with every block the tool breaks or bites, and what it has taken changes how the bite eats. Without the sin
 * it sleeps, kept on the tool for when it is fused again.
 */
public final class Appetites
{
    /** What each starved wielder still owes, short of half a heart, until their next bite takes it. */
    private static final Map<UUID, Float> OWED = new HashMap<>();

    public static final ResourceKey<DamageType> DEVOURED = ResourceKey.create(Registries.DAMAGE_TYPE, Identifier.fromNamespaceAndPath(MODID, "devoured"));

    /** Asks the server to open the appetite of the tool in a slot of the player's inventory, set by the client. */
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
     * A swing of the tool: it grows the appetite by the hardness of the block that paced it, the hardest of its bite, by less the faster the tool mines
     * that block, so upgrades come with time spent mining rather than with how much a bite takes. A belch tells the player once it has earned an upgrade
     * it can take.
     */
    public static void ate(ServerPlayer player, ItemStack tool, BlockState state, float hardness)
    {
        if (!RavenousBite.bites(tool) || hardness <= 0)
            return;

        var before = of(tool);
        var after = before.fed(hardness * AppetiteBalance.speedShare(miningSpeed(player, tool, state), hardness));
        tool.set(VoidHeartDataComponents.APPETITE, after);
        if (after.earned() > before.earned())
        {
            var known = knowing(player);
            if (!before.upgradeable(known) && after.upgradeable(known))
                player.level().playSound(null, player.blockPosition(), SoundEvents.PLAYER_BURP, SoundSource.PLAYERS, 0.6F, 0.8F);
        }
    }

    /** How fast the tool mines the block in this wielder's hands, Efficiency included, without passing effects such as Haste. */
    private static float miningSpeed(Player player, ItemStack tool, BlockState state)
    {
        float speed = tool.getDestroySpeed(state);
        return speed > 1 ? speed + (float) player.getAttributeValue(Attributes.MINING_EFFICIENCY) : speed;
    }

    /** Gold hunger: each gold ore the tool breaks or bites mends it a little. */
    public static void mend(ItemStack tool, BlockState state)
    {
        if (!RavenousBite.bites(tool) || !has(tool, AppetiteUpgrade.GOLD_HUNGER))
            return;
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
     * Spends a bitten block's hunger: on the sap rubbed on the tool, then on the wielder's food, or, when they are starved and the tool eats them, owed to
     * be taken from their health.
     *
     * @return the exhaustion owed, none unless starved
     */
    public static float spend(ServerPlayer player, ItemStack tool, float exhaustion)
    {
        var spent = payingSap(player, tool, exhaustion(tool, exhaustion));
        if (spent <= 0)
            return 0;
        if (RavenousBite.isStarved(player) && pays(tool, AppetitePrice.IT_EATS_YOU))
            return spent;
        player.causeFoodExhaustion(spent);
        return 0;
    }

    /** The Hungry sap rubbed on a biting tool, none on any other. */
    public static RubbedSap sapOn(ItemStack tool)
    {
        return RavenousBite.bites(tool) ? tool.getOrDefault(VoidHeartDataComponents.RUBBED_SAP, RubbedSap.NONE) : RubbedSap.NONE;
    }

    /** Has the sap on a tool pay what it can of a hunger, and gives back what it left. Its wielder is told as the last of it goes. */
    private static float payingSap(ServerPlayer player, ItemStack tool, float exhaustion)
    {
        var sap = sapOn(tool);
        if (sap.isGone())
            return exhaustion;
        var left = sap.paying(exhaustion);
        if (left.isGone())
        {
            tool.remove(VoidHeartDataComponents.RUBBED_SAP);
            player.sendOverlayMessage(Component.translatable(MODID + ".appetite.sap.gone"));
        }
        else
            tool.set(VoidHeartDataComponents.RUBBED_SAP, left);
        return sap.unpaid(exhaustion);
    }

    /**
     * It eats you: takes what a starved wielder owes from their health, a heart for each {@link AppetiteBalance#DEVOURED_EXHAUSTION}, through armour.
     * Half hearts only, so the rest stays owed to their next bite, however short the bites.
     */
    public static void devour(ServerLevel level, ServerPlayer player, float owed)
    {
        if (owed <= 0)
            return;
        owed += OWED.getOrDefault(player.getUUID(), 0F);
        float halves = (float) Math.floor(owed / AppetiteBalance.DEVOURED_EXHAUSTION * 2);
        if (halves > 0)
            player.hurtServer(level, level.damageSources().source(DEVOURED), halves);
        float left = owed - halves * AppetiteBalance.DEVOURED_EXHAUSTION / 2;
        if (left > 0)
            OWED.put(player.getUUID(), left);
        else
            OWED.remove(player.getUUID());
    }

    /** Forgets what a wielder leaving the server still owed. */
    public static void forget(UUID player)
    {
        OWED.remove(player);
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
     * Sealing maw: water and lava, source or flowing, in the blocks a ring of the bite took and in any block touching them by a face, turn to cobblestone, or
     * to cobbled deepslate where the ring took deepslate. Only free fluid: a waterlogged block keeps its water.
     */
    public static void seal(ServerLevel level, ServerPlayer player, ItemStack tool, List<BlockPos> bitten, boolean deepslate)
    {
        if (bitten.isEmpty() || !has(tool, AppetiteUpgrade.SEALING_MAW))
            return;
        var stone = (deepslate ? Blocks.COBBLED_DEEPSLATE : Blocks.COBBLESTONE).defaultBlockState();
        var sealed = new HashSet<BlockPos>();
        for (var pos : bitten)
        {
            sealIfFluid(level, player, pos, stone, sealed);
            for (var side : Direction.values())
                sealIfFluid(level, player, pos.relative(side), stone, sealed);
        }
        if (!sealed.isEmpty())
            level.playSound(null, bitten.getFirst(), SoundEvents.LAVA_EXTINGUISH, SoundSource.BLOCKS, 0.5F, 1.4F);
    }

    private static void sealIfFluid(ServerLevel level, ServerPlayer player, BlockPos pos, BlockState stone, Set<BlockPos> sealed)
    {
        if (sealed.contains(pos))
            return;
        var state = level.getBlockState(pos);
        if (!isFreeFluid(state) || !level.mayInteract(player, pos))
            return;
        level.setBlockAndUpdate(pos, stone);
        sealed.add(pos.immutable());
    }

    /** Water or lava standing in a block of its own, or a bubble column, not held by a waterlogged block. */
    public static boolean isFreeFluid(BlockState state)
    {
        return (state.getBlock() instanceof LiquidBlock || state.is(Blocks.BUBBLE_COLUMN))
               && (state.getFluidState().is(FluidTags.WATER) || state.getFluidState().is(FluidTags.LAVA));
    }

    /**
     * Ore scent: after a square bite, the ores within reach behind its walls and back face, none of their faces open to air, are sent to the wielder to show
     * through the stone. The side the bite was struck from is left out, since the wielder stands there.
     *
     * @param face the face struck, toward the wielder
     */
    public static void scent(ServerLevel level, ServerPlayer player, ItemStack tool, BoundingBox eaten, Direction face)
    {
        if (!has(tool, AppetiteUpgrade.ORE_SCENT))
            return;
        int reach = AppetiteBalance.SCENT_REACH;
        int minX = eaten.minX() - reach, minY = eaten.minY() - reach, minZ = eaten.minZ() - reach;
        int maxX = eaten.maxX() + reach, maxY = eaten.maxY() + reach, maxZ = eaten.maxZ() + reach;
        // Nothing in front of the struck face
        switch (face)
        {
            case DOWN -> minY = eaten.minY();
            case UP -> maxY = eaten.maxY();
            case NORTH -> minZ = eaten.minZ();
            case SOUTH -> maxZ = eaten.maxZ();
            case WEST -> minX = eaten.minX();
            case EAST -> maxX = eaten.maxX();
        }

        var found = new ArrayList<BlockPos>();
        for (var pos : BlockPos.betweenClosed(minX, minY, minZ, maxX, maxY, maxZ))
        {
            if (eaten.isInside(pos))
                continue;
            var state = level.getBlockState(pos);
            if (RavenousBite.isOre(state) && buried(level, pos))
                found.add(pos.immutable());
        }
        if (found.isEmpty())
            return;
        var center = eaten.getCenter();
        found.sort(java.util.Comparator.comparingDouble(pos -> pos.distSqr(center)));
        var shown = found.subList(0, Math.min(found.size(), AppetiteBalance.SCENT_MOST));
        var states = shown.stream().map(pos -> Block.getId(level.getBlockState(pos))).toList();
        ServerPlayNetworking.send(player, new OreScentPayload(List.copyOf(shown), states));
    }

    private static boolean buried(ServerLevel level, BlockPos pos)
    {
        for (var side : Direction.values())
        {
            if (level.getBlockState(pos.relative(side)).isAir())
                return false;
        }
        return true;
    }

    /**
     * Picky eater: while a tool paying it rides in the hotbar, food feeds half its hunger and saturation, rounded down, unless it is gilded.
     */
    public static FoodProperties fed(Player player, ItemStack food, FoodProperties properties)
    {
        if (food.is(VoidHeartTags.GILDED_FOOD) || !picky(player))
            return properties;
        return new FoodProperties(properties.nutrition() / 2, properties.saturation() / 2, properties.canAlwaysEat());
    }

    /** Whether a tool in the hotbar pays Picky eater. */
    public static boolean picky(Player player)
    {
        var inventory = player.getInventory();
        for (int slot = 0; slot < Inventory.getSelectionSize(); slot++)
        {
            if (pays(inventory.getItem(slot), AppetitePrice.PICKY_EATER))
                return true;
        }
        return false;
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
