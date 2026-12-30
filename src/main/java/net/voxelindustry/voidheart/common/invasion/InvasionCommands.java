package net.voxelindustry.voidheart.common.invasion;

import com.mojang.brigadier.arguments.DoubleArgumentType;
import com.mojang.brigadier.arguments.IntegerArgumentType;
import com.mojang.brigadier.builder.LiteralArgumentBuilder;
import com.mojang.brigadier.context.CommandContext;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.core.BlockPos;
import net.minecraft.util.Util;
import net.minecraft.world.level.block.Block;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.Level;
import net.voxelindustry.voidheart.common.invasion.keep.KeepCommands;
import net.voxelindustry.voidheart.common.invasion.overgrowth.OvergrowthCommands;
import net.voxelindustry.voidheart.common.ley.LeyLattice;
import org.jspecify.annotations.Nullable;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

import static net.minecraft.commands.Commands.argument;
import static net.minecraft.commands.Commands.literal;

/**
 * /voidheart invasion break|where|tp|mass &lt;amount&gt;|grow|stage gathering|call|descent|harvest|valve burst [all]|harvest [jump <radius>]|descent skip <seconds>|dock|spore [anywhere]|artery [grow|cut]|gorger [full|spin]|lamprey [full]|coast|roe [percent]|skate|cocoon [percent [spreader]]|spreader|nexus [grow]|tentacles|pustules [ripe]|
 * breaking on|off|ribs break [all]|suture [percent]|close|scar [heal]|refit [legacy]|reset|delete [all], for review:
 * they break a node at once, skip the gorgers' grazing and the slow growth, set the nearest breach's mass to where a stage of the harvest starts,
 * burst its tentacle's next valve or every one, report its harvest or jump its front out, move its tentacle's descent on or dock it at once, drop a clump of spores from the nearest breach on the caller's column or anywhere under its overcast, report its arteries, grow them whole at once
 * or cut the one nearest the caller, send out a gorger that spins a cocoon or a lamprey out of the throat, tell
 * where a breach over water sends its gorgers ashore, hang roe grown so far under the raft nearest the caller or let a skate out at them, lay a cocoon
 * grown so far where the
 * caller stands, bud pus clusters on the veins round the caller and ripen them, hold off or let Breached nodes break, break the rib nearest the caller
 * or every rib, pay a share of the suture, close a breach as if sutured, show or heal the nearest node's scar, refit the nearest breach for water now or
 * lay it back as one made before breaches knew of water, take a breach away again, and delete the
 * nearest invasion or every one, with all it grew and every creature of it.
 */
public final class InvasionCommands
{
    private static final int PUSTULE_REACH = 12;
    private static final int PUSTULE_BUDS  = 16;

    private InvasionCommands()
    {
    }

    public static void register(LiteralArgumentBuilder<CommandSourceStack> builder)
    {
        builder.then(literal("invasion")
                .then(literal("break").executes(InvasionCommands::breakNearest))
                .then(KeepCommands.keep())
                .then(OvergrowthCommands.overgrowth())
                .then(literal("where").executes(InvasionCommands::where))
                .then(literal("tp").executes(InvasionCommands::teleport))
                .then(literal("mass").then(argument("amount", DoubleArgumentType.doubleArg()).executes(InvasionCommands::mass)))
                .then(literal("grow").executes(InvasionCommands::grow))
                .then(literal("stage")
                        .then(literal("gathering").executes(context -> stage(context, HarvestStage.GATHERING)))
                        .then(literal("call").executes(context -> stage(context, HarvestStage.CALL)))
                        .then(literal("descent").executes(context -> stage(context, HarvestStage.DESCENT)))
                        .then(literal("harvest").executes(context -> stage(context, HarvestStage.HARVEST))))
                .then(literal("gorger").executes(context -> gorger(context, false, false))
                        .then(literal("full").executes(context -> gorger(context, true, false)))
                        .then(literal("spin").executes(context -> gorger(context, true, true))))
                .then(literal("lamprey").executes(context -> lamprey(context, false))
                        .then(literal("full").executes(context -> lamprey(context, true))))
                .then(literal("coast").executes(InvasionCommands::coast))
                .then(literal("roe").executes(context -> roe(context, 0))
                        .then(argument("percent", IntegerArgumentType.integer(0, 100))
                                .executes(context -> roe(context, IntegerArgumentType.getInteger(context, "percent")))))
                .then(literal("skate").executes(InvasionCommands::skate))
                .then(literal("tentacles").executes(InvasionCommands::tentacles))
                .then(literal("cocoon").executes(context -> cocoon(context, 0, false))
                        .then(argument("percent", IntegerArgumentType.integer(0, 100))
                                .executes(context -> cocoon(context, IntegerArgumentType.getInteger(context, "percent"), false))
                                .then(literal("spreader").executes(context -> cocoon(context, IntegerArgumentType.getInteger(context, "percent"), true)))))
                .then(literal("spreader").executes(InvasionCommands::spreader))
                .then(literal("valve").then(literal("burst").executes(context -> burstValves(context, false))
                        .then(literal("all").executes(context -> burstValves(context, true)))))
                .then(literal("tear").then(literal("close").executes(InvasionCommands::closeTear)))
                .then(literal("harvest").executes(InvasionCommands::harvestReport)
                        .then(literal("jump").then(argument("radius", IntegerArgumentType.integer(0, 4096))
                                .executes(context -> harvestJump(context, IntegerArgumentType.getInteger(context, "radius"))))))
                .then(literal("descent")
                        .then(literal("skip").then(argument("seconds", IntegerArgumentType.integer(0))
                                .executes(context -> descent(context, IntegerArgumentType.getInteger(context, "seconds"), false))))
                        .then(literal("dock").executes(context -> descent(context, 0, true))))
                .then(literal("spore").executes(context -> spore(context, true))
                        .then(literal("anywhere").executes(context -> spore(context, false))))
                .then(literal("artery").executes(InvasionCommands::arteryReport)
                        .then(literal("grow").executes(InvasionCommands::arteryGrow))
                        .then(literal("cut").executes(InvasionCommands::arteryCut)))
                .then(literal("nexus").executes(context -> nexus(context, false))
                        .then(literal("grow").executes(context -> nexus(context, true))))
                .then(literal("pustules").executes(context -> pustules(context, false))
                        .then(literal("ripe").executes(context -> pustules(context, true))))
                .then(literal("breaking")
                        .then(literal("on").executes(context -> breaking(context, true)))
                        .then(literal("off").executes(context -> breaking(context, false))))
                .then(literal("ribs").then(literal("break").executes(context -> breakRibs(context, false))
                        .then(literal("all").executes(context -> breakRibs(context, true)))))
                .then(literal("suture").executes(context -> suture(context, 100))
                        .then(argument("percent", IntegerArgumentType.integer(0, 100))
                                .executes(context -> suture(context, IntegerArgumentType.getInteger(context, "percent")))))
                .then(literal("close").executes(InvasionCommands::close))
                .then(literal("scar").executes(context -> scar(context, false))
                        .then(literal("heal").executes(context -> scar(context, true))))
                .then(literal("refit").executes(InvasionCommands::refit)
                        .then(literal("legacy").executes(InvasionCommands::unfit)))
                .then(net.voxelindustry.voidheart.common.invasion.worm.WormCommands.tree())
                .then(literal("reset").executes(InvasionCommands::reset))
                .then(literal("delete").executes(context -> delete(context, false))
                        .then(literal("all").executes(context -> delete(context, true)))));
    }

