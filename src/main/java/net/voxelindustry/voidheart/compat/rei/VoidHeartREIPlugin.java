package net.voxelindustry.voidheart.compat.rei;

import dev.architectury.event.EventResult;
import me.shedaniel.rei.api.client.gui.config.DisplayPanelLocation;
import me.shedaniel.rei.api.client.plugins.REIClientPlugin;
import me.shedaniel.rei.api.client.registry.category.CategoryRegistry;
import me.shedaniel.rei.api.client.registry.screen.DisplayBoundsProvider;
import me.shedaniel.rei.api.client.registry.display.DisplayRegistry;
import me.shedaniel.rei.api.client.registry.entry.CollapsibleEntryRegistry;
import me.shedaniel.math.Rectangle;
import me.shedaniel.rei.api.client.registry.screen.ExclusionZones;
import me.shedaniel.rei.api.client.registry.screen.OverlayDecider;
import me.shedaniel.rei.api.client.registry.screen.ScreenRegistry;
import me.shedaniel.rei.api.common.util.EntryStacks;
import me.shedaniel.rei.plugin.client.BuiltinClientPlugin;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import net.minecraft.world.InteractionResult;
import net.voxelindustry.voidheart.client.InsightMemory;
import net.voxelindustry.voidheart.client.ResearchUnlocks;
import net.voxelindustry.voidheart.client.screen.ArmillaryScreen;
import net.voxelindustry.voidheart.client.screen.GravingScreen;
import net.voxelindustry.voidheart.client.screen.ResearchScreen;
import net.voxelindustry.voidheart.common.content.abomination.AbominationContent;
import net.voxelindustry.voidheart.common.content.oil.Brew;
import net.voxelindustry.voidheart.common.content.oil.Brews;
import net.voxelindustry.voidheart.common.content.oil.SinVessel;
import net.voxelindustry.voidheart.common.content.rune.RuneRei;
import net.voxelindustry.voidheart.common.setup.VoidHeartBlocks;
import net.voxelindustry.voidheart.common.setup.VoidHeartItems;
import net.voxelindustry.voidheart.common.world.daedalus.DaedalusProp;
import net.voxelindustry.voidheart.common.world.underway.UnderwayProp;
import net.voxelindustry.voidheart.common.world.atelier.AtelierProp;
import net.voxelindustry.voidheart.common.content.atelier.AtelierContent;

import java.util.Arrays;
import java.util.List;
import java.util.Objects;
import java.util.function.Function;

import static net.voxelindustry.voidheart.VoidHeart.MODID;

public class VoidHeartREIPlugin implements REIClientPlugin
{
    private static final Identifier SOLDIERS = Identifier.fromNamespaceAndPath(MODID, "abomination_factory");
    private static final Identifier WORLDS   = Identifier.fromNamespaceAndPath(MODID, "worlds_adrift");

    @Override
    public void registerCategories(CategoryRegistry registry)
    {
        registry.add(new AltarRecipeCategory());
        registry.add(new ShatterForgeRecipeCategory());
        registry.add(new AthanorRecipeCategory());
        registry.add(new ApparatusComponentsCategory());
        registry.add(new OrganMakingCategory());
        registry.addWorkstations(OrganMakingCategory.IDENTIFIER, EntryStacks.of(AbominationContent.AMALGAMATION_ORGAN), EntryStacks.of(AbominationContent.ORGAN_FONT));

        registry.addWorkstations(AltarRecipeCategory.IDENTIFIER, EntryStacks.of(VoidHeartBlocks.VOID_ALTAR));
        registry.addWorkstations(ShatterForgeRecipeCategory.IDENTIFIER, EntryStacks.of(VoidHeartBlocks.SHATTER_FORGE), EntryStacks.of(VoidHeartBlocks.STELLAR_SHATTER_FORGE));
        registry.addWorkstations(AthanorRecipeCategory.IDENTIFIER, EntryStacks.of(VoidHeartBlocks.ATHANOR));
        registry.addWorkstations(ApparatusComponentsCategory.IDENTIFIER, EntryStacks.of(VoidHeartItems.LESSER_SHIELDING_APPARATUS),
                EntryStacks.of(VoidHeartItems.GREATER_SHIELDING_APPARATUS), EntryStacks.of(VoidHeartItems.SUPREME_SHIELDING_APPARATUS));
        EnergyRei.registerCategories(registry);
    }

