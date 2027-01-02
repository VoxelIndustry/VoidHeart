package net.voxelindustry.voidheart.client.render.conquest.factory;

import com.mojang.blaze3d.vertex.PoseStack;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.client.renderer.blockentity.BlockEntityRenderer;
import net.minecraft.client.renderer.blockentity.BlockEntityRendererProvider;
import net.minecraft.client.renderer.blockentity.state.BlockEntityRenderState;
import net.minecraft.client.renderer.feature.ModelFeatureRenderer;
import net.minecraft.client.renderer.item.ItemModelResolver;
import net.minecraft.client.renderer.item.ItemStackRenderState;
import net.minecraft.client.renderer.state.level.CameraRenderState;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.core.Direction;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.HumanoidArm;
import net.minecraft.world.item.ItemDisplayContext;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.Vec3;
import net.voxelindustry.voidheart.client.model.abomination.AbominationModel;
import net.voxelindustry.voidheart.client.render.conquest.daylight.Seam;
import net.voxelindustry.voidheart.client.render.conquest.daylight.SeamLight;
import net.voxelindustry.voidheart.client.render.conquest.factory.LineBoxes.Metal;
import net.voxelindustry.voidheart.client.render.mob.AbominationRender;
import net.voxelindustry.voidheart.client.render.state.AbominationRenderState;
import net.voxelindustry.voidheart.client.util.GameClock;
import net.voxelindustry.voidheart.common.content.abomination.AbominationDesign;
import net.voxelindustry.voidheart.common.content.conquest.daylight.Betterment;
import net.voxelindustry.voidheart.common.content.conquest.factory.HeldArms;
import net.voxelindustry.voidheart.common.content.conquest.factory.HungBody;
import net.voxelindustry.voidheart.common.content.conquest.factory.ScoreDrumTile;
import net.voxelindustry.voidheart.common.content.conquest.factory.Station;
import net.voxelindustry.voidheart.common.content.conquest.factory.StationBlock;
import net.voxelindustry.voidheart.common.content.conquest.factory.StationGeometry;
import org.joml.Matrix4f;
import org.joml.Vector3f;
import org.jspecify.annotations.Nullable;

import java.util.ArrayList;
import java.util.List;

/**
 * Draws all of a line that moves but its stations' arms: the drum's barrel turning a step a beat, the chain it pulls under the rail and whatever hangs from it.
 * Everything is solid or cut out and writes depth. A body is one model of some thirty boxes, a full line ten of them and a few hundred faces of chain and hooks.
 */
public class ScoreDrumRender implements BlockEntityRenderer<ScoreDrumTile, ScoreDrumRender.State>
{
    private static final int   SEEN_FROM = 96;
    /** Quarter-turned staves of the barrel, how far one beat turns it and how many places for pins each stave has. */
    private static final int   STAVES = 8, STEPS = 16, PIN_ROWS = 3, PIN_COLUMNS = 11;
    private static final float PINNED = 0.26F, PIN = 0.075F, PIN_PROUD = 0.05F;
    private static final float BARREL_HALF = 17 / 16F, BARREL = StationGeometry.BARREL_RADIUS / 16F, HIDE_THICK = 0.1F;
    /** Where the chain climbs from the barrel to the rail, east of the drum's middle. */
    private static final float CLIMB = 15.2F / 16;

    private static final float CARRIAGE_TOP = -0.1F, CARRIAGE_LOW = -0.22F, CARRIAGE_HALF = 0.44F, CARRIAGE_WIDE = 0.14F;
    private static final float ROD = 0.065F, TIP = 0.11F;
    private static final float EMPTY_APART = 0.34F, EMPTY_DROP = 0.68F, EMPTY_BEND = 0.15F;

    /** How long a body drips after the last beat, how often, how fast a drop falls and how long it lies. */
    private static final float DRIPS_FOR = 60, DRIP_EVERY = 17, DRIP_FALL = 0.022F, DRIP_LIES = 9, DRIP = 0.05F;
    private static final int   DRIPS = 3;

