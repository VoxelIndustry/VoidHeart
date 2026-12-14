package net.voxelindustry.voidheart.common.command;

import net.voxelindustry.voidheart.common.world.daedalus.ArcCycle;
import net.voxelindustry.voidheart.common.world.daedalus.IntakeCycle;
import net.voxelindustry.voidheart.common.content.daedalus.CisternIntakeTile;
import net.minecraft.core.BlockPos;
import com.mojang.brigadier.arguments.StringArgumentType;
import com.mojang.brigadier.builder.LiteralArgumentBuilder;
import com.mojang.brigadier.context.CommandContext;
import com.mojang.brigadier.exceptions.CommandSyntaxException;
import com.mojang.brigadier.exceptions.SimpleCommandExceptionType;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.commands.SharedSuggestionProvider;
import net.minecraft.network.chat.Component;
import net.voxelindustry.voidheart.common.content.armillary.DaedalusConnections;
import net.voxelindustry.voidheart.common.content.carving.Carving;
import net.voxelindustry.voidheart.common.content.daedalus.BulkheadLintelTile;
import net.voxelindustry.voidheart.common.content.mob.Crier;
import net.voxelindustry.voidheart.common.content.mob.Diver;
import net.voxelindustry.voidheart.common.content.mob.Pendulum;
import net.voxelindustry.voidheart.common.content.mob.Registrar;
import net.voxelindustry.voidheart.common.content.mob.Ingrown;
import net.minecraft.server.level.ServerPlayer;
import org.jspecify.annotations.Nullable;
import net.voxelindustry.voidheart.common.world.daedalus.DaedalusWardens;
import net.voxelindustry.voidheart.common.world.daedalus.ConductorRing;
import net.voxelindustry.voidheart.common.world.daedalus.CrierCry;
import net.voxelindustry.voidheart.common.world.daedalus.DiverDraw;
import net.voxelindustry.voidheart.common.world.daedalus.RegistrarStamp;
import net.voxelindustry.voidheart.common.content.mob.Conductor;
import net.minecraft.world.entity.monster.Monster;
import com.mojang.brigadier.arguments.IntegerArgumentType;
import net.voxelindustry.voidheart.common.content.carving.CarvingKind;
import net.voxelindustry.voidheart.common.content.carving.Carvings;
import net.voxelindustry.voidheart.common.content.research.Knowledge;
import net.voxelindustry.voidheart.common.content.research.KnowledgeState;
import net.voxelindustry.voidheart.common.world.daedalus.BulkheadClock;
import net.voxelindustry.voidheart.common.world.daedalus.DaedalusReinforcements;
import net.voxelindustry.voidheart.common.world.daedalus.DaedalusTheme;
import net.voxelindustry.voidheart.common.world.daedalus.DistrictPos;
import net.voxelindustry.voidheart.common.world.daedalus.VoidDaedalus;

import java.util.Arrays;
import java.util.Comparator;
import java.util.Locale;
import java.util.UUID;

import static net.minecraft.commands.Commands.argument;
import static net.minecraft.commands.Commands.literal;

/**
 * A way in and out of the Daedalus for review, leading back through no armillary.
 */
final class DaedalusCommands
{
    private DaedalusCommands()
    {
    }

