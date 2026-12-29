package net.voxelindustry.voidheart.common.command;

import com.mojang.brigadier.arguments.IntegerArgumentType;
import com.mojang.brigadier.builder.LiteralArgumentBuilder;
import com.mojang.brigadier.context.CommandContext;
import com.mojang.brigadier.exceptions.CommandSyntaxException;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.network.chat.Component;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.util.Mth;
import net.minecraft.world.phys.Vec3;
import net.voxelindustry.voidheart.common.content.armillary.ShoresConnections;
import net.voxelindustry.voidheart.common.content.carving.CarvingKind;
import net.voxelindustry.voidheart.common.content.fight.FightParties;
import net.voxelindustry.voidheart.common.content.research.Knowledge;
import net.voxelindustry.voidheart.common.content.research.KnowledgeState;
import net.voxelindustry.voidheart.common.content.shores.BlackGlassBlock;
import net.voxelindustry.voidheart.common.content.shores.ShoresClocks;
import net.voxelindustry.voidheart.common.content.shores.ShoresContent;
import net.voxelindustry.voidheart.common.content.shores.ThroneWatch;
import net.voxelindustry.voidheart.common.content.shores.army.Coffles;
import net.voxelindustry.voidheart.common.content.shores.army.MusterMending;
import net.voxelindustry.voidheart.common.content.shores.army.MusterState;
import net.voxelindustry.voidheart.common.content.shores.army.MusterWaves;
import net.voxelindustry.voidheart.common.content.shores.mark.AvenueLampBlock;
import net.voxelindustry.voidheart.common.content.shores.mark.TallyFields;
import net.voxelindustry.voidheart.common.content.shores.pilgrim.Almoner;
import net.voxelindustry.voidheart.common.content.shores.pilgrim.Ferryman;
import net.voxelindustry.voidheart.common.content.shores.pilgrim.Lamplighter;
import net.voxelindustry.voidheart.common.content.shores.pilgrim.Pilgrim;
import net.voxelindustry.voidheart.common.content.shores.pilgrim.PilgrimHalls;
import net.voxelindustry.voidheart.common.content.shores.pilgrim.PilgrimRunes;
import net.voxelindustry.voidheart.common.content.shores.pilgrim.PilgrimState;
import net.voxelindustry.voidheart.common.content.shores.pilgrim.Precentor;
import net.voxelindustry.voidheart.common.content.shores.pilgrim.PrecentorPattern;
import net.voxelindustry.voidheart.common.content.shores.pilgrim.Tallyman;
import net.voxelindustry.voidheart.common.content.shores.pilgrim.Thurifer;
import net.voxelindustry.voidheart.common.util.TeleportUtil;
import net.voxelindustry.voidheart.common.world.shores.FieldCount;
import net.voxelindustry.voidheart.common.world.shores.LampAvenue;
import net.voxelindustry.voidheart.common.world.shores.ShoresCitadel;
import net.voxelindustry.voidheart.common.world.shores.ShoresFolio;
import net.voxelindustry.voidheart.common.world.shores.ShoresFret;
import net.voxelindustry.voidheart.common.world.shores.ShoresLanding;
import net.voxelindustry.voidheart.common.world.shores.ShoresMooring;
import net.voxelindustry.voidheart.common.world.shores.ShoresMuster;
import net.voxelindustry.voidheart.common.world.shores.ShoresPilgrim;
import net.voxelindustry.voidheart.common.world.shores.MusterDrill;
import net.voxelindustry.voidheart.common.world.shores.ShoresPlan;
import net.minecraft.world.phys.AABB;
import net.voxelindustry.voidheart.common.content.shores.tomb.UnraisedHusk;
import net.voxelindustry.voidheart.common.content.shores.tomb.PaleSarcophagusTile;
import net.voxelindustry.voidheart.common.world.shores.ShoresTombs;
import net.voxelindustry.voidheart.common.world.shores.ShoresMark;
import net.voxelindustry.voidheart.common.world.shores.ShoresMarks;
import net.voxelindustry.voidheart.common.world.shores.StoneBarque;
import net.voxelindustry.voidheart.common.world.shores.TallyField;
import net.voxelindustry.voidheart.common.world.shores.AlmsShrine;
import net.voxelindustry.voidheart.common.world.shores.BellFrame;
import net.voxelindustry.voidheart.common.world.shores.CenserCourt;
import net.voxelindustry.voidheart.common.world.shores.WeepingStones;
import net.voxelindustry.voidheart.common.content.shores.mark.PaleUrnTile;
import net.voxelindustry.voidheart.common.content.shores.mark.AlmsBowlBlock;
import net.voxelindustry.voidheart.common.content.shores.mark.AlmsShrines;
import net.voxelindustry.voidheart.common.content.shores.mark.BellTolls;
import net.voxelindustry.voidheart.common.content.shores.natives.GullFlocks;
import net.voxelindustry.voidheart.common.world.shores.GullFlight;
import net.voxelindustry.voidheart.common.content.shores.mark.GreatBellTile;
import net.voxelindustry.voidheart.common.content.shores.mark.WeepingTarns;
import net.voxelindustry.voidheart.common.content.shores.ShoresWeepingEffects;
import net.voxelindustry.voidheart.common.world.daedalus.Compass;
import net.voxelindustry.voidheart.common.world.shores.ShoresTomb;
import net.voxelindustry.voidheart.common.world.shores.ShoresRelief;
import net.voxelindustry.voidheart.common.world.shores.ShoresTerrain;
import net.voxelindustry.voidheart.common.world.shores.ShoresTide;
import net.voxelindustry.voidheart.common.world.shores.ShoresWeeping;
import net.voxelindustry.voidheart.common.world.shores.ShoresWreck;
import net.voxelindustry.voidheart.common.world.shores.ThroneSight;
import net.voxelindustry.voidheart.common.world.shores.HauledWorld;
import net.voxelindustry.voidheart.common.world.shores.ThroneVision;
import net.voxelindustry.voidheart.common.world.shores.VoidShores;

import org.jspecify.annotations.Nullable;

import java.util.Comparator;
import java.util.List;
import java.util.Locale;
import java.util.stream.Collectors;

import static net.minecraft.commands.Commands.argument;
import static net.minecraft.commands.Commands.literal;

/**
 * A way onto the Shores and off them for review, leading back through no armillary, to a dominion's muster and its first kiln, processional way, citadel,
 * throne, wrecks or moorings, their tide turned, the Weeping or sea-fret called or stopped, their pilgrims woken, broken, slain or re-formed, and their mosaic read or forgotten
 * without laying it.
 */
final class ShoresCommands
{
    /** North, inland, up the way. */
    private static final float FACING_INLAND = 180;
    private static final float FACING_SEAWARD = 0;
    private static final float FACING_EAST   = -90;
    private static final float FACING_WEST   = 90;
    private static final double EYE          = 1.62;
    /** How long a Weeping called by review falls. */
    private static final int   REVIEW_WEEP   = 3 * ShoresWeeping.MINUTE;

    private ShoresCommands()
    {
    }

    static void register(LiteralArgumentBuilder<CommandSourceStack> builder)
    {
        builder.then(literal("shores")
                .then(literal("enter").executes(context -> enter(context, 0))
                        .then(argument("dominion", IntegerArgumentType.integer(0, ShoresLanding.DOMINIONS - 1))
                                .executes(context -> enter(context, IntegerArgumentType.getInteger(context, "dominion")))))
                .then(literal("leave").executes(ShoresCommands::leave))
                .then(literal("where").executes(ShoresCommands::where))
                .then(place("muster", Place.MUSTER)
                        .then(literal("mend").executes(context -> mend(context, -1))
                                .then(argument("dominion", IntegerArgumentType.integer(0, ShoresLanding.DOMINIONS - 1))
                                        .executes(context -> mend(context, IntegerArgumentType.getInteger(context, "dominion")))))
                        .then(literal("drill").executes(context -> drill(context, -1))
                                .then(literal("calm").then(argument("minutes", IntegerArgumentType.integer(0))
                                        .executes(context -> calmDrills(context, IntegerArgumentType.getInteger(context, "minutes")))))
                                .then(argument("dominion", IntegerArgumentType.integer(0, ShoresLanding.DOMINIONS - 1))
                                        .executes(context -> drill(context, IntegerArgumentType.getInteger(context, "dominion"))))))
                .then(place("kiln", Place.KILN))
                .then(place("army", Place.ARMY))
                .then(place("pen", Place.PEN))
                .then(place("herald", Place.HERALD))
                .then(literal("wave").executes(context -> wave(context, -1))
                        .then(argument("dominion", IntegerArgumentType.integer(0, ShoresLanding.DOMINIONS - 1))
                                .executes(context -> wave(context, IntegerArgumentType.getInteger(context, "dominion")))))
                .then(place("way", Place.WAY))
                .then(place("citadel", Place.CITADEL))
                .then(place("throne", Place.THRONE))
                .then(literal("camp").executes(ShoresCommands::camp))
                .then(literal("transport").executes(context -> transport(context, false))
                        .then(literal("vault").executes(context -> transport(context, true))))
                .then(folio())
                .then(soak())
                .then(relief("came", false))
                .then(relief("brought", true))
                .then(wreck())
                .then(mooring())
                .then(tomb())
                .then(mark())
                .then(flock())
                .then(flotsam())
                .then(border())
                .then(survey())
                .then(felled())
                .then(islet())
                .then(dredge())
                .then(coffle())
                .then(tide())
                .then(literal("sight").executes(context -> sight(context, -1))
                        .then(argument("percent", IntegerArgumentType.integer(0, 300))
                                .executes(context -> sight(context, IntegerArgumentType.getInteger(context, "percent")))))
                .then(literal("weep").executes(context -> weep(context, true, -1))
                        .then(argument("dominion", IntegerArgumentType.integer(0, VoidShores.DOMINIONS - 1))
                                .executes(context -> weep(context, true, IntegerArgumentType.getInteger(context, "dominion"))))
                        .then(literal("calm").then(argument("minutes", IntegerArgumentType.integer(0))
                                .executes(context -> calm(context, IntegerArgumentType.getInteger(context, "minutes")))))
                        .then(literal("stop").executes(context -> weep(context, false, -1))
                                .then(argument("dominion", IntegerArgumentType.integer(0, VoidShores.DOMINIONS - 1))
                                        .executes(context -> weep(context, false, IntegerArgumentType.getInteger(context, "dominion"))))))
                .then(literal("fret").executes(context -> fret(context, 0))
                        .then(argument("percent", IntegerArgumentType.integer(0, 100))
                                .executes(context -> fret(context, IntegerArgumentType.getInteger(context, "percent"))))
                        .then(literal("stop").executes(context -> fret(context, -1))))
                .then(literal("haul").executes(context -> haul(context, 0, -1))
                        .then(argument("percent", IntegerArgumentType.integer(0, 100))
                                .executes(context -> haul(context, IntegerArgumentType.getInteger(context, "percent"), -1))
                                .then(argument("world", IntegerArgumentType.integer(0, HauledWorld.WORLDS - 1))
                                        .executes(context -> haul(context, IntegerArgumentType.getInteger(context, "percent"),
                                                IntegerArgumentType.getInteger(context, "world")))))
                        .then(literal("stop").executes(context -> haul(context, -1, -1))))
                .then(literal("vision").executes(context -> vision(context, true))
                        .then(literal("stop").executes(context -> vision(context, false))))
                .then(pilgrim())
                .then(literal("mosaic")
                        .then(literal("read").executes(ShoresCommands::read))
                        .then(literal("forget").executes(ShoresCommands::forget))));
    }

    /** Where in a dominion's muster, processional way and citadel a review command stands the player, facing inland or a kiln. */
    /** How far seaward of the drill yard's north end the army command stands the player, between the companies and the way's gate. */
    private static final int ARMY_BEFORE = 6;
    /** How far seaward of a pen's middle the pen command stands the player, on its rim's parapet, and how far down they look into it. */
    private static final int   PEN_BEFORE = 4;
    /** How far inside the gate the herald's place stands, and the look from there up to the herald east of it on the wall. */
    private static final int   HERALD_BEFORE = 6;
    private static final float HERALD_YAW    = -62;
    private static final float HERALD_PITCH  = -14;
    private static final float PEN_PITCH  = 55;

    /** Sends a dominion's muster's wave toward the player now, rested or not. */
    private static int wave(CommandContext<CommandSourceStack> context, int asked) throws CommandSyntaxException
    {
        var player = context.getSource().getPlayerOrException();
        var level = VoidShores.level(context.getSource().getServer());
        if (level == null || player.level() != level)
        {
            context.getSource().sendFailure(Component.literal("Not on the Shores"));
            return 0;
        }
        int dominion = asked >= 0 ? asked : VoidShores.dominionAt(player.getBlockX());
        if (dominion < 0)
        {
            context.getSource().sendFailure(Component.literal("Past the ends of the coast"));
            return 0;
        }
        int size = MusterWaves.send(level, dominion, player.position(), level.getGameTime());
        if (size < 0)
        {
            context.getSource().sendFailure(Component.literal("Dominion " + dominion + " has no muster, or its wave is out"));
            return 0;
        }
        context.getSource().sendSuccess(() -> Component.literal(size == 0 ? "Dominion " + dominion + "'s muster has nothing left to send"
                : "Dominion " + dominion + "'s muster sends a wave of " + size), true);
        return size;
    }

    /** Opens the vision over the sea now, as the Precentor's fall does, or closes it at once. */
    private static int vision(CommandContext<CommandSourceStack> context, boolean open)
    {
        var server = context.getSource().getServer();
        var level = VoidShores.level(server);
        if (level == null)
        {
            context.getSource().sendFailure(Component.literal("The Shores are not loaded"));
            return 0;
        }
        ShoresClocks.get(server).showVision(server, open ? level.getGameTime() : ThroneVision.NONE);
        context.getSource().sendSuccess(() -> Component.literal(open ? "The haze over the sea parts" : "The haze over the sea closes"), true);
        return 1;
    }

    /**
     * Shifts the clock of the world hauled in on the horizon for review, so one stands a share of the way through its haul now, of a given world or the
     * one its haul falls to, or ends the one showing.
     */
    private static int haul(CommandContext<CommandSourceStack> context, int percent, int world)
    {
        var server = context.getSource().getServer();
        var level = VoidShores.level(server);
        if (level == null)
        {
            context.getSource().sendFailure(Component.literal("The Shores are not loaded"));
            return 0;
        }
        long now = level.getGameTime();
        long age = percent < 0 ? HauledWorld.LENGTH : Math.min(HauledWorld.LENGTH - 1, (long) HauledWorld.LENGTH * percent / 100);
        var clocks = ShoresClocks.get(server);
        clocks.setHaul(server, world < 0 ? HauledWorld.shiftTo(now, age) : HauledWorld.shiftTo(now, age, world));
        if (percent < 0)
            context.getSource().sendSuccess(() -> Component.literal("The world on the horizon fades"), true);
        else
        {
            var pose = clocks.times(server).hauled(now);
            context.getSource().sendSuccess(() -> Component.literal("A world is hauled in on the horizon, " + percent + "% of the way, world "
                    + (pose == null ? "none" : pose.world()) + (pose == null ? "" : String.format(" at %.1f degrees", pose.bearing()))), true);
        }
        return 1;
    }

