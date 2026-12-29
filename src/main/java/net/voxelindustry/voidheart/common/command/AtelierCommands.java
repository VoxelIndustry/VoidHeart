package net.voxelindustry.voidheart.common.command;

import com.mojang.brigadier.builder.LiteralArgumentBuilder;
import com.mojang.brigadier.context.CommandContext;
import com.mojang.brigadier.exceptions.CommandSyntaxException;
import com.mojang.brigadier.exceptions.SimpleCommandExceptionType;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.item.FallingBlockEntity;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.Vec3;
import net.voxelindustry.voidheart.common.content.atelier.AtelierContent;
import net.voxelindustry.voidheart.common.content.atelier.AtelierLattices;
import net.voxelindustry.voidheart.common.content.atelier.AtelierLockTile;
import net.voxelindustry.voidheart.common.content.atelier.AtelierArena;
import net.voxelindustry.voidheart.common.content.atelier.AtelierRecords;
import net.voxelindustry.voidheart.common.content.atelier.mess.KernacianMess;
import net.voxelindustry.voidheart.common.content.atelier.mess.MessTactics;
import net.voxelindustry.voidheart.common.content.kleinstar.KleinStar;
import net.voxelindustry.voidheart.common.content.atelier.TubeLatticeBlock;
import net.voxelindustry.voidheart.common.util.TeleportUtil;
import net.voxelindustry.voidheart.common.world.atelier.AtelierPlan;
import net.voxelindustry.voidheart.common.world.atelier.AtelierSite;
import net.voxelindustry.voidheart.common.world.atelier.Ateliers;
import net.voxelindustry.voidheart.common.world.daedalus.Compass;
import net.voxelindustry.voidheart.common.world.daedalus.DistrictPos;
import net.voxelindustry.voidheart.common.world.daedalus.VoidDaedalus;
import net.voxelindustry.voidheart.common.world.underway.AtelierGallery;
import net.voxelindustry.voidheart.common.world.underway.UnderwayLevels;

import static net.minecraft.commands.Commands.literal;

/** Ways to review the Kernacian Atelier: to its door, through it with or without a Core, its gates, and to where its gallery leaves the hub. */
final class AtelierCommands
{
    private static final int SEARCH_RADIUS = 16;
    private static final Direction[] FACING = { Direction.NORTH, Direction.EAST, Direction.SOUTH, Direction.WEST };
    private static final SimpleCommandExceptionType NONE_NEAR = new SimpleCommandExceptionType(Component.literal("No atelier within " + SEARCH_RADIUS + " districts"));
    private static final SimpleCommandExceptionType NOT_INSIDE = new SimpleCommandExceptionType(Component.literal("Not in an atelier"));

    private AtelierCommands()
    {
    }

    static void register(LiteralArgumentBuilder<CommandSourceStack> builder)
    {
        builder.then(literal("atelier")
                .then(literal("enter").executes(AtelierCommands::enter))
                .then(literal("gallery").executes(AtelierCommands::gallery))
                .then(literal("door").executes(AtelierCommands::door)
                        .then(literal("reset").executes(AtelierCommands::resetDoor)))
                .then(literal("gate")
                        .then(literal("open").executes(context -> gates(context, true, false)))
                        .then(literal("close").executes(context -> gates(context, true, true)))
                        .then(literal("vault")
                                .then(literal("open").executes(context -> gates(context, false, false)))
                                .then(literal("close").executes(context -> gates(context, false, true)))))
                .then(literal("mess")
                        .then(literal("spawn").executes(context -> mess(context, "spawn")))
                        .then(literal("wake").executes(context -> mess(context, "wake")))
                        .then(literal("half").executes(context -> mess(context, "half")))
                        .then(literal("slay").executes(context -> mess(context, "slay")))
                        .then(literal("reset").executes(context -> mess(context, "reset")))
                        .then(literal("cut").executes(context -> mess(context, "cut")))
                        .then(literal("guns").executes(context -> mess(context, "guns")))
                        .then(literal("star").executes(context -> mess(context, "star")))
                        .then(literal("anvil").executes(context -> mess(context, "anvil")))
                        .then(literal("spin").executes(context -> mess(context, "spin")))
                        .then(literal("hammer").executes(context -> mess(context, "hammer")))
                        .then(literal("arbalest").executes(context -> mess(context, "arbalest")))
                        .then(literal("leap").executes(context -> mess(context, "leap")))
                        .then(literal("beam").executes(context -> mess(context, "beam"))))
                .then(literal("lights")
                        .then(literal("wake").executes(context -> lights(context, Lights.WAKE)))
                        .then(literal("on").executes(context -> lights(context, Lights.ON)))
                        .then(literal("off").executes(context -> lights(context, Lights.OFF))))
                .then(literal("where").executes(AtelierCommands::where)));
    }

