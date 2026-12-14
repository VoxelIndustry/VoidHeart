package net.voxelindustry.voidheart.common.energy.distil;

import com.mojang.brigadier.arguments.FloatArgumentType;
import com.mojang.brigadier.arguments.IntegerArgumentType;
import com.mojang.brigadier.arguments.StringArgumentType;
import com.mojang.brigadier.builder.LiteralArgumentBuilder;
import com.mojang.brigadier.context.CommandContext;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.commands.SharedSuggestionProvider;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.Locale;
import java.util.function.Consumer;

import static net.minecraft.commands.Commands.argument;
import static net.minecraft.commands.Commands.literal;
import static net.voxelindustry.voidheart.VoidHeart.MODID;

/**
 * /voidheart energy distil fill, pace &lt;pace&gt;, taint &lt;amount&gt; and catalyst &lt;kind|none&gt; [seconds], which set the Distilling Pits whose
 * Head stands near the caller for review: fill every band that takes the rung above, so the deep bands run at once; set the pace; set the taint of the
 * ley node the Contravoid band reads; or set the working catalyst, with only some seconds of drawing left to see the next one take over.
 */
final class DistilCommands
{
    /** How far from the caller a Head may stand, far enough to reach one from the floor of a full pit. */
    private static final int REACH = 16;

    private DistilCommands()
    {
    }

    static void register(LiteralArgumentBuilder<CommandSourceStack> energy)
    {
        energy.then(literal("distil")
                .then(literal("fill").executes(DistilCommands::fill))
                .then(literal("pace").then(argument("pace", StringArgumentType.word())
                        .suggests((context, builder) -> SharedSuggestionProvider.suggest(Arrays.stream(DistillPace.values()).map(DistilCommands::name), builder))
                        .executes(DistilCommands::pace)))
                .then(literal("taint").then(argument("amount", FloatArgumentType.floatArg(0, 100)).executes(DistilCommands::taint)))
                .then(literal("catalyst").then(argument("kind", StringArgumentType.word())
                        .suggests((context, builder) -> SharedSuggestionProvider.suggest(kinds(), builder))
                        .executes(context -> catalyst(context, -1))
                        .then(argument("seconds", IntegerArgumentType.integer(1)).executes(context ->
                                catalyst(context, IntegerArgumentType.getInteger(context, "seconds")))))));
    }

    private static String name(Enum<?> value)
    {
        return value.name().toLowerCase(Locale.ROOT);
    }

    private static List<String> kinds()
    {
        var kinds = new ArrayList<String>();
        kinds.add("none");
        for (var kind : DistillCatalyst.values())
            kinds.add(name(kind));
        return kinds;
    }

    private static List<PitHeadTile> near(CommandSourceStack source)
    {
        var level = source.getLevel();
        var center = BlockPos.containing(source.getPosition());
        var found = new ArrayList<PitHeadTile>();
        for (var pos : BlockPos.betweenClosed(center.offset(-REACH, -REACH, -REACH), center.offset(REACH, REACH, REACH)))
            if (level.getBlockEntity(pos) instanceof PitHeadTile head)
                found.add(head);
        return found;
    }

    /**
     * Runs the change on every Head near, or fails when there is none.
     */
    private static int each(CommandContext<CommandSourceStack> context, Consumer<PitHeadTile> change, Component done)
    {
        var heads = near(context.getSource());
        if (heads.isEmpty())
        {
            context.getSource().sendFailure(Component.translatable(MODID + ".pit.command.none"));
            return 0;
        }
        heads.forEach(change);
        context.getSource().sendSuccess(() -> done, false);
        return heads.size();
    }

    private static int fill(CommandContext<CommandSourceStack> context)
    {
        var heads = near(context.getSource());
        if (heads.isEmpty())
        {
            context.getSource().sendFailure(Component.translatable(MODID + ".pit.command.none"));
            return 0;
        }
        var bands = heads.stream().mapToInt(PitHeadTile::fill).sum();
        context.getSource().sendSuccess(() -> Component.translatable(MODID + ".pit.command.fill", bands, heads.size()), false);
        return bands;
    }

    private static int pace(CommandContext<CommandSourceStack> context)
    {
        var word = StringArgumentType.getString(context, "pace");
        var pace = Arrays.stream(DistillPace.values()).filter(candidate -> name(candidate).equals(word)).findFirst().orElse(null);
        if (pace == null)
        {
            context.getSource().sendFailure(Component.translatable(MODID + ".pit.command.no_pace", word));
            return 0;
        }
        return each(context, head -> head.setPace(pace),
                Component.translatable(MODID + ".pit.command.pace", Component.translatable(MODID + ".pit.pace." + name(pace))));
    }

    private static int taint(CommandContext<CommandSourceStack> context)
    {
        var amount = FloatArgumentType.getFloat(context, "amount");
        var heads = near(context.getSource());
        if (heads.isEmpty())
        {
            context.getSource().sendFailure(Component.translatable(MODID + ".pit.command.none"));
            return 0;
        }
        var level = context.getSource().getLevel();
        var set = (int) heads.stream().filter(head -> head.setNodeTaint(level, amount)).count();
        if (set == 0)
        {
            context.getSource().sendFailure(Component.translatable(MODID + ".pit.command.no_node"));
            return 0;
        }
        context.getSource().sendSuccess(() -> Component.translatable(MODID + ".pit.command.taint", set, String.format("%.1f", amount)), false);
        return set;
    }

    /**
     * @param seconds drawing seconds left, or -1 for the catalyst's full time
     */
    private static int catalyst(CommandContext<CommandSourceStack> context, int seconds)
    {
        var word = StringArgumentType.getString(context, "kind");
        if (word.equals("none"))
            return each(context, head -> head.setCatalyst(null), Component.translatable(MODID + ".pit.command.catalyst.none"));
        var kind = Arrays.stream(DistillCatalyst.values()).filter(candidate -> name(candidate).equals(word)).findFirst().orElse(null);
        if (kind == null)
        {
            context.getSource().sendFailure(Component.translatable(MODID + ".pit.command.no_catalyst", word));
            return 0;
        }
        var ticks = seconds < 0 ? kind.ticks() : seconds * 20;
        return each(context, head -> head.setCatalyst(kind, ticks),
                Component.translatable(MODID + ".pit.command.catalyst", Component.translatable(MODID + ".jade.pit.catalyst." + name(kind))));
    }
}
