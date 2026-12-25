package net.voxelindustry.voidheart.common.command;

import com.mojang.brigadier.arguments.IntegerArgumentType;
import com.mojang.brigadier.arguments.StringArgumentType;
import com.mojang.brigadier.builder.LiteralArgumentBuilder;
import com.mojang.brigadier.context.CommandContext;
import com.mojang.brigadier.exceptions.CommandSyntaxException;
import com.mojang.brigadier.exceptions.SimpleCommandExceptionType;
import net.fabricmc.fabric.api.networking.v1.ServerPlayNetworking;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.network.chat.Component;
import net.minecraft.world.level.block.Rotation;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.HitResult;
import net.voxelindustry.voidheart.common.content.rune.face.FacePower;
import net.voxelindustry.voidheart.common.content.rune.GlyphRole;
import net.voxelindustry.voidheart.common.content.rune.RuneBalance;
import net.voxelindustry.voidheart.common.content.rune.SlateSize;
import net.voxelindustry.voidheart.common.content.rune.complex.ComplexGraph;
import net.voxelindustry.voidheart.common.content.rune.complex.ComplexLayout;
import net.voxelindustry.voidheart.common.content.rune.complex.ComplexPayloads;
import net.voxelindustry.voidheart.common.content.rune.complex.ComplexSurfaces;
import net.voxelindustry.voidheart.common.content.rune.complex.LaidComplex;
import net.voxelindustry.voidheart.common.content.rune.complex.LaidComplexes;
import net.voxelindustry.voidheart.common.content.rune.complex.RuneFace;
import net.voxelindustry.voidheart.common.content.rune.complex.SampleRunes;
import net.voxelindustry.voidheart.common.world.overworld.ruin.RuneRuinPlan;
import net.voxelindustry.voidheart.common.world.overworld.ruin.RuneRuins;

import java.util.ArrayList;

import static net.minecraft.commands.Commands.argument;
import static net.minecraft.commands.Commands.literal;

/**
 * Lays complexes of made-up runes from the face the player looks at, for reviewing layouts and firing without a Graven Tablet: {@code /voidheart rune complex lay|ghost
 * <sizes> [chain|star]}, {@code rune complex fire [node]} to fire the nearest complex, {@code rune complex charge <amount>} to set what the nearest graved one holds, and {@code rune complex clear}. Sizes are a letter per node, L for Lesser and G for Greater, such as {@code LGLL}; a chain joins each
 * node to the next, a star joins node 0 to all the others. A complex that doesn't fit is shown as a ghost of what fit instead of being laid. {@code /voidheart rune
 * ruin plot|kiln} builds a ruin with a working complex.
 */
public class RuneComplexCommands
{
    private static final int CLEAR_RADIUS = 16;

    private static final SimpleCommandExceptionType NO_FACE   = new SimpleCommandExceptionType(Component.literal("Look at a block face within 8 blocks"));
    private static final SimpleCommandExceptionType NO_COMPLEX = new SimpleCommandExceptionType(Component.literal("No complex with that node within 16 blocks"));
    private static final SimpleCommandExceptionType BAD_SIZES = new SimpleCommandExceptionType(Component.literal("Sizes are letters L or G, one per node"));

    public static void register(LiteralArgumentBuilder<CommandSourceStack> builder)
    {
        builder.then(literal("rune").then(literal("complex")
                .then(shape("lay", false))
                .then(shape("ghost", true))
                .then(literal("clear").executes(RuneComplexCommands::clear))
                .then(literal("charge").then(argument("amount", IntegerArgumentType.integer(0, RuneBalance.FACE_CHARGE))
                        .executes(context -> charge(context, IntegerArgumentType.getInteger(context, "amount")))))
                .then(literal("ink").then(argument("amount", IntegerArgumentType.integer(0))
                        .executes(context -> ink(context, IntegerArgumentType.getInteger(context, "amount")))))
                .then(literal("fire").executes(context -> fire(context, 0))
                        .then(argument("node", IntegerArgumentType.integer(0)).executes(context -> fire(context, IntegerArgumentType.getInteger(context, "node"))))))
                .then(ruins()));
    }

    /** {@code /voidheart rune ruin plot|kiln} builds a rune ruin before the player, its floor set in the land they stand on. */
    private static LiteralArgumentBuilder<CommandSourceStack> ruins()
    {
        var ruin = literal("ruin");
        for (var kind : RuneRuinPlan.Kind.values())
            ruin.then(literal(kind.getSerializedName()).executes(context -> ruin(context, kind)));
        return ruin;
    }

    private static int ruin(CommandContext<CommandSourceStack> context, RuneRuinPlan.Kind kind) throws CommandSyntaxException
    {
        var player = context.getSource().getPlayerOrException();
        var ahead = player.getDirection();
        // Turned so its open side, the south of its plan, looks back at the player
        var turn = switch (ahead)
        {
            case SOUTH -> Rotation.CLOCKWISE_180;
            case EAST -> Rotation.CLOCKWISE_90;
            case WEST -> Rotation.COUNTERCLOCKWISE_90;
            default -> Rotation.NONE;
        };
        var middle = player.blockPosition().below().relative(ahead, 3 + kind.depth(Rotation.NONE) / 2);
        var corner = middle.offset(-kind.width(turn) / 2, 0, -kind.depth(turn) / 2);
        var laid = RuneRuins.build(player.level(), kind, turn, player.getRandom().nextLong(), corner);
        context.getSource().sendSuccess(() -> Component.literal("Built a " + kind.getSerializedName() + " ruin at " + corner.toShortString()
                + (laid == null ? ", its complex found no room" : ", running complex " + laid.id())), false);
        return laid == null ? 0 : 1;
    }

