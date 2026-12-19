package net.voxelindustry.voidheart.common.command;

import com.mojang.brigadier.arguments.IntegerArgumentType;
import com.mojang.brigadier.arguments.StringArgumentType;
import com.mojang.brigadier.builder.LiteralArgumentBuilder;
import com.mojang.brigadier.context.CommandContext;
import com.mojang.brigadier.exceptions.CommandSyntaxException;
import com.mojang.brigadier.exceptions.DynamicCommandExceptionType;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.commands.SharedSuggestionProvider;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.Difficulty;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.Vec3;
import net.voxelindustry.voidheart.common.content.underway.HatchBalance;
import net.voxelindustry.voidheart.common.content.underway.UnderwayCellBlock;
import net.voxelindustry.voidheart.common.content.underway.UnderwayMainBlock;
import net.voxelindustry.voidheart.common.content.underway.UnderwaySurgeDoorBlock;
import net.voxelindustry.voidheart.common.content.underway.UnderwayKeyEntity;
import net.voxelindustry.voidheart.common.content.underway.UnderwaySecurity;
import net.voxelindustry.voidheart.common.content.underway.security.SecurityMob;
import net.voxelindustry.voidheart.common.content.underway.security.Gunlayer;
import net.voxelindustry.voidheart.common.content.underway.security.Marshal;
import net.voxelindustry.voidheart.common.content.underway.security.Stoker;
import net.voxelindustry.voidheart.common.energy.storage.RubrumBalance;
import net.voxelindustry.voidheart.common.util.TeleportUtil;
import net.voxelindustry.voidheart.common.world.atelier.Ateliers;
import net.voxelindustry.voidheart.common.world.daedalus.Compass;
import net.voxelindustry.voidheart.common.world.daedalus.DistrictPos;
import net.voxelindustry.voidheart.common.world.underway.UnderwayProp;
import net.voxelindustry.voidheart.common.world.daedalus.VoidDaedalus;
import net.voxelindustry.voidheart.common.world.underway.UnderwayLevels;
import net.voxelindustry.voidheart.common.world.underway.UnderwayNetwork;
import net.voxelindustry.voidheart.common.world.underway.UnderwayNode;
import net.voxelindustry.voidheart.common.world.underway.UnderwayPlans;
import net.voxelindustry.voidheart.common.world.underway.UnderwayRuin;
import net.voxelindustry.voidheart.common.world.underway.UnderwayTemple;

import java.util.Arrays;
import java.util.Comparator;
import java.util.List;
import java.util.Locale;
import java.util.UUID;

import static net.minecraft.commands.Commands.argument;
import static net.minecraft.commands.Commands.literal;

/**
 * A way into the Underway for review, until its hatches can be opened.
 */
final class UnderwayCommands
{
    private static final int SEARCH_RADIUS = 8;
    /** Sealed forts are rare, so a temple in one may lie further off. */
    private static final int TEMPLE_SEARCH_RADIUS = 24;
    private static final int KEY_REACH = 48;
    /** How many chunks around the player the cell case search looks through. */
    private static final int CASE_SEARCH_CHUNKS = 6;
    private static final DynamicCommandExceptionType UNKNOWN_KIND = new DynamicCommandExceptionType(name -> Component.literal("No kind of fort is called " + name));
    private static final DynamicCommandExceptionType UNKNOWN_RUIN = new DynamicCommandExceptionType(name -> Component.literal("No state of ruin is called " + name));

    private UnderwayCommands()
    {
    }

