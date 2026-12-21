package net.voxelindustry.voidheart.client.render;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import com.mojang.math.Axis;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.client.renderer.entity.EntityRenderer;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.client.renderer.rendertype.RenderType;
import net.minecraft.client.renderer.rendertype.RenderTypes;
import net.minecraft.client.renderer.state.level.CameraRenderState;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.core.GlobalPos;
import net.minecraft.resources.Identifier;
import net.minecraft.util.LightCoordsUtil;
import net.minecraft.util.Mth;
import net.minecraft.world.item.ItemDisplayContext;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.AABB;
import net.voxelindustry.voidheart.client.render.state.TrawlAnchorRenderState;
import net.voxelindustry.voidheart.common.content.trawler.AnchorCharge;
import net.voxelindustry.voidheart.common.content.trawler.AnchorDefence;
import net.voxelindustry.voidheart.common.content.trawler.TrawlAnchorEntity;
import net.voxelindustry.voidheart.common.content.trawler.TrawlBalance;
import net.voxelindustry.voidheart.common.content.trawler.TrawlerContent;
import org.joml.Vector3f;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Map;
import java.util.WeakHashMap;

import static net.voxelindustry.voidheart.VoidHeart.MODID;

/**
 * A Trawl Anchor set in its bubble: the anchor standing on its flukes with its rings lit for its depth, four voidstone ribs on the block grid's axes
 * arched over it like the trawler's cage in miniature, and the dark filament climbing from it toward the roof as it charges. A rib is no smooth curve
 * but whole pixels stepping in toward the top, as a block would be drawn, standing in a socket banded with dull gold, with a gold inlay halfway up and a
 * gold cap where the four meet. A broken rib is gone, and grows back from its socket through the lull, pixel by pixel along its arch; the flakes of its
 * breaking are particles the server sends.
 * <p>
 * Render types. Ribs, sockets, gold and filament are {@link RenderTypes#entitySolid}: opaque, writing depth, lit by the world, every face wound
 * counter-clockwise seen from outside so the near faces are the ones kept. A rib is drawn as one box per run of its pixels in a row, which never overlap,
 * and the ribs stop short of the cap, so no two faces that show share a plane. Texture coordinates follow the world's pixels, so the stone runs on
 * across a rib's steps. The anchor is its own item model at full light, so its rings glow.
 * <p>
 * Once the anchor locks, the trawler's grapple comes down on a braid out of the dark above and closes on the ribs, see {@link #grapple}.
 * <p>
 * Per frame: the arch's pixels are worked out once; each frame turns at most 4 ribs of about 40 rows into boxes, plus 12 socket rows, a cap and a
 * filament of {@value #FILAMENT_SEGMENTS} segments, nothing cached. A grapple adds about 30 boxes of hook and 7 for each
 * {@value #BRAID_STEP} pixels of braid, some 600 for a braid 40 blocks long.
 */
public class TrawlAnchorRender extends EntityRenderer<TrawlAnchorEntity, TrawlAnchorRenderState>
{
    private static final Identifier STONE_TEXTURE = Identifier.fromNamespaceAndPath(MODID, "textures/block/voidstone_polished.png");
    private static final Identifier GOLD_TEXTURE = Identifier.fromNamespaceAndPath(MODID, "textures/block/cut_ravenous_gold.png");
    private static final RenderType STONE_TYPE = RenderTypes.entitySolid(STONE_TEXTURE);
    private static final RenderType GOLD_TYPE = RenderTypes.entitySolid(GOLD_TEXTURE);

    // The anchor stands on its flukes, sunk a hair into the floor, and turns slowly, faster as the charge fills, stopping where it stands once locked
    private static final float ANCHOR_SCALE = 1.3F;
    private static final float ANCHOR_LIFT = ANCHOR_SCALE / 2 - 0.06F;
    private static final float TURN_SPEED = 0.6F;
    private static final float TURN_SPEED_CHARGED = 2.4F;

