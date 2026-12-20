package net.voxelindustry.voidheart.compat.jade;

import net.minecraft.ChatFormatting;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.ComponentSerialization;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.resources.Identifier;
import net.minecraft.world.item.ItemStack;
import net.voxelindustry.voidheart.VoidHeart;
import net.voxelindustry.voidheart.common.content.beam.BeamComposition;
import net.voxelindustry.voidheart.common.content.beam.FormationError;
import net.voxelindustry.voidheart.common.content.shatterforge.ForgeFaultText;
import net.voxelindustry.voidheart.common.content.shatterforge.ForgeOverclock;
import net.voxelindustry.voidheart.common.content.shatterforge.ShatterForgeTile;
import snownee.jade.api.BlockAccessor;
import snownee.jade.api.IBlockComponentProvider;
import snownee.jade.api.ITooltip;
import snownee.jade.api.StreamServerDataProvider;
import snownee.jade.api.config.IPluginConfig;
import snownee.jade.api.ui.JadeUI;

import java.util.List;
import java.util.Map;
import java.util.Optional;

public class ShatterForgeProvider implements StreamServerDataProvider<BlockAccessor, ShatterForgeProvider.Data>
{
    private static final Identifier SHATTER_FORGE = Identifier.fromNamespaceAndPath(VoidHeart.MODID, "shatter_forge");

    @Override
    public Identifier getUid()
    {
        return SHATTER_FORGE;
    }

    @Override
    public Data streamData(BlockAccessor accessor)
    {
        if (accessor.getBlockEntity() instanceof ShatterForgeTile forge)
        {
            var crafting = forge.getRecipeState() != null;
            var fault = forge.getFormationFault();

            return new Data(crafting ? forge.getRecipeState().getInputs(ItemStack.class).stream().map(ingredient -> ingredient.getRaw()).toList() : List.of(),
                    crafting ? forge.getRecipeState().completionDelta() : -1F,
                    crafting ? forge.getRecipeState().getOutput(ItemStack.class, 0) : ItemStack.EMPTY,
                    forge.getBeamComposition(),
                    new BeamComposition(crafting ? forge.getRequiredAspects() : Map.of(), 0),
                    Optional.ofNullable(fault).map(placed -> ForgeFaultText.message(placed, forge.tier().frame())),
                    forge.isOutputBlocking() ? STALL_OUTPUT : forge.hasNoRecipe() ? STALL_NO_RECIPE : STALL_NONE,
                    forge.getOverclock(),
                    crafting && forge.isPowerStarved());
        }
        return null;
    }

    @Override
    public StreamCodec<RegistryFriendlyByteBuf, Data> streamCodec()
    {
        return Data.STREAM_CODEC;
    }

    /**
     * While the forge is short of essence, each aspect its collectors and their relays can't gather enough of.
     */
    static void appendUnreached(ITooltip tooltip, ShatterForgeTile forge)
    {
        if (forge.getFormationError() != FormationError.NOT_ENOUGH_ESSENCE)
            return;
        for (var aspect : forge.getUnreachedAspects())
            tooltip.add(Component.translatable("voidheart.jade.shatter_forge.unreached", aspect.named()).withStyle(ChatFormatting.RED));
    }

    private static final int STALL_NONE      = 0;
    private static final int STALL_OUTPUT    = 1;
    private static final int STALL_NO_RECIPE = 2;

    /**
     * A negative progress means the forge is not crafting. The stall says why an idle forge doesn't start where no formation error does.
     *
     * @param inputs  the craft's ingredients, one to a pillar
     * @param starved whether the craft waits on void energy it can't draw
     */
    public record Data(List<ItemStack> inputs, float progress, ItemStack output, BeamComposition beam, BeamComposition required, Optional<Component> error,
                       int stall, int overclock, boolean starved)
    {
        public static final StreamCodec<RegistryFriendlyByteBuf, Data> STREAM_CODEC = StreamCodec.composite(
                ItemStack.OPTIONAL_STREAM_CODEC.apply(ByteBufCodecs.list()), Data::inputs,
                ByteBufCodecs.FLOAT, Data::progress,
                ItemStack.OPTIONAL_STREAM_CODEC, Data::output,
                BeamComposition.STREAM_CODEC, Data::beam,
                BeamComposition.STREAM_CODEC, Data::required,
                ComponentSerialization.OPTIONAL_STREAM_CODEC, Data::error,
                ByteBufCodecs.VAR_INT, Data::stall,
                ByteBufCodecs.VAR_INT, Data::overclock,
                ByteBufCodecs.BOOL, Data::starved,
                Data::new);

        public boolean crafting()
        {
            return progress >= 0;
        }
    }

    public static class Client implements IBlockComponentProvider
    {
        private final ShatterForgeProvider provider;

        public Client(ShatterForgeProvider provider)
        {
            this.provider = provider;
        }

        @Override
        public void appendTooltip(
                ITooltip tooltip,
                BlockAccessor accessor,
                IPluginConfig config
        )
        {
            provider.decodeFromData(accessor).ifPresent(data ->
            {
                if (data.crafting())
                {
                    for (var input : data.inputs())
                        tooltip.append(JadeUI.item(input));
                    tooltip.append(JadeUI.progressArrow(data.progress()));
                    tooltip.append(JadeUI.item(data.output()));
                    if (data.starved())
                        tooltip.add(Component.translatable("voidheart.jade.shatter_forge.starved").withStyle(ChatFormatting.YELLOW));
                }
                else if (data.stall() == STALL_OUTPUT)
                    tooltip.add(Component.translatable("voidheart.jade.shatter_forge.output_full").withStyle(ChatFormatting.YELLOW));
                else if (data.error().isPresent())
                {
                    tooltip.add(data.error().get().copy().withStyle(ChatFormatting.RED));
                    if (accessor.getBlockEntity() instanceof ShatterForgeTile forge)
                        appendUnreached(tooltip, forge);
                }
                else if (data.stall() == STALL_NO_RECIPE)
                    tooltip.add(Component.translatable("voidheart.jade.shatter_forge.no_recipe").withStyle(ChatFormatting.RED));

                if (data.crafting())
                    appendRequirements(tooltip, data);
                else
                    appendBeam(tooltip, data.beam());

                if (data.overclock() > 0)
                    tooltip.add(Component.translatable("voidheart.shatter_forge.overclock", ForgeOverclock.percent(data.overclock())).withStyle(ChatFormatting.GOLD));
            });
        }

        private static void appendBeam(ITooltip tooltip, BeamComposition beam)
        {
            beam.attuned().forEach((type, amount) ->
                    tooltip.add(type.named().append(": " + amount)));

            if (beam.unattuned() > 0)
                tooltip.add(Component.translatable("voidheart.jade.beam.unattuned").append(": " + beam.unattuned()));
        }

        private static void appendRequirements(ITooltip tooltip, Data data)
        {
            data.required().attuned().forEach((type, required) ->
            {
                var supplied = data.beam().amount(type);
                tooltip.add(type.named()
                        .append(": " + supplied + "/" + required)
                        .withStyle(supplied >= required ? ChatFormatting.GREEN : ChatFormatting.RED));
            });

            if (data.beam().unattuned() > 0)
                tooltip.add(Component.translatable("voidheart.jade.beam.unattuned").append(": " + data.beam().unattuned()));
        }

        @Override
        public Identifier getUid()
        {
            return SHATTER_FORGE;
        }
    }
}
