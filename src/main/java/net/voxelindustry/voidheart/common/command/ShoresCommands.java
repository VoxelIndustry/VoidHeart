package net.voxelindustry.voidheart.common.command;

import com.mojang.brigadier.arguments.IntegerArgumentType;
import com.mojang.brigadier.builder.LiteralArgumentBuilder;
import com.mojang.brigadier.context.CommandContext;
import com.mojang.brigadier.exceptions.CommandSyntaxException;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.network.chat.Component;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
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
import net.voxelindustry.voidheart.common.content.shores.army.MusterMending;
import net.voxelindustry.voidheart.common.content.shores.army.MusterWaves;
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
import net.voxelindustry.voidheart.common.world.shores.ShoresCitadel;
import net.voxelindustry.voidheart.common.world.shores.ShoresFolio;
import net.voxelindustry.voidheart.common.world.shores.ShoresLanding;
import net.voxelindustry.voidheart.common.world.shores.ShoresMuster;
import net.voxelindustry.voidheart.common.world.shores.ShoresPilgrim;
import net.voxelindustry.voidheart.common.world.shores.ShoresPlan;
import net.voxelindustry.voidheart.common.world.shores.ShoresRelief;
import net.voxelindustry.voidheart.common.world.shores.ShoresTerrain;
import net.voxelindustry.voidheart.common.world.shores.ShoresTide;
import net.voxelindustry.voidheart.common.world.shores.ShoresWeeping;
import net.voxelindustry.voidheart.common.world.shores.ShoresWreck;
import net.voxelindustry.voidheart.common.world.shores.ThroneSight;
import net.voxelindustry.voidheart.common.world.shores.ThroneVision;
import net.voxelindustry.voidheart.common.world.shores.VoidShores;

import org.jspecify.annotations.Nullable;

import java.util.Comparator;
import java.util.Locale;
import java.util.stream.Collectors;

import static net.minecraft.commands.Commands.argument;
import static net.minecraft.commands.Commands.literal;

/**
 * A way onto the Shores and off them for review, leading back through no armillary, to a dominion's muster and its first kiln, processional way, citadel,
 * throne or wrecks, their tide turned, the Weeping called or stopped, their pilgrims woken, broken, slain or re-formed, and their mosaic read or forgotten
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
                                        .executes(context -> mend(context, IntegerArgumentType.getInteger(context, "dominion"))))))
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
                .then(folio())
                .then(soak())
                .then(relief("came", false))
                .then(relief("brought", true))
                .then(wreck())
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

    /** Holds the Weeping's clock off the whole coast for a while, so review sees the Shores dry unless it calls a rain; 0 lets it fall again. */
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
        context.getSource().sendSuccess(() -> Component.literal(minutes == 0 ? "The Weeping keeps its clock again"
                : "The Weeping holds off for " + minutes + " minutes"), true);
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
