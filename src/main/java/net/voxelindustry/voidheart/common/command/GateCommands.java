package net.voxelindustry.voidheart.common.command;

import com.mojang.brigadier.arguments.IntegerArgumentType;
import com.mojang.brigadier.arguments.StringArgumentType;
import com.mojang.brigadier.builder.LiteralArgumentBuilder;
import com.mojang.brigadier.context.CommandContext;
import com.mojang.brigadier.exceptions.CommandSyntaxException;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.network.chat.Component;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.players.NameAndId;
import net.minecraft.world.level.block.Blocks;
import net.voxelindustry.voidheart.common.content.conquest.factory.HeldArms;
import net.voxelindustry.voidheart.common.content.conquest.haul.HaulBalance;
import net.voxelindustry.voidheart.common.content.conquest.lens.AdriftWorlds;
import net.voxelindustry.voidheart.common.content.conquest.lens.Waged;
import net.voxelindustry.voidheart.common.content.conquest.lens.Wars;
import net.voxelindustry.voidheart.common.content.conquest.muster.MusterBalance;
import net.voxelindustry.voidheart.common.content.conquest.muster.PerchTile;
import net.voxelindustry.voidheart.common.content.conquest.portal.ConquestCoreItem;
import net.voxelindustry.voidheart.common.content.conquest.portal.ConquestCoreTile;
import net.voxelindustry.voidheart.common.content.conquest.portal.Crosser;
import net.voxelindustry.voidheart.common.content.conquest.portal.GateBalance;
import net.voxelindustry.voidheart.common.content.conquest.portal.Gates;
import net.voxelindustry.voidheart.common.content.conquest.war.Doctrine;
import net.voxelindustry.voidheart.common.content.conquest.world.Land;
import net.voxelindustry.voidheart.common.content.conquest.world.People;
import net.voxelindustry.voidheart.common.content.conquest.world.WorldSize;
import net.voxelindustry.voidheart.common.content.conquest.world.WorldSpec;
import net.voxelindustry.voidheart.common.content.covenant.CovenantPayloads;
import net.voxelindustry.voidheart.common.content.covenant.Covenants;
import net.voxelindustry.voidheart.common.content.essence.EssenceRegistry;
import net.voxelindustry.voidheart.common.setup.VoidHeartBlocks;

import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.Locale;
import java.util.UUID;
import java.util.function.BiFunction;
import java.util.function.Function;

import static net.minecraft.commands.Commands.argument;
import static net.minecraft.commands.Commands.literal;

/** Ways to review a conquest portal: raise a ring, give it a world, feed, steep, win or lose it, and send bodies through. */
final class GateCommands
{
    private static final String STAND_IN = "Mate";
    private static final int    AWAY     = 6, WIDE = 4, TALL = 5, WIDEST = 16;
    private static final long   SEED     = 42;

    private GateCommands()
    {
    }