    private static LiteralArgumentBuilder<CommandSourceStack> shape(String name, boolean ghost)
    {
        return literal(name).then(argument("sizes", StringArgumentType.word())
                .executes(context -> lay(context, false, ghost))
                .then(literal("chain").executes(context -> lay(context, false, ghost)))
                .then(literal("star").executes(context -> lay(context, true, ghost))));
    }

    private static int lay(CommandContext<CommandSourceStack> context, boolean star, boolean ghost) throws CommandSyntaxException
    {
        var player = context.getSource().getPlayerOrException();
        var sizes = new ArrayList<SlateSize>();
        for (char letter : StringArgumentType.getString(context, "sizes").toUpperCase().toCharArray())
            sizes.add(switch (letter)
            {
                case 'L' -> SlateSize.LESSER;
                case 'G' -> SlateSize.GREATER;
                default -> throw BAD_SIZES.create();
            });
        if (sizes.isEmpty())
            throw BAD_SIZES.create();
        var edges = new ArrayList<ComplexGraph.Edge>();
        for (int node = 1; node < sizes.size(); node++)
            edges.add(new ComplexGraph.Edge(star ? 0 : node - 1, node));
        var graph = new ComplexGraph(sizes, edges);

        if (!(player.pick(8, 1, false) instanceof BlockHitResult hit) || hit.getType() != HitResult.Type.BLOCK)
            throw NO_FACE.create();
        var level = player.level();
        var start = new RuneFace(hit.getBlockPos(), hit.getDirection());
        long began = System.nanoTime();
        var surface = ComplexSurfaces.around(level, hit.getBlockPos(), ComplexLayout.Reach.DEFAULT.steps());
        var layout = ComplexLayout.solve(graph, surface, start);
        long micros = (System.nanoTime() - began) / 1000;
        var runes = SampleRunes.forNodes(sizes);

        String verdict;
        if (layout.complete() && !ghost)
        {
            var laid = LaidComplexes.get(level).lay(level, id -> LaidComplex.of(id, runes, graph, layout));
            verdict = "laid as complex " + laid.id();
        }
        else
        {
            ServerPlayNetworking.send(player, new ComplexPayloads.Ghost(LaidComplex.of(-1, runes, graph, layout), !layout.complete()));
            verdict = layout.complete() ? "shown as a ghost" : switch (layout.refusal())
            {
                case START -> "refused: the chosen face can't hold node 0";
                case ROOM -> "refused: no room for node " + layout.stuck();
                case CUT -> "refused: edge " + layout.stuck() + " is walled off";
            };
        }
        var message = sizes.size() + " nodes over " + surface.faces().size() + " faces, " + verdict + " in " + micros + " µs";
        context.getSource().sendSuccess(() -> Component.literal(message), false);
        return layout.complete() ? 1 : 0;
    }

    private static int fire(CommandContext<CommandSourceStack> context, int node) throws CommandSyntaxException
    {
        var player = context.getSource().getPlayerOrException();
        var level = player.level();
        var complex = LaidComplexes.get(level).nearest(player.blockPosition(), CLEAR_RADIUS);
        if (complex == null || node >= complex.nodes().size())
            throw NO_COMPLEX.create();
        LaidComplexes.fire(level, complex, node);
        context.getSource().sendSuccess(() -> Component.literal("Complex " + complex.id() + " fires from node " + node), false);
        return 1;
    }

    private static int charge(CommandContext<CommandSourceStack> context, int amount) throws CommandSyntaxException
    {
        var player = context.getSource().getPlayerOrException();
        var level = player.level();
        var laid = LaidComplexes.get(level);
        // Only graved ones hold a charge, so one laid for review nearer by is passed over
        var complex = laid.nearest(player.blockPosition(), CLEAR_RADIUS, candidate -> laid.power(candidate.id()) != null);
        var power = complex == null ? null : laid.power(complex.id());
        if (power == null)
            throw NO_COMPLEX.create();
        for (var node : complex.nodes())
            node.rune().single(GlyphRole.ELEMENT).ifPresent(element -> power.set(element, amount));
        laid.powerChanged(level, complex.id());
        context.getSource().sendSuccess(() -> Component.literal("Complex " + complex.id() + " holds " + amount), false);
        return 1;
    }

    private static int ink(CommandContext<CommandSourceStack> context, int amount) throws CommandSyntaxException
    {
        var player = context.getSource().getPlayerOrException();
        var level = player.level();
        var laid = LaidComplexes.get(level);
        var complex = laid.nearest(player.blockPosition(), CLEAR_RADIUS, candidate -> laid.power(candidate.id()) != null);
        var power = complex == null ? null : laid.power(complex.id());
        if (power == null)
            throw NO_COMPLEX.create();
        power.setInk(Math.min(amount, FacePower.inkCapacity(complex.nodes().size())));
        laid.powerChanged(level, complex.id());
        context.getSource().sendSuccess(() -> Component.literal("Complex " + complex.id() + " holds " + power.ink() + " ink"), false);
        return 1;
    }

    private static int clear(CommandContext<CommandSourceStack> context) throws CommandSyntaxException
    {
        var player = context.getSource().getPlayerOrException();
        var level = player.level();
        int lifted = LaidComplexes.get(level).lift(level, player.blockPosition(), CLEAR_RADIUS);
        context.getSource().sendSuccess(() -> Component.literal("Lifted " + lifted + " complexes"), false);
        return lifted;
    }

    private RuneComplexCommands()
    {
    }
}
