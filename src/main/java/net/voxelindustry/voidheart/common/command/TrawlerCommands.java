package net.voxelindustry.voidheart.common.command;

import com.mojang.brigadier.arguments.IntegerArgumentType;
import com.mojang.brigadier.arguments.StringArgumentType;
import com.mojang.brigadier.exceptions.SimpleCommandExceptionType;
import net.minecraft.commands.SharedSuggestionProvider;
import net.minecraft.core.GlobalPos;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.Vec3;
import net.voxelindustry.voidheart.common.content.armillary.ArmillaryConnections;
import net.voxelindustry.voidheart.common.content.trawler.AnchorCharge;
import net.voxelindustry.voidheart.common.content.trawler.TrawlAnchorEntity;
import net.voxelindustry.voidheart.common.content.trawler.TrawlAnchorItem;
import net.voxelindustry.voidheart.common.content.trawler.TrawlHauls;
import net.voxelindustry.voidheart.common.content.trawler.visitation.Visitation;
import net.voxelindustry.voidheart.common.util.TeleportUtil;
import net.voxelindustry.voidheart.common.world.dungeon.DungeonAddress;
import net.voxelindustry.voidheart.common.world.dungeon.DungeonSize;
import net.voxelindustry.voidheart.common.world.dungeon.DungeonTheme;
import net.voxelindustry.voidheart.common.world.dungeon.VoidDungeons;
import com.mojang.brigadier.builder.LiteralArgumentBuilder;
import com.mojang.brigadier.context.CommandContext;
import com.mojang.brigadier.exceptions.CommandSyntaxException;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.world.level.block.Block;
import net.voxelindustry.voidheart.common.content.armillary.ArmillaryTile;
import net.voxelindustry.voidheart.common.content.trawler.TrawlBalance;
import net.voxelindustry.voidheart.common.content.trawler.TrawlerContent;
import net.voxelindustry.voidheart.common.content.trawler.TrawlerCrownTile;
import net.voxelindustry.voidheart.common.content.trawler.TrawlerLayout;
import org.jspecify.annotations.Nullable;

import java.util.Arrays;
import java.util.Comparator;

import static net.minecraft.commands.Commands.argument;
import static net.minecraft.commands.Commands.literal;

/**
 * Ways to review the World Trawler: raise its cage over the nearest armillary, take a fresh anchor from it and charge it in its bay, dive into a bubble
 * held by its armillary, stand at the bubble's anchor site, work an anchor set there, hook it, move its haul on and finish its harvest.
 */
final class TrawlerCommands
{
    private static final int SEARCH_RADIUS = 16;
    private static final int ANCHOR_SEARCH = 32;
    private static final long DIVE_TICKS = 20L * 60 * 20;

    private TrawlerCommands()
    {
    }

