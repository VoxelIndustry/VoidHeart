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
import net.voxelindustry.voidheart.common.content.palatine.keeper.Gisant;
import net.voxelindustry.voidheart.common.content.palatine.keeper.Handmaiden;
import net.voxelindustry.voidheart.common.content.palatine.keeper.KeeperContent;
import net.voxelindustry.voidheart.common.content.palatine.keeper.Nightjar;
import net.voxelindustry.voidheart.common.content.palatine.keeper.NightjarBalance;
import net.voxelindustry.voidheart.common.content.palatine.keeper.Pallbearer;
import net.voxelindustry.voidheart.common.content.palatine.keeper.PallbearerGait;
import net.voxelindustry.voidheart.common.content.palatine.keeper.PalatineKeeper;
import net.voxelindustry.voidheart.common.content.palatine.keeper.PalatinePosts;
import net.voxelindustry.voidheart.common.content.palatine.keeper.Verger;
import net.voxelindustry.voidheart.common.util.TeleportUtil;
import net.voxelindustry.voidheart.common.world.palatine.NodePos;
import net.voxelindustry.voidheart.common.world.palatine.Palatine;
import net.voxelindustry.voidheart.common.world.palatine.VoidPalatine;

import java.util.Comparator;
import java.util.function.BiConsumer;

import static net.minecraft.commands.Commands.literal;

/**
 * The keepers of the palatine halls for review, under {@code /voidheart palatine keeper}: before the nearest post of one, or one stood before the player,
 * and the nearest one set on the player, brought to its knees or sent to another pier, sent into the stone or slain.
 */
final class KeeperCommands
{
    private static final int    POST_SEARCH = 6;
    private static final int    STAND_OFF   = 30;
    private static final double SPAWN_AHEAD = 28;
    private static final double PIER_OFF    = 16;
    private static final double FIGURE_OFF  = 9;
    private static final double TWIN_ASIDE  = 6;
    private static final double WALL_OFF    = 11;
    private static final double NEAR        = 160;

    private KeeperCommands()
    {
    }

    static LiteralArgumentBuilder<CommandSourceStack> build()
    {
        return literal("keeper").then(literal("pallbearer").executes(context -> post(context, PalatinePosts.Kind.PALLBEARER))
                .then(literal("spawn").executes(KeeperCommands::spawnPallbearer))
                .then(literal("hear").executes(context -> nearest(context, Pallbearer.class, "It heard you", (bearer, player) -> bearer.setOn(player.position()))))
                .then(literal("kneel").executes(context -> nearest(context, Pallbearer.class, "It kneels", (bearer, player) -> bearer.fallToKnees())))
                .then(literal("sink").executes(context -> nearest(context, Pallbearer.class, "It sinks, if it may", (bearer, player) -> bearer.sinkToward(player.position()))))
                .then(literal("slay").executes(context -> nearest(context, Pallbearer.class, "It is slain",
                        (bearer, player) -> bearer.hurtServer(player.level(), player.damageSources().genericKill(), Float.MAX_VALUE)))))
                .then(literal("verger").executes(context -> post(context, PalatinePosts.Kind.VERGER))
                .then(literal("spawn").executes(KeeperCommands::spawnVerger))
                .then(literal("rouse").executes(context -> nearest(context, Verger.class, "It is set on you, if you may be struck", (verger, player) -> verger.setOn(player))))
                .then(literal("cross").executes(context -> nearest(context, Verger.class, "It goes over to another pier, if there is a way",
                        (verger, player) -> verger.crossToward(player.position(), true))))
                .then(literal("sink").executes(context -> nearest(context, Verger.class, "It sinks, if it may", (verger, player) -> verger.sinkToward(player.position()))))
                .then(literal("slay").executes(context -> nearest(context, Verger.class, "It is slain",
                        (verger, player) -> verger.hurtServer(player.level(), player.damageSources().genericKill(), Float.MAX_VALUE)))))
                .then(literal("nightjar").executes(context -> post(context, PalatinePosts.Kind.NIGHTJAR))
                .then(literal("spawn").executes(KeeperCommands::spawnNightjar))
                .then(literal("rouse").executes(context -> nearest(context, Nightjar.class, "It is set on you, for as long as you fly in survival", (jar, player) -> jar.setOn(player))))
                .then(literal("sink").executes(context -> nearest(context, Nightjar.class, "It draws back into its vault, if it hangs there", (jar, player) -> jar.drawBack())))
                .then(literal("slay").executes(context -> nearest(context, Nightjar.class, "It is slain",
                        (jar, player) -> jar.hurtServer(player.level(), player.damageSources().genericKill(), Float.MAX_VALUE)))))
                .then(literal("gisant").executes(context -> post(context, PalatinePosts.Kind.GISANT))
                .then(literal("spawn").executes(KeeperCommands::spawnGisants))
                .then(literal("rouse").executes(context -> nearest(context, Gisant.class, "The two are set on you, if you may be struck", (gisant, player) -> gisant.provoke(player))))
                .then(literal("kneel").executes(context -> nearest(context, Gisant.class, "Both kneel, if they fight", (gisant, player) -> gisant.stagger())))
                .then(literal("sink").executes(context -> nearest(context, Gisant.class, "It goes by the stone, if it may", (gisant, player) -> gisant.sink())))
                .then(literal("slay").executes(context -> nearest(context, Gisant.class, "It is slain",
                        (gisant, player) -> gisant.hurtServer(player.level(), player.damageSources().genericKill(), Float.MAX_VALUE)))))
                .then(literal("handmaiden").executes(context -> post(context, PalatinePosts.Kind.HANDMAIDEN))
                .then(literal("spawn").executes(KeeperCommands::spawnHandmaiden))
                .then(literal("tend").executes(context -> nearest(context, Handmaiden.class, "Its hands go over a wall by its post, if nothing keeps it", (handmaiden, player) -> handmaiden.goTend())))
                .then(literal("rouse").executes(context -> nearest(context, Handmaiden.class, "It is set on you, if you may be struck", (handmaiden, player) -> handmaiden.provoke(player))))
                .then(literal("mend").executes(context -> nearest(context, Handmaiden.class, "It comes out by you to mend, if there is stone to come out of",
                        (handmaiden, player) -> handmaiden.mendBy(player.position()))))
                .then(literal("sink").executes(context -> nearest(context, Handmaiden.class, "It draws back into the stone", (handmaiden, player) -> handmaiden.sink())))
                .then(literal("slay").executes(context -> nearest(context, Handmaiden.class, "It is slain",
                        (handmaiden, player) -> handmaiden.hurtServer(player.level(), player.damageSources().genericKill(), Float.MAX_VALUE)))));
    }

