package net.voxelindustry.voidheart.common.command;

import com.google.gson.JsonPrimitive;
import com.mojang.brigadier.arguments.IntegerArgumentType;
import com.mojang.brigadier.arguments.StringArgumentType;
import com.mojang.brigadier.builder.LiteralArgumentBuilder;
import com.mojang.brigadier.context.CommandContext;
import com.mojang.brigadier.exceptions.CommandSyntaxException;
import com.mojang.brigadier.exceptions.SimpleCommandExceptionType;
import com.mojang.serialization.Codec;
import com.mojang.serialization.JsonOps;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.voxelindustry.voidheart.common.content.abomination.AbominationDesign;
import net.voxelindustry.voidheart.common.content.abomination.AbominationPart;
import net.voxelindustry.voidheart.common.content.abomination.BloodTier;
import net.voxelindustry.voidheart.common.content.abomination.BodyShape;
import net.voxelindustry.voidheart.common.content.abomination.Calling;
import net.voxelindustry.voidheart.common.content.abomination.FrameForm;
import net.voxelindustry.voidheart.common.content.abomination.FrameSize;
import net.voxelindustry.voidheart.common.content.abomination.MakingIngredients;
import net.voxelindustry.voidheart.common.content.conquest.factory.ArmouryTile;
import net.voxelindustry.voidheart.common.content.conquest.factory.FactoryContent;
import net.voxelindustry.voidheart.common.content.conquest.factory.HookRailBlock;
import net.voxelindustry.voidheart.common.content.conquest.factory.HungBody;
import net.voxelindustry.voidheart.common.content.conquest.factory.ScoreDrumTile;
import net.voxelindustry.voidheart.common.content.conquest.factory.Station;
import net.voxelindustry.voidheart.common.content.conquest.factory.StationGeometry;
import net.voxelindustry.voidheart.common.content.conquest.factory.StationTile;

import org.jspecify.annotations.Nullable;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.Set;

import static net.minecraft.commands.Commands.argument;
import static net.minecraft.commands.Commands.literal;

/** Ways to review a line of stations: lay one that works for nothing, whole or its arms alone with bodies coming to them at a stage, or a bare one to feed, and hurry it. */
final class LineCommands
{
    private static final int AWAY = 5, NEAR = 32, MOST_BEATS = 1200;
    /** How far apart its stations stand, and where a line without a kiln turns away and how much further it goes. */
    private static final int APART = 5, CORNER = 14, ROUND = 5;
    private static final List<Station> WHOLE = List.of(Station.PRESS, Station.VAT, Station.ARMS, Station.ARMS, Station.KILN), ARMS = List.of(Station.ARMS, Station.ARMS),
            ARMED = List.of(Station.PRESS, Station.VAT, Station.ARMOURY, Station.ARMS, Station.KILN);
    private static final List<Item> RACKED = List.of(Items.IRON_SWORD, Items.IRON_AXE, Items.BOW, Items.IRON_SPEAR, Items.STONE_SWORD, Items.CROSSBOW, Items.SHIELD, Items.SHIELD, Items.SHIELD);

    private LineCommands()
    {
    }

    static LiteralArgumentBuilder<CommandSourceStack> line()
    {
        var shape = argument("shape", StringArgumentType.word()).executes(context -> lay(context, WHOLE, HungBody.Stage.HOOKS))
                .then(literal("armed").executes(context -> lay(context, ARMED, HungBody.Stage.HOOKS)))
                .then(literal("supplied").executes(context -> lay(context, WHOLE, null)))
                .then(argument("stage", StringArgumentType.word()).executes(context ->
                        lay(context, ARMS, read(HungBody.Stage.CODEC, StringArgumentType.getString(context, "stage")))));
        return literal("line")
                .then(literal("lay").then(argument("size", StringArgumentType.word()).then(argument("form", StringArgumentType.string())
                        .then(argument("parts", StringArgumentType.string()).then(shape)))))
                .then(literal("beats").then(argument("count", IntegerArgumentType.integer(1, MOST_BEATS)).executes(LineCommands::beats)));
    }

    private static <T> T read(Codec<T> codec, String name) throws CommandSyntaxException
    {
        return codec.parse(JsonOps.INSTANCE, new JsonPrimitive(name.toLowerCase(Locale.ROOT))).result()
                .orElseThrow(() -> new SimpleCommandExceptionType(Component.literal("Nothing goes by " + name)).create());
    }

