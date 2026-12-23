package net.voxelindustry.voidheart.client.screen;

import net.fabricmc.fabric.api.client.networking.v1.ClientPlayNetworking;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import net.minecraft.world.InteractionHand;
import net.voxelindustry.voidheart.client.screen.ResearchScreen.Bounds;
import net.voxelindustry.voidheart.common.content.blight.BlueprintPayloads;

import java.util.List;

/**
 * The designs an unfolded blessed contraption shows, of which one is kept.
 */
public class BlueprintScreen extends OfferScreen
{
    private final InteractionHand                hand;
    private final List<BlueprintPayloads.Design> designs;

    public BlueprintScreen(InteractionHand hand, List<BlueprintPayloads.Design> designs)
    {
        super(Component.translatable("voidheart.blueprint.screen.title"), Component.translatable("voidheart.blueprint.screen.whisper"),
                Component.translatable("voidheart.blueprint.screen.choose"), designs.size());
        this.hand = hand;
        this.designs = List.copyOf(designs);
    }

    public static void receive(BlueprintPayloads.Offer offer)
    {
        Minecraft.getInstance().gui.setScreen(new BlueprintScreen(offer.hand(), offer.designs()));
    }

    @Override
    protected void keep(int index)
    {
        ClientPlayNetworking.send(new BlueprintPayloads.Choose(hand, designs.get(index).blueprint()));
    }

    @Override
    protected void extractOffer(GuiGraphicsExtractor graphics, Bounds plate, int index, boolean chosen)
    {
        extractDesign(graphics, plate, designs.get(index), chosen, true);
    }

    public int designCount()
    {
        return designs.size();
    }

    public Identifier designAt(int index)
    {
        return designs.get(index).blueprint();
    }
}
