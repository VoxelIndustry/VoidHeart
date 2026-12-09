package net.voxelindustry.voidheart.common.command;

import com.mojang.brigadier.arguments.IntegerArgumentType;
import com.mojang.brigadier.builder.LiteralArgumentBuilder;
import com.mojang.brigadier.context.CommandContext;
import com.mojang.brigadier.exceptions.CommandSyntaxException;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.network.chat.Component;
import net.minecraft.world.phys.Vec3;
import net.voxelindustry.voidheart.common.content.armillary.ShoresConnections;
import net.voxelindustry.voidheart.common.content.carving.CarvingKind;
import net.voxelindustry.voidheart.common.content.research.Knowledge;
import net.voxelindustry.voidheart.common.content.research.KnowledgeState;
import net.voxelindustry.voidheart.common.util.TeleportUtil;
import net.voxelindustry.voidheart.common.world.shores.ShoresCitadel;
import net.voxelindustry.voidheart.common.world.shores.ShoresLanding;
import net.voxelindustry.voidheart.common.world.shores.ShoresPlan;
import net.voxelindustry.voidheart.common.world.shores.VoidShores;

import static net.minecraft.commands.Commands.argument;
import static net.minecraft.commands.Commands.literal;

/**
 * A way onto the Shores and off them for review, leading back through no armillary, to a dominion's processional way, citadel or throne, and their mosaic
 * read or forgotten without laying it.
 */
final class ShoresCommands
{
    /** North, inland, up the way. */
    private static final float FACING_INLAND = 180;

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
                .then(place("way", Place.WAY))
                .then(place("citadel", Place.CITADEL))
                .then(place("throne", Place.THRONE))
                .then(literal("mosaic")
                        .then(literal("read").executes(ShoresCommands::read))
                        .then(literal("forget").executes(ShoresCommands::forget))));
    }

    /** Where on a dominion's processional way and citadel a review command stands the player, facing inland. */
    private enum Place
    {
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
        var citadel = ShoresPlan.of(level.getSeed()).citadel(dominion);
        int[] at = switch (place)
        {
            case WAY -> new int[] { citadel.axis(), citadel.floorAt(ShoresCitadel.WAY_START), -ShoresCitadel.WAY_START + 2 };
            case CITADEL -> new int[] { citadel.axis(), citadel.level(), -(citadel.forecourt() + 2) };
            case THRONE -> citadel.beforeThrone();
        };
        TeleportUtil.teleport(player, level, new Vec3(at[0] + 0.5, at[1], at[2] + 0.5), FACING_INLAND, 0);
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
