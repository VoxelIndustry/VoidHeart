package net.voxelindustry.voidheart.common.command;

import com.mojang.brigadier.builder.LiteralArgumentBuilder;
import com.mojang.brigadier.context.CommandContext;
import com.mojang.brigadier.exceptions.CommandSyntaxException;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.EntitySpawnReason;
import net.minecraft.world.phys.Vec3;
import net.voxelindustry.voidheart.common.content.palatine.keeper.KeeperContent;
import net.voxelindustry.voidheart.common.content.palatine.keeper.Pallbearer;
import net.voxelindustry.voidheart.common.content.palatine.keeper.PallbearerGait;
import net.voxelindustry.voidheart.common.content.palatine.keeper.PalatinePosts;
import net.voxelindustry.voidheart.common.util.TeleportUtil;
import net.voxelindustry.voidheart.common.world.palatine.NodePos;
import net.voxelindustry.voidheart.common.world.palatine.Palatine;
import net.voxelindustry.voidheart.common.world.palatine.VoidPalatine;

import java.util.Comparator;
import java.util.function.BiConsumer;

import static net.minecraft.commands.Commands.literal;

/**
 * The keepers of the palatine halls for review, under {@code /voidheart palatine keeper}: before the nearest post of one, or one stood before the player,
 * and the nearest one set on the player, brought to its knees, sent through the stone to them or slain.
 */
final class KeeperCommands
{
    private static final int    POST_SEARCH = 6;
    private static final int    STAND_OFF   = 30;
    private static final double SPAWN_AHEAD = 28;
    private static final double NEAR        = 160;

    private KeeperCommands()
    {
    }

    static LiteralArgumentBuilder<CommandSourceStack> build()
    {
        return literal("keeper").then(literal("pallbearer").executes(KeeperCommands::post)
                .then(literal("spawn").executes(KeeperCommands::spawn))
                .then(literal("hear").executes(context -> nearest(context, "It heard you", (bearer, player) -> bearer.setOn(player.position()))))
                .then(literal("kneel").executes(context -> nearest(context, "It kneels", (bearer, player) -> bearer.fallToKnees())))
                .then(literal("sink").executes(context -> nearest(context, "It sinks, if it may", (bearer, player) -> bearer.sinkToward(player.position()))))
                .then(literal("slay").executes(context -> nearest(context, "It is slain",
                        (bearer, player) -> bearer.hurtServer(player.level(), player.damageSources().genericKill(), Float.MAX_VALUE)))));
    }

    private static int post(CommandContext<CommandSourceStack> context) throws CommandSyntaxException
    {
        var player = context.getSource().getPlayerOrException();
        var level = VoidPalatine.level(context.getSource().getServer());
        if (level == null)
        {
            context.getSource().sendFailure(Component.literal("The palatine halls are not loaded"));
            return 0;
        }
        long key = Palatine.key(level.getSeed());
        boolean inside = player.level() == level;
        int x = inside ? player.getBlockX() : 0, z = inside ? player.getBlockZ() : 0;
        for (int ring = 0; ring <= POST_SEARCH; ring++)
        {
            PalatinePosts.Post best = null;
            for (int j = -ring; j <= ring; j++)
            {
                for (int i = -ring; i <= ring; i++)
                {
                    if (Math.max(Math.abs(i), Math.abs(j)) != ring)
                        continue;
                    best = java.util.stream.Stream.concat(java.util.stream.Stream.ofNullable(best), PalatinePosts.of(key, NodePos.containing(x, z).offset(i, j)).stream())
                            .min(Comparator.comparingDouble(post -> Math.hypot(post.x() - x, post.z() - z))).orElse(null);
                }
            }
            if (best == null)
                continue;
            var post = best;
            var at = PallbearerGait.place(post.x() + 0.5, post.z() + 0.5, post.yaw(), Math.min(STAND_OFF, post.run()), 0);
            TeleportUtil.teleport(player, level, new Vec3(at[0], post.y(), at[1]), post.yaw() + 180, -10);
            context.getSource().sendSuccess(() -> Component.literal("Before the Pallbearer posted at " + post.x() + " " + post.y() + " " + post.z()), false);
            return 1;
        }
        context.getSource().sendFailure(Component.literal("No Pallbearer is posted within " + POST_SEARCH + " cells"));
        return 0;
    }

    private static int spawn(CommandContext<CommandSourceStack> context) throws CommandSyntaxException
    {
        var player = context.getSource().getPlayerOrException();
        var bearer = KeeperContent.PALLBEARER.create(player.level(), EntitySpawnReason.COMMAND);
        if (bearer == null)
            return 0;
        var at = player.position().add(Vec3.directionFromRotation(0, player.getYRot()).scale(SPAWN_AHEAD));
        float yaw = player.getYRot() + 90;
        bearer.snapTo(at.x, at.y, at.z, yaw, 0);
        bearer.setYHeadRot(yaw);
        bearer.setYBodyRot(yaw);
        bearer.setHome(BlockPos.containing(at));
        player.level().addFreshEntity(bearer);
        context.getSource().sendSuccess(() -> Component.literal("A Pallbearer stands before you"), false);
        return 1;
    }

    private static int nearest(CommandContext<CommandSourceStack> context, String done, BiConsumer<Pallbearer, ServerPlayer> act) throws CommandSyntaxException
    {
        var player = context.getSource().getPlayerOrException();
        var bearer = player.level().getEntitiesOfClass(Pallbearer.class, player.getBoundingBox().inflate(NEAR), Pallbearer::isAlive).stream()
                .min(Comparator.comparingDouble(player::distanceToSqr)).orElse(null);
        if (bearer == null)
        {
            context.getSource().sendFailure(Component.literal("No Pallbearer within " + (int) NEAR + " blocks"));
            return 0;
        }
        act.accept(bearer, player);
        context.getSource().sendSuccess(() -> Component.literal(done), false);
        return 1;
    }
}
