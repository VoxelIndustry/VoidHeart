package net.voxelindustry.voidheart.client.render;

import net.fabricmc.fabric.api.client.rendering.v1.level.LevelRenderContext;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.core.BlockPos;
import net.minecraft.resources.Identifier;
import net.minecraft.util.ARGB;
import net.minecraft.util.Mth;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import net.voxelindustry.voidheart.client.util.GameClock;
import net.voxelindustry.voidheart.VoidHeart;
import net.voxelindustry.voidheart.common.content.beam.BeamResolver;
import net.voxelindustry.voidheart.common.content.beam.BeamTrack;
import net.voxelindustry.voidheart.common.content.beam.LevelBeamWorldView;
import net.voxelindustry.voidheart.common.content.essence.RavenousRelayTile;
import net.voxelindustry.voidheart.common.content.essence.RelayNetwork;
import net.voxelindustry.voidheart.common.content.shatterforge.ShatterForgeTile;
import net.voxelindustry.voidheart.common.setup.VoidHeartBlocks;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;

/**
 * While a Ravenous Collector or Relay is in hand near a Shatter Forge, shows where the forge's tracks want one.
 * <p>
 * A collector is offered the spots over the pairs of every track that has no collector yet and carries its own beam, as a faint ghost of the collector
 * in an outline. A relay is offered, for each track's collector that no relay feeds yet, the nearest free spot from which a relay would see it, outlined
 * with a line to the collector it would feed. Both are worked out by the forge's own beam rules and the relay's own sight, every half second; a frame only
 * draws the few found, as additive lines that write no depth, and the ghosts through the translucent entity pass.
 */
public final class ForgeSlotHintRender
{
    // Tracks reach up to 32 blocks from their forge, a little more brings a whole graph in as one walks along it
    private static final int   FORGE_RANGE   = 40;
    private static final int   RESCAN_TICKS  = 10;
    private static final int   LOW_ALPHA     = 90;
    private static final int   HIGH_ALPHA    = 200;
    private static final float PULSE_RATE    = 0.15F;
    private static final float HALF_WIDTH    = 0.018F;
    private static final double INFLATE      = 0.04;
    private static final int   GHOST_COLOR   = ARGB.color(110, 140, 200, 255);
    private static final int   COLLECTOR_RGB = 0x8CC8FF;
    private static final int   RELAY_RGB     = 0xE8F04A;
    private static final int   LINK_ALPHA    = 140;

    private static final StaticGeoGhostRender COLLECTOR_GHOST = new StaticGeoGhostRender(
            Identifier.fromNamespaceAndPath(VoidHeart.MODID, "ravenous_collector"),
            Identifier.fromNamespaceAndPath(VoidHeart.MODID, "textures/block/ravenous_collector.png"));

    private record RelaySpot(BlockPos spot, BlockPos collector)
    {
    }

    private static final List<BlockPos>  collectorSpots = new ArrayList<>();
    private static final List<RelaySpot> relaySpots     = new ArrayList<>();
    private static ClientLevel scannedLevel;
    private static Item        scannedFor;
    private static long        scannedAt;

    private ForgeSlotHintRender()
    {
    }

    /** Lets go of the world it last scanned, on leaving it. */
    public static void clear()
    {
        scannedLevel = null;
        scannedFor = null;
        collectorSpots.clear();
        relaySpots.clear();
    }