    static void register(LiteralArgumentBuilder<CommandSourceStack> builder)
    {
        builder.then(literal("daedalus")
                .then(literal("enter").executes(DaedalusCommands::enter))
                .then(literal("leave").executes(DaedalusCommands::leave))
                .then(literal("where").executes(DaedalusCommands::where))
                .then(literal("shroud").executes(DaedalusCommands::shroud))
                .then(literal("bulkhead").executes(DaedalusCommands::bulkhead)
                        .then(argument("phase", StringArgumentType.word())
                                .suggests((context, suggestions) -> SharedSuggestionProvider.suggest(
                                        Arrays.stream(BulkheadClock.Phase.values()).map(phase -> phase.name().toLowerCase(Locale.ROOT)), suggestions))
                                .executes(DaedalusCommands::bulkheadPhase)))
                .then(literal("hazard")
                        .then(literal("intake").executes(DaedalusCommands::intake)
                                .then(argument("phase", StringArgumentType.word())
                                        .suggests((context, suggestions) -> SharedSuggestionProvider.suggest(
                                                Arrays.stream(IntakeCycle.Phase.values()).map(IntakeCycle.Phase::getSerializedName), suggestions))
                                        .executes(DaedalusCommands::intakePhase)))
                        .then(literal("horn").executes(DaedalusCommands::horn)
                                .then(literal("sound").executes(DaedalusCommands::soundHorn)))
                        .then(literal("arc").executes(DaedalusCommands::arc)
                                .then(argument("phase", StringArgumentType.word())
                                        .suggests((context, suggestions) -> SharedSuggestionProvider.suggest(
                                                Arrays.stream(ArcCycle.Phase.values()).map(ArcCycle.Phase::getSerializedName), suggestions))
                                        .executes(DaedalusCommands::arcPhase)))
                        .then(literal("stacks").executes(DaedalusCommands::stacks)
                                .then(literal("roll").executes(DaedalusCommands::rollStacks)))
                        .then(literal("flight").executes(DaedalusCommands::flight)
                                .then(literal("swing").executes(DaedalusCommands::swingFlight)))
                        .then(literal("wall").executes(DaedalusCommands::wall)
                                .then(literal("swallow").executes(DaedalusCommands::swallowByWall))
                                .then(literal("free").executes(DaedalusCommands::freeFromWall)))
                        .then(literal("knit").executes(DaedalusCommands::knit)
                                .then(literal("now").executes(DaedalusCommands::knitNow))
                                .then(literal("rouse").executes(DaedalusCommands::rouse))))
                .then(literal("warden").executes(context -> warden(context, null))
                        .then(literal("strike").executes(DaedalusCommands::wardenStrike))
                        .then(literal("charge")
                                .then(argument("charge", IntegerArgumentType.integer(0, ConductorRing.MAX_CHARGE)).executes(DaedalusCommands::wardenCharge)))
                        .then(argument("theme", StringArgumentType.word())
                                .suggests((context, suggestions) -> SharedSuggestionProvider.suggest(Arrays.stream(DaedalusTheme.values())
                                        .filter(theme -> DaedalusWardens.of(theme) != null).map(DaedalusTheme::getSerializedName), suggestions))
                                .executes(context -> warden(context, StringArgumentType.getString(context, "theme")))))
                .then(literal("party").executes(DaedalusCommands::party)
                        .then(literal("newcomer").executes(DaedalusCommands::newcomer)))
                .then(literal("carving")
                        .then(literal("complete").executes(context -> carving(context, true)))
                        .then(literal("almost").executes(context -> carving(context, false)))
                        .then(literal("clear").executes(DaedalusCommands::clearCarving))
                        .then(literal("read").executes(DaedalusCommands::readCarving))
                        .then(literal("forget").executes(DaedalusCommands::forgetCarving)))
                .then(literal("visit")
                        .then(argument("theme", StringArgumentType.word())
                                .suggests((context, suggestions) -> SharedSuggestionProvider.suggest(Arrays.stream(DaedalusTheme.values()).map(DaedalusTheme::getSerializedName), suggestions))
                                .executes(DaedalusCommands::visit))));
    }

    private static final double CARVING_RANGE = 16;

    private static DistrictPos district(CommandContext<CommandSourceStack> context) throws CommandSyntaxException
    {
        var player = context.getSource().getPlayerOrException();
        if (player.level().dimension() != VoidDaedalus.WORLD_KEY || player.getBlockY() < 0 || !DistrictPos.isInsideDistrict(player.getBlockX(), player.getBlockZ()))
            throw new SimpleCommandExceptionType(Component.literal("Not inside a district")).create();
        return DistrictPos.at(player.getBlockX(), player.getBlockZ());
    }

    private static int party(CommandContext<CommandSourceStack> context) throws CommandSyntaxException
    {
        var pos = district(context);
        var state = DaedalusReinforcements.state(context.getSource().getServer());
        var party = state.party(pos);
        if (party == null)
        {
            context.getSource().sendSuccess(() -> Component.literal("No one has walked into this district yet"), false);
            return 0;
        }
        int pending = state.pending(pos).size();
        context.getSource().sendSuccess(() -> Component.literal(party.arrivals().size() + " arrived, " + party.killed() + " of " + party.held() + " fallen, "
                                                                + party.waves() + " waves, " + pending + " waiting to take shape" + (party.isCleared() ? ", cleared" : "")), false);
        return party.killed();
    }

