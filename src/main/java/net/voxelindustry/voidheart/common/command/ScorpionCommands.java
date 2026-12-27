package net.voxelindustry.voidheart.common.command;

import com.mojang.brigadier.arguments.IntegerArgumentType;
import com.mojang.brigadier.builder.LiteralArgumentBuilder;
import com.mojang.brigadier.context.CommandContext;
import com.mojang.brigadier.exceptions.CommandSyntaxException;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.EntitySpawnReason;
import net.minecraft.world.phys.Vec3;
import net.voxelindustry.voidheart.common.content.scorpion.KernacianScorpion;
import net.voxelindustry.voidheart.common.content.scorpion.ScorpionBalance;
import net.voxelindustry.voidheart.common.content.scorpion.ScorpionContent;
import net.voxelindustry.voidheart.common.content.scorpion.ScorpionDockBlock;
import net.voxelindustry.voidheart.common.content.scorpion.Scorpions;

import java.util.Comparator;
import java.util.Optional;
import java.util.function.Consumer;

import static net.minecraft.commands.Commands.argument;
import static net.minecraft.commands.Commands.literal;

/** The Kernacian Scorpion for review, under {@code /voidheart scorpion}: one stood before the player, a dock, and the nearest one
 * charged, folded or lost. */
final class ScorpionCommands
{
    private static final double AHEAD = 5, NEAR = 64;

    private ScorpionCommands()
    {
    }

    static void register(LiteralArgumentBuilder<CommandSourceStack> builder)
    {
        builder.then(literal("scorpion")
                .then(literal("spawn").executes(ScorpionCommands::spawn))
                .then(literal("dock").executes(ScorpionCommands::dock))
                .then(literal("fold").executes(context -> onNearest(context, KernacianScorpion::foldNow, "It is folded")))
                .then(literal("lose").executes(context -> onNearest(context, KernacianScorpion::lose, "It is lost")))
                .then(literal("forget").executes(ScorpionCommands::forget))
                .then(literal("charge").then(argument("percent", IntegerArgumentType.integer(0, 100)).executes(ScorpionCommands::charge))));
    }

    private static int spawn(CommandContext<CommandSourceStack> context) throws CommandSyntaxException
    {
        var player = context.getSource().getPlayerOrException();
        var at = player.position().add(Vec3.directionFromRotation(0, player.getYRot()).scale(AHEAD));
        var scorpion = ScorpionContent.SCORPION.create(player.level(), EntitySpawnReason.COMMAND);
        scorpion.snapTo(at.x, at.y, at.z, player.getYRot(), 0);
        scorpion.setOwner(player.getUUID());
        Scorpions.get(player.level().getServer()).write().embody(player.getUUID(), scorpion.getUUID());
        player.level().addFreshEntity(scorpion);
        context.getSource().sendSuccess(() -> Component.literal("Your scorpion stands before you, and any other you had is gone"), false);
        return 1;
    }

    private static int dock(CommandContext<CommandSourceStack> context) throws CommandSyntaxException
    {
        var player = context.getSource().getPlayerOrException();
        var at = BlockPos.containing(player.position().add(Vec3.directionFromRotation(0, player.getYRot()).scale(AHEAD)));
        ScorpionDockBlock.build(player.level(), at, player.getDirection().getOpposite());
        context.getSource().sendSuccess(() -> Component.literal("A dock lies before you"), false);
        return 1;
    }

    private static int forget(CommandContext<CommandSourceStack> context) throws CommandSyntaxException
    {
        var player = context.getSource().getPlayerOrException();
        boolean had = Scorpions.get(player.level().getServer()).write().forget(player.getUUID());
        context.getSource().sendSuccess(() -> Component.literal(had ? "You have no scorpion any longer" : "You had no scorpion"), false);
        return had ? 1 : 0;
    }

    private static int onNearest(CommandContext<CommandSourceStack> context, Consumer<KernacianScorpion> order, String done) throws CommandSyntaxException
    {
        var player = context.getSource().getPlayerOrException();
        var nearest = nearest(player);
        if (nearest.isEmpty())
        {
            context.getSource().sendFailure(Component.literal("No scorpion within " + (int) NEAR + " blocks"));
            return 0;
        }
        order.accept(nearest.get());
        context.getSource().sendSuccess(() -> Component.literal(done), false);
        return 1;
    }

    private static Optional<KernacianScorpion> nearest(ServerPlayer player)
    {
        return player.level().getEntitiesOfClass(KernacianScorpion.class, player.getBoundingBox().inflate(NEAR)).stream()
                .min(Comparator.comparingDouble(player::distanceToSqr));
    }

    private static int charge(CommandContext<CommandSourceStack> context) throws CommandSyntaxException
    {
        int percent = IntegerArgumentType.getInteger(context, "percent");
        return onNearest(context, scorpion -> scorpion.setCharge((int) (percent / 100.0 * ScorpionBalance.CAPACITY)), "The nearest scorpion is " + percent + "% charged");
    }
}