    static LiteralArgumentBuilder<CommandSourceStack> portal()
    {
        var shape = argument("shape", StringArgumentType.word()).executes(context -> cross(context, ""))
                .then(argument("name", StringArgumentType.greedyString()).executes(context -> cross(context, StringArgumentType.getString(context, "name"))));
        var percent = argument("percent", IntegerArgumentType.integer(0, 100));
        var give = literal("give").executes(context -> give(context, null));
        for (var land : Land.values())
        {
            var ofLand = literal(name(land));
            for (var people : People.values())
                ofLand.then(literal(name(people)).executes(context -> give(context, WorldSpec.of(SEED, WorldSize.SMALL, land, people))));
            give.then(ofLand);
        }
        return literal("portal")
                .then(literal("build").executes(context -> build(context, WIDE, TALL))
                        .then(argument("wide", IntegerArgumentType.integer(GateBalance.LEAST_WIDE, WIDEST))
                                .then(argument("tall", IntegerArgumentType.integer(GateBalance.LEAST_TALL, WIDEST)).executes(context ->
                                        build(context, IntegerArgumentType.getInteger(context, "wide"), IntegerArgumentType.getInteger(context, "tall"))))))
                .then(give)
                .then(literal("mate").executes(GateCommands::mate))
                .then(literal("fill").executes(context -> waged(context, waged ->
                        "%d and %d poured in".formatted(waged.store().take(true, Integer.MAX_VALUE), waged.store().take(false, Integer.MAX_VALUE)))))
                .then(literal("landing").then(percent.executes(context -> waged(context, waged ->
                {
                    waged.war().steepLanding(IntegerArgumentType.getInteger(context, "percent") / 100D);
                    return "The landing is steeped so far";
                }))))
                .then(literal("steep").then(argument("percent", IntegerArgumentType.integer(0, 100)).executes(context -> worked(context, (core, owner) ->
                {
                    Wars.overrun(context.getSource().getServer(), core.waged(), IntegerArgumentType.getInteger(context, "percent") / 100D);
                    return "The world is steeped so far";
                }))))
                .then(literal("lose").executes(context -> worked(context, (core, owner) ->
                {
                    Wars.lose(context.getSource().getServer(), core.waged());
                    return "The landing falls";
                })))
                .then(literal("haul").executes(context -> worked(context, (core, owner) -> haul(context, core, owner)))
                        .then(literal("fill").executes(context -> worked(context, (core, owner) -> core.receive(EssenceRegistry.CONTRAVOID, Integer.MAX_VALUE) + " poured in")))
                        .then(argument("second", IntegerArgumentType.integer(0, HaulBalance.SECONDS + HaulBalance.AFTER_SECONDS)).executes(context -> worked(context, (core, owner) ->
                        {
                            haul(context, core, owner);
                            return skip(context, core.waged(), owner, IntegerArgumentType.getInteger(context, "second"));
                        }))))
                .then(literal("where").executes(context -> waged(context, waged -> "%s, %d and %d held, room for %d, %s".formatted(waged.gates(), waged.store().held(true),
                        waged.store().held(false), waged.room(), name(waged.war().outcome())))))
                .then(literal("cross").then(argument("count", IntegerArgumentType.integer(1, MusterBalance.MOST))
                        .then(argument("size", StringArgumentType.word()).then(argument("form", StringArgumentType.string())
                                .then(argument("parts", StringArgumentType.string()).then(shape))))));
    }

    /** Wins the world if it still fights, fills the core and has it hauled. */
    private static String haul(CommandContext<CommandSourceStack> context, ConquestCoreTile core, UUID owner)
    {
        if (core.fought())
            Wars.overrun(context.getSource().getServer(), core.waged(), 1);
        if (core.waged().fought())
            Wars.run(context.getSource().getServer(), core.waged(), 1);
        core.receive(EssenceRegistry.CONTRAVOID, Integer.MAX_VALUE);
        return core.haul() ? "Its world is called in" : "Nothing more to call";
    }

    private static String skip(CommandContext<CommandSourceStack> context, Waged waged, UUID owner, int second)
    {
        if (!waged.haul().begun())
            return "Its land still owes what the hold has no room for";
        Wars.run(context.getSource().getServer(), waged, Math.max(0, second - waged.haul().pulled()));
        return "Its chains have pulled " + waged.haul().pulled() + " seconds";
    }

    private static int build(CommandContext<CommandSourceStack> context, int wide, int tall) throws CommandSyntaxException
    {
        var player = context.getSource().getPlayerOrException();
        var looked = player.getDirection();
        var core = build(context.getSource().getLevel(), player.blockPosition().relative(looked, AWAY), looked.getClockWise(), wide, tall, player.getUUID());
        return tell(context, "A ring with its core at " + core.toShortString());
    }

    /**
     * Raises a ring of bricks with a core in the pillar at its near end.
     *
     * @param middle the block at the middle of its opening's foot
     * @return where its core is
     */
    private static BlockPos build(ServerLevel level, BlockPos middle, Direction along, int wide, int tall, UUID setter)
    {
        var low = middle.relative(along, -wide / 2);
        for (int across = -1; across <= wide; across++)
            for (int up = -1; up <= tall; up++)
            {
                boolean ring = across < 0 || across == wide || up < 0 || up == tall;
                level.setBlockAndUpdate(low.relative(along, across).above(up), (ring ? VoidHeartBlocks.VOIDSTONE_BRICKS : Blocks.AIR).defaultBlockState());
            }
        var core = low.relative(along, -1).above(tall / 2);
        ConquestCoreItem.set(level, core, setter);
        return core;
    }

