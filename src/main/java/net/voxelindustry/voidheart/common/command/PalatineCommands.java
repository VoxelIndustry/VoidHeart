package net.voxelindustry.voidheart.common.command;

import com.mojang.brigadier.arguments.DoubleArgumentType;
import com.mojang.brigadier.builder.LiteralArgumentBuilder;
import com.mojang.brigadier.context.CommandContext;
import com.mojang.brigadier.exceptions.CommandSyntaxException;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.util.Mth;
import net.minecraft.world.item.ItemStack;
import net.minecraft.util.Prediction;
import net.minecraft.world.phys.Vec3;
import net.voxelindustry.voidheart.common.content.palatine.PalatineSockets;
import net.voxelindustry.voidheart.common.util.TeleportUtil;
import net.voxelindustry.voidheart.common.content.palatine.reliquary.DrawnFootmen;
import net.voxelindustry.voidheart.common.content.palatine.reliquary.Reliquaries;
import net.voxelindustry.voidheart.common.content.palatine.shard.SplinterState;
import net.voxelindustry.voidheart.common.content.palatine.stele.SteleState;
import net.voxelindustry.voidheart.common.content.palatine.mask.KeeperMask;
import net.voxelindustry.voidheart.common.content.palatine.mask.KeeperMasks;
import net.voxelindustry.voidheart.common.content.palatine.mask.MaskState;
import net.voxelindustry.voidheart.common.content.palatine.wreck.WreckMending;
import net.voxelindustry.voidheart.common.world.palatine.Reliquary;
import net.voxelindustry.voidheart.common.world.palatine.NodePos;
import net.voxelindustry.voidheart.common.world.palatine.CellPlan;
import net.voxelindustry.voidheart.common.world.palatine.ConduitLight;
import net.voxelindustry.voidheart.common.world.palatine.PalatineMaterial;
import net.voxelindustry.voidheart.common.world.palatine.HorizonKey;
import net.voxelindustry.voidheart.common.world.palatine.SealedDoor;
import net.voxelindustry.voidheart.common.world.palatine.Palatine;
import net.voxelindustry.voidheart.common.world.palatine.PalatineBreath;
import net.voxelindustry.voidheart.common.world.palatine.PalatinePlans;
import net.voxelindustry.voidheart.common.world.palatine.PalatineVolumes;
import net.voxelindustry.voidheart.common.world.palatine.VoidPalatine;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.Locale;
import java.util.function.Function;
import java.util.stream.Stream;

import static net.minecraft.commands.Commands.argument;
import static net.minecraft.commands.Commands.literal;

/**
 * A way into the palatine halls and out of them for review, into a space of any kind or a hall filled with an interior, before a bundle of conduits, a
 * socket, a threshold's dais, a sealed door's wicket, either end of a narrow way, a reliquary, a kneeling place, a processional's colossus or balcony, a fallen shard or a confluence, and which spaces the player stands in;
 * and the halls' breath, where it stands for the player, held at a phase on every client in the halls or let go.
 */
final class PalatineCommands
{
    /** How far round the player to look for conduits, and how far south of a bundle's site to stand them. */
    private static final double CONDUIT_SEARCH = 640;
    private static final double CONDUIT_STAND = 16;
    /** How far round the player to look for a socket, and how far before its open face to stand them. */
    private static final double SOCKET_SEARCH = 96;
    private static final int SOCKET_STAND = 6;
    /** How far out from a sealed door's wall to stand the player before its wicket. */
    private static final int DOOR_STAND = 4;

    private PalatineCommands()
    {
    }