    /**
     * Arrives as a made-up player, as a party member walking in would.
     */
    private static int newcomer(CommandContext<CommandSourceStack> context) throws CommandSyntaxException
    {
        var pos = district(context);
        int brought = DaedalusReinforcements.arrive(context.getSource().getServer(), UUID.randomUUID(), pos);
        context.getSource().sendSuccess(() -> Component.literal(brought == 0 ? "The newcomer brought nothing" : "The newcomer brought " + brought + " mobs"), false);
        return brought;
    }

    /** Fills the nearest carving, or all of it but one fragment, so laying the last can be reviewed. */
    private static int carving(CommandContext<CommandSourceStack> context, boolean whole) throws CommandSyntaxException
    {
        var player = context.getSource().getPlayerOrException();
        var carvings = Carvings.get(player.level());
        var carving = carvings.nearest(player.position(), CARVING_RANGE);
        if (carving == null)
        {
            context.getSource().sendFailure(Component.literal("No carving within " + (int) CARVING_RANGE + " blocks"));
            return 0;
        }
        if (whole)
            carvings.complete(player.level(), carving);
        else
        {
            var almost = Carving.begun(carving.id(), carving.kind(), carving.frame(), 1);
            for (int cell = 2; cell < carving.kind().pieces(); cell++)
                almost = almost.with(cell);
            carvings.put(player.level(), almost);
        }
        context.getSource().sendSuccess(() -> Component.literal(whole ? "Carving made whole" : "Carving short of one fragment"), false);
        return 1;
    }

    private static int clearCarving(CommandContext<CommandSourceStack> context) throws CommandSyntaxException
    {
        var player = context.getSource().getPlayerOrException();
        var carvings = Carvings.get(player.level());
        var carving = carvings.nearest(player.position(), CARVING_RANGE);
        if (carving == null)
        {
            context.getSource().sendFailure(Component.literal("No carving within " + (int) CARVING_RANGE + " blocks"));
            return 0;
        }
        carvings.remove(player.level(), carving);
        context.getSource().sendSuccess(() -> Component.literal("Carving cleared"), false);
        return 1;
    }

    private static int readCarving(CommandContext<CommandSourceStack> context) throws CommandSyntaxException
    {
        var player = context.getSource().getPlayerOrException();
        Knowledge.of(context.getSource().getServer(), player.getUUID()).read(CarvingKind.DAEDALUS.getSerializedName());
        KnowledgeState.get(context.getSource().getServer()).setDirty();
        context.getSource().sendSuccess(() -> Component.literal("Read the Daedalus carving"), false);
        return 1;
    }

    private static int forgetCarving(CommandContext<CommandSourceStack> context) throws CommandSyntaxException
    {
        var player = context.getSource().getPlayerOrException();
        boolean forgot = Knowledge.of(context.getSource().getServer(), player.getUUID()).forgetCarving(CarvingKind.DAEDALUS.getSerializedName());
        KnowledgeState.get(context.getSource().getServer()).setDirty();
        context.getSource().sendSuccess(() -> Component.literal(forgot ? "Forgot the Daedalus carving" : "The Daedalus carving was not read"), false);
        return 1;
    }

    private static int enter(CommandContext<CommandSourceStack> context) throws CommandSyntaxException
    {
        var player = context.getSource().getPlayerOrException();
        VoidDaedalus.enter(player);
        DaedalusConnections.forget(player);
        return 1;
    }

    private static int leave(CommandContext<CommandSourceStack> context) throws CommandSyntaxException
    {
        var player = context.getSource().getPlayerOrException();
        if (player.level().dimension() != VoidDaedalus.WORLD_KEY)
        {
            context.getSource().sendFailure(Component.literal("Not inside the Daedalus"));
            return 0;
        }
        VoidDaedalus.leave(player);
        DaedalusConnections.forget(player);
        return 1;
    }

