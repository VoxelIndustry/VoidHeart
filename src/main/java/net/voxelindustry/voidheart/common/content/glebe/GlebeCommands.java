package net.voxelindustry.voidheart.common.content.glebe;

import com.mojang.brigadier.arguments.IntegerArgumentType;
import com.mojang.brigadier.builder.LiteralArgumentBuilder;
import com.mojang.brigadier.context.CommandContext;
import com.mojang.brigadier.exceptions.CommandSyntaxException;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.item.ItemStack;
import net.voxelindustry.voidheart.common.content.glebe.herbal.Herbals;
import net.voxelindustry.voidheart.common.content.research.Knowledge;
import org.jspecify.annotations.Nullable;

import java.util.Locale;
import java.util.SplittableRandom;

import static net.minecraft.commands.Commands.argument;
import static net.minecraft.commands.Commands.literal;

/**
 * {@code /voidheart glebe info|grow <steps>|scion [wild]|weed [charged]|hedge|sport [pressure]|armed <habit> <temper> [great]|pot <habit> <temper> [great]|fruit [taste]|sap [temper]|harmony <id>|bower <id> [second]|bower dew <drops>|herbal fill|forget}: reviews the glebes near the
 * caller without waiting on their clock, and hands out filled pots.
 */
public final class GlebeCommands
{
    private static final int INFO_REACH = 16;
    /** Strains written in a Herbal filled for review. */
    private static final int HERBAL_STRAINS = 40;
    /** Steps an Armed strain raised for review grows: a patch with a few heads, or a clump filled out and ripe. */
    private static final int ARMED_STEPS = 120;
    private static final int ARMED_GREAT_STEPS = 160;
    /** Steps a strain raised to show a harmony grows: past ripening, but a small patch. */
    private static final int HARMONY_STEPS = 60;
    /** How far before the caller a bower's Trellis is set, so that it grows clear of them. */
    private static final int BOWER_AHEAD = 6;
    /** How far from the caller it looks for a place to raise one. */
    private static final int ARMED_REACH = 4;

    private GlebeCommands()
    {
    }

    public static void register(LiteralArgumentBuilder<CommandSourceStack> builder)
    {
        builder.then(literal("glebe")
                .then(strains("armed", GlebeCommands::armed))
                .then(strains("pot", GlebeCommands::pot))
                .then(fruits())
                .then(saps())
                .then(literal("info").executes(GlebeCommands::info))
                .then(literal("grow")
                        .then(argument("steps", IntegerArgumentType.integer(1, 2000)).executes(context ->
                                grow(context, IntegerArgumentType.getInteger(context, "steps")))))
                .then(literal("scion").executes(context -> scion(context, WildStock.PLAIN))
                        .then(literal("wild").executes(context -> scion(context,
                                WildStock.cut(new SplittableRandom(context.getSource().getLevel().getRandom().nextLong())))))
                        .then(literal("barren").executes(context -> scion(context, WildStock.PLAIN.bent(Allele.BARREN))))
                        .then(literal("teeming").executes(context -> scion(context, WildStock.PLAIN.bent(Allele.TEEMING)))
                                .then(literal("hidden").executes(context -> scion(context, WildStock.PLAIN.hiding(Allele.TEEMING))))))
                .then(literal("weed").executes(GlebeCommands::weed).then(literal("charged").executes(GlebeCommands::chargedWeed)))
                .then(literal("hedge").executes(GlebeCommands::hedge))
                .then(sports())
                .then(harmonies())
                .then(bowers())
                .then(literal("herbal")
                        .then(literal("fill").executes(GlebeCommands::fillHerbal))
                        .then(literal("forget").executes(GlebeCommands::forgetHerbal))));
    }

    @FunctionalInterface
    private interface OfStrain
    {
        int run(CommandContext<CommandSourceStack> context, Allele habit, Allele temper, boolean great) throws CommandSyntaxException;
    }

    /** A command that takes an Armed strain by its habit and temper, and whether it is a great plant. */
    private static LiteralArgumentBuilder<CommandSourceStack> strains(String name, OfStrain command)
    {
        var node = literal(name);
        for (var habit : Allele.of(Locus.HABIT))
        {
            var named = literal(habit.name().toLowerCase(Locale.ROOT));
            for (var temper : Allele.of(Locus.TEMPER))
                named.then(literal(temper.name().toLowerCase(Locale.ROOT)).executes(context -> command.run(context, habit, temper, false))
                        .then(literal("great").executes(context -> command.run(context, habit, temper, true))));
            node.then(named);
        }
        return node;
    }

    private static Genome armedStrain(Allele habit, Allele temper, boolean great)
    {
        return Genome.pure(habit, great ? Allele.SESSILE : Allele.RUNNER, Allele.LIGHT, Allele.ARMED, temper, Allele.YIELDS, Allele.FIXED);
    }