    // The arch in whole pixels from the anchor's middle: its outer edge reaches out this far at the floor and up this high at the top
    private static final int RIB_REACH = Math.round(TrawlAnchorEntity.RIB_RADIUS * 16) + 1;
    private static final int RIB_TOP = Math.round(TrawlAnchorEntity.RIB_HEIGHT * 16) + 1;
    /** Through the arch, and across it. */
    private static final int RIB_THICKNESS = 2;
    private static final int RIB_HALF_WIDTH = 1;
    // Voidstone sockets the ribs stand in, a row of gold between two of stone
    private static final int SOCKET_HALF = 2;
    private static final int SOCKET_ROWS = 3;
    private static final int SOCKET_GOLD_ROW = 1;
    // A gold inlay across each rib halfway up its arch, as a share of the arch
    private static final float JOINT_AT = 0.5F;
    private static final float JOINT_SPAN = 0.03F;
    // The gold cap where the four ribs meet, which they stop short of
    private static final int CAP_HALF = 2;
    private static final int CAP_BELOW_TOP = 3;
    private static final int CAP_OVER_TOP = 1;
    /** Darkens the ribs' voidstone, so they stand out as a black cage against the bubble's stone, as the trawler's cage frame does. */
    private static final int STONE_TINT = 0xFF6E6E6E;
    // Darkens Ravenous Gold to the cage's dull inlay gold
    private static final int GOLD_TINT = 0xFF9E9E9E;

    private static final float FILAMENT_HALF = 0.5F / 16;
    private static final int FILAMENT_SEGMENTS = 10;
    private static final float FILAMENT_START = ANCHOR_LIFT + ANCHOR_SCALE / 2 - 0.1F;
    private static final float FILAMENT_SWAY = 0.06F;
    private static final float FILAMENT_SWAY_RATE = 0.035F;
    private static final int FILAMENT_TINT = 0xFF7C6E98;
    private static final int WHITE = 0xFFFFFFFF;

    // The grapple's hook at rest, in whole pixels from the anchor's middle and the floor: a shank over a cross of arms on the block grid's axes, a pixel
    // over the ribs' cap, and at each arm's end a tine forked round its rib, whose feet close under the rib as the grapple bites
    private static final int HOOK_BASE = RIB_TOP + CAP_OVER_TOP + 1;
    private static final int ARM_HEIGHT = 3;
    private static final int ARM_HALF = 2;
    private static final int SHANK_HALF = 2;
    private static final int SHANK_HEIGHT = 11;
    private static final int SHANK_GOLD_ROW = 6;
    /** Where a tine's inside stands out from the middle, closed over its rib and wide open as it comes down; it is this deep along its arm. */
    private static final int TINE_CLOSED = 12;
    private static final int TINE_OPEN = 16;
    private static final int TINE_DEPTH = 2;
    /** A tine's prongs stand this far either side of its rib's middle, a pixel clear of the rib, and reach down to this row. */
    private static final int PRONG_GAP = RIB_HALF_WIDTH + 1;
    private static final int PRONG_FOOT = 25;
    /** The hook rises this many pixels for a few ticks as its tines close, a lurch as the slack is taken up. */
    private static final int LURCH = 1;
    private static final int LURCH_TICKS = 4;
    /** The braid the hook comes down on: six strands round a core, stepping one place round every this many pixels, three each way. */
    private static final int BRAID_STEP = 8;
    private static final int BRAID_STRANDS = 6;
    private static final int[][] BRAID_RING = { { -1, -2 }, { 0, -2 }, { 1, -1 }, { 1, 0 }, { 0, 1 }, { -1, 1 }, { -2, 0 }, { -2, -1 } };
    private static final int BRAID_TINT = 0xFF5E5470;

    /** A rib's pixels in its own plane, outward from the middle and up from the floor, in order up the arch. */
    private static final List<ArchPixel> ARCH = arch();

    private record ArchPixel(int out, int up, float along)
    {
        boolean isGold()
        {
            return Math.abs(along - JOINT_AT) <= JOINT_SPAN;
        }
    }

    private static final Map<TrawlAnchorEntity, Turn> TURNS = new WeakHashMap<>();

    private static final class Turn
    {
        private float angle;
        private float at;

        private Turn(float at)
        {
            this.at = at;
        }
    }

    // One per depth, made on first use: item components are not bound yet when renderers are built
    private final ItemStack[] anchors = new ItemStack[TrawlBalance.MAX_DEPTH + 1];

