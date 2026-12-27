package net.voxelindustry.voidheart.client.scorpion;

import com.mojang.blaze3d.platform.InputConstants;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.fabricmc.fabric.api.client.keymapping.v1.KeyMappingHelper;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayConnectionEvents;
import net.fabricmc.fabric.api.client.rendering.v1.hud.HudElementRegistry;
import net.fabricmc.fabric.api.client.rendering.v1.hud.VanillaHudElements;
import net.minecraft.client.DeltaTracker;
import net.minecraft.client.KeyMapping;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.resources.sounds.SimpleSoundInstance;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import net.minecraft.sounds.SoundEvents;
import net.voxelindustry.voidheart.client.screen.ReadKey;
import net.voxelindustry.voidheart.common.content.mob.VoidFireBeam;
import net.voxelindustry.voidheart.common.content.scorpion.KernacianScorpion;
import net.voxelindustry.voidheart.common.content.scorpion.ScorpionPayloads;
import org.jspecify.annotations.Nullable;

import static net.voxelindustry.voidheart.VoidHeart.MODID;
import static net.voxelindustry.voidheart.common.content.scorpion.ScorpionBalance.*;

/**
 * A rider's hands on a scorpion's controls: aboard, the attack and use keys work its weapons rather than what the rider holds, until they take their hands
 * off to fight with their own and back. A lone driver plants it to take the tail. Under the crosshair, a line each for the sting and the lance fills as they
 * recover, for whoever has the tail.
 */
public final class ScorpionHands
{
    private static final KeyMapping HANDS = key("scorpion_hands", InputConstants.KEY_V), PLANT = key("scorpion_plant", InputConstants.KEY_R);

    /** How long after boarding the rider is told the keys, once vanilla's own line on getting down has gone. */
    private static final int TOLD_AFTER = 70, TOLD_MORE = TOLD_AFTER + 65;
    private static final int MARK_WIDTH = 15, MARK_DOWN = 10;
    private static final int STING_COLOR = 0xD0CBD0D5, LANCE_COLOR = 0xD0A56BFF, MARK_BACK = 0x60000000;

    private static @Nullable KernacianScorpion aboard;
    private static int     ticks;
    private static boolean own, waits, toldDriver, toldGunner, tellsMore;
    private static boolean clickedAttack, clickedUse, sentAttack, sentUse;

    private ScorpionHands()
    {
    }

    private static KeyMapping key(String name, int code)
    {
        return new KeyMapping("key." + MODID + "." + name, InputConstants.Type.KEYBOARD, code, ReadKey.CATEGORY);
    }

    public static void register()
    {
        KeyMappingHelper.registerKeyMapping(HANDS);
        KeyMappingHelper.registerKeyMapping(PLANT);
        ClientPlayConnectionEvents.DISCONNECT.register((handler, client) -> toldDriver = toldGunner = false);
        ClientTickEvents.END_CLIENT_TICK.register(ScorpionHands::tick);
        HudElementRegistry.attachElementAfter(VanillaHudElements.CROSSHAIR, Identifier.fromNamespaceAndPath(MODID, "scorpion_tail"), ScorpionHands::extract);
    }

    /** Whether the player's hands are on the controls, and so work nothing of their own. */
    public static boolean onControls()
    {
        var player = Minecraft.getInstance().player;
        return !own && player != null && player.getVehicle() instanceof KernacianScorpion;
    }

    /** A click too short to be seen held down at the end of the tick. */
    public static void clicked(boolean use)
    {
        if (use)
            clickedUse = true;
        else
            clickedAttack = true;
    }

