package net.voxelindustry.voidheart.common.content.trawler;

import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.core.GlobalPos;
import net.minecraft.core.component.DataComponents;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntitySpawnReason;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.item.component.LodestoneTracker;
import net.minecraft.world.item.component.TooltipDisplay;
import net.minecraft.world.item.context.UseOnContext;
import net.minecraft.world.phys.AABB;
import net.voxelindustry.voidheart.common.content.armillary.ArmillaryConnections;
import net.voxelindustry.voidheart.common.world.dungeon.DungeonAddress;
import net.voxelindustry.voidheart.common.world.dungeon.VoidDungeons;
import org.jspecify.annotations.Nullable;

import java.util.Optional;
import java.util.function.Consumer;

import static net.voxelindustry.voidheart.VoidHeart.MODID;

/**
 * A World Trawler's anchor, made in its bay and charged there with Contravoid: each depth charged lights one of its rings. Carried into a bubble no deeper
 * than its rings reach, its needle turns toward the one place the trawler's grapple can find, see {@link AnchorSite}, and it is set there.
 */
public class TrawlAnchorItem extends Item
{
    /** How far from its site, each way, a player may set it and still have it find the site. */
    public static final int SITE_REACH = 2;
    private static final int NEEDLE_INTERVAL_TICKS = 10;
    private static final double BUSY_REACH = 16;

    public TrawlAnchorItem(Properties properties)
    {
        super(properties);
    }

    /** The depth its rings reach, 0 when none is lit or it carries no charge. */
    public static int depth(ItemStack stack)
    {
        var charge = stack.get(TrawlerContent.ANCHOR_CHARGE);
        return charge == null ? 0 : charge.depth();
    }

    /** @return the block the anchor must be set in for this bubble, in the world */
    public static BlockPos siteOf(ServerLevel level, DungeonAddress address)
    {
        var site = AnchorSite.of(VoidDungeons.plan(level.getSeed(), address));
        return address.origin().offset(site.x(), site.y(), site.z());
    }

    /**
     * Inside a bubble the needle keeps to the site, held as a lodestone target the item model turns toward. Anywhere else it rests.
     */
    @Override
    public void inventoryTick(ItemStack stack, ServerLevel level, Entity entity, @Nullable EquipmentSlot slot)
    {
        if (entity.tickCount % NEEDLE_INTERVAL_TICKS != 0)
            return;
        var address = level.dimension() == VoidDungeons.WORLD_KEY ? DungeonAddress.at(entity.getBlockX(), entity.getBlockZ()) : null;
        if (address == null)
        {
            if (stack.has(DataComponents.LODESTONE_TRACKER))
                stack.remove(DataComponents.LODESTONE_TRACKER);
            return;
        }
        var target = new LodestoneTracker(Optional.of(GlobalPos.of(level.dimension(), siteOf(level, address))), false);
        if (!target.equals(stack.get(DataComponents.LODESTONE_TRACKER)))
            stack.set(DataComponents.LODESTONE_TRACKER, target);
    }

    @Override
    public InteractionResult useOn(UseOnContext context)
    {
        if (!(context.getLevel() instanceof ServerLevel level))
            return InteractionResult.SUCCESS;
        var stack = context.getItemInHand();
        var charge = stack.get(TrawlerContent.ANCHOR_CHARGE);
        if (charge == null)
            return InteractionResult.PASS;

        var placed = context.getClickedPos().relative(context.getClickedFace());
        var address = level.dimension() == VoidDungeons.WORLD_KEY ? DungeonAddress.at(placed.getX(), placed.getZ()) : null;
        var site = address == null ? null : siteOf(level, address);
        String refusal = refusal(level, charge, address, site, placed);
        if (refusal != null || site == null)
        {
            if (context.getPlayer() instanceof ServerPlayer player)
                player.sendOverlayMessage(Component.translatable("voidheart.trawl_anchor." + refusal));
            return InteractionResult.FAIL;
        }

        if (set(level, charge, address, site) == null)
            return InteractionResult.FAIL;
        stack.consume(1, context.getPlayer());
        return InteractionResult.SUCCESS;
    }

    /**
     * Sets an anchor at a bubble's site and holds its connection still, past every check but the hold's own, for the item and for commands.
     */
    public static @Nullable TrawlAnchorEntity set(ServerLevel level, AnchorCharge charge, DungeonAddress address, BlockPos site)
    {
        var anchor = TrawlerContent.SET_ANCHOR.create(level, EntitySpawnReason.TRIGGERED);
        if (anchor == null || !ArmillaryConnections.get(level.getServer()).hold(address))
            return null;
        anchor.snapTo(site.getX() + 0.5, site.getY(), site.getZ() + 0.5, 0, 0);
        anchor.setUp(charge, address.difficulty());
        level.addFreshEntity(anchor);
        level.playSound(null, site, SoundEvents.ANVIL_PLACE, SoundSource.BLOCKS, 0.8F, 0.5F);
        level.playSound(null, site, SoundEvents.BEACON_ACTIVATE, SoundSource.BLOCKS, 1, 0.5F);
        return anchor;
    }

    /**
     * @return why the anchor can't be set from there, as the end of its line's key, or null if it can
     */
    private static @Nullable String refusal(ServerLevel level, AnchorCharge charge, @Nullable DungeonAddress address, @Nullable BlockPos site, BlockPos placed)
    {
        if (address == null || site == null)
            return "no_bubble";
        if (!answers(level, charge))
            return "dead";
        if (address.difficulty() > charge.depth())
            return "shallow";
        var connections = ArmillaryConnections.get(level.getServer());
        var connection = connections.get(address);
        if (connection == null || connection.dimension() != charge.trawler().dimension()
            || !connection.armillary().equals(TrawlerLayout.coreUnder(charge.trawler().pos())))
            return "unbound";
        if (connections.isSevered(address) || connections.isHauled(address))
            return "slipping";
        if (!level.getEntitiesOfClass(TrawlAnchorEntity.class, new AABB(site).inflate(BUSY_REACH)).isEmpty())
            return "busy";
        if (Math.abs(placed.getX() - site.getX()) > SITE_REACH || Math.abs(placed.getZ() - site.getZ()) > SITE_REACH
            || Math.abs(placed.getY() - site.getY()) > SITE_REACH)
            return "elsewhere";
        return null;
    }

    /** Whether the trawler that made this anchor still stands formed and still answers to it, its last. */
    private static boolean answers(ServerLevel level, AnchorCharge charge)
    {
        var home = level.getServer().getLevel(charge.trawler().dimension());
        return home != null && home.getBlockEntity(charge.trawler().pos()) instanceof TrawlerCrownTile crown && crown.isFormed()
               && crown.getSerial() == charge.serial();
    }

    @Override
    public void appendHoverText(ItemStack stack, TooltipContext context, TooltipDisplay display, Consumer<Component> tooltip, TooltipFlag flag)
    {
        tooltip.accept(Component.translatable(MODID + ".trawl_anchor.lore").withStyle(ChatFormatting.GRAY));
        tooltip.accept(Component.translatable(MODID + ".trawl_anchor.rings." + depth(stack)).withStyle(ChatFormatting.DARK_GRAY));
    }
}