    private static int dominionOf(ServerPlayer player, ServerLevel level)
    {
        return player.level() == level ? VoidShores.dominionAt(player.getBlockX()) : 0;
    }

    /** Mends a dominion's muster for review: its kilns stand again, its pens fill and its wave is called back in. */
    private static int mend(CommandContext<CommandSourceStack> context, int asked) throws CommandSyntaxException
    {
        var level = VoidShores.level(context.getSource().getServer());
        if (level == null)
        {
            context.getSource().sendFailure(Component.literal("The Shores are not loaded"));
            return 0;
        }
        int dominion = asked >= 0 ? asked : dominionOf(context.getSource().getPlayerOrException(), level);
        if (dominion < 0)
        {
            context.getSource().sendFailure(Component.literal("Past the ends of the coast"));
            return 0;
        }
        int placed = MusterMending.mend(level, dominion);
        if (placed < 0)
        {
            context.getSource().sendFailure(Component.literal("Dominion " + dominion + " has no muster"));
            return 0;
        }
        context.getSource().sendSuccess(() -> Component.literal("Dominion " + dominion + "'s muster is mended, " + placed + " captives and crucibles put back"),
                true);
        return 1;
    }

    /** Has a dominion's drums call its muster's drill now. */
    private static int drill(CommandContext<CommandSourceStack> context, int asked) throws CommandSyntaxException
    {
        var level = VoidShores.level(context.getSource().getServer());
        if (level == null)
        {
            context.getSource().sendFailure(Component.literal("The Shores are not loaded"));
            return 0;
        }
        int dominion = asked >= 0 ? asked : dominionOf(context.getSource().getPlayerOrException(), level);
        if (dominion < 0 || ShoresPlan.of(level.getSeed()).army(dominion) == null)
        {
            context.getSource().sendFailure(Component.literal("No muster drills there"));
            return 0;
        }
        net.voxelindustry.voidheart.common.content.shores.army.MusterStirring.drillNow(level, dominion);
        context.getSource().sendSuccess(() -> Component.literal("Dominion " + dominion + "'s drums call its drill, " + MusterDrill.LENGTH / 20 + " s long"), true);
        return 1;
    }

    /** Holds every muster off its drill for a while. */
    private static int calmDrills(CommandContext<CommandSourceStack> context, int minutes)
    {
        var level = VoidShores.level(context.getSource().getServer());
        if (level == null)
        {
            context.getSource().sendFailure(Component.literal("The Shores are not loaded"));
            return 0;
        }
        net.voxelindustry.voidheart.common.content.shores.army.MusterStirring.calm(level, minutes * 60L * 20);
        context.getSource().sendSuccess(() -> Component.literal("Every muster holds off its drill for " + minutes + " minutes"), true);
        return 1;
    }

    private enum Place
    {
        MUSTER,
        KILN,
        ARMY,
        PEN,
        HERALD,
        WAY,
        CITADEL,
        THRONE
    }

    private static LiteralArgumentBuilder<CommandSourceStack> place(String name, Place place)
    {
        return literal(name).executes(context -> goTo(context, place, -1))
                .then(argument("dominion", IntegerArgumentType.integer(0, ShoresLanding.DOMINIONS - 1))
                        .executes(context -> goTo(context, place, IntegerArgumentType.getInteger(context, "dominion"))));
    }

    /** How far into its throne hall the pilgrim command stands the player, from the way in, facing the throne. */
    private static final int HALL_INTO = 8;

    private enum PilgrimAct
    {
        SPAWN,
        WAKE,
        SLAY,
        RESET
    }

    private static LiteralArgumentBuilder<CommandSourceStack> pilgrim()
    {
        var node = literal("pilgrim").executes(context -> goToHall(context, -1))
                .then(argument("dominion", IntegerArgumentType.integer(0, ShoresLanding.DOMINIONS - 1))
                        .executes(context -> goToHall(context, IntegerArgumentType.getInteger(context, "dominion"))))
                .then(literal("rune").then(argument("broken", IntegerArgumentType.integer(0, PilgrimRunes.RUNES - 1))
                        .executes(context -> breakRunes(context, IntegerArgumentType.getInteger(context, "broken")))));
        var flood = literal("flood");
        for (var phase : ShoresTide.Phase.values())
            flood.then(literal(phase.name().toLowerCase(Locale.ROOT)).executes(context -> floodHall(context, phase)));
        node.then(flood);
        node.then(literal("snuff").executes(context -> tendLamps(context, true)));
        node.then(literal("kindle").executes(context -> tendLamps(context, false)));
        node.then(literal("mark").executes(ShoresCommands::markHere));
        node.then(literal("fling").executes(ShoresCommands::flingHere));
        node.then(literal("hymn").executes(ShoresCommands::hymnHere));
        node.then(literal("beside").executes(ShoresCommands::besideHere));
        var echo = literal("echo");
        for (var first : PrecentorPattern.Echo.values())
        {
            var one = literal(first.name().toLowerCase(Locale.ROOT)).executes(context -> echoHere(context, first, null));
            for (var second : PrecentorPattern.Echo.values())
                if (second != first)
                    one.then(literal(second.name().toLowerCase(Locale.ROOT)).executes(context -> echoHere(context, first, second)));
            echo.then(one);
        }
        node.then(echo);
        node.then(literal("seen").executes(context -> sightings(context, true, false))
                .then(literal("precentor").executes(context -> sightings(context, true, true))));
        node.then(literal("unseen").executes(context -> sightings(context, false, false)));
        for (var act : PilgrimAct.values())
            node.then(literal(act.name().toLowerCase(Locale.ROOT)).executes(context -> actOnPilgrim(context, act)));
        return node;
    }

    /** Stands the player just inside a dominion's throne hall, facing its pilgrim over the nave. */
    private static int goToHall(CommandContext<CommandSourceStack> context, int asked) throws CommandSyntaxException
    {
        var player = context.getSource().getPlayerOrException();
        var level = VoidShores.level(context.getSource().getServer());
        if (level == null)
        {
            context.getSource().sendFailure(Component.literal("The Shores are not loaded"));
            return 0;
        }
        int here = player.level().dimension() == VoidShores.WORLD_KEY ? VoidShores.dominionAt(player.getBlockX()) : -1;
        int dominion = asked >= 0 ? asked : Math.max(here, 0);
        var citadel = ShoresPlan.of(level.getSeed()).citadel(dominion);
        int[] hall = citadel.hall();
        TeleportUtil.teleport(player, level, new Vec3(citadel.axis() + 0.5, hall[1], hall[5] - HALL_INTO + 0.5), FACING_INLAND, 0);
        ShoresConnections.forget(player);
        var state = PilgrimState.get(context.getSource().getServer());
        context.getSource().sendSuccess(() -> Component.literal("Dominion " + dominion + "'s " + ShoresPlan.of(level.getSeed()).pilgrim(dominion).getSerializedName()
                + (state.stands(dominion) ? " stands" : " has fallen and is re-forming")), false);
        return 1;
    }

    /** The pilgrim of the dominion the player stands in, raised if it isn't, or null with the reason sent. */
    private static @Nullable Pilgrim pilgrimHere(CommandContext<CommandSourceStack> context) throws CommandSyntaxException
    {
        var player = context.getSource().getPlayerOrException();
        var level = VoidShores.level(context.getSource().getServer());
        if (level == null || player.level() != level)
        {
            context.getSource().sendFailure(Component.literal("Not on the Shores"));
            return null;
        }
        int dominion = VoidShores.dominionAt(player.getBlockX());
        if (dominion < 0)
        {
            context.getSource().sendFailure(Component.literal("Past the ends of the coast"));
            return null;
        }
        var pilgrim = PilgrimHalls.raise(level, dominion, true);
        if (pilgrim == null)
            context.getSource().sendFailure(Component.literal("Dominion " + dominion + "'s pilgrim can't stand here yet: it has none built, its hall isn't loaded or it has fallen"));
        return pilgrim;
    }

    private static int actOnPilgrim(CommandContext<CommandSourceStack> context, PilgrimAct act) throws CommandSyntaxException
    {
        var player = context.getSource().getPlayerOrException();
        if (act == PilgrimAct.RESET && player.level() instanceof ServerLevel level && level == VoidShores.level(context.getSource().getServer()))
        {
            // A fallen pilgrim re-forms at once; one standing lays its fight out again
            int dominion = VoidShores.dominionAt(player.getBlockX());
            if (dominion >= 0 && !PilgrimState.get(context.getSource().getServer()).stands(dominion))
            {
                PilgrimHalls.reform(level, dominion);
                context.getSource().sendSuccess(() -> Component.literal("Dominion " + dominion + "'s pilgrim re-forms"), true);
                return 1;
            }
        }
        var pilgrim = pilgrimHere(context);
        if (pilgrim == null)
            return 0;
        var level = (ServerLevel) pilgrim.level();
        switch (act)
        {
            case SPAWN -> context.getSource().sendSuccess(() -> Component.literal("The " + pilgrim.kind().getSerializedName() + " stands at "
                    + pilgrim.blockPosition().toShortString()), false);
            case WAKE ->
            {
                FightParties.engage(pilgrim, player);
                pilgrim.wake(level);
                context.getSource().sendSuccess(() -> Component.literal("The " + pilgrim.kind().getSerializedName() + " wakes"), true);
            }
            case SLAY ->
            {
                FightParties.engage(pilgrim, player);
                pilgrim.wake(level);
                pilgrim.kill(level);
                context.getSource().sendSuccess(() -> Component.literal("The " + pilgrim.kind().getSerializedName() + " falls"), true);
            }
            case RESET ->
            {
                pilgrim.layOut(level);
                context.getSource().sendSuccess(() -> Component.literal("The " + pilgrim.kind().getSerializedName() + "'s fight is laid out again"), true);
            }
        }
        return 1;
    }

    /** Marks the player as having seen the six pilgrims fall, which lifts the Precentor's grille for them, or forgets every fall and relic they saw. */
    private static int sightings(CommandContext<CommandSourceStack> context, boolean seen, boolean precentor) throws CommandSyntaxException
    {
        var player = context.getSource().getPlayerOrException();
        var state = PilgrimState.get(context.getSource().getServer());
        if (seen)
            ShoresPilgrim.SIX.forEach(kind -> state.see(player.getUUID(), kind));
        else
            state.forget(player.getUUID());
        if (precentor)
            state.see(player.getUUID(), ShoresPilgrim.PRECENTOR);
        var told = !seen ? "You forget every pilgrim's fall" : precentor ? "You have seen the six and the Precentor fall" : "You have seen the six fall";
        context.getSource().sendSuccess(() -> Component.literal(told), true);
        return 1;
    }

    /** Wakes the pilgrim and brings its health down to where that many runes have broken, as blows would. */
    private static int breakRunes(CommandContext<CommandSourceStack> context, int broken) throws CommandSyntaxException
    {
        var player = context.getSource().getPlayerOrException();
        var pilgrim = pilgrimHere(context);
        if (pilgrim == null)
            return 0;
        FightParties.engage(pilgrim, player);
        pilgrim.wake((ServerLevel) pilgrim.level());
        pilgrim.setHealth(Math.min(pilgrim.getHealth(), PilgrimRunes.healthAt(broken, pilgrim.getMaxHealth())));
        context.getSource().sendSuccess(() -> Component.literal("The " + pilgrim.kind().getSerializedName() + " is down to its " + (PilgrimRunes.RUNES - broken)
                + " last runes"), true);
        return 1;
    }

    /** Sets the Ferryman's hall's tide to the middle of a part of its round. */
    private static int floodHall(CommandContext<CommandSourceStack> context, ShoresTide.Phase phase) throws CommandSyntaxException
    {
        var pilgrim = pilgrimHere(context);
        if (pilgrim == null)
            return 0;
        if (!(pilgrim instanceof Ferryman ferryman) || !ferryman.turnTide(phase.ordinal()))
        {
            context.getSource().sendFailure(Component.literal("Only the Ferryman's hall floods, from its first broken rune"));
            return 0;
        }
        context.getSource().sendSuccess(() -> Component.literal("The Ferryman's hall's tide turns " + phase.name().toLowerCase(Locale.ROOT)), true);
        return 1;
    }

    /** Snuffs the Lamplighter's lit lamp nearest the player, or kindles all its lamps again. */
    private static int tendLamps(CommandContext<CommandSourceStack> context, boolean snuff) throws CommandSyntaxException
    {
        var player = context.getSource().getPlayerOrException();
        var pilgrim = pilgrimHere(context);
        if (pilgrim == null)
            return 0;
        if (!(pilgrim instanceof Lamplighter lamplighter))
        {
            context.getSource().sendFailure(Component.literal("Only the Lamplighter's hall has lamps"));
            return 0;
        }
        var level = (ServerLevel) pilgrim.level();
        if (snuff)
            lamplighter.snuffNear(level, player.getX(), player.getZ());
        else
            lamplighter.kindleAll(level);
        context.getSource().sendSuccess(() -> Component.literal(snuff ? "The nearest lamp is snuffed" : "Every lamp burns again"), true);
        return 1;
    }

    /** Has the Tallyman mark the player, or run their count on. */
    private static int markHere(CommandContext<CommandSourceStack> context) throws CommandSyntaxException
    {
        var player = context.getSource().getPlayerOrException();
        var pilgrim = pilgrimHere(context);
        if (pilgrim == null)
            return 0;
        if (!(pilgrim instanceof Tallyman tallyman))
        {
            context.getSource().sendFailure(Component.literal("Only the Tallyman marks"));
            return 0;
        }
        if (!tallyman.isAwake())
        {
            context.getSource().sendFailure(Component.literal("The Tallyman sleeps: wake it first"));
            return 0;
        }
        tallyman.mark((ServerLevel) pilgrim.level(), player);
        context.getSource().sendSuccess(() -> Component.literal("The Tallyman marks you"), true);
        return 1;
    }

    /** Has the Almoner fling a handful of coins round the player. */
    private static int flingHere(CommandContext<CommandSourceStack> context) throws CommandSyntaxException
    {
        var player = context.getSource().getPlayerOrException();
        var pilgrim = pilgrimHere(context);
        if (pilgrim == null)
            return 0;
        if (!(pilgrim instanceof Almoner almoner))
        {
            context.getSource().sendFailure(Component.literal("Only the Almoner flings coins"));
            return 0;
        }
        if (!almoner.isAwake())
        {
            context.getSource().sendFailure(Component.literal("The Almoner sleeps: wake it first"));
            return 0;
        }
        almoner.fling((ServerLevel) pilgrim.level(), player.getX(), player.getZ(), PilgrimRunes.step(almoner.broken()));
        context.getSource().sendSuccess(() -> Component.literal("The Almoner flings its coins round you"), true);
        return 1;
    }

