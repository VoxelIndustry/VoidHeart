package net.voxelindustry.voidheart.common.command;

import com.mojang.brigadier.arguments.BoolArgumentType;
import com.mojang.brigadier.arguments.IntegerArgumentType;
import com.mojang.brigadier.builder.LiteralArgumentBuilder;
import com.mojang.brigadier.context.CommandContext;
import com.mojang.brigadier.exceptions.CommandSyntaxException;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.network.chat.Component;
import net.voxelindustry.voidheart.common.content.conquest.last.Hauls;
import net.voxelindustry.voidheart.common.content.conquest.last.LastCall;
import net.voxelindustry.voidheart.common.content.conquest.lens.AdriftWorlds;
import net.voxelindustry.voidheart.common.content.conquest.world.Land;
import net.voxelindustry.voidheart.common.content.conquest.world.WorldSize;
import net.voxelindustry.voidheart.common.content.conquest.world.WorldSpec;

import java.util.Arrays;
import java.util.List;
import java.util.Locale;
import java.util.function.UnaryOperator;

import static net.minecraft.commands.Commands.argument;
import static net.minecraft.commands.Commands.literal;

/** Counts worlds as hauled and calls its player to the last scene, or takes both back, for review. */
final class LastCommands
{
    private static final int MOST = 20;

    private LastCommands()
    {
    }

    static LiteralArgumentBuilder<CommandSourceStack> last()
    {
        var last = literal("last").executes(context -> change(context, hauls -> hauls))
                .then(literal("call").executes(context -> change(context, hauls -> new Hauls(hauls.lands(), hauls.grand(), List.of(), false)
                        .called(hauls.lands().isEmpty() ? List.of(Land.values()) : hauls.lands()))))
                .then(literal("heard").executes(context -> change(context, Hauls::heard)))
                .then(literal("forget").executes(context -> change(context, hauls -> Hauls.NONE)));
        var hauls = argument("count", IntegerArgumentType.integer(0, MOST)).executes(context -> change(context, had -> made(IntegerArgumentType.getInteger(context, "count"), false)));
        hauls.then(argument("grand", BoolArgumentType.bool()).executes(context -> change(context, had ->
                made(IntegerArgumentType.getInteger(context, "count"), BoolArgumentType.getBool(context, "grand")))));
        var world = literal("haul");
        for (var land : Land.values())
        {
            var ofLand = literal(land.name().toLowerCase(Locale.ROOT)).executes(context -> haul(context, land, WorldSize.MIDDLING));
            Arrays.stream(WorldSize.values()).forEach(size -> ofLand.then(literal(size.name().toLowerCase(Locale.ROOT)).executes(context -> haul(context, land, size))));
            world.then(ofLand);
        }
        return last.then(literal("hauls").then(hauls)).then(world);
    }

    private static Hauls made(int count, boolean grand)
    {
        var made = Hauls.NONE;
        for (int haul = 0; haul < count; haul++)
            made = made.with(Land.values()[haul % Land.values().length], grand && haul == 0 ? WorldSize.GRAND : WorldSize.MIDDLING);
        return made;
    }

    /** Hauls one in as a war won would, for the player's whole covenant. */
    private static int haul(CommandContext<CommandSourceStack> context, Land land, WorldSize size) throws CommandSyntaxException
    {
        var player = context.getSource().getPlayerOrException();
        LastCall.hauled(context.getSource().getServer(), player.getUUID(), WorldSpec.of(0, size, land, WorldSpec.of(0, size).people()));
        return tell(context);
    }

    private static int change(CommandContext<CommandSourceStack> context, UnaryOperator<Hauls> change) throws CommandSyntaxException
    {
        LastCall.change(context.getSource().getServer(), context.getSource().getPlayerOrException().getUUID(), change);
        return tell(context);
    }

    private static int tell(CommandContext<CommandSourceStack> context) throws CommandSyntaxException
    {
        var hauls = AdriftWorlds.hauls(context.getSource().getServer(), context.getSource().getPlayerOrException().getUUID());
        context.getSource().sendSuccess(() -> Component.literal("%d worlds hauled in%s, %s".formatted(hauls.lands().size(), hauls.grand() ? ", a grand one among them" : "",
                hauls.waits() ? "the last scene waits" : hauls.answered() ? "the last scene heard" : "the last scene not called yet")), false);
        return hauls.lands().size();
    }
}