    private static @Nullable ServerLevel overworld(CommandContext<CommandSourceStack> context)
    {
        var level = context.getSource().getLevel();
        if (level.dimension() != Level.OVERWORLD)
        {
            context.getSource().sendFailure(Component.literal("Breaches only open in the overworld"));
            return null;
        }
        return level;
    }

    private static @Nullable Breach nearest(CommandContext<CommandSourceStack> context, ServerLevel level)
    {
        var position = context.getSource().getPosition();
        var breach = Breaches.nearest(level, position.x, position.z);
        if (breach == null)
            context.getSource().sendFailure(Component.literal("No breach is open"));
        return breach;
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
        var breach = Breaches.breakNode(level, node.get().id());
        if (breach == null)
        {
            context.getSource().sendFailure(Component.literal("The nearest node is already broken"));
            return 0;
        }
        context.getSource().sendSuccess(() -> Component.literal("Broke the node at " + breach.x() + ", " + breach.z()
                + (breach.isFormed() ? ", its tear open at " + breach.core().toShortString() : ", its tear opens when its ground loads")), true);
        return 1;
    }

    private static int where(CommandContext<CommandSourceStack> context)
    {
        var level = overworld(context);
        if (level == null)
            return 0;
        var state = BreachState.get(level);
        if (state.isEmpty())
        {
            context.getSource().sendSuccess(() -> Component.literal("No breach is open"), false);
            return 0;
        }
        var position = context.getSource().getPosition();
        for (var breach : state.all())
        {
            double distance = Math.sqrt((breach.x() - position.x) * (breach.x() - position.x) + (breach.z() - position.z) * (breach.z() - position.z));
            context.getSource().sendSuccess(() -> Component.literal(String.format(Locale.ROOT,
                    "%s at %d, %s, %d (%.0f blocks): %s, mass %.1f%s, ribs %d/%d (at most %d, %d broken), reach %d, %d columns taken, suture %d/%d%s, %s",
                    breach.isFormed() ? "Breach" : "Unformed breach", breach.x(), breach.isFormed() ? String.valueOf(breach.y()) : "?", breach.z(),
                    distance, breach.stage().name().toLowerCase(Locale.ROOT), breach.mass(),
                    breach.stage().massToNext(breach.mass()) > 0 ? String.format(Locale.ROOT, " (%.0f to the next stage)", breach.stage().massToNext(breach.mass())) : "",
                    breach.ribs(), BreachGrowth.ribsDue(breach.mass()), breach.siege().maxRibs(),
                    BreachClosing.broken(breach.ribs(), breach.siege().brokenMask()), BreachGrowth.reach(breach.ribs()), breach.front(),
                    breach.siege().paid(), breach.sutureCost(), breach.siege().isClosing() ? ", drawing shut" : "",
                    breach.isFitted() ? Math.round(breach.wetShare() * 100) + "% of its land wet" : "not yet refitted for water")), false);
        }
        return state.all().size();
    }

