package net.voxelindustry.voidheart.common.addon;

import net.fabricmc.loader.api.FabricLoader;
import net.fabricmc.loader.api.entrypoint.EntrypointContainer;
import net.minecraft.resources.Identifier;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;
import net.voxelindustry.voidheart.api.ResearchAccess;
import net.voxelindustry.voidheart.api.VoidHeartAddon;
import net.voxelindustry.voidheart.api.VoidHeartApi;
import net.voxelindustry.voidheart.api.VoidHeartRegistrar;
import net.voxelindustry.voidheart.api.essence.Essence;
import net.voxelindustry.voidheart.api.essence.EssenceAccess;
import net.voxelindustry.voidheart.api.essence.EssenceDefinition;
import net.voxelindustry.voidheart.api.rune.CarrierDefinition;
import net.voxelindustry.voidheart.api.rune.GlyphDefinition;
import net.voxelindustry.voidheart.api.rune.LitanyCast;
import net.voxelindustry.voidheart.api.rune.RuneAccess;
import net.voxelindustry.voidheart.api.rune.RuneEffectHandler;
import net.voxelindustry.voidheart.common.content.abomination.Abomination;
import net.voxelindustry.voidheart.common.content.abomination.graven.GravenHide;
import net.voxelindustry.voidheart.common.content.blight.BlessedContraptionItem;
import net.voxelindustry.voidheart.common.content.essence.EssenceRegistry;
import net.voxelindustry.voidheart.common.content.research.Knowledge;
import net.voxelindustry.voidheart.common.content.rune.Glyph;
import net.voxelindustry.voidheart.common.content.rune.RuneCarriers;
import net.voxelindustry.voidheart.common.content.rune.RuneEffects;
import net.voxelindustry.voidheart.common.content.rune.RuneHolders;
import net.voxelindustry.voidheart.common.content.rune.RuneTriggers;
import net.voxelindustry.voidheart.common.content.rune.SlateSize;
import net.voxelindustry.voidheart.common.content.rune.mark.GravenMarks;
import net.voxelindustry.voidheart.common.content.rune.mark.PetMarks;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.item.ItemStack;
import org.jspecify.annotations.Nullable;

import java.util.List;
import java.util.Optional;
import java.util.function.BiConsumer;

import static net.voxelindustry.voidheart.VoidHeart.LOGGER;

/**
 * Installs the API and calls every addon's {@link VoidHeartAddon}, at the end of the mod's own initializer.
 */
public final class Addons
{
    public static final String ENTRYPOINT        = "voidheart";
    public static final String CLIENT_ENTRYPOINT = "voidheart-client";

    private Addons()
    {
    }

    public static void register()
    {
        VoidHeartApi.install(new Research(), new Essences(), new Runes());
        callEach(ENTRYPOINT, VoidHeartAddon.class, (addon, id) -> addon.register(new Registrar(id)));
        // Carriers name their triggers by id, which may be any addon's, so they are found once all have registered
        RuneCarriers.seal();
    }

    /**
     * Calls each entrypoint of that name in turn, telling which addon failed, since a stack trace through the loader rarely says.
     */
    public static <T> void callEach(String name, Class<T> type, BiConsumer<T, String> call)
    {
        for (EntrypointContainer<T> container : FabricLoader.getInstance().getEntrypointContainers(name, type))
        {
            var id = container.getProvider().getMetadata().getId();
            try
            {
                call.accept(container.getEntrypoint(), id);
            }
            catch (RuntimeException | LinkageError failure)
            {
                throw new IllegalStateException("VoidHeart addon " + id + " failed in its " + name + " entrypoint", failure);
            }
            LOGGER.info("Registered VoidHeart addon " + id + " (" + name + ")");
        }
    }

    private record Registrar(String addonId) implements VoidHeartRegistrar
    {
        @Override
        public Essence essence(String path, EssenceDefinition definition)
        {
            return EssenceRegistry.registerAddon(Identifier.fromNamespaceAndPath(addonId, path), definition);
        }

        @Override
        public Identifier glyph(String path, GlyphDefinition definition)
        {
            return AddonGlyphs.register(Identifier.fromNamespaceAndPath(addonId, path), definition);
        }

        @Override
        public Identifier runeEffect(String path, RuneEffectHandler handler)
        {
            return AddonGlyphs.registerEffect(Identifier.fromNamespaceAndPath(addonId, path), handler);
        }

        @Override
        public Identifier litanyCast(String path, LitanyCast cast)
        {
            var id = Identifier.fromNamespaceAndPath(addonId, path);
            AddonLitanies.register(id, cast);
            return id;
        }

        @Override
        public Identifier gravenLitany(String path)
        {
            var id = Identifier.fromNamespaceAndPath(addonId, path);
            if (net.voxelindustry.voidheart.common.content.rune.Litanies.castOf(id) != null)
                throw new IllegalArgumentException("A cast is already registered for the litany " + id);
            net.voxelindustry.voidheart.common.content.rune.Litanies.graven(id);
            return id;
        }

