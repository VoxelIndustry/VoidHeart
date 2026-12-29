package net.voxelindustry.voidheart.common.content.shatterforge;

import net.voxelindustry.voidheart.common.content.beam.BeamComposition;
import net.voxelindustry.voidheart.common.content.beam.BeamResolution;
import net.voxelindustry.voidheart.common.content.beam.BeamResolver;
import net.voxelindustry.voidheart.common.content.beam.BeamSegment;
import net.voxelindustry.voidheart.common.content.beam.BeamNodeKind;
import net.voxelindustry.voidheart.common.content.beam.FormationError;
import net.voxelindustry.voidheart.common.content.beam.FormationFault;
import net.voxelindustry.voidheart.common.content.beam.LevelBeamWorldView;
import net.minecraft.network.chat.Component;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.storage.ValueOutput;
import net.minecraft.world.level.storage.ValueInput;
import net.minecraft.world.Containers;
import com.mojang.serialization.Codec;
import lombok.Getter;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.UUIDUtil;
import net.minecraft.resources.Identifier;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundSource;
import net.voxelindustry.voidheart.common.setup.VoidHeartSounds;
import java.util.function.Consumer;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.voxelindustry.steamlayer.network.tilesync.PartialSyncedTile;
import net.voxelindustry.steamlayer.network.tilesync.PartialTileSync;
import net.voxelindustry.steamlayer.network.tilesync.TileSyncElement;
import net.voxelindustry.steamlayer.recipe.state.RecipeState;
import net.voxelindustry.steamlayer.tile.TileBase;
import net.voxelindustry.voidheart.common.content.essence.EssenceRegistry;
import net.voxelindustry.voidheart.common.content.essence.EssenceType;
import net.voxelindustry.voidheart.VoidHeart;
import net.voxelindustry.voidheart.common.content.essence.IEssenceReceiver;
import org.jetbrains.annotations.Nullable;
import net.voxelindustry.voidheart.common.content.essence.RavenousCollectorTile;
import net.voxelindustry.voidheart.common.content.essence.RelayNetwork;
import net.voxelindustry.voidheart.common.content.inventorymover.SingleStackExtractable;
import net.voxelindustry.voidheart.common.content.pillar.PillarLinkedTile;
import net.voxelindustry.voidheart.common.content.pillar.VoidPillarTile;
import net.voxelindustry.voidheart.common.recipe.ShatterForgeRecipe;
import net.voxelindustry.voidheart.common.content.research.Knowledge;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.voxelindustry.voidheart.common.setup.VoidHeartBlocks;
import net.voxelindustry.voidheart.common.setup.VoidHeartRecipes;
import net.voxelindustry.voidheart.common.setup.VoidHeartTiles;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collection;
import java.util.Comparator;
import java.util.HashMap;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;
import java.util.UUID;

import static java.util.Collections.singletonList;

public class ShatterForgeTile extends TileBase implements PillarLinkedTile, PartialSyncedTile, SingleStackExtractable, net.voxelindustry.voidheart.common.energy.PulseStruck
{
    @Getter
    private ItemStack stack = ItemStack.EMPTY;

    /**
     * The pillars whose items the craft under way takes, one ingredient each.
     */
    private final List<VoidPillarTile> pillars = new ArrayList<>();
    private List<VoidPillarTile> candidatePillars = List.of();

    /** Who was last told the source item is locked to them, and for what, so the forge's look every second tells them once. */
    private @Nullable UUID       toldPlacer;
    private @Nullable Identifier toldRecipe;

    private ShatterForgeRecipe currentRecipe;
    /**
     * The only recipe the forge may run while set, so a build short of essence waits rather than making something else.
     */
    @Getter
    @Nullable
    private Identifier pinned;
    /**
     * Marks an Officiant's craft laid out here, kept with its output until taken, so another forge's or a hand's output is never taken for it.
     */
    @Getter
    @Nullable
    private UUID ticket;

    /**
     * Whose items the Officiant laid for the craft of {@link #ticket}, the only ones it may take back off the source pillars.
     */
    @Getter
    @Nullable
    private UUID ticketOwner;

    /**
     * The source pillars the last {@link #placeInputs} filled, so an Officiant takes back what it laid and never an item set beside it later.
     */
    @Getter
    private List<BlockPos> laidPillars = List.of();

    /**
     * The hoard an Officiant's craft draws the essence its track carries from, attuning the track's untuned energy to the recipe. Lives as long as the pin.
     */
    @Nullable
    private net.voxelindustry.voidheart.common.content.hoard.HoardKey reserveKey;
    @Getter
    private RecipeState recipeState;
    private boolean hasOutputtedResult;

    private int recipeProgress;
    @Getter
    private boolean isCrafting;

    @Getter
    private int warmProgress;

    private final List<BlockPos> connectedBlocks = new ArrayList<>();
    /**
     * Why the build doesn't form or run and where, every fault the walk met in order, empty while it does.
     */
    private List<FormationFault> formationFaults = List.of();
    /**
     * While short of essence, the aspects its collectors and the relays linked to them cannot gather enough of.
     */
    private List<EssenceType> unreachedAspects = List.of();
    @Getter
    private List<BeamSegment> beamSegments = List.of();
    private BeamComposition beamComposition = BeamComposition.EMPTY;
    /**
     * Collectors the current recipe draws essence from.
     */
    @Getter
    private List<BlockPos> drainingCollectors = List.of();

    private int connectedMonolithCount;
    /**
     * Every pair of the build under craft, in the order their runes light.
     */
    @Getter
    private List<ShatterForgeLayout.Pair> pairs = List.of();
    /**
     * Every pillar ending a track of the build, whose items are raised to the beam, empty or not.
     */
    private List<BlockPos> sourcePillars = List.of();

    /**
     * The overclock step its user set, from 0 up to its tier's highest.
     */
    @Getter
    private int overclock;
    private final net.voxelindustry.voidheart.common.energy.machine.DrawCredit credit = new net.voxelindustry.voidheart.common.energy.machine.DrawCredit();
    private final ForgeOverclock.Pace pace = new ForgeOverclock.Pace();
    /**
     * Whether the last working tick went unpaid for want of void energy, told to Jade.
     */
    @Getter
    private boolean powerStarved;
    /**
     * What each linked pillar held when the craft began, in the order of {@link #pillars}, which the beam carries to the forge.
     */
    private List<ItemStack> craftInputs = List.of();
    // Not saved, only told to Jade: whether the item on the source pillar matched no recipe at the last look
    private boolean noRecipe;

    private static final int PREVIEW_DURATION_TICKS = 30 * 20;

    @Getter
    private int previewPairs = -1;
    @Getter
    private Direction previewDirection = Direction.NORTH;
    private long previewUntil;

    private final Collection<Identifier> syncElements = singletonList(ShatterForgeCraftingSyncElement.IDENTIFIER);

    // How often the forge throbs while it works, in ticks of the recipe, and the chance each tick that its fire crackles
    private static final int   HEARTBEAT_TICKS = 24;
    private static final float CRACKLE_CHANCE  = 1 / 30F;

    /**
     * The client's hum and the lamps it turns, called on each client tick and installed by the client registrar so the server never loads them.
     */
    public static Consumer<ShatterForgeTile> clientWork = tile ->
    {
    };

    ////////////
    // CLIENT //
    ////////////

    @Getter
    private List<ItemStack> clientRecipeInputs = List.of();
    @Getter
    private ItemStack clientRecipeOutput = ItemStack.EMPTY;
    /**
     * Where the linked pillars stand, kept apart from {@link #pillars} so a reload finds them again.
     */
    private List<BlockPos> pillarPositions = List.of();
    private final ForgeOverclock.Pace clientPace = new ForgeOverclock.Pace();
    private long[] runeHeartbeats = new long[0];

    /**
     * Height above the forge level at which beams, item particles and source items line up.
     */
    public static final float BEAM_HEIGHT = 1.35F;

    /**
     * Two pairs on the track and the forge's own make the three that recipes needing no essence ask for, so a first preview built as shown can craft.
     */
    public static final int STARTING_TRACK_PAIRS = 2;

    private static final int BEAM_FORM_MIN_TICKS = 30;

    private int beamFormTicks;
    private int previousBeamFormTicks;
    /**
     * Last non-empty beam segments, kept so the beam can dissolve after the craft stops.
     */
    @Getter
    private List<BeamSegment> displayedBeamSegments = List.of();

    public ShatterForgeTile(BlockPos pos, BlockState state)
    {
        super(VoidHeartTiles.SHATTER_FORGE, pos, state);
    }