    public static class State extends BlockEntityRenderState
    {
        final List<Hung>  bodies = new ArrayList<>();
        final List<Vector3f> chain = new ArrayList<>();
        final List<Integer>  lights = new ArrayList<>();
        final List<Drop>     drops = new ArrayList<>();
        final Matrix4f       barrel = new Matrix4f();
        final Matrix4f       drum   = new Matrix4f();
        float slid, daylight, age;
        int   score;
        double away;
    }

    /**
     * One body as a frame draws it, with a state of its own since models are only posed as the frame is drawn. It is raw under a height over the drum's floor
     * and blank over it.
     */
    record Hung(Hanging hanging, HungShape shape, AbominationDesign design, @Nullable AbominationModel model, AbominationRenderState pose, float raw, int light, List<Held> held)
    {
    }

    /** Something in a body's hand, and where it lies from the drum. */
    record Held(ItemStackRenderState item, Matrix4f place)
    {
    }

    /** A drop of blood falling, or lying where it fell once it is flat. */
    record Drop(Vector3f at, boolean lies, int light)
    {
    }

    private final ItemModelResolver items;

    public ScoreDrumRender(BlockEntityRendererProvider.Context context)
    {
        items = context.itemModelResolver();
    }

    @Override
    public State createRenderState()
    {
        return new State();
    }

    @Override
    public boolean shouldRenderOffScreen()
    {
        return true;
    }

    @Override
    public int getViewDistance()
    {
        return SEEN_FROM;
    }

    @Override
    public void extractRenderState(ScoreDrumTile drum, State state, float partialTicks, Vec3 cameraPosition,
                                   ModelFeatureRenderer.@Nullable CrumblingOverlay breakProgress)
    {
        BlockEntityRenderer.super.extractRenderState(drum, state, partialTicks, cameraPosition, breakProgress);
        state.bodies.clear();
        state.drops.clear();
        var level = drum.getLevel();
        if (level == null)
            return;
        state.daylight = SeamLight.shown(drum, drum.daylight(), GameClock.exact(level.getGameTime(), partialTicks));
        state.away = Vec3.atCenterOf(drum.getBlockPos()).distanceTo(cameraPosition);
        lay(state, LineLook.of(drum, level, partialTicks), drum.getBlockState().getValue(StationBlock.FRONT), items, level);
    }

    static void lay(State state, LineLook line, Direction front, ItemModelResolver items, Level level)
    {
        float since = line.since();
        state.lightCoords = line.light().applyAsInt(line.drum().above(2));
        state.age = line.age();
        state.score = line.next() == null ? 0 : line.next().hashCode();
        state.drum.translation(0.5F, 0, 0.5F).rotateY(-Mth.HALF_PI * StationGeometry.turns(front));
        long struck = line.beats(), before = Math.max(struck - 1, line.beatsBefore());
        float turn = Math.floorMod(before, STEPS) + (struck - before) * Beat.struck(since);
        state.barrel.set(state.drum).translate(0, StationGeometry.BARREL_HEIGHT / 16F, 0).rotateZ(turn * Mth.TWO_PI / STEPS);
        state.slid = (struck - before) * Beat.pulled(since);

        layChain(state, line);
        for (var body : line.bodies())
            if (line.path().place(body.at()) >= 0)
                hang(state, line, body, items, level);
    }

    private static void layChain(State state, LineLook line)
    {
        var path = line.path();
        state.chain.clear();
        state.lights.clear();
        state.chain.add(state.drum.transformPosition(new Vector3f(CLIMB, StationGeometry.BARREL_HEIGHT / 16F, 0)));
        state.chain.add(state.drum.transformPosition(new Vector3f(CLIMB, StationGeometry.CHAIN, 0)));
        state.lights.add(state.lightCoords);
        for (int cell = 0; cell < path.cells().size(); cell++)
        {
            state.chain.add(Hanging.on(path, line.drum(), cell));
            state.lights.add(line.light().applyAsInt(path.cells().get(cell)));
        }
    }

