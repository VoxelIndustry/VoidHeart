package net.voxelindustry.voidheart.client.body;

import com.mojang.blaze3d.platform.InputConstants;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.fabricmc.fabric.api.client.keymapping.v1.KeyMappingHelper;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayNetworking;
import net.minecraft.client.KeyMapping;
import net.minecraft.client.Minecraft;
import net.voxelindustry.voidheart.client.screen.BodyRingScreen;
import net.voxelindustry.voidheart.client.screen.ReadKey;
import net.voxelindustry.voidheart.common.content.body.Body;
import net.voxelindustry.voidheart.common.content.body.BodyAct;
import net.voxelindustry.voidheart.common.content.body.BodyPayloads;
import org.jspecify.annotations.Nullable;

import static net.voxelindustry.voidheart.VoidHeart.MODID;

/** The one key of an extended body: tapped, it does what it last did; held, it opens the ring of all it can do. */
public final class BodyKey
{
    public static final KeyMapping KEY = new KeyMapping("key." + MODID + ".body", InputConstants.Type.KEYBOARD, InputConstants.KEY_Z, ReadKey.CATEGORY);

    private static final KeyHold HOLD = new KeyHold();

    private static @Nullable BodyAct last;

    private BodyKey()
    {
    }

    public static void register()
    {
        KeyMappingHelper.registerKeyMapping(KEY);
        ClientTickEvents.END_CLIENT_TICK.register(BodyKey::tick);
    }

    private static void tick(Minecraft minecraft)
    {
        boolean pressed = false;
        while (KEY.consumeClick())
            pressed = true;
        var player = minecraft.player;
        if (player == null || minecraft.gui.screen() != null || player.isSpectator())
        {
            HOLD.forget();
            return;
        }
        var press = HOLD.tick(pressed, KEY.isDown());
        if (press == KeyHold.Press.NONE)
            return;
        var acts = BodyAct.offeredBy(Body.of(player));
        if (acts.isEmpty())
            return;
        if (press == KeyHold.Press.HELD)
            minecraft.gui.setScreen(new BodyRingScreen(acts));
        else
            ask(last != null && acts.contains(last) ? last : acts.getFirst());
    }

    public static void ask(BodyAct act)
    {
        last = act;
        ClientPlayNetworking.send(new BodyPayloads.Act(act));
    }

    /** What a tap does now, if anything was ever asked. */
    public static @Nullable BodyAct last()
    {
        return last;
    }
}