    static void register(LiteralArgumentBuilder<CommandSourceStack> builder)
    {
        builder.then(literal("underway")
                .then(literal("enter")
                        .executes(context -> enter(context, null))
                        .then(argument("kind", StringArgumentType.word())
                                .suggests((context, suggestions) -> SharedSuggestionProvider.suggest(Arrays.stream(UnderwayNode.values()).map(node -> node.name().toLowerCase(Locale.ROOT)), suggestions))
                                .executes(context -> enter(context, kind(context)))))
                .then(literal("hatch")
                        .executes(context -> hatch(context, null))
                        .then(argument("kind", StringArgumentType.word())
                                .suggests((context, suggestions) -> SharedSuggestionProvider.suggest(Arrays.stream(UnderwayNode.values()).map(node -> node.name().toLowerCase(Locale.ROOT)), suggestions))
                                .executes(context -> hatch(context, kind(context)))))
                .then(literal("charge")
                        .then(argument("percent", IntegerArgumentType.integer(0, 100))
                                .executes(UnderwayCommands::charge)))
                .then(literal("wave").executes(UnderwayCommands::wave))
                .then(literal("section")
                        .executes(context -> section(context, "status"))
                        .then(literal("live").executes(context -> section(context, "live")))
                        .then(literal("dark").executes(context -> section(context, "dark")))
                        .then(literal("alarm").executes(context -> section(context, "alarm")))
                        .then(literal("reset").executes(context -> section(context, "reset")))
                        .then(literal("blow").executes(context -> section(context, "blow"))))
                .then(literal("head").executes(UnderwayCommands::head))
                .then(literal("gate")
                        .executes(context -> gate(context, "status"))
                        .then(literal("cabin").executes(context -> gate(context, "cabin")))
                        .then(literal("goto").executes(context -> gate(context, "goto")))
                        .then(literal("open").executes(context -> gate(context, "open")))
                        .then(literal("close").executes(context -> gate(context, "close"))))
                .then(ConvoyCommands.node())
                .then(literal("party")
                        .executes(context -> party(context, false))
                        .then(literal("newcomer").executes(context -> party(context, true))))
                .then(literal("hazard")
                        .then(literal("steam")
                                .executes(context -> steam(context, false))
                                .then(literal("burst").executes(context -> steam(context, true))))
                        .then(literal("cook")
                                .executes(context -> cook(context, false))
                                .then(literal("light").executes(context -> cook(context, true))))
                        .then(literal("surge")
                                .executes(context -> surge(context, false))
                                .then(literal("burst").executes(context -> surge(context, true)))))
                .then(literal("temple")
                        .executes(context -> temple(context, null))
                        .then(argument("ruin", StringArgumentType.word())
                                .suggests((context, suggestions) -> SharedSuggestionProvider.suggest(Arrays.stream(UnderwayRuin.values()).map(ruin -> ruin.name().toLowerCase(Locale.ROOT)), suggestions))
                                .executes(context -> temple(context, ruin(context)))))
                .then(literal("where").executes(UnderwayCommands::where)));
    }

    private static UnderwayRuin ruin(CommandContext<CommandSourceStack> context) throws CommandSyntaxException
    {
        String name = StringArgumentType.getString(context, "ruin");
        for (var ruin : UnderwayRuin.values())
        {
            if (ruin.name().equalsIgnoreCase(name))
                return ruin;
        }
        throw UNKNOWN_RUIN.create(name);
    }

    /** Sends the player into the doorway of the nearest temple, facing its mosaic, in a fort left in that state when one is named. */
    private static int temple(CommandContext<CommandSourceStack> context, UnderwayRuin ruin) throws CommandSyntaxException
    {
        var player = context.getSource().getPlayerOrException();
        var level = VoidDaedalus.level(context.getSource().getServer());
        long seed = level.getSeed();
        var from = player.level().dimension() == VoidDaedalus.WORLD_KEY ? DistrictPos.at(player.getBlockX(), player.getBlockZ()) : new DistrictPos(0, 0);
        for (int radius = 0; radius <= TEMPLE_SEARCH_RADIUS; radius++)
        {
            for (int z = -radius; z <= radius; z++)
            {
                for (int x = -radius; x <= radius; x++)
                {
                    var pos = new DistrictPos(from.x() + x, from.z() + z);
                    if (Math.max(Math.abs(x), Math.abs(z)) != radius || Ateliers.at(seed, pos) != null)
                        continue;
                    var fort = UnderwayPlans.fort(seed, pos);
                    var temple = fort.temple();
                    if (temple == null || ruin != null && fort.ruin() != ruin)
                        continue;
                    var frame = fort.frame();
                    int along = temple.along(UnderwayTemple.AISLE, 0);
                    int across = temple.across(UnderwayTemple.AISLE, 0);
                    var door = new Vec3(frame.x(along, across) + 0.5, temple.room().floorY() + 1, frame.z(along, across) + 0.5);
                    float yaw = switch (frame.compass(temple.inAlong(), temple.inAcross()))
                    {
                        case Compass.NORTH -> 180;
                        case Compass.EAST -> -90;
                        case Compass.WEST -> 90;
                        default -> 0;
                    };
                    TeleportUtil.teleport(player, level, door, yaw, 0);
                    context.getSource().sendSuccess(() -> Component.literal("Temple of the ").append(describe(seed, pos)), false);
                    return 1;
                }
            }
        }
        context.getSource().sendFailure(Component.literal("No such temple within " + TEMPLE_SEARCH_RADIUS + " districts"));
        return 0;
    }