    private void playParticleEffects()
    {
        if (connectedMonolithCount != 0)
        {
            var gameTime = getLevel().getGameTime();
            var litRunes = litRuneCount();
            if (runeHeartbeats.length < litRunes)
                runeHeartbeats = Arrays.copyOf(runeHeartbeats, pairs.size());
            for (int i = 0; i < litRunes; i++)
            {
                if (gameTime - runeHeartbeats[i] > 2)
                {
                    runeHeartbeats[i] = gameTime;
                    var pair = pairs.get(i);
                    getLevel().addParticle(new ShatterForgeRuneParticleEffect(pair.axis(), getBlockPos(), i),
                            pair.centre().getX() + 0.5,
                            pair.centre().getY() + 1.5,
                            pair.centre().getZ() + 0.5,
                            0,
                            0,
                            0);
                }
            }
        }

        if (isCrafting && recipeProgress > 1 && !pillarPositions.isEmpty() && !clientRecipeOutput.isEmpty())
        {
            var beamY = getBlockPos().getY() + BEAM_HEIGHT;
            for (var p = 0; p < pillarPositions.size(); p++)
            {
                var input = p < clientRecipeInputs.size() ? clientRecipeInputs.get(p) : ItemStack.EMPTY;
                for (var segment : pathFrom(pillarPositions.get(p)))
                {
                    for (int i = 0; i < 2; i++)
                    {
                        getLevel().addParticle(new ShatterForgeItemParticleEffect(input, clientRecipeOutput),
                            segment.from().getX() + 0.5,
                            beamY,
                            segment.from().getZ() + 0.5,
                            segment.to().getX() + 0.5,
                            beamY,
                            segment.to().getZ() + 0.5);
                    }
                }
            }
        }
    }

    /**
     * @return the beam segment running over the given track cell, null if none does
     */
    private BeamSegment segmentThrough(BlockPos cell)
    {
        for (var segment : beamSegments)
        {
            var from = new BlockPos(segment.from().getX(), cell.getY(), segment.from().getZ());
            var to = new BlockPos(segment.to().getX(), cell.getY(), segment.to().getZ());
            var alongZ = cell.getX() == from.getX() && cell.getX() == to.getX()
                    && cell.getZ() >= Math.min(from.getZ(), to.getZ()) && cell.getZ() <= Math.max(from.getZ(), to.getZ());
            var alongX = cell.getZ() == from.getZ() && cell.getZ() == to.getZ()
                    && cell.getX() >= Math.min(from.getX(), to.getX()) && cell.getX() <= Math.max(from.getX(), to.getX());
            if ((alongZ || alongX) && !cell.equals(from))
                return segment;
        }
        return null;
    }

    /**
     * Beam segments chained from the given node to the forge.
     */
    private List<BeamSegment> pathFrom(BlockPos start)
    {
        var path = new ArrayList<BeamSegment>();
        var current = start;
        while (current != null && !current.equals(getBlockPos()) && path.size() < beamSegments.size())
        {
            BeamSegment next = null;
            for (var segment : beamSegments)
            {
                if (segment.from().equals(current))
                    next = segment;
            }
            if (next == null)
                break;
            path.add(next);
            current = next.to();
        }
        return path;
    }

    public int getWarmingTime()
    {
        return connectedMonolithCount * 25;
    }

    private int getBeamFormDuration()
    {
        return Math.max(BEAM_FORM_MIN_TICKS, getWarmingTime());
    }

    /**
     * Beams form over the warm-up while crafting and dissolve at the same pace once it stops.
     */
    private void tickBeamFormation()
    {
        if (!beamSegments.isEmpty())
            displayedBeamSegments = beamSegments;

        var duration = getBeamFormDuration();
        previousBeamFormTicks = Math.min(beamFormTicks, duration);
        if (isCrafting && !displayedBeamSegments.isEmpty())
            beamFormTicks = Math.min(duration, beamFormTicks + 1);
        else
            beamFormTicks = Math.max(0, beamFormTicks - 1);
    }

    /**
     * @return 0 when no beam is shown, 1 once the beam is fully formed
     */
    public float getBeamFormation(float partialTicks)
    {
        var ticks = previousBeamFormTicks + (beamFormTicks - previousBeamFormTicks) * partialTicks;
        return Math.clamp(ticks / getBeamFormDuration(), 0F, 1F);
    }

    private int litRuneCount()
    {
        if (!isCrafting)
            return 0;
        if (getWarmingTime() == 0)
            return pairs.size();
        return (int) Math.ceil(pairs.size() * Math.min(1F, warmProgress / (float) getWarmingTime()));
    }

    /**
     * @param centre where the rune was lit, which a build changed under craft may have given to another pair
     */
    public boolean isRuneLit(int index, BlockPos centre)
    {
        return index < litRuneCount() && pairs.get(index).centre().equals(centre);
    }

    public void runeHeartbeat(int index)
    {
        if (index < runeHeartbeats.length && level != null)
            runeHeartbeats[index] = level.getGameTime();
    }

    @Override
    public void removePillar(VoidPillarTile pillar)
    {
        if (!getPillars().contains(pillar))
            return;

        unlinkPillars();
        if (this.isCrafting)
            failCrafting();
    }

    @Override
    public void onPillarStackChanged(VoidPillarTile pillar)
    {
        if (isServer() && !isCrafting && getPillars().contains(pillar))
            tryStartCrafting();
    }

    private void unlinkPillars()
    {
        for (var linked : pillars)
            linked.removeAltar(getBlockPos());
        pillars.clear();
        pillarPositions = List.of();
    }

    /**
     * @return what kind of forge this is, from its block
     */
    public ForgeTier tier()
    {
        return getBlockState().getBlock() instanceof ShatterForgeBlock block ? block.tier() : ForgeTier.GRAVEN;
    }

    /**
     * Steps the overclock on, back to off after the highest its tier allows, and chimes the step taken. A craft under way keeps the step it started
     * on, so what it costs is what was asked of it.
     */
    public void stepOverclock(Player player)
    {
        if (isCrafting)
        {
            player.sendOverlayMessage(Component.translatable("voidheart.shatter_forge.overclock.busy", overclockMessage()));
            return;
        }
        overclock = ForgeOverclock.next(overclock, tier().maxOverclock());
        play(VoidHeartSounds.FORGE_RUNE, 0.8F + 0.3F * overclock);
        player.sendOverlayMessage(overclockMessage());
        setChanged();
        sync();
    }

    /**
     * Carries the step set on the forge this one was upgraded from.
     */
    public void keepOverclock(int step)
    {
        overclock = Math.min(step, tier().maxOverclock());
        setChanged();
        sync();
    }

    public Component overclockMessage()
    {
        if (overclock == 0)
            return Component.translatable("voidheart.shatter_forge.overclock.off");
        return Component.translatable("voidheart.shatter_forge.overclock", ForgeOverclock.percent(overclock));
    }

    private void tryStartCrafting()
    {
        // The output slot must be emptied before the next craft starts
        if (isCrafting || level == null || !stack.isEmpty())
            return;

        if (isStructureCorrect())
        {
            unlinkPillars();
            pillars.addAll(candidatePillars);
            pillarPositions = pillars.stream().map(pillar -> pillar.getBlockPos().immutable()).toList();
            craftInputs = pillars.stream().map(pillar -> pillar.getStack().copyWithCount(1)).toList();
            for (var linked : pillars)
                linked.addAltar(getBlockPos());

            startCrafting();
            setChanged();
            sync();
        }
        else
            unlinkPillars();
    }

    /**
     * @return every recipe of the forge, its datapack ones and those made from vanilla's, which an old forge narrows to the single-ingredient ones
     */
    private List<ShatterForgeRecipe> allRecipes()
    {
        var all = everyRecipe();
        if (!tier().frame().manyIngredients())
            all.removeIf(recipe -> recipe.ingredientCount() != 1);
        return all;
    }

    /**
     * @return every recipe any forge may run, its datapack ones and those made from vanilla's
     */
    public static List<ShatterForgeRecipe> everyRecipe()
    {
        var all = new ArrayList<ShatterForgeRecipe>(VoidHeartRecipes.SHATTER_FORGE_CATEGORY.getRecipes());
        all.addAll(VoidHeartRecipes.SHATTER_FORGE_CATEGORY.getVanillaRecipes());
        return all;
    }

    /**
     * @return for each held item, which of the recipe's ingredients it is, or null when the items are not exactly its ingredients
     */
    private static int[] assignment(ShatterForgeRecipe recipe, List<ItemStack> held)
    {
        return ForgeIngredients.assign(held, recipe.getRecipeInputs(ItemStack.class), (ingredient, stack) -> ingredient.matchWithQuantity(stack));
    }

    /**
     * @return the pillars ending the build's tracks that hold an item, in track order
     */
    private List<VoidPillarTile> loadedSources(BeamResolution resolution)
    {
        var loaded = new ArrayList<VoidPillarTile>();
        for (var source : resolution.itemSources())
        {
            if (level.getBlockEntity(source) instanceof VoidPillarTile pillarTile && !pillarTile.getStack().isEmpty())
                loaded.add(pillarTile);
        }
        return loaded;
    }