    static void register(LiteralArgumentBuilder<CommandSourceStack> builder)
    {
        builder.then(literal("trawler")
                .then(literal("build").executes(TrawlerCommands::build))
                .then(literal("anchor").executes(TrawlerCommands::anchor))
                .then(literal("charge")
                        .then(argument("depth", IntegerArgumentType.integer(0, TrawlBalance.MAX_DEPTH)).executes(TrawlerCommands::charge)))
                .then(literal("dive")
                        .then(argument("depth", IntegerArgumentType.integer(DungeonAddress.MIN_DIFFICULTY, DungeonAddress.MAX_DIFFICULTY))
                                .executes(context -> dive(context, DungeonTheme.CATHEDRAL))
                                .then(argument("theme", StringArgumentType.word())
                                        .suggests((context, suggestions) -> SharedSuggestionProvider.suggest(
                                                Arrays.stream(DungeonTheme.values()).map(DungeonTheme::getSerializedName), suggestions))
                                        .executes(context -> dive(context, theme(context))))))
                .then(literal("site").executes(TrawlerCommands::site))
                .then(literal("set").executes(TrawlerCommands::set))
                .then(literal("wave").executes(TrawlerCommands::wave))
                .then(literal("visitation").executes(context -> visitation(context, null))
                        .then(argument("power", StringArgumentType.word())
                                .suggests((context, suggestions) -> SharedSuggestionProvider.suggest(
                                        Arrays.stream(Visitation.values()).map(Visitation::getSerializedName), suggestions))
                                .executes(context -> visitation(context, StringArgumentType.getString(context, "power")))))
                .then(literal("skip")
                        .then(argument("percent", IntegerArgumentType.integer(0, 100)).executes(TrawlerCommands::skip)))
                .then(literal("strike").executes(TrawlerCommands::strike))
                .then(literal("hook").executes(TrawlerCommands::hook))
                .then(literal("haul")
                        .then(argument("percent", IntegerArgumentType.integer(0, 100)).executes(TrawlerCommands::haul)))
                .then(literal("harvest")
                        .then(literal("finish").executes(TrawlerCommands::finishHarvest))
                        .then(argument("depth", IntegerArgumentType.integer(DungeonAddress.MIN_DIFFICULTY, DungeonAddress.MAX_DIFFICULTY))
                                .executes(context -> harvest(context, DungeonTheme.CATHEDRAL))
                                .then(argument("theme", StringArgumentType.word())
                                        .suggests((context, suggestions) -> SharedSuggestionProvider.suggest(
                                                Arrays.stream(DungeonTheme.values()).map(DungeonTheme::getSerializedName), suggestions))
                                        .executes(context -> harvest(context, theme(context)))))));
    }

    private static DungeonTheme theme(CommandContext<CommandSourceStack> context) throws CommandSyntaxException
    {
        var name = StringArgumentType.getString(context, "theme");
        return Arrays.stream(DungeonTheme.values()).filter(theme -> theme.getSerializedName().equals(name)).findFirst()
                .orElseThrow(() -> new SimpleCommandExceptionType(Component.literal("No theme " + name)).create());
    }

    /** Opens a fresh medium bubble held by the nearest trawler's armillary, as its chart would, and goes in. */
    private static int dive(CommandContext<CommandSourceStack> context, DungeonTheme theme) throws CommandSyntaxException
    {
        var player = context.getSource().getPlayerOrException();
        var crown = nearestCrown(context);
        if (crown == null)
            return noTrawler(context);
        int depth = IntegerArgumentType.getInteger(context, "depth");
        var server = context.getSource().getServer();
        var address = VoidDungeons.open(server, DungeonSize.MEDIUM, theme, depth);
        ArmillaryConnections.get(server).open(address, player.level().dimension(), crown.corePos(), ArmillaryConnections.now(server), DIVE_TICKS);
        VoidDungeons.enter(player, address);
        context.getSource().sendSuccess(() -> Component.literal("Dove into " + theme.getSerializedName() + " bubble " + address.index() + " at depth " + depth), false);
        return 1;
    }

    private static DungeonAddress inside(CommandContext<CommandSourceStack> context) throws CommandSyntaxException
    {
        var player = context.getSource().getPlayerOrException();
        var address = DungeonAddress.at(player.getBlockX(), player.getBlockZ());
        if (address == null || player.level().dimension() != VoidDungeons.WORLD_KEY)
            throw new SimpleCommandExceptionType(Component.literal("Not inside a bubble")).create();
        return address;
    }

    /** Stands the player on the bubble's anchor site, facing north. */
    private static int site(CommandContext<CommandSourceStack> context) throws CommandSyntaxException
    {
        var player = context.getSource().getPlayerOrException();
        var address = inside(context);
        var level = VoidDungeons.level(context.getSource().getServer());
        var site = TrawlAnchorItem.siteOf(level, address);
        TeleportUtil.teleport(player, level, Vec3.atBottomCenterOf(site), 180, 20);
        context.getSource().sendSuccess(() -> Component.literal("At the anchor site " + site.toShortString()), false);
        return 1;
    }

