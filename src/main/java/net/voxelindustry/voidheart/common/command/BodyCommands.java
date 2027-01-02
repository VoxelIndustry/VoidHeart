package net.voxelindustry.voidheart.common.command;

import com.mojang.brigadier.builder.LiteralArgumentBuilder;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.network.chat.Component;
import net.voxelindustry.voidheart.common.content.body.Body;
import net.voxelindustry.voidheart.common.content.body.BodyAct;
import net.voxelindustry.voidheart.common.content.body.BodyExtension;
import net.voxelindustry.voidheart.common.content.body.ExtendedBody;
import net.voxelindustry.voidheart.common.content.body.bearing.Bearing;
import net.voxelindustry.voidheart.common.content.body.shedskin.Shedding;
import net.voxelindustry.voidheart.common.content.body.unfinished.Organ;
import net.voxelindustry.voidheart.common.content.body.unfinished.Unfinished;

import static net.minecraft.commands.Commands.literal;

/** {@code /voidheart conquest body}: gives and takes what a player can eat into their body, for review. */
final class BodyCommands
{
    private BodyCommands()
    {
    }

    static LiteralArgumentBuilder<CommandSourceStack> body()
    {
        var give = literal("give");
        for (var extension : BodyExtension.values())
            give.then(literal(extension.getSerializedName()).executes(context ->
            {
                var player = context.getSource().getPlayerOrException();
                Body.set(player, Body.of(player).with(extension));
                return 1;
            }));
        var act = literal("act");
        for (var asked : BodyAct.values())
            act.then(literal(asked.id()).executes(context ->
            {
                Body.act(context.getSource().getPlayerOrException(), asked);
                return 1;
            }));
        var grow = literal("grow");
        for (var organ : Organ.values())
            grow.then(literal(organ.getSerializedName()).executes(context ->
            {
                var player = context.getSource().getPlayerOrException();
                Unfinished.hurry(player);
                Body.set(player, Body.of(player).with(BodyExtension.UNFINISHED_FLESH));
                Unfinished.grow(player, organ);
                return 1;
            }));
        return literal("body").then(give).then(act).then(grow)
                .then(literal("forget").executes(context ->
                {
                    Body.set(context.getSource().getPlayerOrException(), ExtendedBody.PLAIN);
                    return 1;
                }))
                .then(literal("settle").executes(context ->
                {
                    Shedding.hurry(context.getSource().getPlayerOrException());
                    Bearing.forgive(context.getSource().getPlayerOrException());
                    Unfinished.hurry(context.getSource().getPlayerOrException());
                    return 1;
                }))
                .then(literal("where").executes(context ->
                {
                    var body = Body.of(context.getSource().getPlayerOrException());
                    context.getSource().sendSuccess(() -> Component.literal(body.borne() + (body.reaching() ? ", hands let go" : "") + body.organ().map(organ -> ", " + organ.getSerializedName()).orElse("")), false);
                    return body.borne().size();
                }));
    }
}
