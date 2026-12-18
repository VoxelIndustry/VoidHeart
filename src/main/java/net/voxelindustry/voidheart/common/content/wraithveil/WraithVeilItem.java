package net.voxelindustry.voidheart.common.content.wraithveil;

import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.Pose;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Rarity;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.item.component.TooltipDisplay;
import net.minecraft.world.item.context.UseOnContext;
import net.minecraft.world.phys.Vec3;
import net.voxelindustry.voidheart.common.content.sanctum.Sanctums;
import net.voxelindustry.voidheart.common.content.wraithveil.WallPassagePlan.Bore;
import net.voxelindustry.voidheart.common.content.wraithveil.WallPassagePlan.Plan;
import net.voxelindustry.voidheart.common.world.underway.MosaicDoor;
import org.jspecify.annotations.Nullable;

import java.util.function.Consumer;

import static net.voxelindustry.voidheart.VoidHeart.MODID;

/**
 * Pressed to a wall, floor or ceiling, it marks the surface black the way a wraith does and opens a tunnel of shadow through to the other side,
 * which its bearer may walk until it collapses. Where the way cannot be crossed no mark shows, and using it does nothing.
 * <p>
 * The Wraith Veil bores a tunnel for a body on foot; the Wraith Pall, woven over one, bores it wide and tall enough for a Void Armor wearer, and
 * hangs on the frame's racks so it can be used while worn.
 */
public class WraithVeilItem extends Item
{
    private final Bore bore;

    public WraithVeilItem(Properties properties, Bore bore)
    {
        super(properties.rarity(bore == Bore.VEIL ? Rarity.UNCOMMON : Rarity.RARE).stacksTo(1));
        this.bore = bore;
    }

    public Bore bore()
    {
        return bore;
    }

    private String key()
    {
        return bore == Bore.VEIL ? "wraith_veil" : "wraith_pall";
    }

    @Override
    public void appendHoverText(ItemStack stack, TooltipContext context, TooltipDisplay display, Consumer<Component> tooltip, TooltipFlag flag)
    {
        tooltip.accept(Component.translatable(MODID + "." + key() + ".lore").withStyle(ChatFormatting.GRAY));
        tooltip.accept(Component.translatable(MODID + "." + key() + ".use", WallPassagePlan.MAX_DEPTH).withStyle(ChatFormatting.DARK_GRAY));
    }

    /**
     * @return the tunnel this would open from where the player stands, used on that face at that point, or null where it cannot
     */
    public @Nullable Plan plan(Player player, BlockPos clicked, Direction face, Vec3 hit)
    {
        // A Void Armor wearer stands too tall for a Veil's tunnel, so only the Pall opens one for them
        var fitted = bore.forBody(player.getDimensions(Pose.STANDING).height());
        if (fitted == null)
            return null;
        return WallPassagePlan.plan(WallPassages.cells(player.level(), player), fitted, clicked, face, player.position(), hit);
    }

    @Override
    public InteractionResult useOn(UseOnContext context)
    {
        var player = context.getPlayer();
        if (player == null || !WallPassages.canStart(player))
            return InteractionResult.PASS;

        var level = context.getLevel();
        // Pressed to the door in a temple's mosaic, it opens the way to that temple's sanctum instead
        if (MosaicDoor.at(level, context.getClickedPos(), context.getClickedFace()) != null)
        {
            if (level instanceof ServerLevel serverLevel && Sanctums.tryOpen(serverLevel, context.getClickedPos(), context.getClickedFace()))
                player.getCooldowns().addCooldown(context.getItemInHand(), Plan.cooldownTicks());
            return InteractionResult.SUCCESS;
        }

        var plan = plan(player, context.getClickedPos(), context.getClickedFace(), context.getClickLocation());
        if (plan == null)
            return InteractionResult.FAIL;

        if (player instanceof ServerPlayer serverPlayer)
        {
            WallPassages.begin(serverPlayer, plan);
            player.getCooldowns().addCooldown(context.getItemInHand(), Plan.cooldownTicks());
        }
        return InteractionResult.SUCCESS;
    }
}