    /** Sets an anchor at the bubble's site past every check, charged as deep as it goes. */
    private static int set(CommandContext<CommandSourceStack> context) throws CommandSyntaxException
    {
        var player = context.getSource().getPlayerOrException();
        var address = inside(context);
        var level = VoidDungeons.level(context.getSource().getServer());
        var held = player.getMainHandItem().get(TrawlerContent.ANCHOR_CHARGE);
        var charge = held != null ? held : new AnchorCharge(GlobalPos.of(Level.OVERWORLD, BlockPos.ZERO), 0, TrawlBalance.MAX_CONTRAVOID);
        var anchor = TrawlAnchorItem.set(level, charge, address, TrawlAnchorItem.siteOf(level, address));
        if (anchor == null)
        {
            context.getSource().sendFailure(Component.literal("This bubble's connection can't be held"));
            return 0;
        }
        context.getSource().sendSuccess(() -> Component.literal("Set an anchor at " + anchor.blockPosition().toShortString()), false);
        return 1;
    }

    private static TrawlAnchorEntity nearestAnchor(CommandContext<CommandSourceStack> context) throws CommandSyntaxException
    {
        var player = context.getSource().getPlayerOrException();
        return player.level().getEntitiesOfClass(TrawlAnchorEntity.class, player.getBoundingBox().inflate(ANCHOR_SEARCH)).stream()
                .min(Comparator.comparingDouble(player::distanceToSqr))
                .orElseThrow(() -> new SimpleCommandExceptionType(Component.literal("No set anchor within " + ANCHOR_SEARCH + " blocks")).create());
    }

    /** Brings the nearest set anchor's next wave now. */
    private static int wave(CommandContext<CommandSourceStack> context) throws CommandSyntaxException
    {
        var anchor = nearestAnchor(context);
        anchor.callWave();
        context.getSource().sendSuccess(() -> Component.literal("Called wave " + anchor.wavesSent()), false);
        return 1;
    }

    /** Brings the nearest anchor's visitation now, its theme's or the named power's. */
    private static int visitation(CommandContext<CommandSourceStack> context, @Nullable String name) throws CommandSyntaxException
    {
        var anchor = nearestAnchor(context);
        var address = DungeonAddress.at(anchor.getBlockX(), anchor.getBlockZ());
        if (address == null)
        {
            context.getSource().sendFailure(Component.literal("The anchor stands outside a bubble"));
            return 0;
        }
        var power = name == null
                    ? Visitation.of(address.theme())
                    : Arrays.stream(Visitation.values()).filter(value -> value.getSerializedName().equals(name)).findFirst()
                            .orElseThrow(() -> new SimpleCommandExceptionType(Component.literal("No power " + name)).create());
        if (!anchor.callVisitation(power))
        {
            context.getSource().sendFailure(Component.literal("The " + power.getSerializedName() + " visitation has no head yet"));
            return 0;
        }
        context.getSource().sendSuccess(() -> Component.literal("Called the " + power.getSerializedName() + " visitation"), false);
        return 1;
    }

    /** Moves the nearest set anchor's charge to that share of the whole, passing over the waves due before it. */
    private static int skip(CommandContext<CommandSourceStack> context) throws CommandSyntaxException
    {
        var anchor = nearestAnchor(context);
        int percent = IntegerArgumentType.getInteger(context, "percent");
        anchor.skipTo(Math.min(anchor.totalCharge() - 1, anchor.totalCharge() * percent / 100));
        context.getSource().sendSuccess(() -> Component.literal("Anchor charged to " + percent + "%"), false);
        return 1;
    }

    /** Lands a blow on the nearest set anchor from the player's side, as a mob's would. */
    private static int strike(CommandContext<CommandSourceStack> context) throws CommandSyntaxException
    {
        var player = context.getSource().getPlayerOrException();
        var anchor = nearestAnchor(context);
        anchor.strike(player.level(), player.getX() - anchor.getX(), player.getZ() - anchor.getZ());
        context.getSource().sendSuccess(() -> Component.literal("Struck: " + Integer.bitCount(anchor.ribs()) + " ribs, " + anchor.anchorHits() + " hits left"), false);
        return 1;
    }

