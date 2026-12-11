package net.voxelindustry.voidheart.client.screen;

import com.mojang.blaze3d.platform.InputConstants;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.fabricmc.fabric.api.client.keymapping.v1.KeyMappingHelper;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayNetworking;
import net.minecraft.client.KeyMapping;
import net.minecraft.client.Minecraft;
import net.voxelindustry.voidheart.common.content.hoard.HoardBagItem;
import net.voxelindustry.voidheart.common.content.hoard.HoardPayloads;

import static net.voxelindustry.voidheart.VoidHeart.MODID;

/**
 * The bag key: opens the hoard of a player wearing a Hoard Bag in its slot, from anywhere.
 */
public final class HoardBagKey
{
    public static final KeyMapping OPEN = new KeyMapping("key." + MODID + ".hoard_bag", InputConstants.Type.KEYBOARD, InputConstants.KEY_B, ReadKey.CATEGORY);

    private HoardBagKey()
    {
    }

    public static void register()
    {
        KeyMappingHelper.registerKeyMapping(OPEN);
        ClientTickEvents.END_CLIENT_TICK.register(HoardBagKey::tick);
    }

    private static void tick(Minecraft minecraft)
    {
        while (OPEN.consumeClick())
        {
            if (minecraft.player != null && HoardBagItem.wearing(minecraft.player))
                ClientPlayNetworking.send(new HoardPayloads.OpenBag());
        }
    }
}
