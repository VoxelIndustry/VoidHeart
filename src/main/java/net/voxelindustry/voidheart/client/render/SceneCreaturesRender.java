package net.voxelindustry.voidheart.client.render;

import com.mojang.blaze3d.vertex.PoseStack;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.client.renderer.entity.state.LivingEntityRenderState;
import net.minecraft.client.renderer.state.level.CameraRenderState;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntitySpawnReason;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.item.ItemDisplayContext;
import net.minecraft.world.item.ItemStack;
import net.voxelindustry.voidheart.client.render.state.CenturionRenderState;
import net.voxelindustry.voidheart.client.render.state.LegionaryRenderState;
import net.voxelindustry.voidheart.client.render.state.UnderwayKeyRenderState;
import net.voxelindustry.voidheart.client.scene.SceneFrame;
import net.voxelindustry.voidheart.common.content.mob.Centurion;
import net.voxelindustry.voidheart.common.content.underway.KeyDefence;
import net.voxelindustry.voidheart.common.setup.VoidHeartItems;
import org.jspecify.annotations.Nullable;

import java.util.HashMap;
import java.util.List;
import java.util.Map;

/**
 * A scene's creatures and Underway keys, drawn by the game's own renderers. Each creature is a stand-in made once per kind in the client's level, never added
 * to it, whose render state the scene's time overwrites. Shadows are left out, since a stand-in's would fall on the real world around it.
 */
final class SceneCreaturesRender
{
    private static final int FULL_BRIGHT = 15728880;
    private static final float LEGIONARY_SWING_TICKS = 6;
    private static final int   STAND_IN_IDS = -4000;
    // The panes are made faint for the dark Daedalus, and nearly vanish over a stage lit all round, so a scene shows them stronger
    private static final float PANE_GAIN = 2.5F;

    private final Map<EntityType<?>, Entity> standIns = new HashMap<>();
    private final CameraRenderState          camera   = new CameraRenderState();
    private @Nullable ClientLevel            level;
    private ItemStack                        key      = ItemStack.EMPTY;

    void submit(PoseStack poseStack, SubmitNodeCollector collector, List<SceneFrame.ShownCreature> creatures, List<SceneFrame.ShownKey> keys)
    {
        var minecraft = Minecraft.getInstance();
        if (minecraft.level == null)
            return;
        if (level != minecraft.level)
        {
            standIns.clear();
            level = minecraft.level;
        }

        for (var shown : keys)
            submitKey(poseStack, collector, shown);

        var dispatcher = minecraft.getEntityRenderDispatcher();
        for (var shown : creatures)
        {
            var standIn = standIns.computeIfAbsent(shown.type(), this::standIn);
            if (standIn == null)
                continue;
            var state = dispatcher.extractEntity(standIn, 1);
            if (!(state instanceof LivingEntityRenderState living))
                continue;
            pose(living, shown);
            dispatcher.submit(living, camera, shown.pos().x, shown.pos().y, shown.pos().z, poseStack, collector);
        }
    }

    /**
     * Renderers read an entity's id, which one never added to a level only has once given. These are negative so they never meet a real one.
     */
    private @Nullable Entity standIn(EntityType<?> type)
    {
        var standIn = type.create(level, EntitySpawnReason.LOAD);
        if (standIn != null)
            standIn.setId(STAND_IN_IDS - standIns.size());
        return standIn;
    }

    private void submitKey(PoseStack poseStack, SubmitNodeCollector collector, SceneFrame.ShownKey shown)
    {
        var state = new UnderwayKeyRenderState();
        state.lightCoords = FULL_BRIGHT;
        state.ageInTicks = shown.age();
        state.turn = shown.turn();
        state.rise = shown.rise();
        for (int pane = 0; pane < KeyDefence.PANES; pane++)
        {
            UnderwayKeyRender.showPane(state, pane, shown.light()[pane], shown.flare()[pane]);
            state.paneAlpha[pane] = Math.min(255, state.paneAlpha[pane] * PANE_GAIN);
        }
        if (key.isEmpty())
            key = new ItemStack(VoidHeartItems.UNDERWAY_KEY);
        Minecraft.getInstance().getItemModelResolver().updateForTopItem(state.key, key, ItemDisplayContext.FIXED, level, null, 0);

        poseStack.pushPose();
        poseStack.translate(shown.pos().getX(), shown.pos().getY(), shown.pos().getZ());
        UnderwayKeyRender.submitKey(state, poseStack, collector);
        poseStack.popPose();
    }

    private static void pose(LivingEntityRenderState state, SceneFrame.ShownCreature shown)
    {
        state.x = shown.pos().x;
        state.y = shown.pos().y;
        state.z = shown.pos().z;
        state.ageInTicks = shown.age();
        state.bodyRot = shown.yaw();
        state.yRot = 0;
        state.xRot = 0;
        state.walkAnimationPos = shown.walked();
        state.walkAnimationSpeed = shown.walkSpeed();
        state.deathTime = Math.max(0, shown.dying());
        state.hasRedOverlay = shown.dying() >= 0;
        state.lightCoords = FULL_BRIGHT;
        state.outlineColor = 0;
        state.nameTag = null;
        state.shadowRadius = 0;
        state.shadowPieces.clear();
        state.displayFireAnimation = false;
        strike(state, shown.strike());
    }

    /**
     * Each kind strikes in its own way, so each takes the moment of its blow in its own field. A kind with no strike written here only walks.
     *
     * @param ticks since the blow landed, negative while winding up, NaN with no blow near
     */
    private static void strike(LivingEntityRenderState state, float ticks)
    {
        boolean striking = !Float.isNaN(ticks);
        switch (state)
        {
            case CenturionRenderState centurion ->
            {
                centurion.aggressive = true;
                float sweep = ticks + Centurion.SWEEP_WINDUP_TICKS;
                centurion.sweep = striking && sweep > 0 ? sweep : 0;
                centurion.bash = 0;
            }
            case LegionaryRenderState legionary ->
            {
                legionary.aggressive = true;
                float swing = (ticks + LEGIONARY_SWING_TICKS / 2) / LEGIONARY_SWING_TICKS;
                legionary.attack = striking && swing >= 0 && swing < 1 ? swing : 0;
            }
            default ->
            {
            }
        }
    }
}