    private static int give(CommandContext<CommandSourceStack> context, WorldSpec spec) throws CommandSyntaxException
    {
        var player = context.getSource().getPlayerOrException();
        var server = context.getSource().getServer();
        int number = AdriftWorlds.change(server, player.getUUID(), (adrift, now) ->
        {
            if (spec != null)
                adrift.put(0, spec);
            return adrift.worlds().getFirst().orElseThrow().number();
        });
        var told = Gates.give(player, player.getUUID(), number, true);
        context.getSource().sendSuccess(() -> told, false);
        return 1;
    }

    /** Raises a mate's portal before whoever asks, open onto a war of that mate's, who is made up for whoever has none. */
    private static int mate(CommandContext<CommandSourceStack> context) throws CommandSyntaxException
    {
        var player = context.getSource().getPlayerOrException();
        var server = context.getSource().getServer();
        var mate = Covenants.matesOf(server, player.getUUID()).stream().sorted().findFirst().orElseGet(() -> standIn(server, player.getUUID()));
        var looked = player.getDirection();
        var core = build(player.level(), player.blockPosition().relative(looked, AWAY), looked.getClockWise(), WIDE, TALL, mate);
        var world = AdriftWorlds.change(server, mate, (adrift, now) ->
        {
            adrift.put(0, WorldSpec.of(SEED, WorldSize.SMALL, Land.FROZEN, People.FEUDAL));
            return adrift.worlds().getFirst().orElseThrow();
        });
        if (Gates.at(player.level(), core) instanceof ConquestCoreTile tile)
            tile.open(player.level(), mate, world);
        return tell(context, CovenantPayloads.nameOf(server, mate) + "'s portal, its core at " + core.toShortString());
    }

    private static UUID standIn(MinecraftServer server, UUID player)
    {
        var mate = UUID.nameUUIDFromBytes(STAND_IN.getBytes(StandardCharsets.UTF_8));
        server.services().nameToIdCache().add(new NameAndId(mate, STAND_IN));
        Covenants.get(server).change(book -> book.invite(player, mate));
        Covenants.get(server).change(book -> book.accept(mate, player));
        return mate;
    }

    private static int cross(CommandContext<CommandSourceStack> context, String name) throws CommandSyntaxException
    {
        int count = IntegerArgumentType.getInteger(context, "count");
        var squad = new ArrayList<Crosser>();
        while (squad.size() < count)
            squad.add(new Crosser(LineCommands.design(context), HeldArms.NONE));
        var level = context.getSource().getLevel();
        return worked(context, (core, owner) ->
        {
            var shape = core.shape();
            double from = shape.out(context.getSource().getPosition()) < 0 ? -1 : 1;
            var out = shape.outward(from);
            for (int body = 0; body < count; body++)
                core.pass(level, squad.get(body), shape.at(shape.wide() * (body + 0.5) / count, 0, from * -0.1), (float) Math.toDegrees(Math.atan2(out.x, -out.z)));
            core.arrive(squad, Doctrine.PLAIN, PerchTile.cleanName(name), null);
            return count + " go through";
        });
    }

    private static int waged(CommandContext<CommandSourceStack> context, Function<Waged, String> work) throws CommandSyntaxException
    {
        return worked(context, (core, owner) -> work.apply(core.waged()));
    }

    private static int worked(CommandContext<CommandSourceStack> context, BiFunction<ConquestCoreTile, UUID, String> work) throws CommandSyntaxException
    {
        var core = Gates.nearest(context.getSource().getLevel(), context.getSource().getPlayerOrException().blockPosition());
        if (core == null || core.waged() == null)
        {
            context.getSource().sendFailure(Component.literal("No portal is open here"));
            return 0;
        }
        return tell(context, work.apply(core, core.wager()));
    }

    private static String name(Enum<?> value)
    {
        return value.name().toLowerCase(Locale.ROOT);
    }

    private static int tell(CommandContext<CommandSourceStack> context, String line)
    {
        context.getSource().sendSuccess(() -> Component.literal(line), false);
        return 1;
    }
}
