package net.voxelindustry.voidheart.common.content.glebe;

import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.component.DataComponents;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.item.component.TooltipDisplay;
import net.minecraft.world.item.context.UseOnContext;
import net.minecraft.resources.Identifier;
import net.voxelindustry.voidheart.common.content.glebe.herbal.Herbals;
import net.voxelindustry.voidheart.common.content.research.Knowledge;
import net.voxelindustry.voidheart.common.content.research.Research;
import org.jspecify.annotations.Nullable;

import java.util.List;
import java.util.function.Consumer;
import java.util.function.Function;

import static net.voxelindustry.voidheart.VoidHeart.MODID;

/**
 * A living genome, taken from a weed or a glebe with a sickle. Set on ground, it founds a glebe of its strain where its habit grows: a carpet or stalk
 * on the ground, a canopy over it, a root in it, a creeper on the wall or ceiling clicked. Every habit but the carpet's, and spores and rhizomes, take
 * only for a planter who has studied what they wait on (see {@link GlebeStudies}).
 */
public class ScionItem extends Item
{
    /** What the client's player calls a strain, or null for one without a name, set by the client. A server without one names no strain. */
    public static Function<Genome, @Nullable String> strainNames = strain -> null;

    /** What the client's player knows a strain's genes to do together, a line each, set by the client. A server tells nothing of it. */
    public static Function<Genome, List<Component>> harmonyLines = strain -> List.of();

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

    /** A scion of a strain with a name bears it. */
    @Override
    public Component getName(ItemStack stack)
    {
        var name = strainNames.apply(genome(stack));
        return name == null ? super.getName(stack) : Component.translatable(MODID + ".scion.named", name);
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
        var unstudied = player == null ? null : GlebeStudies.unstudied(genome, Knowledge.of(server.getServer(), player.getUUID()).getCompleted());
        if (unstudied != null)
        {
            player.sendOverlayMessage(Component.translatable(MODID + ".scion.unstudied", Component.translatable(Research.nameKey(unstudied))));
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
        if (player instanceof ServerPlayer gardener)
        {
            var named = context.getItemInHand().get(DataComponents.CUSTOM_NAME);
            Herbals.planted(gardener, genome, named == null ? null : named.getString());
        }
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

    @Override
    public void appendHoverText(ItemStack stack, TooltipContext context, TooltipDisplay display, Consumer<Component> tooltip, TooltipFlag flag)
    {
        var genome = genome(stack);
        for (var locus : Locus.values())
            tooltip.accept(Component.translatable(traitKey(genome.expressed(locus))).withStyle(ChatFormatting.GRAY));
        harmonyLines.apply(genome).forEach(tooltip);
        // Laid at the organ, which frames take it as a graft: flesh only a strain that suits meat
        boolean meat = net.voxelindustry.voidheart.common.content.abomination.GraftRules.fits(
                net.voxelindustry.voidheart.common.content.abomination.BuiltInForm.FLESH, genome);
        tooltip.accept(Component.translatable(MODID + ".scion.graft." + (meat ? "flesh" : "earth")).withStyle(ChatFormatting.DARK_GREEN));
    }

    public static String traitKey(Allele allele)
    {
        return allele.traitKey();
    }
}