    public TrawlAnchorRender(EntityRendererProvider.Context context)
    {
        super(context);
    }

    @Override
    public TrawlAnchorRenderState createRenderState()
    {
        return new TrawlAnchorRenderState();
    }

    @Override
    public void extractRenderState(TrawlAnchorEntity entity, TrawlAnchorRenderState state, float partialTicks)
    {
        super.extractRenderState(entity, state, partialTicks);
        state.charge = entity.chargeProgress();
        state.roof = entity.roof();
        float speed = entity.isLocked() ? 0 : Mth.lerp(state.charge, TURN_SPEED, TURN_SPEED_CHARGED);
        float now = entity.tickCount + partialTicks;
        var turn = TURNS.computeIfAbsent(entity, seen -> new Turn(now));
        turn.angle = (turn.angle + Math.max(0, now - turn.at) * speed) % 360;
        turn.at = now;
        state.turn = turn.angle;

        float regrowth = AnchorDefence.regrowth(Math.round(entity.ribLull + partialTicks));
        state.anyRib = false;
        for (int rib = 0; rib < AnchorDefence.RIBS; rib++)
        {
            // A swallowed rib doesn't grow back until it is retched up
            state.ribs[rib] = (entity.ribs() & 1 << rib) != 0 ? 1 : (entity.eatenRibs() & 1 << rib) != 0 ? 0 : regrowth;
            state.anyRib |= state.ribs[rib] >= 1;
        }

        int depth = Mth.clamp(entity.rings(), 0, TrawlBalance.MAX_DEPTH);
        if (anchors[depth] == null)
        {
            var stack = new ItemStack(TrawlerContent.TRAWL_ANCHOR);
            stack.set(TrawlerContent.ANCHOR_CHARGE, new AnchorCharge(GlobalPos.of(Level.OVERWORLD, entity.blockPosition()), 0, depth * TrawlBalance.CONTRAVOID_PER_DEPTH));
            anchors[depth] = stack;
        }
        Minecraft.getInstance().getItemModelResolver().updateForTopItem(state.anchor, anchors[depth], ItemDisplayContext.FIXED, entity.level(), null, entity.getId());
        state.grapple = entity.grappleAge(partialTicks);
        state.lineTop = entity.lineTop();
    }

    /** The ribs reach past the bare anchor's own box, and the filament climbs far over it. */
    @Override
    protected AABB getBoundingBoxForCulling(TrawlAnchorEntity entity, float partialTicks)
    {
        float reach = TrawlAnchorEntity.RIB_RADIUS + 0.5F;
        float top = Math.max(entity.grappleAge(partialTicks) >= 0 ? entity.lineTop() : entity.roof(), TrawlAnchorEntity.RIB_HEIGHT);
        return new AABB(entity.getX() - reach, entity.getY() - 0.1, entity.getZ() - reach, entity.getX() + reach, entity.getY() + top + 0.2, entity.getZ() + reach);
    }

    @Override
    public void submit(TrawlAnchorRenderState state, PoseStack poseStack, SubmitNodeCollector collector, CameraRenderState camera)
    {
        int light = state.lightCoords;
        collector.submitCustomGeometry(poseStack, STONE_TYPE, (pose, buffer) ->
        {
            for (int rib = 0; rib < AnchorDefence.RIBS; rib++)
            {
                if (state.ribs[rib] > 0)
                    rib(pose, buffer, rib, state.ribs[rib], false, light);
                // The socket stays when its rib is broken, the place it grows back from
                for (int row = 0; row < SOCKET_ROWS; row++)
                {
                    if (row != SOCKET_GOLD_ROW)
                        socketRow(pose, buffer, rib, row, STONE_TINT, light);
                }
            }
            if (state.grapple >= 0)
                grapple(pose, buffer, state, false, light);
            else if (state.charge > 0)
                filament(pose, buffer, state, light);
        });
        collector.submitCustomGeometry(poseStack, GOLD_TYPE, (pose, buffer) ->
        {
            for (int rib = 0; rib < AnchorDefence.RIBS; rib++)
            {
                if (state.ribs[rib] > 0)
                    rib(pose, buffer, rib, state.ribs[rib], true, light);
                socketRow(pose, buffer, rib, SOCKET_GOLD_ROW, GOLD_TINT, light);
            }
            if (state.anyRib)
                box(pose, buffer, -CAP_HALF, RIB_TOP - CAP_BELOW_TOP, -CAP_HALF, CAP_HALF, RIB_TOP + CAP_OVER_TOP, CAP_HALF, GOLD_TINT, light);
            if (state.grapple >= 0)
                grapple(pose, buffer, state, true, light);
        });

        poseStack.pushPose();
        poseStack.translate(0, ANCHOR_LIFT, 0);
        poseStack.rotate(Axis.YP.rotationDegrees(state.turn));
        poseStack.scale(ANCHOR_SCALE, ANCHOR_SCALE, ANCHOR_SCALE);
        state.anchor.submit(poseStack, collector, LightCoordsUtil.FULL_BRIGHT, OverlayTexture.NO_OVERLAY, 0);
        poseStack.popPose();

        super.submit(state, poseStack, collector, camera);
    }