    private static int fillHerbal(CommandContext<CommandSourceStack> context) throws CommandSyntaxException
    {
        var player = context.getSource().getPlayerOrException();
        Herbals.fill(player, HERBAL_STRAINS, new SplittableRandom(player.level().getRandom().nextLong()));
        context.getSource().sendSuccess(() -> Component.literal("Wrote " + HERBAL_STRAINS + " strains in the Herbal"), false);
        return HERBAL_STRAINS;
    }

    private static int forgetHerbal(CommandContext<CommandSourceStack> context) throws CommandSyntaxException
    {
        Herbals.forget(context.getSource().getPlayerOrException());
        context.getSource().sendSuccess(() -> Component.literal("Started the Herbal over"), false);
        return 1;
    }

    private static int info(CommandContext<CommandSourceStack> context)
    {
        var source = context.getSource();
        var level = source.getLevel();
        var glebe = GlebeState.get(level).glebe();
        var here = BlockPos.containing(source.getPosition());
        int shown = 0;
        for (var planting : glebe.plantings())
        {
            if (!near(planting, here))
                continue;
            var lineage = glebe.lineage(planting.lineage());
            shown++;
            source.sendSuccess(() -> Component.literal("Planting " + planting.id() + " of lineage " + planting.lineage() + ": " + planting.size() + " cells, "
                    + planting.cost() + " active, lineage " + lineage.count() + "/" + lineage.reach() + ", "
                    + glebe.heads(planting.id()).length + " heads, weight " + planting.genome().weight() + ", "
                    + planting.genome() + (planting.shaped().isEmpty() ? "" : ", shaped by " + planting.shaped())), false);
        }
        var cell = nearest(glebe, here);
        if (cell != null)
        {
            var asked = GlebeState.get(level).pressures(level, cell);
            source.sendSuccess(() -> Component.literal("The place at " + cell.toShortString() + " asks for " + (asked.isEmpty() ? "nothing" : asked)), false);
            var lender = GlebeState.get(level).lenderAt(level, cell);
            var bound = GlebeState.get(level).boundAt(level, cell);
            source.sendSuccess(() -> Component.literal("Its cell is " + (Boolean.TRUE.equals(GlebeState.get(level).fedAt(level, cell)) ? "fed" : "unfed")
                    + (lender == null ? "" : ", lent by a " + lender.name().toLowerCase(Locale.ROOT)) + (bound ? ", bound by a creeper" : "")), false);
        }
        int count = shown;
        source.sendSuccess(() -> Component.literal(count + " plantings within " + INFO_REACH + " blocks, " + glebe.plantings().size() + " in the level"), false);
        return count;
    }

    private static boolean near(Glebe.Planting planting, BlockPos here)
    {
        for (long cell : planting.cells())
        {
            if (BlockPos.of(cell).closerThan(here, INFO_REACH))
                return true;
        }
        return false;
    }

    /** Raises a hedge cross at once between the first two strains of one planter near the caller that border each other ripe. */
    private static int hedge(CommandContext<CommandSourceStack> context)
    {
        var source = context.getSource();
        var state = GlebeState.get(source.getLevel());
        var here = BlockPos.containing(source.getPosition());
        for (var planting : state.glebe().plantings())
        {
            var at = near(planting, here) ? state.hedgeNow(source.getLevel(), planting.id()) : null;
            if (at == null)
                continue;
            source.sendSuccess(() -> Component.literal("A hedge cross came up at " + at.toShortString() + " carrying " + state.crossAt(at)), true);
            return 1;
        }
        source.sendFailure(Component.literal("No two strains of one side border each other ripe here without a hedge cross standing"));
        return 0;
    }

    /** The cell nearest a spot, or null with none in reach. */
    private static @Nullable BlockPos nearest(Glebe glebe, BlockPos here)
    {
        for (var at : BlockPos.withinBoxByManhattanDistance(here, INFO_REACH, INFO_REACH, INFO_REACH))
        {
            if (glebe.cell(at.asLong()) != null)
                return at.immutable();
        }
        return null;
    }

    /** Throws a sport at once at the cell nearest the caller, as its place asks or as a pressure named would. */
    private static LiteralArgumentBuilder<CommandSourceStack> sports()
    {
        var node = literal("sport").executes(context -> sport(context, null));
        for (var pressure : Pressure.values())
            node.then(literal(pressure.id()).executes(context -> sport(context, pressure)));
        return node;
    }