    private static void hang(State state, LineLook line, HungBody body, ItemModelResolver items, Level level)
    {
        var path = line.path();
        float since = line.since(), age = line.age();
        var shape = LineBodies.shape(body.design());
        boolean went = !line.before().apply(body).equals(body);
        // Whatever this beat left as it was has long settled
        float passed = went ? since : 1000;
        float stirring = Math.clamp((DRIPS_FOR - since) / DRIPS_FOR, 0, 1);
        int place = path.place(body.at()), beat = body.worked();
        var stop = path.stopAt(place);
        boolean bleeding = stop != null && stop.station() == Station.VAT && body.stage() == HungBody.Stage.PRESSED;
        float sinks = Math.max(0, shape.feet() - VatWork.FEET), lowered = bleeding ? sinks * VatWork.down(beat, passed) : 0;
        var hanging = Hanging.of(path, line.drum(), body, shape, lowered, passed, age, stirring);
        var cell = path.cells().get(place);
        int light = line.light().applyAsInt(cell.below());
        AbominationModel model = null;
        var pose = new AbominationRenderState();
        if (body.stage() != HungBody.Stage.HOOKS || PressWork.pressed(beat))
        {
            int parts = body.parts() + (ArmWork.set(body.worked(), passed) && body.parts() < body.design().parts().size() ? 1 : 0);
            model = LineBodies.model(body.design(), parts);
            pose.design = body.design();
            pose.ageInTicks = 0;
            pose.presence = 1;
            pose.hang = 1;
            // The limbs come after the body
            pose.dangle = body.moved() ? Beat.swing(body.number(), passed - 2) * (shape.upright() ? 0.3F : 1.1F) : 0;
            pose.lightCoords = light;
        }
        float raw = body.stage() == HungBody.Stage.BLED ? Float.MAX_VALUE : -Float.MAX_VALUE, blood = StationGeometry.BLOOD_HIGH / 16F;
        if (bleeding && beat >= VatWork.LIFT)
            raw = Float.MAX_VALUE;
        else if (bleeding && beat > VatWork.DOWN)
            raw = Mth.lerp(VatWork.soaked(beat, passed), blood - 0.1F, StationGeometry.CHAIN - sinks);
        var held = new ArrayList<Held>();
        if (model != null && body.design().biped())
        {
            var giving = body.arms() == null && stop != null && stop.station() == Station.ARMOURY ? line.arming().apply(stop) : null;
            hold(held, body, giving, new Hands(model, pose, hanging, items, level), passed);
        }
        state.bodies.add(new Hung(hanging, shape, body.design(), model, pose, raw, light, held));
        if (raw == Float.MAX_VALUE && since < DRIPS_FOR)
        {
            var under = path.stops().stream().filter(near -> Math.abs(near.cell() - place) <= 1).findFirst();
            boolean vat = under.isPresent() && under.get().station() == Station.VAT;
            drip(state, body, shape, hanging, vat ? blood : under.isPresent() ? 0.5F : 0, bleeding ? DRIPS * 3 : DRIPS, age, light);
        }
    }

    /** What it was given, or as much of what an Armoury is giving it as is in its hands already. */
    private static void hold(List<Held> held, HungBody body, @Nullable HeldArms giving, Hands hands, float passed)
    {
        var arms = giving == null ? body.arms() : giving;
        if (arms == null)
            return;
        if (giving == null || ArmouryWork.set(true, body.worked(), passed))
            hands.hold(held, arms.weaponStack(), HumanoidArm.RIGHT);
        if (giving == null || ArmouryWork.set(false, body.worked(), passed))
            hands.hold(held, arms.shieldStack(), HumanoidArm.LEFT);
    }

    /** The hands of one hung body, and all that putting something in them takes. */
    private record Hands(AbominationModel model, AbominationRenderState pose, Hanging hanging, ItemModelResolver items, Level level)
    {
        void hold(List<Held> held, ItemStack stack, HumanoidArm arm)
        {
            if (stack.isEmpty())
                return;
            var item = new ItemStackRenderState();
            items.updateForTopItem(item, stack, arm == HumanoidArm.RIGHT ? ItemDisplayContext.THIRD_PERSON_RIGHT_HAND : ItemDisplayContext.THIRD_PERSON_LEFT_HAND, level, null, 0);
            held.add(new Held(item, new Matrix4f(hanging.body()).mul(LineBodies.hand(model, pose, arm))));
        }
    }