    /** Sends the player into the forecourt of the nearest atelier, facing its door. */
    private static int enter(CommandContext<CommandSourceStack> context) throws CommandSyntaxException
    {
        var player = context.getSource().getPlayerOrException();
        var site = nearest(context, player);
        var at = new Vec3(site.worldX(AtelierPlan.ENTRY_X, AtelierPlan.ENTRY_Z) + 0.5, UnderwayLevels.MIN_Y + AtelierPlan.ENTRY_Y, site.worldZ(AtelierPlan.ENTRY_X, AtelierPlan.ENTRY_Z) + 0.5);
        TeleportUtil.teleport(player, VoidDaedalus.level(context.getSource().getServer()), at, Compass.yaw(site.toWorld(Compass.NORTH)), 0);
        context.getSource().sendSuccess(() -> describe(site), false);
        return 1;
    }

    /** Sends the player onto the hub's platform where the gallery to the nearest atelier leaves, looking down it. */
    private static int gallery(CommandContext<CommandSourceStack> context) throws CommandSyntaxException
    {
        var player = context.getSource().getPlayerOrException();
        var site = nearest(context, player);
        var first = AtelierGallery.legs(site).getFirst();
        int direction = first.z1() > first.z0() ? Compass.SOUTH : Compass.NORTH;
        var at = new Vec3(first.x0() + 0.5, UnderwayLevels.PLATFORM_FLOOR + 1, first.z0() - Compass.dz(direction) * 3 + 0.5);
        TeleportUtil.teleport(player, VoidDaedalus.level(context.getSource().getServer()), at, Compass.yaw(direction), 0);
        context.getSource().sendSuccess(() -> describe(site), false);
        return 1;
    }

    /** Sets a Core in the lock of the atelier the player stands in or before, which opens its door. */
    private static int door(CommandContext<CommandSourceStack> context) throws CommandSyntaxException
    {
        var level = VoidDaedalus.level(context.getSource().getServer());
        var site = inside(context);
        if (!(level.getBlockEntity(world(site, AtelierPlan.LOCK_X, AtelierPlan.LOCK_Y, AtelierPlan.LOCK_Z)) instanceof AtelierLockTile lock) || !lock.setCore(level.getGameTime()))
        {
            context.getSource().sendFailure(Component.literal("The lock already holds a Core, or no shut door answers it"));
            return 0;
        }
        context.getSource().sendSuccess(() -> Component.literal("A Core is set in the lock and the Atelier Door opens"), true);
        return 1;
    }