    static void register(LiteralArgumentBuilder<CommandSourceStack> builder)
    {
        var space = literal("space");
        for (var kind : PalatineVolumes.Kind.visitable())
            space.then(literal(kind.id()).executes(context -> space(context, player -> VoidPalatine.visit(player, kind))));
        for (var interior : VoidPalatine.interiors())
            space.then(literal(interior).executes(context -> space(context, player -> VoidPalatine.visitInterior(player, interior))));
        builder.then(literal("palatine")
                .then(literal("enter").executes(PalatineCommands::enter))
                .then(literal("leave").executes(PalatineCommands::leave))
                .then(literal("where").executes(PalatineCommands::where))
                .then(space)
                .then(literal("conduit").executes(PalatineCommands::conduit))
                .then(literal("socket").executes(PalatineCommands::socket))
                .then(literal("door").executes(PalatineCommands::door))
                .then(literal("reliquary").executes(context -> spot(context, "reliquary", "A reliquary's dais"))
                        .then(literal("open").executes(context -> reliquary(context, "Its socket is lit, for you alone", Reliquaries::open)))
                        .then(literal("forget").executes(context -> reliquary(context, "It has forgotten you", Reliquaries::forget)))
                        .then(literal("footmen").executes(context -> reliquary(context, "Any Footmen near enough come", (player, halls, site) -> DrawnFootmen.draw(halls, site, player)))))
                .then(literal("kneeling").executes(context -> spot(context, "kneeling", "On the socket of a kneeling place")))
                .then(literal("threshold").executes(context -> spot(context, "threshold", "On the dais of a threshold, facing the Seat")))
                .then(literal("way").executes(context -> spot(context, "way", "Inside a narrow way, behind its wicket"))
                        .then(literal("out").executes(context -> spot(context, "way_out", "Before the door a narrow way comes out of"))))
                .then(literal("colossus").executes(context -> spot(context, "colossus", "Before a colossus of the processional")))
                .then(literal("balcony").executes(context -> spot(context, "balcony", "On a processional's balcony, facing the Seat")))
                .then(literal("shard").executes(context -> spot(context, "shard", "Before a fallen shard"))
                        .then(literal("forget").executes(PalatineCommands::forgetSplinters)))
                .then(literal("stele").executes(context -> spot(context, "stele", "Before a field's high stele"))
                        .then(literal("forget").executes(PalatineCommands::forgetSteles)))
                .then(literal("balance").executes(context -> spot(context, "weighing", "In a balance's low pan"))
                        .then(literal("high").executes(context -> spot(context, "pan", "In a balance's high pan"))))
                .then(literal("confluence").executes(context -> spot(context, "confluence", "Before a confluence")))
                .then(KeeperCommands.build())
                .then(CourtCommands.build())
                .then(ForgeCommands.build())
                .then(QuickeningCommands.build())
                .then(wrecks())
                .then(masks())
                .then(literal("breath").executes(PalatineCommands::breath)
                        .then(literal("free").executes(context -> holdBreath(context, -1)))
                        .then(argument("percent", DoubleArgumentType.doubleArg(0, 100))
                                .executes(context -> holdBreath(context, DoubleArgumentType.getDouble(context, "percent") / 100)))));
    }

    /** What the Kernacian machines left: where to stand before each kind of it, and what its pylons and the halls do about it. */
    private static LiteralArgumentBuilder<CommandSourceStack> wrecks()
    {
        return literal("wreck")
                .then(literal("stand").executes(context -> spot(context, "stand", "In a stand's fields")))
                .then(literal("skirmish").executes(context -> spot(context, "skirmish", "In a skirmish's field")))
                .then(literal("pylon").executes(context -> spot(context, "pylon", "Before a disruption pylon")))
                .then(literal("tank").executes(context -> spot(context, "ram", "Before a tank's hatch")))
                .then(literal("mess").executes(context -> spot(context, "mess", "By a felled Mess")))
                .then(literal("dragoon").executes(context -> spot(context, "dragoon", "By a felled Dragoon")))
                .then(literal("giant").executes(context -> spot(context, "titan", "In the giant's chamber"))
                        .then(literal("foot").executes(context -> spot(context, "titan_foot", "Before the hand the giant is climbed by"))))
                .then(literal("shut").executes(context -> inHalls(context, "Its pylons near here wind down", (player, halls) -> WreckMending.shutNear(halls, player))))
                .then(literal("mend").executes(context -> inHalls(context, "The halls come for the nearest site whose pylons are all out",
                        (player, halls) -> WreckMending.hurry(halls, player.blockPosition()))))
                .then(literal("forget").executes(context -> inHalls(context, "Every strongbox has forgotten you", (player, halls) ->
                {
                    WreckMending.forget(halls, player);
                    return true;
                })));
    }

