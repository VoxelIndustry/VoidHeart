package net.voxelindustry.voidheart.client.screen;

import net.fabricmc.fabric.api.client.networking.v1.ClientPlayNetworking;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.chat.CommonComponents;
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
        super(Component.translatable("voidheart.palatine_boss.screen.title"), Component.translatable("voidheart.palatine_boss.screen.whisper"), weapons.size());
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
        extractText(graphics, told(index), plate.x() + PAD, y, plate.width() - PAD * 2, plate.y() + plate.height() - PAD / 2);
    }

    @Override
    protected Component keepLabel(int index)
    {
        return Component.translatable("voidheart.palatine_boss.screen.take");
    }

    @Override
    protected Component nameOf(int index)
    {
        return weapons.get(index).getHoverName();
    }

    @Override
    protected Component toldOf(int index)
    {
        return CommonComponents.joinForNarration(told(index), hint(index));
    }

    private Component told(int index)
    {
        return Component.translatable("voidheart.palatine_boss.offer." + id(weapons.get(index)));
    }

    @Override
    protected int needs(int index, int plateWidth)
    {
        return textNeeds(nameOf(index), told(index), plateWidth);
    }

    /** What its art does, too long for its plate. */
    @Override
    protected Component hint(int index)
    {
        return Component.translatable("voidheart." + id(weapons.get(index)) + ".art");
    }

    @Override
    protected List<Component> hints(Bounds plate, int index, int mouseX, int mouseY)
    {
        return textHints(plate, index, told(index));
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
