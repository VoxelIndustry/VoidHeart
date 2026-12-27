package net.voxelindustry.voidheart.common.content.rune;

import net.minecraft.ChatFormatting;
import net.minecraft.core.component.DataComponents;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.HumanoidArm;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.ItemUseAnimation;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.item.component.TooltipDisplay;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.Vec3;
import net.voxelindustry.voidheart.common.advancement.Milestone;
import net.voxelindustry.voidheart.common.content.rune.mark.GravenMarks;
import net.voxelindustry.voidheart.common.setup.VoidHeartDataComponents;
import org.jspecify.annotations.Nullable;

import java.util.function.Consumer;

import static net.voxelindustry.voidheart.VoidHeart.MODID;

/**
 * A staff with a memoriam core that holds one slate, set into it at the Graving Table. Used, its rune's glyph lights on its head for a moment, then the rune is
 * cast, paid from the staff's charge of the rune's element, which only a Rune Pedestal refills. A Void
 * rune answers only where the void reaches. A rune heavier than its holder can bear does not answer them. A rune whose arrangement is a litany its holder knows
 * casts that litany instead, at the litany's own cost and pace. After a cast the staff rests a while, on its own: other staves answer meanwhile.
 */
public class RuneStaffItem extends Item
{
    private static final int BAR_COLOR = 0xC9B2F2;

    // Where the staff's head shows in first person, near the lower right of the view
    private static final float HEAD_SIZE     = 0.07F;
    private static final double HEAD_FORWARD = 0.6;
    private static final double HEAD_SIDE    = 0.32;
    private static final double HEAD_DROP    = 0.2;
    /** Long enough to hold lit through the windup and burn out as the cast leaves. */
    private static final int    HEAD_LIFETIME = RuneBalance.CAST_WINDUP * 2 + 4;

    public RuneStaffItem(Properties properties)
    {
        super(properties.stacksTo(1));
    }

    /**
     * The rune of the slate set in the staff, or null while its core is empty.
     */
    public static @Nullable Rune rune(ItemStack stack)
    {
        return RuneHolders.rune(stack);
    }

    public static @Nullable Glyph element(ItemStack stack)
    {
        return RuneHolders.element(stack);
    }

    public static int charge(ItemStack stack)
    {
        return RuneHolders.charge(stack);
    }

    public static void setCharge(ItemStack stack, Glyph element, int amount)
    {
        RuneHolders.setCharge(stack, element, amount);
    }

    /**
     * Whether this staff is still resting from its last cast. Each staff rests on its own, so another one in hand answers at once.
     */
    public static boolean resting(ItemStack stack, Level level)
    {
        return level.getGameTime() < stack.getOrDefault(VoidHeartDataComponents.RUNE_REST, 0L);
    }

    private static void rest(ItemStack stack, Level level, int ticks)
    {
        stack.set(VoidHeartDataComponents.RUNE_REST, level.getGameTime() + ticks);
    }

    /**
     * A staff holding a litany its holder knows goes by the litany's name.
     */
    @Override
    public Component getName(ItemStack stack)
    {
        var rune = rune(stack);
        var litany = rune == null ? null : Litanies.shownName(rune, RuneCarrier.STAFF);
        return litany != null ? litany : super.getName(stack);
    }

    @Override
    public void appendHoverText(ItemStack stack, TooltipContext context, TooltipDisplay display, Consumer<Component> tooltip, TooltipFlag flag)
    {
        var rune = rune(stack);
        if (rune == null)
        {
            tooltip.accept(Component.translatable(MODID + ".rune_staff.empty").withStyle(ChatFormatting.DARK_GRAY));
            RuneText.starLine(stack, tooltip);
            return;
        }
        // A given name hides the litany's, so the tooltip says it instead
        var litany = stack.has(DataComponents.CUSTOM_NAME) ? Litanies.shownName(rune, RuneCarrier.STAFF) : null;
        if (litany != null)
            tooltip.accept(Component.translatable(MODID + ".rune.litany", litany).withStyle(ChatFormatting.GOLD));
        RuneText.tooltip(rune, RuneCarrier.STAFF, tooltip);
        tooltip.accept(Component.translatable(MODID + ".rune_staff.charge." + RuneHolders.fillWord(stack)).withStyle(ChatFormatting.DARK_AQUA));
        RuneText.starLine(stack, tooltip);
    }

    @Override
    public boolean isBarVisible(ItemStack stack)
    {
        return rune(stack) != null && RuneHolders.holdsCharge(element(stack));
    }

    @Override
    public int getBarWidth(ItemStack stack)
    {
        // A lighter slate set in a charged staff, or a cheaper star, leaves more than it now holds
        return Math.min(13, Math.round(13F * charge(stack) / Math.max(1, RuneHolders.capacity(stack))));
    }