    /**
     * @return whether whoever set each of the items knows how to forge the recipe
     */
    private boolean mayForgeAll(ShatterForgeRecipe recipe, List<VoidPillarTile> sources)
    {
        return sources.stream().allMatch(source -> mayForge(recipe, source.getPlacer()));
    }


    private boolean isStructureCorrect()
    {
        connectedBlocks.clear();
        candidatePillars = List.of();
        currentRecipe = null;
        noRecipe = false;

        var resolution = BeamResolver.resolve(level, worldPosition);
        markSourcePillar(resolution);
        if (!resolution.isValid())
        {
            updateBeamState(List.of(), BeamComposition.EMPTY, resolution.faults(), List.of());
            return false;
        }

        if (resolution.itemSources().isEmpty() || resolution.itemSources().stream().noneMatch(source -> level.getBlockEntity(source) instanceof VoidPillarTile))
        {
            updateBeamState(List.of(), BeamComposition.EMPTY, FormationError.NO_ITEM_SOURCE);
            return false;
        }

        var sources = loadedSources(resolution);
        var held = sources.stream().map(VoidPillarTile::getStack).toList();
        var found = held.isEmpty() ? List.<ShatterForgeRecipe>of() : allRecipes().stream().filter(recipe -> assignment(recipe, held) != null).toList();
        noRecipe = !held.isEmpty() && found.isEmpty();
        // Only what whoever set the items knows how to forge, as an altar asks of whoever lays its catalyst
        var matching = found.stream().filter(recipe -> mayForgeAll(recipe, sources)).toList();
        if (!found.isEmpty() && matching.isEmpty())
        {
            FormationFault locked = FormationFault.of(FormationError.RESEARCH_LOCKED);
            for (var source : sources)
            {
                if (!mayForge(found.getFirst(), source.getPlacer()))
                {
                    tellLocked(source.getPlacer(), found.getFirst());
                    locked = FormationFault.at(FormationError.RESEARCH_LOCKED, source.getBlockPos(), BeamNodeKind.PILLAR);
                    break;
                }
            }
            updateBeamState(resolution.segments(), resolution.result(), locked);
            return false;
        }
        toldPlacer = null;
        toldRecipe = null;

        if (matching.isEmpty())
        {
            updateBeamState(resolution.segments(), resolution.result(), (FormationFault) null);
            return false;
        }

        var pinnedRecipe = pinned == null ? null : matching.stream().filter(recipe -> recipe.getId().equals(pinned)).findFirst().orElse(null);
        var beam = beamFor(resolution.result(), pinnedRecipe);
        var choice = ForgeSelection.choose(matching, beam, resolution.totalPairs(), pinned,
                recipe -> paidFor(recipe, resolution.collectorContributions(), resolution.result()));

        var selected = choice.recipe();
        if (selected == null)
        {
            var unpaid = choice.unpaid();
            var fault = choice.error() == FormationError.TOO_SHORT ? FormationFault.tooShort(choice.pairs(), resolution.totalPairs() + 1)
                    : FormationFault.of(choice.error());
            updateBeamState(resolution.segments(), resolution.result(), fault,
                    unpaid == null ? List.of() : unreachedAspects(unpaid, resolution.collectorContributions(), resolution.result()));
            return false;
        }

        updateBeamState(segmentsFor(selected, attunedSegments(resolution, beam)), beam, (FormationFault) null);
        collectLitBlocks(resolution.structureBlocks());
        updateDrainingCollectors(selected, resolution.collectorContributions());
        requestCollectorFeeds(selected, resolution.collectorContributions());

        candidatePillars = List.copyOf(sources);
        currentRecipe = selected;
        updatePairs(resolution);
        return true;
    }

    private boolean isCraftingStillValid()
    {
        var resolution = BeamResolver.resolve(level, worldPosition);
        markSourcePillar(resolution);
        if (!resolution.isValid())
        {
            updateBeamState(List.of(), BeamComposition.EMPTY, resolution.faults(), List.of());
            return false;
        }

        var linked = getPillars();
        var left = linked.stream().filter(pillar -> !resolution.itemSources().contains(pillar.getBlockPos())).findFirst();
        if (linked.isEmpty() || left.isPresent())
        {
            updateBeamState(List.of(), BeamComposition.EMPTY, left.map(pillar -> FormationFault.at(FormationError.PILLAR_LEFT, pillar.getBlockPos(), BeamNodeKind.PILLAR))
                    .orElseGet(() -> FormationFault.of(FormationError.PILLAR_LEFT)));
            return false;
        }

        var beam = beamFor(resolution.result(), currentRecipe);
        FormationFault fault = null;
        if (resolution.totalPairs() + 1 < currentRecipe.getMonolithCount())
            fault = FormationFault.tooShort(currentRecipe.getMonolithCount(), resolution.totalPairs() + 1);
        else if (!beam.satisfies(currentRecipe.getAspects()))
            fault = FormationFault.of(FormationError.MISSING_ASPECTS);
        else if (!essencePaid() && !paidFor(currentRecipe, resolution.collectorContributions(), resolution.result()))
            fault = FormationFault.of(FormationError.NOT_ENOUGH_ESSENCE);

        updateBeamState(segmentsFor(currentRecipe, attunedSegments(resolution, beam)), beam, fault,
                fault != null && fault.error() == FormationError.NOT_ENOUGH_ESSENCE
                        ? unreachedAspects(currentRecipe, resolution.collectorContributions(), resolution.result()) : List.of());
        if (fault != null)
            return false;

        updatePairs(resolution);
        collectLitBlocks(resolution.structureBlocks());
        updateDrainingCollectors(currentRecipe, resolution.collectorContributions());
        if (!essencePaid())
            requestCollectorFeeds(currentRecipe, resolution.collectorContributions());
        for (var pos : connectedBlocks)
        {
            var state = level.getBlockState(pos);
            if (!state.getValue(BlockStateProperties.LIT))
                level.setBlockAndUpdate(pos, state.setValue(BlockStateProperties.LIT, true));
        }
        return true;
    }

    private void updatePairs(BeamResolution resolution)
    {
        connectedMonolithCount = resolution.totalPairs();
        var found = ShatterForgeLayout.pairs(worldPosition, getBlockState().getValue(BlockStateProperties.HORIZONTAL_AXIS), resolution.tracks());
        if (found.equals(pairs))
            return;
        pairs = found;
        setChanged();
        sync();
    }

    /**
     * Also rebuilds the list after a reload mid-craft, where it is not persisted.
     */
    private void collectLitBlocks(List<BlockPos> structureBlocks)
    {
        connectedBlocks.clear();
        for (var structurePos : structureBlocks)
        {
            var state = level.getBlockState(structurePos);
            if (state.is(VoidHeartBlocks.VOID_CONDUIT) || state.is(VoidHeartBlocks.VOID_MONOLITH))
                connectedBlocks.add(structurePos.immutable());
        }
    }

    private record CollectorDrain(RavenousCollectorTile collector, EssenceType type, int amount)
    {
    }

    /**
     * Essence of one aspect a craft may draw on: a store, or a collector, the forge's own or one its relays reach.
     *
     * @param source the {@link IEssenceReceiver} or {@link RavenousCollectorTile} it is taken from
     */
    private record Supply(Object source, EssenceType type, int available)
    {
    }

    /**
     * What the craft takes from one supply as its item shatters.
     */
    private record SupplyDraw(Object source, EssenceType type, int amount)
    {
    }

    /**
     * @param pool what the storage holds its essence in, shared by every store opening onto it
     */
    private record Reservation(Object pool, EssenceType type)
    {
    }

    /**
     * Kept after the craft stops so the beam can dissolve with its collector strands.
     */
    private void updateDrainingCollectors(ShatterForgeRecipe recipe, Map<BlockPos, Integer> contributions)
    {
        var collectors = computeDrains(recipe, contributions).stream()
                .map(drain -> drain.collector().getBlockPos().immutable())
                .sorted()
                .toList();
        if (collectors.equals(drainingCollectors))
            return;

        drainingCollectors = collectors;
        setChanged();
        sync();
    }

    /**
     * Every collector the craft draws on is fed while it goes on: one short of its drain shows its relays feeding it from storages, and none is
     * taken by its relays as a source, which would carry its essence off to storages and other machines and leave the forge short.
     */
    private void requestCollectorFeeds(ShatterForgeRecipe recipe, Map<BlockPos, Integer> contributions)
    {
        for (var drain : computeDrains(recipe, contributions))
            drain.collector().requestFeed(level.getGameTime() + 40);
    }

    /**
     * The essence is paid when the item shatters, so a craft whose item is gone can't fail for want of essence.
     */
    private boolean essencePaid()
    {
        return recipeState != null && !recipeState.getIngredientsConsumed(ItemStack.class).isEmpty();
    }