    private static int visit(CommandContext<CommandSourceStack> context) throws CommandSyntaxException
    {
        var wanted = StringArgumentType.getString(context, "theme");
        var theme = Arrays.stream(DaedalusTheme.values())
                .filter(candidate -> candidate.getSerializedName().equals(wanted))
                .findFirst()
                .orElseThrow(() -> new SimpleCommandExceptionType(Component.literal("Unknown theme " + wanted)).create());

        var player = context.getSource().getPlayerOrException();
        var pos = VoidDaedalus.visit(player, theme);
        DaedalusConnections.forget(player);
        var seed = VoidDaedalus.level(context.getSource().getServer()).getSeed();
        context.getSource().sendSuccess(() -> Component.literal("On a bridge of district " + pos.x() + " " + pos.z() + ", ").append(VoidDaedalus.nameOf(seed, pos)), false);
        return 1;
    }

    private static int shroud(CommandContext<CommandSourceStack> context) throws CommandSyntaxException
    {
        var player = context.getSource().getPlayerOrException();
        var gate = VoidDaedalus.visitShroud(player);
        DaedalusConnections.forget(player);
        context.getSource().sendSuccess(() -> Component.literal("Before the shroud gate at " + gate.x() + " " + gate.y() + " " + gate.z()), false);
        return 1;
    }

    private static final double WARDEN_RANGE = 48;

    private static int warden(CommandContext<CommandSourceStack> context, @Nullable String themeName) throws CommandSyntaxException
    {
        var player = context.getSource().getPlayerOrException();
        DaedalusTheme theme = null;
        if (themeName != null)
        {
            theme = Arrays.stream(DaedalusTheme.values()).filter(value -> value.getSerializedName().equals(themeName) && DaedalusWardens.of(value) != null).findFirst()
                    .orElseThrow(() -> new SimpleCommandExceptionType(Component.literal("No warden keeps a " + themeName + " district")).create());
        }
        var at = VoidDaedalus.visitWarden(player, theme);
        DaedalusConnections.forget(player);
        context.getSource().sendSuccess(() -> Component.literal("Before the warden's post at " + at.getX() + " " + at.getY() + " " + at.getZ()), false);
        return 1;
    }

    private static Monster nearestWarden(ServerPlayer player) throws CommandSyntaxException
    {
        return nearest(player, Monster.class, mob -> mob instanceof Ingrown || mob instanceof Conductor || mob instanceof Crier || mob instanceof Diver
                                                     || mob instanceof Registrar || mob instanceof Pendulum, "warden");
    }

    private static <T extends Monster> T nearest(ServerPlayer player, Class<T> kind, java.util.function.Predicate<T> which, String name) throws CommandSyntaxException
    {
        return player.level().getEntitiesOfClass(kind, player.getBoundingBox().inflate(WARDEN_RANGE), which)
                .stream()
                .min(Comparator.comparingDouble(player::distanceToSqr))
                .orElseThrow(() -> new SimpleCommandExceptionType(Component.literal("No " + name + " within " + (int) WARDEN_RANGE + " blocks")).create());
    }

    /** Sets the nearest warden on the player and has it strike as soon as it can: the Ingrown slams the floor, the Conductor plants its staff, the Crier
     * cries wherever the player stands, the Diver hisses and takes hold of the player if they are still in reach, the Registrar opens its ledger and stamps whoever stands
     * before it, the Pendulum goes after the player at once if they stand on one of its walkways. */
    private static int wardenStrike(CommandContext<CommandSourceStack> context) throws CommandSyntaxException
    {
        var player = context.getSource().getPlayerOrException();
        var warden = nearestWarden(player);
        warden.setTarget(player);
        if (warden instanceof Ingrown ingrown)
        {
            if (!ingrown.slamNow())
                throw new SimpleCommandExceptionType(Component.literal("The Ingrown is already slamming")).create();
            context.getSource().sendSuccess(() -> Component.literal("The Ingrown slams once it sees you, 3.5 to 11 blocks away on its floor"), false);
        }
        else if (warden instanceof Conductor conductor)
        {
            if (!conductor.plantNow())
                throw new SimpleCommandExceptionType(Component.literal("The Conductor is already planting its staff")).create();
            context.getSource().sendSuccess(() -> Component.literal("The Conductor plants its staff once it sees you within " + (int) ConductorRing.REACH + " blocks"), false);
        }
        else if (warden instanceof Crier crier)
        {
            if (!crier.cryNow())
                throw new SimpleCommandExceptionType(Component.literal("The Crier is already crying")).create();
            context.getSource().sendSuccess(() -> Component.literal("The Crier cries out of itself and every horn within " + (int) CrierCry.REACH + " blocks"), false);
        }
        else if (warden instanceof Diver diver)
        {
            if (!diver.grabNow())
                throw new SimpleCommandExceptionType(Component.literal("The Diver is already grabbing")).create();
            context.getSource().sendSuccess(() -> Component.literal("The Diver hisses, and takes hold of you if you are still within " + DiverDraw.REACH + " blocks"), false);
        }
        else if (warden instanceof Registrar registrar)
        {
            if (!registrar.stampNow())
                throw new SimpleCommandExceptionType(Component.literal("The Registrar is already stamping")).create();
            context.getSource().sendSuccess(() -> Component.literal("The Registrar opens its ledger, and stamps you if you stand before it within " + RegistrarStamp.REACH + " blocks"), false);
        }
        else if (warden instanceof Pendulum pendulum)
        {
            if (!pendulum.strikeNow())
                throw new SimpleCommandExceptionType(Component.literal("The Pendulum hangs over no well, or you are not in its atrium")).create();
            context.getSource().sendSuccess(() -> Component.literal("The Pendulum swings for the walkway you stand on"), false);
        }
        return 1;
    }