    private static UnderwayNode kind(CommandContext<CommandSourceStack> context) throws CommandSyntaxException
    {
        String name = StringArgumentType.getString(context, "kind");
        for (var node : UnderwayNode.values())
        {
            if (node.name().equalsIgnoreCase(name))
                return node;
        }
        throw UNKNOWN_KIND.create(name);
    }

    /** Sends the player to the foot of the hatch stairs of the nearest fort of that kind, or of the one under their feet. */
    private static int enter(CommandContext<CommandSourceStack> context, UnderwayNode kind) throws CommandSyntaxException
    {
        return send(context, kind, false);
    }

    /** Sends the player onto the hatch of the nearest fort of that kind, in the district over it. */
    private static int hatch(CommandContext<CommandSourceStack> context, UnderwayNode kind) throws CommandSyntaxException
    {
        return send(context, kind, true);
    }

    private static int send(CommandContext<CommandSourceStack> context, UnderwayNode kind, boolean above) throws CommandSyntaxException
    {
        var player = context.getSource().getPlayerOrException();
        var level = VoidDaedalus.level(context.getSource().getServer());
        long seed = level.getSeed();
        var from = player.level().dimension() == VoidDaedalus.WORLD_KEY ? DistrictPos.at(player.getBlockX(), player.getBlockZ()) : new DistrictPos(0, 0);
        for (int radius = 0; radius <= SEARCH_RADIUS; radius++)
        {
            for (int z = -radius; z <= radius; z++)
            {
                for (int x = -radius; x <= radius; x++)
                {
                    var pos = new DistrictPos(from.x() + x, from.z() + z);
                    if (Math.max(Math.abs(x), Math.abs(z)) != radius || kind != null && UnderwayNetwork.nodeAt(seed, pos) != kind || Ateliers.at(seed, pos) != null)
                        continue;
                    var fort = UnderwayPlans.fort(seed, pos);
                    var foot = new Vec3(fort.frame().x(fort.footAlong(), fort.footAcross()) + 0.5, UnderwayLevels.ENTRY_FLOOR + 1, fort.frame().z(fort.footAlong(), fort.footAcross()) + 0.5);
                    var hatch = new Vec3(fort.hatchX() + DistrictPos.CELL / 2.0, DistrictPos.floorY(0) + 1, fort.hatchZ() + DistrictPos.CELL / 2.0);
                    if (!above && level.getBlockState(BlockPos.containing(foot).below()).isAir())
                    {
                        context.getSource().sendFailure(Component.literal("District " + pos.x() + ", " + pos.z() + " was generated before the Underway and has nothing under it"));
                        return 0;
                    }
                    TeleportUtil.teleport(player, level, above ? hatch : foot, player.getYRot(), 0);
                    context.getSource().sendSuccess(() -> describe(seed, pos), false);
                    return 1;
                }
            }
        }
        context.getSource().sendFailure(Component.literal("No such fort within " + SEARCH_RADIUS + " districts"));
        return 0;
    }

    /** Sets how far the hatch has charged through the key nearest the player, to skip the wait. */
    private static int charge(CommandContext<CommandSourceStack> context) throws CommandSyntaxException
    {
        var player = context.getSource().getPlayerOrException();
        var keys = keysByDistance(player);
        if (keys.isEmpty())
        {
            context.getSource().sendFailure(Component.literal("No key at work within " + KEY_REACH + " blocks"));
            return 0;
        }
        int percent = IntegerArgumentType.getInteger(context, "percent");
        keys.getFirst().skipTo(HatchBalance.CHARGE_TICKS * percent / 100);
        context.getSource().sendSuccess(() -> Component.literal("Hatch charged to " + percent + "%"), false);
        return 1;
    }

    /** Brings the next wave on the key nearest the player now. */
    private static int wave(CommandContext<CommandSourceStack> context) throws CommandSyntaxException
    {
        var player = context.getSource().getPlayerOrException();
        var keys = keysByDistance(player);
        if (keys.isEmpty())
        {
            context.getSource().sendFailure(Component.literal("No key at work within " + KEY_REACH + " blocks"));
            return 0;
        }
        if (player.level().getDifficulty() == Difficulty.PEACEFUL)
        {
            context.getSource().sendFailure(Component.literal("No wave comes in peaceful"));
            return 0;
        }
        keys.getFirst().callWave();
        context.getSource().sendSuccess(() -> Component.literal("Wave " + keys.getFirst().wavesSent() + " called"), false);
        return 1;
    }

