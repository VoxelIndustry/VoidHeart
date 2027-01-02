package net.voxelindustry.voidheart.common.command;

import com.mojang.brigadier.arguments.IntegerArgumentType;
import com.mojang.brigadier.arguments.LongArgumentType;
import com.mojang.brigadier.builder.ArgumentBuilder;
import com.mojang.brigadier.builder.LiteralArgumentBuilder;
import com.mojang.brigadier.context.CommandContext;
import com.mojang.brigadier.exceptions.CommandSyntaxException;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.network.chat.Component;
import net.voxelindustry.voidheart.common.content.conquest.lens.Adrift;
import net.voxelindustry.voidheart.common.content.conquest.lens.AdriftWorlds;
import net.voxelindustry.voidheart.common.content.conquest.lens.Fronts;
import net.voxelindustry.voidheart.common.content.conquest.lens.ReviewArmy;
import net.voxelindustry.voidheart.common.content.conquest.lens.Wars;
import net.voxelindustry.voidheart.common.content.conquest.war.Aid;
import net.voxelindustry.voidheart.common.content.conquest.war.WarSight;
import net.voxelindustry.voidheart.common.content.conquest.world.Land;
import net.voxelindustry.voidheart.common.content.conquest.world.People;
import net.voxelindustry.voidheart.common.content.conquest.world.WorldSize;
import net.voxelindustry.voidheart.common.content.conquest.world.WorldSpec;
import net.voxelindustry.voidheart.common.content.essence.EssenceRegistry;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.Comparator;
import java.util.List;
import java.util.Locale;
import java.util.function.BiConsumer;
import java.util.stream.Collectors;
import java.util.stream.IntStream;

import static net.minecraft.commands.Commands.argument;
import static net.minecraft.commands.Commands.literal;

/** Ways to review conquest: choose the worlds adrift, start a war over a made-up one, and hurry both. */
final class ConquestCommands
{
    private static final int MOST_PACE    = 120;
    private static final int MOST_SKIPPED = 600;

    private ConquestCommands()
    {
    }

    static void register(LiteralArgumentBuilder<CommandSourceStack> builder)
    {
        builder.then(literal("conquest").then(LineCommands.line()).then(MusterCommands.muster()).then(GateCommands.portal()).then(DaylightCommands.daylight()).then(BodyCommands.body())
                .then(LastCommands.last()));
        var start = literal("start").executes(context -> start(context, WorldSpec.of(context.getSource().getLevel().getRandom().nextLong(), WorldSize.MIDDLING), true));
        var beside = literal("beside").executes(ConquestCommands::beside);
        for (var size : WorldSize.values())
        {
            var seed = argument("seed", LongArgumentType.longArg()).executes(context ->
                    start(context, WorldSpec.of(LongArgumentType.getLong(context, "seed"), size), true));
            for (var land : Land.values())
            {
                var ofLand = literal(name(land));
                for (var people : People.values())
                    ofLand.then(withArmies(literal(name(people)), size, land, people));
                seed.then(ofLand);
            }
            start.then(literal(name(size)).then(seed));
        }
        var put = argument("place", IntegerArgumentType.integer(1, Adrift.WORLDS));
        for (var size : WorldSize.values())
        {
            var seed = argument("seed", LongArgumentType.longArg());
            for (var land : Land.values())
            {
                var ofLand = literal(name(land));
                for (var people : People.values())
                    ofLand.then(literal(name(people)).executes(context -> adrift(context, (adrift, now) ->
                            adrift.put(IntegerArgumentType.getInteger(context, "place") - 1, WorldSpec.of(LongArgumentType.getLong(context, "seed"), size, land, people)))));
                seed.then(ofLand);
            }
            put.then(literal(name(size)).then(seed));
        }
        var pour = literal("pour");
        for (var essence : List.of(EssenceRegistry.FIERY, EssenceRegistry.STILLNESS, EssenceRegistry.SUFFERING, EssenceRegistry.OFFERING))
            pour.then(literal(essence.identifier().getPath()).then(argument("amount", IntegerArgumentType.integer(1, Adrift.CALL))
                    .executes(context -> adrift(context, (adrift, now) -> adrift.pour(essence, IntegerArgumentType.getInteger(context, "amount"), now)))));
        builder.then(literal("conquest").then(literal("adrift").executes(context -> adrift(context, (adrift, now) ->
                {
                }))
                .then(literal("put").then(put))
                .then(pour)
                .then(literal("letgo").then(argument("place", IntegerArgumentType.integer(1, Adrift.WORLDS)).executes(context -> adrift(context, (adrift, now) ->
                        adrift.worlds().get(IntegerArgumentType.getInteger(context, "place") - 1).ifPresent(world -> adrift.letGo(world.number(), now))))))
                .then(literal("hurry").executes(context -> adrift(context, (adrift, now) -> adrift.hurry())))
                .then(literal("conquests").then(argument("count", IntegerArgumentType.integer(0)).executes(context -> adrift(context, (adrift, now) ->
                        adrift.setConquests(IntegerArgumentType.getInteger(context, "count"))))))
                .then(literal("forget").executes(ConquestCommands::forget))));
        var cast = literal("cast");
        for (var aid : Aid.values())
            cast.then(literal(name(aid)).executes(context -> cast(context, aid, WarSight.NOWHERE))
                    .then(argument("territory", IntegerArgumentType.integer(0)).executes(context -> cast(context, aid,
                            IntegerArgumentType.getInteger(context, "territory")))));
        builder.then(literal("conquest").then(literal("rite")
                .then(literal("fill").executes(context -> kept(context, true)))
                .then(literal("where").executes(context -> kept(context, false)))
                .then(cast)));
        builder.then(literal("conquest").then(literal("war")
                .then(start)
                .then(beside)
                .then(literal("skip").then(argument("minutes", IntegerArgumentType.integer(1, MOST_SKIPPED)).executes(ConquestCommands::skip)))
                .then(literal("pace").then(argument("seconds", IntegerArgumentType.integer(0, MOST_PACE)).executes(ConquestCommands::pace)))
                .then(literal("where").executes(ConquestCommands::where))
                .then(literal("champion").executes(context -> champion(context, false, false))
                        .then(literal("near").executes(context -> champion(context, false, true)))
                        .then(literal("fell").executes(context -> champion(context, true, false))))
                .then(literal("storm").executes(context -> storm(context, 2))
                        .then(literal("light").executes(context -> storm(context, 0.5))))
                .then(literal("stop").executes(ConquestCommands::stop))));
    }

