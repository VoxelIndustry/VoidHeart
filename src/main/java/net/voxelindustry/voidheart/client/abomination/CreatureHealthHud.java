package net.voxelindustry.voidheart.client.abomination;

import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.fabricmc.fabric.api.client.rendering.v1.hud.HudElement;
import net.fabricmc.fabric.api.client.rendering.v1.hud.HudElementRegistry;
import net.fabricmc.fabric.api.client.rendering.v1.hud.HudStatusBarHeightRegistry;
import net.fabricmc.fabric.api.client.rendering.v1.hud.VanillaHudElements;
import net.minecraft.client.DeltaTracker;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.resources.Identifier;
import net.minecraft.util.ARGB;
import net.minecraft.util.Mth;
import net.minecraft.util.Util;
import net.minecraft.world.entity.projectile.ProjectileUtil;
import net.minecraft.world.phys.AABB;
import net.voxelindustry.voidheart.common.content.abomination.Abomination;
import org.jspecify.annotations.Nullable;

import static net.voxelindustry.voidheart.VoidHeart.MODID;

/**
 * The health of the creature a player rides, in place of the game's mount hearts, which stop at thirty and so hide the first blows to a hardier one, and
 * under the crosshair that of a creature of theirs or a mate's they look at. The one they look out of has its bar in {@link IndwellingClient}.
 */
public final class CreatureHealthHud
{
    private static final int BACK      = 0xE00B0810;
    private static final int LINE      = 0xFF2A2038;
    private static final int FILL      = 0xFFD4415E;
    private static final int LOST      = 0xFF6E2234;
    private static final int STRUCK    = 0xFFF6C7CF;
    private static final int NAME      = 0xFFE6DFF0;

    /** The mount hearts' row, which the bar stands in. */
    private static final int MOUNT_W           = 81;
    private static final int MOUNT_H           = 7;
    private static final int MOUNT_FROM_BOTTOM = 38;
    /** What one row of status icons takes over the hotbar. */
    private static final int STATUS_ROW        = 10;

    private static final int SEEN_W     = 61;
    private static final int SEEN_H     = 5;
    private static final int SEEN_BELOW = 18;

    private static final double SIGHT       = 24;
    /** How long a creature's bar stays once the crosshair leaves it. */
    private static final int    KEPT_TICKS  = 15;
    /** Below this share of its health its bar throbs. */
    private static final float  LOW         = 0.25F;

    private static @Nullable Abomination seen;
    private static int                   kept;

    private CreatureHealthHud()
    {
    }

    public static void register()
    {
        HudElementRegistry.replaceElement(VanillaHudElements.MOUNT_HEALTH, CreatureHealthHud::replacing);
        // One row however hardy it is, so the air bubbles stand right over it rather than over the rows of hearts it replaces
        HudStatusBarHeightRegistry.replaceRight(VanillaHudElements.MOUNT_HEALTH, hearts -> player ->
                player.getVehicle() instanceof Abomination ? STATUS_ROW : hearts.getStatusBarHeight(player));
        HudElementRegistry.attachElementAfter(VanillaHudElements.CROSSHAIR, Identifier.fromNamespaceAndPath(MODID, "creature_health"), CreatureHealthHud::extractSeen);
        ClientTickEvents.END_CLIENT_TICK.register(CreatureHealthHud::tick);
    }

    /** The creature whose health the player is shown under the crosshair. */
    public static @Nullable Abomination seen()
    {
        return seen;
    }

    private static void tick(Minecraft minecraft)
    {
        var found = lookedAt(minecraft);
        if (found != null)
        {
            seen = found;
            kept = KEPT_TICKS;
        }
        else if (seen != null && (--kept <= 0 || seen.isRemoved() || seen.level() != minecraft.level || IndwellingClient.active()))
            seen = null;
    }

    private static @Nullable Abomination lookedAt(Minecraft minecraft)
    {
        var player = minecraft.player;
        if (player == null || minecraft.level == null || IndwellingClient.active())
            return null;
        var from = player.getEyePosition();
        var look = player.getViewVector(1);
        var wall = player.pick(SIGHT, 1, false).getLocation();
        var hit = ProjectileUtil.getEntityHitResult(player, from, wall, new AABB(from, from.add(look.scale(SIGHT))).inflate(1),
                entity -> !entity.isSpectator() && entity.isPickable(), from.distanceToSqr(wall));
        return hit != null && hit.getEntity() instanceof Abomination body && body.sidesWith(player) ? body : null;
    }

    private static HudElement replacing(HudElement hearts)
    {
        return (graphics, delta) ->
        {
            var player = Minecraft.getInstance().player;
            if (player != null && player.getVehicle() instanceof Abomination mount)
                bar(graphics, graphics.guiWidth() / 2 + 91 - MOUNT_W, graphics.guiHeight() - MOUNT_FROM_BOTTOM, MOUNT_W, MOUNT_H, mount);
            else
                hearts.extractRenderState(graphics, delta);
        };
    }

    private static void extractSeen(GuiGraphicsExtractor graphics, DeltaTracker delta)
    {
        var body = seen;
        var minecraft = Minecraft.getInstance();
        if (body == null || !minecraft.options.getCameraType().isFirstPerson())
            return;
        int middle = graphics.guiWidth() / 2;
        int top = graphics.guiHeight() / 2 + SEEN_BELOW;
        var name = body.getDisplayName();
        graphics.text(minecraft.font, name, middle - minecraft.font.width(name) / 2, top, NAME, true);
        bar(graphics, middle - SEEN_W / 2, top + minecraft.font.lineHeight + 1, SEEN_W, SEEN_H, body);
    }

    /** Its health, emptying from the right, paling as it is struck and throbbing once little is left. */
    static void bar(GuiGraphicsExtractor graphics, int x, int y, int width, int height, Abomination body)
    {
        float share = body.getMaxHealth() <= 0 ? 0 : Math.clamp(body.getHealth() / body.getMaxHealth(), 0, 1);
        int inner = width - 2;
        // Never drawn empty while it lives
        int filled = share <= 0 ? 0 : Math.max(1, Math.round(inner * share));
        int fill = FILL;
        if (body.hurtTime > 0)
            fill = STRUCK;
        else if (share < LOW)
            fill = ARGB.srgbLerp(0.5F + 0.5F * Mth.sin(Util.getMillis() * 0.008F), FILL, STRUCK);
        graphics.fill(x, y, x + width, y + height, height > 3 ? LINE : BACK);
        graphics.fill(x + 1, y + 1, x + 1 + inner, y + height - 1, LOST);
        graphics.fill(x + 1, y + 1, x + 1 + filled, y + height - 1, fill);
    }
}