    /**
     * Stands the caller in front of the nearest tear, facing it.
     */
    private static int teleport(CommandContext<CommandSourceStack> context)
    {
        var level = overworld(context);
        if (level == null)
            return 0;
        var breach = nearest(context, level);
        if (breach == null)
            return 0;
        if (!breach.isFormed())
        {
            Breaches.form(level, breach);
        }
        var player = context.getSource().getPlayer();
        if (player == null)
            return 0;
        float yaw = breach.yaw();
        double facingX = -Math.sin(Math.toRadians(yaw)), facingZ = Math.cos(Math.toRadians(yaw));
        double x = breach.x() + 0.5 + facingX * 12, z = breach.z() + 0.5 + facingZ * 12;
        int y = level.getHeight(net.minecraft.world.level.levelgen.Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, (int) Math.floor(x), (int) Math.floor(z));
        float lookYaw = (float) Math.toDegrees(Math.atan2(facingX, -facingZ));
        player.teleportTo(level, x, y, z, java.util.Set.of(), lookYaw, 5, true);
        return 1;
    }

    private static int mass(CommandContext<CommandSourceStack> context)
    {
        var level = overworld(context);
        if (level == null)
            return 0;
        var breach = nearest(context, level);
        if (breach == null)
            return 0;
        breach.addMass(DoubleArgumentType.getDouble(context, "amount"));
        BreachState.get(level).changed();
        context.getSource().sendSuccess(() -> Component.literal(String.format(Locale.ROOT, "The breach holds %.1f mass, %d ribs paid for",
                breach.mass(), BreachGrowth.ribsDue(breach.mass()))), true);
        return 1;
    }

    private static int grow(CommandContext<CommandSourceStack> context)
    {
        var level = overworld(context);
        if (level == null)
            return 0;
        var breach = nearest(context, level);
        if (breach == null)
            return 0;
        if (!breach.isFormed() || !(level.getBlockEntity(breach.core()) instanceof BreachCoreTile core))
        {
            context.getSource().sendFailure(Component.literal("The breach's tear isn't loaded"));
            return 0;
        }
        core.hurry();
        context.getSource().sendSuccess(() -> Component.literal("The breach grows all it is due at once"), true);
        return 1;
    }

    /**
     * Sets the nearest breach's mass to where a stage starts, growing every rib it may if its tear is loaded, and tells the clients at once.
     */
    private static int stage(CommandContext<CommandSourceStack> context, HarvestStage stage)
    {
        var level = overworld(context);
        if (level == null)
            return 0;
        var breach = nearest(context, level);
        if (breach == null)
            return 0;
        int lastRib = InvasionBalance.RIB_MASS[breach.siege().maxRibs() - 1];
        breach.setMass(Math.max(lastRib, stage.fromMass()));
        // The harvest waits for the tentacle to dock: it docks at once
        if (stage == HarvestStage.HARVEST && !breach.isDocked())
            BreachDescent.dockNow(breach, level.getGameTime());
        BreachState.get(level).changed();
        boolean grown = breach.ribs() >= breach.siege().maxRibs();
        // Its spire too for the harvest, which halts while no spire stands whole to hold the tentacle
        if ((!grown || stage == HarvestStage.HARVEST) && breach.isFormed() && level.getBlockEntity(breach.core()) instanceof BreachCoreTile core)
        {
            core.hurry();
            grown = true;
        }
        BreachSkies.tick(level);
        boolean ribsGrown = grown;
        context.getSource().sendSuccess(() -> Component.literal(String.format(Locale.ROOT, "The breach holds %.0f mass, enough for the %s%s",
                breach.mass(), stage.name().toLowerCase(Locale.ROOT),
                ribsGrown ? "" : "; its ribs grow when its tear next loads")), true);
        return 1;
    }

    /**
     * Breaks the standing rib whose root lies nearest the caller, or every standing rib, those only partly risen or regrown included.
     */
    private static int breakRibs(CommandContext<CommandSourceStack> context, boolean all)
    {
        var level = overworld(context);
        if (level == null)
            return 0;
        var breach = nearest(context, level);
        if (breach == null)
            return 0;
        if (!breach.isFormed())
        {
            context.getSource().sendFailure(Component.literal("The breach's tear isn't open yet"));
            return 0;
        }
        var position = context.getSource().getPosition();
        var core = breach.core();
        int broken = 0;
        int nearest = -1;
        double nearestDistance = Double.MAX_VALUE;
        for (int rib = 0; rib < BreachRibs.mayStand(breach); rib++)
        {
            if (!BreachRibs.stands(level, breach, rib))
                continue;
            if (all)
            {
                BreachRibs.collapse(level, breach, rib);
                broken++;
                continue;
            }
            var root = BreachShapes.rib(breach, rib).getFirst();
            double distance = position.distanceToSqr(core.getX() + root.dx() + 0.5, core.getY() + root.dy() + 0.5, core.getZ() + root.dz() + 0.5);
            if (distance < nearestDistance)
            {
                nearestDistance = distance;
                nearest = rib;
            }
        }
        if (nearest >= 0)
        {
            BreachRibs.collapse(level, breach, nearest);
            broken++;
        }
        if (broken == 0)
        {
            context.getSource().sendFailure(Component.literal("No rib of the breach stands"));
            return 0;
        }
        int count = broken;
        context.getSource().sendSuccess(() -> Component.literal("Broke " + count + " rib" + (count == 1 ? "" : "s") + ", "
                + breach.ribsUnbroken() + " of " + breach.ribs() + " still stand"), true);
        return count;
    }

