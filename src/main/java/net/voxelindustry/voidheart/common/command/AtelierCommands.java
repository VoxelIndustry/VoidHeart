package net.voxelindustry.voidheart.common.command;

import com.mojang.brigadier.builder.LiteralArgumentBuilder;
import com.mojang.brigadier.context.CommandContext;
import com.mojang.brigadier.exceptions.CommandSyntaxException;
import com.mojang.brigadier.exceptions.SimpleCommandExceptionType;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.Vec3;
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

/** Ways to review the Kernacian Atelier: to its door, through it, and to where its gallery leaves the hub. */
final class AtelierCommands
{
    private static final int SEARCH_RADIUS = 16;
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
                .then(literal("door").executes(AtelierCommands::door))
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

    /** Opens the door of the atelier the player stands in or before, for good. */
    private static int door(CommandContext<CommandSourceStack> context) throws CommandSyntaxException
    {
        var player = context.getSource().getPlayerOrException();
        var level = VoidDaedalus.level(context.getSource().getServer());
        var site = player.level() == level ? Ateliers.at(level.getSeed(), DistrictPos.at(player.getBlockX(), player.getBlockZ())) : null;
        if (site == null)
            throw NOT_INSIDE.create();
        var pos = new BlockPos.MutableBlockPos();
        for (int y = AtelierPlan.DOOR_Y0; y <= AtelierPlan.DOOR_Y1; y++)
        {
            for (int x = AtelierPlan.DOOR_X0; x <= AtelierPlan.DOOR_X1; x++)
            {
                pos.set(site.worldX(x, AtelierPlan.DOOR_Z), UnderwayLevels.MIN_Y + y, site.worldZ(x, AtelierPlan.DOOR_Z));
                level.setBlock(pos, Blocks.AIR.defaultBlockState(), Block.UPDATE_ALL);
            }
        }
        context.getSource().sendSuccess(() -> Component.literal("The Atelier Door stands open"), true);
        return 1;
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