    private List<CollectorDrain> computeDrains(ShatterForgeRecipe recipe, Map<BlockPos, Integer> contributions)
    {
        var drains = new ArrayList<CollectorDrain>();
        var totalRequirement = recipe.totalAspectRequirement();
        if (recipe.getDraw() == 0 || totalRequirement == 0)
            return drains;

        var collectors = new HashMap<BlockPos, RavenousCollectorTile>();
        var aspectTotals = new HashMap<EssenceType, Integer>();
        contributions.forEach((collectorPos, contribution) ->
        {
            if (level.getBlockEntity(collectorPos) instanceof RavenousCollectorTile collector)
            {
                collectors.put(collectorPos, collector);
                aspectTotals.merge(collector.storage().type(), contribution, Integer::sum);
            }
        });

        collectors.forEach((collectorPos, collector) ->
        {
            var aspect = collector.storage().type();
            var required = recipe.getAspects().getOrDefault(aspect, 0);
            var aspectTotal = aspectTotals.getOrDefault(aspect, 0);
            if (required == 0 || aspectTotal == 0)
                return;

            var share = contributions.get(collectorPos) / (double) aspectTotal;
            var amount = (int) Math.ceil(recipe.getDraw() * required / (double) totalRequirement * share);
            if (amount > 0)
                drains.add(new CollectorDrain(collector, aspect, amount));
        });
        return drains;
    }

    /**
     * Each collector pays its own drain from what it holds, and asks its own relays for what it lacks: the stores and other collectors they reach
     * with its aspect, nearest first, then what the forge's other collectors of that aspect hold past their own drain. Tracks fed by different
     * networks are each paid by theirs, and a supply several tracks reach is split so that every one is paid whenever any split pays them.
     *
     * @return everything the craft takes, or null when its collectors and what they reach cannot cover it
     */
    @Nullable
    private List<SupplyDraw> planSupply(List<CollectorDrain> drains)
    {
        var draws = new ArrayList<SupplyDraw>();
        var own = new HashSet<BlockPos>();
        var paid = new HashMap<BlockPos, Integer>();
        for (var drain : drains)
        {
            var collector = drain.collector();
            own.add(collector.getBlockPos());
            var held = Math.min(collector.storage().amount(), drain.amount());
            paid.put(collector.getBlockPos(), held);
            if (held > 0)
                draws.add(new SupplyDraw(collector, drain.type(), held));
        }

        var supplies = new ArrayList<Supply>();
        var indices = new HashMap<Reservation, Integer>();
        var needs = new ArrayList<ForgeSupply.Need>();
        for (var drain : drains)
        {
            var origin = drain.collector().getBlockPos();
            var missing = drain.amount() - paid.get(origin);
            if (missing <= 0)
                continue;

            var type = drain.type();
            var reach = new LinkedHashSet<Integer>();
            for (var store : RelayNetwork.suppliers(level, origin, type).values())
                reach.add(supplyIndex(supplies, indices, new Supply(store, type, store.amountOf(type)), store.essencePool()));
            for (var collector : RelayNetwork.collectorSuppliers(level, origin, type).values())
            {
                if (!own.contains(collector.getBlockPos()))
                    reach.add(supplyIndex(supplies, indices, new Supply(collector, type, collector.storage().amount()), collector));
            }
            for (var other : drains)
            {
                var spare = other.collector().storage().amount() - paid.get(other.collector().getBlockPos());
                if (other != drain && other.type() == type && spare > 0)
                    reach.add(supplyIndex(supplies, indices, new Supply(other.collector(), type, spare), other.collector()));
            }
            needs.add(new ForgeSupply.Need(missing, List.copyOf(reach)));
        }
        if (needs.isEmpty())
            return draws;

        var taken = ForgeSupply.plan(needs, supplies.stream().mapToInt(Supply::available).toArray());
        if (taken == null)
            return null;
        for (var s = 0; s < supplies.size(); s++)
        {
            var amount = 0;
            for (var need : taken)
                amount += need[s];
            if (amount > 0)
                draws.add(new SupplyDraw(supplies.get(s).source(), supplies.get(s).type(), amount));
        }
        return draws;
    }

    /**
     * @param pool what the supply holds its essence in, so stores opening onto one pool are one supply
     * @return the index of the supply, listed once per pool and aspect
     */
    private static int supplyIndex(List<Supply> supplies, Map<Reservation, Integer> indices, Supply supply, Object pool)
    {
        return indices.computeIfAbsent(new Reservation(pool, supply.type()), reservation ->
        {
            supplies.add(supply);
            return supplies.size() - 1;
        });
    }

    private boolean hasEnoughEssence(ShatterForgeRecipe recipe, Map<BlockPos, Integer> contributions)
    {
        return planSupply(computeDrains(recipe, contributions)) != null;
    }

    /**
     * @return whether the collectors and what they reach pay the recipe, and the hoard's reserve the part of it an Officiant's craft attunes from it
     */
    private boolean paidFor(ShatterForgeRecipe recipe, Map<BlockPos, Integer> contributions, BeamComposition result)
    {
        if (!hasEnoughEssence(recipe, contributions))
            return false;
        return reserveShortOf(recipe, result).isEmpty();
    }

    /**
     * @return what the track carries once an Officiant's reserve attunes it to the recipe, or the beam as it is for a craft no Officiant serves
     */
    private BeamComposition beamFor(BeamComposition result, @Nullable ShatterForgeRecipe recipe)
    {
        return reserveKey == null ? result : ForgeSelection.attuneFromReserve(result, recipe);
    }

    /**
     * Rewrites the beam entering the forge as attuned, so the essence is seen coming out of the Officiant's fold at the track's end.
     */
    private List<BeamSegment> attunedSegments(net.voxelindustry.voidheart.common.content.beam.BeamResolution resolution, BeamComposition beam)
    {
        if (beam.equals(resolution.result()))
            return resolution.segments();
        return resolution.segments().stream()
                .map(segment -> segment.composition().equals(resolution.result()) ? new BeamSegment(segment.from(), segment.to(), beam) : segment)
                .toList();
    }

    private net.voxelindustry.voidheart.common.content.hoard.PocketHoard.@Nullable Hoard reserveHoard()
    {
        if (reserveKey == null || !(level instanceof ServerLevel server) || net.voxelindustry.voidheart.common.content.hoard.HoardReach.forbidden(server))
            return null;
        return net.voxelindustry.voidheart.common.content.hoard.PocketHoard.get(server.getServer()).of(reserveKey);
    }

    /**
     * @return what the reserve is asked for the part of the recipe the track's untuned energy is attuned to, per aspect, in essence
     */
    private Map<EssenceType, Integer> reserveDraws(ShatterForgeRecipe recipe, BeamComposition result)
    {
        var draws = new LinkedHashMap<EssenceType, Integer>();
        if (reserveKey == null)
            return draws;
        var share = ForgeSelection.reserveShare(result, recipe);
        if (share != null)
            share.forEach((aspect, missing) -> draws.put(aspect, ForgeSelection.reserveDraw(recipe, missing)));
        return draws;
    }

    /**
     * @return the aspects whose part of the recipe the reserve can't pay
     */
    private List<EssenceType> reserveShortOf(ShatterForgeRecipe recipe, BeamComposition result)
    {
        var draws = reserveDraws(recipe, result);
        if (draws.isEmpty())
            return List.of();
        var hoard = reserveHoard();
        return draws.entrySet().stream()
                .filter(entry -> hoard == null || hoard.reserve().amountOf(entry.getKey()) < entry.getValue())
                .map(Map.Entry::getKey)
                .sorted(Comparator.comparing(type -> type.identifier().toString()))
                .toList();
    }

    /**
     * Sets the hoard an Officiant's craft draws its essence from.
     */
    public void supplyFrom(net.voxelindustry.voidheart.common.content.hoard.HoardKey key)
    {
        reserveKey = key;
        setChanged();
    }

    /**
     * The aspects a craft lacks: those whose collectors, with every store and collector their relays reach, can't pay their share. Aspects never share a
     * supply, so each is planned alone.
     */
    private List<EssenceType> unreachedAspects(ShatterForgeRecipe recipe, Map<BlockPos, Integer> contributions, BeamComposition result)
    {
        var byAspect = new LinkedHashMap<EssenceType, List<CollectorDrain>>();
        for (var drain : computeDrains(recipe, contributions))
            byAspect.computeIfAbsent(drain.type(), type -> new ArrayList<>()).add(drain);

        return java.util.stream.Stream.concat(byAspect.entrySet().stream()
                                .filter(entry -> planSupply(entry.getValue()) == null)
                                .map(Map.Entry::getKey),
                        reserveShortOf(recipe, result).stream())
                .distinct()
                .sorted(Comparator.comparing(type -> type.identifier().toString()))
                .toList();
    }

    public List<EssenceType> getUnreachedAspects()
    {
        return unreachedAspects;
    }