    /**
     * The pixels of a rib's arch: those whose middles lie between two quarter ellipses {@value #RIB_THICKNESS} pixels apart, from the socket's top to
     * the cap's side. Pixels steeper than they are wide stack into columns and flatter ones into rows, as a curve is drawn in whole pixels.
     */
    private static List<ArchPixel> arch()
    {
        var pixels = new ArrayList<ArchPixel>();
        int innerReach = RIB_REACH - RIB_THICKNESS;
        int innerTop = RIB_TOP - RIB_THICKNESS;
        for (int out = CAP_HALF; out < RIB_REACH; out++)
        {
            for (int up = SOCKET_ROWS; up < RIB_TOP; up++)
            {
                float x = out + 0.5F;
                float y = up + 0.5F;
                boolean inOuter = square(x / RIB_REACH) + square(y / RIB_TOP) <= 1;
                boolean pastInner = square(x / innerReach) + square(y / innerTop) > 1;
                if (inOuter && pastInner)
                    pixels.add(new ArchPixel(out, up, (float) (Math.atan2(y / RIB_TOP, x / RIB_REACH) / Mth.HALF_PI)));
            }
        }
        pixels.sort(Comparator.comparingDouble(ArchPixel::along));
        return List.copyOf(pixels);
    }

    private static float square(float value)
    {
        return value * value;
    }

    /**
     * A rib up to how far it stands, in stone or only its gold inlay: its pixels so far up the arch, each row's runs of one material as a box.
     */
    private static void rib(PoseStack.Pose pose, VertexConsumer buffer, int rib, float stands, boolean gold, int light)
    {
        int count = 0;
        while (count < ARCH.size() && ARCH.get(count).along() <= stands)
            count++;
        // Rows bottom up, each cut into runs of neighbouring pixels of one material
        var rows = new boolean[RIB_TOP][RIB_REACH];
        for (int index = 0; index < count; index++)
        {
            var pixel = ARCH.get(index);
            if (pixel.isGold() == gold)
                rows[pixel.up()][pixel.out()] = true;
        }
        for (int up = 0; up < RIB_TOP; up++)
        {
            var row = rows[up];
            int out = 0;
            while (out < RIB_REACH)
            {
                if (!row[out])
                {
                    out++;
                    continue;
                }
                int from = out;
                while (out < RIB_REACH && row[out])
                    out++;
                ribBox(pose, buffer, rib, from, out, up, up + 1, -RIB_HALF_WIDTH, RIB_HALF_WIDTH, gold ? GOLD_TINT : STONE_TINT, light);
            }
        }
    }

    private static void socketRow(PoseStack.Pose pose, VertexConsumer buffer, int rib, int row, int color, int light)
    {
        int middle = RIB_REACH - RIB_THICKNESS / 2;
        ribBox(pose, buffer, rib, middle - SOCKET_HALF, middle + SOCKET_HALF, row, row + 1, -SOCKET_HALF, SOCKET_HALF, color, light);
    }

