package net.voxelindustry.voidheart.client.screen;

import net.fabricmc.fabric.api.client.networking.v1.ClientPlayNetworking;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.ItemStack;
import net.voxelindustry.voidheart.client.screen.ResearchScreen.Bounds;
import net.voxelindustry.voidheart.common.content.palatine.boss.BossPayloads;

import java.util.List;

/** The weapons what is left of one of the halls' bosses holds out to a fighter, of which they take one. */
public class WarpBlightScreen extends OfferScreen
{
    private final int             remnant;
    private final List<ItemStack> weapons;

    public WarpBlightScreen(int remnant, List<ItemStack> weapons)
    {
        super(Component.translatable("voidheart.palatine_boss.screen.title"), Component.translatable("voidheart.palatine_boss.screen.whisper"),
                Component.translatable("voidheart.palatine_boss.screen.take"), weapons.size());
        this.remnant = remnant;
        this.weapons = List.copyOf(weapons);
    }

    public static void receive(BossPayloads.Offer offer)
    {
        Minecraft.getInstance().gui.setScreen(new WarpBlightScreen(offer.remnant(), offer.weapons()));
    }

    @Override
    protected void keep(int index)
    {
        ClientPlayNetworking.send(new BossPayloads.Take(remnant, weapons.get(index).getItem()));
    }

    @Override
    protected void extractOffer(GuiGraphicsExtractor graphics, Bounds plate, int index, boolean chosen)
    {
        var weapon = weapons.get(index);
        int y = extractHead(graphics, plate, weapon, weapon.getHoverName(), chosen);
        for (var line : font.split(Component.translatable("voidheart.palatine_boss.offer." + id(weapon)), plate.width() - PAD * 2))
        {
            if (y + font.lineHeight > plate.y() + plate.height() - 3)
                break;
            graphics.text(font, line, plate.x() + PAD, y, ResearchScreen.TEXT_COLOR);
            y += font.lineHeight + 1;
        }
    }

    /** What its art does, too long for its plate. */
    @Override
    protected Component hint(int index)
    {
        return Component.translatable("voidheart." + id(weapons.get(index)) + ".art");
    }

    private static String id(ItemStack weapon)
    {
        return BuiltInRegistries.ITEM.getKey(weapon.getItem()).getPath();
    }

    public List<ItemStack> weapons()
    {
        return weapons;
    }
}