    private static int inHalls(CommandContext<CommandSourceStack> context, String said, java.util.function.BiPredicate<net.minecraft.server.level.ServerPlayer, ServerLevel> what)
            throws CommandSyntaxException
    {
        var player = context.getSource().getPlayerOrException();
        if (!(player.level() instanceof ServerLevel level) || level.dimension() != VoidPalatine.WORLD_KEY)
        {
            context.getSource().sendFailure(Component.literal("Not in the palatine halls"));
            return 0;
        }
        if (!what.test(player, level))
        {
            context.getSource().sendFailure(Component.literal("Nothing near here to do that to"));
            return 0;
        }
        context.getSource().sendSuccess(() -> Component.literal(said), false);
        return 1;
    }

    private static int enter(CommandContext<CommandSourceStack> context) throws CommandSyntaxException
    {
        var player = context.getSource().getPlayerOrException();
        if (VoidPalatine.level(context.getSource().getServer()) == null)
        {
            context.getSource().sendFailure(Component.literal("The palatine halls are not loaded"));
            return 0;
        }
        if (!VoidPalatine.enter(player))
        {
            context.getSource().sendFailure(Component.literal("Found nowhere to stand in the cells tried"));
            return 0;
        }
        return 1;
    }

    private static int leave(CommandContext<CommandSourceStack> context) throws CommandSyntaxException
    {
        var player = context.getSource().getPlayerOrException();
        if (player.level().dimension() != VoidPalatine.WORLD_KEY)
        {
            context.getSource().sendFailure(Component.literal("Not in the palatine halls"));
            return 0;
        }
        VoidPalatine.leave(player);
        return 1;
    }

    private static int where(CommandContext<CommandSourceStack> context) throws CommandSyntaxException
    {
        var player = context.getSource().getPlayerOrException();
        if (player.level().dimension() != VoidPalatine.WORLD_KEY)
        {
            context.getSource().sendFailure(Component.literal("Not in the palatine halls"));
            return 0;
        }
        long key = Palatine.key(player.level().getSeed());
        var spaces = VoidPalatine.spacesAt(key, player.getBlockX(), player.getBlockY(), player.getBlockZ());
        int storey = VoidPalatine.storeyAt(player.getBlockY());
        var names = spaces.stream().map(space -> VoidPalatine.describe(key, space)).toList();
        context.getSource().sendSuccess(() -> Component.literal((names.isEmpty() ? "In no space" : "In " + String.join(", ", names)) + ", storey " + storey), false);
        return 1;
    }

    private static int space(CommandContext<CommandSourceStack> context, Function<ServerPlayer, PalatineVolumes.Volume> visit) throws CommandSyntaxException
    {
        var player = context.getSource().getPlayerOrException();
        if (VoidPalatine.level(context.getSource().getServer()) == null)
        {
            context.getSource().sendFailure(Component.literal("The palatine halls are not loaded"));
            return 0;
        }
        PalatineVolumes.Volume reached;
        try
        {
            reached = visit.apply(player);
        }
        catch (IllegalStateException e)
        {
            context.getSource().sendFailure(Component.literal(e.getMessage()));
            return 0;
        }
        long key = Palatine.key(VoidPalatine.level(context.getSource().getServer()).getSeed());
        context.getSource().sendSuccess(() -> Component.literal("In " + VoidPalatine.describe(key, reached)), false);
        return 1;
    }