    /**
     * Works the atelier's Mess for review: stands a fresh one dormant, wakes it, brings it to half health, slays it, or puts it back dormant
     * with the star chart relaid; or has it strike at once with its swords, hammer or arbalest, or leap, or the hall's guns come out; or sends it a
     * Klein Star from the caller or drops an anvil on it, for it to catch.
     */
    private static int mess(CommandContext<CommandSourceStack> context, String what) throws CommandSyntaxException
    {
        var site = inside(context);
        var level = VoidDaedalus.level(context.getSource().getServer());
        var centre = new net.minecraft.world.phys.Vec3(site.worldX(AtelierPlan.MESS_X, AtelierPlan.MESS_Z) + 0.5, UnderwayLevels.MIN_Y + AtelierPlan.MESS_Y,
                site.worldZ(AtelierPlan.MESS_X, AtelierPlan.MESS_Z) + 0.5);
        var area = new net.minecraft.world.phys.AABB(centre, centre).inflate(AtelierPlan.ARENA_RADIUS + 2, 40, AtelierPlan.ARENA_RADIUS + 2);
        var found = level.getEntitiesOfClass(KernacianMess.class, area);
        if (what.equals("spawn") || what.equals("reset"))
        {
            // A Mess stood in place of another keeps venting the tiles already broken; a reset lays them whole
            var broken = new it.unimi.dsi.fastutil.longs.LongOpenHashSet();
            found.forEach(mess -> broken.addAll(mess.brokenTiles()));
            // One taken away while its alarm runs leaves no one to run it back
            if (found.stream().anyMatch(mess -> mess.action() == MessTactics.Action.STIRRING))
            {
                AtelierArena.alarm(level, site, 0);
                AtelierArena.brakeOrrery(level, site, false);
            }
            found.forEach(mess -> mess.discard());
            if (what.equals("reset"))
            {
                broken.clear();
                AtelierArena.reset(level, site);
                AtelierArena.clearWreck(level, site);
                AtelierArena.gates(level, site, false, true);
                var records = AtelierRecords.get(level);
                if (records != null)
                    records.forget(site);
            }
            var stood = AtelierLockTile.standMess(level, site);
            if (stood == null)
            {
                context.getSource().sendFailure(Component.literal("The star chart isn't loaded"));
                return 0;
            }
            stood.brokenTiles().addAll(broken);
            context.getSource().sendSuccess(() -> Component.literal("The Kernacian Mess stands dormant on the star chart"), true);
            return 1;
        }
        if (found.isEmpty())
        {
            context.getSource().sendFailure(Component.literal("No Kernacian Mess stands in this atelier"));
            return 0;
        }
        var mess = found.getFirst();
        boolean done = switch (what)
        {
            case "wake" -> mess.perform(MessTactics.Action.WAKING);
            case "half" ->
            {
                mess.setHealth(mess.getMaxHealth() / 2);
                yield true;
            }
            case "slay" ->
            {
                mess.kill(level);
                yield true;
            }
            case "cut" -> mess.perform(MessTactics.Action.TWIN_CUT);
            case "guns" -> mess.worksGuns() && mess.volley(level) > 0;
            case "spin" -> mess.perform(MessTactics.Action.SPIN_CUT);
            case "hammer" -> mess.perform(MessTactics.Action.HAMMER);
            case "arbalest" -> mess.perform(MessTactics.Action.ARBALEST);
            case "star" -> level.addFreshEntity(new KleinStar(level, context.getSource().getPlayerOrException(), true, false));
            case "anvil" ->
            {
                var over = mess.blockPosition().above(ANVIL_DROP);
                if (!level.getBlockState(over).isAir())
                    yield false;
                FallingBlockEntity.fall(level, over, Blocks.ANVIL.defaultBlockState()).setHurtsEntities(2, 40);
                yield true;
            }
            case "beam" -> mess.perform(MessTactics.Action.BEAM);
            default -> mess.perform(MessTactics.Action.CROUCH);
        };
        if (!done)
        {
            context.getSource().sendFailure(Component.literal("The Kernacian Mess can't " + what + " now: it strikes only at a player in survival, fires its beam only with its chest open, and has the hall's guns out only while it fights"));
            return 0;
        }
        context.getSource().sendSuccess(() -> Component.literal("The Kernacian Mess: " + what), true);
        return 1;
    }

    private static final int ANVIL_DROP = 14;

    private enum Lights
    {
        WAKE,
        ON,
        OFF
    }

    /** Plays the atelier's waking again from dark, lights it all at once, the vault and study too, or darkens it, for review. */
    private static int lights(CommandContext<CommandSourceStack> context, Lights lights) throws CommandSyntaxException
    {
        var site = inside(context);
        var level = VoidDaedalus.level(context.getSource().getServer());
        if (!(level.getBlockEntity(world(site, AtelierPlan.LOCK_X, AtelierPlan.LOCK_Y, AtelierPlan.LOCK_Z)) instanceof AtelierLockTile lock))
        {
            context.getSource().sendFailure(Component.literal("The atelier's lock is missing"));
            return 0;
        }
        switch (lights)
        {
            case WAKE -> lock.replay(level.getGameTime());
            case ON -> lock.lightAll(level.getGameTime());
            case OFF -> lock.darken();
        }
        context.getSource().sendSuccess(() -> Component.literal(switch (lights)
        {
            case WAKE -> "The atelier wakes again from dark";
            case ON -> "Every lamp of the atelier is lit";
            case OFF -> "The atelier is dark";
        }), true);
        return 1;
    }