    private void drainEssence(ShatterForgeRecipe recipe, Map<BlockPos, Integer> contributions, BeamComposition result)
    {
        var supply = planSupply(computeDrains(recipe, contributions));
        if (supply == null)
            return;

        var hoard = reserveHoard();
        if (hoard != null && level instanceof ServerLevel server)
        {
            var member = pillars.isEmpty() ? null : pillars.getFirst().getPlacer();
            reserveDraws(recipe, result).forEach((aspect, amount) ->
            {
                var taken = (int) hoard.extractEssence(aspect, amount);
                net.voxelindustry.voidheart.common.content.hoard.HoardLogs.essence(server.getServer(), reserveKey, member, net.voxelindustry.voidheart.common.content.hoard.HoardLedger.Kind.TOOK, aspect, taken);
            });
        }

        for (var draw : supply)
        {
            if (draw.source() instanceof IEssenceReceiver store)
                store.extract(draw.type(), draw.amount());
            else if (draw.source() instanceof RavenousCollectorTile collector)
            {
                collector.storage().drain(draw.type(), draw.amount());
                collector.setChanged();
                collector.sync();
            }
            else
                throw new IllegalStateException("A Shatter Forge supply is neither a store nor a collector: " + draw.source());
        }
    }

    /**
     * Tells the item source pillars of a valid structure to raise their items to the beam height, and those no longer feeding it to lower them back.
     */
    private void markSourcePillar(BeamResolution resolution)
    {
        var sources = new ArrayList<BlockPos>();
        if (resolution.isValid())
        {
            for (var source : resolution.itemSources())
            {
                if (level.getBlockEntity(source) instanceof VoidPillarTile)
                    sources.add(source.immutable());
            }
        }
        setSourcePillars(sources);
    }

    private void setSourcePillars(List<BlockPos> sources)
    {
        if (sources.equals(sourcePillars))
            return;

        for (var previous : sourcePillars)
        {
            if (!sources.contains(previous) && level.getBlockEntity(previous) instanceof VoidPillarTile pillarTile)
                pillarTile.clearSourceOfForge(worldPosition);
        }
        sourcePillars = List.copyOf(sources);
        for (var source : sources)
        {
            if (level.getBlockEntity(source) instanceof VoidPillarTile current)
                current.setSourceOfForge(worldPosition);
        }
        setChanged();
    }

    /**
     * @return every pillar ending a track of the build, holding an item or not
     */
    public List<BlockPos> getSourcePillars()
    {
        return sourcePillars;
    }

    /**
     * A collector retunes the whole beam, but only the aspects the craft draws on colour it: the others flow on untuned.
     */
    private static List<BeamSegment> segmentsFor(ShatterForgeRecipe recipe, List<BeamSegment> segments)
    {
        var drawn = recipe.getAspects().keySet();
        return segments.stream()
                .map(segment -> new BeamSegment(segment.from(), segment.to(), segment.composition().untunedExcept(drawn)))
                .toList();
    }

    private void updateBeamState(List<BeamSegment> segments, BeamComposition composition, @Nullable FormationError error)
    {
        updateBeamState(segments, composition, FormationFault.of(error), List.of());
    }

    private void updateBeamState(List<BeamSegment> segments, BeamComposition composition, @Nullable FormationFault fault)
    {
        updateBeamState(segments, composition, fault, List.of());
    }

    private void updateBeamState(List<BeamSegment> segments, BeamComposition composition, @Nullable FormationFault fault, List<EssenceType> unreached)
    {
        updateBeamState(segments, composition, fault == null ? List.of() : List.of(fault), unreached);
    }

    private void updateBeamState(List<BeamSegment> segments, BeamComposition composition, List<FormationFault> faults, List<EssenceType> unreached)
    {
        var changed = !segments.equals(beamSegments) || !composition.equals(beamComposition) || !faults.equals(formationFaults)
                || !unreached.equals(unreachedAspects);

        beamSegments = segments;
        beamComposition = composition;
        formationFaults = List.copyOf(faults);
        unreachedAspects = unreached;

        if (changed && isServer())
        {
            setChanged();
            sync();
        }
    }

    public boolean isPreviewActive()
    {
        return previewPairs >= 0 && !isCrafting && level != null && level.getGameTime() < previewUntil;
    }

    /**
     * First use shows a track that can run the basic recipes, or the track already built when it is longer or closed.
     * Later uses grow an open track by one pair. An old forge shrinks it when sneaking; a new one, whose sneaking use sets its overclock, starts over
     * from the forge's own pair once the track can grow no further.
     */
    public void stepPreview(Player player, boolean shrink)
    {
        var view = new LevelBeamWorldView(level);
        var active = isPreviewActive();
        var frame = tier().frame();

        if (!active)
            previewDirection = ShatterForgeLayout.inferDirection(view, worldPosition, getBlockState().getValue(BlockStateProperties.HORIZONTAL_AXIS), frame);

        var built = ShatterForgeLayout.completeSegments(view, worldPosition, previewDirection, frame);
        var closed = ShatterForgeLayout.isEmitter(view, ShatterForgeLayout.endSlot(worldPosition, previewDirection, built, frame));

        if (!active)
            previewPairs = closed ? built : Math.max(STARTING_TRACK_PAIRS, built);
        else if (shrink)
            previewPairs = Math.max(0, previewPairs - 1);
        else if (tier().maxOverclock() > 0 && (closed ? previewPairs >= built : previewPairs >= frame.maxTrackPairs()))
            previewPairs = 0;
        else if (!closed)
            previewPairs = Math.min(frame.maxTrackPairs(), previewPairs + 1);
        else
            previewPairs = Math.min(built, previewPairs + 1);

        previewUntil = level.getGameTime() + PREVIEW_DURATION_TICKS;
        player.sendOverlayMessage(Component.translatable("voidheart.shatter_forge.preview", previewPairs + 1));

        setChanged();
        sync();
    }

    public BeamComposition getBeamComposition()
    {
        return beamComposition;
    }

    public @Nullable FormationError getFormationError()
    {
        return formationFaults.isEmpty() ? null : formationFaults.getFirst().error();
    }

    /**
     * @return why the build doesn't form or run and where, null while it does
     */
    public @Nullable FormationFault getFormationFault()
    {
        return formationFaults.isEmpty() ? null : formationFaults.getFirst();
    }

    /**
     * @return every fault of the build in the order it was walked, the first the one told first; empty while it forms and runs
     */
    public List<FormationFault> getFormationFaults()
    {
        return formationFaults;
    }

    /**
     * @return whether the item on the source pillar matched no recipe at the last look, while the forge was free to start
     */
    public boolean hasNoRecipe()
    {
        return !isCrafting && stack.isEmpty() && noRecipe;
    }

    /**
     * @return whether a result still lies in the output while another item waits on the source pillar
     */
    public boolean isOutputBlocking()
    {
        return !isCrafting && !stack.isEmpty()
               && sourcePillars.stream().anyMatch(pos -> level.getBlockEntity(pos) instanceof VoidPillarTile source && !source.getStack().isEmpty());
    }

    public Map<EssenceType, Integer> getRequiredAspects()
    {
        return currentRecipe == null ? Map.of() : currentRecipe.getAspects();
    }

    @Override
    public void setStack(ItemStack stack)
    {
        this.stack = stack;
        if (stack.isEmpty())
        {
            ticket = null;
            ticketOwner = null;
            laidPillars = List.of();
        }

        setChanged();
        sync();

        if (isServer() && stack.isEmpty())
            tryStartCrafting();
    }

    public void removeItself()
    {
        unlinkPillars();
        setSourcePillars(List.of());
    }

    /**
     * @param recipe the only recipe to run from now on, or null to let the beam choose again
     */
    public void pin(@Nullable Identifier recipe)
    {
        pinned = recipe;
        if (recipe == null)
            reserveKey = null;
        setChanged();
    }

    /**
     * @param owner whose items the Officiant laid for this craft
     */
    public void setTicket(@Nullable UUID ticket, @Nullable UUID owner)
    {
        this.ticket = ticket;
        this.ticketOwner = ticket == null ? null : owner;
        if (ticket == null)
            laidPillars = List.of();
        setChanged();
    }

    /**
     * Called when a hand or an inserter takes the item off the source pillar. An Officiant's input taken before the forge used it ends that craft: it
     * stops, and its ticket and pin go, so whatever is crafted next is chosen afresh and is the player's own. Once the input is used, or the output is
     * done and waiting, what is taken off the pillar is not the craft's.
     */
    public void sourceTaken()
    {
        if (ticket == null)
            return;
        var used = isCrafting && essencePaid();
        if (used || !isCrafting && !stack.isEmpty())
            return;
        if (isCrafting)
            failCrafting();
        ticket = null;
        ticketOwner = null;
        laidPillars = List.of();
        pinned = null;
        reserveKey = null;
        setChanged();
    }