    /**
     * A box in a rib's own frame, in pixels: out from the middle along its axis, up from the floor, and across.
     */
    private static void ribBox(PoseStack.Pose pose, VertexConsumer buffer, int rib, int out0, int out1, int up0, int up1, int across0, int across1, int color,
                               int light)
    {
        int dx = Math.round((float) Math.cos(AnchorDefence.angleOf(rib)));
        int dz = Math.round((float) Math.sin(AnchorDefence.angleOf(rib)));
        int x0 = dx != 0 ? Math.min(dx * out0, dx * out1) : across0;
        int x1 = dx != 0 ? Math.max(dx * out0, dx * out1) : across1;
        int z0 = dz != 0 ? Math.min(dz * out0, dz * out1) : across0;
        int z1 = dz != 0 ? Math.max(dz * out0, dz * out1) : across1;
        box(pose, buffer, x0, up0, z0, x1, up1, z1, color, light);
    }

    /**
     * The dark filament climbing from the anchor's top toward the roof, reaching it as the charge fills, swaying a little and held at the anchor.
     */
    private static void filament(PoseStack.Pose pose, VertexConsumer buffer, TrawlAnchorRenderState state, int light)
    {
        float top = FILAMENT_START + (state.roof - FILAMENT_START) * state.charge;
        if (top <= FILAMENT_START)
            return;
        var side = new Vector3f(FILAMENT_HALF, 0, 0);
        var depth = new Vector3f(0, 0, FILAMENT_HALF);
        Vector3f[] previous = null;
        float vPrevious = 0;
        for (int i = 0; i <= FILAMENT_SEGMENTS; i++)
        {
            float along = i / (float) FILAMENT_SEGMENTS;
            // Held still at the anchor, free at its climbing end
            float sway = Mth.sin(along * Mth.HALF_PI) * FILAMENT_SWAY;
            var point = new Vector3f(sway * Mth.sin(state.ageInTicks * FILAMENT_SWAY_RATE + along * 3), Mth.lerp(along, FILAMENT_START, top),
                    sway * Mth.cos(state.ageInTicks * FILAMENT_SWAY_RATE * 0.73F + along * 2));
            Vector3f[] ring = {
                    new Vector3f(point).add(side).add(depth),
                    new Vector3f(point).sub(side).add(depth),
                    new Vector3f(point).sub(side).sub(depth),
                    new Vector3f(point).add(side).sub(depth)
            };
            float v = -point.y;
            if (previous != null)
            {
                for (int face = 0; face < 4; face++)
                {
                    int next = (face + 1) % 4;
                    var outward = new Vector3f(previous[face]).add(previous[next]).add(ring[face]).add(ring[next]).mul(0.25F).sub(point);
                    outward.y = 0;
                    quad(pose, buffer, previous[face], previous[next], ring[next], ring[face], 0, vPrevious, 2 * FILAMENT_HALF, v, outward, FILAMENT_TINT, light);
                }
            }
            previous = ring;
            vPrevious = v;
        }
        if (previous != null)
            quad(pose, buffer, previous[0], previous[1], previous[2], previous[3], 0, 0, 2 * FILAMENT_HALF, 2 * FILAMENT_HALF, new Vector3f(0, 1, 0), FILAMENT_TINT, light);
    }

