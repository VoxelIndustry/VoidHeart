package net.voxelindustry.voidheart.common.content.glebe;

import com.mojang.serialization.Codec;
import net.fabricmc.fabric.api.attachment.v1.AttachmentRegistry;
import net.fabricmc.fabric.api.attachment.v1.AttachmentType;
import net.minecraft.core.component.DataComponents;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.stats.Stats;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.entity.projectile.Projectile;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.item.component.TooltipDisplay;
import net.minecraft.world.item.component.UseCooldown;
import net.minecraft.world.level.Level;
import net.voxelindustry.voidheart.common.curse.Corruption;
import org.jspecify.annotations.Nullable;

import java.util.Optional;
import java.util.function.Consumer;

import static net.voxelindustry.voidheart.VoidHeart.MODID;

/**
 * Glebe Fruit. Fruit of a Nourishing strain carries its {@link FruitTaste}, and steadies whoever eats it for {@link GlebeBalance#FRUIT_STEADY_TICKS}: their
 * corruption climbs more slowly, asked by {@link Corruption} only while it climbs, and eating again renews it. Fruit grown on seep also draws a little
 * corruption off at once. The fruit never spoils. The steadying is kept on the player across a relog, and ends with their death.
 * <p>
 * A harsh strain's fruit is thrown and never eaten ({@link ThrownGlebeFruit}): it loses what makes it food, stacks as other thrown things do and rests its
 * thrower a while.
 */
public class GlebeFruitItem extends Item
{
    private static final AttachmentType<Long> STEADY_UNTIL = AttachmentRegistry.create(
            Identifier.fromNamespaceAndPath(MODID, "fruit_steady_until"),
            builder -> builder.persistent(Codec.LONG));
    /** What rests together: every fruit that bursts, and bait. */
    private static final Identifier BURST_REST = Identifier.fromNamespaceAndPath(MODID, "glebe_burst");
    private static final Identifier BAIT_REST  = Identifier.fromNamespaceAndPath(MODID, "glebe_bait");

    public GlebeFruitItem(Properties properties)
    {
        super(properties);
    }

    static void register()
    {
        Corruption.addModifier(player -> steadied(player) ? 1 - GlebeBalance.FRUIT_STEADY_SLOW : 1);
    }

    /** A Glebe Fruit picked from this genome. */
    public static ItemStack of(Genome genome)
    {
        return tasting(FruitTaste.of(genome));
    }

    /** A Glebe Fruit of a taste, or a plain one for none. Every one of a taste is made here, so that they stack. */
    public static ItemStack tasting(@Nullable FruitTaste taste)
    {
        var stack = new ItemStack(GlebeContent.GLEBE_FRUIT);
        if (taste == null)
            return stack;
        stack.set(GlebeContent.FRUIT_TASTE, taste);
        if (taste.thrown())
        {
            stack.remove(DataComponents.FOOD);
            stack.remove(DataComponents.CONSUMABLE);
            stack.set(DataComponents.MAX_STACK_SIZE, GlebeBalance.FRUIT_STACK);
            stack.set(DataComponents.USE_COOLDOWN, new UseCooldown(taste.restTicks() / 20F, Optional.of(taste == FruitTaste.GAPING ? BAIT_REST : BURST_REST)));
        }
        return stack;
    }

    @Override
    public Component getName(ItemStack stack)
    {
        var taste = stack.get(GlebeContent.FRUIT_TASTE);
        return taste != null && taste.thrown() ? Component.translatable(getDescriptionId() + "." + taste.getSerializedName()) : super.getName(stack);
    }

    @Override
    public InteractionResult use(Level level, Player player, InteractionHand hand)
    {
        var stack = player.getItemInHand(hand);
        var taste = stack.get(GlebeContent.FRUIT_TASTE);
        if (taste == null || !taste.thrown())
            return super.use(level, player, hand);
        level.playSound(null, player.getX(), player.getY(), player.getZ(), SoundEvents.SNOWBALL_THROW, SoundSource.PLAYERS, 0.5F, 0.5F);
        if (level instanceof ServerLevel server)
            Projectile.spawnProjectileFromRotation(ThrownGlebeFruit::new, server, stack, player, 0, 1.1F, 1);
        player.awardStat(Stats.ITEM_USED.get(this));
        stack.consume(1, player);
        return InteractionResult.SUCCESS;
    }

    @Override
    public ItemStack finishUsingItem(ItemStack stack, Level level, LivingEntity entity)
    {
        var taste = stack.get(GlebeContent.FRUIT_TASTE);
        if (taste != null && entity instanceof ServerPlayer player)
            eat(player, taste);
        return super.finishUsingItem(stack, level, entity);
    }

    public static void eat(ServerPlayer player, FruitTaste taste)
    {
        player.setAttached(STEADY_UNTIL, player.level().getGameTime() + GlebeBalance.FRUIT_STEADY_TICKS);
        Corruption.fade(player, Math.min(taste.drawsOff(), Corruption.get(player)));
    }

    public static boolean steadied(ServerPlayer player)
    {
        var until = player.getAttached(STEADY_UNTIL);
        if (until == null)
            return false;
        if (until > player.level().getGameTime())
            return true;
        player.removeAttached(STEADY_UNTIL);
        return false;
    }

    @Override
    public void appendHoverText(ItemStack stack, TooltipContext context, TooltipDisplay display, Consumer<Component> tooltip, TooltipFlag flag)
    {
        var taste = stack.get(GlebeContent.FRUIT_TASTE);
        if (taste != null)
            tooltip.accept(Component.translatable(MODID + ".glebe_fruit." + taste.getSerializedName() + ".lore"));
    }
}