    /**
     * An Officiant's finished output is its to take back, not an inserter's.
     */
    @Override
    public boolean canExtract()
    {
        return !isOfficiantsResult();
    }

    /**
     * @return whether the output is an Officiant's finished craft that the Officiant under a source pillar still has to take back
     */
    public boolean isOfficiantsResult()
    {
        return !isCrafting && !stack.isEmpty() && sourcePillars.stream().anyMatch(source ->
                level.getBlockEntity(source.below()) instanceof net.voxelindustry.voidheart.common.content.works.OfficiantTile officiant && officiant.holds(ticket));
    }

    /**
     * @return every recipe the build as it stands can run, whatever its input, most demanding first
     */
    public List<ShatterForgeRecipe> runnableRecipes()
    {
        return runnableRecipes(false);
    }

    /**
     * @param fromReserve whether an Officiant's reserve attunes the track's untuned energy to each recipe, as it would for a craft it lays
     */
    public List<ShatterForgeRecipe> runnableRecipes(boolean fromReserve)
    {
        var resolution = BeamResolver.resolve(level, worldPosition);
        if (!resolution.isValid())
            return List.of();

        var all = allRecipes();
        // Each ingredient needs a pillar of its own
        all.removeIf(recipe -> recipe.ingredientCount() > resolution.itemSources().size());
        if (!fromReserve)
            return ForgeSelection.runnable(all, resolution.result(), resolution.totalPairs());
        return all.stream()
                .filter(recipe -> ForgeSelection.fits(recipe, ForgeSelection.attuneFromReserve(resolution.result(), recipe), resolution.totalPairs()))
                .toList();
    }

    /**
     * @return what the build as it stands lacks to run each recipe for an Officiant, by recipe, empty for those it can run
     */
    public Map<ShatterForgeRecipe, List<ForgeLack>> lacks()
    {
        var resolution = BeamResolver.resolve(level, worldPosition);
        var lacks = new java.util.LinkedHashMap<ShatterForgeRecipe, List<ForgeLack>>();
        for (var recipe : everyRecipe())
            lacks.put(recipe, !resolution.isValid() ? List.of(ForgeLack.of(ForgeLack.Kind.BROKEN)) : ForgeSelection.lacks(recipe, resolution.result(),
                    resolution.totalPairs(), resolution.itemSources().size(), tier().frame().manyIngredients()));
        return lacks;
    }

    /**
     * Whether the build can run the recipe and pay it with a hoard's reserve beside its collectors, so an Officiant never lays an input for a craft that
     * would wait.
     */
    public boolean canSupply(ShatterForgeRecipe recipe, net.voxelindustry.voidheart.common.content.hoard.HoardKey scope)
    {
        var resolution = BeamResolver.resolve(level, worldPosition);
        if (!resolution.isValid())
            return false;
        var beam = ForgeSelection.attuneFromReserve(resolution.result(), recipe);
        if (recipe.ingredientCount() > resolution.itemSources().size() || !ForgeSelection.fits(recipe, beam, resolution.totalPairs())
            || !hasEnoughEssence(recipe, resolution.collectorContributions()) || !hasPowerFor(recipe))
            return false;
        var share = ForgeSelection.reserveShare(resolution.result(), recipe);
        if (share == null || !(level instanceof ServerLevel server) || net.voxelindustry.voidheart.common.content.hoard.HoardReach.forbidden(server))
            return false;
        var hoard = net.voxelindustry.voidheart.common.content.hoard.PocketHoard.get(server.getServer()).of(scope);
        return share.entrySet().stream().allMatch(entry -> hoard.reserve().amountOf(entry.getKey()) >= ForgeSelection.reserveDraw(recipe, entry.getValue()));
    }

    /**
     * Whether the build can run the recipe and pay its essence right now, so its input is never laid for a craft that would wait.
     */
    public boolean canSupply(ShatterForgeRecipe recipe)
    {
        var resolution = BeamResolver.resolve(level, worldPosition);
        return resolution.isValid()
                && recipe.ingredientCount() <= resolution.itemSources().size()
                && ForgeSelection.fits(recipe, resolution.result(), resolution.totalPairs())
                && hasEnoughEssence(recipe, resolution.collectorContributions())
                && hasPowerFor(recipe);
    }

    /**
     * A craft that draws void energy, the recipe's own or the overclock's, would wait on a forge no field reaches; its inputs wait in the hoard instead.
     */
    private boolean hasPowerFor(ShatterForgeRecipe recipe)
    {
        if (!tier().drawsPower() || ForgeOverclock.tickDraw(recipe.getPower(), overclock) == 0)
            return true;
        return level instanceof ServerLevel server && net.voxelindustry.voidheart.common.energy.VoidEnergy.available(server, worldPosition) > 0;
    }

    /** Whether a recipe may be forged on an item its placer set: free recipes always, locked ones once the placer finished their research. */
    private boolean mayForge(ShatterForgeRecipe recipe, @Nullable UUID placer)
    {
        if (Knowledge.lockOf(level.registryAccess(), recipe.getId()).isEmpty())
            return true;
        return placer != null && level instanceof ServerLevel server && Knowledge.canUse(server.getServer(), placer, recipe.getId());
    }

    /** Tells whoever set the item, if they are about, what they still need to know to forge it. */
    private void tellLocked(@Nullable UUID placer, ShatterForgeRecipe recipe)
    {
        // Told once for each placer and recipe, not on every look the forge takes, and only counted once they heard it
        if (placer == null || placer.equals(toldPlacer) && recipe.getId().equals(toldRecipe))
            return;
        if (level instanceof ServerLevel server && server.getServer().getPlayerList().getPlayer(placer) instanceof ServerPlayer player)
        {
            Knowledge.canUse(player, recipe.getId());
            toldPlacer = placer;
            toldRecipe = recipe.getId();
        }
    }

    /**
     * Lays a single input on the forge's source pillar, as a recipe of one item takes it.
     */
    public boolean placeInput(ItemStack input, @Nullable UUID placer)
    {
        return placeInputs(List.of(input), placer);
    }

    /**
     * Sets the inputs on the source pillars as a hand would, one to a pillar, in the name of whoever's work it is.
     *
     * @return false when the forge is busy, holds an output, has fewer source pillars than inputs, or any of them holds an item
     */
    public boolean placeInputs(List<ItemStack> inputs, @Nullable UUID placer)
    {
        if (isCrafting || !stack.isEmpty() || inputs.isEmpty() || inputs.stream().anyMatch(ItemStack::isEmpty) || sourcePillars.size() < inputs.size())
            return false;
        var free = new ArrayList<VoidPillarTile>();
        for (var pos : sourcePillars)
        {
            if (!(level.getBlockEntity(pos) instanceof VoidPillarTile source) || !source.getStack().isEmpty())
                return false;
            free.add(source);
        }

        var laid = new ArrayList<BlockPos>();
        for (var i = 0; i < inputs.size(); i++)
        {
            free.get(i).setStack(inputs.get(i).copyWithCount(1), placer);
            laid.add(free.get(i).getBlockPos());
        }
        laidPillars = List.copyOf(laid);
        setChanged();
        return true;
    }

    /**
     * @param owner whose items were laid, so another player's set on a pillar that was filled stays where it is
     * @return what the pillars the last {@link #placeInputs} filled still hold of the owner's, now taken off them; an item set on another pillar stays
     */
    public List<ItemStack> takeLaid(@Nullable UUID owner)
    {
        var taken = new ArrayList<ItemStack>();
        for (var pos : laidPillars)
        {
            if (!(level.getBlockEntity(pos) instanceof VoidPillarTile source))
                continue;
            var found = source.getStack();
            if (found.isEmpty() || !Objects.equals(source.getPlacer(), owner))
                continue;
            source.setStack(ItemStack.EMPTY);
            taken.add(found);
        }
        laidPillars = List.of();
        setChanged();
        return taken;
    }

    /**
     * @return the output, now taken off the forge, which lets the next craft start
     */
    public ItemStack takeOutput()
    {
        var output = stack;
        if (!output.isEmpty())
            setStack(ItemStack.EMPTY);
        return output;
    }

    public void startCrafting()
    {
        var litState = getBlockState().setValue(BlockStateProperties.LIT, true);
        level.setBlockAndUpdate(worldPosition, litState);
        setBlockState(litState);

        for (var pos : this.connectedBlocks)
            level.setBlockAndUpdate(pos, level.getBlockState(pos).setValue(BlockStateProperties.LIT, true));
        for (var linked : getPillars())
            level.setBlockAndUpdate(linked.getBlockPos(), level.getBlockState(linked.getBlockPos()).setValue(BlockStateProperties.LIT, true));

        isCrafting = true;
        play(VoidHeartSounds.FORGE_CHARGE, 1);

        recipeState = currentRecipe.createState();
        hasOutputtedResult = false;
        pace.reset();
        powerStarved = false;

        if (isServer())
            PartialTileSync.syncPart(this, ShatterForgeCraftingSyncElement.IDENTIFIER);

        warmProgress = 0;
    }

