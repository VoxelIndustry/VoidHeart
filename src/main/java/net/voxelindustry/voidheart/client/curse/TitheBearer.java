package net.voxelindustry.voidheart.client.curse;

import com.mojang.blaze3d.systems.RenderSystem;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import com.mojang.renderpearl.api.textures.FilterMode;
import net.minecraft.client.Minecraft;
import net.minecraft.client.player.AbstractClientPlayer;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.client.renderer.entity.LivingEntityRenderer;
import net.minecraft.client.renderer.entity.state.LivingEntityRenderState;
import net.minecraft.client.renderer.rendertype.RenderType;
import net.minecraft.client.renderer.rendertype.RenderTypes;
import net.minecraft.client.renderer.texture.DynamicTexture;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.client.resources.sounds.SimpleSoundInstance;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.resources.Identifier;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.ARGB;
import net.minecraft.util.LightCoordsUtil;
import net.minecraft.util.Mth;
import net.minecraft.util.RandomSource;
import net.minecraft.world.attribute.EnvironmentAttributes;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.LightLayer;
import net.minecraft.world.level.block.RenderShape;
import net.minecraft.world.level.block.SnowLayerBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.shapes.Shapes;
import net.minecraft.world.phys.shapes.VoxelShape;
import net.minecraft.world.level.dimension.DimensionType;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import net.voxelindustry.voidheart.mixin.client.LivingEntityRendererTitheInvoker;
import org.joml.Matrix4f;
import org.joml.Matrix4fc;
import org.joml.Vector3f;
import org.jspecify.annotations.Nullable;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;

import static net.voxelindustry.voidheart.VoidHeart.MODID;

/**
 * The tithe on one player, as every client near them sees it: their own outline, posed as they stand, laid along the light onto the faces it reaches, and
 * whatever the tithe grows on it. The mask is drawn once a tick in ground pixels and the faces it lands on are gathered with it; each frame only slides it
 * with the player's motion between ticks.
 */
public final class TitheBearer
{
    private static final float STRETCH_TALL = 0.38F;
    private static final float STRETCH_WIDE = 0.12F;
    private static final float HEAD_SWELL   = 0.5F;

    private static final float BITE_VOLUME       = 0.9F;
    private static final float BITE_PITCH        = 0.5F;
    private static final float BITE_PITCH_SPREAD = 0.2F;
    private static final float BITE_DEEP_VOLUME  = 0.6F;
    private static final float BITE_DEEP_PITCH   = 0.8F;
    private static final float SWALLOW_VOLUME    = 0.8F;
    private static final float SWALLOW_PITCH     = 0.55F;

    private static final int CORE_ALPHA = 196;
    private static final int RIM_ALPHA  = 150;


    private static final int    LIGHT_EVERY      = 10;
    private static final int    LIGHT_SCAN       = 7;
    private static final float  BEHIND_PREFERRED = 2.5F;
    private static final double LIGHT_TURN_SHARE = 0.08;
    private static final double BODY_MIDDLE      = 0.9;

    private static final int    SIZE_STEP        = 64;
    private static final int    MAX_SIZE         = 512;
    private static final int    WINDOW_MARGIN    = 3;
    private static final double FLOOR_LEEWAY     = 0.55;
    private static final double UPSTREAM_LEEWAY  = 0.3;
    private static final double UNDER_LEEWAY     = 0.5;
    private static final float  SHADE_LIFT       = 0.006F;
    private static final float  GLOW_LIFT        = 0.012F;

    private static final String HEAD      = "/head";
    private static final String BODY      = "/body";
    private static final String RIGHT_ARM = "/right_arm";
    private static final String LEFT_ARM  = "/left_arm";

    private final int        entityId;
    private final long       seed;
    private final Identifier shadeId;
    private final Identifier glowId;
    private final RenderType shadeType;
    private final RenderType glowType;
    private final TitheCanvas canvas = new TitheCanvas();
    private final TitheGesture  reach  = new TitheGesture();
    private final TitheRhythm   rhythm = new TitheRhythm();
    private final RandomSource  random;
    private final float[]     yawHistory = new float[TitheTimeline.LAG_TICKS + 1];
    private final List<Face>  faces = new ArrayList<>();

    private int age;
    private int bitesHeard;
    private boolean primed;
    private @Nullable TitheGround light;
    private @Nullable TitheGround ground;
    private @Nullable TitheDrape  drape;
    private @Nullable Features shoulders;
    private @Nullable ClampedTexture shade;
    private @Nullable ClampedTexture glow;
    private int reachSide;
    private @Nullable Entity target;

    private double tickX;
    private double tickY;
    private double tickZ;
    private double lastTickX;
    private double lastTickY;
    private double lastTickZ;

