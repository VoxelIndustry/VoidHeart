package net.voxelindustry.voidheart.common.invasion.keep;

import com.mojang.brigadier.arguments.IntegerArgumentType;
import com.mojang.brigadier.arguments.StringArgumentType;
import com.mojang.brigadier.builder.LiteralArgumentBuilder;
import com.mojang.brigadier.context.CommandContext;
import com.mojang.brigadier.exceptions.CommandSyntaxException;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.level.Level;
import net.voxelindustry.voidheart.common.invasion.InvasionContent;
import net.voxelindustry.voidheart.common.invasion.keep.apostle.HallUnmaking;
import net.voxelindustry.voidheart.common.invasion.keep.apostle.KeepApostles;
import net.voxelindustry.voidheart.common.invasion.keep.army.KeepGarrison;
import net.voxelindustry.voidheart.common.invasion.keep.army.KeepGarrisons;
import net.voxelindustry.voidheart.common.invasion.keep.army.KeepSortieMarch;
import net.voxelindustry.voidheart.common.invasion.keep.army.KeepSorties;
import net.voxelindustry.voidheart.common.ley.LeyLattice;
import org.jspecify.annotations.Nullable;

import java.util.EnumMap;
import java.util.Locale;

import static net.minecraft.commands.Commands.argument;
import static net.minecraft.commands.Commands.literal;

/**
 * {@code /voidheart invasion keep [where|clear|stage <stage>|rise [all|reset|piece <name>]|garrison [man|disband]|sortie [now|recall]|top
 * |suture [pay <amount>|unwind|wave|close]|outpost [plant [risen]|fall|top]|apostle [hall|manifest|court|unmake [unit]|foldback|fervour|slay|reset]]}: breaks the nearest node as a keep, reports on the nearest keep, removes it,
 * sets its clock to a stage, raises its fortress's pieces now, reports on, mans or sends away its garrison, sends or recalls a sortie, stands in its top
 * chamber, reports on, pays, unwinds, sends a wave against or closes its suture, or reports on its outposts, plants one, fells the nearest or stands on
 * its roof, or reports on its Apostle, stands in its hall, manifests it, casts its court, turns a part of its hall or folds it all back, preaches its
 * sermon, slays it or sends the next at once, for review.
 */
public final class KeepCommands
{
    private KeepCommands()
    {
    }

    public static LiteralArgumentBuilder<CommandSourceStack> keep()
    {
        var stage = literal("stage");
        for (var each : KeepStage.values())
            stage.then(literal(each.getSerializedName()).executes(context -> stage(context, each)));
        return literal("keep")
                .executes(KeepCommands::breakNearest)
                .then(literal("where").executes(KeepCommands::where))
                .then(literal("clear").executes(KeepCommands::clear))
                .then(stage)
                .then(literal("rise")
                        .executes(KeepCommands::riseNext)
                        .then(literal("all").executes(KeepCommands::riseAll))
                        .then(literal("reset").executes(KeepCommands::riseReset))
                        .then(literal("piece").then(argument("name", StringArgumentType.word()).executes(KeepCommands::risePiece))))
                .then(literal("garrison")
                        .executes(KeepCommands::garrison)
                        .then(literal("man").executes(KeepCommands::garrisonMan))
                        .then(literal("disband").executes(KeepCommands::garrisonDisband)))
                .then(literal("sortie")
                        .executes(KeepCommands::sortie)
                        .then(literal("now").executes(KeepCommands::sortieNow))
                        .then(literal("recall").executes(KeepCommands::sortieRecall)))
                .then(literal("top").executes(KeepCommands::top))
                .then(literal("suture")
                        .executes(KeepCommands::suture)
                        .then(literal("pay").then(argument("amount", IntegerArgumentType.integer(1)).executes(KeepCommands::suturePay)))
                        .then(literal("unwind").executes(KeepCommands::sutureUnwind))
                        .then(literal("wave").executes(KeepCommands::sutureWave))
                        .then(literal("close").executes(KeepCommands::sutureClose)))
                .then(literal("outpost")
                        .executes(KeepCommands::outposts)
                        .then(literal("plant")
                                .executes(context -> outpostPlant(context, false))
                                .then(literal("risen").executes(context -> outpostPlant(context, true))))
                        .then(literal("fall").executes(KeepCommands::outpostFall))
                        .then(literal("top").executes(KeepCommands::outpostTop)))
                .then(literal("apostle")
                        .executes(KeepCommands::apostle)
                        .then(literal("hall").executes(KeepCommands::apostleHall))
                        .then(literal("manifest").executes(KeepCommands::apostleManifest))
                        .then(literal("court").executes(KeepCommands::apostleCourt))
                        .then(literal("unmake")
                                .executes(context -> apostleUnmake(context, -1))
                                .then(argument("unit", IntegerArgumentType.integer(0))
                                        .executes(context -> apostleUnmake(context, IntegerArgumentType.getInteger(context, "unit")))))
                        .then(literal("foldback").executes(KeepCommands::apostleFoldBack))
                        .then(literal("fervour").executes(KeepCommands::apostleFervour))
                        .then(literal("slay").executes(KeepCommands::apostleSlay))
                        .then(literal("reset").executes(KeepCommands::apostleReset)));
    }

