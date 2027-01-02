package net.voxelindustry.voidheart.client.render.conquest.factory;

import com.mojang.blaze3d.vertex.PoseStack;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.core.BlockPos;
import net.minecraft.util.LightCoordsUtil;
import net.minecraft.util.Mth;
import net.minecraft.world.item.ItemStack;
import net.voxelindustry.voidheart.client.scene.ConquestCue;
import net.voxelindustry.voidheart.client.scene.SceneFrame.ShownConquest;
import net.voxelindustry.voidheart.client.scene.StagedLine;
import net.voxelindustry.voidheart.common.content.conquest.factory.HungBody;
import net.voxelindustry.voidheart.common.content.conquest.factory.Station;
import net.voxelindustry.voidheart.common.content.conquest.factory.StationStock;

import java.util.ArrayList;
import java.util.List;
import java.util.function.Consumer;

/** Draws the moving parts of a research scene's line, and what hangs on it, with the renderers that draw a real one. */
public final class LineStage
{
    private static final int BEAT = 20;

    private LineStage()
    {
    }

    public static void submit(PoseStack poseStack, SubmitNodeCollector collector, ShownConquest now)
    {
        var cue = (ConquestCue.Line) now.cue();
        var line = cue.line();
        float struck = Math.clamp(now.level(cue.beaten()), 0, line.last());
        int beat = Mth.floor(struck);
        var look = look(line, beat, (struck - beat) * BEAT, now.ticks());
        var items = Minecraft.getInstance().getItemModelResolver();
        var level = Minecraft.getInstance().level;

        var drum = new ScoreDrumRender.State();
        ScoreDrumRender.lay(drum, look, line.front(), items, level);
        at(poseStack, line.drum(), stack -> ScoreDrumRender.draw(drum, stack, collector));
        for (int i = 0; i < line.stations().size(); i++)
        {
            var stand = new StationRender.Stand(look, line.foot(i), line.front());
            Consumer<PoseStack> draw = switch (line.stations().get(i))
            {
                case PRESS ->
                {
                    var state = laid(new FramePressRender.State(), stand);
                    FramePressRender.lay(state, stand);
                    yield stack -> FramePressRender.draw(state, stack, collector);
                }
                case VAT ->
                {
                    var state = laid(new BloodVatRender.State(), stand);
                    BloodVatRender.lay(state, stand);
                    yield stack -> BloodVatRender.draw(state, stack, collector);
                }
                case ARMS ->
                {
                    var state = laid(new GraftingArmsRender.State(), stand);
                    GraftingArmsRender.lay(state, stand, cue.moulds(), items, level);
                    yield stack -> GraftingArmsRender.draw(state, stack, collector);
                }
                case ARMOURY ->
                {
                    var state = laid(new ArmouryRender.State(), stand);
                    int armed = line.armed(beat);
                    boolean left = armed < line.given().size();
                    boolean shield = left && line.given().get(armed).shield().isPresent();
                    ArmouryRender.lay(state, stand, rack(line, armed), left ? armed : -1, shield ? StationStock.WEAPONS + armed : -1, items, level);
                    yield stack -> ArmouryRender.draw(state, stack, collector);
                }
                case KILN ->
                {
                    var state = laid(new QuickeningKilnRender.State(), stand);
                    fire(state, stand, line, beat, struck, now);
                    yield stack -> QuickeningKilnRender.draw(state, stack, collector);
                }
                case DRUM -> stack ->
                {
                };
            };
            at(poseStack, line.foot(i), draw);
        }
    }

    private static LineLook look(StagedLine line, int beat, float since, float ticks)
    {
        var before = line.after(beat - 1);
        return new LineLook(line.drum(), line.path(), line.after(beat), body -> before.stream().filter(then -> then.number() == body.number()).findFirst().orElse(body),
                beat, Math.max(0, beat - 1), since, ticks, line.design(), pos -> LightCoordsUtil.FULL_BRIGHT, stop -> null);
    }

    private static <S extends StationRender.State> S laid(S state, StationRender.Stand stand)
    {
        stand.lay(state, LightCoordsUtil.FULL_BRIGHT);
        return state;
    }

    /** What is left on the rack, each body's weapon and shield in places of their own. */
    private static List<ItemStack> rack(StagedLine line, int armed)
    {
        var weapons = new ArrayList<ItemStack>();
        var shields = new ArrayList<ItemStack>();
        for (int i = 0; i < StationStock.WEAPONS; i++)
        {
            var left = i >= armed && i < line.given().size() ? line.given().get(i) : null;
            weapons.add(left == null ? ItemStack.EMPTY : left.weaponStack());
            shields.add(left == null ? ItemStack.EMPTY : left.shieldStack());
        }
        weapons.addAll(shields.subList(0, StationStock.SHIELDS));
        return weapons;
    }

    private static void fire(QuickeningKilnRender.State state, StationRender.Stand stand, StagedLine line, int beat, float struck, ShownConquest now)
    {
        var cue = (ConquestCue.Line) now.cue();
        var hung = stand.hung();
        HungBody body = hung == null ? null : hung.body();
        boolean firing = body != null && body.needs() == Station.KILN && body.worked() > 0;
        int last = line.lastFired(beat);
        float fired = firing ? (struck - beat + body.worked() - 1) * BEAT : last < 0 ? StationRender.SETTLED : (struck - last) * BEAT;
        boolean open = now.since(cue.opens()) >= 0 && now.since(cue.shuts()) < 0;
        float opened = open ? now.since(cue.opens()) : now.since(cue.shuts()) >= 0 ? now.since(cue.shuts()) : StationRender.SETTLED;
        QuickeningKilnRender.lay(state, stand.east(), firing, fired, open, opened, (long) now.ticks());
    }

    private static void at(PoseStack poseStack, BlockPos foot, Consumer<PoseStack> draw)
    {
        poseStack.pushPose();
        poseStack.translate(foot.getX(), foot.getY(), foot.getZ());
        draw.accept(poseStack);
        poseStack.popPose();
    }
}