    TitheBearer(int entityId, long seed, int age)
    {
        this.entityId = entityId;
        this.seed = seed;
        this.age = age;
        shadeId = Identifier.fromNamespaceAndPath(MODID, "dynamic/curse_tithe_" + entityId);
        glowId = Identifier.fromNamespaceAndPath(MODID, "dynamic/curse_tithe_glow_" + entityId);
        random = RandomSource.create(seed ^ entityId);
        shadeType = RenderTypes.entityShadow(shadeId);
        glowType = RenderTypes.eyes(glowId);
    }

    public int entityId()
    {
        return entityId;
    }

    public int age()
    {
        return age;
    }

    boolean isFinished()
    {
        return age >= TitheTimeline.DURATION;
    }

    boolean showing()
    {
        return TitheTimeline.presence(age) > 0;
    }

    public TitheCanvas canvas()
    {
        return canvas;
    }

    public TitheGesture reach()
    {
        return reach;
    }

    public @Nullable TitheGround ground()
    {
        return ground;
    }

    public @Nullable Entity target()
    {
        return target;
    }

    public int bitesHeard()
    {
        return bitesHeard;
    }

    public int faceCount()
    {
        return faces.size();
    }

    public int wallFaceCount()
    {
        return (int) faces.stream().filter(face -> face.side().getAxis().isHorizontal()).count();
    }

    void tick(Minecraft minecraft, AbstractClientPlayer player, @Nullable Entity nearest)
    {
        age++;
        if (!primed)
        {
            Arrays.fill(yawHistory, player.yBodyRot);
            tickX = player.getX();
            tickY = player.getY();
            tickZ = player.getZ();
            primed = true;
        }
        System.arraycopy(yawHistory, 0, yawHistory, 1, yawHistory.length - 1);
        yawHistory[0] = player.yBodyRot;

        lastTickX = tickX;
        lastTickY = tickY;
        lastTickZ = tickZ;
        tickX = player.getX();
        tickY = player.getY();
        tickZ = player.getZ();

        if (light == null || age % LIGHT_EVERY == 0)
            light = lightFor(player);
        ground = ground == null ? light : ground.approach(light, LIGHT_TURN_SHARE);
        ground = ground.withFloor(floorUnder(player));

        if (!TitheTimeline.reaching(age))
            target = null;
        else if (target == null || !TitheBearers.reachable(player, target) || reach.length() < 1.0E-3
                || target.distanceToSqr(player) > TitheBearers.LET_GO_RANGE * TitheBearers.LET_GO_RANGE)
            target = nearest;

        draw(minecraft, player, ground);
        var beat = rhythm.tick(target != null && reach.touching(), random);
        if (beat != TitheRhythm.Beat.NONE && target != null)
            eat(minecraft, beat, target.position());
        gatherFaces(player.level(), ground);
        upload();
    }

    /**
     * The top of the ground the bearer stands on, or is in the air over, so the shadow leaves their feet as they jump.
     */
    private static double floorUnder(AbstractClientPlayer player)
    {
        // Standing, the feet are on the floor, even with the middle of the body over an edge
        if (player.onGround())
            return player.getY();
        var found = TitheDrape.surfaceFrom(tops(player.level()), player.getBlockX(), player.getBlockZ(), player.getY(), player.getY());
        return found == null ? player.getY() : found.top();
    }

    /**
     * Where on the mask an entity's feet fall: on the cloth's ground where it lies over their column, along the light otherwise.
     */
    private double groundX(TitheGround ground, Entity entity)
    {
        int x = entity.getBlockX();
        int z = entity.getBlockZ();
        if (onDrape(x, z, entity))
            return drape.groundX(x, z, entity.getX(), Math.max(0, entity.getY() - drape.surface(x, z)));
        return ground.groundX(entity.getX(), entity.getY());
    }

    private double groundZ(TitheGround ground, Entity entity)
    {
        int x = entity.getBlockX();
        int z = entity.getBlockZ();
        if (onDrape(x, z, entity))
            return drape.groundZ(x, z, entity.getZ(), Math.max(0, entity.getY() - drape.surface(x, z)));
        return ground.groundZ(entity.getZ(), entity.getY());
    }

    /**
     * Whether the cloth lies under the entity's feet in their column, rather than over their head on a roof or ledge it climbed.
     */
    private boolean onDrape(int x, int z, Entity entity)
    {
        if (drape == null)
            return false;
        double surface = drape.surface(x, z);
        return !Double.isNaN(surface) && entity.getY() >= surface - UNDER_LEEWAY;
    }