    /** Stands the player before the nearest bundle of conduits at their height, facing it, and tells when the next drop passes the nearest tube. */
    private static int conduit(CommandContext<CommandSourceStack> context) throws CommandSyntaxException
    {
        var player = context.getSource().getPlayerOrException();
        if (!(player.level() instanceof ServerLevel level) || level.dimension() != VoidPalatine.WORLD_KEY)
        {
            context.getSource().sendFailure(Component.literal("Not in the palatine halls"));
            return 0;
        }
        long key = Palatine.key(level.getSeed());
        int y = Mth.clamp(player.getBlockY(), Palatine.MIN_Y + 8, Palatine.MAX_Y - 8);
        ConduitLight.Tube nearest = null;
        double best = Double.MAX_VALUE;
        for (var tube : ConduitLight.tubesNear(key, player.getX(), player.getZ(), CONDUIT_SEARCH))
        {
            double distance = Math.hypot(tube.x() - player.getX(), tube.z() - player.getZ());
            if (distance < best && PalatinePlans.materialAt(key, ConduitLight.glassX(tube), y, ConduitLight.glassZ(tube)) == PalatineMaterial.CONDUIT)
            {
                best = distance;
                nearest = tube;
            }
        }
        if (nearest == null)
        {
            context.getSource().sendFailure(Component.literal("No conduits near"));
            return 0;
        }
        if (player.getAbilities().mayfly)
        {
            player.getAbilities().flying = true;
            player.onUpdateAbilities();
        }
        var stand = new Vec3(nearest.siteX(), y, nearest.siteZ() + CONDUIT_STAND);
        TeleportUtil.teleport(player, level, stand, 180, 0);
        ConduitLight.Tube front = null;
        for (var tube : ConduitLight.tubesNear(key, stand.x, stand.z, CONDUIT_STAND * 2))
        {
            if (front == null || Math.hypot(tube.x() - stand.x, tube.z() - stand.z) < Math.hypot(front.x() - stand.x, front.z() - stand.z))
                front = tube;
        }
        double seconds = PalatineBreath.seconds(level.getGameTime(), 0);
        double next = Double.MAX_VALUE;
        var heads = ConduitLight.heads(front, seconds);
        for (int i = -1; i < heads.length; i++)
        {
            // The first still to come down out of the world's top as well
            double head = i < 0 ? heads[0] + ConduitLight.SPACING : heads[i];
            if (head >= y + 1.6)
                next = Math.min(next, (head - y - 1.6) / ConduitLight.FALL);
        }
        double wait = next;
        var tube = front;
        context.getSource().sendSuccess(() -> Component.literal(String.format(Locale.ROOT, "Conduits at %d %d; the next drop passes your eyes in the nearest in %.0f s",
                tube.siteX(), tube.siteZ(), wait)), false);
        return 1;
    }

    /** Stands the player on the nearest spot of a kind, a reliquary's dais, before a colossus or on a processional's balcony. */
    private static int spot(CommandContext<CommandSourceStack> context, String kindOf, String said) throws CommandSyntaxException
    {
        var player = context.getSource().getPlayerOrException();
        CellPlan.Spot spot;
        try
        {
            spot = VoidPalatine.visitSpot(player, kindOf);
        }
        catch (IllegalStateException e)
        {
            context.getSource().sendFailure(Component.literal(e.getMessage()));
            return 0;
        }
        context.getSource().sendSuccess(() -> Component.literal(said + " at " + spot.x() + " " + spot.y() + " " + spot.z()), false);
        return 1;
    }