    private static int breakNearest(CommandContext<CommandSourceStack> context)
    {
        var level = overworld(context);
        if (level == null)
            return 0;
        var position = context.getSource().getPosition();
        var node = LeyLattice.get(level).flatMap(lattice -> lattice.nearestNode((int) Math.floor(position.x), (int) Math.floor(position.z)));
        if (node.isEmpty())
        {
            context.getSource().sendFailure(Component.literal("No ley node near"));
            return 0;
        }
        var keep = Keeps.breakNode(level, node.get().id());
        if (keep == null)
        {
            context.getSource().sendFailure(Component.literal("The nearest node is already broken"));
            return 0;
        }
        context.getSource().sendSuccess(() -> Component.literal("Broke the node at " + keep.x() + ", " + keep.z() + " as a keep"), true);
        return 1;
    }

    private static int where(CommandContext<CommandSourceStack> context)
    {
        var keep = nearest(context);
        if (keep == null)
            return 0;
        var level = context.getSource().getLevel();
        boolean loaded = level.isPositionEntityTicking(new BlockPos(keep.x(), level.getSeaLevel(), keep.z()));
        var plan = keep.plan();
        var rising = KeepRising.rising(keep);
        context.getSource().sendSuccess(() -> Component.literal(String.format(Locale.ROOT,
                "Keep at %d, %d: %s, %.1f min on its clock, %d outposts, %s, ground at %s, %d of %d pieces risen%s",
                keep.x(), keep.z(), keep.stage().getSerializedName(), keep.progress(), keep.outposts(), loaded ? "loaded" : "unloaded",
                keep.base() == KeepBreach.NO_BASE ? "unknown" : Integer.toString(keep.base()), keep.raised(), plan.pieces().size(),
                rising == null ? "" : ", " + rising.name() + " rising")), false);
        return 1;
    }

    private static int clear(CommandContext<CommandSourceStack> context)
    {
        var keep = nearest(context);
        if (keep == null)
            return 0;
        var level = context.getSource().getLevel();
        KeepOutposts.fellAll(level, keep);
        KeepGarrisons.disband(level, keep);
        KeepHolding.wave(level, keep).forEach(Entity::discard);
        // Its hall put back and its court gone first, as closing does, so no turned unit is left with no record
        net.voxelindustry.voidheart.common.invasion.keep.apostle.KeepApostles.closed(level, keep);
        KeepHolding.court(level, keep).forEach(Entity::discard);
        KeepState.get(level).remove(keep.node());
        if (level.getBlockState(KeepHolding.tearPos(keep)).is(InvasionContent.KEEP_TEAR))
            level.removeBlock(KeepHolding.tearPos(keep), false);
        context.getSource().sendSuccess(() -> Component.literal("Removed the keep at " + keep.x() + ", " + keep.z()), true);
        return 1;
    }

    private static int stage(CommandContext<CommandSourceStack> context, KeepStage stage)
    {
        var keep = nearest(context);
        if (keep == null)
            return 0;
        Keeps.setStage(context.getSource().getLevel(), keep, stage);
        context.getSource().sendSuccess(() -> Component.literal("The keep at " + keep.x() + ", " + keep.z() + " now stands at " + stage.getSerializedName()), true);
        return 1;
    }