    /**
     * Whether someone stands within a hand's length of the shoulder nearer them on the ground, where the arm has no room to reach and is better spent on
     * someone further.
     */
    boolean withinHand(Entity entity)
    {
        if (ground == null || shoulders == null)
            return false;
        double x = groundX(ground, entity);
        double z = groundZ(ground, entity);
        double nearer = Math.min(Mth.lengthSquared(x - shoulders.rightShoulderX, z - shoulders.rightShoulderZ),
                Mth.lengthSquared(x - shoulders.leftShoulderX, z - shoulders.leftShoulderZ));
        return nearer <= TitheGesture.STOP_SHORT * TitheGesture.STOP_SHORT;
    }

    /**
     * Where the strongest light falls from: the sun or moon if the sky lights the player more than any lamp, otherwise the brightest light near them,
     * one behind them counting for more so the shadow tends to fall where they look.
     */
    private TitheGround lightFor(AbstractClientPlayer player)
    {
        Level level = player.level();
        var feet = player.blockPosition();
        double floor = player.getY();
        float yaw = player.getYRot();

        int blockLight = level.getBrightness(LightLayer.BLOCK, feet);
        int skyLight = level.getBrightness(LightLayer.SKY, feet) - level.getSkyDarken();
        if (level.dimensionType().skybox() == DimensionType.Skybox.OVERWORLD && level.canSeeSky(feet) && skyLight >= blockLight)
        {
            float angle = level.environmentAttributes().getValue(EnvironmentAttributes.SUN_ANGLE, player.position()) * Mth.DEG_TO_RAD;
            double sunX = -Mth.sin(angle);
            double sunY = Mth.cos(angle);
            if (sunY < 0)
            {
                sunX = -sunX;
                sunY = -sunY;
            }
            return TitheGround.fromLight(sunX, sunY, 0, yaw, floor);
        }

        var look = Vec3.directionFromRotation(0, yaw);
        var middle = player.position().add(0, BODY_MIDDLE, 0);
        BlockPos best = null;
        double bestScore = 0;
        var pos = new BlockPos.MutableBlockPos();
        for (int dy = -LIGHT_SCAN; dy <= LIGHT_SCAN; dy++)
            for (int dz = -LIGHT_SCAN; dz <= LIGHT_SCAN; dz++)
                for (int dx = -LIGHT_SCAN; dx <= LIGHT_SCAN; dx++)
                {
                    pos.set(feet.getX() + dx, feet.getY() + dy, feet.getZ() + dz);
                    int emission = level.getBlockState(pos).getLightEmission();
                    if (emission <= 0)
                        continue;
                    double ox = pos.getX() + 0.5 - middle.x;
                    double oy = pos.getY() + 0.5 - middle.y;
                    double oz = pos.getZ() + 0.5 - middle.z;
                    double score = emission * emission / (1 + ox * ox + oy * oy + oz * oz);
                    if (ox * look.x + oz * look.z < 0)
                        score *= BEHIND_PREFERRED;
                    if (score > bestScore)
                    {
                        bestScore = score;
                        best = pos.immutable();
                    }
                }

        if (best == null)
            return light != null ? light : TitheGround.fromLight(-look.x, 1, -look.z, yaw, floor);
        return TitheGround.fromLight(best.getX() + 0.5 - middle.x, best.getY() + 0.5 - middle.y, best.getZ() + 0.5 - middle.z, yaw, floor);
    }

