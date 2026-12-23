package net.voxelindustry.voidheart.client.screen;

import net.fabricmc.fabric.api.client.networking.v1.ClientPlayNetworking;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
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
        super(Component.translatable("voidheart.reliquary.screen.title"), Component.translatable("voidheart.reliquary.screen.whisper"),
                Component.translatable("voidheart.reliquary.screen.take"), gifts.size());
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

    public List<ReliquaryPayloads.Shown> gifts()
    {
        return gifts;
    }
}