    /** Reads the section the player stands in, or skips the cell and the eyes: sets it live on a full cell, takes the cell out, sounds its alarm, or forgets what happened to it. */
    private static int section(CommandContext<CommandSourceStack> context, String action) throws CommandSyntaxException
    {
        var player = context.getSource().getPlayerOrException();
        var level = context.getSource().getLevel();
        var security = UnderwaySecurity.of(level);
        var key = UnderwaySecurity.Key.at(player.blockPosition());
        if (security == null || key == null)
        {
            context.getSource().sendFailure(Component.literal("Not inside a fort of the Underway"));
            return 0;
        }
        switch (action)
        {
            case "live" ->
            {
                if (security.hasCell(key))
                    security.removeCell(level, key);
                security.insertCell(level, key, RubrumBalance.CELL_CAPACITY);
            }
            case "dark" -> security.removeCell(level, key);
            case "alarm" -> security.raiseAlarm(level, key);
            case "reset" -> security.reset(level, key);
            case "blow" ->
            {
                var refusal = security.blowFuse(level, key);
                if (refusal != null)
                {
                    context.getSource().sendFailure(Component.translatable("voidheart.underway_cabinet." + refusal));
                    return 0;
                }
            }
            default ->
            {
            }
        }
        int units = UnderwayPlans.fort(level.getSeed(), key.district()).unitCount(key.section());
        var text = key.section().name().toLowerCase(Locale.ROOT) + " section under district " + key.x() + ", " + key.z() + ": "
                + (security.isLive(level, key) ? "live" : "dormant") + (security.hasCell(key) ? ", cell at " + security.charge(key) * 100 / RubrumBalance.CELL_CAPACITY + "%" : ", no cell")
                + (security.isBlown(key) ? ", fuse blown" : "") + (security.isAlarmed(key) ? ", alarm sounding" : "") + ", " + security.destroyedCount(key) + " of " + units + " units destroyed"
                + (security.isSecured(level, key) ? ", secured" : "");
        context.getSource().sendSuccess(() -> Component.literal(text), false);
        return 1;
    }

    /** Reviews the blast gates the levers of the fort the player stands over work: their state, the cabin, the nearest gate, or opens or shuts them. */
    private static int gate(CommandContext<CommandSourceStack> context, String what) throws CommandSyntaxException
    {
        var player = context.getSource().getPlayerOrException();
        var level = player.level();
        var gates = net.voxelindustry.voidheart.common.content.underway.UnderwayGateOpening.of(level);
        if (gates == null || !DistrictPos.isInsideDistrict(player.getBlockX(), player.getBlockZ()))
        {
            context.getSource().sendFailure(Component.literal("Not over a fort of the Underway"));
            return 0;
        }
        var district = DistrictPos.at(player.getBlockX(), player.getBlockZ());
        var fort = UnderwayPlans.fort(level.getSeed(), district);
        var line = net.voxelindustry.voidheart.common.world.underway.UnderwayGates.ofLevers(level.getSeed(), district);
        if (line.isEmpty())
        {
            context.getSource().sendFailure(Component.literal("This " + fort.node().name().toLowerCase(Locale.ROOT) + " stands on no line"));
            return 0;
        }
        switch (what)
        {
            case "cabin" ->
            {
                for (var spot : fort.props())
                {
                    var at = new BlockPos(fort.frame().x(spot.along(), spot.across()), spot.y(), fort.frame().z(spot.along(), spot.across()));
                    if (spot.prop() == UnderwayProp.LEVER_FRAME && net.voxelindustry.voidheart.common.world.underway.UnderwayGates.isLeverRoom(fort, at.getX(), at.getY(), at.getZ())
                        && level.getBlockState(at).is(net.voxelindustry.voidheart.common.setup.VoidHeartBlocks.underwayProp(UnderwayProp.LEVER_FRAME)) && lookAt(player, level, at))
                    {
                        context.getSource().sendSuccess(() -> Component.literal("Before the levers at " + at.toShortString()), false);
                        return 1;
                    }
                }
                context.getSource().sendFailure(Component.literal("No levers to stand before"));
                return 0;
            }
            case "goto" ->
            {
                var nearest = line.stream().min(java.util.Comparator.comparingDouble(gate -> Math.hypot(gate.centreX() - player.getX(), gate.centreZ() - player.getZ()))).orElseThrow();
                // A few blocks back along the tunnel, on the side the player comes from
                boolean before = nearest.alongX() ? player.getX() < nearest.centreX() : player.getZ() < nearest.centreZ();
                double back = before ? -6 : 6;
                double x = nearest.alongX() ? nearest.centreX() + back : nearest.centreX();
                double z = nearest.alongX() ? nearest.centreZ() : nearest.centreZ() + back;
                float yaw = (float) Math.toDegrees(Math.atan2(-(nearest.centreX() - x), nearest.centreZ() - z));
                TeleportUtil.teleport(player, level, new Vec3(x, net.voxelindustry.voidheart.common.world.underway.UnderwayGates.Gate.minY(), z), yaw, -15);
                context.getSource().sendSuccess(() -> Component.literal("Before the gate at " + (int) nearest.centreX() + " " + (int) nearest.centreZ()
                        + (gates.isOpen(nearest) ? ", open" : ", shut")), false);
                return 1;
            }
            case "open" ->
            {
                int raised = gates.open(level, line).size();
                context.getSource().sendSuccess(() -> Component.literal(raised + " of the line's " + line.size() + " gates rise"), true);
                return raised;
            }
            case "close" ->
            {
                int shut = 0, unloaded = 0;
                for (var gate : line)
                {
                    var result = gates.close(level, gate);
                    shut += result == net.voxelindustry.voidheart.common.content.underway.UnderwayGateOpening.CloseResult.CLOSED ? 1 : 0;
                    unloaded += result == net.voxelindustry.voidheart.common.content.underway.UnderwayGateOpening.CloseResult.UNLOADED ? 1 : 0;
                }
                int closed = shut, left = unloaded;
                context.getSource().sendSuccess(() -> Component.literal(closed + " of the line's " + line.size() + " gates shut again"
                        + (left > 0 ? ", " + left + " left open, not loaded" : "")), true);
                return closed;
            }
            default ->
            {
                for (var gate : line)
                    context.getSource().sendSuccess(() -> Component.literal("Gate at " + (int) gate.centreX() + " " + (int) gate.centreZ() + (gates.isOpen(gate) ? ": open" : ": shut")), false);
                return line.size();
            }
        }
    }

