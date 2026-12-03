package net.voxelindustry.voidheart.common.item;

import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Rarity;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.item.component.TooltipDisplay;
import net.minecraft.world.level.Level;
import net.voxelindustry.voidheart.VoidHeart;
import net.voxelindustry.voidheart.common.content.research.VoidGrafts;
import net.voxelindustry.voidheart.common.setup.VoidHeartDataComponents;
import net.voxelindustry.voidheart.common.world.VoidPocketState;

import java.util.function.Consumer;

import static net.voxelindustry.voidheart.VoidHeart.MODID;
import static org.apache.commons.lang3.StringUtils.capitalize;

public class PortalCoreItem extends Item
{
    public PortalCoreItem(Properties properties)
    {
        super(properties
                .rarity(Rarity.COMMON)
                .stacksTo(1));
    }

    /**
     * Whether a player may set a portal end here, on fresh bricks or on frames left from an older portal alike: they have a pocket with a flexion to spare,
     * and the place is not in someone else's pocket.
     */
    public static boolean checkPlayerMayLinkAndWarn(ServerPlayer player, Level world, BlockPos pos)
    {
        var pockets = VoidPocketState.getVoidPocketState(world);
        if (!pockets.hasPocket(player.getUUID()))
        {
            player.sendOverlayMessage(Component.translatable(MODID + ".no_pocket_for_player"));
            return false;
        }
        if (pockets.getHeartData(player.getUUID()).noFlexionLeft(VoidGrafts.attunementOf(player)))
        {
            player.sendOverlayMessage(Component.translatable(MODID + ".no_flexion_left"));
            return false;
        }
        if (world.dimension().equals(VoidHeart.VOID_WORLD_KEY) && pockets.ownerAt(pos).filter(owner -> !owner.equals(player.getUUID())).isPresent())
        {
            player.sendOverlayMessage(Component.translatable(MODID + ".portal_not_your_pocket"));
            return false;
        }
        return true;
    }

    public static boolean checkPearlUseHereAndWarn(ItemStack stack, boolean isInPocket, Player player)
    {
        var linkStart = stack.get(VoidHeartDataComponents.PORTAL_LINK);

        // If first point is already set then it must not be already inside a pocket
        if (isInPocket && (linkStart == null || !linkStart.firstPos().dimension().equals(VoidHeart.VOID_WORLD_KEY)))
            return true;
        // If first point is already set then it must be inside a pocket
        if (!isInPocket && (linkStart == null || linkStart.firstPos().dimension().equals(VoidHeart.VOID_WORLD_KEY)))
            return true;

        player.sendOverlayMessage(Component.translatable(MODID + ".must_be_inside_outside"));
        return false;
    }

    public static boolean doesPearlHasFirstPosition(ItemStack stack)
    {
        return stack.has(VoidHeartDataComponents.PORTAL_LINK);
    }

    public static void sendSuccessMessage(Player player, ItemStack stack, boolean alreadyHasFirstPoint)
    {
        if (alreadyHasFirstPoint)
            return;

        var linkStart = stack.get(VoidHeartDataComponents.PORTAL_LINK);
        if (linkStart != null && linkStart.firstPos().dimension().equals(VoidHeart.VOID_WORLD_KEY))
            player.sendOverlayMessage(Component.translatable(MODID + ".link_started_pocket"));
        else
            player.sendOverlayMessage(Component.translatable(MODID + ".link_started_outside"));
    }

    @Override
    public boolean isFoil(ItemStack stack)
    {
        return doesPearlHasFirstPosition(stack) || super.isFoil(stack);
    }

    @Override
    public void appendHoverText(ItemStack stack, TooltipContext context, TooltipDisplay display, Consumer<Component> tooltip, TooltipFlag flag)
    {
        var linkStart = stack.get(VoidHeartDataComponents.PORTAL_LINK);

        if (linkStart == null)
        {
            tooltip.accept(Component.translatable(MODID + ".portal_core.manual.lore"));
            return;
        }

        tooltip.accept(Component.translatable(MODID + ".portal_core.owner.lore", Component.nullToEmpty("§6" + linkStart.ownerName())));

        BlockPos blockPos = linkStart.firstPos().pos();

        if (linkStart.firstPos().dimension().equals(VoidHeart.VOID_WORLD_KEY))
        {
            tooltip.accept(Component.translatable(MODID + ".portal_core.pocket.lore", Component.nullToEmpty("§b" + linkStart.ownerName())));
            tooltip.accept(Component.translatable(MODID + ".portal_core.pocket.lore2",
                    Component.nullToEmpty("§2" + blockPos.getX() + "/" + blockPos.getY() + "/" + blockPos.getZ())));
        }
        else
        {
            tooltip.accept(Component.translatable(MODID + ".portal_core.external.lore",
                    Component.nullToEmpty("§6" + capitalize(linkStart.firstPos().dimension().identifier().getPath()))));
            tooltip.accept(Component.translatable(MODID + ".portal_core.pocket.lore2",
                    Component.nullToEmpty("§2" + blockPos.getX() + "/" + blockPos.getY() + "/" + blockPos.getZ())));
        }

        tooltip.accept(Component.translatable(MODID + ".portal_core.erase.lore"));
    }
}
