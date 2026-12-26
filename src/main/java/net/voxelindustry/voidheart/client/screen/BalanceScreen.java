package net.voxelindustry.voidheart.client.screen;

import net.fabricmc.fabric.api.client.networking.v1.ClientPlayNetworking;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.CommonComponents;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.ItemStack;
import net.voxelindustry.voidheart.client.screen.ResearchScreen.Bounds;
import net.voxelindustry.voidheart.common.content.palatine.balance.BalancePayloads;
import net.voxelindustry.voidheart.common.content.palatine.mask.KeeperMaskItem;
import net.voxelindustry.voidheart.common.content.palatine.reliquary.ReliquaryPayloads;
import org.jspecify.annotations.Nullable;

import java.util.List;

/** What a balance of the halls offers in place of what was laid in its other pan, other masks or bundles, of which one is taken. */
public class BalanceScreen extends OfferScreen
{
    private final BlockPos                      socket;
    private final List<ReliquaryPayloads.Shown> offers;

    public BalanceScreen(BlockPos socket, List<ReliquaryPayloads.Shown> offers)
    {
        super(Component.translatable("voidheart.balance.screen.title"), Component.translatable("voidheart.balance.screen.whisper"), offers.size());
        this.socket = socket;
        this.offers = List.copyOf(offers);
    }

    public static void receive(BalancePayloads.Offer offer)
    {
        Minecraft.getInstance().gui.setScreen(new BalanceScreen(offer.socket(), offer.offers()));
    }

    @Override
    protected void keep(int index)
    {
        ClientPlayNetworking.send(new BalancePayloads.Take(socket, index));
    }

    private @Nullable KeeperMaskItem mask(int index)
    {
        var items = offers.get(index).items();
        return !items.isEmpty() && items.getFirst().getItem() instanceof KeeperMaskItem mask ? mask : null;
    }

    @Override
    protected void extractOffer(GuiGraphicsExtractor graphics, Bounds plate, int index, boolean chosen)
    {
        var offer = offers.get(index);
        var mask = mask(index);
        if (mask == null)
        {
            extractBundle(graphics, plate, Component.translatable(offer.bundle()), offer.items(), chosen);
            return;
        }
        int y = extractHead(graphics, plate, offer.items().getFirst(), Component.translatable(offer.bundle()), chosen);
        extractText(graphics, lore(mask), plate.x() + PAD, y, plate.width() - PAD * 2, plate.y() + plate.height() - PAD / 2);
    }

    @Override
    protected Component keepLabel(int index)
    {
        return Component.translatable("voidheart.balance.screen.take");
    }

    private static Component lore(KeeperMaskItem mask)
    {
        return Component.translatable("voidheart." + mask.mask().id() + ".lore");
    }

    @Override
    protected Component nameOf(int index)
    {
        return Component.translatable(offers.get(index).bundle());
    }

    @Override
    protected Component toldOf(int index)
    {
        var mask = mask(index);
        return mask == null ? CommonComponents.joinForNarration(offers.get(index).items().stream().map(ItemStack::getHoverName).toArray(Component[]::new))
                : CommonComponents.joinForNarration(lore(mask), hint(index));
    }

    @Override
    protected int needs(int index, int plateWidth)
    {
        var mask = mask(index);
        return mask == null ? bundleNeeds(nameOf(index), offers.get(index).items(), plateWidth) : textNeeds(nameOf(index), lore(mask), plateWidth);
    }

    /** What a mask does, too long for its plate. */
    @Override
    protected @Nullable Component hint(int index)
    {
        var mask = mask(index);
        return mask == null ? null : Component.translatable("voidheart." + mask.mask().id() + ".use");
    }

    @Override
    protected List<Component> hints(Bounds plate, int index, int mouseX, int mouseY)
    {
        var mask = mask(index);
        return mask == null ? bundleHints(plate, nameOf(index), offers.get(index).items()) : textHints(plate, index, lore(mask));
    }

    public List<ReliquaryPayloads.Shown> offers()
    {
        return offers;
    }
}