    /** Stands the player before the head unit of the fort they are in, and tells how it stands: asleep or awake, with power or banked, and its health. */
    private static int head(CommandContext<CommandSourceStack> context) throws CommandSyntaxException
    {
        var player = context.getSource().getPlayerOrException();
        var level = player.level();
        var key = UnderwaySecurity.Key.at(player.blockPosition());
        if (key == null)
        {
            context.getSource().sendFailure(Component.literal("Not inside a fort of the Underway"));
            return 0;
        }
        var fort = UnderwayPlans.fort(level.getSeed(), key.district());
        int index = -1;
        for (int unit = 0; unit < fort.units().size(); unit++)
        {
            if (fort.units().get(unit).kind().isHead())
                index = unit;
        }
        if (index < 0)
        {
            context.getSource().sendFailure(Component.literal("This " + fort.node().name().toLowerCase(Locale.ROOT) + " has no head unit"));
            return 0;
        }
        var unit = fort.unit(index);
        var post = new BlockPos(fort.frame().x(unit.along(), unit.across()), unit.y(), fort.frame().z(unit.along(), unit.across()));
        int wanted = index;
        var head = level.getEntitiesOfClass(SecurityMob.class, new net.minecraft.world.phys.AABB(post).inflate(64), mob -> mob.link().unit() == wanted
                && mob.link().key() != null && mob.link().key().district().equals(key.district())).stream().findFirst().orElse(null);
        var at = head != null ? head.blockPosition() : post;
        if (!lookAt(player, level, at.above()))
        {
            context.getSource().sendFailure(Component.literal("Nowhere to stand before the head unit at " + at.toShortString()));
            return 0;
        }
        var name = unit.kind().name().toLowerCase(Locale.ROOT);
        var security = UnderwaySecurity.of(level);
        var section = new UnderwaySecurity.Key(key.x(), key.z(), unit.section());
        if (head == null)
        {
            boolean fallen = security != null && security.isDestroyed(section, index);
            context.getSource().sendSuccess(() -> Component.literal("The " + name + " posted at " + post.toShortString() + (fallen ? " has fallen" : " is not loaded yet, run again")), false);
            return 1;
        }
        var state = !head.isAwake() ? "asleep" : !head.isUnderPressure() ? "building pressure" : "awake";
        var power = head instanceof Stoker stoker ? stoker.isBanked() ? ", banked" : head.isLive() ? ", burning its cell at " + Math.round(stoker.fill() * 100) + "%" : ", cold" : "";
        if (head instanceof Marshal marshal)
        {
            var marked = security != null ? security.marked(level, section) : null;
            power = (marked != null ? ", marking " + marked.getName().getString() : ", marking no one") + (marshal.hasCalledReserve() ? ", its reserve called" : "");
        }
        if (head instanceof Gunlayer gunlayer)
            power = (gunlayer.isLaying() ? ", laying a shot" : ", its rifle grounded") + ", knowing of " + gunlayer.knownCount() + (gunlayer.knownCount() == 1 ? " player" : " players");
        var told = power;
        var health = Math.round(head.getHealth()) + " of " + Math.round(head.getMaxHealth());
        context.getSource().sendSuccess(() -> Component.literal("The " + name + " at " + at.toShortString() + ": " + state + told + ", health " + health), false);
        return 1;
    }