    private static String name(PalatinePosts.Kind kind)
    {
        return switch (kind)
        {
            case PALLBEARER -> "Pallbearer";
            case VERGER -> "Verger";
            case NIGHTJAR -> "Nightjar";
            case GISANT -> "Gisant";
            case HANDMAIDEN -> "Handmaiden";
        };
    }

    /** Where to stand to see one at its post: on the way a Pallbearer goes, off the corner of a Verger's pier or on the floor under a roost, or before a Gisant's figure or a Handmaiden's wall. */
    private static Vec3 before(PalatinePosts.Post post)
    {
        if (post.kind() == PalatinePosts.Kind.VERGER)
            return new Vec3(post.x() + PIER_OFF, post.y(), post.z() + PIER_OFF);
        if (post.kind() == PalatinePosts.Kind.NIGHTJAR)
            return new Vec3(post.x() + 0.5, post.y() - post.run(), post.z() + 0.5);
        if (post.kind() == PalatinePosts.Kind.HANDMAIDEN)
            return new Vec3(post.x() + 0.5, post.y() - post.run(), post.z() + 0.5).add(Vec3.directionFromRotation(0, post.yaw()).scale(WALL_OFF));
        if (post.kind() == PalatinePosts.Kind.GISANT)
            return new Vec3(post.x() + 0.5, post.y(), post.z() + 0.5).add(Vec3.directionFromRotation(0, post.yaw()).scale(FIGURE_OFF));
        var at = PallbearerGait.place(post.x() + 0.5, post.z() + 0.5, post.yaw(), Math.min(STAND_OFF, post.run()), 0);
        return new Vec3(at[0], post.y(), at[1]);
    }

    private static int spawnVerger(CommandContext<CommandSourceStack> context) throws CommandSyntaxException
    {
        var player = context.getSource().getPlayerOrException();
        var verger = KeeperContent.VERGER.create(player.level(), EntitySpawnReason.COMMAND);
        if (verger == null)
            return 0;
        var at = player.position().add(Vec3.directionFromRotation(0, player.getYRot()).scale(SPAWN_AHEAD));
        verger.snapTo(at.x, at.y, at.z, 0, 0);
        player.level().addFreshEntity(verger);
        context.getSource().sendSuccess(() -> Component.literal("A Verger coils before you, round a pier if one stands there"), false);
        return 1;
    }