    /** Sets how many charges the nearest Conductor holds. */
    private static int wardenCharge(CommandContext<CommandSourceStack> context) throws CommandSyntaxException
    {
        var player = context.getSource().getPlayerOrException();
        int charge = IntegerArgumentType.getInteger(context, "charge");
        // The nearest Conductor, whatever other warden stands nearer
        var conductor = nearest(player, Conductor.class, mob -> true, "Conductor");
        conductor.setCharge(charge);
        context.getSource().sendSuccess(() -> Component.literal("The Conductor holds " + charge + " of " + ConductorRing.MAX_CHARGE + " charges"), false);
        return 1;
    }

    private static int bulkhead(CommandContext<CommandSourceStack> context) throws CommandSyntaxException
    {
        var player = context.getSource().getPlayerOrException();
        var site = VoidDaedalus.visitBulkhead(player);
        DaedalusConnections.forget(player);
        context.getSource().sendSuccess(() -> Component.literal("Before the bulkhead at " + site.x() + " " + (site.floorY() + 1) + " " + site.z()), false);
        return 1;
    }

    /** Moves the nearest bulkhead's clock on to the start of a phase, so it shuts or opens now. */
    private static int bulkheadPhase(CommandContext<CommandSourceStack> context) throws CommandSyntaxException
    {
        var player = context.getSource().getPlayerOrException();
        var name = StringArgumentType.getString(context, "phase");
        var phase = Arrays.stream(BulkheadClock.Phase.values()).filter(value -> value.name().equalsIgnoreCase(name)).findFirst()
                .orElseThrow(() -> new SimpleCommandExceptionType(Component.literal("No bulkhead phase " + name)).create());
        var site = VoidDaedalus.nearestBulkhead(player);
        var level = VoidDaedalus.level(context.getSource().getServer());
        var lintel = BulkheadLintelTile.over(level, site.x(), site.floorY(), site.z());
        if (lintel == null)
            throw new SimpleCommandExceptionType(Component.literal("The nearest bulkhead's lintel isn't loaded")).create();
        lintel.skipTo(level, phase);
        context.getSource().sendSuccess(() -> Component.literal("Bulkhead at " + site.x() + " " + (site.floorY() + 1) + " " + site.z() + " set to " + phase.name().toLowerCase(Locale.ROOT)), false);
        return 1;
    }

    private static int intake(CommandContext<CommandSourceStack> context) throws CommandSyntaxException
    {
        var player = context.getSource().getPlayerOrException();
        var intake = VoidDaedalus.visitIntake(player);
        DaedalusConnections.forget(player);
        context.getSource().sendSuccess(() -> Component.literal("Beside the intake at " + intake.x() + " " + intake.y() + " " + intake.z()), false);
        return 1;
    }