    /** Has the pilgrim of the hall the player stands in work its move against whoever keeps to its side now, whatever its fight is at. */
    private static int besideHere(CommandContext<CommandSourceStack> context) throws CommandSyntaxException
    {
        var player = context.getSource().getPlayerOrException();
        var pilgrim = pilgrimHere(context);
        if (pilgrim == null)
            return 0;
        if (!pilgrim.isAwake() || !(pilgrim.level() instanceof ServerLevel level))
        {
            context.getSource().sendFailure(Component.literal("The pilgrim sleeps: wake it first"));
            return 0;
        }
        pilgrim.driveOff(level, player);
        context.getSource().sendSuccess(() -> Component.literal("The pilgrim drives off whoever is at its side"), true);
        return 1;
    }

    /** Has the Thurifer sing a hymn now, at the step its pattern has grown to. */
    private static int hymnHere(CommandContext<CommandSourceStack> context) throws CommandSyntaxException
    {
        var player = context.getSource().getPlayerOrException();
        var pilgrim = pilgrimHere(context);
        if (pilgrim == null)
            return 0;
        if (!(pilgrim instanceof Thurifer thurifer))
        {
            context.getSource().sendFailure(Component.literal("Only the Thurifer sings"));
            return 0;
        }
        if (!thurifer.isAwake())
        {
            context.getSource().sendFailure(Component.literal("The Thurifer sleeps: wake it first"));
            return 0;
        }
        thurifer.startMove((byte) (Thurifer.HYMN + PilgrimRunes.step(thurifer.broken())), player);
        context.getSource().sendSuccess(() -> Component.literal("The Thurifer sings"), true);
        return 1;
    }

    /** Has the Precentor cue one of the others' moves now, or two at once, on the player. */
    private static int echoHere(CommandContext<CommandSourceStack> context, PrecentorPattern.Echo first, PrecentorPattern.@Nullable Echo second)
            throws CommandSyntaxException
    {
        var player = context.getSource().getPlayerOrException();
        var pilgrim = pilgrimHere(context);
        if (pilgrim == null)
            return 0;
        if (!(pilgrim instanceof Precentor precentor))
        {
            context.getSource().sendFailure(Component.literal("Only the Precentor echoes the others"));
            return 0;
        }
        if (!precentor.isAwake())
        {
            context.getSource().sendFailure(Component.literal("The Precentor sleeps: wake it first"));
            return 0;
        }
        precentor.echo(first, second, player);
        context.getSource().sendSuccess(() -> Component.literal("The Precentor cues " + first.name().toLowerCase(Locale.ROOT)
                + (second == null ? "" : " and " + second.name().toLowerCase(Locale.ROOT))), true);
        return 1;
    }

    private static LiteralArgumentBuilder<CommandSourceStack> tide()
    {
        var node = literal("tide").executes(ShoresCommands::tellTide);
        for (var phase : ShoresTide.Phase.values())
            node.then(literal(phase.name().toLowerCase(Locale.ROOT)).executes(context -> turnTide(context, phase)));
        return node;
    }

    private static int tellTide(CommandContext<CommandSourceStack> context)
    {
        var server = context.getSource().getServer();
        var level = VoidShores.level(server);
        if (level == null)
        {
            context.getSource().sendFailure(Component.literal("The Shores are not loaded"));
            return 0;
        }
        long time = level.getGameTime() + ShoresClocks.get(server).tideShift();
        var phase = ShoresTide.phase(time);
        long left = ShoresTide.start(phase) + switch (phase)
        {
            case LOW -> ShoresTide.LOW;
            case RISING -> ShoresTide.RISE;
            case HIGH -> ShoresTide.HIGH;
            case FALLING -> ShoresTide.FALL;
        } - ShoresTide.inCycle(time);
        context.getSource().sendSuccess(() -> Component.literal("The tide is " + phase.name().toLowerCase(Locale.ROOT) + ", " + Math.round(ShoresTide.line(time))
                + " blocks in, for " + left / 20 + " more seconds"), false);
        return 1;
    }

    /** Turns the coast's tide to the start of a phase now, for every player. */
    private static int turnTide(CommandContext<CommandSourceStack> context, ShoresTide.Phase phase)
    {
        var server = context.getSource().getServer();
        var level = VoidShores.level(server);
        if (level == null)
        {
            context.getSource().sendFailure(Component.literal("The Shores are not loaded"));
            return 0;
        }
        ShoresClocks.get(server).setTide(server, level.getGameTime(), phase);
        context.getSource().sendSuccess(() -> Component.literal("The tide turns " + phase.name().toLowerCase(Locale.ROOT)), true);
        return 1;
    }

    /**
     * Calls the Weeping down over a dominion, or the player's, now for {@link #REVIEW_WEEP}, or stops it there, easing it out from where it stands.
     */
    private static int weep(CommandContext<CommandSourceStack> context, boolean start, int chosen) throws CommandSyntaxException
    {
        var server = context.getSource().getServer();
        var level = VoidShores.level(server);
        if (level == null)
        {
            context.getSource().sendFailure(Component.literal("The Shores are not loaded"));
            return 0;
        }
        int dominion = chosen;
        if (dominion < 0)
        {
            var player = context.getSource().getPlayerOrException();
            if (player.level().dimension() != VoidShores.WORLD_KEY)
            {
                context.getSource().sendFailure(Component.literal("Not on the Shores"));
                return 0;
            }
            dominion = ShoresTerrain.dominionNear(player.getBlockX());
        }
        long now = level.getGameTime();
        var clocks = ShoresClocks.get(server);
        if (start)
            clocks.setWeep(server, dominion, now, now + REVIEW_WEEP);
        else
        {
            var stop = ShoresWeeping.stop(now, clocks.times(server).weeping(dominion, now));
            clocks.setWeep(server, dominion, stop[0], stop[1]);
        }
        int called = dominion;
        context.getSource().sendSuccess(() -> Component.literal((start ? "The Weeping falls over dominion " : "The Weeping stops over dominion ") + called),
                true);
        return 1;
    }

    /**
     * Tells where the player's dominion's throne sight stands, or sets it a share of the way through a sweep from the west now; past 100 it is dark
     * between sweeps.
     */
    private static int sight(CommandContext<CommandSourceStack> context, int percent) throws CommandSyntaxException
    {
        var server = context.getSource().getServer();
        var player = context.getSource().getPlayerOrException();
        var level = VoidShores.level(server);
        if (level == null || player.level().dimension() != VoidShores.WORLD_KEY)
        {
            context.getSource().sendFailure(Component.literal("Not on the Shores"));
            return 0;
        }
        int dominion = ShoresTerrain.dominionNear(player.getBlockX());
        var clocks = ShoresClocks.get(server);
        long now = level.getGameTime();
        if (clocks.times(server).eye(dominion) == null || !ThroneWatch.stands(server, dominion))
        {
            context.getSource().sendFailure(Component.literal("Dominion " + dominion + " keeps no watch"));
            return 0;
        }
        if (percent >= 0)
        {
            clocks.setSight(server, dominion, ThroneSight.startingAt(now, percent / 100.0));
            ThroneWatch.reset(dominion);
        }
        var times = clocks.times(server);
        double at = times.sight(dominion, now);
        double progress = ThroneSight.progress(at);
        String state = times.sightHalted(dominion, now) ? "halted"
                : progress < 0 ? "dark between sweeps"
                : Math.round(progress * 100) + "% through a sweep " + (ThroneSight.eastward(at) ? "eastward" : "westward");
        context.getSource().sendSuccess(() -> Component.literal("Dominion " + dominion + "'s throne sight is " + state), true);
        return 1;
    }

    /**
     * Lays a sea-fret over the player's dominion now, a share of the way through its course, or with a negative share stops the one lying there,
     * thinning it from where it stands.
     */
    private static int fret(CommandContext<CommandSourceStack> context, int percent) throws CommandSyntaxException
    {
        var server = context.getSource().getServer();
        var player = context.getSource().getPlayerOrException();
        var level = VoidShores.level(server);
        if (level == null || player.level().dimension() != VoidShores.WORLD_KEY)
        {
            context.getSource().sendFailure(Component.literal("Not on the Shores"));
            return 0;
        }
        int dominion = ShoresTerrain.dominionNear(player.getBlockX());
        long now = level.getGameTime();
        var clocks = ShoresClocks.get(server);
        var times = clocks.times(server);
        long[] window = percent >= 0 ? ShoresFret.call(now, percent / 100.0)
                : ShoresFret.stop(times.weepKey(), dominion, now, times.fretFrom().get(dominion), times.fretUntil().get(dominion), times.calmUntil());
        clocks.setFret(server, dominion, window[0], window[1]);
        var bank = clocks.times(server).fret(now).bank(dominion);
        String state = percent < 0 ? "thins away" : "lies with its front " + Math.round(bank == null ? 0 : bank.front()) + " inland";
        context.getSource().sendSuccess(() -> Component.literal("The sea-fret over dominion " + dominion + " " + state), true);
        return 1;
    }

    /** Holds the Weeping's and the sea-fret's clocks off the whole coast for a while, so review sees the Shores clear unless it calls them; 0 lets them come again. */
    private static int calm(CommandContext<CommandSourceStack> context, int minutes)
    {
        var server = context.getSource().getServer();
        var level = VoidShores.level(server);
        if (level == null)
        {
            context.getSource().sendFailure(Component.literal("The Shores are not loaded"));
            return 0;
        }
        ShoresClocks.get(server).setCalm(server, minutes == 0 ? 0 : level.getGameTime() + (long) minutes * ShoresWeeping.MINUTE);
        context.getSource().sendSuccess(() -> Component.literal(minutes == 0 ? "The Weeping and the sea-fret keep their clocks again"
                : "The Weeping and the sea-fret hold off for " + minutes + " minutes"), true);
        return 1;
    }

    /** Which wrecks a review command may stand the player before: any, one kind, or those of the tide zone. */
    private enum WreckChoice
    {
        ANY,
        DUNGEON,
        DAEDALUS,
        OVERWORLD,
        TIDE;

        boolean takes(ShoresWreck wreck)
        {
            return switch (this)
            {
                case ANY -> true;
                case TIDE -> wreck.tide();
                default -> wreck.kind().name().equals(name());
            };
        }
    }

    private static LiteralArgumentBuilder<CommandSourceStack> wreck()
    {
        var node = literal("wreck").executes(context -> goToWreck(context, WreckChoice.ANY, -1))
                .then(argument("dominion", IntegerArgumentType.integer(0, ShoresLanding.DOMINIONS - 1))
                        .executes(context -> goToWreck(context, WreckChoice.ANY, IntegerArgumentType.getInteger(context, "dominion"))));
        for (var choice : WreckChoice.values())
        {
            if (choice == WreckChoice.ANY)
                continue;
            node.then(literal(choice.name().toLowerCase(Locale.ROOT)).executes(context -> goToWreck(context, choice, -1))
                    .then(argument("dominion", IntegerArgumentType.integer(0, ShoresLanding.DOMINIONS - 1))
                            .executes(context -> goToWreck(context, choice, IntegerArgumentType.getInteger(context, "dominion")))));
        }
        return node;
    }

    /** Which mooring the review asks for: any, one holding a world of a kind, or the sealed dominion's snapped one. */
    private enum MooringChoice
    {
        ANY,
        DUNGEON,
        DAEDALUS,
        OVERWORLD,
        SNAPPED;

        boolean takes(ShoresMooring mooring)
        {
            return switch (this)
            {
                case ANY -> true;
                case SNAPPED -> mooring.snapped();
                default -> mooring.world() != null && mooring.world().kind().name().equals(name());
            };
        }
    }

    /** Where at a mooring the review stands the player: before its tower's door, on its top where the chain starts, or on its world where the chain ends. */
    /**
     * The coffle review commands: send one now from the player's dominion or one asked for, or from one of its moorings; stand at the start of a drove
     * road, or beside the coffle out; take it off its road; and tell or refill how many people each moored world has left to send.
     */
    private static LiteralArgumentBuilder<CommandSourceStack> coffle()
    {
        return literal("coffle")
                .executes(context -> sendCoffle(context, -1, -1))
                .then(argument("dominion", IntegerArgumentType.integer(0, ShoresLanding.DOMINIONS - 1))
                        .executes(context -> sendCoffle(context, IntegerArgumentType.getInteger(context, "dominion"), -1))
                        .then(argument("mooring", IntegerArgumentType.integer(0))
                                .executes(context -> sendCoffle(context, IntegerArgumentType.getInteger(context, "dominion"),
                                        IntegerArgumentType.getInteger(context, "mooring")))))
                .then(literal("road").executes(context -> coffleRoad(context, -1))
                        .then(argument("mooring", IntegerArgumentType.integer(0))
                                .executes(context -> coffleRoad(context, IntegerArgumentType.getInteger(context, "mooring")))))
                .then(literal("where").executes(ShoresCommands::coffleWhere))
                .then(literal("stop").executes(ShoresCommands::stopCoffle))
                .then(literal("supply").executes(context -> coffleSupply(context, false))
                        .then(literal("refill").executes(context -> coffleSupply(context, true))));
    }

    /** The dominion a coffle command works on: the one asked for, or the one the player stands in. */
    private static int coffleDominion(CommandContext<CommandSourceStack> context, ServerLevel level, int asked) throws CommandSyntaxException
    {
        if (asked >= 0)
            return asked;
        var player = context.getSource().getPlayerOrException();
        return player.level() == level ? VoidShores.dominionAt(player.getBlockX()) : -1;
    }

    private static int sendCoffle(CommandContext<CommandSourceStack> context, int asked, int mooring) throws CommandSyntaxException
    {
        var level = VoidShores.level(context.getSource().getServer());
        if (level == null)
        {
            context.getSource().sendFailure(Component.literal("The Shores are not loaded"));
            return 0;
        }
        int dominion = coffleDominion(context, level, asked);
        if (dominion < 0)
        {
            context.getSource().sendFailure(Component.literal("Past the ends of the coast"));
            return 0;
        }
        int size = Coffles.send(level, dominion, mooring, level.getGameTime(), true);
        if (size < 0)
        {
            context.getSource().sendFailure(Component.literal("Dominion " + dominion + " has no muster, or its coffle is out"));
            return 0;
        }
        if (size == 0)
        {
            context.getSource().sendFailure(Component.literal("No world moored in dominion " + dominion + (mooring >= 0 ? " at mooring " + mooring : "")
                    + " has people left to send"));
            return 0;
        }
        var coffle = Coffles.coffle(dominion);
        context.getSource().sendSuccess(() -> Component.literal("Dominion " + dominion + " sends a coffle of " + size + " from mooring "
                + (coffle == null ? "?" : coffle.mooring())), true);
        return size;
    }