    /**
     * The trawler's grapple, in stone or only its gold: the hook dropping out of the dark down its braid to rest a pixel over the ribs' cap, its tines
     * wide open, then sliding in pixel by pixel to fork round the ribs, their feet closing under them as the slack is taken up with a lurch. The braid's
     * steps keep to the world's pixels, so the hook is seen to slide down it rather than the braid to come down with the hook.
     */
    private static void grapple(PoseStack.Pose pose, VertexConsumer buffer, TrawlAnchorRenderState state, boolean gold, int light)
    {
        float age = state.grapple;
        int drop = TrawlBalance.GRAPPLE_DROP_TICKS;
        int close = TrawlBalance.GRAPPLE_CLOSE_TICKS;
        int lineTop = Math.round(state.lineTop * 16);
        int restTop = HOOK_BASE + ARM_HEIGHT + SHANK_HEIGHT;
        int lift = age < drop ? Math.round((lineTop - restTop) * (1 - age / drop)) : age >= drop + close && age < drop + close + LURCH_TICKS ? LURCH : 0;
        int tine = age < drop ? TINE_OPEN : Math.max(TINE_CLOSED, TINE_OPEN - (int) ((age - drop) / close * (TINE_OPEN - TINE_CLOSED + 1)));
        // The feet turn in once the tines stand round the ribs, a pixel, then meet under them
        int feet = tine > TINE_CLOSED ? 0 : age < drop + close ? 1 : 2;

        int base = HOOK_BASE + lift;
        int color = gold ? GOLD_TINT : STONE_TINT;
        if (!gold)
        {
            // The shank, banded with gold, on the cross of arms
            box(pose, buffer, -SHANK_HALF, base + ARM_HEIGHT, -SHANK_HALF, SHANK_HALF, base + ARM_HEIGHT + SHANK_GOLD_ROW, SHANK_HALF, color, light);
            box(pose, buffer, -SHANK_HALF, base + ARM_HEIGHT + SHANK_GOLD_ROW + 1, -SHANK_HALF, SHANK_HALF, base + ARM_HEIGHT + SHANK_HEIGHT, SHANK_HALF, color, light);
            box(pose, buffer, -ARM_HALF, base, -ARM_HALF, ARM_HALF, base + ARM_HEIGHT, ARM_HALF, color, light);
        }
        else
            box(pose, buffer, -SHANK_HALF, base + ARM_HEIGHT + SHANK_GOLD_ROW, -SHANK_HALF, SHANK_HALF, base + ARM_HEIGHT + SHANK_GOLD_ROW + 1, SHANK_HALF, color, light);

        int head = PRONG_GAP + 1;
        int foot = PRONG_FOOT + lift;
        for (int rib = 0; rib < AnchorDefence.RIBS; rib++)
        {
            if (!gold)
            {
                // The arm, the tine's head across it, and its two prongs down either side of the rib
                ribBox(pose, buffer, rib, ARM_HALF, tine, base, base + ARM_HEIGHT, -ARM_HALF, ARM_HALF, color, light);
                ribBox(pose, buffer, rib, tine, tine + TINE_DEPTH, base, base + ARM_HEIGHT - 1, -head, head, color, light);
                ribBox(pose, buffer, rib, tine, tine + TINE_DEPTH, foot, base, -head, -PRONG_GAP, color, light);
                ribBox(pose, buffer, rib, tine, tine + TINE_DEPTH, foot, base, PRONG_GAP, head, color, light);
                if (feet == 1)
                {
                    ribBox(pose, buffer, rib, tine, tine + TINE_DEPTH, foot, foot + 1, -PRONG_GAP, -PRONG_GAP + 1, color, light);
                    ribBox(pose, buffer, rib, tine, tine + TINE_DEPTH, foot, foot + 1, PRONG_GAP - 1, PRONG_GAP, color, light);
                }
                else if (feet == 2)
                    ribBox(pose, buffer, rib, tine, tine + TINE_DEPTH, foot - 1, foot, -head, head, color, light);
            }
            else
                // A thin gold inlay along the top of each tine's head
                ribBox(pose, buffer, rib, tine, tine + TINE_DEPTH, base + ARM_HEIGHT - 1, base + ARM_HEIGHT, -head, head, color, light);
        }

        if (!gold)
            braid(pose, buffer, base + ARM_HEIGHT + SHANK_HEIGHT, lineTop, light);
    }

    /**
     * Six one-pixel strands round a core from the hook up to where the braid comes from, each stepping a place round every {@value #BRAID_STEP} pixels
     * of the world's height, half one way from the even places and half the other way from the odd, so no two ever share one.
     */
    private static void braid(PoseStack.Pose pose, VertexConsumer buffer, int bottom, int top, int light)
    {
        int y = bottom;
        while (y < top)
        {
            int step = Math.floorDiv(y, BRAID_STEP);
            int y1 = Math.min(top, (step + 1) * BRAID_STEP);
            box(pose, buffer, -1, y, -1, 1, y1, 1, STONE_TINT, light);
            for (int strand = 0; strand < BRAID_STRANDS; strand++)
            {
                int start = (strand / 2 * BRAID_RING.length / 3 & ~1) | strand % 2;
                int place = Math.floorMod(strand % 2 == 0 ? start + step : start - step, BRAID_RING.length);
                var cell = BRAID_RING[place];
                box(pose, buffer, cell[0], y, cell[1], cell[0] + 1, y1, cell[1] + 1, BRAID_TINT, light);
            }
            y = y1;
        }
    }