    /** Moves the nearest intake's clock on to the start of a phase, so it stirs or draws now. */
    private static int intakePhase(CommandContext<CommandSourceStack> context) throws CommandSyntaxException
    {
        var player = context.getSource().getPlayerOrException();
        var name = StringArgumentType.getString(context, "phase");
        var phase = Arrays.stream(IntakeCycle.Phase.values()).filter(value -> value.getSerializedName().equalsIgnoreCase(name)).findFirst()
                .orElseThrow(() -> new SimpleCommandExceptionType(Component.literal("No intake phase " + name)).create());
        var intake = VoidDaedalus.nearestIntake(player);
        var level = VoidDaedalus.level(context.getSource().getServer());
        if (!(level.getBlockEntity(new BlockPos(intake.x(), intake.y(), intake.z())) instanceof CisternIntakeTile tile))
            throw new SimpleCommandExceptionType(Component.literal("The nearest intake isn't loaded, or was broken")).create();
        tile.skipTo(level, phase);
        context.getSource().sendSuccess(() -> Component.literal("Intake at " + intake.x() + " " + intake.y() + " " + intake.z() + " set to " + phase.getSerializedName()), false);
        return 1;
    }

    private static int horn(CommandContext<CommandSourceStack> context) throws CommandSyntaxException
    {
        var player = context.getSource().getPlayerOrException();
        var horn = VoidDaedalus.visitHorn(player);
        DaedalusConnections.forget(player);
        context.getSource().sendSuccess(() -> Component.literal("Before the speaking horn at " + horn.x() + " " + horn.y() + " " + horn.z()), false);
        return 1;
    }

    /** Makes the nearest horn sound now, as if it heard a noise before its mouth, waking the horns around it whether they kept quiet or not. */
    private static int soundHorn(CommandContext<CommandSourceStack> context) throws CommandSyntaxException
    {
        var player = context.getSource().getPlayerOrException();
        var horn = VoidDaedalus.nearestHorn(player);
        var level = VoidDaedalus.level(context.getSource().getServer());
        var pos = new BlockPos(horn.x(), horn.y(), horn.z());
        if (!(level.getBlockEntity(pos) instanceof net.voxelindustry.voidheart.common.content.daedalus.SpeakingHornTile))
            throw new SimpleCommandExceptionType(Component.literal("The nearest horn isn't loaded, or was broken")).create();
        net.voxelindustry.voidheart.common.content.daedalus.SpeakingHorns.sound(level, pos);
        context.getSource().sendSuccess(() -> Component.literal("Horn at " + horn.x() + " " + horn.y() + " " + horn.z() + " sounded"), false);
        return 1;
    }

    private static int arc(CommandContext<CommandSourceStack> context) throws CommandSyntaxException
    {
        var player = context.getSource().getPlayerOrException();
        var pair = VoidDaedalus.visitArc(player);
        DaedalusConnections.forget(player);
        context.getSource().sendSuccess(() -> Component.literal("Beside the arc pair led from " + pair.x() + " " + pair.y() + " " + pair.z()), false);
        return 1;
    }

    /** Moves the nearest arc pair's clock on to the start of a phase, so it charges or arcs now. */
    private static int arcPhase(CommandContext<CommandSourceStack> context) throws CommandSyntaxException
    {
        var player = context.getSource().getPlayerOrException();
        var name = StringArgumentType.getString(context, "phase");
        var phase = Arrays.stream(ArcCycle.Phase.values()).filter(value -> value.getSerializedName().equalsIgnoreCase(name)).findFirst()
                .orElseThrow(() -> new SimpleCommandExceptionType(Component.literal("No arc phase " + name)).create());
        var pair = VoidDaedalus.nearestArc(player);
        var level = VoidDaedalus.level(context.getSource().getServer());
        if (!(level.getBlockEntity(new BlockPos(pair.x(), pair.y(), pair.z())) instanceof net.voxelindustry.voidheart.common.content.daedalus.ArcCollarTile tile))
            throw new SimpleCommandExceptionType(Component.literal("The nearest arc pair isn't loaded, or its leading collar was broken")).create();
        tile.skipTo(level, phase);
        context.getSource().sendSuccess(() -> Component.literal("Arc pair at " + pair.x() + " " + pair.y() + " " + pair.z() + " set to " + phase.getSerializedName()), false);
        return 1;
    }

