package net.voxelindustry.voidheart.common.content.abomination.indwelling;

import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.item.component.TooltipDisplay;
import net.voxelindustry.voidheart.common.content.abomination.Abomination;
import net.voxelindustry.voidheart.common.content.research.Knowledge;

import org.jspecify.annotations.Nullable;

import java.util.function.Consumer;

/**
 * A knot of nerve pressed to one of its maker's creatures, or a mate's, to look out of it and drive it until they let go. See {@link Indwelling}.
 */
public class IndwellingGanglionItem extends Item
{
    public IndwellingGanglionItem(Properties properties)
    {
        super(properties.stacksTo(1));
    }

    @Override
    public InteractionResult interactLivingEntity(ItemStack stack, Player player, LivingEntity target, InteractionHand hand)
    {
        if (!(target instanceof Abomination body) || !body.isAlive())
            return InteractionResult.PASS;
        if (!(player instanceof ServerPlayer server))
            return InteractionResult.SUCCESS;
        var refusal = refusal(server, body);
        if (refusal != null)
        {
            server.sendOverlayMessage(Component.translatable(refusal));
            return InteractionResult.FAIL;
        }
        Indwelling.begin(server, body);
        return InteractionResult.SUCCESS;
    }

    /** Why this player can't take this creature, as a translation key, or null when they can. */
    private static @Nullable String refusal(ServerPlayer player, Abomination body)
    {
        if (!Knowledge.hasCompleted(player.level().getServer(), player.getUUID(), Indwelling.RESEARCH))
            return "voidheart.indwelling.untaught";
        if (!body.mayRide(player))
            return "voidheart.jar.not_yours";
        if (body.indweller() != null && !body.indweller().equals(player.getUUID()))
            return "voidheart.indwelling.taken";
        if (body.isVehicle() || body.isPassenger())
            return "voidheart.indwelling.carrying";
        return null;
    }

    @Override
    public void appendHoverText(ItemStack stack, TooltipContext context, TooltipDisplay display, Consumer<Component> tooltip, TooltipFlag flag)
    {
        tooltip.accept(Component.translatable("voidheart.indwelling_ganglion.use").withStyle(ChatFormatting.DARK_GRAY));
        tooltip.accept(Component.translatable("voidheart.indwelling_ganglion.leave").withStyle(ChatFormatting.DARK_GRAY));
    }
}