    /** Stands the player at the start of the drove road from their dominion's mooring nearest them, or the one asked for, facing along it. */
    private static int coffleRoad(CommandContext<CommandSourceStack> context, int mooring) throws CommandSyntaxException
    {
        var player = context.getSource().getPlayerOrException();
        var level = VoidShores.level(context.getSource().getServer());
        if (level == null || player.level() != level)
        {
            context.getSource().sendFailure(Component.literal("Not on the Shores"));
            return 0;
        }
        int dominion = VoidShores.dominionAt(player.getBlockX());
        var plan = ShoresPlan.of(level.getSeed());
        var drove = dominion < 0 ? null : plan.droves(dominion).droves().stream()
                .filter(each -> mooring < 0 || each.mooring() == mooring)
                .min(Comparator.comparingDouble(each -> Math.abs(each.walk().getFirst()[0] - player.getX())))
                .orElse(null);
        if (drove == null)
        {
            context.getSource().sendFailure(Component.literal("No drove road in dominion " + dominion + (mooring >= 0 ? " from mooring " + mooring : "")));
            return 0;
        }
        int[] start = drove.walk().getFirst();
        int[] next = drove.walk().get(Math.min(3, drove.walk().size() - 1));
        float yaw = (float) (Math.atan2(next[2] - start[2], next[0] - start[0]) * 180 / Math.PI) - 90;
        TeleportUtil.teleport(player, level, new Vec3(start[0] + 0.5, start[1], start[2] + 0.5), yaw, 0);
        context.getSource().sendSuccess(() -> Component.literal("Drove road from mooring " + drove.mooring() + ", " + drove.walk().size()
                + " blocks to the muster's road, " + drove.cairns().size() + " cairns"), false);
        return 1;
    }

    /** Stands the player beside the coffle out in their dominion, a little ahead of its head and to its side, facing it, and tells how it goes. */
    private static int coffleWhere(CommandContext<CommandSourceStack> context) throws CommandSyntaxException
    {
        var player = context.getSource().getPlayerOrException();
        var level = VoidShores.level(context.getSource().getServer());
        if (level == null || player.level() != level)
        {
            context.getSource().sendFailure(Component.literal("Not on the Shores"));
            return 0;
        }
        int dominion = VoidShores.dominionAt(player.getBlockX());
        var coffle = dominion < 0 ? null : Coffles.coffle(dominion);
        if (coffle == null)
        {
            context.getSource().sendFailure(Component.literal("No coffle out in dominion " + dominion));
            return 0;
        }
        var head = coffle.route().at(coffle.head());
        var side = coffle.route().at(coffle.head() + COFFLE_AHEAD, COFFLE_SIDE);
        float yaw = (float) (Math.atan2(head[2] - side[2], head[0] - side[0]) * 180 / Math.PI) - 90;
        int top = ShoresTerrain.writtenTop(ShoresPlan.of(level.getSeed()), (int) Math.floor(side[0]), (int) Math.floor(side[2]));
        TeleportUtil.teleport(player, level, new Vec3(side[0], top == ShoresTerrain.NONE ? side[1] : top + 1, side[2]), yaw, 0);
        context.getSource().sendSuccess(() -> Component.literal("Coffle from mooring " + coffle.mooring() + ", " + coffle.phase().name().toLowerCase(Locale.ROOT)
                + ", " + Coffles.onTheRoad(level, dominion) + " of " + coffle.size() + " captives, " + coffle.drivers().size() + " driving, head at "
                + Math.round(coffle.head()) + " of " + Math.round(coffle.route().length())), false);
        return 1;
    }

    /** How far ahead of a coffle's head and to its side the where command stands the player. */
    private static final double COFFLE_AHEAD = 6;
    private static final double COFFLE_SIDE  = 5;

    private static int stopCoffle(CommandContext<CommandSourceStack> context) throws CommandSyntaxException
    {
        var level = VoidShores.level(context.getSource().getServer());
        if (level == null)
        {
            context.getSource().sendFailure(Component.literal("The Shores are not loaded"));
            return 0;
        }
        int dominion = coffleDominion(context, level, -1);
        if (dominion < 0 || !Coffles.stop(level, dominion))
        {
            context.getSource().sendFailure(Component.literal("No coffle out in dominion " + dominion));
            return 0;
        }
        context.getSource().sendSuccess(() -> Component.literal("Dominion " + dominion + "'s coffle is taken off its road"), true);
        return 1;
    }

    /** Tells how many people each of the dominion's moored worlds has left to send, or fills them all again. */
    private static int coffleSupply(CommandContext<CommandSourceStack> context, boolean refill) throws CommandSyntaxException
    {
        var level = VoidShores.level(context.getSource().getServer());
        if (level == null)
        {
            context.getSource().sendFailure(Component.literal("The Shores are not loaded"));
            return 0;
        }
        int dominion = coffleDominion(context, level, -1);
        if (dominion < 0)
        {
            context.getSource().sendFailure(Component.literal("Past the ends of the coast"));
            return 0;
        }
        var state = MusterState.get(level.getServer());
        if (refill)
            state.refillWorlds(dominion);
        var plan = ShoresPlan.of(level.getSeed());
        var army = plan.army(dominion);
        int captives = army == null ? 0 : army.captives().size();
        String worlds = plan.droves(dominion).droves().stream()
                .map(drove -> "mooring " + drove.mooring() + ": " + state.peopleLeft(dominion, drove.mooring(), drove.people()) + " of " + drove.people())
                .collect(Collectors.joining(", "));
        int room = state.penRoom(dominion, captives, captive -> MusterWaves.reserves(dominion, captive));
        context.getSource().sendSuccess(() -> Component.literal((refill ? "Refilled. " : "") + "Dominion " + dominion + ": "
                + (worlds.isEmpty() ? "no drove roads" : worlds) + "; pens " + (captives - room) + " of " + captives), false);
        return 1;
    }

    private enum MooringPlace
    {
        DOOR,
        TOP,
        WORLD
    }

    /**
     * {@code tomb [dominion [index]]} stands the player at the foot of a cliff tomb's stair, or on the crown where a crown tomb's stair starts;
     * {@code tomb door} on its ledge before its door; {@code tomb wake} raises the husks of the tomb the player stands in or nearest them,
     * {@code tomb reset} lays them back in their sarcophagi with their gear unrolled, and {@code tomb where} lists the tombs of the player's dominion.
     */
    private static LiteralArgumentBuilder<CommandSourceStack> tomb()
    {
        var node = literal("tomb");
        tombChoices(node, false);
        var door = literal("door");
        tombChoices(door, true);
        return node.then(door)
                .then(literal("wake").executes(context -> tombHusks(context, true)))
                .then(literal("reset").executes(context -> tombHusks(context, false)))
                .then(literal("where").executes(ShoresCommands::whereTombs));
    }

    private static void tombChoices(LiteralArgumentBuilder<CommandSourceStack> node, boolean door)
    {
        node.executes(context -> goToTomb(context, door, -1, -1))
                .then(argument("dominion", IntegerArgumentType.integer(0, ShoresLanding.DOMINIONS - 1))
                        .executes(context -> goToTomb(context, door, IntegerArgumentType.getInteger(context, "dominion"), -1))
                        .then(argument("index", IntegerArgumentType.integer(0, ShoresTombs.MOST - 1))
                                .executes(context -> goToTomb(context, door, IntegerArgumentType.getInteger(context, "dominion"),
                                        IntegerArgumentType.getInteger(context, "index")))));
    }

    private static int goToTomb(CommandContext<CommandSourceStack> context, boolean door, int asked, int index) throws CommandSyntaxException
    {
        var player = context.getSource().getPlayerOrException();
        var level = VoidShores.level(context.getSource().getServer());
        if (level == null)
        {
            context.getSource().sendFailure(Component.literal("The Shores are not loaded"));
            return 0;
        }
        boolean onShores = player.level().dimension() == VoidShores.WORLD_KEY;
        int here = onShores ? VoidShores.dominionAt(player.getBlockX()) : -1;
        int dominion = asked >= 0 ? asked : Math.max(here, 0);
        var tombs = ShoresPlan.of(level.getSeed()).tombs(dominion).tombs();
        ShoresTomb tomb;
        if (index >= 0)
        {
            if (index >= tombs.size())
            {
                context.getSource().sendFailure(Component.literal("Dominion " + dominion + " has " + tombs.size() + " tombs"));
                return 0;
            }
            tomb = tombs.get(index);
        }
        else
        {
            boolean near = onShores && dominion == here;
            tomb = tombs.stream().min(Comparator.comparingDouble(each -> near ? Math.abs(player.getX() - each.x()) : 0)).orElse(null);
        }
        if (tomb == null)
        {
            context.getSource().sendFailure(Component.literal("Dominion " + dominion + " has no tombs"));
            return 0;
        }
        Vec3 at;
        float yaw;
        if (door)
        {
            int[] before = tomb.door();
            at = new Vec3(before[0] + 0.5, before[1], before[2] + 1.5);
            yaw = FACING_INLAND;
        }
        else
        {
            var end = tomb.stairEnd();
            at = new Vec3(tomb.x() + (end.u0() + end.u1()) / 2 + 0.5, end.y() + 1, -end.inland() + 0.5);
            yaw = tomb.approach() == ShoresTomb.Approach.FOOT ? FACING_INLAND : FACING_SEAWARD;
        }
        TeleportUtil.teleport(player, level, at, yaw, 0);
        ShoresConnections.forget(player);
        int[] front = tomb.door();
        context.getSource().sendSuccess(() -> Component.literal(tomb.approach().name().toLowerCase(Locale.ROOT) + " tomb " + tombs.indexOf(tomb) + " at x "
                + tomb.x() + ", door at " + front[0] + " " + front[1] + " " + front[2] + ", " + tomb.chambers().size() + " chambers"), false);
        return 1;
    }

    /** The tomb the player stands in, or the nearest to them within a few dozen blocks. */
    private static @Nullable ShoresTomb tombNear(ServerLevel level, ServerPlayer player)
    {
        int dominion = player.level() == level ? VoidShores.dominionAt(player.getBlockX()) : -1;
        if (dominion < 0)
            return null;
        var tombs = ShoresPlan.of(level.getSeed()).tombs(dominion);
        var holding = tombs.holding(player.getX(), player.getY(), player.getZ());
        if (holding != null)
            return holding;
        return tombs.tombs().stream()
                .filter(tomb -> player.distanceToSqr(tomb.door()[0] + 0.5, tomb.door()[1], tomb.door()[2] + 0.5) < TOMB_REACH * TOMB_REACH)
                .min(Comparator.comparingDouble(tomb -> player.distanceToSqr(tomb.door()[0] + 0.5, tomb.door()[1], tomb.door()[2] + 0.5)))
                .orElse(null);
    }

    private static final double TOMB_REACH = 48;

    /** Raises every husk of the nearest tomb not yet risen, or lays every one back in its sarcophagus with its gear unrolled. */
    private static int tombHusks(CommandContext<CommandSourceStack> context, boolean wake) throws CommandSyntaxException
    {
        var player = context.getSource().getPlayerOrException();
        var level = VoidShores.level(context.getSource().getServer());
        var tomb = level == null ? null : tombNear(level, player);
        if (tomb == null)
        {
            context.getSource().sendFailure(Component.literal("No tomb near"));
            return 0;
        }
        if (!wake)
        {
            int[] box = tomb.bounds();
            level.getEntitiesOfClass(UnraisedHusk.class, new AABB(box[0] - 2, box[1] - 2, box[2] - 2, box[3] + 3, box[4] + 3, box[5] + 3))
                    .forEach(husk -> husk.discard());
        }
        int count = 0;
        for (var chamber : tomb.chambers())
        {
            int[] head = chamber.head();
            if (!(level.getBlockEntity(new BlockPos(head[0], head[1], head[2])) instanceof PaleSarcophagusTile tile))
                continue;
            if (wake && !tile.risen() && tile.rise(level) != null)
                count++;
            else if (!wake)
            {
                tile.reset(level);
                count++;
            }
        }
        int done = count;
        context.getSource().sendSuccess(() -> Component.literal((wake ? "Raised " : "Laid back ") + done + " of " + tomb.chambers().size() + " husks"), true);
        return done;
    }

    /** Lists the tombs of the player's dominion: how each is reached, where its door is and how many lie in it. */
    private static int whereTombs(CommandContext<CommandSourceStack> context) throws CommandSyntaxException
    {
        var player = context.getSource().getPlayerOrException();
        var level = VoidShores.level(context.getSource().getServer());
        if (level == null)
        {
            context.getSource().sendFailure(Component.literal("The Shores are not loaded"));
            return 0;
        }
        int dominion = player.level() == level ? VoidShores.dominionAt(player.getBlockX()) : 0;
        if (dominion < 0)
        {
            context.getSource().sendFailure(Component.literal("Not within any dominion"));
            return 0;
        }
        var tombs = ShoresPlan.of(level.getSeed()).tombs(dominion).tombs();
        var lines = new StringBuilder("Dominion " + dominion + " tombs:");
        for (int index = 0; index < tombs.size(); index++)
        {
            var tomb = tombs.get(index);
            int[] door = tomb.door();
            lines.append("\n ").append(index).append(": ").append(tomb.approach().name().toLowerCase(Locale.ROOT)).append(", door ")
                    .append(door[0]).append(' ').append(door[1]).append(' ').append(door[2]).append(", ").append(tomb.chambers().size()).append(" chambers");
        }
        context.getSource().sendSuccess(() -> Component.literal(lines.toString()), false);
        return tombs.size();
    }

    private static LiteralArgumentBuilder<CommandSourceStack> flock()
    {
        return literal("flock")
                .executes(context -> goToFlock(context, -1))
                .then(argument("dominion", IntegerArgumentType.integer(0, ShoresLanding.DOMINIONS - 1))
                        .executes(context -> goToFlock(context, IntegerArgumentType.getInteger(context, "dominion"))))
                .then(literal("startle").executes(ShoresCommands::startleFlock))
                .then(literal("settle").executes(ShoresCommands::settleFlocks))
                .then(literal("where").executes(ShoresCommands::whereFlocks));
    }

    private static LiteralArgumentBuilder<CommandSourceStack> survey()
    {
        return literal("survey").executes(context -> toSurvey(context, -1))
                .then(argument("mark", IntegerArgumentType.integer(0)).executes(context -> toSurvey(context, IntegerArgumentType.getInteger(context, "mark"))));
    }