    private static int stacks(CommandContext<CommandSourceStack> context) throws CommandSyntaxException
    {
        var player = context.getSource().getPlayerOrException();
        var bay = VoidDaedalus.visitStacks(player);
        DaedalusConnections.forget(player);
        context.getSource().sendSuccess(() -> Component.literal("At the end of the open aisle of the stacks led from " + bay.leadX() + " " + bay.leadY() + " " + bay.leadZ()), false);
        return 1;
    }

    /** Moves the nearest bay of rolling stacks' clock on to its warning, so it rolls in a second. */
    private static int rollStacks(CommandContext<CommandSourceStack> context) throws CommandSyntaxException
    {
        var player = context.getSource().getPlayerOrException();
        var bay = VoidDaedalus.nearestStacks(player);
        var level = VoidDaedalus.level(context.getSource().getServer());
        if (!(level.getBlockEntity(new BlockPos(bay.leadX(), bay.leadY(), bay.leadZ())) instanceof net.voxelindustry.voidheart.common.content.daedalus.RollingStacksTile stacks)
                || !stacks.hasBay())
            throw new SimpleCommandExceptionType(Component.literal("The nearest rolling stacks aren't loaded")).create();
        if (stacks.isRolling())
            throw new SimpleCommandExceptionType(Component.literal("The nearest rolling stacks are rolling already")).create();
        stacks.warnNow(level);
        context.getSource().sendSuccess(() -> Component.literal("Stacks led from " + bay.leadX() + " " + bay.leadY() + " " + bay.leadZ() + " warn, aisle " + stacks.aisle() + " open"), false);
        return 1;
    }

    private static int flight(CommandContext<CommandSourceStack> context) throws CommandSyntaxException
    {
        var player = context.getSource().getPlayerOrException();
        var flight = VoidDaedalus.visitFlight(player);
        DaedalusConnections.forget(player);
        context.getSource().sendSuccess(() -> Component.literal("At the foot of the swinging flight turning on " + flight.leadX() + " " + flight.turntableY() + " " + flight.leadZ()), false);
        return 1;
    }

    /** Moves the nearest swinging flight's clock on to its warning, so it swings in two seconds. */
    private static int swingFlight(CommandContext<CommandSourceStack> context) throws CommandSyntaxException
    {
        var player = context.getSource().getPlayerOrException();
        var flight = VoidDaedalus.nearestFlight(player);
        var level = VoidDaedalus.level(context.getSource().getServer());
        var tile = VoidDaedalus.flightTile(level, flight);
        if (tile == null)
            throw new SimpleCommandExceptionType(Component.literal("The nearest swinging flight isn't loaded")).create();
        if (tile.isSwinging())
            throw new SimpleCommandExceptionType(Component.literal("The nearest swinging flight is swinging already")).create();
        tile.warnNow(level);
        context.getSource().sendSuccess(() -> Component.literal("Flight turning on " + flight.leadX() + " " + flight.turntableY() + " " + flight.leadZ() + " warns, lying " + "NESW".charAt(tile.way())), false);
        return 1;
    }

    private static int wall(CommandContext<CommandSourceStack> context) throws CommandSyntaxException
    {
        var player = context.getSource().getPlayerOrException();
        var spot = VoidDaedalus.visitLivingWall(player);
        DaedalusConnections.forget(player);
        if (spot == null)
            throw new SimpleCommandExceptionType(Component.literal("No living wall near where the Writhing district was entered")).create();
        context.getSource().sendSuccess(() -> Component.literal("Before the living wall at " + spot.wall().toShortString() + ", facing " + spot.face().getOpposite()), false);
        return 1;
    }

    private static final int KNIT_REVIEW_RADIUS = 32;

    /** How many lost walls wait to knit in the whole Daedalus. */
    private static int knit(CommandContext<CommandSourceStack> context) throws CommandSyntaxException
    {
        var player = context.getSource().getPlayerOrException();
        if (!(player.level() instanceof net.minecraft.server.level.ServerLevel level) || level.dimension() != VoidDaedalus.WORLD_KEY)
            throw new SimpleCommandExceptionType(Component.literal("Not inside the Daedalus")).create();
        var ledger = net.voxelindustry.voidheart.common.content.daedalus.KnittingWalls.ledger(level);
        context.getSource().sendSuccess(() -> Component.literal(ledger.size() + " lost walls wait to knit in the Daedalus"), false);
        return ledger.size();
    }