    private void draw(Minecraft minecraft, AbstractClientPlayer player, TitheGround ground)
    {
        var renderer = minecraft.getEntityRenderDispatcher().getRenderer(player);
        if (!(renderer instanceof LivingEntityRenderer<?, ?, ?> living))
            return;
        @SuppressWarnings("unchecked")
        var state = (LivingEntityRenderState) ((LivingEntityRenderer<AbstractClientPlayer, LivingEntityRenderState, ?>) living).createRenderState(player, 1);
        @SuppressWarnings("unchecked")
        var model = (net.minecraft.client.model.EntityModel<LivingEntityRenderState>) living.getModel();
        // Its head stays up when the bearer looks down at it, so it looks back at them
        state.xRot = 0;
        model.setupAnim(state);

        float stretch = TitheTimeline.stretch(age);
        var poseStack = new PoseStack();
        poseStack.scale(1 + STRETCH_WIDE * stretch, 1 + STRETCH_TALL * stretch, 1 + STRETCH_WIDE * stretch);
        poseStack.scale(state.scale, state.scale, state.scale);
        var invoker = (LivingEntityRendererTitheInvoker) living;
        invoker.voidheart$setupRotations(state, poseStack, yawHistory[Math.min(TitheTimeline.lag(age), yawHistory.length - 1)], state.scale);
        poseStack.scale(-1, -1, 1);
        invoker.voidheart$scale(state, poseStack);
        poseStack.translate(0, -1.501F, 0);

        var shapes = new ArrayList<double[][]>();
        var rightArm = new ArrayList<double[][]>();
        var leftArm = new ArrayList<double[][]>();
        var feature = new Features();
        int hornPixels = TitheTimeline.hornPixels(age);
        int clawPixels = TitheTimeline.clawPixels(age);
        float headSwell = 1 + HEAD_SWELL * TitheTimeline.growth(age);
        var corner = new Vector3f();

        model.root().visit(poseStack, (pose, path, index, cube) ->
        {
            if (path.indexOf('/', 1) >= 0)
                return;
            boolean right = path.equals(RIGHT_ARM);
            boolean left = path.equals(LEFT_ARM);
            var into = right ? rightArm : left ? leftArm : shapes;
            if (index == 0 && (right || left))
            {
                pose.pose().transformPosition(0, 0, 0, corner);
                feature.shoulder(right, ground, tickX + corner.x, tickY + corner.y, tickZ + corner.z);
            }

            boolean head = path.equals(HEAD);
            Matrix4fc matrix = head ? new Matrix4f(pose.pose()).scale(headSwell) : pose.pose();
            into.add(project(matrix, ground, cube.minX, cube.minY, cube.minZ, cube.maxX, cube.maxY, cube.maxZ));
            if (index != 0)
                return;
            if (head)
            {
                feature.head(matrix, ground, tickX, tickY, tickZ);
                for (var box : TitheFigure.horns(seed, hornPixels, TitheTimeline.HORN_PIXELS))
                    shapes.add(project(matrix, ground, box[0], box[1], box[2], box[3], box[4], box[5]));
            }
            else if ((right || left) && clawPixels > 0)
            {
                for (var box : TitheFigure.claws(clawPixels, cube.minX, cube.maxX, cube.maxY, cube.minZ, cube.maxZ))
                    into.add(project(matrix, ground, box[0], box[1], box[2], box[3], box[4], box[5]));
            }
        });
        shoulders = feature;

        double reachFromX = reachSide > 0 ? feature.rightShoulderX : feature.leftShoulderX;
        double reachFromZ = reachSide > 0 ? feature.rightShoulderZ : feature.leftShoulderZ;
        if (target != null)
        {
            double targetX = groundX(ground, target);
            double targetZ = groundZ(ground, target);
            if (reach.length() < 1.0E-3)
            {
                double rightDistance = Mth.lengthSquared(targetX - feature.rightShoulderX, targetZ - feature.rightShoulderZ);
                double leftDistance = Mth.lengthSquared(targetX - feature.leftShoulderX, targetZ - feature.leftShoulderZ);
                reachSide = rightDistance <= leftDistance ? 1 : -1;
                reachFromX = reachSide > 0 ? feature.rightShoulderX : feature.leftShoulderX;
                reachFromZ = reachSide > 0 ? feature.rightShoulderZ : feature.leftShoulderZ;
            }
            reach.tick(true, reachFromX, reachFromZ, targetX, targetZ);
        }
        else
            reach.tick(false, reachFromX, reachFromZ, reachFromX, reachFromZ);
        if (reachSide <= 0 || !reach.replacesArm())
            shapes.addAll(rightArm);
        if (reachSide >= 0 || !reach.replacesArm())
            shapes.addAll(leftArm);

        double minX = Double.MAX_VALUE;
        double minZ = Double.MAX_VALUE;
        double maxX = -Double.MAX_VALUE;
        double maxZ = -Double.MAX_VALUE;
        for (var shape : shapes)
            for (int i = 0; i < shape[0].length; i++)
            {
                minX = Math.min(minX, shape[0][i]);
                maxX = Math.max(maxX, shape[0][i]);
                minZ = Math.min(minZ, shape[1][i]);
                maxZ = Math.max(maxZ, shape[1][i]);
            }
        if (reach.length() > 0)
        {
            double tipX = reach.palmX(reachFromX);
            double tipZ = reach.palmZ(reachFromZ);
            double margin = 1 + reach.length() * 0.3;
            minX = Math.min(minX, Math.min(reachFromX, tipX) - margin);
            maxX = Math.max(maxX, Math.max(reachFromX, tipX) + margin);
            minZ = Math.min(minZ, Math.min(reachFromZ, tipZ) - margin);
            maxZ = Math.max(maxZ, Math.max(reachFromZ, tipZ) + margin);
        }
        if (minX > maxX)
            return;

        int fromX = (int) Math.floor(minX * TitheCanvas.PIXELS_PER_BLOCK) - WINDOW_MARGIN;
        int fromZ = (int) Math.floor(minZ * TitheCanvas.PIXELS_PER_BLOCK) - WINDOW_MARGIN;
        int needX = (int) Math.ceil(maxX * TitheCanvas.PIXELS_PER_BLOCK) + WINDOW_MARGIN - fromX;
        int needZ = (int) Math.ceil(maxZ * TitheCanvas.PIXELS_PER_BLOCK) + WINDOW_MARGIN - fromZ;
        int width = Math.min(MAX_SIZE, Mth.roundToward(needX, SIZE_STEP));
        int height = Math.min(MAX_SIZE, Mth.roundToward(needZ, SIZE_STEP));
        canvas.reset(fromX - (width - needX) / 2, fromZ - (height - needZ) / 2, width, height);

        for (var shape : shapes)
            canvas.fillHull(shape[0], shape[1], shape[0].length);
        double feetX = ground.groundX(tickX, tickY);
        double feetZ = ground.groundZ(tickZ, tickY);
        reach.draw(canvas, reachFromX, reachFromZ, reach.sideAwayFrom(reachFromX, reachFromZ, feetX, feetZ), age, seed);

        if (feature.hasHead)
        {
            if (TitheTimeline.eyesOpen(age, seed))
                TitheMarks.eyes(canvas, feature.headX, feature.headZ, feature.upX, feature.upZ, feature.rightX, feature.rightZ);
            TitheMarks.grin(canvas, TitheTimeline.grinPixels(age), TitheTimeline.GRIN_PIXELS, feature.headX, feature.headZ, feature.upX, feature.upZ,
                    feature.rightX, feature.rightZ);
        }
    }