    private static void drip(State state, HungBody body, HungShape shape, Hanging hanging, float floor, int drips, float age, int light)
    {
        for (int i = 0; i < drips; i++)
        {
            float every = DRIP_EVERY + i % DRIPS * 7.3F, along = age + 100 + Beat.noise(body.number(), 50 + i) * every;
            int fallen = (int) (along / every);
            float into = along - fallen * every;
            var from = hanging.body().transformPosition(new Vector3f((Beat.noise(body.number() + fallen, 60 + i) * 2 - 1) * shape.half().x * 0.8F, 0,
                    (Beat.noise(body.number() + fallen, 70 + i) * 2 - 1) * shape.half().y * 0.8F));
            float height = from.y - DRIP_FALL * into * into, landed = (float) Math.sqrt(Math.max(0, from.y - floor) / DRIP_FALL);
            if (height > floor)
                state.drops.add(new Drop(from.set(from.x, height, from.z), false, light));
            else if (into < landed + DRIP_LIES)
                state.drops.add(new Drop(from.set(from.x, floor, from.z), true, light));
        }
    }

    // Drawing ---------------------------------------------------------------------------------------------------------

    @Override
    public void submit(State state, PoseStack poseStack, SubmitNodeCollector collector, CameraRenderState camera)
    {
        draw(state, poseStack, collector);
    }

    static void draw(State state, PoseStack poseStack, SubmitNodeCollector collector)
    {
        collector.submitCustomGeometry(poseStack, LineBoxes.SOLID, (pose, buffer) ->
        {
            var boxes = new LineBoxes(pose, buffer, state.lightCoords);
            barrel(boxes, state);
            for (var hung : state.bodies)
                hooks(boxes.lit(hung.light), hung);
            for (var drop : state.drops)
                drop(boxes.lit(drop.light), drop);
        });
        collector.submitCustomGeometry(poseStack, LineBoxes.CUTOUT, (pose, buffer) -> chain(new LineBoxes(pose, buffer, state.lightCoords), state));
        SeamLight.submit(poseStack, collector, Seam.DRUM, state.drum, Betterment.DRUM, state.daylight, state.age, state.away);
        for (var hung : state.bodies)
            if (hung.model != null)
                body(hung, hung.model, poseStack, collector);
        for (var hung : state.bodies)
            for (var held : hung.held)
            {
                poseStack.pushPose();
                poseStack.mulPose(held.place);
                held.item.submit(poseStack, collector, hung.light, OverlayTexture.NO_OVERLAY, 0);
                poseStack.popPose();
            }
    }

    private static void body(Hung hung, AbominationModel model, PoseStack poseStack, SubmitNodeCollector collector)
    {
        if (Math.abs(hung.raw) < Float.MAX_VALUE)
        {
            collector.submitCustomGeometry(poseStack, LineBodies.blank(hung.design), (pose, buffer) ->
                    TwoTone.draw(model, hung.pose, hung.hanging.body(), hung.raw, false, pose, buffer, hung.light));
            collector.submitCustomGeometry(poseStack, LineBodies.raw(), (pose, buffer) ->
                    TwoTone.draw(model, hung.pose, hung.hanging.body(), hung.raw, true, pose, buffer, hung.light));
            return;
        }
        poseStack.pushPose();
        poseStack.mulPose(hung.hanging.body());
        poseStack.scale(-1, -1, 1);
        poseStack.translate(0, -1.501F, 0);
        collector.submitModel(model, hung.pose, poseStack, hung.raw > 0 ? LineBodies.raw() : LineBodies.blank(hung.design), hung.light, OverlayTexture.NO_OVERLAY, -1, null, 0);
        poseStack.popPose();
    }