    private static int riseNext(CommandContext<CommandSourceStack> context)
    {
        var keep = nearest(context);
        if (keep == null)
            return 0;
        var pieces = keep.plan().pieces();
        if (keep.raised() >= pieces.size())
        {
            context.getSource().sendFailure(Component.literal("Every piece of this keep has risen"));
            return 0;
        }
        var piece = pieces.get(keep.raised());
        KeepRising.raise(context.getSource().getLevel(), keep, piece);
        context.getSource().sendSuccess(() -> Component.literal("The " + piece.name() + " rises"), true);
        return 1;
    }

    private static int risePiece(CommandContext<CommandSourceStack> context)
    {
        var keep = nearest(context);
        if (keep == null)
            return 0;
        String name = StringArgumentType.getString(context, "name");
        var piece = keep.plan().pieces().stream().filter(each -> each.name().equals(name)).findFirst();
        if (piece.isEmpty())
        {
            context.getSource().sendFailure(Component.literal("No piece is called " + name));
            return 0;
        }
        KeepRising.raise(context.getSource().getLevel(), keep, piece.get());
        context.getSource().sendSuccess(() -> Component.literal("The " + name + " rises"), true);
        return 1;
    }

    private static int riseAll(CommandContext<CommandSourceStack> context)
    {
        var keep = nearest(context);
        if (keep == null)
            return 0;
        int raised = KeepRising.raiseAll(context.getSource().getLevel(), keep);
        context.getSource().sendSuccess(() -> Component.literal("Landed " + raised + " pieces of the keep's " + keep.stage().getSerializedName()), true);
        return 1;
    }

    private static int riseReset(CommandContext<CommandSourceStack> context)
    {
        var keep = nearest(context);
        if (keep == null)
            return 0;
        KeepRising.forget(context.getSource().getLevel(), keep);
        KeepGarrisons.disband(context.getSource().getLevel(), keep);
        context.getSource().sendSuccess(() -> Component.literal("The keep forgot what rose; its pieces rise again over what stands"), true);
        return 1;
    }

    private static int garrison(CommandContext<CommandSourceStack> context)
    {
        var keep = nearest(context);
        if (keep == null)
            return 0;
        var plan = keep.plan();
        var counts = new EnumMap<KeepGarrison.Troop, int[]>(KeepGarrison.Troop.class);
        for (int index = 0; index < plan.posts().size(); index++)
        {
            var troop = KeepGarrison.troop(plan, index);
            if (troop == null)
                continue;
            long state = KeepGarrison.state(keep.garrison(), index);
            var count = counts.computeIfAbsent(troop, each -> new int[4]);
            count[KeepGarrison.ready(plan, index, keep.raised(), keep.stage()) ? 0 : 3]++;
            if (state == KeepGarrison.MANNED)
                count[1]++;
            else if (state >= KeepGarrison.FELL)
                count[2]++;
        }
        var line = new StringBuilder("Garrison:");
        counts.forEach((troop, count) -> line.append(String.format(Locale.ROOT, " %s %d standing, %d fallen of %d ready (%d to come);",
                troop.name().toLowerCase(Locale.ROOT), count[1], count[2], count[0], count[3])));
        context.getSource().sendSuccess(() -> Component.literal(line.toString()), false);
        return 1;
    }

    private static int garrisonMan(CommandContext<CommandSourceStack> context)
    {
        var keep = nearest(context);
        if (keep == null)
            return 0;
        var level = context.getSource().getLevel();
        if (keep.base() == KeepBreach.NO_BASE)
        {
            context.getSource().sendFailure(Component.literal("The keep's ground hasn't been loaded yet"));
            return 0;
        }
        var plan = keep.plan();
        int manned = 0;
        for (int index = 0; index < plan.posts().size(); index++)
        {
            if (!KeepGarrison.ready(plan, index, keep.raised(), keep.stage()) || KeepGarrison.state(keep.garrison(), index) == KeepGarrison.MANNED)
                continue;
            if (KeepGarrisons.man(level, keep, plan, index) == null)
                continue;
            keep.setPost(index, KeepGarrison.MANNED);
            manned++;
        }
        KeepState.get(level).changed();
        int count = manned;
        context.getSource().sendSuccess(() -> Component.literal("Manned " + count + " posts"), true);
        return 1;
    }