    /**
     * A box given in whole pixels from the anchor's middle and the floor, textured by the world's pixels: the anchor stands in the middle of its block,
     * so its middle is half a block off the texture's grid across, and on it upward.
     */
    private static void box(PoseStack.Pose pose, VertexConsumer buffer, int px0, int py0, int pz0, int px1, int py1, int pz1, int color, int light)
    {
        float x0 = px0 / 16F, y0 = py0 / 16F, z0 = pz0 / 16F;
        float x1 = px1 / 16F, y1 = py1 / 16F, z1 = pz1 / 16F;
        var a = new Vector3f(x0, y0, z0);
        var b = new Vector3f(x1, y0, z0);
        var c = new Vector3f(x1, y0, z1);
        var d = new Vector3f(x0, y0, z1);
        var e = new Vector3f(x0, y1, z0);
        var f = new Vector3f(x1, y1, z0);
        var g = new Vector3f(x1, y1, z1);
        var h = new Vector3f(x0, y1, z1);
        var us = span(x0 + 0.5F, x1 + 0.5F);
        var ws = span(z0 + 0.5F, z1 + 0.5F);
        var vs = span(-y1, -y0);
        quad(pose, buffer, a, b, c, d, us[0], ws[0], us[1], ws[1], new Vector3f(0, -1, 0), color, light);
        quad(pose, buffer, e, f, g, h, us[0], ws[0], us[1], ws[1], new Vector3f(0, 1, 0), color, light);
        quad(pose, buffer, e, f, b, a, us[0], vs[0], us[1], vs[1], new Vector3f(0, 0, -1), color, light);
        quad(pose, buffer, h, g, c, d, us[0], vs[0], us[1], vs[1], new Vector3f(0, 0, 1), color, light);
        quad(pose, buffer, e, h, d, a, ws[0], vs[0], ws[1], vs[1], new Vector3f(-1, 0, 0), color, light);
        quad(pose, buffer, f, g, c, b, ws[0], vs[0], ws[1], vs[1], new Vector3f(1, 0, 0), color, light);
    }

    /**
     * Where a stretch of the world falls on a block's texture, kept within it: a stretch running over a block's edge is moved back inside, as a box never
     * spans more than a block.
     */
    private static float[] span(float from, float to)
    {
        float length = Math.min(1, to - from);
        float start = from - Mth.floor(from);
        if (start + length > 1)
            start = 1 - length;
        return new float[] { start, start + length };
    }

    /**
     * A face through four corners in order round it, wound counter-clockwise seen from the side its outward normal points to, whichever way they came.
     */
    static void quad(PoseStack.Pose pose, VertexConsumer buffer, Vector3f a, Vector3f b, Vector3f c, Vector3f d,
                             float u0, float v0, float u1, float v1, Vector3f outward, int color, int light)
    {
        var normal = new Vector3f(outward).normalize();
        var turn = new Vector3f(b).sub(a).cross(new Vector3f(c).sub(a));
        if (turn.dot(normal) < 0)
        {
            vertex(pose, buffer, a, u0, v0, color, light, normal);
            vertex(pose, buffer, d, u0, v1, color, light, normal);
            vertex(pose, buffer, c, u1, v1, color, light, normal);
            vertex(pose, buffer, b, u1, v0, color, light, normal);
        }
        else
        {
            vertex(pose, buffer, a, u0, v0, color, light, normal);
            vertex(pose, buffer, b, u1, v0, color, light, normal);
            vertex(pose, buffer, c, u1, v1, color, light, normal);
            vertex(pose, buffer, d, u0, v1, color, light, normal);
        }
    }

    private static void vertex(PoseStack.Pose pose, VertexConsumer buffer, Vector3f at, float u, float v, int color, int light, Vector3f normal)
    {
        buffer.addVertex(pose, at.x, at.y, at.z)
                .setColor(color)
                .setUv(u, v)
                .setOverlay(OverlayTexture.NO_OVERLAY)
                .setLight(light)
                .setNormal(pose, normal.x, normal.y, normal.z);
    }
}
