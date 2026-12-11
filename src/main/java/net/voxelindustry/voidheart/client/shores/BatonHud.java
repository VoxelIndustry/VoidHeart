package net.voxelindustry.voidheart.client.shores;

import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayConnectionEvents;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayNetworking;
import net.fabricmc.fabric.api.client.rendering.v1.hud.HudElementRegistry;
import net.fabricmc.fabric.api.client.rendering.v1.hud.VanillaHudElements;
import net.minecraft.client.DeltaTracker;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.renderer.RenderPipelines;
import net.minecraft.client.resources.sounds.SimpleSoundInstance;
import net.minecraft.resources.Identifier;
import net.minecraft.util.ARGB;
import net.minecraft.util.Mth;
import net.voxelindustry.voidheart.common.content.shores.pilgrim.BatonBeat;
import net.voxelindustry.voidheart.common.content.shores.pilgrim.PrecentorsBaton;
import net.voxelindustry.voidheart.common.setup.VoidHeartSounds;
import org.jspecify.annotations.Nullable;

import java.util.HashMap;
import java.util.Map;

import static net.voxelindustry.voidheart.VoidHeart.MODID;

/**
 * The beat the Precentor's Baton keeps, as each client knows it from the carriers' blows: a faint ring of four arcs closing on the crosshair in first
 * person as the next beat nears, meeting it on the beat with a flash, fainter at the start of a chain and brighter the longer it runs; a soft tick on
 * each beat for the carrier; and how brightly a carrier's baton pulses on the beat, for {@code PrecentorsBatonWornRender}. Beats are timed from when this
 * client heard of the blow, as its clock trails the server's.
 */
public final class BatonHud
{
    public static final Identifier TEXTURE = Identifier.fromNamespaceAndPath(MODID, "textures/entity/shores/pilgrim/baton_beat.png");

    /** The sheet: a row of square cells, a ring in each from {@link #NEAREST} pixels across its middle out to {@link #FARTHEST}, then the flash. */
    public static final int CELL     = 20;
    public static final int NEAREST  = 4;
    public static final int FARTHEST = 9;
    public static final int FLASH_CELL = FARTHEST - NEAREST + 1;
    private static final int SHEET_W = CELL * (FLASH_CELL + 1);

    /** GUI pixels to each of the sheet's. */
    private static final int   SCALE    = 2;
    /** Ticks the ring takes to close on the beat, and the flash lasts after it. */
    private static final float APPROACH = 8;
    private static final float FLASH    = 4;
    /** How bright the ring shows with no chain and at the longest, as alpha out of 255. */
    private static final int   FAINT    = 70;
    private static final int   BRIGHT   = 200;
    private static final float TICK_VOLUME = 0.25F;
    private static final float TICK_PITCH  = 1.4F;

    /** Every carrier's beat by their entity, in this client's ticks. */
    private static final Map<Integer, BatonBeat.Keep> BEATS = new HashMap<>();
    private static @Nullable ClientLevel heardIn;
    private static long tickedAt = Long.MIN_VALUE;

    private BatonHud()
    {
    }

    public static void register()
    {
        ClientPlayNetworking.registerGlobalReceiver(PrecentorsBaton.Beat.TYPE, (payload, context) ->
        {
            var level = context.client().level;
            if (level == null)
                return;
            long now = level.getGameTime();
            BEATS.put(payload.entity(), new BatonBeat.Keep(now - payload.since(), payload.period(), payload.chain(), now, 0));
        });
        ClientPlayConnectionEvents.DISCONNECT.register((handler, client) -> BEATS.clear());
        ClientTickEvents.END_CLIENT_TICK.register(BatonHud::tick);
        HudElementRegistry.attachElementAfter(VanillaHudElements.CROSSHAIR, Identifier.fromNamespaceAndPath(MODID, "baton_beat"), BatonHud::extract);
    }

    /** A carrier's beat at a time, if it still runs. */
    public static BatonBeat.@Nullable Keep beat(int entity, long time)
    {
        var keep = BEATS.get(entity);
        return keep != null && keep.runs(time) ? keep : null;
    }

    /** How brightly a carrier's baton shows the beat, from 1 on it fading to 0 over the flash, or 0 with no beat kept. */
    public static float pulse(int entity, float partialTicks)
    {
        var level = Minecraft.getInstance().level;
        if (level == null)
            return 0;
        long time = level.getGameTime();
        var keep = beat(entity, time);
        if (keep == null)
            return 0;
        float since = time + partialTicks - (keep.nextBeat(time) - keep.period());
        return Mth.clamp(1 - since / FLASH, 0, 1);
    }

    private static void tick(Minecraft minecraft)
    {
        if (minecraft.level != heardIn)
        {
            BEATS.clear();
            heardIn = minecraft.level;
            tickedAt = Long.MIN_VALUE;
        }
        if (minecraft.level == null || minecraft.player == null)
            return;
        long time = minecraft.level.getGameTime();
        BEATS.values().removeIf(keep -> !keep.runs(time));
        var keep = BEATS.get(minecraft.player.getId());
        // The beat a blow fell on sounds with the blow
        if (keep != null && time != tickedAt && time > keep.blowAt() + BatonBeat.LATE && Math.floorMod(time - keep.start(), keep.period()) == 0)
        {
            tickedAt = time;
            minecraft.getSoundManager().play(SimpleSoundInstance.forUI(VoidHeartSounds.PRECENTORS_BATON_BEAT, TICK_PITCH, TICK_VOLUME));
        }
    }

    private static void extract(GuiGraphicsExtractor graphics, DeltaTracker delta)
    {
        var minecraft = Minecraft.getInstance();
        if (minecraft.player == null || minecraft.level == null || !minecraft.options.getCameraType().isFirstPerson())
            return;
        long time = minecraft.level.getGameTime();
        var keep = beat(minecraft.player.getId(), time);
        if (keep == null)
            return;
        float partialTicks = delta.getGameTimeDeltaPartialTick(false);
        float now = time + partialTicks;
        float until = keep.nextBeat(time) - now;
        float since = now - (keep.nextBeat(time) - keep.period());
        int bright = FAINT + (BRIGHT - FAINT) * keep.chain() / BatonBeat.LONGEST;
        int cell;
        float alpha;
        if (since < FLASH)
        {
            cell = FLASH_CELL;
            alpha = bright * (1 - since / FLASH);
        }
        else if (until <= APPROACH)
        {
            cell = Math.round((FARTHEST - NEAREST) * until / APPROACH);
            alpha = bright * (1 - until / APPROACH * 0.6F);
        }
        else
            return;
        int size = CELL * SCALE;
        int left = graphics.guiWidth() / 2 - size / 2;
        int top = graphics.guiHeight() / 2 - size / 2;
        graphics.blit(RenderPipelines.GUI_TEXTURED, TEXTURE, left, top, cell * CELL, 0, size, size, CELL, CELL, SHEET_W, CELL,
                ARGB.color((int) alpha, 0xFFFFFF));
    }
}