    /** Shuts the door again and empties its lock, for review. */
    private static int resetDoor(CommandContext<CommandSourceStack> context) throws CommandSyntaxException
    {
        var level = VoidDaedalus.level(context.getSource().getServer());
        var site = inside(context);
        var facing = FACING[site.toWorld(AtelierPlan.DOOR_FRONT)];
        AtelierLattices.place(level, world(site, AtelierPlan.DOOR_MASTER_X, AtelierPlan.DOOR_Y0, AtelierPlan.DOOR_Z), (TubeLatticeBlock) AtelierContent.ATELIER_DOOR, facing, false);
        if (level.getBlockEntity(world(site, AtelierPlan.LOCK_X, AtelierPlan.LOCK_Y, AtelierPlan.LOCK_Z)) instanceof AtelierLockTile lock)
            lock.clearCore();
        context.getSource().sendSuccess(() -> Component.literal("The Atelier Door is shut and its lock empty"), true);
        return 1;
    }

    /** Opens or closes the gates that shut the hall in a fight, or the vault's. */
    private static int gates(CommandContext<CommandSourceStack> context, boolean lockdown, boolean close) throws CommandSyntaxException
    {
        var level = VoidDaedalus.level(context.getSource().getServer());
        var site = inside(context);
        int moved = AtelierArena.gates(level, site, lockdown, close);
        int count = moved;
        context.getSource().sendSuccess(() -> Component.literal((close ? "Closing " : "Opening ") + count + " gate" + (count == 1 ? "" : "s")), true);
        return count;
    }

    private static AtelierSite inside(CommandContext<CommandSourceStack> context) throws CommandSyntaxException
    {
        var player = context.getSource().getPlayerOrException();
        var level = VoidDaedalus.level(context.getSource().getServer());
        var site = player.level() == level ? Ateliers.at(level.getSeed(), DistrictPos.at(player.getBlockX(), player.getBlockZ())) : null;
        if (site == null)
            throw NOT_INSIDE.create();
        return site;
    }

    private static BlockPos world(AtelierSite site, int x, int y, int z)
    {
        return new BlockPos(site.worldX(x, z), UnderwayLevels.MIN_Y + y, site.worldZ(x, z));
    }

    private static int where(CommandContext<CommandSourceStack> context) throws CommandSyntaxException
    {
        var player = context.getSource().getPlayerOrException();
        var site = nearest(context, player);
        context.getSource().sendSuccess(() -> describe(site), false);
        return 1;
    }

    private static AtelierSite nearest(CommandContext<CommandSourceStack> context, ServerPlayer player) throws CommandSyntaxException
    {
        var level = VoidDaedalus.level(context.getSource().getServer());
        long seed = level.getSeed();
        var from = player.level() == level ? DistrictPos.at(player.getBlockX(), player.getBlockZ()) : new DistrictPos(0, 0);
        for (int radius = 0; radius <= SEARCH_RADIUS; radius++)
        {
            for (int z = -radius; z <= radius; z++)
            {
                for (int x = -radius; x <= radius; x++)
                {
                    if (Math.max(Math.abs(x), Math.abs(z)) != radius)
                        continue;
                    var site = Ateliers.at(seed, new DistrictPos(from.x() + x, from.z() + z));
                    if (site != null)
                        return site;
                }
            }
        }
        throw NONE_NEAR.create();
    }

    private static Component describe(AtelierSite site)
    {
        String facing = new String[] { "north", "east", "south", "west" }[site.doorFacing()];
        return Component.literal("Kernacian Atelier under district " + site.district().x() + ", " + site.district().z() + ", its door looking " + facing
                + ", reached from the hub under " + site.hub().x() + ", " + site.hub().z());
    }
}
