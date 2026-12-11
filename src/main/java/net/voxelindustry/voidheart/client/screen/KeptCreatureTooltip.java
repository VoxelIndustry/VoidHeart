package net.voxelindustry.voidheart.client.screen;

import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.screens.inventory.InventoryScreen;
import net.minecraft.client.gui.screens.inventory.tooltip.ClientTooltipComponent;
import net.minecraft.world.inventory.tooltip.TooltipComponent;
import net.minecraft.world.item.ItemStack;
import net.voxelindustry.voidheart.common.content.abomination.Abomination;

/**
 * A kept creature in the organ's roster tooltip: its body, turned a little toward the viewer, and the jar beside it while it rests in one.
 *
 * @param body a body formed on the client from the creature's design, never added to a level
 * @param jar  the jar it rests in, or empty while it is loose
 */
public record KeptCreatureTooltip(Abomination body, ItemStack jar) implements TooltipComponent
{
    public static final class Client implements ClientTooltipComponent
    {
        private static final int BODY_W = 64;
        private static final int BODY_H = 60;
        private static final int JAR    = 32;
        private static final int GAP    = 4;
        /** Where the body looks toward, from its box's centre, so it stands three-quarters on rather than face on. */
        private static final int LOOK_X = 34;
        private static final int LOOK_Y = 12;
        /** The room the body fills in its box, leaving it a margin to turn in. */
        private static final float FILL_W = 46;
        private static final float FILL_H = 48;

        private final KeptCreatureTooltip tooltip;

        public Client(KeptCreatureTooltip tooltip)
        {
            this.tooltip = tooltip;
        }

        @Override
        public int getHeight(Font font)
        {
            return BODY_H + 2;
        }

        @Override
        public int getWidth(Font font)
        {
            return BODY_W + (tooltip.jar().isEmpty() ? 0 : GAP + JAR);
        }

        @Override
        public void extractImage(Font font, int x, int y, int width, int height, GuiGraphicsExtractor graphics)
        {
            int centerX = x + BODY_W / 2;
            int centerY = y + BODY_H / 2;
            var body = tooltip.body();
            int scale = Math.max(1, (int) Math.min(FILL_W / Math.max(body.getBbWidth(), 0.1F), FILL_H / Math.max(body.getBbHeight(), 0.1F)));
            InventoryScreen.extractEntityInInventoryFollowsMouse(graphics, x, y, x + BODY_W, y + BODY_H, scale, 0.0625F, centerX + LOOK_X, centerY + LOOK_Y,
                    body);
            if (tooltip.jar().isEmpty())
                return;
            var pose = graphics.pose();
            pose.pushMatrix();
            pose.translate(x + BODY_W + GAP, y + (BODY_H - JAR) / 2F);
            pose.scale(JAR / 16F);
            graphics.item(tooltip.jar(), 0, 0);
            pose.popMatrix();
        }
    }
}