    /**
     * Pays a share of the nearest breach's suture, as a relay of Contravoid would.
     */
    private static int suture(CommandContext<CommandSourceStack> context, int percent)
    {
        var level = overworld(context);
        if (level == null)
            return 0;
        var breach = nearest(context, level);
        if (breach == null)
            return 0;
        if (!breach.isFormed() || !(level.getBlockEntity(breach.core()) instanceof BreachCoreTile core))
        {
            context.getSource().sendFailure(Component.literal("The breach's tear isn't loaded"));
            return 0;
        }
        int paid = core.pay((int) Math.ceil(breach.sutureCost() * percent / 100D));
        context.getSource().sendSuccess(() -> Component.literal("Paid " + paid + " Contravoid, " + breach.siege().paid() + " of " + breach.sutureCost()
                + (BreachClosing.allDown(breach.ribs(), breach.siege().brokenMask()) ? "" : ", though " + breach.ribsUnbroken() + " ribs still stand")), true);
        return 1;
    }

    private static int close(CommandContext<CommandSourceStack> context)
    {
        var level = overworld(context);
        if (level == null)
            return 0;
        var breach = nearest(context, level);
        if (breach == null)
            return 0;
        Breaches.close(level, breach.node());
        context.getSource().sendSuccess(() -> Component.literal("Closed the breach at " + breach.x() + ", " + breach.z() + ", its flesh dying back"), true);
        return 1;
    }