    /** Stands the player on the gallery's floor before the wicket of the nearest sealed door, facing it. */
    private static int door(CommandContext<CommandSourceStack> context) throws CommandSyntaxException
    {
        var player = context.getSource().getPlayerOrException();
        if (!(player.level() instanceof ServerLevel level) || level.dimension() != VoidPalatine.WORLD_KEY)
        {
            context.getSource().sendFailure(Component.literal("Not in the palatine halls"));
            return 0;
        }
        var nearest = SealedDoor.nearest(Palatine.key(level.getSeed()), player.getBlockX(), player.getBlockY(), player.getBlockZ());
        if (nearest == null)
        {
            context.getSource().sendFailure(Component.literal("No sealed door near"));
            return 0;
        }
        var door = nearest;
        double u = door.wicketU() + SealedDoor.WICKET_WIDE / 2.0;
        double v = door.face() + 0.5 - door.into() * DOOR_STAND;
        boolean alongX = door.axis() == PalatineVolumes.X;
        var stand = new Vec3(alongX ? u : v, door.floor(), alongX ? v : u);
        var facing = alongX ? (door.into() > 0 ? Direction.SOUTH : Direction.NORTH) : (door.into() > 0 ? Direction.EAST : Direction.WEST);
        TeleportUtil.teleport(player, level, stand, facing.toYRot(), 0);
        context.getSource().sendSuccess(() -> Component.literal("A sealed door at " + door.x(door.middle(), door.face()) + " " + door.floor() + " "
                + door.z(door.middle(), door.face()) + ", its wicket before you"), false);
        return 1;
    }

    /** Stands the player before the nearest socket with room before one of its sides, their eyes level with it and facing it. */
    private static int socket(CommandContext<CommandSourceStack> context) throws CommandSyntaxException
    {
        var player = context.getSource().getPlayerOrException();
        if (!(player.level() instanceof ServerLevel level) || level.dimension() != VoidPalatine.WORLD_KEY)
        {
            context.getSource().sendFailure(Component.literal("Not in the palatine halls"));
            return 0;
        }
        var sockets = new ArrayList<BlockPos>();
        var eyes = player.getEyePosition();
        PalatineSockets.near(level, eyes, SOCKET_SEARCH, sockets::add);
        sockets.sort(Comparator.comparingDouble(pos -> eyes.distanceToSqr(Vec3.atCenterOf(pos))));
        for (var pos : sockets)
        {
            for (var side : Direction.Plane.HORIZONTAL)
            {
                if (!roomBefore(level, pos, side))
                    continue;
                if (player.getAbilities().mayfly)
                {
                    player.getAbilities().flying = true;
                    player.onUpdateAbilities();
                }
                var front = Vec3.atCenterOf(pos).relative(side, SOCKET_STAND);
                TeleportUtil.teleport(player, level, new Vec3(front.x, front.y - player.getEyeHeight(), front.z), side.getOpposite().toYRot(), 0);
                context.getSource().sendSuccess(() -> Component.literal("A socket at " + pos.toShortString() + "; carry a warp shard to wake it"), false);
                return 1;
            }
        }
        context.getSource().sendFailure(Component.literal("No socket with room before it near"));
        return 0;
    }

    /** Whether the air runs clear before a socket's side as far as the player is stood, with room for them there. */
    private static boolean roomBefore(ServerLevel level, BlockPos socket, Direction side)
    {
        for (int step = 1; step <= SOCKET_STAND; step++)
        {
            if (!level.getBlockState(socket.relative(side, step)).isAir())
                return false;
        }
        var stand = socket.relative(side, SOCKET_STAND);
        return level.getBlockState(stand.below()).isAir() && level.getBlockState(stand.below(2)).isAir();
    }

    /** Gives the player a keeper's mask, or has the keepers forget whom they left theirs. */
    private static LiteralArgumentBuilder<CommandSourceStack> masks()
    {
        var masks = literal("mask").then(literal("forget").executes(context ->
        {
            MaskState.get(context.getSource().getServer()).forget(context.getSource().getPlayerOrException().getUUID());
            context.getSource().sendSuccess(() -> Component.literal("Each keeper will leave you its mask again"), false);
            return 1;
        }));
        for (var mask : KeeperMask.values())
            masks.then(literal(mask.keeper()).executes(context ->
            {
                context.getSource().getPlayerOrException().getInventory().placeItemBackInInventory(new ItemStack(KeeperMasks.item(mask)), Prediction.SERVER_ONLY);
                return 1;
            }));
        return masks;
    }