    /** Locks the nearest set anchor and brings its grapple down to bite at once. */
    private static int hook(CommandContext<CommandSourceStack> context) throws CommandSyntaxException
    {
        var anchor = nearestAnchor(context);
        var server = context.getSource().getServer();
        anchor.lockNow();
        var address = DungeonAddress.at(anchor.getBlockX(), anchor.getBlockZ());
        var hauls = TrawlHauls.get(server);
        if (address == null || hauls.haul(address) == null)
        {
            context.getSource().sendFailure(Component.literal("The anchor called no grapple"));
            return 0;
        }
        if (!hauls.hookNow(server, address))
        {
            context.getSource().sendFailure(Component.literal("The grapple has already bitten"));
            return 0;
        }
        context.getSource().sendSuccess(() -> Component.literal("The grapple bites"), false);
        return 1;
    }

    /** Moves the haul of the bubble the player stands in on to that share of its length. */
    private static int haul(CommandContext<CommandSourceStack> context) throws CommandSyntaxException
    {
        var address = inside(context);
        int percent = IntegerArgumentType.getInteger(context, "percent");
        var server = context.getSource().getServer();
        var hauls = TrawlHauls.get(server);
        var haul = hauls.haul(address);
        if (haul == null || haul.phase() != TrawlHauls.Phase.HAUL)
        {
            context.getSource().sendFailure(Component.literal("This bubble isn't hooked"));
            return 0;
        }
        if (!hauls.skipHaul(server, address, percent))
        {
            context.getSource().sendFailure(Component.literal("The haul is already past " + percent + "%, and its tear can't be undone"));
            return 0;
        }
        context.getSource().sendSuccess(() -> Component.literal("The haul is " + percent + "% through"), false);
        return 1;
    }

    /** Lays a harvest of a medium bubble of that depth and theme, or the size it comes in, in the nearest trawler's rings. */
    private static int harvest(CommandContext<CommandSourceStack> context, DungeonTheme theme) throws CommandSyntaxException
    {
        var crown = nearestCrown(context);
        if (crown == null)
            return noTrawler(context);
        int depth = IntegerArgumentType.getInteger(context, "depth");
        var trawler = GlobalPos.of(crown.getLevel().dimension(), crown.getBlockPos());
        var size = theme.comesIn(DungeonSize.MEDIUM) ? DungeonSize.MEDIUM : Arrays.stream(DungeonSize.values()).filter(theme::comesIn).findFirst().orElseThrow();
        TrawlHauls.get(context.getSource().getServer()).addHarvest(trawler, new DungeonAddress(size, theme, depth, 0));
        context.getSource().sendSuccess(() -> Component.literal("A depth " + depth + " " + theme.getSerializedName() + " bubble comes apart in the rings"), false);
        return 1;
    }

    /** Brings the nearest trawler's harvest to its end. */
    private static int finishHarvest(CommandContext<CommandSourceStack> context) throws CommandSyntaxException
    {
        var crown = nearestCrown(context);
        if (crown == null)
            return noTrawler(context);
        var trawler = GlobalPos.of(crown.getLevel().dimension(), crown.getBlockPos());
        if (!TrawlHauls.get(context.getSource().getServer()).finishHarvest(trawler))
        {
            context.getSource().sendFailure(Component.literal("No harvest in these rings"));
            return 0;
        }
        context.getSource().sendSuccess(() -> Component.literal("The harvest comes to its end"), false);
        return 1;
    }