    /** What a soldier of the size, form, parts and shape a command names is made as. */
    static AbominationDesign design(CommandContext<CommandSourceStack> context) throws CommandSyntaxException
    {
        var parts = new ArrayList<AbominationPart>();
        for (var name : StringArgumentType.getString(context, "parts").split("\\+"))
            if (!name.equals("none"))
                parts.add(read(AbominationPart.CODEC, name));
        return new AbominationDesign(read(FrameSize.CODEC, StringArgumentType.getString(context, "size")), read(FrameForm.CODEC, StringArgumentType.getString(context, "form")),
                BloodTier.QUICKENED, parts, Set.of(), Calling.SOLDIER, context.getSource().getLevel().getRandom().nextInt(1 << 30), null,
                read(BodyShape.CODEC, StringArgumentType.getString(context, "shape")));
    }

    private static int lay(CommandContext<CommandSourceStack> context, List<Station> stations, HungBody.@Nullable Stage starts) throws CommandSyntaxException
    {
        var level = context.getSource().getLevel();
        var design = design(context);
        var player = context.getSource().getPlayerOrException();
        var looked = player.getDirection();
        var along = looked.getClockWise();
        var drum = player.blockPosition().relative(looked, AWAY).relative(along, -APART * stations.size() / 2);
        lay(level, drum, along, design, stations, starts);
        context.getSource().sendSuccess(() -> Component.literal("A line from " + drum.toShortString()), false);
        return 1;
    }

    /**
     * A drum and stations with their moulds hung, and rail between them, on round a corner if they don't end in a kiln.
     *
     * @param starts the stage bodies come out of the drum at, the line working for nothing, or null to leave it bare and to be fed
     */
    static void lay(ServerLevel level, BlockPos drum, Direction along, AbominationDesign design, List<Station> stations, HungBody.@Nullable Stage starts)
    {
        var front = along.getClockWise();
        FactoryContent.SCORE_DRUM.build(level, drum, front);
        for (int i = 0; i < stations.size(); i++)
        {
            var foot = drum.relative(along, (i + 1) * APART);
            FactoryContent.block(stations.get(i)).build(level, foot, front);
            if (starts != null && stations.get(i) == Station.ARMS && level.getBlockEntity(foot) instanceof StationTile station)
                for (var part : design.parts())
                    station.give(MakingIngredients.reagent(design, part), null);
            if (starts != null && level.getBlockEntity(foot) instanceof ArmouryTile armoury)
                RACKED.forEach(item -> armoury.give(new ItemStack(item), null));
        }
        boolean fired = stations.getLast() == Station.KILN;
        var straight = FactoryContent.HOOK_RAIL.defaultBlockState();
        for (int cell = 2; cell < (fired ? stations.size() * APART : CORNER); cell++)
            if (Math.abs(cell - Math.clamp(Math.round(cell / (float) APART), 1, stations.size()) * APART) > 1)
                level.setBlockAndUpdate(drum.relative(along, cell).above(StationGeometry.RAIL_ROW), straight.setValue(HookRailBlock.RUN, HookRailBlock.Run.of(along, along.getOpposite())));
        if (!fired)
        {
            var corner = drum.relative(along, CORNER).above(StationGeometry.RAIL_ROW);
            level.setBlockAndUpdate(corner, straight.setValue(HookRailBlock.RUN, HookRailBlock.Run.of(along.getOpposite(), front.getOpposite())));
            for (int cell = 1; cell <= ROUND; cell++)
                level.setBlockAndUpdate(corner.relative(front, -cell), straight.setValue(HookRailBlock.RUN, HookRailBlock.Run.of(front, front.getOpposite())));
        }
        if (level.getBlockEntity(drum) instanceof ScoreDrumTile tile)
        {
            tile.setScores(List.of(design));
            if (starts != null)
                tile.setFree(starts);
        }
    }

    private static int beats(CommandContext<CommandSourceStack> context)
    {
        var level = context.getSource().getLevel();
        ScoreDrumTile tile = null;
        for (var pos : BlockPos.withinManhattan(BlockPos.containing(context.getSource().getPosition()), NEAR))
            if (tile == null && level.getBlockEntity(pos) instanceof ScoreDrumTile drum)
                tile = drum;
        if (tile == null)
        {
            context.getSource().sendFailure(Component.literal("No drum stands near"));
            return 0;
        }
        tile.hurry(level, IntegerArgumentType.getInteger(context, "count"));
        int hung = tile.run().bodies().size();
        context.getSource().sendSuccess(() -> Component.literal(hung + " bodies hang on it"), false);
        return 1;
    }
}