    /** Shows who has come into the player's section and what of its reserve they brought, and with a newcomer, calls its next wave as one would. */
    private static int party(CommandContext<CommandSourceStack> context, boolean newcomer) throws CommandSyntaxException
    {
        var player = context.getSource().getPlayerOrException();
        // The player's own level, whatever the command was run from
        var level = player.level();
        var security = UnderwaySecurity.of(level);
        var key = UnderwaySecurity.Key.at(player.blockPosition());
        if (security == null || key == null)
        {
            context.getSource().sendFailure(Component.literal("Not inside a fort of the Underway"));
            return 0;
        }
        int called = 0;
        if (newcomer)
        {
            // The caller counts as the first in, so the made-up newcomer is never the one who finds the section as it was built
            security.arrive(level, key, player.getUUID());
            called = security.arrive(level, key, UUID.randomUUID()).size();
        }
        var fort = UnderwayPlans.fort(level.getSeed(), key.district());
        var party = security.party(key);
        int calledUnits = called;
        var text = key.section().name().toLowerCase(Locale.ROOT) + " section under district " + key.x() + ", " + key.z() + ": " + party.arrivals().size() + " came in, "
                + party.waves() + " of " + fort.waveCount(key.section()) + " waves called, " + party.owed().size() + " machines still to come, " + party.stood().size()
                + " stood up" + (newcomer ? ", this newcomer called " + calledUnits : "") + (security.isSecured(level, key) ? ", secured" : "");
        context.getSource().sendSuccess(() -> Component.literal(text), false);
        return 1;
    }

    /** Stands the player before the nearest armed cell case, or with light, sets it cooking as a blast would. */
    private static int cook(CommandContext<CommandSourceStack> context, boolean light) throws CommandSyntaxException
    {
        var player = context.getSource().getPlayerOrException();
        var level = player.level();
        var found = nearest(level, player.blockPosition(), UnderwayCommands::isArmedCase);
        if (found == null)
        {
            context.getSource().sendFailure(Component.literal("No armed cell case within " + CASE_SEARCH_CHUNKS * 16 + " blocks"));
            return 0;
        }
        var at = found.toShortString();
        if (light)
        {
            if (!UnderwayCellBlock.cook(level, found, 1))
            {
                context.getSource().sendFailure(Component.literal("The cell case at " + at + " can't cook: water stands against it"));
                return 0;
            }
            context.getSource().sendSuccess(() -> Component.literal("Cell case at " + at + " cooking"), false);
            return 1;
        }
        if (!lookAt(player, level, found))
        {
            context.getSource().sendFailure(Component.literal("Nowhere to stand before the cell case at " + at));
            return 0;
        }
        context.getSource().sendSuccess(() -> Component.literal("Before the cell case at " + at), false);
        return 1;
    }

    /** Stands the player before the nearest steam main, or with burst, ruptures the nearest one under pressure as a blow would. */
    private static int steam(CommandContext<CommandSourceStack> context, boolean burst) throws CommandSyntaxException
    {
        var player = context.getSource().getPlayerOrException();
        var level = player.level();
        var found = nearest(level, player.blockPosition(), state -> state.getBlock() instanceof UnderwayMainBlock && state.getValue(UnderwayMainBlock.PRESSURE) == UnderwayMainBlock.Pressure.LIVE);
        if (found == null && !burst)
            found = nearest(level, player.blockPosition(), state -> state.getBlock() instanceof UnderwayMainBlock);
        if (found == null)
        {
            context.getSource().sendFailure(Component.literal("No steam main " + (burst ? "under pressure " : "") + "within " + CASE_SEARCH_CHUNKS * 16 + " blocks"));
            return 0;
        }
        var at = found.toShortString();
        var pressure = level.getBlockState(found).getValue(UnderwayMainBlock.PRESSURE).getSerializedName();
        if (burst)
        {
            UnderwayMainBlock.rupture(level, found);
            context.getSource().sendSuccess(() -> Component.literal("Steam main at " + at + " ruptured"), false);
            return 1;
        }
        if (!lookAt(player, level, found))
        {
            context.getSource().sendFailure(Component.literal("Nowhere to stand before the steam main at " + at));
            return 0;
        }
        context.getSource().sendSuccess(() -> Component.literal("Before the steam main at " + at + ", " + pressure), false);
        return 1;
    }