    /** Onto the sealed dominion's landing facing the survey's first cairn, or beside one of its marks facing it. */
    private static int toSurvey(CommandContext<CommandSourceStack> context, int index) throws CommandSyntaxException
    {
        var player = context.getSource().getPlayerOrException();
        var level = VoidShores.level(context.getSource().getServer());
        if (level == null)
            return 0;
        var survey = ShoresPlan.of(level.getSeed()).survey();
        var marks = survey.marks();
        if (index < 0)
        {
            VoidShores.arrive(player, ShoresLanding.SEALED);
            context.getSource().sendSuccess(() -> Component.literal("On the sealed landing; the survey runs " + marks.size() + " marks to the camp"), true);
            return 1;
        }
        if (index >= marks.size())
        {
            context.getSource().sendFailure(Component.literal("The survey has only " + marks.size() + " marks"));
            return 0;
        }
        var mark = marks.get(index);
        level.getChunk(mark.x() >> 4, mark.z() >> 4);
        // Two blocks east of it, looking west at it
        int x = mark.x() + 2;
        int top = ShoresTerrain.writtenTop(ShoresPlan.of(level.getSeed()), x, mark.z());
        TeleportUtil.teleport(player, level, new Vec3(x + 0.5, top + 1, mark.z() + 0.5), 90, 10);
        context.getSource().sendSuccess(() -> Component.literal("Beside the survey's " + (mark.cairn() ? "cairn" : "stake") + " " + index + " of " + marks.size()
                                                                 + " at " + mark.x() + " " + mark.y() + " " + mark.z()), true);
        return 1;
    }

    private static LiteralArgumentBuilder<CommandSourceStack> felled()
    {
        return literal("felled").executes(context -> toFelled(context, 0))
                .then(argument("index", IntegerArgumentType.integer(0)).executes(context -> toFelled(context, IntegerArgumentType.getInteger(context, "index"))));
    }

    /** Before one of the automatons felled about the sealed throne, facing it: the hulks in its walls first, those along its way last. */
    private static int toFelled(CommandContext<CommandSourceStack> context, int index) throws CommandSyntaxException
    {
        var player = context.getSource().getPlayerOrException();
        var level = VoidShores.level(context.getSource().getServer());
        if (level == null)
        {
            context.getSource().sendFailure(Component.literal("The Shores are not loaded"));
            return 0;
        }
        var plan = ShoresPlan.of(level.getSeed());
        var citadel = plan.citadel(ShoresLanding.SEALED);
        var felled = citadel.felled();
        if (index >= felled.size())
        {
            context.getSource().sendFailure(Component.literal("Only " + felled.size() + " lie about the sealed throne"));
            return 0;
        }
        var mess = felled.get(index);
        level.getChunk(mess.x() >> 4, mess.z() >> 4);
        double x = mess.x() + 0.5;
        double z = mess.z() + 0.5;
        // From the way's axis for one beside it, and out on the forecourt for one in a wall facing it
        double fromX = mess.facing() == Compass.SOUTH ? x : citadel.axis() + 0.5;
        double fromZ = mess.facing() == Compass.SOUTH ? z + 6 : z;
        int floor = citadel.floorAt(-Mth.floor(fromZ));
        float yaw = (float) (Mth.atan2(-(x - fromX), z - fromZ) * Mth.RAD_TO_DEG);
        double up = mess.y() + (mess.pose().hulk() ? 3.5 : 0.5) - floor - player.getEyeHeight();
        float pitch = (float) (-Mth.atan2(up, Math.hypot(x - fromX, z - fromZ)) * Mth.RAD_TO_DEG);
        TeleportUtil.teleport(player, level, new Vec3(fromX, floor, fromZ), yaw, pitch);
        context.getSource().sendSuccess(() -> Component.literal("Before the " + mess.pose().getSerializedName() + " one, " + index + " of " + felled.size() + ", at "
                                                                 + mess.x() + " " + mess.y() + " " + mess.z()), true);
        return 1;
    }

    private static LiteralArgumentBuilder<CommandSourceStack> islet()
    {
        return literal("islet")
                .then(literal("west").executes(context -> toIslet(context, true, false))
                        .then(literal("top").executes(context -> toIslet(context, true, true))))
                .then(literal("east").executes(context -> toIslet(context, false, false))
                        .then(literal("top").executes(context -> toIslet(context, false, true))));
    }

    /** Before the door of the snapped tower on the last islet off one end, or on its top looking down its chain. */
    private static int toIslet(CommandContext<CommandSourceStack> context, boolean west, boolean top) throws CommandSyntaxException
    {
        var player = context.getSource().getPlayerOrException();
        var level = VoidShores.level(context.getSource().getServer());
        if (level == null)
            return 0;
        var tower = ShoresPlan.of(level.getSeed()).isletTower(west);
        if (tower == null)
        {
            context.getSource().sendFailure(Component.literal("No islet off the " + (west ? "west" : "east") + " end holds a tower"));
            return 0;
        }
        var mooring = tower.mooring();
        level.getChunk(mooring.x() >> 4, -mooring.south() >> 4);
        if (top)
            TeleportUtil.teleport(player, level, new Vec3(mooring.x() + 0.5, mooring.deck(), mooring.chain().firstZ() - 0.5), 0, 30);
        else
        {
            int[] door = mooring.door();
            TeleportUtil.teleport(player, level, new Vec3(door[0] + 0.5, door[1], door[2] - 2.5), 0, 0);
        }
        context.getSource().sendSuccess(() -> Component.literal("At the snapped tower off the " + (west ? "west" : "east") + " end, at " + mooring.x() + " "
                                                                 + -mooring.south()), true);
        return 1;
    }

    private static LiteralArgumentBuilder<CommandSourceStack> dredge()
    {
        return literal("dredge").executes(context -> toDredge(context, false))
                .then(literal("chain").executes(context -> toDredge(context, true)))
                .then(literal("forget").executes(context ->
                {
                    net.voxelindustry.voidheart.common.content.shores.dredge.Dredging.forget();
                    context.getSource().sendSuccess(() -> Component.literal("Every stretch of the drift gives again"), true);
                    return 1;
                }));
    }

    /**
     * To the strand's last row of land in the dominion the player stands in, facing out over the sea, or onto the first of its moorings' chains holding a
     * world, out over the sea; and a grapnel to dredge with, for whoever holds none.
     */
    private static int toDredge(CommandContext<CommandSourceStack> context, boolean chain) throws CommandSyntaxException
    {
        var player = context.getSource().getPlayerOrException();
        var level = VoidShores.level(context.getSource().getServer());
        if (level == null)
            return 0;
        var plan = ShoresPlan.of(level.getSeed());
        int dominion = player.level() == level ? Math.max(0, VoidShores.dominionAt(player.getBlockX())) : ShoresLanding.SEALED;
        Vec3 at = null;
        if (chain)
        {
            for (var mooring : plan.moorings(dominion).moorings())
            {
                var links = mooring.chain();
                for (int cell = 0; cell < links.cells() && at == null; cell++)
                {
                    int z = links.firstZ() + cell;
                    if (mooring.world() != null && ShoresTerrain.top(plan, links.x(), z) == ShoresTerrain.NONE)
                    {
                        int out = Math.min(cell + 4, links.cells() - 1);
                        at = new Vec3(links.x() + 0.5, links.halves(out) / 2.0 + 0.05, links.firstZ() + out + 0.5);
                    }
                }
                if (at != null)
                    break;
            }
        }
        else
        {
            int x = VoidShores.landing(dominion).getX() + 24;
            for (int inland = -16; inland < 40 && at == null; inland++)
            {
                if (ShoresTerrain.top(plan, x, -inland) != ShoresTerrain.NONE)
                    at = new Vec3(x + 0.5, ShoresTerrain.writtenTop(plan, x, -inland) + 1, -inland + 0.5);
            }
        }
        if (at == null)
        {
            context.getSource().sendFailure(Component.literal("Found nowhere to dredge from in dominion " + dominion));
            return 0;
        }
        level.getChunk(BlockPos.containing(at));
        TeleportUtil.teleport(player, level, at, 0, 30);
        boolean holds = player.getInventory().contains(stack -> stack.is(net.voxelindustry.voidheart.common.setup.VoidHeartItems.GRAPNEL));
        if (!holds)
            player.getInventory().add(new net.minecraft.world.item.ItemStack(net.voxelindustry.voidheart.common.setup.VoidHeartItems.GRAPNEL));
        var where = at;
        context.getSource().sendSuccess(() -> Component.literal((chain ? "On a mooring's chain" : "At the strand's edge") + " over the sea at "
                                                                 + (int) where.x + " " + (int) where.y + " " + (int) where.z), true);
        return 1;
    }

    private static LiteralArgumentBuilder<CommandSourceStack> border()
    {
        return literal("border").executes(context -> toBorder(context, -1))
                .then(argument("border", IntegerArgumentType.integer(1, ShoresLanding.DOMINIONS - 1))
                        .executes(context -> toBorder(context, IntegerArgumentType.getInteger(context, "border"))))
                .then(literal("where").executes(ShoresCommands::whereBorder))
                .then(literal("pay").executes(context -> tollBorder(context, true)))
                .then(literal("refuse").executes(context -> tollBorder(context, false)))
                .then(literal("forget").executes(context ->
                {
                    net.voxelindustry.voidheart.common.content.shores.hold.BorderHolds.forget(context.getSource().getPlayerOrException());
                    context.getSource().sendSuccess(() -> Component.literal("Every hold has forgotten what you paid and refused"), true);
                    return 1;
                }));
    }

    /**
     * Stands the caller on the track west of a border's crossing, the nearest one's with no border given: before a hold's gate, two blocks out from its
     * Taken, or at the foot of a span's west approach, facing east along it.
     */
    private static int toBorder(CommandContext<CommandSourceStack> context, int border) throws CommandSyntaxException
    {
        var player = context.getSource().getPlayerOrException();
        var level = VoidShores.level(context.getSource().getServer());
        if (level == null)
            return 0;
        if (border < 0)
            border = Math.clamp(net.voxelindustry.voidheart.common.content.shores.hold.BorderHolds.borderNear(player.level() == level ? player.getX() : 0), 1,
                    ShoresLanding.DOMINIONS - 1);
        var plan = ShoresPlan.of(level.getSeed());
        var crossing = plan.crossing(border);
        int x, z;
        if (crossing instanceof net.voxelindustry.voidheart.common.world.shores.ShoresHold hold)
        {
            x = hold.wall() - 8;
            z = -hold.pass();
        }
        else if (crossing instanceof net.voxelindustry.voidheart.common.world.shores.ShoresBridge bridge)
        {
            x = bridge.west() - net.voxelindustry.voidheart.common.world.shores.ShoresBridge.APPROACH;
            z = -bridge.pass();
        }
        else
        {
            int line = ShoresTerrain.WEST + border * VoidShores.DOMINION_WIDTH;
            int at = border;
            context.getSource().sendFailure(Component.literal("Nothing crosses border " + at + " at " + line));
            return 0;
        }
        level.getChunk(x >> 4, z >> 4);
        int top = ShoresTerrain.writtenTop(plan, x, z);
        TeleportUtil.teleport(player, level, new Vec3(x + 0.5, top + 1, z + 0.5), -90, 0);
        String what = crossing instanceof net.voxelindustry.voidheart.common.world.shores.ShoresHold ? "hold" : "span";
        int at = border;
        context.getSource().sendSuccess(() -> Component.literal("Before the " + what + " on border " + at + ", facing east"), true);
        return 1;
    }

    private static int whereBorder(CommandContext<CommandSourceStack> context) throws CommandSyntaxException
    {
        var player = context.getSource().getPlayerOrException();
        var level = VoidShores.level(context.getSource().getServer());
        if (level == null || player.level() != level)
        {
            context.getSource().sendFailure(Component.literal("Not on the Shores"));
            return 0;
        }
        int border = net.voxelindustry.voidheart.common.content.shores.hold.BorderHolds.borderNear(player.getX());
        var crossing = ShoresPlan.of(level.getSeed()).crossing(border);
        String line;
        if (crossing instanceof net.voxelindustry.voidheart.common.world.shores.ShoresHold hold)
        {
            boolean passes = net.voxelindustry.voidheart.common.content.shores.hold.BorderHolds.passes(level, player, border);
            boolean refused = net.voxelindustry.voidheart.common.content.shores.hold.BorderHolds.refused(level, player, border);
            line = "Hold on border " + border + ": wall at x " + hold.wall() + ", gate at z " + -hold.pass() + " floor " + hold.floor() + ", tower "
                   + (hold.towerInland() ? "inland" : "seaward") + " base " + hold.base() + ", toll box at " + java.util.Arrays.toString(hold.tollBox())
                   + "; you " + (passes ? "may pass" : refused ? "are refused" : "haven't paid") + (hold.atGate(player.getX(), player.getZ()) ? ", at its gate" : "");
        }
        else if (crossing instanceof net.voxelindustry.voidheart.common.world.shores.ShoresBridge bridge)
            line = "Span on border " + border + ": deck " + bridge.deck() + " from x " + bridge.west() + " to " + bridge.east() + " at z " + -bridge.pass() + ", "
                   + bridge.arches() + " arches";
        else
            line = "Nothing crosses border " + border;
        String said = line;
        context.getSource().sendSuccess(() -> Component.literal(said), false);
        return 1;
    }

    /** Pays the nearest hold's toll for the caller, or has it refuse them. */
    private static int tollBorder(CommandContext<CommandSourceStack> context, boolean pay) throws CommandSyntaxException
    {
        var player = context.getSource().getPlayerOrException();
        var level = VoidShores.level(context.getSource().getServer());
        if (level == null || player.level() != level)
        {
            context.getSource().sendFailure(Component.literal("Not on the Shores"));
            return 0;
        }
        int border = net.voxelindustry.voidheart.common.content.shores.hold.BorderHolds.borderNear(player.getX());
        if (ShoresPlan.of(level.getSeed()).hold(border) == null)
        {
            context.getSource().sendFailure(Component.literal("No hold stands on the nearest border, " + border));
            return 0;
        }
        if (pay)
            net.voxelindustry.voidheart.common.content.shores.hold.BorderHolds.pay(level, player, border);
        else
            net.voxelindustry.voidheart.common.content.shores.hold.BorderHolds.refuse(level, player, border);
        context.getSource().sendSuccess(() -> Component.literal((pay ? "Paid the toll at border " : "Refused at border ") + border), true);
        return 1;
    }

    private static LiteralArgumentBuilder<CommandSourceStack> flotsam()
    {
        var shape = literal("flotsam").executes(ShoresCommands::washFlotsam)
                .then(literal("crate").executes(context -> layFlotsam(context, net.voxelindustry.voidheart.common.content.shores.army.TakenOrigin.OVERWORLD)))
                .then(literal("case").executes(context -> layFlotsam(context, net.voxelindustry.voidheart.common.content.shores.army.TakenOrigin.DAEDALUS)))
                .then(literal("where").executes(ShoresCommands::whereFlotsam))
                .then(literal("crumble").executes(context -> flotsamEach(context, true)))
                .then(literal("dry").executes(context -> flotsamEach(context, false)))
                .then(literal("forget").executes(context ->
                {
                    net.voxelindustry.voidheart.common.content.shores.flotsam.FlotsamTides.forget();
                    context.getSource().sendSuccess(() -> Component.literal("The falling tide will wash up near everyone again"), true);
                    return 1;
                }));
        var bundle = literal("bundle").executes(context -> layFlotsam(context, null));
        for (var theme : net.voxelindustry.voidheart.common.world.dungeon.DungeonTheme.values())
        {
            var origin = net.voxelindustry.voidheart.common.content.shores.army.TakenOrigin.valueOf(theme.name());
            bundle.then(literal(theme.name().toLowerCase(java.util.Locale.ROOT)).executes(context -> layFlotsam(context, origin)));
        }
        return shape.then(bundle);
    }