    /**
     * Shards and flasks change a brew rather than make one, so they get a page each instead of a recipe.
     */
    @Override
    public void registerDisplays(DisplayRegistry registry)
    {
        var plugin = BuiltinClientPlugin.getInstance();
        var title = Component.translatable("voidheart.rei.refinement");
        int rubrumPercent = Math.round((Brew.PROLONGED_SCALE - 1) * 100);
        int memorySeconds = (int) (InsightMemory.MEMORY_MILLIS / 1000);
        plugin.registerInformation(EntryStacks.of(VoidHeartItems.AZURIUM_SHARD), title, lines -> refinement(lines, Component.translatable("voidheart.rei.refinement.azurium")));
        plugin.registerInformation(EntryStacks.of(VoidHeartItems.RUBRUM_SHARD), title, lines -> refinement(lines,
                Component.translatable("voidheart.rei.refinement.rubrum", rubrumPercent)));
        plugin.registerInformation(EntryStacks.of(VoidHeartItems.MEMORIAM_SHARD), title, lines -> refinement(lines,
                Component.translatable("voidheart.rei.refinement.memoriam", memorySeconds)));
        for (var vessel : SinVessel.values())
        {
            String holds = vessel.holdsElixirs() && vessel.holdsOils() ? "both" : vessel.holdsOils() ? "oils" : "drinks";
            plugin.registerInformation(EntryStacks.of(Brews.flask(vessel)), title, lines -> refinement(lines,
                    Component.translatable("voidheart.rei.refinement.flask"),
                    Component.translatable(vessel.traitKey()),
                    Component.translatable("voidheart.rei.refinement.holds_" + holds)));
        }
        registry.add(ApparatusComponentsDisplay.all());
        OrganMakingDisplay.all().forEach(registry::add);
        EnergyRei.registerDisplays(registry);
        RuneRei.registerDisplays();
        net.voxelindustry.voidheart.common.content.glebe.GlebeRei.registerDisplays();
        // An organ page waits on the research the organ itself asks for, as the server refuses a making without it
        registry.registerVisibilityPredicate((category, display) -> display instanceof OrganMakingDisplay organ
                && !ResearchUnlocks.knows(organ.research())
                ? EventResult.interruptFalse() : EventResult.pass());
        registry.registerVisibilityPredicate((category, display) -> display instanceof SoldierLineDisplay && !ResearchUnlocks.knows(SOLDIERS)
                || display instanceof TakenLandDisplay && !ResearchUnlocks.knows(WORLDS)
                ? EventResult.interruptFalse() : EventResult.pass());
        // A recipe a research still locks is refused by the server, so it stays out of sight until that research is done
        registry.registerVisibilityPredicate((category, display) -> display.getDisplayLocation().filter(ResearchUnlocks::isLocked).isPresent()
                ? EventResult.interruptFalse() : EventResult.pass());
    }

    private static List<Component> refinement(List<Component> lines, Component... text)
    {
        lines.addAll(List.of(text));
        lines.add(Component.translatable("voidheart.rei.refinement.research"));
        return lines;
    }

    @Override
    public void registerCollapsibleEntries(CollapsibleEntryRegistry registry)
    {
        registry.group(Identifier.fromNamespaceAndPath(MODID, "daedalus_props"), Component.translatable("voidheart.rei.group.daedalus_props"),
                Arrays.stream(DaedalusProp.values()).map(prop -> EntryStacks.of(VoidHeartBlocks.daedalusProp(prop))).toList());
        registry.group(Identifier.fromNamespaceAndPath(MODID, "underway_props"), Component.translatable("voidheart.rei.group.underway_props"),
                Arrays.stream(UnderwayProp.values()).map(prop -> EntryStacks.of(VoidHeartBlocks.underwayProp(prop))).toList());
        registry.group(Identifier.fromNamespaceAndPath(MODID, "atelier_props"), Component.translatable("voidheart.rei.group.atelier_props"),
                Arrays.stream(AtelierProp.values()).filter(prop -> prop.isSingle() && !prop.isFixed()).map(prop -> EntryStacks.of(AtelierContent.prop(prop))).toList());
    }

    /** The Graving Table's slabs reach past its menu on either side, so REI's panels keep off each one. */
    @Override
    public void registerExclusionZones(ExclusionZones zones)
    {
        zones.register(GravingScreen.class, screen -> screen.slabs().stream()
                .map(slab -> new Rectangle(slab[0], slab[1], slab[2], slab[3]))
                .toList());
        zones.register(net.voxelindustry.voidheart.client.screen.HoardScreen.class, screen -> screen.slabs().stream()
                .map(slab -> new Rectangle(slab[0], slab[1], slab[2], slab[3]))
                .toList());
    }

    @Override
    public void registerScreens(ScreenRegistry registry)
    {
        registry.registerDecider(slabBounds(GravingScreen.class, GravingScreen::slabs));
        registry.registerDecider(slabBounds(net.voxelindustry.voidheart.client.screen.HoardScreen.class,
                net.voxelindustry.voidheart.client.screen.HoardScreen::slabs));
        registry.registerDecider(new OverlayDecider()
        {
            @Override
            public <R extends Screen> boolean isHandingScreen(Class<R> screen)
            {
                return ResearchScreen.class.isAssignableFrom(screen) || ArmillaryScreen.class.isAssignableFrom(screen);
            }

            @Override
            public <R extends Screen> InteractionResult shouldScreenBeOverlaid(R screen)
            {
                return InteractionResult.FAIL;
            }

            @Override
            public double getPriority()
            {
                return 1000;
            }
        });
    }

    /**
     * REI takes a container screen to end where its menu's slots are placed, and lays widgets beside that. These slabs reach further, and its warning
     * panel, hidden or not, swallows the clicks of whatever lies under it, so REI is told where the slabs stand.
     */
    private static <T extends Screen> DisplayBoundsProvider<T> slabBounds(Class<T> type, Function<T, List<int[]>> slabs)
    {
        return new DisplayBoundsProvider<>()
        {
            private Rectangle last;

            @Override
            public Rectangle getScreenBounds(T screen)
            {
                return slabs.apply(screen).stream()
                        .map(slab -> new Rectangle(slab[0], slab[1], slab[2], slab[3]))
                        .reduce((all, slab) -> all.union(slab))
                        .orElse(null);
            }

            @Override
            public <R extends Screen> boolean isHandingScreen(Class<R> screen)
            {
                return type.isAssignableFrom(screen);
            }

            // REI lays itself out again only when its own side moves, and a slab shown on the other side would leave its warning panel where it was
            @Override
            public boolean shouldRecalculateArea(DisplayPanelLocation location, Rectangle area)
            {
                var screen = Minecraft.getInstance().gui.screen();
                if (!type.isInstance(screen))
                    return false;
                var bounds = getScreenBounds(type.cast(screen));
                boolean moved = !Objects.equals(bounds, last);
                last = bounds;
                return moved;
            }
        };
    }
}