    public static void collectSubmits(LevelRenderContext context)
    {
        var minecraft = Minecraft.getInstance();
        var player = minecraft.player;
        var level = minecraft.level;
        if (player == null || level == null)
            return;
        var held = held(player);
        if (held == null)
            return;
        if (level != scannedLevel || held != scannedFor || Math.abs(level.getGameTime() - scannedAt) >= RESCAN_TICKS)
            scan(level, player.blockPosition(), held);
        if (collectorSpots.isEmpty() && relaySpots.isEmpty())
            return;

        var levelState = context.levelState();
        var camera = levelState.cameraRenderState.pos;
        float time = GameClock.looping(levelState.gameTime, levelState.worldPartialTicks);
        int alpha = Math.round(Mth.lerp(0.5F + 0.5F * Mth.sin(time * PULSE_RATE), LOW_ALPHA, HIGH_ALPHA));
        var collectors = List.copyOf(collectorSpots);
        var relays = List.copyOf(relaySpots);

        var poseStack = context.poseStack();
        for (var spot : collectors)
        {
            poseStack.pushPose();
            poseStack.translate(spot.getX() - camera.x, spot.getY() - camera.y, spot.getZ() - camera.z);
            COLLECTOR_GHOST.submit(poseStack, context.submitNodeCollector(), GHOST_COLOR);
            poseStack.popPose();
        }
        context.submitNodeCollector().submitCustomGeometry(poseStack, VoidHeartRenderTypes.GLOW, (pose, buffer) ->
        {
            for (var spot : collectors)
                RelayLinkPreviewRender.outline(pose, buffer, new AABB(spot).inflate(INFLATE), camera, ARGB.color(alpha, COLLECTOR_RGB), HALF_WIDTH);
            for (var relay : relays)
            {
                RelayLinkPreviewRender.outline(pose, buffer, new AABB(relay.spot()).deflate(5 / 16D), camera, ARGB.color(alpha, RELAY_RGB), HALF_WIDTH);
                RelayLinkPreviewRender.ribbon(pose, buffer, Vec3.atCenterOf(relay.spot()), Vec3.atCenterOf(relay.collector()), camera, HALF_WIDTH,
                        ARGB.color(LINK_ALPHA, RELAY_RGB));
            }
        });
    }

    /** Where a collector is being offered, as last scanned. */
    public static List<BlockPos> shownCollectorSpots()
    {
        return List.copyOf(collectorSpots);
    }

    /** Where a relay is being offered, as last scanned. */
    public static List<BlockPos> shownRelaySpots()
    {
        return relaySpots.stream().map(RelaySpot::spot).toList();
    }

    private static Item held(Player player)
    {
        for (var hand : InteractionHand.values())
        {
            var stack = player.getItemInHand(hand);
            if (stack.is(VoidHeartBlocks.RAVENOUS_COLLECTOR.asItem()))
                return stack.getItem();
            if (stack.is(VoidHeartBlocks.RAVENOUS_RELAY.asItem()))
                return stack.getItem();
        }
        return null;
    }

    private static void scan(ClientLevel level, BlockPos around, Item held)
    {
        scannedLevel = level;
        scannedFor = held;
        scannedAt = level.getGameTime();
        collectorSpots.clear();
        relaySpots.clear();

        var tracks = new ArrayList<BeamTrack>();
        RelayNetwork.forEachTileInRange(level, around, FORGE_RANGE, tile ->
        {
            // A forge showing its preview already marks the spots over its pairs
            if (tile instanceof ShatterForgeTile forge && !(held == VoidHeartBlocks.RAVENOUS_COLLECTOR.asItem() && forge.isPreviewActive()))
                tracks.addAll(BeamResolver.resolve(new LevelBeamWorldView(level), forge.getBlockPos()).tracks());
        });

        // A relay never takes a spot a collector may want
        var pairTops = new HashSet<BlockPos>();
        tracks.forEach(track -> pairTops.addAll(track.pairTops()));

        if (held == VoidHeartBlocks.RAVENOUS_COLLECTOR.asItem())
        {
            for (var track : tracks)
            {
                for (var slot : track.collectorSlots())
                {
                    if (level.isEmptyBlock(slot))
                        collectorSpots.add(slot);
                }
            }
            return;
        }

        var fed = new HashSet<BlockPos>();
        for (var track : tracks)
        {
            var collector = track.collector();
            if (collector == null || !fed.add(collector) || !level.getBlockState(collector).is(VoidHeartBlocks.RAVENOUS_COLLECTOR))
                continue;
            // The forge draws through any relay that links its collector, so a track already fed asks for nothing
            if (!RavenousRelayTile.relaysReaching(level, collector).isEmpty())
                continue;
            for (var spot : track.relaySpots())
            {
                if (pairTops.contains(spot) || !level.getBlockState(spot).canBeReplaced())
                    continue;
                if (RavenousRelayTile.scanLinks(level, spot).collectors().contains(collector))
                {
                    relaySpots.add(new RelaySpot(spot, collector));
                    break;
                }
            }
        }
    }
}