    /** Stands the player in the gallery before the nearest held surge door, or with burst, bursts it as a blast would. */
    private static int surge(CommandContext<CommandSourceStack> context, boolean burst) throws CommandSyntaxException
    {
        var player = context.getSource().getPlayerOrException();
        var level = player.level();
        var found = nearest(level, player.blockPosition(), state -> state.getBlock() instanceof UnderwaySurgeDoorBlock && !state.getValue(UnderwaySurgeDoorBlock.BURSTING)
                && state.getValue(UnderwaySurgeDoorBlock.ROW) == 0);
        if (found == null)
        {
            context.getSource().sendFailure(Component.literal("No held surge door within " + CASE_SEARCH_CHUNKS * 16 + " blocks"));
            return 0;
        }
        var at = found.toShortString();
        var state = level.getBlockState(found);
        if (burst)
        {
            UnderwaySurgeDoorBlock.burst(level, found);
            context.getSource().sendSuccess(() -> Component.literal("Surge door at " + at + " bursting"), false);
            return 1;
        }
        var facing = state.getValue(UnderwaySurgeDoorBlock.FACING);
        var feet = found.relative(facing, 3);
        if (level.getBlockState(feet).getCollisionShape(level, feet).isEmpty() && level.getBlockState(feet.above()).getCollisionShape(level, feet.above()).isEmpty())
        {
            var look = Vec3.atCenterOf(found.above()).subtract(Vec3.atBottomCenterOf(feet).add(0, player.getEyeHeight(), 0));
            TeleportUtil.teleport(player, level, Vec3.atBottomCenterOf(feet), (float) Math.toDegrees(Math.atan2(-look.x, look.z)),
                    (float) Math.toDegrees(-Math.atan2(look.y, Math.hypot(look.x, look.z))));
        }
        else if (!lookAt(player, level, found))
        {
            context.getSource().sendFailure(Component.literal("Nowhere to stand before the surge door at " + at));
            return 0;
        }
        var security = UnderwaySecurity.of(level);
        var key = UnderwaySecurity.Key.at(found);
        boolean live = security != null && key != null && security.isLive(level, key);
        var sweep = UnderwaySurgeDoorBlock.sweep(state).getSerializedName();
        context.getSource().sendSuccess(() -> Component.literal("Before the surge door at " + at + ", sweeping " + sweep + ", its section " + (live ? "live" : "dark")), false);
        return 1;
    }

    /** Stands the player on the floor before a block, looking at it. */
    private static boolean lookAt(ServerPlayer player, ServerLevel level, BlockPos target)
    {
        var stand = standBefore(level, target);
        if (stand == null)
            return false;
        var look = Vec3.atCenterOf(target).subtract(stand.add(0, player.getEyeHeight(), 0));
        float yaw = (float) Math.toDegrees(Math.atan2(-look.x, look.z));
        float pitch = (float) Math.toDegrees(-Math.atan2(look.y, Math.hypot(look.x, look.z)));
        TeleportUtil.teleport(player, level, stand, yaw, pitch);
        return true;
    }

    /** @return the nearest block that matches among the loaded chunks of the Underway around a place, or null */
    private static BlockPos nearest(ServerLevel level, BlockPos from, java.util.function.Predicate<BlockState> wanted)
    {
        BlockPos nearest = null;
        double best = Double.MAX_VALUE;
        int chunkX = from.getX() >> 4;
        int chunkZ = from.getZ() >> 4;
        var pos = new BlockPos.MutableBlockPos();
        for (int cz = chunkZ - CASE_SEARCH_CHUNKS; cz <= chunkZ + CASE_SEARCH_CHUNKS; cz++)
        {
            for (int cx = chunkX - CASE_SEARCH_CHUNKS; cx <= chunkX + CASE_SEARCH_CHUNKS; cx++)
            {
                var chunk = level.getChunkSource().getChunkNow(cx, cz);
                if (chunk == null)
                    continue;
                for (int sectionY = UnderwayLevels.MIN_Y >> 4; sectionY <= UnderwayLevels.TOP_Y >> 4; sectionY++)
                {
                    var section = chunk.getSection(chunk.getSectionIndexFromSectionY(sectionY));
                    if (!section.maybeHas(wanted))
                        continue;
                    for (int y = 0; y < 16; y++)
                    {
                        for (int z = 0; z < 16; z++)
                        {
                            for (int x = 0; x < 16; x++)
                            {
                                if (!wanted.test(section.getBlockState(x, y, z)))
                                    continue;
                                pos.set((cx << 4) + x, (sectionY << 4) + y, (cz << 4) + z);
                                double distance = pos.distSqr(from);
                                if (distance < best)
                                {
                                    best = distance;
                                    nearest = pos.immutable();
                                }
                            }
                        }
                    }
                }
            }
        }
        return nearest;
    }