    private static void barrel(LineBoxes boxes, State state)
    {
        float half = BARREL * (float) Math.tan(Math.PI / STAVES);
        var stave = new Matrix4f();
        for (int side = 0; side < STAVES; side++)
        {
            stave.set(state.barrel).rotateZ(side * Mth.TWO_PI / STAVES);
            boxes.box(stave, BARREL - HIDE_THICK, -half, -BARREL_HALF + 0.05F, BARREL, half, BARREL_HALF - 0.05F, Metal.HIDE);
            for (int end = -1; end <= 1; end += 2)
                boxes.box(stave, BARREL - 0.12F, -half - 0.01F, end * BARREL_HALF - 0.05F, BARREL + 0.035F, half + 0.01F, end * BARREL_HALF + 0.05F, Metal.BRONZE);
            // Four planks laid over one another make each end, a hair apart so that none lies in another's plane
            if (side < STAVES / 2)
                boxes.box(stave, -BARREL + 0.05F, -half + 0.02F, -BARREL_HALF + 0.03F + side * 0.006F, BARREL - 0.05F, half - 0.02F, BARREL_HALF - 0.03F - side * 0.006F,
                        Metal.POLISHED);
            for (int row = 0; row < PIN_ROWS; row++)
                for (int column = 0; column < PIN_COLUMNS; column++)
                    if (Beat.noise(state.score + side * PIN_ROWS + row, column) < PINNED)
                    {
                        float y = (row - 1) * 0.21F - PIN / 2, z = (column - (PIN_COLUMNS - 1) / 2F) * 0.175F - PIN / 2;
                        boxes.box(stave, BARREL - 0.01F, y, z, BARREL + PIN_PROUD, y + PIN, z + PIN, Metal.DULL_LEAD);
                    }
        }
    }

    private static void chain(LineBoxes boxes, State state)
    {
        var place = new Matrix4f();
        var up = new Vector3f(0, 1, 0);
        float along = 0;
        for (int i = 0; i + 1 < state.chain.size(); i++)
        {
            var from = state.chain.get(i);
            var to = state.chain.get(i + 1);
            float length = from.distance(to);
            if (length < 1e-3F)
                continue;
            boxes.lit(state.lights.get(Math.min(i, state.lights.size() - 1)));
            boxes.chain(place, from, to, Math.abs(to.y - from.y) > 0.5F ? state.drum.transformDirection(new Vector3f(1, 0, 0)) : up, state.slid - along);
            along += length;
        }
    }

    private static void hooks(LineBoxes boxes, Hung hung)
    {
        var at = hung.hanging.carriage();
        boxes.box(at, -CARRIAGE_WIDE, CARRIAGE_LOW, -CARRIAGE_HALF, CARRIAGE_WIDE, CARRIAGE_TOP, CARRIAGE_HALF, Metal.LEAD);
        if (hung.model == null)
        {
            for (int side = -1; side <= 1; side += 2)
            {
                float z = side * EMPTY_APART;
                boxes.rod(at, new Vector3f(0, -EMPTY_DROP, z), new Vector3f(0, CARRIAGE_LOW, z), ROD, Metal.DULL_LEAD);
                boxes.box(at, -ROD / 2, -EMPTY_DROP - ROD, z - EMPTY_BEND, ROD / 2, -EMPTY_DROP, z + ROD / 2, Metal.BONE);
                boxes.box(at, -ROD / 2, -EMPTY_DROP, z - EMPTY_BEND, ROD / 2, -EMPTY_DROP + 0.13F, z - EMPTY_BEND + ROD, Metal.BONE);
            }
            return;
        }
        for (var hook : hung.shape.hooks())
        {
            // Into the back from over it, each rod from where the carriage is nearest
            var tip = hung.shape.upright() ? new Vector3f(-hook.z, hook.y, hook.x) : new Vector3f(hook);
            tip.add(0, hung.shape.feet() - StationGeometry.CHAIN - hung.hanging.lowered(), 0);
            var top = new Vector3f(Math.clamp(tip.x, -CARRIAGE_WIDE + 0.04F, CARRIAGE_WIDE - 0.04F), CARRIAGE_LOW, tip.z);
            boxes.rod(at, tip, top, ROD, Metal.DULL_LEAD);
            boxes.cube(at, tip.add(0, TIP * 0.4F, 0), TIP, Metal.BONE);
        }
    }

    private static void drop(LineBoxes boxes, Drop drop)
    {
        var place = new Matrix4f().translation(drop.at);
        if (drop.lies)
            boxes.box(place, -0.0625F, 0.002F, -0.0625F, 0.0625F, 0.012F, 0.0625F, Metal.BLOOD);
        else
            boxes.box(place, -DRIP / 2, 0, -DRIP / 2, DRIP / 2, DRIP * 2, DRIP / 2, Metal.BLOOD);
    }
}