    /** Stands two before the player, side by side, facing them. */
    private static int spawnGisants(CommandContext<CommandSourceStack> context) throws CommandSyntaxException
    {
        var player = context.getSource().getPlayerOrException();
        var ahead = Vec3.directionFromRotation(0, player.getYRot());
        long pair = player.level().getRandom().nextLong();
        for (int side = -1; side <= 1; side += 2)
        {
            var gisant = KeeperContent.GISANT.create(player.level(), EntitySpawnReason.COMMAND);
            if (gisant == null)
                return 0;
            var at = player.position().add(ahead.scale(FIGURE_OFF)).add(-ahead.z * side * TWIN_ASIDE, 0, ahead.x * side * TWIN_ASIDE);
            gisant.snapTo(at.x, at.y, at.z, player.getYRot() + 180, 0);
            gisant.pairWith(pair);
            player.level().addFreshEntity(gisant);
        }
        context.getSource().sendSuccess(() -> Component.literal("Two Gisants stand before you"), false);
        return 1;
    }

    /** Hangs one from whatever is over the player, or from the air. */
    private static int spawnNightjar(CommandContext<CommandSourceStack> context) throws CommandSyntaxException
    {
        var player = context.getSource().getPlayerOrException();
        var nightjar = KeeperContent.NIGHTJAR.create(player.level(), EntitySpawnReason.COMMAND);
        if (nightjar == null)
            return 0;
        nightjar.snapTo(player.getX(), player.getY() + NightjarBalance.BODY, player.getZ(), player.getYRot(), 0);
        player.level().addFreshEntity(nightjar);
        context.getSource().sendSuccess(() -> Component.literal("A Nightjar goes to roost over you"), false);
        return 1;
    }

    private static int post(CommandContext<CommandSourceStack> context, PalatinePosts.Kind kind) throws CommandSyntaxException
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
                            .filter(post -> post.kind() == kind && post.run() > 0).min(Comparator.comparingDouble(post -> Math.hypot(post.x() - x, post.z() - z))).orElse(null);
                }
            }
            if (best == null)
                continue;
            var post = best;
            var before = before(post);
            TeleportUtil.teleport(player, level, before, (float) Math.toDegrees(Math.atan2(before.x - post.x(), post.z() - before.z)), kind == PalatinePosts.Kind.NIGHTJAR ? -85 : -10);
            context.getSource().sendSuccess(() -> Component.literal("Before the " + name(kind) + " posted at " + post.x() + " " + post.y() + " " + post.z()), false);
            return 1;
        }
        context.getSource().sendFailure(Component.literal("No " + name(kind) + " is posted within " + POST_SEARCH + " cells"));
        return 0;
    }

    private static int spawnPallbearer(CommandContext<CommandSourceStack> context) throws CommandSyntaxException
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

    private static <T extends PalatineKeeper> int nearest(CommandContext<CommandSourceStack> context, Class<T> kind, String done, BiConsumer<T, ServerPlayer> act)
            throws CommandSyntaxException
    {
        var player = context.getSource().getPlayerOrException();
        var bearer = player.level().getEntitiesOfClass(kind, player.getBoundingBox().inflate(NEAR), PalatineKeeper::isAlive).stream()
                .min(Comparator.comparingDouble(player::distanceToSqr)).orElse(null);
        if (bearer == null)
        {
            context.getSource().sendFailure(Component.literal("No " + kind.getSimpleName() + " within " + (int) NEAR + " blocks"));
            return 0;
        }
        act.accept(bearer, player);
        context.getSource().sendSuccess(() -> Component.literal(done), false);
        return 1;
    }

    /** Puts one in the stone nearest the player. */
    private static int spawnHandmaiden(CommandContext<CommandSourceStack> context) throws CommandSyntaxException
    {
        var player = context.getSource().getPlayerOrException();
        var handmaiden = KeeperContent.HANDMAIDEN.create(player.level(), EntitySpawnReason.COMMAND);
        if (handmaiden == null)
            return 0;
        handmaiden.snapTo(player.getX(), player.getY(), player.getZ(), player.getYRot(), 0);
        player.level().addFreshEntity(handmaiden);
        context.getSource().sendSuccess(() -> Component.literal("A Handmaiden is in the stone nearest you"), false);
        return 1;
    }
}
