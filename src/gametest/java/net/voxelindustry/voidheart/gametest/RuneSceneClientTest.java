package net.voxelindustry.voidheart.gametest;

import net.fabricmc.fabric.api.client.gametest.v1.FabricClientGameTest;
import net.fabricmc.fabric.api.client.gametest.v1.context.ClientGameTestContext;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import net.minecraft.world.entity.EntityTypes;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.Vec3;
import net.voxelindustry.voidheart.client.render.ScenePictureRender;
import net.voxelindustry.voidheart.client.scene.Scene;
import net.voxelindustry.voidheart.client.scene.Scene.Bout;
import net.voxelindustry.voidheart.client.scene.Scene.Look;
import net.voxelindustry.voidheart.client.scene.Scene.Moment;
import net.voxelindustry.voidheart.client.scene.Scene.Shape;
import net.voxelindustry.voidheart.client.scene.SceneFrame;
import net.voxelindustry.voidheart.client.scene.SceneTimeline;
import net.voxelindustry.voidheart.client.scene.SceneView;
import net.voxelindustry.voidheart.common.content.rune.Glyph;
import net.voxelindustry.voidheart.common.content.rune.RuneCasting;
import net.voxelindustry.voidheart.common.content.rune.RuneContent;

import java.util.List;
import java.util.Map;

import static net.voxelindustry.voidheart.VoidHeart.MODID;
import static net.voxelindustry.voidheart.gametest.GameTestKit.*;

/**
 * Draws every rune cue a scene has on one stage, held still at a few moments, so their looks can be checked: a bolt in flight, a line, a burst, a ward, a
 * hole, marks and seals, and each look a rune leaves on a creature, with a player stand-in holding a staff.
 */
public class RuneSceneClientTest implements FabricClientGameTest
{
    private static final SceneTimeline TIMELINE = new SceneTimeline(new int[] { 200 });
    private static final SceneView     VIEW     = new SceneView(-30, 32, 8, 4.5F, 1, 2.5F);

    @Override
    public void runTest(ClientGameTestContext context)
    {
        try (var world = context.worldBuilder().create())
        {
            var server = world.getServer();
            world.getConnection().waitForChunksRender();
            freezeTime(server, "noon");
            context.waitTicks(5);
            // Every test shares one client: its window and GUI scale are handed back, passed or not
            int width = context.computeOnClient(minecraft -> minecraft.getWindow().getWidth());
            int height = context.computeOnClient(minecraft -> minecraft.getWindow().getHeight());
            int scale = context.computeOnClient(minecraft -> minecraft.options.guiScale().get());
            try
            {
                resize(context, 854, 480, 2);
                shoot(context);
            }
            finally
            {
                context.setScreen(() -> null);
                resize(context, width, height, scale);
            }
        }
    }

    /** The yaw a sweep turns by each shot, small enough that a flicker between two shots shows. */
    private static final float SWEEP_YAW  = 3;
    private static final int   SWEEP_SHOTS = 5;

    private static void shoot(ClientGameTestContext context)
    {
        var scene = scene();
        var stage = context.computeOnClient(client -> new Stage(scene));
        context.setScreen(() -> stage);
        context.waitTicks(3);

        for (int tick : new int[] { 14, 22, 80 })
        {
            stage.ticks = tick;
            context.waitTicks(3);
            context.takeScreenshot("rune-scene-" + tick);
        }

        // Held at one moment with the line, burst, mark, ward, hole and seal all up, the camera turned in small steps, for flicker in the layered cues
        stage.ticks = 24;
        for (int step = 0; step < SWEEP_SHOTS; step++)
        {
            stage.view = new SceneView(VIEW.yaw() + step * SWEEP_YAW, VIEW.pitch() + step * 0.5F, VIEW.span(), VIEW.x(), VIEW.y(), VIEW.z());
            context.waitTicks(2);
            context.takeScreenshot("rune-scene-sweep-" + step);
        }
        // The camera-facing glyphs and bolt from the far side
        stage.view = new SceneView(VIEW.yaw() + 180, VIEW.pitch(), VIEW.span(), VIEW.x(), VIEW.y(), VIEW.z());
        stage.ticks = 14;
        context.waitTicks(2);
        context.takeScreenshot("rune-scene-opposite-14");
        stage.ticks = 24;
        context.waitTicks(2);
        context.takeScreenshot("rune-scene-opposite-24");
        stage.view = VIEW;

        int shownLooks = context.computeOnClient(client -> SceneFrame.of(scene, TIMELINE, 80).creatures().stream().mapToInt(c -> c.looks().size()).sum());
        if (shownLooks < 6)
            throw new AssertionError("Each creature should wear its look mid-scene, saw " + shownLooks);
    }

