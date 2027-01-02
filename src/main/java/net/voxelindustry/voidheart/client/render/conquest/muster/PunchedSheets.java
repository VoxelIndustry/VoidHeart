package net.voxelindustry.voidheart.client.render.conquest.muster;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.util.LightCoordsUtil;
import net.minecraft.util.Mth;
import net.voxelindustry.voidheart.common.content.conquest.muster.PunchCard;
import org.joml.Matrix4f;
import org.joml.Vector3f;

import java.util.List;

/**
 * The sheets of card a skull's instructions are punched in, each pinned to it by its top edge and folded every few pixels, so that it hangs, sways and streams
 * behind. Their holes are cut out of them, and the row being read glows through.
 */
final class PunchedSheets
{
    /**
     * A sheet pinned on with the piece it names, turned from the skull's own face and showing the card from one of its rows on, in one half of it. It hangs
     * off the skull by {@code off} degrees and never nearer than {@code held}.
     */
    record Sheet(int after, float x, float y, float z, float turned, int wide, int tall, int rows, int half, float off, float held)
    {
    }

    static final List<Sheet> SHEETS = List.of(
            new Sheet(SkullShape.TEETH, 4.4F, -0.4F, 4.12F, 12, 4, 6, 0, 0, 5, 2),
            new Sheet(SkullShape.BAND, 5.12F, 5, -1, 90, 6, 12, 2, 0, 7, 2),
            new Sheet(SkullShape.BAND, -5.12F, 4.6F, -1.6F, -90, 6, 9, 4, 1, 9, 2),
            new Sheet(SkullShape.BAND, -2.7F, 4.8F, -5.12F, 180, 5, 13, 0, 1, 8, 3),
            new Sheet(SkullShape.BAND, 2.8F, 4.4F, -5.12F, 180, 4, 9, 3, 0, 11, 3));

    private static final int   FOLD = 5;
    private static final float CREASED = 11;
    /** How far they sway at rest and in the air, how far each beat kicks them, in degrees, and how long that takes to die down, in ticks. */
    private static final float SWAYS = 1.5F, STREAMS = 5, KICKS = 9, KICKED = 5;
    private static final float THROWN = 420, FARTHEST = 58;
    static final int           BEAT = 20;

    private static final float PX = 1 / 16F, SHEET = 128;
    /** Where the card lies on the skull's sheet, how wide and tall, and the glow behind its holes. */
    private static final int   CARD_U = 64, CARD_V = 32, CARD_WIDE = 8, CARD_TALL = 20, GLOW_U = 72, GLOW_V = 32;
    private static final float RIVET_U = 33.5F, RIVET_V = 28.5F;

    private final PoseStack.Pose pose;
    private final VertexConsumer buffer;
    private final Matrix4f       at     = new Matrix4f();
    private final Vector3f       corner = new Vector3f(), normal = new Vector3f();

    PunchedSheets(PoseStack.Pose pose, VertexConsumer buffer)
    {
        this.pose = pose;
        this.buffer = buffer;
    }

    /** Lays the cards, or what glows through the row being read, for a skull {@code going} so along its own axes. */
    void draw(CommandingSkullRender.State state, boolean glows, Vector3f going)
    {
        float beat = state.time % BEAT;
        int row = (int) (state.time / BEAT) % PunchCard.ROWS;
        for (int i = 0; i < SHEETS.size(); i++)
        {
            var sheet = SHEETS.get(i);
            if (state.pieces <= sheet.after)
                continue;
            float turned = sheet.turned * Mth.DEG_TO_RAD;
            float away = -(going.x * Mth.sin(turned) + going.z * Mth.cos(turned)) * THROWN, aside = -(going.x * Mth.cos(turned) - going.z * Mth.sin(turned)) * THROWN;
            float phase = state.seed * 1.9F + i * 2.3F, sways = state.lit ? STREAMS : SWAYS;
            float kick = state.lit ? KICKS * (float) Math.exp(-beat / KICKED) : 0;
            at.identity().translate(sheet.x * PX, sheet.y * PX, sheet.z * PX).rotateY(turned)
                    .rotateZ(Mth.clamp(aside, -FARTHEST, FARTHEST) * 0.6F * Mth.DEG_TO_RAD);
            float bent = 0;
            for (int fold = 0; fold * FOLD < sheet.tall; fold++)
            {
                float swayed = sways * Mth.sin(state.time * (0.09F + i * 0.011F) + phase - fold * 0.8F) + (fold % 2 == 0 ? kick : -kick * 0.6F);
                float hangs = Mth.clamp(sheet.off + away + swayed + (fold % 2 == 0 ? -CREASED : CREASED) * (fold == 0 ? 0 : 1), sheet.held, FARTHEST + sheet.off);
                at.rotateX((bent - hangs) * Mth.DEG_TO_RAD);
                bent = hangs;
                fold(state.card, sheet, fold, glows ? row : -1, glows, glows ? LightCoordsUtil.FULL_BRIGHT : state.lightCoords, glows ? glow(beat) : 1);
                at.translate(0, -FOLD * PX, 0);
            }
        }
    }