    private static void tick(Minecraft minecraft)
    {
        var player = minecraft.player;
        var scorpion = player != null && player.getVehicle() instanceof KernacianScorpion ridden ? ridden : null;
        if (scorpion != aboard)
        {
            aboard = scorpion;
            ticks = 0;
            own = clickedAttack = clickedUse = sentAttack = sentUse = false;
            // The click it was boarded with isn't one for its weapons
            waits = true;
        }
        if (scorpion == null)
        {
            // Pressed on foot, they do nothing once aboard
            while (HANDS.consumeClick() || PLANT.consumeClick())
                ;
            return;
        }
        ticks++;
        boolean gunner = scorpion.getFirstPassenger() != player;
        while (HANDS.consumeClick())
        {
            own = !own;
            waits = true;
            player.sendOverlayMessage(Component.translatable("voidheart.kernacian_scorpion." + (own ? "hands_off" : "hands_on")));
        }
        while (PLANT.consumeClick())
            if (!gunner && scorpion.getPassengers().size() == 1)
                ScorpionPayloads.toServer.accept(new ScorpionPayloads.Plant(!scorpion.planted()));
        tell(minecraft, gunner);

        boolean free = minecraft.gui.screen() == null;
        boolean attack = free && (minecraft.options.keyAttack.isDown() || clickedAttack), use = free && (minecraft.options.keyUse.isDown() || clickedUse);
        clickedAttack = clickedUse = false;
        if (waits && !attack && !use)
            waits = false;
        if (own || waits)
            attack = use = false;
        if (attack == sentAttack && use == sentUse)
            return;
        if (attack && !sentAttack && lacks(scorpion, player == scorpion.tailHolder() ? STING_COST : PINCER_COST)
                || use && !sentUse && player == scorpion.tailHolder() && lacks(scorpion, LANCE_COST))
            minecraft.getSoundManager().play(SimpleSoundInstance.forUI(SoundEvents.DISPENSER_FAIL, 0.8F));
        sentAttack = attack;
        sentUse = use;
        ScorpionPayloads.toServer.accept(new ScorpionPayloads.Keys(attack, use));
    }

    private static boolean lacks(KernacianScorpion scorpion, int cost)
    {
        return scorpion.charge() < cost;
    }

    /** Tells the keys of a seat the first time it is taken after joining a world. */
    private static void tell(Minecraft minecraft, boolean gunner)
    {
        // A driver's keys don't fit on one line
        if (ticks == TOLD_MORE && !gunner && tellsMore)
        {
            tellsMore = false;
            minecraft.player.sendOverlayMessage(Component.translatable("voidheart.kernacian_scorpion.driver_more", minecraft.options.keyUse.getTranslatedKeyMessage(),
                    minecraft.options.keyAttack.getTranslatedKeyMessage(), PLANT.getTranslatedKeyMessage()));
        }
        if (ticks != TOLD_AFTER || (gunner ? toldGunner : toldDriver))
            return;
        tellsMore = !gunner;
        if (gunner)
            toldGunner = true;
        else
            toldDriver = true;
        var options = minecraft.options;
        minecraft.player.sendOverlayMessage(gunner
                ? Component.translatable("voidheart.kernacian_scorpion.gunner", options.keyAttack.getTranslatedKeyMessage(), options.keyUse.getTranslatedKeyMessage(),
                        HANDS.getTranslatedKeyMessage())
                : Component.translatable("voidheart.kernacian_scorpion.driver", options.keyAttack.getTranslatedKeyMessage(), options.keyUse.getTranslatedKeyMessage(),
                        HANDS.getTranslatedKeyMessage()));
    }

    private static void extract(GuiGraphicsExtractor graphics, DeltaTracker delta)
    {
        var minecraft = Minecraft.getInstance();
        if (aboard == null || own || minecraft.player == null || aboard.tailHolder() != minecraft.player || !minecraft.options.getCameraType().isFirstPerson())
            return;
        float partialTicks = delta.getGameTimeDeltaPartialTick(false);
        int left = (graphics.guiWidth() - MARK_WIDTH) / 2, top = graphics.guiHeight() / 2 + MARK_DOWN;
        mark(graphics, left, top, aboard.stingRest(), STING_EVERY, partialTicks, STING_COLOR);
        mark(graphics, left, top + 3, aboard.lanceRest(), LANCE_REST + VoidFireBeam.FIRE_TICKS, partialTicks, LANCE_COLOR);
    }

    private static void mark(GuiGraphicsExtractor graphics, int left, int top, int rest, int whole, float partialTicks, int color)
    {
        if (rest <= 0)
            return;
        graphics.fill(left, top, left + MARK_WIDTH, top + 1, MARK_BACK);
        graphics.fill(left, top, left + Math.round(MARK_WIDTH * (1 - Math.max(0, rest - partialTicks) / whole)), top + 1, color);
    }
}
