package net.voxelindustry.voidheart.common.content.rune;

import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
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
import net.minecraft.world.item.context.UseOnContext;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.Vec3;
import net.voxelindustry.voidheart.common.content.essence.RavenousStorageTile;
import net.voxelindustry.voidheart.common.content.research.Knowledge;
import net.voxelindustry.voidheart.common.setup.VoidHeartDataComponents;
import org.jspecify.annotations.Nullable;

import java.util.function.Consumer;

import static net.voxelindustry.voidheart.VoidHeart.MODID;

/**
 * A staff with a memoriam core that holds one slate, set into it at the Graving Table. Used, its rune's glyph lights on its head for a moment, then the rune is
 * cast, paid from the staff's charge of the rune's element, which it drinks from a Ravenous Storage as the Klein Star drinks Contravoid. A rune heavier than its
 * holder can bear does not answer them.
 */
public class RuneStaffItem extends Item
{
    private static final int BAR_COLOR = 0xC9B2F2;

    // Where the staff's head shows in first person, near the lower right of the view
    private static final float HEAD_SIZE     = 0.05F;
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
        var rune = stack.get(VoidHeartDataComponents.RUNE);
        return rune != null && rune.slate().fitsWithin(RuneCarrier.STAFF.largest()) ? rune : null;
    }

    public static @Nullable Glyph element(ItemStack stack)
    {
        var rune = rune(stack);
        return rune == null ? null : rune.single(GlyphRole.ELEMENT).orElse(null);
    }

    public static int charge(ItemStack stack)
    {
        var element = element(stack);
        var charge = stack.get(VoidHeartDataComponents.RUNE_CHARGE);
        return element == null || charge == null ? 0 : charge.amountFor(element);
    }

    public static void setCharge(ItemStack stack, Glyph element, int amount)
    {
        stack.set(VoidHeartDataComponents.RUNE_CHARGE, new RuneCharge(element, Math.clamp(amount, 0, RuneBalance.STAFF_CHARGE)));
    }

    @Override
    public void appendHoverText(ItemStack stack, TooltipContext context, TooltipDisplay display, Consumer<Component> tooltip, TooltipFlag flag)
    {
        var rune = rune(stack);
        if (rune == null)
        {
            tooltip.accept(Component.translatable(MODID + ".rune_staff.empty").withStyle(ChatFormatting.DARK_GRAY));
            return;
        }
        RuneText.tooltip(rune, RuneCarrier.STAFF, tooltip);
        float fill = charge(stack) / (float) RuneBalance.STAFF_CHARGE;
        String held = fill <= 0 ? "spent" : fill < 0.25F ? "low" : fill < 0.75F ? "holds" : "brims";
        tooltip.accept(Component.translatable(MODID + ".rune_staff.charge." + held).withStyle(ChatFormatting.DARK_AQUA));
    }

    @Override
    public boolean isBarVisible(ItemStack stack)
    {
        return rune(stack) != null;
    }

    @Override
    public int getBarWidth(ItemStack stack)
    {
        return Math.round(13F * charge(stack) / RuneBalance.STAFF_CHARGE);
    }

    @Override
    public int getBarColor(ItemStack stack)
    {
        return BAR_COLOR;
    }

    /**
     * Used on a Ravenous Storage, it drinks the essence of its rune's element.
     */
    @Override
    public InteractionResult useOn(UseOnContext context)
    {
        var level = context.getLevel();
        var stack = context.getItemInHand();
        var element = element(stack);
        var essence = element == null ? null : GravingTableTile.essenceOf(element);
        if (essence == null || !(level.getBlockEntity(context.getClickedPos()) instanceof RavenousStorageTile storage))
            return InteractionResult.PASS;
        int wanted = Math.min(RuneBalance.STAFF_CHARGE - charge(stack), storage.amountOf(essence));
        if (wanted <= 0)
            return InteractionResult.PASS;
        if (!level.isClientSide())
        {
            setCharge(stack, element, charge(stack) + storage.extract(essence, wanted));
            level.playSound(null, context.getClickedPos(), SoundEvents.BOTTLE_FILL, SoundSource.PLAYERS, 1, 0.8F);
        }
        return InteractionResult.SUCCESS;
    }

    @Override
    public InteractionResult use(Level level, Player player, InteractionHand hand)
    {
        var stack = player.getItemInHand(hand);
        if (player.getCooldowns().isOnCooldown(stack))
            return InteractionResult.PASS;
        var refusal = refusal(stack, player);
        if (refusal != null)
        {
            // Strain is only known on the server, so that refusal is told from there
            if (level.isClientSide() || "foreign".equals(refusal))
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
        if (RuneEffects.resolve(rune, RuneCarrier.STAFF) == null)
            return "silent";
        if (!player.hasInfiniteMaterials() && charge(stack) < RuneBalance.castCost(rune))
            return "spent";
        if (!player.level().isClientSide()
                && rune.weight() > Knowledge.of(player.level().getServer(), player.getUUID()).bearableStrain(Knowledge.rules()))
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
     * On its first tick the glyph lights on the staff's head, held there through the windup.
     */
    @Override
    public void onUseTick(Level level, LivingEntity entity, ItemStack stack, int remaining)
    {
        if (!level.isClientSide() || remaining != getUseDuration(stack, entity))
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
        var cast = RuneEffects.resolve(rune, RuneCarrier.STAFF);
        if (!player.hasInfiniteMaterials())
            setCharge(stack, cast.element(), charge(stack) - RuneBalance.castCost(rune));
        player.getCooldowns().addCooldown(stack, RuneBalance.cooldown(rune));
        RuneCasting.cast(serverLevel, player, rune, cast);
        return stack;
    }
}
