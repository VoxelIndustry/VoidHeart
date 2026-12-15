package net.voxelindustry.voidheart.common.content.glebe;

import net.minecraft.ChatFormatting;
import net.minecraft.core.Direction;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.item.component.TooltipDisplay;
import net.minecraft.world.item.context.UseOnContext;

import java.util.Locale;
import java.util.function.Consumer;

import static net.voxelindustry.voidheart.VoidHeart.MODID;

/** A living genome, taken from a weed or a glebe with a sickle. Set on ground, it founds a glebe of its strain. */
public class ScionItem extends Item
{
    public ScionItem(Properties properties)
    {
        super(properties);
    }

    public static Genome genome(ItemStack stack)
    {
        var genome = stack.get(GlebeContent.GENOME);
        return genome == null ? WildStock.PLAIN : genome;
    }

    public static ItemStack of(Genome genome)
    {
        var stack = new ItemStack(GlebeContent.SCION);
        stack.set(GlebeContent.GENOME, genome);
        return stack;
    }

    @Override
    public InteractionResult useOn(UseOnContext context)
    {
        var level = context.getLevel();
        var clicked = context.getClickedPos();
        var pos = level.getBlockState(clicked).canBeReplaced() && !GlebeContent.isCell(level.getBlockState(clicked)) ? clicked : clicked.relative(context.getClickedFace());
        if (context.getClickedFace() != Direction.UP && pos != clicked)
            return InteractionResult.PASS;
        if (!(level instanceof ServerLevel server))
            return InteractionResult.SUCCESS;

        var player = context.getPlayer();
        var genome = genome(context.getItemInHand());
        var state = GlebeState.get(server);
        var owner = player == null ? null : player.getUUID();
        if (!GlebeState.growsIn(server) || state.glebe().cell(pos.asLong()) != null
                || !LevelGlebeGround.holds(server, state, pos.asLong(), genome.expressed(Locus.HABIT), owner))
        {
            if (player != null)
                player.sendOverlayMessage(Component.translatable(MODID + ".scion.refused"));
            return InteractionResult.FAIL;
        }
        state.plant(server, genome, pos, owner);
        if (player == null || !player.getAbilities().instabuild)
            context.getItemInHand().shrink(1);
        return InteractionResult.SUCCESS;
    }

    @Override
    public void appendHoverText(ItemStack stack, TooltipContext context, TooltipDisplay display, Consumer<Component> tooltip, TooltipFlag flag)
    {
        var genome = genome(stack);
        for (var locus : Locus.values())
            tooltip.accept(Component.translatable(traitKey(genome.expressed(locus))).withStyle(ChatFormatting.GRAY));
    }

    public static String traitKey(Allele allele)
    {
        return MODID + ".glebe.trait." + allele.name().toLowerCase(Locale.ROOT);
    }
}