    @Override
    public int getBarColor(ItemStack stack)
    {
        return BAR_COLOR;
    }

    @Override
    public InteractionResult use(Level level, Player player, InteractionHand hand)
    {
        var stack = player.getItemInHand(hand);
        // Used again while it swings its holder, Pendulum's Swing lets go, resting or not
        if (SwingChain.letGo(player))
            return InteractionResult.SUCCESS;
        if (resting(stack, level))
            return InteractionResult.PASS;
        var refusal = refusal(stack, player);
        if (refusal != null)
        {
            // Strain and the void's reach are only known on the server, so those refusals are told from there
            if (level.isClientSide() || "foreign".equals(refusal) || "unfolded".equals(refusal))
                player.sendOverlayMessage(Component.translatable(MODID + ".rune_staff." + refusal));
            return InteractionResult.FAIL;
        }
        player.startUsingItem(hand);
        return InteractionResult.CONSUME;
    }

    /**
     * Why the staff won't cast for its holder, or null when it will. Strain is only known on the server, which stops the cast there.
     */
    private static @Nullable String refusal(ItemStack stack, Player player)
    {
        var rune = rune(stack);
        if (rune == null)
            return "empty";
        var litany = Litanies.answering(player, rune, RuneCarrier.STAFF);
        if (litany == null && RuneEffects.resolve(rune, RuneCarrier.STAFF) == null)
            return "silent";
        var shortfall = RunePayment.shortfall(player, stack, element(stack), litany != null ? litany.cast().cost(player.level()) : RuneBalance.castCost(rune));
        if (shortfall != null)
            return shortfall.key();
        if (!player.level().isClientSide()
                && rune.weight() > GravenMarks.bearable(player))
            return "foreign";
        return null;
    }

    @Override
    public int getUseDuration(ItemStack stack, LivingEntity entity)
    {
        return RuneBalance.CAST_WINDUP;
    }

    @Override
    public ItemUseAnimation getUseAnimation(ItemStack stack)
    {
        return ItemUseAnimation.NONE;
    }

    /**
     * The glyph lights on the staff's head and is lit again each tick of the windup, so it holds bright until the cast leaves instead of already fading.
     */
    @Override
    public void onUseTick(Level level, LivingEntity entity, ItemStack stack, int remaining)
    {
        if (!level.isClientSide() || remaining <= 0)
            return;
        var element = element(stack);
        if (element == null)
            return;
        var head = head(entity);
        level.addParticle(new RuneGlyphParticleOptions(RuneCasting.character(element), RuneCasting.rgb(element), HEAD_SIZE, HEAD_LIFETIME,
                RuneGlyphParticleOptions.FACING_CAMERA), head.x, head.y, head.z, 0, 0, 0);
    }

    private static Vec3 head(LivingEntity entity)
    {
        var look = entity.getLookAngle();
        var side = new Vec3(-look.z, 0, look.x).normalize();
        boolean right = (entity.getUsedItemHand() == InteractionHand.MAIN_HAND) == (entity.getMainArm() == HumanoidArm.RIGHT);
        return entity.getEyePosition().add(look.scale(HEAD_FORWARD)).add(side.scale(right ? HEAD_SIDE : -HEAD_SIDE)).add(0, -HEAD_DROP, 0);
    }

    @Override
    public ItemStack finishUsingItem(ItemStack stack, Level level, LivingEntity entity)
    {
        if (!(entity instanceof Player player) || !(level instanceof ServerLevel serverLevel))
            return stack;
        var refusal = refusal(stack, player);
        var rune = rune(stack);
        if (refusal != null || rune == null)
        {
            if (refusal != null)
                player.sendOverlayMessage(Component.translatable(MODID + ".rune_staff." + refusal));
            return stack;
        }
        var litany = Litanies.answering(player, rune, RuneCarrier.STAFF);
        if (litany != null)
        {
            var held = litany.cast().refusalMessage(serverLevel, player);
            if (held != null)
            {
                player.sendOverlayMessage(held);
                return stack;
            }
            if (!RunePayment.pay(player, stack, rune, element(stack), litany.cast().cost(level)))
                return stack;
            rest(stack, level, litany.cast().cooldown());
            litany.cast().cast(serverLevel, player, player.getUsedItemHand());
            if (player instanceof ServerPlayer caster)
                Milestone.LITANY_CAST.reach(caster);
            return stack;
        }
        var cast = RuneEffects.resolve(rune, RuneCarrier.STAFF);
        if (!RunePayment.pay(player, stack, rune, cast.element(), RuneBalance.castCost(rune)))
            return stack;
        rest(stack, level, RuneBalance.cooldown(rune));
        RuneCasting.cast(serverLevel, player, stack, cast);
        return stack;
    }
}