    private static float glow(float beat)
    {
        return beat < 2 ? beat / 2 : Mth.clamp(1.5F - beat / 12, 0, 1);
    }

    private void fold(long card, Sheet sheet, int fold, int lit, boolean glows, int light, float alpha)
    {
        int margin = (sheet.wide - 4) / 2;
        at.transformDirection(0, 0, 1, normal);
        int foot = sheet.tall - 1 - fold * FOLD;
        for (int y = 0; y < Math.min(FOLD, foot + 1); y++)
        {
            int row = (sheet.rows + fold * 2 + y / 2) % PunchCard.ROWS;
            boolean punched = y % 2 == 1 && y < foot;
            if (glows && (!punched || row != lit))
                continue;
            // The card's cut corner, and the rivets it hangs by
            int from = y == foot ? 1 : 0;
            if (!glows && fold == 0 && y == 0)
                for (int x : new int[] {0, sheet.wide - 1})
                    strip(sheet, x, x + 1, y, RIVET_U, RIVET_U, RIVET_V, 0, light, 1);
            for (int x = from; x <= sheet.wide; x++)
            {
                boolean hole = x < sheet.wide && punched && x >= margin && x < margin + 4 && PunchCard.hole(card, row, x - margin + sheet.half * 4);
                if (glows)
                {
                    if (hole)
                        strip(sheet, x, x + 1, y, GLOW_U + 0.5F, GLOW_U + 0.5F, GLOW_V + 0.5F, 0, light, alpha);
                    continue;
                }
                if (!hole && x < sheet.wide)
                    continue;
                if (x > from)
                    strip(sheet, from, x, y, CARD_U + from, CARD_U + x, CARD_V + (fold * FOLD + y) % CARD_TALL, 1, light, 1);
                from = x + 1;
            }
        }
    }

    /** One row of a sheet from one pixel across it to another, the sheet's far edge drawn off the card's own far edge. */
    private void strip(Sheet sheet, int from, int to, int y, float u0, float u1, float v, float tall, int light, float alpha)
    {
        int middle = sheet.wide / 2;
        if (tall > 0 && from < middle && to > middle)
        {
            strip(sheet, from, middle, y, u0, CARD_U + middle, v, tall, light, alpha);
            strip(sheet, middle, to, y, CARD_U + middle, u1, v, tall, light, alpha);
            return;
        }
        float shift = tall > 0 && from >= middle ? CARD_WIDE - sheet.wide : 0;
        float x0 = (from - middle) * PX, x1 = (to - middle) * PX;
        vertex(x0, -y * PX, u0 + shift, v, light, alpha);
        vertex(x0, -(y + 1) * PX, u0 + shift, v + tall, light, alpha);
        vertex(x1, -(y + 1) * PX, u1 + shift, v + tall, light, alpha);
        vertex(x1, -y * PX, u1 + shift, v, light, alpha);
    }

    private void vertex(float x, float y, float u, float v, int light, float alpha)
    {
        at.transformPosition(x, y, 0, corner);
        buffer.addVertex(pose, corner.x, corner.y, corner.z).setColor(1, 1, 1, alpha).setUv(u / SHEET, v / SHEET).setOverlay(OverlayTexture.NO_OVERLAY)
                .setLight(light).setNormal(pose, normal.x, normal.y, normal.z);
    }
}
