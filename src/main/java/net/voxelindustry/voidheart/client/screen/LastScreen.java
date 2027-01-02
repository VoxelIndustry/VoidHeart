package net.voxelindustry.voidheart.client.screen;

import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.input.KeyEvent;
import net.minecraft.network.chat.Component;
import net.minecraft.util.ARGB;
import net.minecraft.util.Mth;
import net.voxelindustry.voidheart.client.render.conquest.last.HallRender;
import net.voxelindustry.voidheart.client.render.conquest.last.LastHall;
import net.voxelindustry.voidheart.client.render.conquest.last.LastWay;
import net.voxelindustry.voidheart.client.sound.last.LastSounds;
import org.lwjgl.sdl.SDLMouse;

import java.util.List;

import static net.voxelindustry.voidheart.VoidHeart.MODID;

/** The last scene, over the whole of the screen once the view has sunk through its table, while the world goes on behind it. */
public class LastScreen extends Screen
{
    private static final int    BLACK      = 0xFF000000;
    private static final int    INK        = 0xE9E1F2;
    private static final double LINE_AT    = 0.80;
    private static final int    LINE_EVERY = 14;
    private static final int    FAINTEST   = 8;
    /** The point of gold seen under the table, drawn on a while over the seat it was all along: as war_land.fsh draws it, from where the view sinks to. */
    private static final double POINT_PIXEL = 0.0048;
    private static final int    POINT_HALF  = 8, POINT_FADES = 30;
    private static final int    GOLD_LOW    = 0xDB851F, GOLD_TOP = 0xFFEDA8;

    private final LastHall   hall;
    private final LastSounds sounds = new LastSounds();
    private double           ticks  = LastWay.FROM;
    private double           held   = Double.NaN;

    public LastScreen(List<Integer> hues)
    {
        super(Component.empty());
        hall = new LastHall(hues);
    }

    /** Holds it at a moment for review, or lets it go on from there. */
    public void holdAt(double at, boolean goesOn)
    {
        held = goesOn ? Double.NaN : at;
        ticks = at;
    }

    public boolean ready()
    {
        return hall.ready();
    }

    public double ticks(float partial)
    {
        return Double.isNaN(held) ? ticks + (waits() ? 0 : partial) : held;
    }

    /** Whether all of the line was there to be read. */
    public boolean heard()
    {
        return ticks >= LastWay.SAID;
    }

    public boolean over()
    {
        return ticks >= LastWay.ENDS;
    }

    /** At the table's top until the hall is laid. */
    private boolean waits()
    {
        return ticks >= -LastWay.FALLS && !hall.ready();
    }

    @Override
    protected void init()
    {
        SDLMouse.SDL_HideCursor();
    }

    @Override
    public void tick()
    {
        if (waits() || !Double.isNaN(held))
            return;
        ticks++;
        sounds.at(ticks);
        if (ticks == LastWay.SAYS)
            minecraft.getNarrator().saySystemQueued(says());
        if (ticks == LastWay.SAYS_MORE)
            minecraft.getNarrator().saySystemQueued(saysMore());
        if (over())
            onClose();
    }

    @Override
    public boolean keyPressed(KeyEvent event)
    {
        if (minecraft.options.keyShift.matches(event))
        {
            onClose();
            return true;
        }
        return super.keyPressed(event);
    }

    @Override
    public void extractBackground(GuiGraphicsExtractor graphics, int mouseX, int mouseY, float partial)
    {
        if (ticks(partial) >= -LastWay.FALLS)
            graphics.fill(0, 0, width, height, BLACK);
    }

    @Override
    public void extractRenderState(GuiGraphicsExtractor graphics, int mouseX, int mouseY, float partial)
    {
        double now = ticks(partial);
        if (now < -LastWay.FALLS)
            return;
        if (hall.ready())
            graphics.guiRenderState.addPicturesInPictureState(new HallRender.State(hall, now, width, height));
        graphics.nextStratum();
        point(graphics, 1 - Mth.smoothstep((float) Math.clamp((now + LastWay.FALLS) / POINT_FADES, 0, 1)));
        int line = (int) (height * LINE_AT);
        say(graphics, says().getString(), line, LastWay.SAYS, now);
        say(graphics, saysMore().getString(), line + LINE_EVERY, LastWay.SAYS_MORE, now);
    }

    private void point(GuiGraphicsExtractor graphics, double bright)
    {
        if (bright <= 0)
            return;
        float pixel = (float) (height * POINT_PIXEL / (2 * Math.tan(Math.toRadians(HallRender.FOV / 2))));
        graphics.pose().pushMatrix();
        graphics.pose().translate((width - pixel) / 2, (height - pixel) / 2);
        graphics.pose().scale(pixel, pixel);
        for (int x = -POINT_HALF; x <= POINT_HALF; x++)
            for (int y = -POINT_HALF; y <= POINT_HALF; y++)
            {
                int arm = Math.abs(x) + Math.abs(y);
                double far = Math.hypot(x, y), lit = arm == 0 ? 1 : arm == 1 ? 0.72 : x * y == 0 && far < 4 ? 0.40 : 0;
                double alpha = Math.min(1, lit + Math.floor(3.5 / (1 + far * far * 0.05)) / 7 * 0.55) * bright;
                if (alpha * 255 >= 1)
                    graphics.fill(x, y, x + 1, y + 1, (int) (alpha * 255) << 24 | ARGB.linearLerp((float) (lit * lit), GOLD_LOW, GOLD_TOP) & 0xFFFFFF);
            }
        graphics.pose().popMatrix();
    }

    private static Component says()
    {
        return Component.translatable(MODID + ".conquest.last.says");
    }

    private static Component saysMore()
    {
        return Component.translatable(MODID + ".conquest.last.says_more");
    }

    private void say(GuiGraphicsExtractor graphics, String line, int y, double from, double now)
    {
        if (now < from)
            return;
        graphics.nextStratum();
        int left = (width - font.width(line)) / 2;
        for (int at = 0; at < line.length(); at++)
        {
            int alpha = (int) (LastWay.letter(at, from, now) * 255);
            if (alpha >= FAINTEST)
                graphics.text(font, line.substring(at, at + 1), left + font.width(line.substring(0, at)), y, alpha << 24 | INK);
        }
    }

    @Override
    public void removed()
    {
        SDLMouse.SDL_ShowCursor();
        sounds.end(over());
        hall.close();
    }

    @Override
    public boolean isPauseScreen()
    {
        return false;
    }

    /** Has subtitles shown over it, with the rest of the HUD away. */
    @Override
    public boolean isInGameUi()
    {
        return true;
    }
}