    /** Knits every lost wall near the player at the next check. */
    private static int knitNow(CommandContext<CommandSourceStack> context) throws CommandSyntaxException
    {
        var player = context.getSource().getPlayerOrException();
        if (!(player.level() instanceof net.minecraft.server.level.ServerLevel level) || level.dimension() != VoidDaedalus.WORLD_KEY)
            throw new SimpleCommandExceptionType(Component.literal("Not inside the Daedalus")).create();
        int count = net.voxelindustry.voidheart.common.content.daedalus.KnittingWalls.knitNear(level, player.blockPosition(), KNIT_REVIEW_RADIUS);
        context.getSource().sendSuccess(() -> Component.literal(count + " lost walls knit now"), false);
        return count;
    }

    /** Rouses the garrison nearest the player, as digging would. */
    private static int rouse(CommandContext<CommandSourceStack> context) throws CommandSyntaxException
    {
        var player = context.getSource().getPlayerOrException();
        if (!(player.level() instanceof net.minecraft.server.level.ServerLevel level) || level.dimension() != VoidDaedalus.WORLD_KEY)
            throw new SimpleCommandExceptionType(Component.literal("Not inside the Daedalus")).create();
        int count = net.voxelindustry.voidheart.common.content.daedalus.KnittingWalls.rouse(level, player);
        if (count == 0)
            throw new SimpleCommandExceptionType(Component.literal("No garrison within reach")).create();
        context.getSource().sendSuccess(() -> Component.literal(count + " mobs roused"), false);
        return count;
    }

    /** Stands the player against the nearest living wall and lets it swallow them now. */
    private static int swallowByWall(CommandContext<CommandSourceStack> context) throws CommandSyntaxException
    {
        var player = context.getSource().getPlayerOrException();
        if (player.level().dimension() != VoidDaedalus.WORLD_KEY)
            throw new SimpleCommandExceptionType(Component.literal("Not inside the Daedalus")).create();
        if (!net.voxelindustry.voidheart.common.content.daedalus.WrithingWalls.canBeSwallowed(player))
            throw new SimpleCommandExceptionType(Component.literal("Survival players only, on foot")).create();
        var spot = VoidDaedalus.nearestLivingWall(player);
        if (spot == null)
            throw new SimpleCommandExceptionType(Component.literal("No living wall within reach")).create();
        player.teleportTo(player.level(), spot.touching(player.getBbWidth()).x, spot.wall().getY(), spot.touching(player.getBbWidth()).z, java.util.Set.of(),
                spot.face().getOpposite().toYRot(), player.getXRot(), true);
        if (!net.voxelindustry.voidheart.common.content.daedalus.WrithingWalls.swallowNow(player))
            throw new SimpleCommandExceptionType(Component.literal("Survival players only, against a living wall")).create();
        context.getSource().sendSuccess(() -> Component.literal("Swallowed by the wall at " + spot.wall().toShortString()), false);
        return 1;
    }

    private static int freeFromWall(CommandContext<CommandSourceStack> context) throws CommandSyntaxException
    {
        var player = context.getSource().getPlayerOrException();
        if (!net.voxelindustry.voidheart.common.content.daedalus.WrithingWalls.letGoNow(player))
            throw new SimpleCommandExceptionType(Component.literal("No wall holds you")).create();
        context.getSource().sendSuccess(() -> Component.literal("The wall lets go"), false);
        return 1;
    }

    private static int where(CommandContext<CommandSourceStack> context) throws CommandSyntaxException
    {
        var player = context.getSource().getPlayerOrException();
        if (player.level().dimension() != VoidDaedalus.WORLD_KEY)
        {
            context.getSource().sendFailure(Component.literal("Not inside the Daedalus"));
            return 0;
        }

        var seed = VoidDaedalus.level(context.getSource().getServer()).getSeed();
        var pos = DistrictPos.at(player.getBlockX(), player.getBlockZ());
        var place = DistrictPos.isInsideDistrict(player.getBlockX(), player.getBlockZ()) ? "In district " : "In the chasm beside district ";
        var theme = DaedalusTheme.at(pos).getSerializedName();
        context.getSource().sendSuccess(() -> Component.literal(place + pos.x() + " " + pos.z() + ", " + theme + ", ").append(VoidDaedalus.nameOf(seed, pos)), false);
        return 1;
    }
}