    private static ArgumentBuilder<CommandSourceStack, ?> withArmies(LiteralArgumentBuilder<CommandSourceStack> people, WorldSize size, Land land, People kind)
    {
        return people
                .executes(context -> start(context, WorldSpec.of(LongArgumentType.getLong(context, "seed"), size, land, kind), true))
                .then(literal("strong").executes(context -> start(context, WorldSpec.of(LongArgumentType.getLong(context, "seed"), size, land, kind), true)))
                .then(literal("mixed").executes(context -> start(context, WorldSpec.of(LongArgumentType.getLong(context, "seed"), size, land, kind), false)));
    }

    private static String name(Enum<?> value)
    {
        return value.name().toLowerCase(Locale.ROOT);
    }

    private static int start(CommandContext<CommandSourceStack> context, WorldSpec spec, boolean strong) throws CommandSyntaxException
    {
        var player = context.getSource().getPlayerOrException();
        Wars.start(player.getUUID(), spec, strong ? ReviewArmy.strong() : ReviewArmy.mixed());
        return tell(context, "War over a %s %s world of the %s, seed %d".formatted(name(spec.size()), name(spec.land()), name(spec.people()), spec.seed()));
    }

    private static int beside(CommandContext<CommandSourceStack> context) throws CommandSyntaxException
    {
        var waged = Wars.startBeside(context.getSource().getPlayerOrException().getUUID(), WorldSpec.of(context.getSource().getLevel().getRandom().nextLong(), WorldSize.MIDDLING),
                ReviewArmy.mixed());
        return tell(context, "Another war, number " + waged.id());
    }

    private static int skip(CommandContext<CommandSourceStack> context) throws CommandSyntaxException
    {
        var waged = Fronts.nearest(context.getSource().getPlayerOrException());
        if (waged == null)
            return none(context);
        Wars.run(context.getSource().getServer(), waged, IntegerArgumentType.getInteger(context, "minutes") * 60);
        return where(context);
    }

    private static int pace(CommandContext<CommandSourceStack> context) throws CommandSyntaxException
    {
        var waged = Fronts.nearest(context.getSource().getPlayerOrException());
        if (waged == null)
            return none(context);
        waged.setPace(IntegerArgumentType.getInteger(context, "seconds"));
        return tell(context, waged.pace() + " s of the war pass in each");
    }

    private static int where(CommandContext<CommandSourceStack> context) throws CommandSyntaxException
    {
        var waged = Fronts.nearest(context.getSource().getPlayerOrException());
        if (waged == null)
            return none(context);
        var war = waged.war();
        return tell(context, "%d min in, %s, %.0f%% held, the world %s".formatted(war.second() / 60, name(war.outcome()), war.heldShare() * 100, name(war.alarm())));
    }