    private double[][] project(Matrix4fc pose, TitheGround ground, float minX, float minY, float minZ, float maxX, float maxY, float maxZ)
    {
        var xs = new double[8];
        var zs = new double[8];
        var corner = new Vector3f();
        for (int i = 0; i < 8; i++)
        {
            pose.transformPosition(
                    ((i & 1) == 0 ? minX : maxX) / 16, ((i & 2) == 0 ? minY : maxY) / 16, ((i & 4) == 0 ? minZ : maxZ) / 16, corner);
            double y = tickY + corner.y;
            xs[i] = ground.groundX(tickX + corner.x, y);
            zs[i] = ground.groundZ(tickZ + corner.z, y);
        }
        return new double[][] {xs, zs};
    }

    /**
     * Gathers the faces the mask falls on as {@link TitheDrape} lays it: each column's open top, and each wall turned to the light from the foot of the
     * ground before it up to its own top.
     */
    private void gatherFaces(Level level, TitheGround ground)
    {
        faces.clear();
        if (canvas.width() == 0)
        {
            drape = null;
            return;
        }

        // The mask's window, and as far back toward the light as a column climbing to the top could take its part of it from
        double fromX = (double) canvas.originX() / TitheCanvas.PIXELS_PER_BLOCK;
        double fromZ = (double) canvas.originZ() / TitheCanvas.PIXELS_PER_BLOCK;
        double toX = (double) (canvas.originX() + canvas.width()) / TitheCanvas.PIXELS_PER_BLOCK;
        double toZ = (double) (canvas.originZ() + canvas.height()) / TitheCanvas.PIXELS_PER_BLOCK;
        double backX = -ground.alongX() * ground.run() * TitheDrape.CLIMB;
        double backZ = -ground.alongZ() * ground.run() * TitheDrape.CLIMB;
        var tops = tops(level);
        var laid = TitheDrape.walk(ground, tickX, tickZ, Mth.floor(Math.min(fromX, fromX + backX)) - 1, Mth.floor(Math.min(fromZ, fromZ + backZ)) - 1,
                Mth.floor(Math.max(toX, toX + backX)) + 1, Mth.floor(Math.max(toZ, toZ + backZ)) + 1, tops);
        drape = laid;

        var pos = new BlockPos.MutableBlockPos();
        for (int z = laid.minZ(); z <= laid.maxZ(); z++)
            for (int x = laid.minX(); x <= laid.maxX(); x++)
            {
                double top = laid.surface(x, z);
                if (Double.isNaN(top))
                    continue;
                if (laid.open(x, z))
                    layTop(level, laid, pos, x, z, top);
                for (var side : Direction.Plane.HORIZONTAL)
                {
                    if (side.getStepX() * ground.alongX() + side.getStepZ() * ground.alongZ() >= 0)
                        continue;
                    int footX = x + side.getStepX();
                    int footZ = z + side.getStepZ();
                    double foot = laid.surface(footX, footZ);
                    if (!Double.isNaN(foot) && top > foot + 1.0E-3)
                        layWall(level, laid, pos, x, z, side, footX, footZ, foot, top);
                }
            }
    }

