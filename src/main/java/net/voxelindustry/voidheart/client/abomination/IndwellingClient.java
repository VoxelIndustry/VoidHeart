package net.voxelindustry.voidheart.client.abomination;

import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayConnectionEvents;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayNetworking;
import net.fabricmc.fabric.api.client.rendering.v1.hud.HudElementRegistry;
import net.fabricmc.fabric.api.client.rendering.v1.hud.VanillaHudElements;
import net.minecraft.client.DeltaTracker;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.resources.Identifier;
import net.minecraft.util.ARGB;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.phys.EntityHitResult;
import net.voxelindustry.voidheart.client.util.GameClock;
import net.voxelindustry.voidheart.common.content.abomination.Abomination;
import net.voxelindustry.voidheart.common.content.abomination.AbominationContent;
import net.voxelindustry.voidheart.common.content.abomination.indwelling.IndwellingPayloads;
import net.voxelindustry.voidheart.common.content.abomination.indwelling.IndwellingRules;
import org.jspecify.annotations.Nullable;

import static net.voxelindustry.voidheart.VoidHeart.MODID;

/**
 * The client's side of indwelling: the view moves into the held creature and turns with the mouse, the movement keys are sent on to drive it, sneaking
 * lets go, and the hotbar shows what it can do. The attack key bites, the use key takes the selected slot's action, and the player's own body stands
 * still meanwhile, since the game only moves the player who is the camera.
 * <p>
 * The bar takes the vanilla hotbar's footprint, which the game leaves empty while the camera is not a player: a plate per action with its reagent's
 * icon, darkened from the top while it recovers, the selected one rimmed gold, the last slot the way back, and a thin rose bar of the creature's health
 * over it.
 */
public final class IndwellingClient
{
    private static final int SLOT_STEP = 20;
    private static final int PLATE     = 20;
    private static final int BAR_W     = 182;
    private static final int BAR_H     = 22;

    private static final int PLATE_BACK    = 0xE00B0810;
    private static final int PLATE_LINE    = 0xFF2A2038;
    private static final int PLATE_TOP     = 0xFF3A2E4A;
    private static final int SELECTED_RIM  = 0xFFC99A45;
    private static final int SELECTED_BACK = 0xE81A1424;
    private static final int RETURN_RIM    = 0xFF36C5B0;
    private static final int SOCKET_BACK   = 0x700B0810;
    private static final int SOCKET_LINE   = 0x902A2038;
    private static final int SPENT_VEIL    = 0xB00B0810;
    private static final int HEALTH_BACK   = 0xC00B0810;
    private static final int HEALTH_FILL   = 0xFFD4415E;
    private static final int HEALTH_LOST   = 0xFF6E2234;

    private static @Nullable Abomination body;
    /** A creature the server named before it reached this client, taken up once it does. */
    private static int                   pending = -1;
    private static boolean               sneakHeld;
    /** When each action recovers, in game time, and how long it took to. */
    private static final long[]          recovered = new long[IndwellingRules.Action.values().length];
    private static final int[]           recovery  = new int[IndwellingRules.Action.values().length];

    private IndwellingClient()
    {
    }

    public static void register()
    {
        ClientPlayNetworking.registerGlobalReceiver(IndwellingPayloads.Hold.TYPE, (payload, context) -> hold(payload.entity()));
        ClientPlayNetworking.registerGlobalReceiver(IndwellingPayloads.Spent.TYPE, (payload, context) ->
        {
            var level = context.client().level;
            if (level != null && payload.action() >= 0 && payload.action() < recovered.length)
            {
                recovered[payload.action()] = level.getGameTime() + payload.ticks();
                recovery[payload.action()] = payload.ticks();
            }
        });
        ClientPlayConnectionEvents.DISCONNECT.register((handler, client) -> end());
        ClientTickEvents.END_CLIENT_TICK.register(IndwellingClient::tick);
        HudElementRegistry.attachElementAfter(VanillaHudElements.HOTBAR, Identifier.fromNamespaceAndPath(MODID, "indwelling"), IndwellingClient::extractHud);
        Abomination.VIEW = new Abomination.View()
        {
            @Override
            public boolean sees(Abomination seen)
            {
                return seen == body;
            }

            @Override
            public float yRot(float partialTick)
            {
                var player = Minecraft.getInstance().player;
                return player == null ? 0 : player.getViewYRot(partialTick);
            }

            @Override
            public float xRot(float partialTick)
            {
                var player = Minecraft.getInstance().player;
                return player == null ? 0 : player.getViewXRot(partialTick);
            }
        };
    }

    /** Whether the player looks out of a creature, so their clicks act through it. */
    public static boolean active()
    {
        return body != null;
    }

    public static @Nullable Abomination body()
    {
        return body;
    }

    private static void hold(int entity)
    {
        if (entity < 0)
            end();
        else
        {
            pending = entity;
            take();
        }
    }

    private static void take()
    {
        var minecraft = Minecraft.getInstance();
        if (minecraft.level == null || !(minecraft.level.getEntity(pending) instanceof Abomination found))
            return;
        pending = -1;
        body = found;
        sneakHeld = true;
        minecraft.setCameraEntity(found);
    }

