package net.voxelindustry.voidheart.common.content.glebe;

import com.mojang.serialization.Codec;
import net.fabricmc.fabric.api.attachment.v1.AttachmentRegistry;
import net.fabricmc.fabric.api.attachment.v1.AttachmentType;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.item.component.TooltipDisplay;
import net.minecraft.world.level.Level;
import net.voxelindustry.voidheart.common.curse.Corruption;

import java.util.function.Consumer;

import static net.voxelindustry.voidheart.VoidHeart.MODID;

/**
 * Glebe Fruit. Fruit of a Nourishing strain carries its {@link FruitTaste}, and steadies whoever eats it for {@link GlebeBalance#FRUIT_STEADY_TICKS}: their
 * corruption climbs more slowly, asked by {@link Corruption} only while it climbs, and eating again renews it. Fruit grown on seep also draws a little
 * corruption off at once. The fruit never spoils. The steadying is kept on the player across a relog, and ends with their death.
 */
public class GlebeFruitItem extends Item
{
    private static final AttachmentType<Long> STEADY_UNTIL = AttachmentRegistry.create(
            Identifier.fromNamespaceAndPath(MODID, "fruit_steady_until"),
            builder -> builder.persistent(Codec.LONG));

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
        var stack = new ItemStack(GlebeContent.GLEBE_FRUIT);
        var taste = FruitTaste.of(genome);
        if (taste != null)
            stack.set(GlebeContent.FRUIT_TASTE, taste);
        return stack;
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