    private static int champion(CommandContext<CommandSourceStack> context, boolean falls, boolean near) throws CommandSyntaxException
    {
        var waged = Fronts.nearest(context.getSource().getPlayerOrException());
        if (waged == null)
            return none(context);
        if (Wars.champion(context.getSource().getServer(), waged, falls, near))
            return tell(context, falls ? "Its champion is felled" : "Its champion is out");
        context.getSource().sendFailure(Component.literal(falls ? "No champion is out" : "Its champion is out already, or has nowhere to come from"));
        return 0;
    }

    private static int storm(CommandContext<CommandSourceStack> context, double weight) throws CommandSyntaxException
    {
        var waged = Fronts.nearest(context.getSource().getPlayerOrException());
        if (waged == null)
            return none(context);
        if (Wars.storm(context.getSource().getServer(), waged, weight))
            return tell(context, "They are on their way to its landing");
        context.getSource().sendFailure(Component.literal("Its war is over"));
        return 0;
    }

    private static int kept(CommandContext<CommandSourceStack> context, boolean fill) throws CommandSyntaxException
    {
        var server = context.getSource().getServer();
        var player = context.getSource().getPlayerOrException().getUUID();
        if (fill)
            AdriftWorlds.change(server, player, (adrift, now) ->
            {
                adrift.aid().fill();
                return true;
            });
        var store = AdriftWorlds.of(server, player).aid();
        var waged = Fronts.nearest(context.getSource().getPlayerOrException());
        var poured = new ArrayList<String>();
        if (waged != null)
        {
            var fields = WarSight.of(waged.war()).fields();
            for (int territory = 0; territory < fields.size(); territory++)
            {
                int at = territory;
                fields.get(at).rite().ifPresent(rite -> poured.add("%s on %d, %d s left".formatted(name(rite.aid()), at, rite.left())));
            }
        }
        return tell(context, "Kept: %s. %s".formatted(Arrays.stream(Aid.values()).map(aid -> name(aid) + " " + store.amount(aid)).collect(Collectors.joining(", ")),
                poured.isEmpty() ? "Nothing poured" : String.join("; ", poured)));
    }

    /** Pours one for nothing, on the land most fought over that takes it unless one is named. */
    private static int cast(CommandContext<CommandSourceStack> context, Aid aid, int named) throws CommandSyntaxException
    {
        var waged = Fronts.nearest(context.getSource().getPlayerOrException());
        if (waged == null)
            return none(context);
        var war = waged.war();
        var fields = WarSight.of(war).fields();
        int on = named != WarSight.NOWHERE ? named : IntStream.range(0, fields.size()).filter(territory -> war.taking(territory) == Aid.Taking.TAKES).boxed()
                .max(Comparator.comparing((Integer territory) -> fields.get(territory).fought()).thenComparing(territory -> !fields.get(territory).held()))
                .orElse(WarSight.NOWHERE);
        if (on == WarSight.NOWHERE || on >= fields.size() || !war.cast(aid, on))
        {
            context.getSource().sendFailure(Component.literal("No land takes it there"));
            return 0;
        }
        return tell(context, "%s poured on %d".formatted(name(aid), on));
    }

    private static int stop(CommandContext<CommandSourceStack> context) throws CommandSyntaxException
    {
        return Wars.stop(context.getSource().getPlayerOrException().getUUID()) ? tell(context, "The war is called off") : none(context);
    }

    private static int adrift(CommandContext<CommandSourceStack> context, BiConsumer<Adrift, Long> change) throws CommandSyntaxException
    {
        var server = context.getSource().getServer();
        var player = context.getSource().getPlayerOrException().getUUID();
        AdriftWorlds.change(server, player, (adrift, now) ->
        {
            change.accept(adrift, now);
            return true;
        });
        var adrift = AdriftWorlds.of(server, player);
        var worlds = adrift.worlds().stream().map(world -> world.map(Adrift.Drifting::world)
                .map(spec -> "%s %s %s, seed %d".formatted(name(spec.size()), name(spec.land()), name(spec.people()), spec.seed())).orElse("none yet")).toList();
        return tell(context, "Adrift: %s. %s poured, %d conquests".formatted(String.join("; ", worlds),
                adrift.calling().map(essence -> "%.0f%% of a call by %s".formatted(adrift.called() * 100, essence.identifier().getPath())).orElse("Nothing"),
                adrift.conquests()));
    }

    private static int forget(CommandContext<CommandSourceStack> context) throws CommandSyntaxException
    {
        AdriftWorlds.forget(context.getSource().getServer(), context.getSource().getPlayerOrException().getUUID());
        return tell(context, "Five other worlds drift near");
    }

    private static int none(CommandContext<CommandSourceStack> context)
    {
        context.getSource().sendFailure(Component.literal("You have no war going on"));
        return 0;
    }

    private static int tell(CommandContext<CommandSourceStack> context, String line)
    {
        context.getSource().sendSuccess(() -> Component.literal(line), false);
        return 1;
    }
}