    private static void end()
    {
        body = null;
        pending = -1;
        java.util.Arrays.fill(recovered, 0);
        var minecraft = Minecraft.getInstance();
        if (minecraft.player != null && minecraft.getCameraEntity() != minecraft.player)
            minecraft.setCameraEntity(minecraft.player);
    }

    private static void tick(Minecraft minecraft)
    {
        if (pending >= 0)
            take();
        var held = body;
        if (held == null)
            return;
        var player = minecraft.player;
        if (player == null || held.isRemoved() || held.level() != player.level())
        {
            // Lost from this client's sight, it must not stay held on the server, still driven by the last keys sent
            if (player != null && ClientPlayNetworking.canSend(IndwellingPayloads.Act.TYPE))
                ClientPlayNetworking.send(new IndwellingPayloads.Act(IndwellingRules.RETURN_SLOT, -1));
            end();
            return;
        }
        if (minecraft.getCameraEntity() != held)
            minecraft.setCameraEntity(held);
        var keys = player.input.keyPresses;
        float forward = (keys.forward() ? 1 : 0) - (keys.backward() ? 1 : 0);
        float strafe = (keys.left() ? 1 : 0) - (keys.right() ? 1 : 0);
        boolean sprint = keys.sprint() || minecraft.options.keySprint.isDown();
        ClientPlayNetworking.send(new IndwellingPayloads.Drive(forward, strafe, keys.jump(), sprint, player.getYRot(), player.getXRot()));
        // A fresh press of sneak lets go, not one still held from before
        if (keys.shift() && !sneakHeld)
            ClientPlayNetworking.send(new IndwellingPayloads.Act(IndwellingRules.RETURN_SLOT, -1));
        sneakHeld = keys.shift();
    }

    /** Acts through the creature: the action in a hotbar slot, or a bite for {@link IndwellingPayloads.Act#ATTACK}, at what the crosshair is on. */
    public static void act(int slot)
    {
        var minecraft = Minecraft.getInstance();
        int target = minecraft.hitResult instanceof EntityHitResult hit ? hit.getEntity().getId() : -1;
        ClientPlayNetworking.send(new IndwellingPayloads.Act(slot, target));
    }

    private static void extractHud(GuiGraphicsExtractor graphics, DeltaTracker delta)
    {
        var held = body;
        var minecraft = Minecraft.getInstance();
        var player = minecraft.player;
        if (held == null || player == null || minecraft.level == null)
            return;
        int left = graphics.guiWidth() / 2 - BAR_W / 2;
        int top = graphics.guiHeight() - BAR_H;
        int selected = player.getInventory().getSelectedSlot();
        var bar = held.indwellingBar();
        double now = GameClock.exact(minecraft.level.getGameTime(), delta.getGameTimeDeltaPartialTick(false));

        for (int slot = 0; slot < 9; slot++)
        {
            int x = left + slot * SLOT_STEP + 1;
            var action = IndwellingRules.at(bar, slot);
            if (action == null)
            {
                plate(graphics, x, top + 1, slot == selected ? SELECTED_RIM : SOCKET_LINE, SOCKET_BACK);
                continue;
            }
            int rim = slot == selected ? SELECTED_RIM : action == IndwellingRules.Action.RETURN ? RETURN_RIM : PLATE_LINE;
            plate(graphics, x, top + 1, rim, slot == selected ? SELECTED_BACK : PLATE_BACK);
            graphics.item(new ItemStack(icon(action)), x + 2, top + 3);
            int length = recovery[action.ordinal()];
            float remaining = (float) (recovered[action.ordinal()] - now);
            if (length > 0 && remaining > 0)
            {
                int veil = Math.round(16 * Math.min(1, remaining / length));
                graphics.fill(x + 2, top + 3, x + PLATE - 2, top + 3 + veil, SPENT_VEIL);
            }
        }

        // Its health over the bar, emptying from the right
        int healthTop = top - 5;
        graphics.fill(left + 1, healthTop, left + BAR_W - 1, healthTop + 3, HEALTH_BACK);
        float share = held.getMaxHealth() <= 0 ? 0 : Math.clamp(held.getHealth() / held.getMaxHealth(), 0, 1);
        int width = Math.round((BAR_W - 4) * share);
        graphics.fill(left + 2, healthTop + 1, left + BAR_W - 2, healthTop + 2, HEALTH_LOST);
        graphics.fill(left + 2, healthTop + 1, left + 2 + width, healthTop + 2, HEALTH_FILL);
    }

    private static Item icon(IndwellingRules.Action action)
    {
        return switch (action)
        {
            case BITE -> AbominationContent.GHOUL_JAW;
            case RAM -> AbominationContent.KNURLED_HORN;
            case SPIT -> AbominationContent.ACRID_GLAND;
            case GATHER -> AbominationContent.CLUTCHING_HAND;
            case RETURN -> AbominationContent.INDWELLING_GANGLION;
        };
    }

    private static void plate(GuiGraphicsExtractor graphics, int x, int y, int rim, int back)
    {
        graphics.fill(x, y, x + PLATE - 1, y + PLATE, rim);
        graphics.fill(x + 1, y + 1, x + PLATE - 2, y + PLATE - 1, back);
        if (rim != SOCKET_LINE)
            graphics.fill(x + 1, y + 1, x + PLATE - 2, y + 2, rim == PLATE_LINE ? PLATE_TOP : ARGB.multiplyAlpha(rim, 0.6F));
    }
}