    private void layTop(Level level, TitheDrape laid, BlockPos.MutableBlockPos pos, int x, int z, double top)
    {
        pos.set(x, Mth.ceil(top - 1.0E-4) - 1, z);
        for (var box : surfaceShape(level, pos, level.getBlockState(pos)).toAabbs())
        {
            var corners = Face.corners(pos, box, Direction.UP);
            var groundXs = new double[4];
            var groundZs = new double[4];
            for (int i = 0; i < 4; i++)
            {
                groundXs[i] = laid.groundX(x, z, corners[i * 3], 0);
                groundZs[i] = laid.groundZ(x, z, corners[i * 3 + 2], 0);
            }
            keep(laid.ground(), corners, groundXs, groundZs, Direction.UP);
        }
    }

    /**
     * A wall's faces from the foot of the ground before it to its top, each corner taking the mask the cloth climbs onto it from that foot.
     */
    private void layWall(Level level, TitheDrape laid, BlockPos.MutableBlockPos pos, int x, int z, Direction side, int footX, int footZ, double foot,
                         double top)
    {
        for (int y = Mth.floor(foot + 1.0E-4); y < Mth.ceil(top - 1.0E-4); y++)
        {
            pos.set(x, y, z);
            for (var box : surfaceShape(level, pos, level.getBlockState(pos)).toAabbs())
            {
                double low = Math.max(box.minY, foot - y);
                double high = Math.min(box.maxY, top - y);
                if (high <= low + 1.0E-4)
                    continue;
                var corners = Face.corners(pos, box.setMinY(low).setMaxY(high), side);
                var groundXs = new double[4];
                var groundZs = new double[4];
                for (int i = 0; i < 4; i++)
                {
                    double above = corners[i * 3 + 1] - foot;
                    groundXs[i] = laid.groundX(footX, footZ, corners[i * 3], above);
                    groundZs[i] = laid.groundZ(footX, footZ, corners[i * 3 + 2], above);
                }
                keep(laid.ground(), corners, groundXs, groundZs, side);
            }
        }
    }

    private void keep(TitheGround ground, double[] corners, double[] groundXs, double[] groundZs, Direction side)
    {
        // Nothing between the light and the bearer takes their shadow, but the floor they stand level with
        double centerX = (corners[0] + corners[3] + corners[6] + corners[9]) / 4;
        double centerY = (corners[1] + corners[4] + corners[7] + corners[10]) / 4;
        double centerZ = (corners[2] + corners[5] + corners[8] + corners[11]) / 4;
        if (ground.past(centerX, centerZ, tickX, tickZ) < -UPSTREAM_LEEWAY && !(side == Direction.UP && centerY <= ground.floorY() + FLOOR_LEEWAY))
            return;

        int minPixelX = Integer.MAX_VALUE;
        int minPixelZ = Integer.MAX_VALUE;
        int maxPixelX = Integer.MIN_VALUE;
        int maxPixelZ = Integer.MIN_VALUE;
        for (int i = 0; i < 4; i++)
        {
            minPixelX = Math.min(minPixelX, (int) Math.floor(groundXs[i] * TitheCanvas.PIXELS_PER_BLOCK));
            maxPixelX = Math.max(maxPixelX, (int) Math.floor(groundXs[i] * TitheCanvas.PIXELS_PER_BLOCK));
            minPixelZ = Math.min(minPixelZ, (int) Math.floor(groundZs[i] * TitheCanvas.PIXELS_PER_BLOCK));
            maxPixelZ = Math.max(maxPixelZ, (int) Math.floor(groundZs[i] * TitheCanvas.PIXELS_PER_BLOCK));
        }
        if (covers(minPixelX, minPixelZ, maxPixelX, maxPixelZ))
            faces.add(new Face(corners, groundXs, groundZs, side));
    }

    /**
     * What the cloth may lie on: the top of each block's collision, leaving out what nobody sees, so it never floats over grass, flowers or a barrier.
     */
    private static TitheDrape.Tops tops(Level level)
    {
        var pos = new BlockPos.MutableBlockPos();
        return (x, y, z) ->
        {
            pos.set(x, y, z);
            var state = level.getBlockState(pos);
            var shape = surfaceShape(level, pos, state);
            if (shape.isEmpty())
                return Double.NaN;
            var collision = state.getCollisionShape(level, pos);
            return y + Math.max(shape.max(Direction.Axis.Y), collision.isEmpty() ? 0 : collision.max(Direction.Axis.Y));
        };
    }

    /**
     * The visible shape of what the cloth may lie on, so it lies on the top one sees: over soul sand, mud and snow, whose collision sits lower. Snow
     * counts even a single layer, which has no collision at all.
     */
    private static VoxelShape surfaceShape(Level level, BlockPos pos, BlockState state)
    {
        if (state.getRenderShape() == RenderShape.INVISIBLE)
            return Shapes.empty();
        if (!(state.getBlock() instanceof SnowLayerBlock) && state.getCollisionShape(level, pos).isEmpty())
            return Shapes.empty();
        return state.getShape(level, pos);
    }