    /** Has the steles tell the player everything again from the start. */
    private static int forgetSteles(CommandContext<CommandSourceStack> context) throws CommandSyntaxException
    {
        var player = context.getSource().getPlayerOrException();
        var halls = VoidPalatine.level(context.getSource().getServer());
        if (halls == null)
        {
            context.getSource().sendFailure(Component.literal("The palatine halls are not loaded"));
            return 0;
        }
        SteleState.get(halls).forget(player.getUUID());
        context.getSource().sendSuccess(() -> Component.literal("The steles will tell you everything again"), false);
        return 1;
    }

    /** Lets the player take splinters again from every fallen shard. */
    private static int forgetSplinters(CommandContext<CommandSourceStack> context) throws CommandSyntaxException
    {
        var player = context.getSource().getPlayerOrException();
        var halls = VoidPalatine.level(context.getSource().getServer());
        if (halls == null)
        {
            context.getSource().sendFailure(Component.literal("The palatine halls are not loaded"));
            return 0;
        }
        SplinterState.get(halls).forget(player.getUUID());
        context.getSource().sendSuccess(() -> Component.literal("The fallen shards have forgotten you"), false);
        return 1;
    }

    @FunctionalInterface
    private interface AtReliquary
    {
        void act(ServerPlayer player, ServerLevel halls, Reliquary.Site site);
    }

    /** Works the nearest reliquary in the player's cell, or just over its edge. */
    private static int reliquary(CommandContext<CommandSourceStack> context, String said, AtReliquary act) throws CommandSyntaxException
    {
        var player = context.getSource().getPlayerOrException();
        if (!(player.level() instanceof ServerLevel level) || level.dimension() != VoidPalatine.WORLD_KEY)
        {
            context.getSource().sendFailure(Component.literal("Not in the palatine halls"));
            return 0;
        }
        long key = Palatine.key(level.getSeed());
        var site = Stream.of(-1, 1).flatMap(x -> Stream.of(-1, 1).map(z -> NodePos.containing(player.getBlockX() + x * Reliquary.Site.REACH * 2, player.getBlockZ() + z * Reliquary.Site.REACH * 2)))
                .distinct().flatMap(node -> PalatinePlans.get(key, node).reliquaries.stream())
                .min(Comparator.comparingDouble(s -> player.distanceToSqr(s.x(), s.y(), s.z()))).orElse(null);
        if (site == null)
        {
            context.getSource().sendFailure(Component.literal("No reliquary in this cell; stand before one with /voidheart palatine reliquary"));
            return 0;
        }
        act.act(player, level, site);
        context.getSource().sendSuccess(() -> Component.literal(said), false);
        return 1;
    }

    private static int breath(CommandContext<CommandSourceStack> context) throws CommandSyntaxException
    {
        var player = context.getSource().getPlayerOrException();
        if (player.level().dimension() != VoidPalatine.WORLD_KEY)
        {
            context.getSource().sendFailure(Component.literal("Not in the palatine halls"));
            return 0;
        }
        long key = Palatine.key(player.level().getSeed());
        double phase = PalatineBreath.phase(PalatineBreath.along(key, player.getX(), player.getZ()), PalatineBreath.seconds(player.level().getGameTime(), 0));
        double next = (1 - phase) * PalatineBreath.PERIOD;
        context.getSource().sendSuccess(() -> Component.literal(String.format(Locale.ROOT, "The last wave passed %.0f%% of a breath ago; the next reaches you in %.1f s",
                phase * 100, next)), false);
        return 1;
    }

    private static int holdBreath(CommandContext<CommandSourceStack> context, double phase)
    {
        var level = VoidPalatine.level(context.getSource().getServer());
        if (level == null)
        {
            context.getSource().sendFailure(Component.literal("The palatine halls are not loaded"));
            return 0;
        }
        HorizonKey.holdBreath(level, (float) phase);
        context.getSource().sendSuccess(() -> Component.literal(phase < 0 ? "The halls breathe again" : String.format(Locale.ROOT, "The breath is held %.0f%% past a wave", phase * 100)), false);
        return 1;
    }
}
