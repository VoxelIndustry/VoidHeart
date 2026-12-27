package net.voxelindustry.voidheart.common.content.scorpion;

import net.minecraft.ChatFormatting;
import net.minecraft.core.Direction;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.item.component.TooltipDisplay;
import net.minecraft.world.item.context.UseOnContext;
import net.minecraft.world.phys.Vec3;
import net.voxelindustry.voidheart.common.content.covenant.Allies;
import net.voxelindustry.voidheart.common.setup.VoidHeartSounds;
import org.jspecify.annotations.Nullable;

import java.util.UUID;
import java.util.function.Consumer;

import static net.voxelindustry.voidheart.VoidHeart.MODID;

/**
 * A scorpion folded up to be carried, its store kept as it was. Used on the ground with room over it, it unfolds there, for its owner or their covenant;
 * one never unfolded is whoever's first unfolds it. Its scorpion called home meanwhile, it falls to dust.
 */
public class FoldedScorpionItem extends Item
{
    private static final int   STALE_CHECK = 20;
    private static final int   BAR = 0x8A3DF0;
    /** How far round where it is used it looks for room, nearest first. */
    private static final double AROUND = 1.5, STEP = 0.5;

    public FoldedScorpionItem(Properties properties)
    {
        super(properties.stacksTo(1).fireResistant());
    }

    public static FoldedScorpion of(ItemStack stack)
    {
        return stack.getOrDefault(ScorpionContent.FOLDED, FoldedScorpion.NEW);
    }

    public static ItemStack holding(@Nullable UUID owner, @Nullable UUID body, int charge)
    {
        var stack = new ItemStack(ScorpionContent.FOLDED_SCORPION);
        stack.set(ScorpionContent.FOLDED, new FoldedScorpion(java.util.Optional.ofNullable(owner), java.util.Optional.ofNullable(body), charge));
        return stack;
    }

    @Override
    public InteractionResult useOn(UseOnContext context)
    {
        if (!(context.getLevel() instanceof ServerLevel level))
            return InteractionResult.SUCCESS;
        var player = context.getPlayer();
        var stack = context.getItemInHand();
        if (player == null)
            return InteractionResult.FAIL;
        if (crumbles(level, stack))
        {
            crumble(level, player, stack);
            return InteractionResult.SUCCESS_SERVER;
        }

        var folded = of(stack);
        var scorpions = Scorpions.get(level.getServer());
        var owner = folded.owner().orElse(player.getUUID());
        if (!Allies.allied(player, owner))
            return refuse(player, "not_yours");
        if (folded.owner().isEmpty() && scorpions.book().of(owner) != null)
            return refuse(player, "have_one");

        boolean onDock = level.getBlockState(context.getClickedPos()).is(ScorpionContent.DOCK);
        var dock = onDock ? ScorpionDockBlock.middle(context.getClickedPos(), level.getBlockState(context.getClickedPos())) : null;
        var from = dock != null ? ScorpionDockBlock.standAt(dock)
                : context.getClickedFace() == Direction.UP ? context.getClickLocation() : Vec3.atBottomCenterOf(context.getClickedPos().relative(context.getClickedFace()));
        if (Scorpions.barred(level, from))
            return refuse(player, "barred");
        var at = dock != null ? Scorpions.hasRoom(level, from) ? from : null : roomNear(level, from);
        if (at == null || !player.mayUseItemAt(context.getClickedPos(), context.getClickedFace(), stack))
            return refuse(player, "no_room");

        Scorpions.stand(level, at, dock != null ? ScorpionDockBlock.yaw(level.getBlockState(dock)) : player.getYRot(), owner, folded.charge());
        stack.consume(1, player);
        return InteractionResult.SUCCESS_SERVER;
    }

    private static InteractionResult refuse(Player player, String why)
    {
        player.sendOverlayMessage(Component.translatable(MODID + ".kernacian_scorpion." + why));
        return InteractionResult.FAIL;
    }

    private static @Nullable Vec3 roomNear(ServerLevel level, Vec3 from)
    {
        Vec3 best = null;
        for (double x = -AROUND; x <= AROUND; x += STEP)
            for (double z = -AROUND; z <= AROUND; z += STEP)
            {
                var at = from.add(x, 0, z);
                if ((best == null || at.distanceToSqr(from) < best.distanceToSqr(from)) && !Scorpions.barred(level, at) && Scorpions.hasRoom(level, at))
                    best = at;
            }
        return best;
    }

    /** Whether its scorpion has another body by now, so that this one is nothing. */
    private static boolean crumbles(ServerLevel level, ItemStack stack)
    {
        var folded = of(stack);
        return folded.owner().isPresent() && folded.body().isPresent()
               && !Scorpions.get(level.getServer()).book().isCurrent(folded.owner().get(), folded.body().get());
    }

    private static void crumble(ServerLevel level, Entity holder, ItemStack stack)
    {
        stack.setCount(0);
        level.playSound(null, holder.blockPosition(), VoidHeartSounds.FOLDED_SCORPION_CRUMBLE, SoundSource.PLAYERS, 0.8F, 1);
        if (holder instanceof Player player)
            player.sendOverlayMessage(Component.translatable(MODID + ".kernacian_scorpion.crumbled"));
    }

    @Override
    public void inventoryTick(ItemStack stack, ServerLevel level, Entity owner, @Nullable EquipmentSlot slot)
    {
        if (owner.tickCount % STALE_CHECK == 0 && crumbles(level, stack))
            crumble(level, owner, stack);
    }

    // Its store, as a cell shows its own -------------------------------------------------------------------------------

    @Override
    public boolean isBarVisible(ItemStack stack)
    {
        return of(stack).charge() > 0;
    }

    @Override
    public int getBarWidth(ItemStack stack)
    {
        return Math.round(MAX_BAR_WIDTH * of(stack).charged());
    }

    @Override
    public int getBarColor(ItemStack stack)
    {
        return BAR;
    }

    @Override
    public void appendHoverText(ItemStack stack, TooltipContext context, TooltipDisplay display, Consumer<Component> tooltip, TooltipFlag flag)
    {
        if (of(stack).charge() <= 0)
            tooltip.accept(Component.translatable(MODID + ".kernacian_scorpion.empty").withStyle(ChatFormatting.GRAY));
        tooltip.accept(Component.translatable(MODID + ".kernacian_scorpion.unfolds").withStyle(ChatFormatting.DARK_GRAY));
    }
}