    /** Washes up what a falling tide would leave near the caller, all at once whatever the tide, past the dominion's cap. */
    private static int washFlotsam(CommandContext<CommandSourceStack> context) throws CommandSyntaxException
    {
        var player = context.getSource().getPlayerOrException();
        var level = VoidShores.level(context.getSource().getServer());
        if (level == null || player.level() != level)
        {
            context.getSource().sendFailure(Component.literal("Not on the Shores"));
            return 0;
        }
        int laid = net.voxelindustry.voidheart.common.content.shores.flotsam.FlotsamTides.washNow(level, player.getBlockX());
        context.getSource().sendSuccess(() -> Component.literal("The tide left " + laid + " near " + player.getBlockX()), true);
        return laid;
    }

    /** Lays one bundle of a world, or a dungeon's picked at random, on the ground two blocks before the caller. */
    private static int layFlotsam(CommandContext<CommandSourceStack> context,
            net.voxelindustry.voidheart.common.content.shores.army.@org.jspecify.annotations.Nullable TakenOrigin origin) throws CommandSyntaxException
    {
        var player = context.getSource().getPlayerOrException();
        var level = VoidShores.level(context.getSource().getServer());
        if (level == null || player.level() != level)
        {
            context.getSource().sendFailure(Component.literal("Not on the Shores"));
            return 0;
        }
        var themes = net.voxelindustry.voidheart.common.world.dungeon.DungeonTheme.values();
        var world = origin != null ? origin
                : net.voxelindustry.voidheart.common.content.shores.army.TakenOrigin.valueOf(themes[level.getRandom().nextInt(themes.length)].name());
        var ahead = player.blockPosition().relative(player.getDirection(), 2);
        var at = new BlockPos(ahead.getX(), level.getHeight(net.minecraft.world.level.levelgen.Heightmap.Types.WORLD_SURFACE, ahead.getX(), ahead.getZ()),
                ahead.getZ());
        var pos = net.voxelindustry.voidheart.common.content.shores.flotsam.FlotsamTides.layNow(level, at, world);
        context.getSource().sendSuccess(() -> Component.literal("Laid a " + world.name().toLowerCase(java.util.Locale.ROOT) + " bundle at " + pos.getX() + " "
                                                                + pos.getY() + " " + pos.getZ()), true);
        return 1;
    }

    /** Lists the bundles lying loaded, opened or not. */
    private static int whereFlotsam(CommandContext<CommandSourceStack> context)
    {
        var level = VoidShores.level(context.getSource().getServer());
        if (level == null)
        {
            context.getSource().sendFailure(Component.literal("The Shores are not loaded"));
            return 0;
        }
        var lying = net.voxelindustry.voidheart.common.content.shores.flotsam.FlotsamTides.lying();
        var text = new StringBuilder(lying.size() + " unopened bundles lying loaded");
        for (var pos : lying)
            text.append("\n").append(pos.getX()).append(' ').append(pos.getY()).append(' ').append(pos.getZ());
        context.getSource().sendSuccess(() -> Component.literal(text.toString()), false);
        return lying.size();
    }

    /** Crumbles, or dries, every bundle lying loaded within 96 blocks of the caller. */
    private static int flotsamEach(CommandContext<CommandSourceStack> context, boolean crumble) throws CommandSyntaxException
    {
        var player = context.getSource().getPlayerOrException();
        var level = VoidShores.level(context.getSource().getServer());
        if (level == null || player.level() != level)
        {
            context.getSource().sendFailure(Component.literal("Not on the Shores"));
            return 0;
        }
        int count = net.voxelindustry.voidheart.common.content.shores.flotsam.FlotsamTides.each(level, player.blockPosition(), 96, crumble);
        context.getSource().sendSuccess(() -> Component.literal((crumble ? "Crumbled " : "Dried ") + count + " bundles"), true);
        return count;
    }

    /** How far inland of a flock's perch the player is stood to watch it against the sea, outside its startling reach. */
    private static final int FLOCK_STAND = 14;

    /** Stands the player on the strand inland of the nearest resting flock in their dominion, or the first of a dominion's, looking at it. */
    private static int goToFlock(CommandContext<CommandSourceStack> context, int asked) throws CommandSyntaxException
    {
        var player = context.getSource().getPlayerOrException();
        var level = VoidShores.level(context.getSource().getServer());
        if (level == null)
        {
            context.getSource().sendFailure(Component.literal("The Shores are not loaded"));
            return 0;
        }
        boolean onShores = player.level() == level;
        int dominion = asked >= 0 ? asked : onShores ? ShoresTerrain.dominionNear(player.getBlockX()) : 0;
        long now = level.getGameTime();
        int index = onShores && asked < 0 ? GullFlocks.nearestResting(level, dominion, player.getX(), player.getZ(), now) : -1;
        var flights = GullFlocks.flocks(level, dominion);
        if (index < 0)
        {
            for (int each = 0; each < flights.length && index < 0; each++)
                if (flights[each].resting(now))
                    index = each;
        }
        if (index < 0)
        {
            context.getSource().sendFailure(Component.literal("Dominion " + dominion + " has no flock resting"));
            return 0;
        }
        var flight = flights[index];
        var plan = ShoresPlan.of(level.getSeed());
        int standZ = flight.toZ() - FLOCK_STAND;
        int ground = ShoresTerrain.surface(plan, flight.toX(), standZ);
        double y = ground == ShoresTerrain.NONE ? flight.toY() : ground + 1;
        TeleportUtil.teleport(player, level, new Vec3(flight.toX() + 0.5, y, standZ + 0.5), 0, 10);
        ShoresConnections.forget(player);
        int shown = index;
        context.getSource().sendSuccess(() -> Component.literal("Flock " + shown + " of dominion " + dominion + ", " + flight.birds() + " birds, resting at "
                                                                + flight.toX() + " " + flight.toY() + " " + flight.toZ()), false);
        return 1;
    }

    /** Startles the resting flock nearest the caller, as a sprint near it would: it rises and its throne hears where. */
    private static int startleFlock(CommandContext<CommandSourceStack> context) throws CommandSyntaxException
    {
        var player = context.getSource().getPlayerOrException();
        var level = VoidShores.level(context.getSource().getServer());
        if (level == null || player.level() != level)
        {
            context.getSource().sendFailure(Component.literal("Not on the Shores"));
            return 0;
        }
        int dominion = ShoresTerrain.dominionNear(player.getBlockX());
        long now = level.getGameTime();
        int index = GullFlocks.nearestResting(level, dominion, player.getX(), player.getZ(), now);
        if (index < 0)
        {
            context.getSource().sendFailure(Component.literal("No flock rests in dominion " + dominion));
            return 0;
        }
        GullFlocks.startle(level, dominion, index, now);
        var flight = GullFlocks.flocks(level, dominion)[index];
        context.getSource().sendSuccess(() -> Component.literal("Startled flock " + index + "; it settles at " + flight.toX() + " " + flight.toY() + " "
                                                                + flight.toZ() + " in " + (flight.landed() - now) / 20 + " s"), true);
        return 1;
    }

    /** Sets every flock of the caller's dominion back on its first perch at once. */
    private static int settleFlocks(CommandContext<CommandSourceStack> context) throws CommandSyntaxException
    {
        var player = context.getSource().getPlayerOrException();
        var level = VoidShores.level(context.getSource().getServer());
        if (level == null || player.level() != level)
        {
            context.getSource().sendFailure(Component.literal("Not on the Shores"));
            return 0;
        }
        int dominion = ShoresTerrain.dominionNear(player.getBlockX());
        GullFlocks.settle(level, dominion);
        context.getSource().sendSuccess(() -> Component.literal("Every flock of dominion " + dominion + " rests on its first perch"), true);
        return 1;
    }

    /** Lists where each flock of the caller's dominion rests or flies. */
    private static int whereFlocks(CommandContext<CommandSourceStack> context) throws CommandSyntaxException
    {
        var player = context.getSource().getPlayerOrException();
        var level = VoidShores.level(context.getSource().getServer());
        if (level == null || player.level() != level)
        {
            context.getSource().sendFailure(Component.literal("Not on the Shores"));
            return 0;
        }
        int dominion = ShoresTerrain.dominionNear(player.getBlockX());
        long now = level.getGameTime();
        var flights = GullFlocks.flocks(level, dominion);
        var lines = new StringBuilder("Dominion " + dominion + "'s flocks:");
        for (int index = 0; index < flights.length; index++)
        {
            GullFlight.Flight flight = flights[index];
            lines.append("\n ").append(index).append(": ").append(flight.birds()).append(" birds ")
                    .append(flight.resting(now) ? "resting at " : "flying to ").append(flight.toX()).append(' ').append(flight.toY()).append(' ').append(flight.toZ());
        }
        context.getSource().sendSuccess(() -> Component.literal(lines.toString()), false);
        return flights.length;
    }

    private static LiteralArgumentBuilder<CommandSourceStack> mark()
    {
        return literal("mark")
                .executes(context -> goToMark(context, -1, -1))
                .then(argument("dominion", IntegerArgumentType.integer(0, ShoresLanding.DOMINIONS - 1))
                        .executes(context -> goToMark(context, IntegerArgumentType.getInteger(context, "dominion"), -1))
                        .then(argument("index", IntegerArgumentType.integer(0, ShoresMarks.MOST - 1))
                                .executes(context -> goToMark(context, IntegerArgumentType.getInteger(context, "dominion"),
                                        IntegerArgumentType.getInteger(context, "index")))))
                .then(literal("where").executes(ShoresCommands::whereMarks))
                .then(literal("fill").executes(ShoresCommands::fillTarn))
                .then(literal("kindle").executes(context -> tendAvenue(context, true)))
                .then(literal("snuff").executes(context -> tendAvenue(context, false)))
                .then(literal("count").executes(ShoresCommands::countAtField))
                .then(literal("refill").executes(ShoresCommands::refillBowls))
                .then(literal("fling").executes(ShoresCommands::flingAlms))
                .then(literal("toll").executes(ShoresCommands::tollBell))
                .then(literal("hush").executes(ShoresCommands::hushBells))
                .then(literal("urn").then(literal("reset").executes(ShoresCommands::resetUrn)));
    }

    /** Stands the player on a mark's pad to seaward of it, facing in: the nearest in their dominion, or in the first dominion whose marks are built. */
    private static int goToMark(CommandContext<CommandSourceStack> context, int asked, int index) throws CommandSyntaxException
    {
        var player = context.getSource().getPlayerOrException();
        var level = VoidShores.level(context.getSource().getServer());
        if (level == null)
        {
            context.getSource().sendFailure(Component.literal("The Shores are not loaded"));
            return 0;
        }
        var plan = ShoresPlan.of(level.getSeed());
        boolean onShores = player.level() == level;
        int here = onShores ? VoidShores.dominionAt(player.getBlockX()) : -1;
        int dominion = asked;
        if (dominion < 0)
            dominion = here >= 0 && !plan.marks(here).marks().isEmpty() ? here : plan.dominionOf(ShoresPilgrim.WEEPER);
        var marks = plan.marks(dominion).marks();
        if (marks.isEmpty())
        {
            context.getSource().sendFailure(Component.literal("Dominion " + dominion + " has no marks yet"));
            return 0;
        }
        ShoresMark mark;
        if (index >= 0)
        {
            if (index >= marks.size())
            {
                context.getSource().sendFailure(Component.literal("Dominion " + dominion + " has " + marks.size() + " marks"));
                return 0;
            }
            mark = marks.get(index);
        }
        else
        {
            boolean near = onShores && dominion == here;
            mark = marks.stream().min(Comparator.comparingDouble(each -> near ? player.distanceToSqr(each.x() + 0.5, player.getY(), each.z() + 0.5) : 0))
                    .orElseThrow();
        }
        if (mark instanceof BellFrame frame)
        {
            // Before its front step, looking up it through the piers to the bell
            int[] entry = frame.entry();
            TeleportUtil.teleport(player, level, new Vec3(entry[0] + 0.5, entry[1], entry[2] + 0.5), frame.head().toYRot(), MARK_LOOK_UP);
        }
        else if (mark instanceof CenserCourt court)
        {
            // On the land before its stair's top, looking down into the court
            int[] entry = court.entry();
            TeleportUtil.teleport(player, level, new Vec3(entry[0] + 0.5, entry[1], entry[2] + 0.5), court.head().toYRot(), MARK_LOOK_DOWN);
        }
        else if (mark instanceof AlmsShrine shrine)
        {
            // Before its flight's foot, looking up it to the table
            int[] entry = shrine.entry();
            TeleportUtil.teleport(player, level, new Vec3(entry[0] + 0.5, entry[1], entry[2] + 0.5), shrine.head().toYRot(), 0);
        }
        else if (mark instanceof TallyField field)
        {
            // On the edge of its patch at its foot, looking up its ranks to the ledger
            int[] entry = field.entry();
            TeleportUtil.teleport(player, level, new Vec3(entry[0] + 0.5, entry[1], entry[2] + 0.5), field.head().toYRot(), 0);
        }
        else if (mark instanceof LampAvenue avenue)
        {
            // Before its walk's foot, looking up it to the shrine
            int[] entry = avenue.entry();
            var head = avenue.head();
            TeleportUtil.teleport(player, level, new Vec3(entry[0] + 0.5 - head.getStepX(), entry[1], entry[2] + 0.5 - head.getStepZ()), head.toYRot(), 0);
        }
        else if (mark instanceof StoneBarque barque)
        {
            // In the gap in its side, looking into its hold
            int[] entry = barque.entry();
            TeleportUtil.teleport(player, level, new Vec3(entry[0] + 0.5, entry[1], entry[2] + 0.5),
                    Direction.getApproximateNearest(barque.x() - entry[0], 0, barque.z() - entry[2]).toYRot(), MARK_LOOK_DOWN);
        }
        else
        {
            int standZ = mark.z() + mark.reach() - MARK_STAND;
            var at = new Vec3(mark.x() + 0.5, ShoresTerrain.surface(plan, mark.x(), standZ) + 1, standZ + 0.5);
            TeleportUtil.teleport(player, level, at, FACING_INLAND, 0);
        }
        ShoresConnections.forget(player);
        int[] urn = mark.urn();
        var shown = mark;
        context.getSource().sendSuccess(() -> Component.literal(shown.pilgrim().getSerializedName() + " mark " + marks.indexOf(shown) + " at " + shown.x()
                + " " + shown.feet() + " " + shown.z() + ", urn at " + urn[0] + " " + urn[1] + " " + urn[2]
                + (shown instanceof WeepingStones stones ? ", " + stones.stones().size() + " stones round a hollow of " + stones.tarnCells().size() : "")
                + (shown instanceof StoneBarque barque ? ", " + barque.length() + " long, its bow " + barque.bow().getSerializedName() + ", a hold of "
                                                         + barque.holdCells().size() : "")
                + (shown instanceof LampAvenue avenue ? ", " + avenue.posts() + " posts a row, its walk running " + avenue.head().getSerializedName() : "")
                + (shown instanceof TallyField field ? ", " + field.stelae().size() + " stelae, its head running " + field.head().getSerializedName() : "")
                + (shown instanceof AlmsShrine shrine ? ", " + shrine.bowls().size() + " bowls on a dais " + (shrine.half() * 2 + 1) + " wide rising "
                                                        + shrine.rise() + ", its back to the " + shrine.head().getSerializedName() : "")
                + (shown instanceof CenserCourt court ? ", a court " + (court.half() * 2 + 1) + " wide sunk " + court.depth() + ", its stair going down "
                                                        + court.head().getSerializedName() : "")
                + (shown instanceof BellFrame frame ? ", a frame " + (frame.half() * 2 + 1) + " wide, its front looking "
                                                      + frame.head().getOpposite().getSerializedName() : "")), false);
        return 1;
    }