    /**
     * Tells of the scar on the node nearest the caller, or heals it.
     */
    private static int scar(CommandContext<CommandSourceStack> context, boolean heal)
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
        var state = BreachState.get(level);
        var scar = state.scar(node.get().id());
        if (scar == null)
        {
            context.getSource().sendSuccess(() -> Component.literal("The node at " + node.get().x() + ", " + node.get().z() + " bears no scar"), false);
            return 0;
        }
        if (heal)
        {
            state.heal(node.get().id());
            context.getSource().sendSuccess(() -> Component.literal("Healed the scar on the node at " + node.get().x() + ", " + node.get().z()), true);
            return 1;
        }
        context.getSource().sendSuccess(() -> Component.literal(String.format(Locale.ROOT,
                "The node at %d, %d was closed %d time%s: its taint heals no lower than %.0f, it keeps %.0f%% of its flow, and broken again it starts with %.0f mass and grows at most %d ribs",
                node.get().x(), node.get().z(), scar.closes(), scar.closes() == 1 ? "" : "s", InvasionBalance.SCAR_TAINT_FLOOR, InvasionBalance.SCAR_FLOW * 100,
                BreachClosing.rebreakMass(scar.mass()), BreachClosing.rebreakRibs(scar.ribs()))), false);
        return 1;
    }

    private static int gorger(CommandContext<CommandSourceStack> context, boolean full, boolean spin)
    {
        var level = overworld(context);
        if (level == null)
            return 0;
        var breach = nearest(context, level);
        if (breach == null || !breach.isFormed())
            return 0;
        var gorger = Gorgers.sendOut(level, breach);
        if (gorger == null)
            return 0;
        if (spin)
            gorger.spinWhenFull();
        if (full)
            gorger.eat(InvasionBalance.GORGER_CAPACITY);
        context.getSource().sendSuccess(() -> Component.literal(spin ? "A gorger came out of the tear to spin a cocoon" : "A gorger came out of the tear"), true);
        return 1;
    }

    /**
     * A lamprey out of the nearest breach's throat, full at once if asked, so it swims back to burst.
     */
    private static int lamprey(CommandContext<CommandSourceStack> context, boolean full)
    {
        var level = overworld(context);
        if (level == null)
            return 0;
        var breach = nearest(context, level);
        if (breach == null || !breach.isFormed())
            return 0;
        var lamprey = Gorgers.sendOutLamprey(level, breach);
        if (lamprey == null)
        {
            context.getSource().sendFailure(Component.literal("No water lies under the breach's throat"));
            return 0;
        }
        if (full)
            lamprey.fill();
        context.getSource().sendSuccess(() -> Component.literal("A lamprey came out of the throat"), true);
        return 1;
    }

    /**
     * Where the nearest breach's raiding gorgers swim ashore, and how its feeders are shared between the land and the sea.
     */
    private static int coast(CommandContext<CommandSourceStack> context)
    {
        var level = overworld(context);
        if (level == null)
            return 0;
        var breach = nearest(context, level);
        if (breach == null || !breach.isFormed())
            return 0;
        var landings = BreachCoasts.landings(level, breach);
        var split = FeederSplit.of(BreachGrowth.gorgerCap(breach.ribs()), breach.wetShare());
        var nearest = landings.isEmpty() ? "none" : landings.stream().limit(3)
                .map(landing -> String.format(Locale.ROOT, "%d, %d (%.0f blocks)", landing.x(), landing.z(), landing.distance())).toList().toString();
        context.getSource().sendSuccess(() -> Component.literal(String.format(Locale.ROOT,
                "%d%% of its land wet: %d gorgers and %d lampreys at most; %d landings, nearest %s", Math.round(Math.max(0, breach.wetShare()) * 100),
                split.gorgers(), split.lampreys(), landings.size(), nearest)), false);
        return landings.size();
    }

    /**
     * Roe grown so far, hung under the raft or from the tether nearest the caller.
     */
    private static int roe(CommandContext<CommandSourceStack> context, int percent)
    {
        var level = overworld(context);
        if (level == null)
            return 0;
        var breach = nearest(context, level);
        if (breach == null)
            return 0;
        var center = BlockPos.containing(context.getSource().getPosition());
        BlockPos spot = null;
        net.minecraft.core.Direction cling = null;
        double best = Double.MAX_VALUE;
        for (var pos : BlockPos.betweenClosed(center.offset(-8, -8, -8), center.offset(8, 4, 8)))
        {
            if (!BreachTethers.isWater(level.getBlockState(pos)) || pos.distSqr(center) >= best)
                continue;
            net.minecraft.core.Direction found = level.getBlockState(pos.above()).is(InvasionContent.BREACH_BLOAT) ? net.minecraft.core.Direction.UP : null;
            for (var side : net.minecraft.core.Direction.Plane.HORIZONTAL)
                if (found == null && level.getBlockState(pos.relative(side)).is(InvasionContent.RIB_SINEW))
                    found = side;
            if (found == null)
                continue;
            best = pos.distSqr(center);
            spot = pos.immutable();
            cling = found;
        }
        if (spot == null)
        {
            context.getSource().sendFailure(Component.literal("No raft or tether over water near"));
            return 0;
        }
        var roe = BreachCocoon.layRoe(level, net.minecraft.world.phys.Vec3.atCenterOf(spot), context.getSource().getRotation().y, breach.node(), percent / 100F, cling);
        if (roe == null)
            return 0;
        var at = spot;
        context.getSource().sendSuccess(() -> Component.literal("Roe " + percent + "% grown at " + at.toShortString()), true);
        return 1;
    }

    /**
     * A skate let out where the caller stands, turned on them.
     */
    private static int skate(CommandContext<CommandSourceStack> context)
    {
        var level = overworld(context);
        if (level == null)
            return 0;
        var skate = InvasionContent.SKATE.create(level, net.minecraft.world.entity.EntitySpawnReason.COMMAND);
        if (skate == null)
            return 0;
        var at = context.getSource().getPosition();
        skate.snapTo(at.x, at.y, at.z, context.getSource().getRotation().y, 0);
        skate.finalizeSpawn(level, level.getCurrentDifficultyAt(BlockPos.containing(at)), net.minecraft.world.entity.EntitySpawnReason.COMMAND, null);
        if (context.getSource().getEntity() instanceof net.minecraft.world.entity.player.Player player && !player.isCreative())
            skate.setTarget(player);
        level.addFreshEntity(skate);
        context.getSource().sendSuccess(() -> Component.literal("A skate"), true);
        return 1;
    }

    /**
     * Raises every bile tentacle the nearest breach's pools hold, now.
     */
    private static int tentacles(CommandContext<CommandSourceStack> context)
    {
        var level = overworld(context);
        if (level == null)
            return 0;
        var breach = nearest(context, level);
        if (breach == null || !breach.isFormed() || !(level.getBlockEntity(breach.core()) instanceof BreachCoreTile core))
            return 0;
        int risen = core.raiseBileTentacles(level);
        context.getSource().sendSuccess(() -> Component.literal(risen + " bile tentacles rose"), true);
        return risen;
    }

    /**
     * A spreader where the caller stands, sent toward the untainted land nearest out from its breach the way the caller faces.
     */
    private static int spreader(CommandContext<CommandSourceStack> context)
    {
        var level = overworld(context);
        if (level == null)
            return 0;
        var breach = nearest(context, level);
        if (breach == null)
            return 0;
        var spreader = Spreader.release(level, context.getSource().getPosition(), breach.node());
        if (spreader == null)
            return 0;
        context.getSource().sendSuccess(() -> Component.literal("A spreader rose"), true);
        return 1;
    }

    /**
     * A nexus planted in the ground under the caller for the nearest breach, or with grow, the nearest nexus spreads all it will at once.
     */
    private static int nexus(CommandContext<CommandSourceStack> context, boolean grow)
    {
        var level = overworld(context);
        if (level == null)
            return 0;
        var at = BlockPos.containing(context.getSource().getPosition());
        if (grow)
        {
            InfestationState.Infestation closest = null;
            for (var infestation : InfestationState.get(level).all())
                if (closest == null || infestation.nexus().distSqr(at) < closest.nexus().distSqr(at))
                    closest = infestation;
            if (closest == null || !(level.getBlockEntity(closest.nexus()) instanceof FleshNexusTile nexus))
            {
                context.getSource().sendFailure(Component.literal("No nexus stands"));
                return 0;
            }
            nexus.hurry();
            context.getSource().sendSuccess(() -> Component.literal("The nexus spreads all it will at once"), true);
            return 1;
        }
        var breach = nearest(context, level);
        if (breach == null)
            return 0;
        if (!Infestations.plant(level, at.below(), breach.node()))
        {
            context.getSource().sendFailure(Component.literal("No nexus could take root there"));
            return 0;
        }
        context.getSource().sendSuccess(() -> Component.literal("A nexus took root"), true);
        return 1;
    }

    /**
     * Each of the nearest breach's infestations: how much of its artery is laid and whether it is cut.
     */
    private static int arteryReport(CommandContext<CommandSourceStack> context)
    {
        var level = overworld(context);
        if (level == null)
            return 0;
        var breach = nearest(context, level);
        if (breach == null)
            return 0;
        int count = 0;
        for (var infestation : InfestationState.get(level).all())
        {
            if (infestation.node() != breach.node())
                continue;
            count++;
            int length = Arteries.path(breach, infestation).size();
            context.getSource().sendSuccess(() -> Component.literal(String.format(Locale.ROOT, "Nexus at %s: artery %d/%d%s",
                    infestation.nexus().toShortString(), infestation.artery(), length,
                    infestation.isCut() ? ", cut " + (level.getGameTime() - infestation.cutAt()) / 20 + " s ago" : "")), false);
        }
        if (count == 0)
            context.getSource().sendSuccess(() -> Component.literal("The breach holds no infestation"), false);
        else if (!breach.stage().atLeast(HarvestStage.GATHERING))
            context.getSource().sendSuccess(() -> Component.literal("It runs no arteries before the gathering"), false);
        return count;
    }

    private static int burstValves(CommandContext<CommandSourceStack> context, boolean all)
    {
        var level = overworld(context);
        if (level == null)
            return 0;
        var breach = nearest(context, level);
        if (breach == null)
            return 0;
        if (!breach.isDocked() || breach.isSevered())
        {
            context.getSource().sendFailure(Component.literal("Its tentacle isn't docked"));
            return 0;
        }
        int burst = 0;
        for (var valve : level.getEntities(InvasionContent.TENTACLE_VALVE, valve -> valve.isAlive() && valve.node() == breach.node()))
        {
            valve.hurtServer(level, level.damageSources().genericKill(), Float.MAX_VALUE);
            burst++;
            if (!all)
                break;
        }
        int done = burst;
        context.getSource().sendSuccess(() -> Component.literal(done == 0 ? "No valve hangs loaded" : "Burst " + done + " valves"
                + (breach.isSevered() ? ", and its tentacle tore loose" : "")), true);
        return done;
    }

    /**
     * Beams the nearest breach's sky tear shut at once, as a cannon would over a minute, rewarding whoever is near.
     */
    private static int closeTear(CommandContext<CommandSourceStack> context)
    {
        var level = overworld(context);
        if (level == null)
            return 0;
        var breach = nearest(context, level);
        if (breach == null)
            return 0;
        if (!breach.holdsSkyTearOpen())
        {
            context.getSource().sendFailure(Component.literal("No sky tear hangs open over it"));
            return 0;
        }
        if (breach.hangsTentacle())
        {
            context.getSource().sendFailure(Component.literal("A tentacle hangs from it: sever it first"));
            return 0;
        }
        breach.beamTear(InvasionBalance.TEAR_CLOSE_TICKS);
        BreachState.get(level).changed();
        BreachRewards.tearClosed(level, breach);
        BreachSkies.syncNow(level);
        context.getSource().sendSuccess(() -> Component.literal("Beamed its sky tear shut"), true);
        return 1;
    }

    private static int harvestReport(CommandContext<CommandSourceStack> context)
    {
        var level = overworld(context);
        if (level == null)
            return 0;
        var breach = nearest(context, level);
        if (breach == null)
            return 0;
        int towers = CapillaryTowers.sites(level, breach).size();
        context.getSource().sendSuccess(() -> Component.literal(breach.harvestRadius() <= 0 ? "It has not begun its harvest"
                : String.format(Locale.ROOT, "Its harvest has eaten out to %d blocks, %d columns round that ring; %d towers planned", breach.harvestRadius(),
                        breach.harvestIndex(), towers)), false);
        return breach.harvestRadius();
    }

    private static int harvestJump(CommandContext<CommandSourceStack> context, int radius)
    {
        var level = overworld(context);
        if (level == null)
            return 0;
        var breach = nearest(context, level);
        if (breach == null)
            return 0;
        if (breach.stage() != HarvestStage.HARVEST)
        {
            context.getSource().sendFailure(Component.literal("It is not harvesting"));
            return 0;
        }
        BreachHarvest.jump(level, breach, radius);
        context.getSource().sendSuccess(() -> Component.literal("Its harvest's front jumps out to " + breach.harvestRadius() + " blocks"), true);
        return 1;
    }

    private static int descent(CommandContext<CommandSourceStack> context, int seconds, boolean dock)
    {
        var level = overworld(context);
        if (level == null)
            return 0;
        var breach = nearest(context, level);
        if (breach == null)
            return 0;
        if (!breach.stage().atLeast(HarvestStage.DESCENT))
        {
            context.getSource().sendFailure(Component.literal("Its tentacle descends only from the descent on"));
            return 0;
        }
        if (dock)
            BreachDescent.dockNow(breach, level.getGameTime());
        else
            BreachDescent.skip(breach, level.getGameTime(), seconds * 20L);
        BreachState.get(level).changed();
        BreachSkies.tick(level);
        long elapsed = level.getGameTime() - breach.descentFrom();
        context.getSource().sendSuccess(() -> Component.literal(dock ? "Its tentacle docks" : String.format(Locale.ROOT, "Its tentacle is %d s into its descent, %s",
                elapsed / 20, TentacleDescent.at(elapsed).phase().name().toLowerCase(Locale.ROOT))), true);
        return 1;
    }

    private static int spore(CommandContext<CommandSourceStack> context, boolean here)
    {
        var level = overworld(context);
        if (level == null)
            return 0;
        var breach = nearest(context, level);
        if (breach == null || !breach.isFormed())
            return 0;
        var at = BlockPos.containing(context.getSource().getPosition());
        var spot = here ? SporeClumps.dropAt(level, breach, at.getX(), at.getZ()) : SporeClumps.drop(level, breach);
        if (spot == null)
        {
            context.getSource().sendFailure(Component.literal(here ? "The land here is taken or not loaded" : "No untainted, loaded land under its overcast"));
            return 0;
        }
        context.getSource().sendSuccess(() -> Component.literal("A clump of spores falls toward " + spot.toShortString()), true);
        return 1;
    }

    private static int arteryGrow(CommandContext<CommandSourceStack> context)
    {
        var level = overworld(context);
        if (level == null)
            return 0;
        var breach = nearest(context, level);
        if (breach == null)
            return 0;
        Arteries.hurry(level, breach.node());
        context.getSource().sendSuccess(() -> Component.literal("The breach's arteries grow whole where their ground is loaded"), true);
        return 1;
    }

    /**
     * Cuts the artery lying nearest the caller, as a blade would.
     */
    private static int arteryCut(CommandContext<CommandSourceStack> context)
    {
        var level = overworld(context);
        if (level == null)
            return 0;
        var at = BlockPos.containing(context.getSource().getPosition());
        BlockPos nearest = null;
        for (var pos : BlockPos.betweenClosed(at.offset(-16, -6, -16), at.offset(16, 6, 16)))
            if (level.getBlockState(pos).is(InvasionContent.BREACH_ARTERY) && (nearest == null || pos.distSqr(at) < nearest.distSqr(at)))
                nearest = pos.immutable();
        if (nearest == null)
        {
            context.getSource().sendFailure(Component.literal("No artery lies within 16 blocks"));
            return 0;
        }
        level.destroyBlock(nearest, false);
        var cut = nearest;
        context.getSource().sendSuccess(() -> Component.literal("Cut the artery at " + cut.toShortString()), true);
        return 1;
    }

    /**
     * A cocoon this grown where the caller stands, spun for the nearest breach.
     */
    private static int cocoon(CommandContext<CommandSourceStack> context, int percent, boolean spreader)
    {
        var level = overworld(context);
        if (level == null)
            return 0;
        var breach = nearest(context, level);
        if (breach == null)
            return 0;
        var at = context.getSource().getPosition();
        var cocoon = BreachCocoon.spin(level, at, context.getSource().getRotation().y, breach.node(), percent / 100F, spreader, null);
        if (cocoon == null)
            return 0;
        context.getSource().sendSuccess(() -> Component.literal("A cocoon " + percent + "% grown"), true);
        return 1;
    }

    /**
     * Buds pus clusters on veins round the caller, as many as would stand there, and with ripe swells every cluster round them ripe.
     */
    private static int pustules(CommandContext<CommandSourceStack> context, boolean ripe)
    {
        var level = overworld(context);
        if (level == null)
            return 0;
        var center = BlockPos.containing(context.getSource().getPosition());
        var random = level.getRandom();
        var veins = new ArrayList<BlockPos>();
        for (var pos : BlockPos.betweenClosed(center.offset(-PUSTULE_REACH, -4, -PUSTULE_REACH), center.offset(PUSTULE_REACH, 8, PUSTULE_REACH)))
            if (level.getBlockState(pos).is(InvasionContent.BREACH_VEIN))
                veins.add(pos.immutable());
        Util.shuffle(veins, random);
        int budded = 0;
        for (var pos : veins)
            if (budded < PUSTULE_BUDS && BreachPustuleBlock.bud(level, pos, level.getBlockState(pos), random))
                budded++;
        int ripened = 0;
        if (ripe)
            for (var pos : BlockPos.betweenClosed(center.offset(-PUSTULE_REACH, -4, -PUSTULE_REACH), center.offset(PUSTULE_REACH, 8, PUSTULE_REACH)))
            {
                var state = level.getBlockState(pos);
                if (state.is(InvasionContent.BREACH_PUSTULE) && !BreachPustuleBlock.isRipe(state))
                {
                    level.setBlock(pos, state.setValue(BreachPustuleBlock.STAGE, InvasionBalance.PUSTULE_RIPE), Block.UPDATE_ALL);
                    ripened++;
                }
            }
        int buddedCount = budded, ripenedCount = ripened;
        context.getSource().sendSuccess(() -> Component.literal("Budded " + buddedCount + " pus clusters" + (ripe ? ", ripened " + ripenedCount : "")), true);
        return budded + ripened;
    }

    private static int breaking(CommandContext<CommandSourceStack> context, boolean breaking)
    {
        var level = overworld(context);
        if (level == null)
            return 0;
        BreachState.get(level).setBreaking(breaking);
        context.getSource().sendSuccess(() -> Component.literal(breaking ? "Breached nodes may break again" : "Breached nodes no longer break"), true);
        return 1;
    }

    /**
     * Deletes the nearest invasion, or every one, those whose breach was reset included: its breach and infestations, the blocks they grew and their
     * creatures, healing the node.
     */
    private static int delete(CommandContext<CommandSourceStack> context, boolean all)
    {
        var level = overworld(context);
        if (level == null)
            return 0;
        List<Long> nodes = new ArrayList<>();
        if (all)
        {
            BreachState.get(level).all().forEach(breach -> nodes.add(breach.node()));
            for (var breach : BreachState.get(level).remains())
                if (!nodes.contains(breach.node()))
                    nodes.add(breach.node());
            for (var infestation : InfestationState.get(level).all())
                if (!nodes.contains(infestation.node()))
                    nodes.add(infestation.node());
        }
        else
        {
            var node = nearestInvasion(context, level);
            if (node == null)
                return 0;
            nodes.add(node);
        }
        if (nodes.isEmpty())
        {
            context.getSource().sendFailure(Component.literal("No invasion is left"));
            return 0;
        }
        int blocks = 0, creatures = 0, infestations = 0;
        for (long node : nodes)
        {
            var purged = InvasionPurge.purge(level, node);
            blocks += purged.blocks();
            creatures += purged.creatures();
            infestations += purged.infestations();
        }
        int count = nodes.size(), blockCount = blocks, creatureCount = creatures, infestationCount = infestations;
        context.getSource().sendSuccess(() -> Component.literal(String.format(Locale.ROOT, "Deleted %d invasion%s: %d infestations, %d blocks, %d creatures",
                count, count == 1 ? "" : "s", infestationCount, blockCount, creatureCount)), true);
        return count;
    }

    /**
     * The node of the invasion nearest the caller, by its breach, what remains of a breach reset, or any of its nexuses.
     */
    private static @Nullable Long nearestInvasion(CommandContext<CommandSourceStack> context, ServerLevel level)
    {
        var position = context.getSource().getPosition();
        Long best = null;
        double bestDistance = Double.MAX_VALUE;
        var breaches = new ArrayList<>(BreachState.get(level).all());
        breaches.addAll(BreachState.get(level).remains());
        for (var breach : breaches)
        {
            double distance = position.distanceToSqr(breach.x() + 0.5, position.y, breach.z() + 0.5);
            if (distance < bestDistance)
            {
                bestDistance = distance;
                best = breach.node();
            }
        }
        for (var infestation : InfestationState.get(level).all())
        {
            double distance = position.distanceToSqr(infestation.nexus().getX() + 0.5, position.y, infestation.nexus().getZ() + 0.5);
            if (distance < bestDistance)
            {
                bestDistance = distance;
                best = infestation.node();
            }
        }
        if (best == null)
            context.getSource().sendFailure(Component.literal("No invasion is left"));
        return best;
    }

    /**
     * Refits the nearest breach for water now if it was saved before breaches knew of it, or tells how much of its land is wet.
     */
    private static int refit(CommandContext<CommandSourceStack> context)
    {
        var level = overworld(context);
        if (level == null)
            return 0;
        var breach = nearest(context, level);
        if (breach == null)
            return 0;
        if (breach.isFitted())
        {
            context.getSource().sendSuccess(() -> Component.literal(String.format(Locale.ROOT, "The breach at %d, %d is fitted for water: %d%% of its land wet",
                    breach.x(), breach.z(), Math.round(breach.wetShare() * 100))), false);
            return 1;
        }
        var refit = BreachRefit.refit(level, breach);
        if (refit == null)
        {
            context.getSource().sendFailure(Component.literal("Not all the breach covers is loaded yet; it refits itself once it is"));
            return 0;
        }
        context.getSource().sendSuccess(() -> Component.literal(String.format(Locale.ROOT,
                "Refitted the breach at %d, %d: %d%% of its land wet, %d blocks of tether laid, %d pools drained and planned anew, %d blocks of acid cleared, "
                        + "%d nexuses made buoys", breach.x(), breach.z(), Math.round(refit.wetShare() * 100), refit.tethers(), refit.pools(), refit.acid(),
                refit.nexuses())), true);
        return 1;
    }

    /**
     * Lays the nearest breach back as one made before breaches knew of water, so its refit can be watched.
     */
    private static int unfit(CommandContext<CommandSourceStack> context)
    {
        var level = overworld(context);
        if (level == null)
            return 0;
        var breach = nearest(context, level);
        if (breach == null)
            return 0;
        if (!breach.isFormed())
        {
            context.getSource().sendFailure(Component.literal("The breach hasn't formed yet"));
            return 0;
        }
        int pools = BreachRefit.unfit(level, breach);
        context.getSource().sendSuccess(() -> Component.literal("Laid the breach at " + breach.x() + ", " + breach.z()
                + " back as one made before breaches knew of water, " + pools + " pools dug into the water; it refits on its next tick"), true);
        return 1;
    }

    private static int reset(CommandContext<CommandSourceStack> context)
    {
        var level = overworld(context);
        if (level == null)
            return 0;
        var breach = nearest(context, level);
        if (breach == null)
            return 0;
        Breaches.reset(level, breach.node());
        context.getSource().sendSuccess(() -> Component.literal("Closed the breach at " + breach.x() + ", " + breach.z() + " and healed its node"), true);
        return 1;
    }
}