    private static int garrisonDisband(CommandContext<CommandSourceStack> context)
    {
        var keep = nearest(context);
        if (keep == null)
            return 0;
        KeepGarrisons.disband(context.getSource().getLevel(), keep);
        context.getSource().sendSuccess(() -> Component.literal("The keep's garrison is gone; its posts are manned again as if new"), true);
        return 1;
    }

    private static int sortie(CommandContext<CommandSourceStack> context)
    {
        var keep = nearest(context);
        if (keep == null)
            return 0;
        var level = context.getSource().getLevel();
        int out = KeepSortieMarch.members(level, keep).size();
        long since = (level.getGameTime() - keep.lastSortie()) / 20;
        context.getSource().sendSuccess(() -> Component.literal(String.format(Locale.ROOT, "Sorties %s, reach %d; %d out, the last %d s ago",
                KeepSorties.sallies(keep.stage()) ? "sent" : "not yet sent", KeepSorties.reach(keep.stage()), out, since)), false);
        return 1;
    }

    private static int sortieNow(CommandContext<CommandSourceStack> context)
    {
        var keep = nearest(context);
        if (keep == null)
            return 0;
        if (keep.base() == KeepBreach.NO_BASE)
        {
            context.getSource().sendFailure(Component.literal("The keep's ground hasn't been loaded yet"));
            return 0;
        }
        var level = context.getSource().getLevel();
        var at = context.getSource().getPosition();
        var sortie = KeepSortieMarch.launch(level, keep, keep.plan(), new int[] { (int) Math.floor(at.x), (int) Math.floor(at.z) });
        context.getSource().sendSuccess(() -> Component.literal("A sortie of " + sortie.size() + " marches on you"), true);
        return 1;
    }

    private static int top(CommandContext<CommandSourceStack> context) throws CommandSyntaxException
    {
        var keep = nearest(context);
        if (keep == null)
            return 0;
        if (keep.base() == KeepBreach.NO_BASE)
        {
            context.getSource().sendFailure(Component.literal("The keep's ground hasn't been loaded yet"));
            return 0;
        }
        if (keep.raised() == 0)
        {
            context.getSource().sendFailure(Component.literal("The keep's tower hasn't risen yet"));
            return 0;
        }
        var chamber = keep.plan().chamber();
        var entity = context.getSource().getEntityOrException();
        entity.teleportTo(keep.x() + chamber[0] + 0.5, keep.base() + chamber[1], keep.z() + chamber[2] + 0.5);
        context.getSource().sendSuccess(() -> Component.literal("In the keep's top chamber, by its tear"), true);
        return 1;
    }

    private static int suture(CommandContext<CommandSourceStack> context)
    {
        var keep = nearest(context);
        if (keep == null)
            return 0;
        var level = context.getSource().getLevel();
        var hold = keep.hold();
        long now = level.getGameTime();
        String state = hold.isClosing() ? "closing for " + (now - hold.closingSince()) + " ticks"
                : hold.held(now) ? "held by " + KeepHolding.holders(level, keep).size()
                : hold.heldAt() == KeepHold.NEVER ? "never held" : "empty for " + hold.emptyFor(now) + " ticks";
        int standing = KeepHolding.wave(level, keep).size();
        context.getSource().sendSuccess(() -> Component.literal("Suture " + hold.paid() + "/" + KeepBalance.SUTURE_COST + ", " + state + ", " + hold.waves()
                + " waves sent, " + standing + " of them standing"), false);
        return hold.paid();
    }

    private static int suturePay(CommandContext<CommandSourceStack> context)
    {
        var keep = nearest(context);
        if (keep == null)
            return 0;
        int amount = IntegerArgumentType.getInteger(context, "amount");
        var level = context.getSource().getLevel();
        keep.hold().hold(level.getGameTime());
        keep.hold().force(amount);
        KeepState.get(level).changed();
        context.getSource().sendSuccess(() -> Component.literal("Suture paid to " + keep.hold().paid() + "/" + KeepBalance.SUTURE_COST), true);
        return 1;
    }