    /** How far in from a mark's reach the player is stood to look at it. */
    private static final int MARK_STAND = 3;
    /** How far down the player looks into a barque's hold from the gap in its side. */
    private static final float MARK_LOOK_DOWN = 25;
    /** How far up the player looks at a bell frame's bell from before its step. */
    private static final float MARK_LOOK_UP = -20;

    private static final double MARK_REACH = 48;

    private static @Nullable ShoresMark markNear(ServerLevel level, ServerPlayer player)
    {
        int dominion = player.level() == level ? VoidShores.dominionAt(player.getBlockX()) : -1;
        if (dominion < 0)
            return null;
        return ShoresPlan.of(level.getSeed()).marks(dominion).near(player.getX(), player.getZ(), MARK_REACH);
    }

    /** Lists the marks of the player's dominion: where each stands and where its urn is. */
    private static int whereMarks(CommandContext<CommandSourceStack> context) throws CommandSyntaxException
    {
        var player = context.getSource().getPlayerOrException();
        var level = VoidShores.level(context.getSource().getServer());
        if (level == null)
        {
            context.getSource().sendFailure(Component.literal("The Shores are not loaded"));
            return 0;
        }
        int dominion = player.level() == level ? VoidShores.dominionAt(player.getBlockX()) : 0;
        if (dominion < 0)
        {
            context.getSource().sendFailure(Component.literal("Not within any dominion"));
            return 0;
        }
        var marks = ShoresPlan.of(level.getSeed()).marks(dominion).marks();
        var lines = new StringBuilder("Dominion " + dominion + " marks:");
        for (int index = 0; index < marks.size(); index++)
        {
            var mark = marks.get(index);
            int[] urn = mark.urn();
            lines.append("\n ").append(index).append(": ").append(mark.pilgrim().getSerializedName()).append(" at ").append(mark.x()).append(' ')
                    .append(mark.feet()).append(' ').append(mark.z()).append(", urn ").append(urn[0]).append(' ').append(urn[1]).append(' ').append(urn[2]);
        }
        context.getSource().sendSuccess(() -> Component.literal(lines.toString()), false);
        return marks.size();
    }

    /** Fills the nearest Weeper's tarn to its rim at once, while the Weeping falls on it. */
    private static int fillTarn(CommandContext<CommandSourceStack> context) throws CommandSyntaxException
    {
        var player = context.getSource().getPlayerOrException();
        var level = VoidShores.level(context.getSource().getServer());
        var mark = level == null ? null : markNear(level, player);
        if (!(mark instanceof WeepingStones stones))
        {
            context.getSource().sendFailure(Component.literal("No weeping stones near"));
            return 0;
        }
        int laid = WeepingTarns.soak(level, stones);
        if (laid == 0 && ShoresWeepingEffects.weeping(stones.x()) <= 0)
        {
            context.getSource().sendFailure(Component.literal("No Weeping falls there: call one with /voidheart shores weep"));
            return 0;
        }
        context.getSource().sendSuccess(() -> Component.literal("Filled the tarn with " + laid + " pools"), true);
        return laid;
    }

    /** Kindles every cold lamp of the nearest avenue at once, or puts every one out. */
    private static int tendAvenue(CommandContext<CommandSourceStack> context, boolean kindle) throws CommandSyntaxException
    {
        var player = context.getSource().getPlayerOrException();
        var level = VoidShores.level(context.getSource().getServer());
        var mark = level == null ? null : markNear(level, player);
        if (!(mark instanceof LampAvenue avenue))
        {
            context.getSource().sendFailure(Component.literal("No lamp avenue near"));
            return 0;
        }
        for (int[] lamp : avenue.lamps())
        {
            var pos = new BlockPos(lamp[0], lamp[1], lamp[2]);
            if (kindle)
                AvenueLampBlock.kindle(level, pos);
            else
                AvenueLampBlock.snuff(level, pos);
        }
        context.getSource().sendSuccess(() -> Component.literal((kindle ? "Kindled " : "Snuffed ") + avenue.lamps().size() + " lamps"), true);
        return avenue.lamps().size();
    }

    /** Hangs a stelae field's count over the caller at once, as if they had lingered; it only runs for a survival player in a field's dominion. */
    private static int countAtField(CommandContext<CommandSourceStack> context) throws CommandSyntaxException
    {
        var player = context.getSource().getPlayerOrException();
        var level = VoidShores.level(context.getSource().getServer());
        if (level == null || player.level() != level || TallyFields.near(level, player.getX(), player.getZ()) == null)
        {
            context.getSource().sendFailure(Component.literal("No stelae field near"));
            return 0;
        }
        TallyFields.count(level, player);
        context.getSource().sendSuccess(() -> Component.literal("Counted, " + FieldCount.runsOut() / 20 + " s to run out"
                                                                + (player.isCreative() ? "; it fades at once in creative" : "")), true);
        return 1;
    }

    /** Heaps every bowl of the nearest alms table again and forgets who took from its urn. */
    private static int refillBowls(CommandContext<CommandSourceStack> context) throws CommandSyntaxException
    {
        var player = context.getSource().getPlayerOrException();
        var level = VoidShores.level(context.getSource().getServer());
        var mark = level == null ? null : markNear(level, player);
        if (!(mark instanceof AlmsShrine shrine))
        {
            context.getSource().sendFailure(Component.literal("No alms table near"));
            return 0;
        }
        for (int[] bowl : shrine.bowls())
            AlmsBowlBlock.heap(level, new BlockPos(bowl[0], bowl[1], bowl[2]));
        AlmsShrines.forget();
        context.getSource().sendSuccess(() -> Component.literal("Heaped " + shrine.bowls().size() + " bowls; every take forgotten"), true);
        return shrine.bowls().size();
    }

    /** Flings a handful from the nearest alms table's nearest heaped bowl round the caller, as greed would. */
    private static int flingAlms(CommandContext<CommandSourceStack> context) throws CommandSyntaxException
    {
        var player = context.getSource().getPlayerOrException();
        var level = VoidShores.level(context.getSource().getServer());
        var mark = level == null ? null : markNear(level, player);
        if (!(mark instanceof AlmsShrine shrine))
        {
            context.getSource().sendFailure(Component.literal("No alms table near"));
            return 0;
        }
        if (!AlmsShrines.fling(level, shrine, player))
        {
            context.getSource().sendFailure(Component.literal("Every bowl is empty"));
            return 0;
        }
        context.getSource().sendSuccess(() -> Component.literal("Flung a handful" + (player.isCreative() ? "; it never bites in creative" : "")), true);
        return 1;
    }

    /** Tolls the nearest bell frame's bell as a pull on its rope would, still or not, luring the heralds near and calling the muster to it. */
    private static int tollBell(CommandContext<CommandSourceStack> context) throws CommandSyntaxException
    {
        var player = context.getSource().getPlayerOrException();
        var level = VoidShores.level(context.getSource().getServer());
        var mark = level == null ? null : markNear(level, player);
        if (!(mark instanceof BellFrame frame))
        {
            context.getSource().sendFailure(Component.literal("No bell frame near"));
            return 0;
        }
        int[] bell = frame.bell();
        if (!(level.getBlockEntity(new BlockPos(bell[0], bell[1], bell[2])) instanceof GreatBellTile tile))
        {
            context.getSource().sendFailure(Component.literal("The bell at " + bell[0] + " " + bell[1] + " " + bell[2] + " is not there"));
            return 0;
        }
        BellTolls.toll(level, tile, level.getGameTime());
        context.getSource().sendSuccess(() -> Component.literal("Tolled the bell at " + bell[0] + " " + bell[1] + " " + bell[2]), true);
        return 1;
    }

    /** Lets every bell within reach of the caller swing again at once, and frees the heralds they lured. */
    private static int hushBells(CommandContext<CommandSourceStack> context) throws CommandSyntaxException
    {
        var player = context.getSource().getPlayerOrException();
        var level = VoidShores.level(context.getSource().getServer());
        if (level == null || player.level() != level)
        {
            context.getSource().sendFailure(Component.literal("Not on the Shores"));
            return 0;
        }
        int hushed = BellTolls.hush(level, player.blockPosition(), (int) MARK_REACH);
        context.getSource().sendSuccess(() -> Component.literal("Hushed " + hushed + " bells; every herald freed"), true);
        return hushed;
    }

    /** Sets the nearest mark's urn's lid back on over a fresh roll of its table. */
    private static int resetUrn(CommandContext<CommandSourceStack> context) throws CommandSyntaxException
    {
        var player = context.getSource().getPlayerOrException();
        var level = VoidShores.level(context.getSource().getServer());
        var mark = level == null ? null : markNear(level, player);
        if (mark == null)
        {
            context.getSource().sendFailure(Component.literal("No mark near"));
            return 0;
        }
        int[] urn = mark.urn();
        if (!(level.getBlockEntity(new BlockPos(urn[0], urn[1], urn[2])) instanceof PaleUrnTile tile))
        {
            context.getSource().sendFailure(Component.literal("The urn at " + urn[0] + " " + urn[1] + " " + urn[2] + " is not there"));
            return 0;
        }
        tile.reset(level, PaleUrnTile.table(mark.pilgrim()));
        AlmsShrines.forget();
        context.getSource().sendSuccess(() -> Component.literal("Set the urn's lid back on"), true);
        return 1;
    }

    private static LiteralArgumentBuilder<CommandSourceStack> mooring()
    {
        var node = literal("mooring");
        mooringChoices(node, MooringPlace.DOOR);
        for (var place : List.of(MooringPlace.TOP, MooringPlace.WORLD))
        {
            var sub = literal(place.name().toLowerCase(Locale.ROOT));
            mooringChoices(sub, place);
            node.then(sub);
        }
        return node;
    }

    private static void mooringChoices(LiteralArgumentBuilder<CommandSourceStack> node, MooringPlace place)
    {
        node.executes(context -> goToMooring(context, place, MooringChoice.ANY, -1))
                .then(argument("dominion", IntegerArgumentType.integer(0, ShoresLanding.DOMINIONS - 1))
                        .executes(context -> goToMooring(context, place, MooringChoice.ANY, IntegerArgumentType.getInteger(context, "dominion"))));
        for (var choice : MooringChoice.values())
        {
            if (choice == MooringChoice.ANY)
                continue;
            node.then(literal(choice.name().toLowerCase(Locale.ROOT)).executes(context -> goToMooring(context, place, choice, -1))
                    .then(argument("dominion", IntegerArgumentType.integer(0, ShoresLanding.DOMINIONS - 1))
                            .executes(context -> goToMooring(context, place, choice, IntegerArgumentType.getInteger(context, "dominion")))));
        }
    }

    /**
     * Stands the player at the nearest mooring of a kind, in their dominion or the one asked for, or the first dominion holding one: before its tower's
     * door facing it, on its top facing the sea, or on its world's landing facing into it; and names where the world's chests lie.
     */
    private static int goToMooring(CommandContext<CommandSourceStack> context, MooringPlace place, MooringChoice choice, int asked)
            throws CommandSyntaxException
    {
        var player = context.getSource().getPlayerOrException();
        var level = VoidShores.level(context.getSource().getServer());
        if (level == null)
        {
            context.getSource().sendFailure(Component.literal("The Shores are not loaded"));
            return 0;
        }
        boolean onShores = player.level().dimension() == VoidShores.WORLD_KEY;
        int here = onShores ? VoidShores.dominionAt(player.getBlockX()) : -1;
        var plan = ShoresPlan.of(level.getSeed());
        ShoresMooring mooring = null;
        for (int offset = 0; offset < ShoresLanding.DOMINIONS && mooring == null; offset++)
        {
            int dominion = asked >= 0 ? asked : (Math.max(here, 0) + offset) % ShoresLanding.DOMINIONS;
            boolean near = onShores && dominion == here;
            mooring = plan.moorings(dominion).moorings().stream()
                    .filter(choice::takes)
                    .filter(each -> place != MooringPlace.WORLD || each.world() != null)
                    .min(Comparator.comparingDouble(each -> near ? Math.abs(player.getX() - each.x()) : 0))
                    .orElse(null);
            if (asked >= 0)
                break;
        }
        if (mooring == null || place == MooringPlace.WORLD && mooring.world() == null)
        {
            context.getSource().sendFailure(Component.literal("No " + choice.name().toLowerCase(Locale.ROOT) + " mooring"
                    + (place == MooringPlace.WORLD ? " holding a world" : "") + (asked >= 0 ? " in dominion " + asked : "")));
            return 0;
        }
        Vec3 at;
        float yaw;
        switch (place)
        {
            case DOOR ->
            {
                int[] door = mooring.door();
                at = new Vec3(door[0] + 1, door[1], door[2] - 2.5);
                yaw = FACING_SEAWARD;
            }
            case TOP ->
            {
                at = new Vec3(mooring.x() + 0.5, mooring.deck(), mooring.chain().firstZ() + 0.5);
                yaw = FACING_SEAWARD;
            }
            default ->
            {
                int[] entry = mooring.world().entry();
                at = new Vec3(entry[0] + 0.5, entry[1], entry[2] + 0.5);
                yaw = FACING_SEAWARD;
            }
        }
        TeleportUtil.teleport(player, level, at, yaw, 0);
        ShoresConnections.forget(player);
        var world = mooring.world();
        String said = world == null ? "Snapped mooring at x " + mooring.x()
                      : world.kind().name().toLowerCase(Locale.ROOT) + " moored at x " + mooring.x() + ", " + mooring.stands().size() + " creatures, chests at "
                        + world.chests().stream().map(chest -> chest[0] + " " + chest[1] + " " + chest[2]).collect(Collectors.joining(", "));
        context.getSource().sendSuccess(() -> Component.literal(said), false);
        return 1;
    }