    /**
     * Stops a craft that could not finish, and lets its beam be heard dying.
     */
    private void failCrafting()
    {
        play(VoidHeartSounds.FORGE_FAIL, 1);
        stopCrafting();
    }

    private void play(SoundEvent sound, float pitch)
    {
        if (getLevel() instanceof ServerLevel)
            getLevel().playSound(null, getBlockPos(), sound, SoundSource.BLOCKS, 1, pitch);
    }

    private void stopCrafting()
    {
        recipeState = null;
        recipeProgress = 0;
        isCrafting = false;
        warmProgress = 0;

        if (getBlockState().getValue(BlockStateProperties.LIT) && getLevel() != null)
        {
            getLevel().setBlockAndUpdate(getBlockPos(), getBlockState().setValue(BlockStateProperties.LIT, false));

            for (var blockPos : this.connectedBlocks)
            {
                var blockState = getLevel().getBlockState(blockPos);

                if (blockState.hasProperty(BlockStateProperties.LIT))
                    getLevel().setBlockAndUpdate(blockPos, blockState.setValue(BlockStateProperties.LIT, false));
            }

            for (var linked : getPillars())
            {
                var pillarState = getLevel().getBlockState(linked.getBlockPos());
                if (pillarState.is(VoidHeartBlocks.VOID_PILLAR))
                    getLevel().setBlockAndUpdate(linked.getBlockPos(), pillarState.setValue(BlockStateProperties.LIT, false));
            }
        }

        powerStarved = false;
        craftInputs = List.of();
        unlinkPillars();
        setChanged();
        sync();
        PartialTileSync.syncPart(this, ShatterForgeCraftingSyncElement.IDENTIFIER);
    }

    public static void tick(Level world, BlockPos pos, BlockState state, ShatterForgeTile forge)
    {
        if (forge.isClient())
        {
            forge.playParticleEffects();
            forge.tickBeamFormation();
            clientWork.accept(forge);

            // A forge the server holds for want of void energy warms no further here either
            if (forge.isCrafting && !forge.powerStarved && forge.warmProgress < forge.getWarmingTime())
                forge.warmProgress = Math.min(forge.getWarmingTime(), forge.warmProgress + forge.clientPace.advance(forge.speed()));

            return;
        }

        if (!forge.isCrafting)
        {
            if (world.getGameTime() % 20 == 0)
                forge.tryStartCrafting();
            return;
        }

        if (forge.currentRecipe == null || forge.recipeState == null || forge.getPillars().isEmpty())
        {
            forge.failCrafting();
            forge.sync();
            return;
        }

        if (world.getGameTime() % 20 == 0 && !forge.isCraftingStillValid())
        {
            forge.failCrafting();
            return;
        }

        if (!forge.payPower((ServerLevel) world))
            return;

        if (forge.warmProgress < forge.getWarmingTime())
        {
            var litBefore = forge.litRuneCount();
            forge.warmProgress = Math.min(forge.getWarmingTime(), forge.warmProgress + forge.pace.advance(forge.speed()));
            var lit = forge.litRuneCount();
            // Each rune chimes as it lights, a step higher than the last
            if (lit > litBefore)
                forge.play(VoidHeartSounds.FORGE_RUNE, Math.min(2F, 0.8F + 0.1F * (lit - 1)));
            forge.setChanged();
            return;
        }

        if (!forge.recipeState.isCompleted())
        {
            var inputConsumed = forge.essencePaid();
            var held = forge.pillars.stream().map(VoidPillarTile::getStack).toList();

            if (!inputConsumed && assignment(forge.currentRecipe, held) == null)
            {
                forge.failCrafting();
                forge.sync();
                return;
            }

            var step = forge.pace.advance(forge.speed());
            var before = forge.recipeProgress;
            forge.recipeState.tick(step);
            forge.recipeProgress += step;
            // The forge throbs on the beat of its own pace, however many ticks of the recipe an overclocked one runs at once
            if (step > 0 && (before == 0 || (forge.recipeProgress - 1) / HEARTBEAT_TICKS != (before - 1) / HEARTBEAT_TICKS))
                forge.play(VoidHeartSounds.FORGE_HEARTBEAT, 1);
            if (world.getRandom().nextFloat() < CRACKLE_CHANCE)
                forge.play(VoidHeartSounds.FORGE_CRACKLE, 0.8F + world.getRandom().nextFloat() * 0.4F);

            if (!inputConsumed && forge.recipeState.completionDelta() > 0.5F)
            {
                // The items may have been swapped since the craft began: whoever set those taken must be able to forge it too
                if (!forge.mayForgeAll(forge.currentRecipe, forge.pillars))
                {
                    forge.failCrafting();
                    forge.sync();
                    return;
                }
                // The essence is paid as the item shatters, so a shortfall fails the craft while the item is still on its pillar
                var shatterResolution = BeamResolver.resolve(world, pos);
                forge.markSourcePillar(shatterResolution);
                if (shatterResolution.error().isPresent()
                        || !forge.paidFor(forge.currentRecipe, shatterResolution.collectorContributions(), shatterResolution.result()))
                {
                    var faults = shatterResolution.isValid() ? List.of(FormationFault.of(FormationError.NOT_ENOUGH_ESSENCE)) : shatterResolution.faults();
                    forge.updateBeamState(List.of(), BeamComposition.EMPTY, faults, !shatterResolution.isValid() ? List.of()
                            : forge.unreachedAspects(forge.currentRecipe, shatterResolution.collectorContributions(), shatterResolution.result()));
                    forge.failCrafting();
                    forge.sync();
                    return;
                }
                // Each item fills the ingredient the assignment gave it, so ingredients two items could both answer are never left unfilled
                var slots = assignment(forge.currentRecipe, forge.pillars.stream().map(VoidPillarTile::getStack).toList());
                if (slots == null)
                {
                    forge.failCrafting();
                    forge.sync();
                    return;
                }
                forge.drainEssence(forge.currentRecipe, shatterResolution.collectorContributions(), shatterResolution.result());
                for (var i = 0; i < forge.pillars.size(); i++)
                {
                    var linked = forge.pillars.get(i);
                    forge.recipeState.consumeSlotted(ItemStack.class, linked.getStack(), slots[i]);
                    linked.setStack(ItemStack.EMPTY);
                }
                forge.play(VoidHeartSounds.FORGE_SHATTER, 1);
                forge.play(VoidHeartSounds.FORGE_SHATTER_SHARDS, 1);
            }
        }
        else
        {
            if (!forge.hasOutputtedResult)
            {
                var output = forge.recipeState.getOutput(ItemStack.class, 0);
                if (!forge.stack.isEmpty())
                    return;

                var completionResolution = BeamResolver.resolve(world, pos);
                forge.markSourcePillar(completionResolution);
                if (completionResolution.error().isPresent())
                {
                    forge.updateBeamState(List.of(), BeamComposition.EMPTY, completionResolution.faults(), List.of());
                    forge.failCrafting();
                    return;
                }

                forge.stack = output.copy();

                forge.recipeState.complete(world, pos, null);
                forge.hasOutputtedResult = true;
                forge.play(VoidHeartSounds.FORGE_FORGED, 1);
                forge.play(VoidHeartSounds.FORGE_FORGED_RING, 1);
                forge.setChanged();
            }

            forge.stopCrafting();
        }
        forge.sync();
    }

    @Override
    public void setLevel(Level world)
    {
        super.setLevel(world);

        // Called on world load
        sync();
    }