    private static int sutureUnwind(CommandContext<CommandSourceStack> context)
    {
        var keep = nearest(context);
        if (keep == null)
            return 0;
        if (!KeepHolding.holders(context.getSource().getLevel(), keep).isEmpty())
        {
            context.getSource().sendFailure(Component.literal("Someone holds the keep's chamber; its suture won't unwind while they stay"));
            return 0;
        }
        keep.hold().abandon(context.getSource().getLevel().getGameTime());
        context.getSource().sendSuccess(() -> Component.literal("The keep's chamber counts as long empty; its suture unwinds"), true);
        return 1;
    }

    private static int sutureWave(CommandContext<CommandSourceStack> context)
    {
        var keep = nearest(context);
        if (keep == null)
            return 0;
        if (keep.base() == KeepBreach.NO_BASE)
        {
            context.getSource().sendFailure(Component.literal("The keep's ground hasn't been loaded yet"));
            return 0;
        }
        var level = context.getSource().getLevel();
        var sent = KeepHolding.sendWave(level, keep, keep.hold().sendWave(level.getGameTime(), 0));
        KeepState.get(level).changed();
        context.getSource().sendSuccess(() -> Component.literal("A wave of " + sent.size() + " climbs the keep"), true);
        return sent.size();
    }

    private static int sutureClose(CommandContext<CommandSourceStack> context)
    {
        var keep = nearest(context);
        if (keep == null)
            return 0;
        keep.hold().force(KeepBalance.SUTURE_COST);
        KeepState.get(context.getSource().getLevel()).changed();
        context.getSource().sendSuccess(() -> Component.literal("The keep's suture is paid; it closes"), true);
        return 1;
    }

    private static int sortieRecall(CommandContext<CommandSourceStack> context)
    {
        var keep = nearest(context);
        if (keep == null)
            return 0;
        int recalled = KeepSortieMarch.recall(context.getSource().getLevel(), keep);
        context.getSource().sendSuccess(() -> Component.literal("Recalled " + recalled + " of the sortie"), true);
        return 1;
    }

    private static int outposts(CommandContext<CommandSourceStack> context)
    {
        var keep = nearest(context);
        if (keep == null)
            return 0;
        var level = context.getSource().getLevel();
        var keeps = KeepState.get(level);
        var held = keeps.outposts(keep.node());
        context.getSource().sendSuccess(() -> Component.literal("The keep holds " + held.size() + " outposts, " + KeepOutposts.standing(keeps, keep)
                + " feeding it; the next is due at " + String.format("%.1f", keep.nextOutpost()) + " minutes, its clock at " + String.format("%.1f", keep.progress())), false);
        for (var outpost : held)
        {
            String beacon = outpost.base() == KeepBreach.NO_BASE ? "unloaded" : level.getBlockState(KeepOutposts.beaconPos(outpost)).is(InvasionContent.OUTPOST_BEACON)
                    ? "its beacon lit" : "no beacon";
            context.getSource().sendSuccess(() -> Component.literal("  slot " + outpost.slot() + " at " + outpost.x() + ", " + outpost.z() + ": "
                    + outpost.raised() + "/" + outpost.plan().pieces().size() + " risen, " + beacon), false);
        }
        return held.size();
    }

    private static int outpostPlant(CommandContext<CommandSourceStack> context, boolean risen)
    {
        var keep = nearest(context);
        if (keep == null)
            return 0;
        var level = context.getSource().getLevel();
        var outpost = KeepOutposts.plant(level, keep);
        if (outpost == null)
        {
            context.getSource().sendFailure(Component.literal("Every outpost slot of this keep is taken"));
            return 0;
        }
        if (risen)
        {
            level.getChunk(outpost.x() >> 4, outpost.z() >> 4);
            KeepRising.raiseAll(level, outpost);
        }
        context.getSource().sendSuccess(() -> Component.literal("Planted an outpost at " + outpost.x() + ", " + outpost.z() + (risen ? ", risen" : "")), true);
        return 1;
    }