    private boolean covers(int minPixelX, int minPixelZ, int maxPixelX, int maxPixelZ)
    {
        int fromX = Math.max(minPixelX, canvas.originX());
        int toX = Math.min(maxPixelX, canvas.originX() + canvas.width() - 1);
        int fromZ = Math.max(minPixelZ, canvas.originZ());
        int toZ = Math.min(maxPixelZ, canvas.originZ() + canvas.height() - 1);
        for (int pz = fromZ; pz <= toZ; pz++)
            for (int px = fromX; px <= toX; px++)
                if (canvas.filled(px, pz) || canvas.markAt(px, pz) > 0)
                    return true;
        return false;
    }

    private void upload()
    {
        if (canvas.width() == 0)
            return;
        var textures = Minecraft.getInstance().getTextureManager();
        if (shade == null || shade.width != canvas.width() || shade.height != canvas.height())
        {
            shade = new ClampedTexture("Curse tithe " + entityId, canvas.width(), canvas.height());
            glow = new ClampedTexture("Curse tithe glow " + entityId, canvas.width(), canvas.height());
            textures.register(shadeId, shade);
            textures.register(glowId, glow);
        }

        var shadeAlpha = canvas.shadeAlpha(CORE_ALPHA, RIM_ALPHA);
        var marks = canvas.marks();
        var shadePixels = shade.getPixels();
        var glowPixels = glow.getPixels();
        for (int row = 0; row < canvas.height(); row++)
            for (int column = 0; column < canvas.width(); column++)
            {
                int index = row * canvas.width() + column;
                shadePixels.setPixel(column, row, ARGB.color(shadeAlpha[index], 0, 0, 0));
                glowPixels.setPixel(column, row, TitheMarks.color(marks[index]));
            }
        shade.upload();
        glow.upload();
    }

    /**
     * Played at whatever the hand holds, so the one it reaches for hears it at their own feet. Each bite is doubled by a lower voice to sound larger.
     */
    private void eat(Minecraft minecraft, TitheRhythm.Beat beat, Vec3 at)
    {
        var sounds = minecraft.getSoundManager();
        if (beat == TitheRhythm.Beat.CHEW)
        {
            float pitch = BITE_PITCH + random.nextFloat() * BITE_PITCH_SPREAD;
            sounds.play(new SimpleSoundInstance(SoundEvents.GENERIC_EAT.value(), SoundSource.HOSTILE, BITE_VOLUME, pitch, random, at.x, at.y, at.z));
            sounds.play(new SimpleSoundInstance(SoundEvents.GENERIC_EAT.value(), SoundSource.HOSTILE, BITE_DEEP_VOLUME, pitch * BITE_DEEP_PITCH, random,
                    at.x, at.y, at.z));
            bitesHeard++;
        }
        else
            sounds.play(new SimpleSoundInstance(SoundEvents.GENERIC_DRINK.value(), SoundSource.HOSTILE, SWALLOW_VOLUME, SWALLOW_PITCH, random, at.x, at.y, at.z));
    }

    void submit(PoseStack poseStack, SubmitNodeCollector collector, Vec3 camera, float partialTicks)
    {
        if (faces.isEmpty() || shade == null || ground == null)
            return;
        float presence = TitheTimeline.presence(age);
        if (presence <= 0)
            return;

        double slideX = (Mth.lerp(partialTicks, lastTickX, tickX) - tickX) + ground.alongX() * ground.run() * (Mth.lerp(partialTicks, lastTickY, tickY) - tickY);
        double slideZ = (Mth.lerp(partialTicks, lastTickZ, tickZ) - tickZ) + ground.alongZ() * ground.run() * (Mth.lerp(partialTicks, lastTickY, tickY) - tickY);
        int shadeColor = ARGB.white(presence);

        poseStack.pushPose();
        collector.submitCustomGeometry(poseStack, shadeType, (entry, buffer) ->
        {
            for (var face : faces)
                face.emit(entry, buffer, camera, canvas, slideX, slideZ, SHADE_LIFT, shadeColor);
        });
        collector.order(1).submitCustomGeometry(poseStack, glowType, (entry, buffer) ->
        {
            for (var face : faces)
                face.emit(entry, buffer, camera, canvas, slideX, slideZ, GLOW_LIFT, shadeColor);
        });
        poseStack.popPose();
    }

    void close()
    {
        // A disconnect ends the curse off the render thread, where textures can't be released
        var minecraft = Minecraft.getInstance();
        if (!minecraft.isSameThread())
        {
            minecraft.execute(this::close);
            return;
        }
        var textures = minecraft.getTextureManager();
        if (shade != null)
            textures.release(shadeId);
        if (glow != null)
            textures.release(glowId);
        shade = null;
        glow = null;
    }