    /** Raises the cage's blocks over the nearest armillary, loose, and lets the crown form them. */
    private static int build(CommandContext<CommandSourceStack> context) throws CommandSyntaxException
    {
        var player = context.getSource().getPlayerOrException();
        var level = player.level();
        var armillary = nearestArmillary(context);
        if (armillary == null)
        {
            context.getSource().sendFailure(Component.literal("No armillary within " + SEARCH_RADIUS + " blocks"));
            return 0;
        }
        var crown = TrawlerLayout.crownOver(armillary.getBlockPos());
        for (var part : TrawlerLayout.parts())
        {
            var block = part.kind() == TrawlerLayout.Kind.COLLAR ? TrawlerContent.TRAWL_COLLAR : TrawlerContent.TRAWL_RIB;
            level.setBlock(crown.offset(part.offset()), block.defaultBlockState(), Block.UPDATE_ALL);
        }
        level.setBlock(crown, TrawlerContent.TRAWLER_CROWN.defaultBlockState(), Block.UPDATE_ALL);
        if (level.getBlockEntity(crown) instanceof TrawlerCrownTile tile)
            tile.requestCheck();
        context.getSource().sendSuccess(() -> Component.literal("Raised a trawler at " + crown.toShortString()), false);
        return 1;
    }

    /** Gives the player a fresh anchor from the nearest trawler, leaving its older ones dead. */
    private static int anchor(CommandContext<CommandSourceStack> context) throws CommandSyntaxException
    {
        var player = context.getSource().getPlayerOrException();
        var crown = nearestCrown(context);
        if (crown == null)
            return noTrawler(context);
        player.getInventory().placeItemBackInInventory(crown.newAnchor(), net.minecraft.util.Prediction.SERVER_ONLY);
        context.getSource().sendSuccess(() -> Component.literal("Took an anchor from the trawler at " + crown.getBlockPos().toShortString()), false);
        return 1;
    }

    /** Charges the anchor in the nearest trawler's bay to reach this depth. */
    private static int charge(CommandContext<CommandSourceStack> context) throws CommandSyntaxException
    {
        var crown = nearestCrown(context);
        if (crown == null)
            return noTrawler(context);
        if (crown.getItem(TrawlerCrownTile.ANCHOR).isEmpty())
        {
            context.getSource().sendFailure(Component.literal("No anchor in the bay"));
            return 0;
        }
        int depth = IntegerArgumentType.getInteger(context, "depth");
        crown.chargeAnchor(depth * TrawlBalance.CONTRAVOID_PER_DEPTH);
        context.getSource().sendSuccess(() -> Component.literal("Charged the anchor to depth " + depth), false);
        return 1;
    }

    private static int noTrawler(CommandContext<CommandSourceStack> context)
    {
        context.getSource().sendFailure(Component.literal("No trawler within " + SEARCH_RADIUS + " blocks"));
        return 0;
    }

    private static @Nullable ArmillaryTile nearestArmillary(CommandContext<CommandSourceStack> context) throws CommandSyntaxException
    {
        return nearest(context, ArmillaryTile.class);
    }

    private static @Nullable TrawlerCrownTile nearestCrown(CommandContext<CommandSourceStack> context) throws CommandSyntaxException
    {
        return nearest(context, TrawlerCrownTile.class);
    }

    private static <T> @Nullable T nearest(CommandContext<CommandSourceStack> context, Class<T> type) throws CommandSyntaxException
    {
        var player = context.getSource().getPlayerOrException();
        var origin = player.blockPosition();
        T nearest = null;
        double best = Double.MAX_VALUE;
        for (var pos : BlockPos.betweenClosed(origin.offset(-SEARCH_RADIUS, -SEARCH_RADIUS, -SEARCH_RADIUS), origin.offset(SEARCH_RADIUS, SEARCH_RADIUS, SEARCH_RADIUS)))
        {
            var tile = player.level().getBlockEntity(pos);
            if (type.isInstance(tile) && pos.distSqr(origin) < best)
            {
                nearest = type.cast(tile);
                best = pos.distSqr(origin);
            }
        }
        return nearest;
    }
}