    private static boolean isArmedCase(BlockState state)
    {
        return state.getBlock() instanceof UnderwayCellBlock && state.getValue(UnderwayCellBlock.ARMED) && state.getValue(UnderwayCellBlock.COOK) == 0;
    }

    /** @return a free place on the floor two to four blocks from a block and as high as it or below, that sees it, the nearest first, or null */
    private static Vec3 standBefore(ServerLevel level, BlockPos target)
    {
        for (int away = 2; away <= 4; away++)
            for (int below = 0; below <= 4; below++)
            {
                var stand = standBefore(level, target, away, below);
                if (stand != null)
                    return stand;
            }
        return null;
    }

    private static Vec3 standBefore(ServerLevel level, BlockPos target, int away, int below)
    {
        for (int dz = -away; dz <= away; dz++)
        {
            for (int dx = -away; dx <= away; dx++)
            {
                if (Math.max(Math.abs(dx), Math.abs(dz)) != away)
                    continue;
                var feet = target.offset(dx, -below, dz);
                if (!level.getBlockState(feet).getCollisionShape(level, feet).isEmpty() || !level.getBlockState(feet.above()).getCollisionShape(level, feet.above()).isEmpty()
                        || !level.getBlockState(feet.below()).isFaceSturdy(level, feet.below(), Direction.UP))
                    continue;
                var eye = Vec3.atBottomCenterOf(feet).add(0, 1.6, 0);
                var hit = level.clip(new ClipContext(eye, Vec3.atCenterOf(target), ClipContext.Block.COLLIDER,
                        ClipContext.Fluid.NONE, CollisionContext.empty()));
                if (hit.getType() == HitResult.Type.MISS || hit.getBlockPos().equals(target))
                    return Vec3.atBottomCenterOf(feet);
            }
        }
        return null;
    }

    /** @return the keys at work around the player, the nearest first */
    private static List<UnderwayKeyEntity> keysByDistance(ServerPlayer player)
    {
        var keys = player.level().getEntitiesOfClass(UnderwayKeyEntity.class, player.getBoundingBox().inflate(KEY_REACH));
        keys.sort(Comparator.comparingDouble(player::distanceToSqr));
        return keys;
    }

    private static int where(CommandContext<CommandSourceStack> context) throws CommandSyntaxException
    {
        var player = context.getSource().getPlayerOrException();
        if (player.level().dimension() != VoidDaedalus.WORLD_KEY)
        {
            context.getSource().sendFailure(Component.literal("Not inside the Daedalus"));
            return 0;
        }
        long seed = VoidDaedalus.level(context.getSource().getServer()).getSeed();
        var pos = DistrictPos.at(player.getBlockX(), player.getBlockZ());
        context.getSource().sendSuccess(() -> describe(seed, pos), false);
        return 1;
    }

    private static Component describe(long seed, DistrictPos pos)
    {
        var atelier = Ateliers.at(seed, pos);
        if (atelier != null)
            return Component.literal("Kernacian Atelier under district " + pos.x() + ", " + pos.z() + ", reached from the hub under " + atelier.hub().x() + ", " + atelier.hub().z());
        var text = new StringBuilder(UnderwayNetwork.ruinAt(seed, pos).name().toLowerCase(Locale.ROOT)).append(' ')
                .append(UnderwayNetwork.nodeAt(seed, pos).name().toLowerCase(Locale.ROOT)).append(" under district ").append(pos.x()).append(", ").append(pos.z());
        var station = UnderwayNetwork.stationOf(seed, pos);
        if (!station.equals(pos))
            text.append(", its gallery leads to ").append(station.x()).append(", ").append(station.z());
        var hubAtelier = Ateliers.ofHub(seed, pos);
        if (hubAtelier != null)
            text.append(", its atelier lies under ").append(hubAtelier.district().x()).append(", ").append(hubAtelier.district().z());
        for (int direction = 0; direction < Compass.COUNT; direction++)
        {
            var link = UnderwayNetwork.linkFrom(seed, pos, direction);
            if (link.canBeWalked() || link == net.voxelindustry.voidheart.common.world.underway.UnderwayLink.GATED)
                text.append(", ").append(new String[] { "north", "east", "south", "west" }[direction]).append(' ').append(link.name().toLowerCase(Locale.ROOT));
        }
        return Component.literal(text.toString());
    }
}
