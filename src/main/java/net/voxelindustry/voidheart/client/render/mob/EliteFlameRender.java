package net.voxelindustry.voidheart.client.render.mob;

import com.mojang.blaze3d.vertex.PoseStack;
import net.fabricmc.fabric.api.client.rendering.v1.RenderStateDataKey;
import net.minecraft.client.Minecraft;
import net.minecraft.client.model.EntityModel;
import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.client.renderer.entity.RenderLayerParent;
import net.minecraft.client.renderer.entity.layers.RenderLayer;
import net.minecraft.client.renderer.entity.state.LivingEntityRenderState;
import net.minecraft.resources.Identifier;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.voxelindustry.voidheart.client.render.mausoleum.FuneraryFlames;
import net.voxelindustry.voidheart.common.content.mob.EliteMobs;
import net.voxelindustry.voidheart.common.world.dungeon.DungeonMob;
import net.voxelindustry.voidheart.common.world.dungeon.DungeonMobSpawner;
import org.joml.Matrix4f;
import org.joml.Vector3f;
import org.jspecify.annotations.Nullable;

import java.util.EnumMap;
import java.util.HashMap;
import java.util.Locale;
import java.util.Map;

import static net.voxelindustry.voidheart.VoidHeart.MODID;

/**
 * An elite's mark: a single flame eye, the Dullahan's fireball in the colour of its family, floating over its brow like a halo. It is placed from
 * the model's head as posed this frame, so it turns and tilts with the head; a model with no head carries it over its top. Drawn facing the viewer.
 */
public final class EliteFlameRender<S extends LivingEntityRenderState, M extends EntityModel<S>> extends RenderLayer<S, M>
{
    public static final RenderStateDataKey<Identifier> FLAME = RenderStateDataKey.create(() -> "voidheart:elite_flame");

    private static final float PX = 1 / 16F;
    /** How far over the top of the head the flame floats, in model pixels, and how far toward the brow from the head's middle, as a share of its half depth. */
    private static final float RAISE_PX = 5;
    private static final float TOWARD_BROW = 0.4F;
    /** Over a model with no head, how far over its top, in blocks. */
    private static final float RAISE_HEADLESS = 0.3F;
    private static final float HALF_SIZE = 0.2F;
    private static final float BOB = 0.025F;
    private static final float BOB_RATE = 0.17F;
    private static final String HEAD = "/head";

    private static final Map<DungeonMob.Family, Identifier> SPRITES = new EnumMap<>(DungeonMob.Family.class);
    private static final Map<EntityType<?>, DungeonMob.Family> FAMILIES = new HashMap<>();

    static
    {
        for (var family : DungeonMob.Family.values())
            SPRITES.put(family, Identifier.fromNamespaceAndPath(MODID, "block/elite_flame_" + family.name().toLowerCase(Locale.ROOT)));
    }

    public EliteFlameRender(RenderLayerParent<S, M> parent)
    {
        super(parent);
    }

    /**
     * @return the flame's sprite, or null for a mob that is no elite
     */
    public static @Nullable Identifier extract(LivingEntity entity)
    {
        // A refitted machine wears its band instead
        var affix = EliteMobs.affix(entity);
        return affix != null && !affix.isRefit() ? SPRITES.get(family(entity.getType())) : null;
    }

    @Override
    public void submit(PoseStack poseStack, SubmitNodeCollector collector, int lightCoords, S state, float yRot, float xRot)
    {
        var spriteId = state.getData(FLAME);
        if (spriteId == null || state.deathTime > 0 || state.isInvisible)
            return;

        var center = headCenter(poseStack, getParentModel().root());
        if (center == null)
            center = topCenter(poseStack, getParentModel().root());
        if (center == null)
            return;

        var camera = Minecraft.getInstance().gameRenderer.mainCamera().rotation();
        var right = camera.transform(new Vector3f(1, 0, 0));
        var up = camera.transform(new Vector3f(0, 1, 0));
        var sprite = FuneraryFlames.sprite(spriteId);
        float bob = Mth.sin(state.ageInTicks * BOB_RATE) * BOB;
        var at = center;
        poseStack.pushPose();
        // Back to the world's axes about the camera, where the viewer's right and up are known
        poseStack.setIdentity();
        collector.submitCustomGeometry(poseStack, FuneraryFlames.TYPE,
                (pose, buffer) -> FuneraryFlames.billboard(pose, buffer, sprite, at.x(), at.y() + bob, at.z(), right, up, HALF_SIZE, HALF_SIZE));
        poseStack.popPose();
    }

    /**
     * Over the brow of the largest box of the model's head: the top of the box, a little toward its front, then raised along the head's own up.
     */
    private static @Nullable Vector3f headCenter(PoseStack poseStack, ModelPart root)
    {
        var found = new Object()
        {
            Matrix4f pose;
            ModelPart.Cube cube;
            float volume;
        };
        root.visit(poseStack, (pose, path, index, cube) ->
        {
            if (!path.endsWith(HEAD))
                return;
            float volume = (cube.maxX - cube.minX) * (cube.maxY - cube.minY) * (cube.maxZ - cube.minZ);
            if (volume > found.volume)
            {
                found.volume = volume;
                found.cube = cube;
                found.pose = new Matrix4f(pose.pose());
            }
        });
        if (found.cube == null)
            return null;

        var cube = found.cube;
        float middleZ = (cube.minZ + cube.maxZ) / 2;
        // A model's space hangs upside down: up is toward negative y, and the front toward negative z
        return found.pose.transformPosition((cube.minX + cube.maxX) / 2 * PX, (cube.minY - RAISE_PX) * PX, (middleZ + (cube.minZ - middleZ) * TOWARD_BROW) * PX,
                new Vector3f());
    }

    /**
     * Over the middle of the whole model, above its highest point.
     */
    private static @Nullable Vector3f topCenter(PoseStack poseStack, ModelPart root)
    {
        var min = new Vector3f(Float.MAX_VALUE);
        var max = new Vector3f(-Float.MAX_VALUE);
        var corner = new Vector3f();
        root.visit(poseStack, (pose, path, index, cube) ->
        {
            for (int i = 0; i < 8; i++)
            {
                pose.pose().transformPosition(((i & 1) == 0 ? cube.minX : cube.maxX) * PX, ((i & 2) == 0 ? cube.minY : cube.maxY) * PX,
                        ((i & 4) == 0 ? cube.minZ : cube.maxZ) * PX, corner);
                min.min(corner);
                max.max(corner);
            }
        });
        if (min.x > max.x)
            return null;
        return new Vector3f((min.x + max.x) / 2, max.y + RAISE_HEADLESS, (min.z + max.z) / 2);
    }

    /**
     * Mobs from outside the dungeons, made elite for review, burn as the generic family does.
     */
    static DungeonMob.Family family(EntityType<?> type)
    {
        if (FAMILIES.isEmpty())
        {
            for (var mob : DungeonMob.values())
                FAMILIES.put(DungeonMobSpawner.type(mob), mob.family);
        }
        return FAMILIES.getOrDefault(type, DungeonMob.Family.GENERIC);
    }
}