    /**
     * Ground points the face and grin are placed by, gathered while the model is walked.
     */
    private static final class Features
    {
        boolean hasHead;
        double headX;
        double headZ;
        double upX;
        double upZ;
        double rightX;
        double rightZ;
        double rightShoulderX;
        double rightShoulderZ;
        double leftShoulderX;
        double leftShoulderZ;

        void head(Matrix4fc pose, TitheGround ground, double x, double y, double z)
        {
            var center = pose.transformPosition(0, -4 / 16F, 0, new Vector3f());
            var up = pose.transformPosition(0, -5 / 16F, 0, new Vector3f());
            var right = pose.transformPosition(-1 / 16F, -4 / 16F, 0, new Vector3f());
            headX = ground.groundX(x + center.x, y + center.y);
            headZ = ground.groundZ(z + center.z, y + center.y);
            upX = ground.groundX(x + up.x, y + up.y) - headX;
            upZ = ground.groundZ(z + up.z, y + up.y) - headZ;
            rightX = ground.groundX(x + right.x, y + right.y) - headX;
            rightZ = ground.groundZ(z + right.z, y + right.y) - headZ;
            hasHead = true;
        }

        void shoulder(boolean right, TitheGround ground, double x, double y, double z)
        {
            if (right)
            {
                rightShoulderX = ground.groundX(x, y);
                rightShoulderZ = ground.groundZ(z, y);
            }
            else
            {
                leftShoulderX = ground.groundX(x, y);
                leftShoulderZ = ground.groundZ(z, y);
            }
        }
    }

    /**
     * One block face the mask lands on, with where each corner falls on the ground. Corners run counter-clockwise seen from outside.
     */
    private record Face(double[] corners, double[] groundXs, double[] groundZs, Direction side)
    {
        static double[] corners(BlockPos pos, AABB box, Direction side)
        {
            double x0 = pos.getX() + box.minX;
            double y0 = pos.getY() + box.minY;
            double z0 = pos.getZ() + box.minZ;
            double x1 = pos.getX() + box.maxX;
            double y1 = pos.getY() + box.maxY;
            double z1 = pos.getZ() + box.maxZ;
            return switch (side)
            {
                case UP -> new double[] {x0, y1, z0, x0, y1, z1, x1, y1, z1, x1, y1, z0};
                case DOWN -> new double[] {x0, y0, z0, x1, y0, z0, x1, y0, z1, x0, y0, z1};
                case NORTH -> new double[] {x1, y0, z0, x0, y0, z0, x0, y1, z0, x1, y1, z0};
                case SOUTH -> new double[] {x0, y0, z1, x1, y0, z1, x1, y1, z1, x0, y1, z1};
                case WEST -> new double[] {x0, y0, z0, x0, y0, z1, x0, y1, z1, x0, y1, z0};
                case EAST -> new double[] {x1, y0, z1, x1, y0, z0, x1, y1, z0, x1, y1, z1};
            };
        }

        void emit(PoseStack.Pose entry, VertexConsumer buffer, Vec3 camera, TitheCanvas canvas, double slideX, double slideZ, float lift, int color)
        {
            float liftX = side.getStepX() * lift;
            float liftY = side.getStepY() * lift;
            float liftZ = side.getStepZ() * lift;
            for (int i = 0; i < 4; i++)
            {
                float u = (float) (((groundXs[i] - slideX) * TitheCanvas.PIXELS_PER_BLOCK - canvas.originX()) / canvas.width());
                float v = (float) (((groundZs[i] - slideZ) * TitheCanvas.PIXELS_PER_BLOCK - canvas.originZ()) / canvas.height());
                buffer.addVertex(entry, (float) (corners[i * 3] - camera.x) + liftX, (float) (corners[i * 3 + 1] - camera.y) + liftY,
                                (float) (corners[i * 3 + 2] - camera.z) + liftZ)
                        .setColor(color)
                        .setUv(u, v)
                        .setOverlay(OverlayTexture.NO_OVERLAY)
                        .setLight(LightCoordsUtil.FULL_BRIGHT)
                        .setNormal(entry, side.getStepX(), side.getStepY(), side.getStepZ());
            }
        }
    }

    /**
     * Sampled without repeating, so a face reaching past the mask's window finds the clear border rather than the far side of the mask.
     */
    private static final class ClampedTexture extends DynamicTexture
    {
        private final int width;
        private final int height;

        ClampedTexture(String label, int width, int height)
        {
            super(() -> label, width, height, true);
            this.width = width;
            this.height = height;
            sampler = RenderSystem.getSamplerCache().getClampToEdge(FilterMode.NEAREST);
        }
    }
}