    private static int sport(CommandContext<CommandSourceStack> context, @Nullable Pressure pressure)
    {
        var source = context.getSource();
        var state = GlebeState.get(source.getLevel());
        var at = nearest(state.glebe(), BlockPos.containing(source.getPosition()));
        var thrown = at == null ? null : state.sportNow(source.getLevel(), at, pressure);
        if (thrown == null)
        {
            source.sendFailure(Component.literal(at == null ? "No glebe grows near"
                    : "Nothing sprang at " + at.toShortString() + ": the strain shows that gene already, or it couldn't stand there"));
            return 0;
        }
        source.sendSuccess(() -> Component.literal("A sport sprang at " + at.toShortString() + ": " + thrown.genome()
                + (thrown.shaped().isEmpty() ? "" : ", shaped by " + thrown.shaped())), true);
        return 1;
    }

    private static int grow(CommandContext<CommandSourceStack> context, int steps)
    {
        var level = context.getSource().getLevel();
        int changed = GlebeState.get(level).grow(level, steps);
        context.getSource().sendSuccess(() -> Component.literal("Grew every planting " + steps + " steps, " + changed + " blocks changed"), true);
        return changed;
    }

    private static int scion(CommandContext<CommandSourceStack> context, Genome genome) throws CommandSyntaxException
    {
        var player = context.getSource().getPlayerOrException();
        give(player, ScionItem.of(genome));
        context.getSource().sendSuccess(() -> Component.literal("Gave a scion of " + genome), false);
        return 1;
    }

    private static int armed(CommandContext<CommandSourceStack> context, Allele habit, Allele temper, boolean great) throws CommandSyntaxException
    {
        int id = raise(context, armedStrain(habit, temper, great), great ? ARMED_GREAT_STEPS : ARMED_STEPS);
        if (id < 0)
            return 0;
        var glebe = GlebeState.get(context.getSource().getLevel()).glebe();
        int heads = glebe.heads(id).length;
        context.getSource().sendSuccess(() -> Component.literal("Raised " + heads + " heads of " + glebe.planting(id).genome()), true);
        return heads;
    }

    /** Raises a strain showing a harmony, by each gene it may go by. */
    private static LiteralArgumentBuilder<CommandSourceStack> harmonies()
    {
        var node = literal("harmony");
        for (var chord : Harmony.chordsOfAll())
            node.then(literal(chord.id()).executes(context -> harmony(context, chord)));
        return node;
    }

    private static int harmony(CommandContext<CommandSourceStack> context, Harmony.Chord chord) throws CommandSyntaxException
    {
        int id = raise(context, chord.strain(), HARMONY_STEPS);
        if (id < 0)
            return 0;
        var glebe = GlebeState.get(context.getSource().getLevel()).glebe();
        int ripe = glebe.ripe(id).length;
        context.getSource().sendSuccess(() -> Component.literal("Raised " + glebe.planting(id).size() + " cells of " + glebe.planting(id).genome() + ", " + ripe
                + " of them ripe"), true);
        return ripe;
    }

    /** Raises a bower before the caller, one its creepers have do something else besides if two are named, or fills the nearest one's Trellis with dew. */
    private static LiteralArgumentBuilder<CommandSourceStack> bowers()
    {
        var node = literal("bower").then(literal("dew").then(argument("drops", IntegerArgumentType.integer(0, GlebeBalance.DEW_HOLDS)).executes(context ->
                dew(context, IntegerArgumentType.getInteger(context, "drops")))));
        for (var first : Bower.values())
        {
            var named = literal(first.id()).executes(context -> bower(context, first, null));
            for (var second : Bower.values())
                if (second != first && second.yield == first.yield)
                    named.then(literal(second.id()).executes(context -> bower(context, first, second)));
            node.then(named);
        }
        return node;
    }

    private static int bower(CommandContext<CommandSourceStack> context, Bower first, @Nullable Bower second) throws CommandSyntaxException
    {
        var source = context.getSource();
        var player = source.getPlayerOrException();
        var level = source.getLevel();
        if (!GlebeState.growsIn(level) || !Knowledge.of(level.getServer(), player.getUUID()).getCompleted().contains(GlebeStudies.THE_BOWER))
        {
            source.sendFailure(Component.literal("No bower stands here: glebes don't grow in this dimension, or its raiser hasn't studied " + GlebeStudies.THE_BOWER));
            return 0;
        }
        var trellis = player.blockPosition().relative(player.getDirection(), BOWER_AHEAD);
        boolean stands = BowerGarden.raise(level, player.getUUID(), trellis, first, second, Allele.DARK);
        if (!stands)
        {
            source.sendFailure(Component.literal("Nothing came of it round " + trellis.toShortString() + ": it wants open, lit soil all round. It lacks "
                    + GlebeState.get(level).bowers().told(trellis).lacks()));
            return 0;
        }
        source.sendSuccess(() -> Component.literal("Raised " + first.id() + (second == null ? "" : " with " + second.id()) + " round the Trellis at "
                + trellis.toShortString()), true);
        return 1;
    }

