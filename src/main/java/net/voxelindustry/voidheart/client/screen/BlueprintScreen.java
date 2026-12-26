package net.voxelindustry.voidheart.client.screen;

import net.fabricmc.fabric.api.client.networking.v1.ClientPlayNetworking;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.network.chat.CommonComponents;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import net.minecraft.world.InteractionHand;
import net.voxelindustry.voidheart.client.screen.ResearchScreen.Bounds;
import net.voxelindustry.voidheart.common.content.blight.BlueprintPayloads;

import org.jspecify.annotations.Nullable;

import java.util.ArrayList;
import java.util.List;

/**
 * The designs an unfolded blessed contraption shows, of which one is kept.
 */
public class BlueprintScreen extends OfferScreen
{
    private final InteractionHand                hand;
    private final List<BlueprintPayloads.Design> designs;
    private final @Nullable Identifier           favoured;

    public BlueprintScreen(InteractionHand hand, List<BlueprintPayloads.Design> designs, @Nullable Identifier favoured)
    {
        super(Component.translatable("voidheart.blueprint.screen.title"), Component.translatable("voidheart.blueprint.screen.whisper"), designs.size());
        this.hand = hand;
        this.designs = List.copyOf(designs);
        this.favoured = favoured;
    }

    public static void receive(BlueprintPayloads.Offer offer)
    {
        Minecraft.getInstance().gui.setScreen(new BlueprintScreen(offer.hand(), offer.designs(), offer.favoured().orElse(null)));
    }

    @Override
    protected void keep(int index)
    {
        ClientPlayNetworking.send(new BlueprintPayloads.Choose(hand, designs.get(index).blueprint()));
    }

    @Override
    protected Component keepLabel(int index)
    {
        return Component.translatable("voidheart.blueprint.screen.choose", nameOf(index));
    }

    @Override
    protected Component nameOf(int index)
    {
        return nameOf(designs.get(index));
    }

    @Override
    protected Component toldOf(int index)
    {
        var told = new ArrayList<Component>(List.of(loreOf(designs.get(index)), reveals(index)));
        if (favours(index))
            told.add(favour(index));
        return CommonComponents.joinForNarration(told.toArray(Component[]::new));
    }

    private Component reveals(int index)
    {
        return Component.translatable("voidheart.blueprint.screen.reveals", Component.translatable(designs.get(index).constellation().nameKey()));
    }

    private boolean favours(int index)
    {
        return designs.get(index).blueprint().equals(favoured);
    }

    private Component favour(int index)
    {
        return Component.translatable("voidheart.blessed_contraption.favours", nameOf(index));
    }

    @Override
    protected int needs(int index, int plateWidth)
    {
        return designNeeds(designs.get(index), plateWidth);
    }

    @Override
    protected boolean mayLie()
    {
        return true;
    }

    @Override
    protected boolean hinged()
    {
        return true;
    }

    @Override
    protected int lightOf(int index)
    {
        return ConstellationLook.of(designs.get(index).constellation()).lightRgb();
    }

    /** What the plate has no room for, what the contraption favours over its mark and what keeping it brings over its constellation. */
    @Override
    protected List<Component> hints(Bounds plate, int index, int mouseX, int mouseY)
    {
        var hints = new ArrayList<Component>();
        if (isCut(plate, designs.get(index)))
            hints.add(loreOf(designs.get(index)));
        // The keyboard can't rest on the mark alone, so it is told as soon as it is on the plate
        if (favours(index) && (minecraft.getLastInputType().isKeyboard() || markOf(plate).contains(mouseX, mouseY)))
            hints.add(favour(index));
        if (signOf(plate, designs.get(index)).contains(mouseX, mouseY))
            hints.add(reveals(index));
        return hints;
    }

    @Override
    protected void extractOffer(GuiGraphicsExtractor graphics, Bounds plate, int index, boolean chosen)
    {
        extractDesign(graphics, plate, designs.get(index), chosen, favours(index));
    }

    public int designCount()
    {
        return designs.size();
    }

    /** Whether a design's plate leaves out some of what is told of it, for game tests. */
    public boolean isCut(int index)
    {
        return isCut(plateBounds(index), designs.get(index));
    }

    public Identifier designAt(int index)
    {
        return designs.get(index).blueprint();
    }
}