    private static Scene scene()
    {
        int fiery = RuneCasting.rgb(Glyph.FIERY);
        int stillness = RuneCasting.rgb(Glyph.STILLNESS);
        int voidRgb = RuneCasting.rgb(Glyph.VOID);
        int offering = RuneCasting.rgb(Glyph.OFFERING);
        var builder = Scene.builder(Identifier.fromNamespaceAndPath(MODID, "rune_cues_test"))
                .floor(0, 0, 9, 5, -1, Blocks.POLISHED_DEEPSLATE.defaultBlockState())
                .step("cast", 200, VIEW, new Vec3(4.5, 1, 2.5));

        var caster = new Vec3(0.5, 0, 2.5);
        builder.creature(builder.at(0), EntityTypes.PLAYER, caster, List.of(), new Vec3(6.5, 0, 2.5), List.of(builder.at(10)), Moment.NEVER,
                Map.of(EquipmentSlot.MAINHAND, new ItemStack(RuneContent.RUNE_STAFF), EquipmentSlot.CHEST, new ItemStack(Items.IRON_CHESTPLATE)),
                List.of(new Bout(builder.at(40), builder.at(200), Look.MENDED)));

        creature(builder, new Vec3(6.5, 0, 0.8), caster, List.of(new Bout(builder.at(20), builder.at(200), Look.BURNING), Bout.hurt(builder.at(20))));
        creature(builder, new Vec3(6.5, 0, 2.5), caster, List.of(new Bout(builder.at(20), builder.at(200), Look.PINNED)));
        creature(builder, new Vec3(6.5, 0, 4.2), caster, List.of(new Bout(builder.at(20), builder.at(200), Look.FOLDED)));
        creature(builder, new Vec3(8.5, 0, 1.6), caster, List.of(new Bout(builder.at(20), builder.at(200), Look.STILLED)));
        creature(builder, new Vec3(8.5, 0, 3.4), caster, List.of(new Bout(builder.at(20), builder.at(200), Look.BLEEDING)));
        creature(builder, new Vec3(3, 0, 4.5), caster, List.of(new Bout(builder.at(20), builder.at(200), Look.RADIANT)));

        return builder
                .bolt(10, 10, new Vec3(1, 1.5, 2.5), new Vec3(6.5, 1.2, 0.8), fiery, RuneCasting.character(Glyph.FIERY))
                .spell(20, builder.at(36), Shape.LINE, new Vec3(1, 1.4, 2.5), new Vec3(6.5, 1, 2.5), 0, stillness, RuneCasting.character(Glyph.STILLNESS))
                .spell(20, builder.at(36), Shape.BURST, new Vec3(6.5, 0, 0.8), Vec3.ZERO, 1.5F, fiery, RuneCasting.character(Glyph.FIERY))
                .spell(20, builder.at(30), Shape.MARK, new Vec3(6.5, 1.2, 0.8), Vec3.ZERO, 0, fiery, RuneCasting.character(Glyph.FIERY))
                .spell(0, builder.at(200), Shape.WARD, new Vec3(3, 0, 1), Vec3.ZERO, 1.5F, offering, RuneCasting.character(Glyph.OFFERING))
                .spell(0, builder.at(200), Shape.HOLE, new Vec3(9, 0, 0.5), Vec3.ZERO, 1.2F, voidRgb, RuneCasting.character(Glyph.VOID))
                .spell(0, builder.at(200), Shape.SEAL, new Vec3(0, 0, 0.5), new Vec3(0, 1, 0), 0, stillness, RuneCasting.character(Glyph.STILLNESS))
                .build();
    }

    private static void creature(Scene.Builder builder, Vec3 at, Vec3 faces, List<Bout> bouts)
    {
        builder.creature(builder.at(0), EntityTypes.ZOMBIE, at, List.of(), faces, List.of(), Moment.NEVER, Map.of(), bouts);
    }

    /**
     * A bare stage over the whole screen, held at the tick the test sets.
     */
    private static final class Stage extends Screen
    {
        private final Scene    scene;
        volatile float         ticks;
        volatile SceneView     view = VIEW;

        Stage(Scene scene)
        {
            super(Component.literal("Rune cues"));
            this.scene = scene;
        }

        @Override
        public void extractBackground(GuiGraphicsExtractor graphics, int mouseX, int mouseY, float a)
        {
            graphics.fill(0, 0, width, height, 0xFF3F3A4A);
            var frame = SceneFrame.of(scene, TIMELINE, ticks);
            var view = this.view;
            graphics.guiRenderState.addPicturesInPictureState(new ScenePictureRender.State(scene, frame, view, view.blockSize(width, height), ticks, 0xB9A6D9,
                    0, 0, width, height, null));
        }

        @Override
        public boolean isPauseScreen()
        {
            return false;
        }
    }
}