    /** Stands the player on the sand seaward of the nearest wreck of a kind, facing inland onto it, and names where its chests lie. */
    private static int goToWreck(CommandContext<CommandSourceStack> context, WreckChoice choice, int asked) throws CommandSyntaxException
    {
        var player = context.getSource().getPlayerOrException();
        var level = VoidShores.level(context.getSource().getServer());
        if (level == null)
        {
            context.getSource().sendFailure(Component.literal("The Shores are not loaded"));
            return 0;
        }
        boolean onShores = player.level().dimension() == VoidShores.WORLD_KEY;
        int here = onShores ? VoidShores.dominionAt(player.getBlockX()) : -1;
        int dominion = asked >= 0 ? asked : Math.max(here, 0);
        var plan = ShoresPlan.of(level.getSeed());
        boolean near = onShores && dominion == here;
        var wreck = plan.wrecks(dominion).wrecks().stream()
                .filter(choice::takes)
                .min(Comparator.comparingDouble(each -> near ? player.distanceToSqr((each.minX() + each.maxX()) / 2D, player.getY(),
                        (each.minZ() + each.maxZ()) / 2D) : 0))
                .orElse(null);
        if (wreck == null)
        {
            context.getSource().sendFailure(Component.literal("Dominion " + dominion + " has no " + choice.name().toLowerCase(Locale.ROOT) + " wreck"));
            return 0;
        }
        int x = (wreck.minX() + wreck.maxX()) / 2;
        int z = wreck.maxZ() + 1;
        int top = ShoresTerrain.writtenTop(plan, x, z);
        TeleportUtil.teleport(player, level, new Vec3(x + 0.5, (top == ShoresTerrain.NONE ? wreck.maxY() : top) + 1, z + 0.5), FACING_INLAND, 0);
        ShoresConnections.forget(player);
        var chests = wreck.chests().stream().map(chest -> chest[0] + " " + chest[1] + " " + chest[2]).collect(Collectors.joining(", "));
        context.getSource().sendSuccess(() -> Component.literal((wreck.tide() ? "Tide " : "") + wreck.kind().name().toLowerCase(Locale.ROOT)
                + " wreck, chests at " + chests), false);
        return 1;
    }

    private static int goTo(CommandContext<CommandSourceStack> context, Place place, int asked) throws CommandSyntaxException
    {
        var player = context.getSource().getPlayerOrException();
        var level = VoidShores.level(context.getSource().getServer());
        if (level == null)
        {
            context.getSource().sendFailure(Component.literal("The Shores are not loaded"));
            return 0;
        }
        int here = player.level().dimension() == VoidShores.WORLD_KEY ? VoidShores.dominionAt(player.getBlockX()) : -1;
        int dominion = asked >= 0 ? asked : Math.max(here, 0);
        var plan = ShoresPlan.of(level.getSeed());
        var citadel = plan.citadel(dominion);
        var muster = plan.muster(dominion);
        if (muster == null && (place == Place.MUSTER || place == Place.KILN || place == Place.ARMY || place == Place.PEN || place == Place.HERALD))
        {
            context.getSource().sendFailure(Component.literal("Dominion " + dominion + " has no muster"));
            return 0;
        }
        int[] at = switch (place)
        {
            case MUSTER -> muster.beforeGate();
            case KILN -> muster.beforeKiln(0);
            // On the drill yard's road north of the companies, facing their ranks
            case ARMY -> new int[] { muster.axis(), muster.terraces().getLast().level(), -(muster.terraces().getLast().north() - ARMY_BEFORE) };
            // On the parapet along the first pen's seaward rim, looking down into it
            case PEN -> new int[] { muster.pits().getFirst()[0], muster.pits().getFirst()[1] + ShoresMuster.PIT_DEEP + 1, muster.pits().getFirst()[2] + PEN_BEFORE };
            // On the road just inside the gatehouse, looking up at the nearest herald east of it on the seaward wall
            case HERALD -> new int[] { muster.axis(), muster.floorAt(ShoresMuster.CAMP_START + HERALD_BEFORE), -(ShoresMuster.CAMP_START + HERALD_BEFORE) };
            case WAY -> new int[] { citadel.axis(), citadel.floorAt(ShoresCitadel.WAY_START), -ShoresCitadel.WAY_START + 2 };
            case CITADEL -> new int[] { citadel.axis(), citadel.level(), -(citadel.forecourt() + 2) };
            case THRONE -> citadel.beforeThrone();
        };
        float yaw = place == Place.KILN ? (at[3] > 0 ? FACING_EAST : FACING_WEST) : place == Place.ARMY ? FACING_SEAWARD : place == Place.HERALD ? HERALD_YAW
                : FACING_INLAND;
        float pitch = place == Place.PEN ? PEN_PITCH : place == Place.HERALD ? HERALD_PITCH : 0;
        TeleportUtil.teleport(player, level, new Vec3(at[0] + 0.5, at[1], at[2] + 0.5), yaw, pitch);
        ShoresConnections.forget(player);
        return 1;
    }

    /** How far south of a gate's face the relief command stands the player, looking up at its frieze. */
    private static final int RELIEF_BACK = 16;

    private static LiteralArgumentBuilder<CommandSourceStack> relief(String name, boolean fromLast)
    {
        return literal("relief").then(literal(name).executes(context -> relief(context, fromLast, -1))
                .then(argument("dominion", IntegerArgumentType.integer(0, ShoresLanding.DOMINIONS - 1))
                        .executes(context -> relief(context, fromLast, IntegerArgumentType.getInteger(context, "dominion")))));
    }

    /** Stands the player on the way south of a gate, looking up at the frieze over it. */
    private static int relief(CommandContext<CommandSourceStack> context, boolean fromLast, int asked) throws CommandSyntaxException
    {
        var player = context.getSource().getPlayerOrException();
        var level = VoidShores.level(context.getSource().getServer());
        if (level == null)
        {
            context.getSource().sendFailure(Component.literal("The Shores are not loaded"));
            return 0;
        }
        int here = player.level().dimension() == VoidShores.WORLD_KEY ? VoidShores.dominionAt(player.getBlockX()) : -1;
        int dominion = asked >= 0 ? asked : Math.max(here, 0);
        var plan = ShoresPlan.of(level.getSeed());
        var frieze = plan.citadel(dominion).friezes().stream().filter(each -> each.fromLast() == fromLast).findFirst().orElse(null);
        if (frieze == null)
        {
            context.getSource().sendFailure(Component.literal("Dominion " + dominion + "'s way has a single gate"));
            return 0;
        }
        double atX = frieze.x() + ShoresRelief.COLUMNS / 2D;
        double atY = frieze.y() + 1;
        double atZ = frieze.z() + 1;
        int x = (int) Math.floor(atX);
        int z = frieze.z() + RELIEF_BACK;
        int top = ShoresTerrain.writtenTop(plan, x, z);
        double feet = (top == ShoresTerrain.NONE ? frieze.y() - ShoresRelief.ROWS : top) + 1;
        double dx = atX - (x + 0.5);
        double dy = atY - (feet + EYE);
        double dz = atZ - (z + 0.5);
        float yaw = (float) Math.toDegrees(Math.atan2(-dx, dz));
        float pitch = (float) -Math.toDegrees(Math.atan2(dy, Math.sqrt(dx * dx + dz * dz)));
        TeleportUtil.teleport(player, level, new Vec3(x + 0.5, feet, z + 0.5), yaw, pitch);
        ShoresConnections.forget(player);
        return 1;
    }

    private static final int SOAK_REACH = 16;

    private static LiteralArgumentBuilder<CommandSourceStack> soak()
    {
        return literal("soak").executes(context -> soak(context, SOAK_REACH))
                .then(argument("radius", IntegerArgumentType.integer(1, 64)).executes(context -> soak(context, IntegerArgumentType.getInteger(context, "radius"))));
    }

    /** Soaks at once the black glass round the player that the tide would soak now, skipping the random ticks it waits on. */
    private static int soak(CommandContext<CommandSourceStack> context, int radius) throws CommandSyntaxException
    {
        var player = context.getSource().getPlayerOrException();
        if (!(player.level() instanceof ServerLevel level) || level.dimension() != VoidShores.WORLD_KEY)
        {
            context.getSource().sendFailure(Component.literal("Only the Shores' tide soaks black glass"));
            return 0;
        }
        int soaked = 0;
        for (var pos : BlockPos.betweenClosed(player.blockPosition().offset(-radius, -radius, -radius), player.blockPosition().offset(radius, radius, radius)))
        {
            if (BlackGlassBlock.soaks(level, pos))
            {
                level.setBlockAndUpdate(pos, ShoresContent.TIDE_GLASS.defaultBlockState());
                soaked++;
            }
        }
        int total = soaked;
        context.getSource().sendSuccess(() -> Component.literal("The tide soaked " + total + " black glass into tide glass"), false);
        return total;
    }

    private static LiteralArgumentBuilder<CommandSourceStack> folio()
    {
        var node = literal("folio");
        for (var folio : ShoresFolio.values())
            node.then(literal(folio.getSerializedName()).executes(context -> folio(context, folio)));
        return node;
    }

    /** Stands the player on open ground beside where a folio lies, facing it, and says where it is. */
    private static int folio(CommandContext<CommandSourceStack> context, ShoresFolio folio) throws CommandSyntaxException
    {
        var player = context.getSource().getPlayerOrException();
        var level = VoidShores.level(context.getSource().getServer());
        if (level == null)
        {
            context.getSource().sendFailure(Component.literal("The Shores are not loaded"));
            return 0;
        }
        int[] site = folio.site(ShoresPlan.of(level.getSeed()));
        if (site == null)
        {
            context.getSource().sendFailure(Component.literal("No chest on that strand holds the " + folio.getSerializedName() + " folio"));
            return 0;
        }
        var stand = beside(level, new BlockPos(site[0], site[1], site[2]));
        double dx = site[0] - stand.getX();
        double dz = site[2] - stand.getZ();
        float yaw = (float) Math.toDegrees(Math.atan2(-dx, dz));
        TeleportUtil.teleport(player, level, new Vec3(stand.getX() + 0.5, stand.getY(), stand.getZ() + 0.5), yaw, 20);
        ShoresConnections.forget(player);
        context.getSource().sendSuccess(() -> Component.literal("The " + folio.getSerializedName() + " folio lies at " + site[0] + " " + site[1] + " " + site[2]),
                false);
        return 1;
    }

    /** The nearest place beside a block where a player can stand, feet and head clear over solid ground, or over it if there is none. */
    private static BlockPos beside(ServerLevel level, BlockPos site)
    {
        for (int reach = 1; reach <= 3; reach++)
        {
            for (var offset : BlockPos.betweenClosed(-reach, -1, -reach, reach, 1, reach))
            {
                var feet = site.offset(offset);
                if (Math.max(Math.abs(offset.getX()), Math.abs(offset.getZ())) == reach && clear(level, feet) && clear(level, feet.above())
                        && !clear(level, feet.below()))
                    return feet.immutable();
            }
        }
        return site.above();
    }

    private static boolean clear(ServerLevel level, BlockPos pos)
    {
        return level.getBlockState(pos).getCollisionShape(level, pos).isEmpty();
    }

    /** Stands the player on the crater's floor before the wrecked transport's break, or in its hold before its vault's open door. */
    private static int transport(CommandContext<CommandSourceStack> context, boolean vault) throws CommandSyntaxException
    {
        var player = context.getSource().getPlayerOrException();
        var level = VoidShores.level(context.getSource().getServer());
        if (level == null)
        {
            context.getSource().sendFailure(Component.literal("The Shores are not loaded"));
            return 0;
        }
        var wreck = ShoresPlan.of(level.getSeed()).transport(ShoresLanding.SEALED);
        var at = vault ? wreck.beforeVault() : wreck.entrance();
        TeleportUtil.teleport(player, level, new Vec3(at[0] + 0.5, at[1], at[2] + 0.5), vault ? 0 : FACING_EAST, 0);
        ShoresConnections.forget(player);
        return 1;
    }

    /** Stands the player at the sealed dominion's camp's west edge, facing into it. */
    private static int camp(CommandContext<CommandSourceStack> context) throws CommandSyntaxException
    {
        var player = context.getSource().getPlayerOrException();
        var level = VoidShores.level(context.getSource().getServer());
        if (level == null)
        {
            context.getSource().sendFailure(Component.literal("The Shores are not loaded"));
            return 0;
        }
        var at = ShoresPlan.of(level.getSeed()).camp(ShoresLanding.SEALED).entrance();
        TeleportUtil.teleport(player, level, new Vec3(at[0] + 0.5, at[1], at[2] + 0.5), FACING_EAST, 0);
        ShoresConnections.forget(player);
        return 1;
    }

    private static int enter(CommandContext<CommandSourceStack> context, int dominion) throws CommandSyntaxException
    {
        var player = context.getSource().getPlayerOrException();
        if (VoidShores.level(context.getSource().getServer()) == null)
        {
            context.getSource().sendFailure(Component.literal("The Shores are not loaded"));
            return 0;
        }
        VoidShores.arrive(player, dominion);
        ShoresConnections.forget(player);
        return 1;
    }

    private static int leave(CommandContext<CommandSourceStack> context) throws CommandSyntaxException
    {
        var player = context.getSource().getPlayerOrException();
        if (player.level().dimension() != VoidShores.WORLD_KEY)
        {
            context.getSource().sendFailure(Component.literal("Not on the Shores"));
            return 0;
        }
        VoidShores.leave(player);
        ShoresConnections.forget(player);
        return 1;
    }

    private static int where(CommandContext<CommandSourceStack> context) throws CommandSyntaxException
    {
        var player = context.getSource().getPlayerOrException();
        if (player.level().dimension() != VoidShores.WORLD_KEY)
        {
            context.getSource().sendFailure(Component.literal("Not on the Shores"));
            return 0;
        }
        int dominion = VoidShores.dominionAt(player.getBlockX());
        var plan = ShoresPlan.of(player.level().getSeed());
        int inland = -player.getBlockZ();
        context.getSource().sendSuccess(() -> Component.literal(dominion < 0 ? "Past the ends of the coast" : "Dominion " + dominion
                + ", " + plan.pilgrim(dominion).getSerializedName() + "'s, " + inland + " blocks inland"), false);
        return 1;
    }

    private static int read(CommandContext<CommandSourceStack> context) throws CommandSyntaxException
    {
        var player = context.getSource().getPlayerOrException();
        Knowledge.of(context.getSource().getServer(), player.getUUID()).read(CarvingKind.SHORES.getSerializedName());
        KnowledgeState.get(context.getSource().getServer()).setDirty();
        context.getSource().sendSuccess(() -> Component.literal("Read the Shores mosaic"), false);
        return 1;
    }

    private static int forget(CommandContext<CommandSourceStack> context) throws CommandSyntaxException
    {
        var player = context.getSource().getPlayerOrException();
        boolean forgot = Knowledge.of(context.getSource().getServer(), player.getUUID()).forgetCarving(CarvingKind.SHORES.getSerializedName());
        KnowledgeState.get(context.getSource().getServer()).setDirty();
        context.getSource().sendSuccess(() -> Component.literal(forgot ? "Forgot the Shores mosaic" : "The Shores mosaic was not read"), false);
        return 1;
    }
}