    private static int dew(CommandContext<CommandSourceStack> context, int drops)
    {
        var source = context.getSource();
        var level = source.getLevel();
        var here = BlockPos.containing(source.getPosition());
        var state = GlebeState.get(level);
        for (var at : BlockPos.withinBoxByManhattanDistance(here, INFO_REACH, INFO_REACH, INFO_REACH))
        {
            if (!state.bowers().dew(level, state, at, drops))
                continue;
            var trellis = at.immutable();
            source.sendSuccess(() -> Component.literal(drops + " drops of dew hang on the Trellis at " + trellis.toShortString()), true);
            return 1;
        }
        source.sendFailure(Component.literal("No bower near gathers dew"));
        return 0;
    }

    /**
     * Plants a strain at the nearest place to the caller its habit holds, in their name, and grows it alone. Returns its planting, or -1 with nothing near
     * to hold it.
     */
    private static int raise(CommandContext<CommandSourceStack> context, Genome genome, int steps) throws CommandSyntaxException
    {
        var player = context.getSource().getPlayerOrException();
        var level = context.getSource().getLevel();
        var state = GlebeState.get(level);
        BlockPos pos = null;
        for (var at : BlockPos.withinBoxByManhattanDistance(player.blockPosition(), ARMED_REACH, ARMED_REACH, ARMED_REACH))
        {
            if (GlebeState.growsIn(level) && state.glebe().cell(at.asLong()) == null && state.mayHold(level, at, genome, player.getUUID()))
            {
                pos = at.immutable();
                break;
            }
        }
        if (pos == null)
        {
            context.getSource().sendFailure(Component.literal("Nothing near holds it: it wants lit soil no glebe grows on, or a wall of it for a creeper"));
            return -1;
        }
        int id = state.plant(level, genome, pos, player.getUUID()).id();
        state.grow(level, steps, planting -> planting == id);
        return id;
    }

    private static int pot(CommandContext<CommandSourceStack> context, Allele habit, Allele temper, boolean great) throws CommandSyntaxException
    {
        var player = context.getSource().getPlayerOrException();
        var cutting = new PottedCutting(armedStrain(habit, temper, great), GlebeBalance.POT_STRIKES, great);
        give(player, GlebePotItem.of(cutting));
        context.getSource().sendSuccess(() -> Component.literal("Gave a full pot of " + cutting.genome()), false);
        return 1;
    }

    /** Hands out a stack of plain fruit, or of one with a taste. */
    private static LiteralArgumentBuilder<CommandSourceStack> fruits()
    {
        var node = literal("fruit").executes(context -> fruit(context, null));
        for (var taste : FruitTaste.values())
            node.then(literal(taste.getSerializedName()).executes(context -> fruit(context, taste)));
        return node;
    }

    private static int fruit(CommandContext<CommandSourceStack> context, @Nullable FruitTaste taste) throws CommandSyntaxException
    {
        var stack = GlebeFruitItem.tasting(taste);
        stack.setCount(stack.getMaxStackSize());
        give(context.getSource().getPlayerOrException(), stack);
        return 1;
    }

    /** Hands out a stack of plain sap, or of one with a temper. */
    private static LiteralArgumentBuilder<CommandSourceStack> saps()
    {
        var node = literal("sap").executes(context -> sap(context, null));
        for (var temper : SapTemper.values())
            node.then(literal(temper.getSerializedName()).executes(context -> sap(context, temper)));
        return node;
    }

    private static int sap(CommandContext<CommandSourceStack> context, @Nullable SapTemper temper) throws CommandSyntaxException
    {
        var stack = GlebeSapItem.keeping(temper);
        stack.setCount(stack.getMaxStackSize());
        give(context.getSource().getPlayerOrException(), stack);
        return 1;
    }

    private static void give(ServerPlayer player, ItemStack stack)
    {
        if (!player.getInventory().add(stack))
            net.minecraft.world.level.block.Block.popResource(player.level(), player.blockPosition(), stack);
    }

    private static int weed(CommandContext<CommandSourceStack> context)
    {
        var source = context.getSource();
        boolean sprouted = WeedSprouting.sprout(source.getLevel(), BlockPos.containing(source.getPosition()));
        source.sendSuccess(() -> Component.literal(sprouted ? "A weed sprouted nearby" : "No weed sprouted: three stand already or the spot didn't take one"), false);
        return sprouted ? 1 : 0;
    }

    private static int chargedWeed(CommandContext<CommandSourceStack> context)
    {
        var source = context.getSource();
        boolean sprouted = WeedSprouting.sproutCharged(source.getLevel(), BlockPos.containing(source.getPosition()));
        source.sendSuccess(() -> Component.literal(sprouted ? "A charged weed sprouted nearby"
                : "No charged weed sprouted: no pylon near gives void energy, one stands already or its field has no open soil"), false);
        return sprouted ? 1 : 0;
    }
}
