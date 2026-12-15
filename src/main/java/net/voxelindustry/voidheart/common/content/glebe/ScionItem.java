package net.voxelindustry.voidheart.common.content.glebe;

import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.item.component.TooltipDisplay;
import net.minecraft.world.item.context.UseOnContext;
import net.voxelindustry.voidheart.common.content.research.Knowledge;
import org.jspecify.annotations.Nullable;

import java.util.Locale;
import java.util.function.Consumer;

import static net.voxelindustry.voidheart.VoidHeart.MODID;

/**
 * A living genome, taken from a weed or a glebe with a sickle. Set on ground, it founds a glebe of its strain where its habit grows: a carpet or stalk
 * on the ground, a canopy over it, a root in it, a creeper on the wall or ceiling clicked. Every habit but the carpet's, and spores and rhizomes, take
 * only for a planter who has studied Climbing Things, and Sap and Essence yields for one who has studied Lammas.
 */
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
        var genome = genome(context.getItemInHand());
        var habit = genome.expressed(Locus.HABIT);
        var pos = spot(context, habit);
        if (pos == null)
            return InteractionResult.PASS;
        if (!(level instanceof ServerLevel server))
            return InteractionResult.SUCCESS;

        var player = context.getPlayer();
        if (player != null && needsClimbing(genome) && !Knowledge.of(server.getServer(), player.getUUID()).getCompleted().contains(GlebeContent.CLIMBING_THINGS))
        {
            player.sendOverlayMessage(Component.translatable(MODID + ".scion.unlearned"));
            return InteractionResult.FAIL;
        }
        if (player != null && needsLammas(genome) && !Knowledge.of(server.getServer(), player.getUUID()).getCompleted().contains(GlebeContent.LAMMAS))
        {
            player.sendOverlayMessage(Component.translatable(MODID + ".scion.unharvested"));
            return InteractionResult.FAIL;
        }
        var state = GlebeState.get(server);
        var owner = player == null ? null : player.getUUID();
        if (!GlebeState.growsIn(server) || state.glebe().cell(pos.asLong()) != null || !LevelGlebeGround.holds(server, state, pos.asLong(), habit, owner))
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

    /** Where a scion of the habit goes for this click, or null when the click doesn't suit it. */
    static @Nullable BlockPos spot(UseOnContext context, Allele habit)
    {
        var level = context.getLevel();
        var clicked = context.getClickedPos();
        var face = context.getClickedFace();
        var clickedState = level.getBlockState(clicked);
        if (habit == Allele.CREEPER)
            return face == Direction.UP ? null : clicked.relative(face);
        if (habit == Allele.ROOT)
            return face == Direction.UP ? clicked : null;
        boolean inPlace = clickedState.canBeReplaced() && !GlebeContent.isCell(clickedState);
        if (!inPlace && face != Direction.UP)
            return null;
        var ground = inPlace ? clicked : clicked.above();
        return habit == Allele.CANOPY ? ground.above(2) : ground;
    }

    /** Whether a strain waits on Lammas before it takes. */
    public static boolean needsLammas(Genome genome)
    {
        var yield = genome.expressed(Locus.YIELD);
        return yield == Allele.SAP || yield == Allele.ESSENCE;
    }

    /** Whether a strain waits on Climbing Things before it takes. */
    public static boolean needsClimbing(Genome genome)
    {
        var spread = genome.expressed(Locus.SPREAD);
        return genome.expressed(Locus.HABIT) != Allele.CARPET || spread == Allele.SPORE || spread == Allele.RHIZOME;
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