    @Override
    protected void loadAdditional(ValueInput tag)
    {
        super.loadAdditional(tag);

        stack = tag.read("stack", ItemStack.OPTIONAL_CODEC).orElse(ItemStack.EMPTY);
        recipeProgress = tag.getIntOr("recipeProgress", 0);
        warmProgress = tag.getIntOr("warmProgress", 0);
        beamSegments = tag.read("beamSegments", BeamSegment.CODEC.listOf()).orElse(List.of());
        beamComposition = tag.read("beamComposition", BeamComposition.CODEC).orElse(BeamComposition.EMPTY);
        drainingCollectors = tag.read("drainingCollectors", BlockPos.CODEC.listOf()).orElse(List.of());
        // Forges saved before they kept every fault kept the first alone, and before faults were placed the error's name alone
        formationFaults = tag.read("formationFaults", FormationFault.CODEC.listOf())
                .or(() -> tag.read("formationFault", FormationFault.CODEC).map(List::of))
                .orElseGet(() ->
        {
            var legacy = FormationFault.of(parseError(tag.getStringOr("formationError", "")));
            return legacy == null ? List.of() : List.of(legacy);
        });
        unreachedAspects = tag.read("unreachedAspects", EssenceRegistry.ASPECT_CODEC.listOf()).orElse(List.of());
        isCrafting = tag.getBooleanOr("isCrafting", false);
        hasOutputtedResult = tag.getBooleanOr("hasOutputtedResult", false);

        connectedMonolithCount = tag.getIntOr("connectedMonolithCount", 0);
        pairs = tag.read("pairs", ShatterForgeLayout.Pair.CODEC.listOf()).orElse(List.of());

        // Forges saved before they took several pillars kept one of each
        pillarPositions = tag.read("pillarPositions", BlockPos.CODEC.listOf())
                .orElseGet(() -> tag.getBooleanOr("hasPillar", false) ? List.of(BlockPos.of(tag.getLongOr("pillarPos", 0L))) : List.of());
        sourcePillars = tag.read("sourcePillars", BlockPos.CODEC.listOf())
                .orElseGet(() -> tag.getBooleanOr("hasSourcePillar", false) ? List.of(BlockPos.of(tag.getLongOr("sourcePillarPos", 0L))) : List.of());
        craftInputs = tag.read("craftInputs", ItemStack.OPTIONAL_CODEC.listOf()).orElse(List.of());
        overclock = tag.getIntOr("overclock", 0);
        powerStarved = tag.getBooleanOr("powerStarved", false);
        pace.set(tag.getDoubleOr("pace", 0));
        pillars.clear();

        previewPairs = tag.getIntOr("previewPairs", -1);
        previewDirection = Direction.from3DDataValue(tag.getByteOr("previewDirection", (byte) Direction.NORTH.get3DDataValue()));
        previewUntil = tag.getLongOr("previewUntil", 0L);
        pinned = tag.read("pinned", Identifier.CODEC).orElse(null);
        ticket = tag.read("works_ticket", UUIDUtil.CODEC).orElse(null);
        ticketOwner = tag.read("works_ticket_owner", UUIDUtil.CODEC).orElse(null);
        laidPillars = tag.read("works_laid", BlockPos.CODEC.listOf()).orElse(List.of());
        reserveKey = tag.read("reserve_key", net.voxelindustry.voidheart.common.content.hoard.HoardKey.CODEC).orElse(null);

        if (isServer())
        {
            if (isCrafting)
            {
                this.recipeState = RecipeState.load(VoidHeartRecipes.SHATTER_FORGE_CATEGORY, tag.childOrEmpty("recipeState"));

                if (recipeState != null)
                    this.currentRecipe = (ShatterForgeRecipe) recipeState.getRecipe();
            }
            else if (recipeState != null)
                recipeState = null;
        }
    }

    @Override
    protected void saveAdditional(ValueOutput tag)
    {
        tag.store("stack", ItemStack.OPTIONAL_CODEC, stack);
        tag.putInt("recipeProgress", recipeProgress);
        tag.putInt("warmProgress", warmProgress);
        tag.store("beamSegments", BeamSegment.CODEC.listOf(), beamSegments);
        tag.store("beamComposition", BeamComposition.CODEC, beamComposition);
        tag.store("drainingCollectors", BlockPos.CODEC.listOf(), drainingCollectors);
        if (!formationFaults.isEmpty())
            tag.store("formationFaults", FormationFault.CODEC.listOf(), formationFaults);
        tag.store("unreachedAspects", EssenceRegistry.ASPECT_CODEC.listOf(), unreachedAspects);
        tag.putBoolean("isCrafting", isCrafting);
        tag.putInt("connectedMonolithCount", connectedMonolithCount);
        tag.putBoolean("hasOutputtedResult", hasOutputtedResult);
        tag.store("pairs", ShatterForgeLayout.Pair.CODEC.listOf(), pairs);

        tag.store("pillarPositions", BlockPos.CODEC.listOf(), pillarPositions);
        tag.store("sourcePillars", BlockPos.CODEC.listOf(), sourcePillars);
        tag.store("craftInputs", ItemStack.OPTIONAL_CODEC.listOf(), craftInputs);
        tag.putInt("overclock", overclock);
        tag.putBoolean("powerStarved", powerStarved);
        tag.putDouble("pace", pace.carried());

        tag.putInt("previewPairs", previewPairs);
        tag.putByte("previewDirection", (byte) previewDirection.get3DDataValue());
        tag.putLong("previewUntil", previewUntil);
        if (pinned != null)
            tag.store("pinned", Identifier.CODEC, pinned);
        if (ticket != null)
            tag.store("works_ticket", UUIDUtil.CODEC, ticket);
        if (ticketOwner != null)
            tag.store("works_ticket_owner", UUIDUtil.CODEC, ticketOwner);
        if (!laidPillars.isEmpty())
            tag.store("works_laid", BlockPos.CODEC.listOf(), laidPillars);
        if (reserveKey != null)
            tag.store("reserve_key", net.voxelindustry.voidheart.common.content.hoard.HoardKey.CODEC, reserveKey);

        if (isCrafting && recipeState != null)
            recipeState.save(tag.child("recipeState"));

        super.saveAdditional(tag);
    }

    private static FormationError parseError(String name)
    {
        try
        {
            return FormationError.valueOf(name);
        }
        catch (IllegalArgumentException e)
        {
            return null;
        }
    }

    /**
     * @return the pillars the craft under way takes from, found again from their positions after a reload
     */
    private List<VoidPillarTile> getPillars()
    {
        if (pillars.isEmpty() && !pillarPositions.isEmpty() && level != null)
        {
            for (var pos : pillarPositions)
            {
                if (level.getBlockEntity(pos) instanceof VoidPillarTile pillarTile)
                    pillars.add(pillarTile);
            }
            // A pillar gone while unloaded leaves the craft short
            if (pillars.size() != pillarPositions.size())
                pillars.clear();
        }
        return pillars;
    }

    private double speed()
    {
        return ForgeOverclock.speed(overclock);
    }

    /**
     * Pays a working tick's void energy: an overclocked forge's, or a recipe's that draws power, nothing on an old forge.
     *
     * @return whether the tick is paid for and the craft may go on
     */
    private boolean payPower(ServerLevel server)
    {
        var need = tier().drawsPower() ? ForgeOverclock.tickDraw(currentRecipe.getPower(), overclock) : 0;
        var paid = credit.pay(need, amount -> net.voxelindustry.voidheart.common.energy.VoidEnergy.draw(server, worldPosition, amount));
        // A weak supply only slows the craft, paying every few ticks; starved means nothing came at all, so the flag doesn't flip tick by tick
        var starved = !paid && credit.lastDrawn() == 0;
        if (starved != powerStarved)
        {
            powerStarved = starved;
            setChanged();
            sync();
        }
        return paid;
    }

    @Override
    public Optional<TileSyncElement<?>> getSyncElement(Identifier identifier)
    {
        if (identifier.equals(ShatterForgeCraftingSyncElement.IDENTIFIER))
        {
            if (recipeState != null)
                return Optional.of(new ShatterForgeCraftingSyncElement(craftInputs, recipeState.getOutput(ItemStack.class, 0)));
            else
                return Optional.of(new ShatterForgeCraftingSyncElement(List.of(), ItemStack.EMPTY));
        }
        return Optional.empty();
    }

    @Override
    public void receiveSyncElement(TileSyncElement<?> element)
    {
        if (element.getIdentifier().equals(ShatterForgeCraftingSyncElement.IDENTIFIER))
        {
            var shatterForgeCrafting = (ShatterForgeCraftingSyncElement) element;

            clientRecipeInputs = shatterForgeCrafting.ingredients();
            clientRecipeOutput = shatterForgeCrafting.result();
        }
    }

    @Override
    public Codec<?> getSyncElementCodec(Identifier identifier)
    {
        if (identifier.equals(ShatterForgeCraftingSyncElement.IDENTIFIER))
            return ShatterForgeCraftingSyncElement.CODEC;
        return null;
    }

    @Override
    public Collection<Identifier> getAllSyncElements()
    {
        return syncElements;
    }


    @Override
    public void preRemoveSideEffects(BlockPos pos, BlockState state)
    {
        // The finished output of an Officiant's craft goes back to it rather than to the ground, so the craft isn't made again
        if (!isCrafting)
        {
            for (var source : sourcePillars)
            {
                if (net.voxelindustry.voidheart.common.content.works.OfficiantTile.handOver(level, source.below(), ticket, stack))
                {
                    stack = ItemStack.EMPTY;
                    break;
                }
            }
        }
        removeItself();
        Containers.dropItemStack(level, pos.getX() + 0.5, pos.getY() + 0.5, pos.getZ() + 0.5, getStack());
        super.preRemoveSideEffects(pos, state);
    }

    /**
     * A failed reactor's pulse breaks the craft off, keeping what lies on the pillars.
     */
    @Override
    public void struckByPulse()
    {
        if (isCrafting)
            failCrafting();
        setChanged();
    }
}