        @Override
        public void markBearers(net.minecraft.tags.TagKey<net.minecraft.world.entity.EntityType<?>> creatures, Identifier research)
        {
            PetMarks.bearers(creatures, research);
        }

        @Override
        public Identifier abominationPart(String path, net.voxelindustry.voidheart.api.abomination.PartDefinition definition)
        {
            var id = Identifier.fromNamespaceAndPath(addonId, path);
            AddonParts.register(id, definition);
            return id;
        }

        @Override
        public Identifier frameForm(String path, net.voxelindustry.voidheart.api.abomination.FormDefinition definition)
        {
            var id = Identifier.fromNamespaceAndPath(addonId, path);
            AddonForms.register(id, definition);
            return id;
        }

        @Override
        public Identifier glebeTemper(String path, net.voxelindustry.voidheart.api.glebe.TemperDefinition definition)
        {
            var id = Identifier.fromNamespaceAndPath(addonId, path);
            AddonGenes.register(id, definition);
            return id;
        }

        @Override
        public Identifier glebeYield(String path, net.voxelindustry.voidheart.api.glebe.YieldDefinition definition)
        {
            var id = Identifier.fromNamespaceAndPath(addonId, path);
            AddonGenes.register(id, definition);
            return id;
        }

        @Override
        public Identifier runeCarrier(String path, CarrierDefinition definition)
        {
            var id = Identifier.fromNamespaceAndPath(addonId, path);
            RuneCarriers.registerAddon(id, SlateSize.valueOf(definition.largest().name()), definition.triggers(), definition.defaultTrigger(),
                    definition.charge(), definition.items());
            return id;
        }
    }

    private static final class Runes implements RuneAccess
    {
        @Override
        public Optional<Identifier> carrierOf(ItemStack stack)
        {
            return Optional.ofNullable(RuneHolders.carrierOf(stack)).map(carrier -> carrier.id());
        }

        @Override
        public boolean hasRune(ItemStack stack)
        {
            var carrier = RuneHolders.carrierOf(stack);
            var rune = RuneHolders.rune(stack);
            return carrier != null && rune != null && RuneEffects.resolve(rune, carrier) != null;
        }

        @Override
        public Optional<Identifier> triggerOf(ItemStack stack)
        {
            var carrier = RuneHolders.carrierOf(stack);
            var rune = RuneHolders.rune(stack);
            if (carrier == null || rune == null || RuneEffects.resolve(rune, carrier) == null)
                return Optional.empty();
            return Optional.ofNullable(RuneTriggers.triggerOf(rune, carrier)).map(Glyph::id);
        }

        @Override
        public boolean knowsLitany(net.minecraft.world.entity.player.Player player, Identifier litany)
        {
            return net.voxelindustry.voidheart.common.content.rune.Litanies.knows(player, litany);
        }

        @Override
        public boolean carriesLitany(LivingEntity creature, Identifier litany)
        {
            if (!(creature.level() instanceof net.minecraft.server.level.ServerLevel level))
                return false;
            if (creature instanceof ServerPlayer player)
                return GravenMarks.carriesLitany(level.getServer(), player.getUUID(), GravenMarks.marks(player), litany);
            if (creature instanceof Abomination body)
                return GravenHide.carriesLitany(body, litany);
            return PetMarks.carriesLitany(creature, litany);
        }

        @Override
        public int charge(ItemStack stack)
        {
            return RuneHolders.charge(stack);
        }

        @Override
        public int capacity(ItemStack stack)
        {
            return RuneHolders.capacity(stack);
        }

        @Override
        public boolean fire(ServerPlayer holder, ItemStack stack, Identifier trigger, @Nullable LivingEntity foe)
        {
            var glyph = Glyph.byId(trigger);
            if (glyph == null)
                return false;
            return RuneTriggers.fire(holder, stack, glyph, foe) == RuneTriggers.Refusal.NONE;
        }
    }

    private static final class Essences implements EssenceAccess
    {
        @Override
        public Optional<Essence> get(Identifier id)
        {
            return EssenceRegistry.ESSENCE_REGISTRY.getOptional(id).filter(type -> type != EssenceRegistry.EMPTY).map(Essence.class::cast);
        }

        @Override
        public List<Essence> all()
        {
            return EssenceRegistry.ESSENCE_REGISTRY.stream().filter(type -> type != EssenceRegistry.EMPTY).map(Essence.class::cast).toList();
        }
    }

    private static final class Research implements ResearchAccess
    {
        @Override
        public boolean exists(MinecraftServer server, Identifier research)
        {
            return Knowledge.tree(server.registryAccess()).containsKey(research);
        }

        @Override
        public boolean isComplete(ServerPlayer player, Identifier research)
        {
            return Knowledge.of(player.level().getServer(), player.getUUID()).getCompleted().contains(research);
        }

        @Override
        public boolean knowsBlueprint(ServerPlayer player, Identifier blueprint)
        {
            return Knowledge.of(player.level().getServer(), player.getUUID()).knowsBlueprint(blueprint);
        }

        @Override
        public boolean teachBlueprint(ServerPlayer player, Identifier blueprint)
        {
            return BlessedContraptionItem.learn(player, blueprint);
        }
    }
}
