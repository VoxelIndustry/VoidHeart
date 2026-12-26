package net.voxelindustry.voidheart.client.screen;

import net.fabricmc.fabric.api.client.networking.v1.ClientPlayNetworking;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.CommonComponents;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.ItemStack;
import net.voxelindustry.voidheart.client.screen.ResearchScreen.Bounds;
import net.voxelindustry.voidheart.common.content.palatine.reliquary.ReliquaryPayloads;

import java.util.List;

/**
 * What a reliquary of the halls holds out to whoever set a shard in it, blueprints and bundles, of which they take one.
 */
public class ReliquaryScreen extends OfferScreen
{
    private final BlockPos                      at;
    private final List<ReliquaryPayloads.Shown> gifts;

    public ReliquaryScreen(BlockPos at, List<ReliquaryPayloads.Shown> gifts)
    {
        super(Component.translatable("voidheart.reliquary.screen.title"), Component.translatable("voidheart.reliquary.screen.whisper"), gifts.size());
        this.at = at;
        this.gifts = List.copyOf(gifts);
    }

    public static void receive(ReliquaryPayloads.Offer offer)
    {
        Minecraft.getInstance().gui.setScreen(new ReliquaryScreen(offer.at(), offer.gifts()));
    }

    @Override
    protected void keep(int index)
    {
        ClientPlayNetworking.send(new ReliquaryPayloads.Take(at, index));
    }

    @Override
    protected void extractOffer(GuiGraphicsExtractor graphics, Bounds plate, int index, boolean chosen)
    {
        var gift = gifts.get(index);
        if (gift.design().isPresent())
        {
            extractDesign(graphics, plate, gift.design().get(), chosen, false);
            return;
        }
        extractBundle(graphics, plate, Component.translatable(gift.bundle()), gift.items(), chosen);
    }

    @Override
    protected Component keepLabel(int index)
    {
        return Component.translatable("voidheart.reliquary.screen.take");
    }

    @Override
    protected Component nameOf(int index)
    {
        var gift = gifts.get(index);
        return gift.design().map(OfferScreen::nameOf).orElseGet(() -> Component.translatable(gift.bundle()));
    }

    @Override
    protected Component toldOf(int index)
    {
        var gift = gifts.get(index);
        return gift.design().map(OfferScreen::loreOf).orElseGet(() -> CommonComponents.joinForNarration(gift.items().stream().map(ItemStack::getHoverName).toArray(Component[]::new)));
    }

    @Override
    protected int needs(int index, int plateWidth)
    {
        var gift = gifts.get(index);
        return gift.design().map(design -> designNeeds(design, plateWidth)).orElseGet(() -> bundleNeeds(nameOf(index), gift.items(), plateWidth));
    }

    @Override
    protected int lightOf(int index)
    {
        return gifts.get(index).design().map(design -> ConstellationLook.of(design.constellation()).lightRgb()).orElseGet(() -> super.lightOf(index));
    }

    /** What is told of a blueprint or held in a bundle, where its plate has no room for all of it. */
    @Override
    protected List<Component> hints(Bounds plate, int index, int mouseX, int mouseY)
    {
        var gift = gifts.get(index);
        if (gift.design().isEmpty())
            return bundleHints(plate, nameOf(index), gift.items());
        return isCut(plate, gift.design().get()) ? List.of(loreOf(gift.design().get())) : List.of();
    }

    public List<ReliquaryPayloads.Shown> gifts()
    {
        return gifts;
    }
}