    private static int outpostFall(CommandContext<CommandSourceStack> context)
    {
        var outpost = nearestOutpost(context);
        if (outpost == null)
            return 0;
        KeepOutposts.fall(context.getSource().getLevel(), outpost);
        context.getSource().sendSuccess(() -> Component.literal("The outpost at " + outpost.x() + ", " + outpost.z() + " falls"), true);
        return 1;
    }

    private static int outpostTop(CommandContext<CommandSourceStack> context) throws CommandSyntaxException
    {
        var outpost = nearestOutpost(context);
        if (outpost == null)
            return 0;
        if (outpost.base() == KeepBreach.NO_BASE)
        {
            context.getSource().sendFailure(Component.literal("The outpost's ground hasn't been loaded yet"));
            return 0;
        }
        var beacon = KeepOutposts.beaconPos(outpost);
        if (!overworld(context).getBlockState(beacon).is(InvasionContent.OUTPOST_BEACON))
        {
            context.getSource().sendFailure(Component.literal("The outpost's tower hasn't risen yet"));
            return 0;
        }
        context.getSource().getEntityOrException().teleportTo(beacon.getX() - 1.5, beacon.getY(), beacon.getZ() + 0.5);
        context.getSource().sendSuccess(() -> Component.literal("On the outpost's roof, by its beacon"), true);
        return 1;
    }

    private static int apostle(CommandContext<CommandSourceStack> context)
    {
        var keep = nearest(context);
        if (keep == null)
            return 0;
        var level = context.getSource().getLevel();
        var apostle = KeepApostles.apostleOf(level, keep);
        long wait = keep.apostle().nextAt() - level.getGameTime();
        String standing = apostle == null
                ? "No Apostle stands" + (KeepApostles.courtRisen(keep) ? "" : ", its hall not yet risen") + (wait > 0 ? ", the next in " + wait + " ticks" : "")
                : "The Apostle stands at " + apostle.blockPosition().toShortString() + ", " + (int) apostle.getHealth() + "/" + (int) apostle.getMaxHealth()
                        + ", parts " + apostle.parts() + ", face " + apostle.face();
        int busy = KeepApostles.busy(keep);
        context.getSource().sendSuccess(() -> Component.literal(standing + "; " + KeepApostles.illusions(keep) + " illusions, hall units turned "
                + Integer.toBinaryString(busy) + " of " + HallUnmaking.of(keep.plan()).units().size()), false);
        return apostle == null ? 0 : 1;
    }

    private static int apostleHall(CommandContext<CommandSourceStack> context) throws CommandSyntaxException
    {
        var keep = nearest(context);
        if (keep == null)
            return 0;
        if (keep.base() == KeepBreach.NO_BASE)
        {
            context.getSource().sendFailure(Component.literal("The keep's ground hasn't been loaded yet"));
            return 0;
        }
        var spot = KeepApostles.hallSpots(keep).getFirst();
        context.getSource().getEntityOrException().teleportTo(spot.x, spot.y, spot.z);
        context.getSource().sendSuccess(() -> Component.literal("In the keep's top hall, where the Apostle keeps"), true);
        return 1;
    }

    private static int apostleManifest(CommandContext<CommandSourceStack> context)
    {
        var keep = nearest(context);
        if (keep == null)
            return 0;
        if (keep.base() == KeepBreach.NO_BASE)
        {
            context.getSource().sendFailure(Component.literal("The keep's ground hasn't been loaded yet"));
            return 0;
        }
        var apostle = KeepApostles.manifest(context.getSource().getLevel(), keep, context.getSource().getEntity());
        if (apostle == null)
        {
            context.getSource().sendFailure(Component.literal("The Apostle couldn't manifest"));
            return 0;
        }
        context.getSource().sendSuccess(() -> Component.literal("The Apostle manifests at " + apostle.blockPosition().toShortString()), true);
        return 1;
    }

    private static int apostleCourt(CommandContext<CommandSourceStack> context)
    {
        var keep = nearest(context);
        if (keep == null)
            return 0;
        int cast = KeepApostles.courtNow(context.getSource().getLevel(), keep);
        if (cast < 0)
        {
            context.getSource().sendFailure(Component.literal("No Apostle stands"));
            return 0;
        }
        context.getSource().sendSuccess(() -> Component.literal("The Apostle holds its false court: " + cast + " illusions"), true);
        return cast;
    }

