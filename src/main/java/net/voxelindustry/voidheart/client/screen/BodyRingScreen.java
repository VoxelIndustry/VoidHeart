package net.voxelindustry.voidheart.client.screen;

import com.mojang.blaze3d.platform.InputConstants;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.components.PlayerFaceExtractor;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.input.KeyEvent;
import net.minecraft.client.input.MouseButtonEvent;
import net.minecraft.client.resources.sounds.SimpleSoundInstance;
import net.minecraft.network.chat.Component;
import net.minecraft.sounds.SoundEvents;
import net.voxelindustry.voidheart.client.body.BodyKey;
import net.voxelindustry.voidheart.client.screen.ResearchScreen.Bounds;
import net.voxelindustry.voidheart.common.content.body.BodyAct;
import org.jspecify.annotations.Nullable;

import java.util.ArrayList;
import java.util.List;

import static net.voxelindustry.voidheart.VoidHeart.MODID;

/**
 * What a player's extended body can do, in a ring round their own face, drawn as the Tending Bell's is. It is open while the {@link BodyKey} is held: letting
 * the key go picks the plate under the cursor, as do a click and the number keys, and over none it only closes.
 */
public class BodyRingScreen extends Screen
{
    private static final int RADIUS = 46, HUB = 28, FACE = 16;
    private static final int PLATE_H = 14, PLATE_PAD = 16, PLATE_MIN_W = 56;
    private static final int DOT_EVERY = 6;
    private static final int DIM_COLOR = 0x60050308, DOT_COLOR = 0xFF4A3860;

    private final List<BodyAct> acts;
    private final List<Plate>   plates = new ArrayList<>();
    private BellRingLayout      layout;
    private int                 centerX, centerY;

    private record Plate(BodyAct act, ResearchButton button)
    {
    }

    public BodyRingScreen(List<BodyAct> acts)
    {
        super(Component.translatable(MODID + ".body.ring.title"));
        this.acts = acts;
    }

    @Override
    protected void init()
    {
        int widest = PLATE_MIN_W;
        for (var act : acts)
            widest = Math.max(widest, font.width(label(act)) + PLATE_PAD);
        layout = BellRingLayout.fit(acts.size(), widest, 0, 0, PLATE_H, HUB, RADIUS, RADIUS);
        centerX = width / 2;
        centerY = height / 2;
        plates.clear();
        for (int index = 0; index < acts.size(); index++)
        {
            var act = acts.get(index);
            var box = layout.box(false, index);
            var button = addRenderableWidget(new ResearchButton(centerX + box[0], centerY + box[1], box[2] - box[0], box[3] - box[1], true, pressed -> pick(act)));
            button.toggle = true;
            button.selected = act.on(minecraft.player);
            button.setMessage(label(act));
            plates.add(new Plate(act, button));
        }
    }

    @Override
    public void tick()
    {
        if (minecraft.player == null || !minecraft.player.isAlive())
            onClose();
    }

    private void pick(BodyAct act)
    {
        BodyKey.ask(act);
        onClose();
    }

    private void click()
    {
        minecraft.getSoundManager().play(SimpleSoundInstance.forUI(SoundEvents.UI_BUTTON_CLICK, 1));
    }

    private @Nullable BodyAct hovered()
    {
        for (var plate : plates)
            if (plate.button().isHovered())
                return plate.act();
        return null;
    }

    private void letGo()
    {
        var act = hovered();
        if (act == null)
        {
            onClose();
            return;
        }
        click();
        pick(act);
    }

    @Override
    public boolean keyReleased(KeyEvent event)
    {
        if (!BodyKey.KEY.matches(event))
            return super.keyReleased(event);
        letGo();
        return true;
    }

    @Override
    public boolean mouseReleased(MouseButtonEvent event)
    {
        if (!BodyKey.KEY.matchesMouse(event))
            return super.mouseReleased(event);
        letGo();
        return true;
    }

    @Override
    public boolean keyPressed(KeyEvent event)
    {
        int index = event.key() - InputConstants.KEY_1;
        if (index < 0 || index >= acts.size())
            return super.keyPressed(event);
        click();
        pick(acts.get(index));
        return true;
    }

    @Override
    public void extractBackground(GuiGraphicsExtractor graphics, int mouseX, int mouseY, float partialTick)
    {
        graphics.fill(0, 0, width, height, DIM_COLOR);
        int dots = (int) Math.round(Math.PI * 2 * layout.inner() / DOT_EVERY);
        for (int dot = 0; dot < dots; dot++)
        {
            double angle = Math.PI * 2 * dot / dots;
            int x = centerX + Math.floorDiv((int) Math.round(Math.sin(angle) * layout.inner()), MawFlesh.CELL) * MawFlesh.CELL;
            int y = centerY + Math.floorDiv((int) Math.round(-Math.cos(angle) * layout.inner()), MawFlesh.CELL) * MawFlesh.CELL;
            graphics.fill(x, y, x + MawFlesh.CELL, y + MawFlesh.CELL, DOT_COLOR);
        }
        ResearchScreen.tablet(graphics, new Bounds(centerX - HUB / 2, centerY - HUB / 2, HUB, HUB));
        PlayerFaceExtractor.extractRenderState(graphics, minecraft.player.getSkin(), centerX - FACE / 2, centerY - FACE / 2, FACE);
    }

    @Override
    public void extractRenderState(GuiGraphicsExtractor graphics, int mouseX, int mouseY, float partialTick)
    {
        super.extractRenderState(graphics, mouseX, mouseY, partialTick);
        var act = hovered();
        boolean rests = act != null && act.rests(minecraft.player);
        var whisper = act == null ? Component.translatable(MODID + ".body.ring.whisper") : Component.translatable(key(act) + (rests ? ".rests" : ".desc"));
        ResearchScreen.whisper(graphics, font, whisper, act == null || rests ? ResearchScreen.MUTED_COLOR : ResearchScreen.TEXT_COLOR, centerX, height);
    }

    private static String key(BodyAct act)
    {
        return MODID + ".body.act." + act.id();
    }

    private static Component label(BodyAct act)
    {
        return Component.translatable(key(act));
    }

    @Override
    public boolean isPauseScreen()
    {
        return false;
    }

    /** Where a plate's middle is, in GUI units, for game tests to point at. */
    public int[] plateCenter(BodyAct act)
    {
        var offset = layout.offset(false, acts.indexOf(act));
        return new int[]{centerX + offset[0], centerY + offset[1]};
    }
}
