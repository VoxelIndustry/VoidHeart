package net.voxelindustry.voidheart.common.command;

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