    private static int apostleUnmake(CommandContext<CommandSourceStack> context, int unit)
    {
        var keep = nearest(context);
        if (keep == null)
            return 0;
        var level = context.getSource().getLevel();
        boolean turned = unit < 0 ? KeepApostles.unmakeOne(level, keep, KeepApostles.apostleOf(level, keep)) : KeepApostles.turn(level, keep, unit);
        if (!turned)
        {
            context.getSource().sendFailure(Component.literal(unit < 0 ? "No part of the hall can turn now" : "That unit is turning or turned, or isn't one"));
            return 0;
        }
        context.getSource().sendSuccess(() -> Component.literal("Part of the hall turns: " + Integer.toBinaryString(KeepApostles.busy(keep))), true);
        return 1;
    }

    private static int apostleFoldBack(CommandContext<CommandSourceStack> context)
    {
        var keep = nearest(context);
        if (keep == null)
            return 0;
        int started = KeepApostles.foldBack(context.getSource().getLevel(), keep);
        if (started == 0)
        {
            context.getSource().sendFailure(Component.literal("Nothing of the hall stands turned to fold back"));
            return 0;
        }
        context.getSource().sendSuccess(() -> Component.literal(started + " of the hall's units fold back"), true);
        return started;
    }

    private static int apostleFervour(CommandContext<CommandSourceStack> context)
    {
        var keep = nearest(context);
        if (keep == null)
            return 0;
        if (!KeepApostles.sermonNow(context.getSource().getLevel(), keep))
        {
            context.getSource().sendFailure(Component.literal("No Apostle stands"));
            return 0;
        }
        context.getSource().sendSuccess(() -> Component.literal("The Apostle preaches; the Fallen near it burn"), true);
        return 1;
    }

    private static int apostleSlay(CommandContext<CommandSourceStack> context)
    {
        var keep = nearest(context);
        if (keep == null)
            return 0;
        var level = context.getSource().getLevel();
        var apostle = KeepApostles.apostleOf(level, keep);
        if (apostle == null)
        {
            context.getSource().sendFailure(Component.literal("No Apostle stands"));
            return 0;
        }
        var source = context.getSource().getPlayer() != null ? level.damageSources().playerAttack(context.getSource().getPlayer()) : level.damageSources().genericKill();
        apostle.hurtServer(level, source, Float.MAX_VALUE);
        if (apostle.isAlive())
            apostle.kill(level);
        context.getSource().sendSuccess(() -> Component.literal("The Apostle falls"), true);
        return 1;
    }

    private static int apostleReset(CommandContext<CommandSourceStack> context)
    {
        var keep = nearest(context);
        if (keep == null)
            return 0;
        KeepApostles.reset(context.getSource().getLevel(), keep);
        context.getSource().sendSuccess(() -> Component.literal("The keep's next Apostle may manifest at once"), true);
        return 1;
    }

    private static @Nullable KeepBreach nearestOutpost(CommandContext<CommandSourceStack> context)
    {
        var level = overworld(context);
        if (level == null)
            return null;
        var position = context.getSource().getPosition();
        var outpost = KeepState.get(level).sites().stream().filter(KeepBreach::isOutpost)
                .min(java.util.Comparator.comparingDouble(each -> Math.pow(each.x() + 0.5 - position.x, 2) + Math.pow(each.z() + 0.5 - position.z, 2)));
        if (outpost.isEmpty())
            context.getSource().sendFailure(Component.literal("No outpost stands"));
        return outpost.orElse(null);
    }

    private static @Nullable KeepBreach nearest(CommandContext<CommandSourceStack> context)
    {
        var level = overworld(context);
        if (level == null)
            return null;
        var position = context.getSource().getPosition();
        var keep = Keeps.nearest(level, position.x, position.z);
        if (keep.isEmpty())
            context.getSource().sendFailure(Component.literal("No keep stands"));
        return keep.orElse(null);
    }

    private static @Nullable ServerLevel overworld(CommandContext<CommandSourceStack> context)
    {
        var level = context.getSource().getLevel();
        if (level.dimension() != Level.OVERWORLD)
        {
            context.getSource().sendFailure(Component.literal("Keeps only rise in the overworld"));
            return null;
        }
        return level;
    }
}
