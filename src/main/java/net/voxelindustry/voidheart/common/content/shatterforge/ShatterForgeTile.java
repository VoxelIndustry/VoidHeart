package net.voxelindustry.voidheart.common.content.shatterforge;

import net.voxelindustry.voidheart.common.content.beam.BeamComposition;
import net.voxelindustry.voidheart.common.content.beam.BeamResolution;
import net.voxelindustry.voidheart.common.content.beam.BeamResolver;
import net.voxelindustry.voidheart.common.content.beam.BeamSegment;
import net.voxelindustry.voidheart.common.content.beam.FormationError;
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
import net.minecraft.core.Direction.Axis;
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
import net.voxelindustry.voidheart.common.content.essence.EssenceType;
import net.voxelindustry.voidheart.common.content.repair.ExperienceSkullTile;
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
import java.util.Collection;
import java.util.Comparator;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;
import java.util.UUID;

import static java.util.Collections.singletonList;

public class ShatterForgeTile extends TileBase implements PillarLinkedTile, PartialSyncedTile, SingleStackExtractable
{
    @Getter
    private ItemStack stack = ItemStack.EMPTY;

    private VoidPillarTile pillar;
    private VoidPillarTile candidatePillar;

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
    @Getter
    private RecipeState recipeState;
    private boolean hasOutputtedResult;

    private int recipeProgress;
    @Getter
    private boolean isCrafting;

    @Getter
    private int warmProgress;

    private final List<BlockPos> connectedBlocks = new ArrayList<>();
    private FormationError formationError;
    @Getter
    private List<BeamSegment> beamSegments = List.of();
    private BeamComposition beamComposition = BeamComposition.EMPTY;
    /**
     * Collectors the current recipe draws essence from.
     */
    @Getter
    private List<BlockPos> drainingCollectors = List.of();
    /**
     * Experience skulls the current recipe draws experience from.
     */
    @Getter
    private List<BlockPos> drainingSkulls = List.of();
    /**
     * Experience held by the skulls of the last resolved structure.
     */
    @Getter
    private int availableExperience;

    private int connectedMonolithCount;
    private Direction trackDirection;
    private BlockPos sourcePillarPos;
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
     * The client's sounds, installed by the client registrar so the server never loads them.
     */
    public static Consumer<ShatterForgeTile> clientSounds = tile ->
    {
    };

    ////////////
    // CLIENT //
    ////////////

    @Getter
    private ItemStack clientRecipeInput = ItemStack.EMPTY;
    @Getter
    private ItemStack clientRecipeOutput = ItemStack.EMPTY;
    private BlockPos pillarPos;
    private final long[] runeHeartbeats = new long[ShatterForgeLayout.MAX_TRACK_PAIRS * 4];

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

    private final BlockPos.MutableBlockPos particlePosCache = new BlockPos.MutableBlockPos();

    private void playParticleEffects()
    {
        if (connectedMonolithCount != 0)
        {
            var gameTime = getLevel().getGameTime();
            var litRunes = Math.min(litRuneCount(), runeHeartbeats.length);
            particlePosCache.set(getBlockPos());
            for (int i = 0; i < litRunes; i++)
            {
                if (gameTime - runeHeartbeats[i] > 2)
                {
                    runeHeartbeats[i] = gameTime;
                    getLevel().addParticle(new ShatterForgeRuneParticleEffect(getBlockState().getValue(BlockStateProperties.HORIZONTAL_AXIS), getBlockPos(), i),
                            particlePosCache.getX() + 0.5,
                            particlePosCache.getY() + 1.5,
                            particlePosCache.getZ() + 0.5,
                            0,
                            0,
                            0);
                }
                particlePosCache.move(trackDirection, 3);
            }
        }

        if (isCrafting && recipeProgress > 1 && pillarPos != null && !clientRecipeOutput.isEmpty())
        {
            var beamY = getBlockPos().getY() + BEAM_HEIGHT;
            for (var segment : itemPath())
            {
                for (int i = 0; i < 2; i++)
                {
                    getLevel().addParticle(new ShatterForgeItemParticleEffect(clientRecipeInput, clientRecipeOutput),
                            segment.from().getX() + 0.5,
                            beamY,
                            segment.from().getZ() + 0.5,
                            segment.to().getX() + 0.5,
                            beamY,
                            segment.to().getZ() + 0.5);
                }
            }

            for (var skullPos : drainingSkulls)
                playExperienceParticles(skullPos, beamY);
        }
    }

    /**
     * Experience falls from its skull into the beam below, then travels the beam into the forge.
     */
    private void playExperienceParticles(BlockPos skullPos, double beamY)
    {
        var cell = new BlockPos(skullPos.getX(), getBlockPos().getY(), skullPos.getZ());
        addExperienceParticle(skullPos.getX() + 0.5, skullPos.getY() + 0.4, skullPos.getZ() + 0.5, cell.getX() + 0.5, beamY, cell.getZ() + 0.5);

        var through = segmentThrough(cell);
        if (through == null)
            return;
        addExperienceParticle(cell.getX() + 0.5, beamY, cell.getZ() + 0.5, through.to().getX() + 0.5, beamY, through.to().getZ() + 0.5);
        for (var segment : pathFrom(through.to()))
            addExperienceParticle(segment.from().getX() + 0.5, beamY, segment.from().getZ() + 0.5, segment.to().getX() + 0.5, beamY, segment.to().getZ() + 0.5);
    }

    private void addExperienceParticle(double fromX, double fromY, double fromZ, double toX, double toY, double toZ)
    {
        if (fromX == toX && fromY == toY && fromZ == toZ)
            return;
        getLevel().addParticle(VoidHeart.SHATTER_FORGE_EXPERIENCE_PARTICLE, fromX, fromY, fromZ, toX, toY, toZ);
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
     * Beam segments the input item travels through, from its pillar to the forge.
     */
    private List<BeamSegment> itemPath()
    {
        return pathFrom(pillarPos);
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
        if (!isCrafting || trackDirection == null)
            return 0;
        if (getWarmingTime() == 0)
            return connectedMonolithCount + 1;
        return (int) Math.ceil((connectedMonolithCount + 1) * Math.min(1F, warmProgress / (float) getWarmingTime()));
    }

    public boolean isRuneLit(int index)
    {
        return index < litRuneCount();
    }

    public void runeHeartbeat(int index)
    {
        if (index < runeHeartbeats.length && level != null)
            runeHeartbeats[index] = level.getGameTime();
    }

    @Override
    public void removePillar(VoidPillarTile pillar)
    {
        if (this.getPillar() != pillar)
            return;

        this.pillar = null;
        this.pillarPos = null;
        if (this.isCrafting)
            failCrafting();
    }

    @Override
    public void onPillarStackChanged(VoidPillarTile pillar)
    {
        if (isServer() && !isCrafting && this.getPillar() == pillar)
            tryStartCrafting();
    }

    private void unlinkPillar()
    {
        if (pillar != null)
            pillar.removeAltar(getBlockPos());
        pillar = null;
        pillarPos = null;
    }

    private void tryStartCrafting()
    {
        // The output slot must be emptied before the next craft starts
        if (isCrafting || level == null || !stack.isEmpty())
            return;

        if (isStructureCorrect())
        {
            if (pillar != candidatePillar)
                unlinkPillar();

            pillar = candidatePillar;
            pillarPos = pillar.getBlockPos();
            pillar.addAltar(getBlockPos());

            startCrafting();
            setChanged();
            sync();
        }
        else
            unlinkPillar();
    }


    private boolean isStructureCorrect()
    {
        connectedBlocks.clear();
        candidatePillar = null;
        currentRecipe = null;
        noRecipe = false;

        var resolution = BeamResolver.resolve(level, worldPosition);
        markSourcePillar(resolution);
        if (resolution.error().isPresent())
        {
            updateBeamState(List.of(), BeamComposition.EMPTY, resolution.error().get());
            return false;
        }

        if (resolution.itemSource().isEmpty() || !(level.getBlockEntity(resolution.itemSource().get()) instanceof VoidPillarTile pillarTile))
        {
            updateBeamState(List.of(), BeamComposition.EMPTY, FormationError.NO_PILLAR_AT_END);
            return false;
        }

        var inputStack = pillarTile.getStack();
        var found = inputStack.isEmpty() ? List.<ShatterForgeRecipe>of() : VoidHeartRecipes.SHATTER_FORGE_CATEGORY.findRecipes(inputStack).toList();
        noRecipe = !inputStack.isEmpty() && found.isEmpty();
        // Only what whoever set the item knows how to forge, as an altar asks of whoever lays its catalyst
        var matching = found.stream().filter(recipe -> mayForge(recipe, pillarTile.getPlacer())).toList();
        if (!found.isEmpty() && matching.isEmpty())
        {
            tellLocked(pillarTile.getPlacer(), found.getFirst());
            updateBeamState(resolution.segments(), resolution.result(), FormationError.RESEARCH_LOCKED);
            return false;
        }
        toldPlacer = null;
        toldRecipe = null;

        if (matching.isEmpty())
        {
            updateBeamState(resolution.segments(), resolution.result(), null);
            return false;
        }

        availableExperience = totalExperience(resolution.experienceSources());
        var choice = ForgeSelection.choose(matching, resolution.result(), resolution.totalPairs(), pinned,
                recipe -> hasEnoughEssence(recipe, resolution.collectorContributions()),
                recipe -> planExperience(recipe, resolution.experienceSources()) != null);

        var selected = choice.recipe();
        if (selected == null)
        {
            updateBeamState(resolution.segments(), resolution.result(), choice.error());
            return false;
        }

        updateBeamState(segmentsFor(selected, resolution.segments()), resolution.result(), null);
        collectLitBlocks(resolution.structureBlocks());
        updateDrainingCollectors(selected, resolution.collectorContributions());
        updateDrainingSkulls(selected, resolution.experienceSources());
        requestCollectorFeeds(selected, resolution.collectorContributions());

        var axis = getBlockState().getValue(BlockStateProperties.HORIZONTAL_AXIS);
        var front = axis == Axis.Z ? Direction.NORTH : Direction.WEST;
        trackDirection = level.getBlockState(worldPosition.below().relative(front)).is(VoidHeartBlocks.VOID_CONDUIT) ? front : front.getOpposite();

        candidatePillar = pillarTile;
        currentRecipe = selected;
        connectedMonolithCount = resolution.totalPairs();
        return true;
    }

    private boolean isCraftingStillValid()
    {
        var resolution = BeamResolver.resolve(level, worldPosition);
        markSourcePillar(resolution);
        if (resolution.error().isPresent())
        {
            updateBeamState(List.of(), BeamComposition.EMPTY, resolution.error().get());
            return false;
        }

        var linkedPillar = getPillar();
        if (linkedPillar == null || resolution.itemSource().isEmpty() || !resolution.itemSource().get().equals(linkedPillar.getBlockPos()))
        {
            updateBeamState(List.of(), BeamComposition.EMPTY, FormationError.NO_PILLAR_AT_END);
            return false;
        }

        FormationError error = null;
        if (resolution.totalPairs() + 1 < currentRecipe.getMonolithCount())
            error = FormationError.TOO_FEW_MONOLITH;
        else if (!resolution.result().satisfies(currentRecipe.getAspects()))
            error = FormationError.MISSING_ASPECTS;
        else if (!hasEnoughEssence(currentRecipe, resolution.collectorContributions()))
            error = FormationError.NOT_ENOUGH_ESSENCE;
        else if (planExperience(currentRecipe, resolution.experienceSources()) == null)
            error = FormationError.NOT_ENOUGH_EXPERIENCE;

        availableExperience = totalExperience(resolution.experienceSources());
        updateBeamState(segmentsFor(currentRecipe, resolution.segments()), resolution.result(), error);
        if (error != null)
            return false;

        connectedMonolithCount = resolution.totalPairs();
        collectLitBlocks(resolution.structureBlocks());
        updateDrainingCollectors(currentRecipe, resolution.collectorContributions());
        updateDrainingSkulls(currentRecipe, resolution.experienceSources());
        requestCollectorFeeds(currentRecipe, resolution.collectorContributions());
        for (var pos : connectedBlocks)
        {
            var state = level.getBlockState(pos);
            if (!state.getValue(BlockStateProperties.LIT))
                level.setBlockAndUpdate(pos, state.setValue(BlockStateProperties.LIT, true));
        }
        return true;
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
     * Share of a collector drain taken from a storage behind it, through the relays.
     */
    private record SupplyDraw(IEssenceReceiver storage, EssenceType type, int amount)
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
     * Collectors holding less than their drain show their relays feeding them from storages while the craft goes on.
     */
    private void requestCollectorFeeds(ShatterForgeRecipe recipe, Map<BlockPos, Integer> contributions)
    {
        for (var drain : computeDrains(recipe, contributions))
        {
            if (drain.collector().storage().amount() < drain.amount())
                drain.collector().requestFeed(level.getGameTime() + 40);
        }
    }

    private record ExperienceDraw(ExperienceSkullTile skull, int amount)
    {
    }

    private int totalExperience(List<BlockPos> sources)
    {
        var total = 0;
        for (var source : sources)
        {
            if (level.getBlockEntity(source) instanceof ExperienceSkullTile skull)
                total += skull.getExperience();
        }
        return total;
    }

    /**
     * The least filled skulls are emptied first.
     *
     * @return null when the skulls do not hold enough experience
     */
    @Nullable
    private List<ExperienceDraw> planExperience(ShatterForgeRecipe recipe, List<BlockPos> sources)
    {
        var missing = recipe.getExperience();
        var draws = new ArrayList<ExperienceDraw>();
        if (missing <= 0)
            return draws;

        var skulls = new ArrayList<ExperienceSkullTile>();
        for (var source : sources)
        {
            if (level.getBlockEntity(source) instanceof ExperienceSkullTile skull && skull.getExperience() > 0)
                skulls.add(skull);
        }
        skulls.sort(Comparator.comparingInt(ExperienceSkullTile::getExperience));

        for (var skull : skulls)
        {
            var taken = Math.min(missing, skull.getExperience());
            draws.add(new ExperienceDraw(skull, taken));
            missing -= taken;
            if (missing == 0)
                return draws;
        }
        return null;
    }

    private void drainExperience(List<ExperienceDraw> plan)
    {
        for (var draw : plan)
        {
            draw.skull().setExperience(draw.skull().getExperience() - draw.amount());
            draw.skull().setChanged();
        }
    }

    /**
     * Kept after the craft stops, like the collectors, while the experience flows into the beam.
     */
    private void updateDrainingSkulls(ShatterForgeRecipe recipe, List<BlockPos> sources)
    {
        var plan = planExperience(recipe, sources);
        var skulls = plan == null ? List.<BlockPos>of() : plan.stream()
                .map(draw -> draw.skull().getBlockPos().immutable())
                .sorted()
                .toList();
        if (skulls.equals(drainingSkulls))
            return;

        drainingSkulls = skulls;
        setChanged();
        sync();
    }

    public int getRequiredExperience()
    {
        return currentRecipe == null ? 0 : currentRecipe.getExperience();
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
     * What each collector lacks is taken from the storages reachable through its relays, nearest first.
     *
     * @return null when the storages cannot cover every collector
     */
    @Nullable
    private List<SupplyDraw> planSupply(List<CollectorDrain> drains)
    {
        var draws = new ArrayList<SupplyDraw>();
        var reserved = new HashMap<Reservation, Integer>();
        for (var drain : drains)
        {
            var missing = drain.amount() - drain.collector().storage().amount();
            if (missing <= 0)
                continue;

            for (var storage : RelayNetwork.suppliers(level, drain.collector().getBlockPos(), drain.type()).values())
            {
                var reservation = new Reservation(storage.essencePool(), drain.type());
                var taken = Math.min(missing, storage.amountOf(drain.type()) - reserved.getOrDefault(reservation, 0));
                if (taken <= 0)
                    continue;

                reserved.merge(reservation, taken, Integer::sum);
                draws.add(new SupplyDraw(storage, drain.type(), taken));
                missing -= taken;
                if (missing == 0)
                    break;
            }
            if (missing > 0)
                return null;
        }
        return draws;
    }

    private boolean hasEnoughEssence(ShatterForgeRecipe recipe, Map<BlockPos, Integer> contributions)
    {
        return planSupply(computeDrains(recipe, contributions)) != null;
    }

    private void drainEssence(ShatterForgeRecipe recipe, Map<BlockPos, Integer> contributions)
    {
        var drains = computeDrains(recipe, contributions);
        var supply = planSupply(drains);
        if (supply == null)
            return;

        for (var draw : supply)
            draw.storage().extract(draw.type(), draw.amount());
        for (var drain : drains)
        {
            drain.collector().storage().drain(drain.type(), drain.amount());
            drain.collector().setChanged();
            drain.collector().sync();
        }
    }

    /**
     * Tells the item source pillar of a valid structure to raise its item to the beam height, and the previous one to
     * lower it back.
     */
    private void markSourcePillar(BeamResolution resolution)
    {
        BlockPos source = null;
        if (resolution.isValid() && resolution.itemSource().isPresent() && level.getBlockEntity(resolution.itemSource().get()) instanceof VoidPillarTile)
            source = resolution.itemSource().get();
        setSourcePillar(source);
    }

    private void setSourcePillar(BlockPos source)
    {
        if (Objects.equals(source, sourcePillarPos))
            return;

        if (sourcePillarPos != null && level.getBlockEntity(sourcePillarPos) instanceof VoidPillarTile previous)
            previous.clearSourceOfForge(worldPosition);
        sourcePillarPos = source;
        if (source != null && level.getBlockEntity(source) instanceof VoidPillarTile current)
            current.setSourceOfForge(worldPosition);
        setChanged();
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

    private void updateBeamState(List<BeamSegment> segments, BeamComposition composition, FormationError error)
    {
        var changed = !segments.equals(beamSegments) || !composition.equals(beamComposition) || error != formationError;

        beamSegments = segments;
        beamComposition = composition;
        formationError = error;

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
     * Later uses grow an open track by one monolith pair, or shrink it when sneaking.
     */
    public void stepPreview(Player player, boolean shrink)
    {
        var view = new LevelBeamWorldView(level);
        var active = isPreviewActive();

        if (!active)
            previewDirection = ShatterForgeLayout.inferDirection(view, worldPosition, getBlockState().getValue(BlockStateProperties.HORIZONTAL_AXIS));

        var built = ShatterForgeLayout.completeSegments(view, worldPosition, previewDirection);
        var closed = ShatterForgeLayout.isEmitter(view, ShatterForgeLayout.endSlot(worldPosition, previewDirection, built));

        if (!active)
            previewPairs = closed ? built : Math.max(STARTING_TRACK_PAIRS, built);
        else if (shrink)
            previewPairs = Math.max(0, previewPairs - 1);
        else if (!closed)
            previewPairs = Math.min(ShatterForgeLayout.MAX_TRACK_PAIRS, previewPairs + 1);

        previewUntil = level.getGameTime() + PREVIEW_DURATION_TICKS;
        player.sendOverlayMessage(Component.translatable("voidheart.shatter_forge.preview", previewPairs + 1));

        setChanged();
        sync();
    }

    public BeamComposition getBeamComposition()
    {
        return beamComposition;
    }

    public FormationError getFormationError()
    {
        return formationError;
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
        return !isCrafting && !stack.isEmpty() && sourcePillarPos != null
               && level.getBlockEntity(sourcePillarPos) instanceof VoidPillarTile source && !source.getStack().isEmpty();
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
            ticket = null;

        setChanged();
        sync();

        if (isServer() && stack.isEmpty())
            tryStartCrafting();
    }

    public void removeItself()
    {
        unlinkPillar();
        setSourcePillar(null);
    }

    /**
     * @param recipe the only recipe to run from now on, or null to let the beam choose again
     */
    public void pin(@Nullable Identifier recipe)
    {
        pinned = recipe;
        setChanged();
    }

    public void setTicket(@Nullable UUID ticket)
    {
        this.ticket = ticket;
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
        var used = isCrafting && recipeState != null && !recipeState.getIngredientConsumed(ItemStack.class, 0).isEmpty();
        if (used || !isCrafting && !stack.isEmpty())
            return;
        if (isCrafting)
            failCrafting();
        ticket = null;
        pinned = null;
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
     * @return whether the output is an Officiant's finished craft that the Officiant under the source pillar still has to take back
     */
    public boolean isOfficiantsResult()
    {
        return !isCrafting && !stack.isEmpty() && sourcePillarPos != null
                && level.getBlockEntity(sourcePillarPos.below()) instanceof net.voxelindustry.voidheart.common.content.works.OfficiantTile officiant
                && officiant.holds(ticket);
    }

    /**
     * @return every recipe the build as it stands can run, whatever its input, most demanding first
     */
    public List<ShatterForgeRecipe> runnableRecipes()
    {
        var resolution = BeamResolver.resolve(level, worldPosition);
        if (!resolution.isValid())
            return List.of();

        var all = new ArrayList<ShatterForgeRecipe>(VoidHeartRecipes.SHATTER_FORGE_CATEGORY.getRecipes());
        all.addAll(VoidHeartRecipes.SHATTER_FORGE_CATEGORY.getVanillaRecipes());
        return ForgeSelection.runnable(all, resolution.result(), resolution.totalPairs());
    }

    /**
     * Whether the build can run the recipe and pay its essence and experience right now, so its input is never laid for a craft that would wait.
     */
    public boolean canSupply(ShatterForgeRecipe recipe)
    {
        var resolution = BeamResolver.resolve(level, worldPosition);
        return resolution.isValid()
                && ForgeSelection.fits(recipe, resolution.result(), resolution.totalPairs())
                && hasEnoughEssence(recipe, resolution.collectorContributions())
                && planExperience(recipe, resolution.experienceSources()) != null;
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
     * Sets an input on the source pillar as a hand would, in the name of whoever's work it is.
     *
     * @return false when the forge is busy, holds an output, or has no empty source pillar
     */
    public boolean placeInput(ItemStack input, @Nullable UUID placer)
    {
        if (isCrafting || !stack.isEmpty() || input.isEmpty() || sourcePillarPos == null)
            return false;
        if (!(level.getBlockEntity(sourcePillarPos) instanceof VoidPillarTile source) || !source.getStack().isEmpty())
            return false;

        source.setStack(input.copyWithCount(1), placer);
        return true;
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
        level.setBlockAndUpdate(getPillar().getBlockPos(), level.getBlockState(getPillar().getBlockPos()).setValue(BlockStateProperties.LIT, true));

        isCrafting = true;
        play(VoidHeartSounds.FORGE_CHARGE, 1);

        recipeState = currentRecipe.createState();
        hasOutputtedResult = false;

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

            if (getPillar() != null)
            {
                var pillarState = getLevel().getBlockState(getPillar().getBlockPos());
                if (pillarState.is(VoidHeartBlocks.VOID_PILLAR))
                    getLevel().setBlockAndUpdate(getPillar().getBlockPos(), pillarState.setValue(BlockStateProperties.LIT, false));
            }
        }

        unlinkPillar();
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
            clientSounds.accept(forge);

            if (forge.isCrafting && forge.warmProgress < forge.getWarmingTime())
                forge.warmProgress++;

            return;
        }

        if (!forge.isCrafting)
        {
            if (world.getGameTime() % 20 == 0)
                forge.tryStartCrafting();
            return;
        }

        if (forge.currentRecipe == null || forge.recipeState == null || forge.getPillar() == null)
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

        if (forge.warmProgress < forge.getWarmingTime())
        {
            var litBefore = forge.litRuneCount();
            forge.warmProgress++;
            var lit = forge.litRuneCount();
            // Each rune chimes as it lights, a step higher than the last
            if (lit > litBefore)
                forge.play(VoidHeartSounds.FORGE_RUNE, Math.min(2F, 0.8F + 0.1F * (lit - 1)));
            forge.setChanged();
            return;
        }

        var recipeInput = forge.currentRecipe.getRecipeInputs(ItemStack.class).get(0);

        if (!forge.recipeState.isCompleted())
        {
            var inputConsumed = !forge.recipeState.getIngredientConsumed(ItemStack.class, 0).isEmpty();

            if (!inputConsumed && !recipeInput.matchWithQuantity(forge.pillar.getStack()))
            {
                forge.failCrafting();
                forge.sync();
                return;
            }

            forge.recipeState.tick(1);
            forge.recipeProgress++;
            if (forge.recipeProgress % HEARTBEAT_TICKS == 1)
                forge.play(VoidHeartSounds.FORGE_HEARTBEAT, 1);
            if (world.getRandom().nextFloat() < CRACKLE_CHANCE)
                forge.play(VoidHeartSounds.FORGE_CRACKLE, 0.8F + world.getRandom().nextFloat() * 0.4F);

            if (!inputConsumed && forge.recipeState.completionDelta() > 0.5F)
            {
                // The item may have been swapped since the craft began: whoever set the one taken must be able to forge it too
                if (!forge.mayForge(forge.currentRecipe, forge.pillar.getPlacer()))
                {
                    forge.failCrafting();
                    forge.sync();
                    return;
                }
                forge.recipeState.consumeSlotless(ItemStack.class, forge.pillar.getStack());
                forge.pillar.setStack(ItemStack.EMPTY);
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
                var enoughEssence = forge.hasEnoughEssence(forge.currentRecipe, completionResolution.collectorContributions());
                var experiencePlan = forge.planExperience(forge.currentRecipe, completionResolution.experienceSources());
                if (completionResolution.error().isPresent() || !enoughEssence || experiencePlan == null)
                {
                    var error = completionResolution.error().orElse(enoughEssence ? FormationError.NOT_ENOUGH_EXPERIENCE : FormationError.NOT_ENOUGH_ESSENCE);
                    forge.updateBeamState(List.of(), BeamComposition.EMPTY, error);
                    forge.failCrafting();
                    return;
                }

                forge.drainEssence(forge.currentRecipe, completionResolution.collectorContributions());
                forge.drainExperience(experiencePlan);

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
        drainingSkulls = tag.read("drainingSkulls", BlockPos.CODEC.listOf()).orElse(List.of());
        formationError = tag.getStringOr("formationError", "").isEmpty() ? null : parseError(tag.getStringOr("formationError", ""));
        isCrafting = tag.getBooleanOr("isCrafting", false);
        hasOutputtedResult = tag.getBooleanOr("hasOutputtedResult", false);

        connectedMonolithCount = tag.getIntOr("connectedMonolithCount", 0);
        trackDirection = Direction.from3DDataValue(tag.getByteOr("trackDirection", (byte) 0));

        pillarPos = tag.getBooleanOr("hasPillar", false) ? BlockPos.of(tag.getLongOr("pillarPos", 0L)) : null;
        sourcePillarPos = tag.getBooleanOr("hasSourcePillar", false) ? BlockPos.of(tag.getLongOr("sourcePillarPos", 0L)) : null;

        previewPairs = tag.getIntOr("previewPairs", -1);
        previewDirection = Direction.from3DDataValue(tag.getByteOr("previewDirection", (byte) Direction.NORTH.get3DDataValue()));
        previewUntil = tag.getLongOr("previewUntil", 0L);
        pinned = tag.read("pinned", Identifier.CODEC).orElse(null);
        ticket = tag.read("works_ticket", UUIDUtil.CODEC).orElse(null);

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
        tag.store("drainingSkulls", BlockPos.CODEC.listOf(), drainingSkulls);
        tag.putString("formationError", formationError == null ? "" : formationError.name());
        tag.putBoolean("isCrafting", isCrafting);
        tag.putInt("connectedMonolithCount", connectedMonolithCount);
        tag.putBoolean("hasOutputtedResult", hasOutputtedResult);

        if (trackDirection != null)
            tag.putByte("trackDirection", (byte) trackDirection.ordinal());

        var savedPillarPos = pillar != null ? pillar.getBlockPos() : pillarPos;
        tag.putBoolean("hasPillar", savedPillarPos != null);
        if (savedPillarPos != null)
            tag.putLong("pillarPos", savedPillarPos.asLong());

        tag.putBoolean("hasSourcePillar", sourcePillarPos != null);
        if (sourcePillarPos != null)
            tag.putLong("sourcePillarPos", sourcePillarPos.asLong());

        tag.putInt("previewPairs", previewPairs);
        tag.putByte("previewDirection", (byte) previewDirection.get3DDataValue());
        tag.putLong("previewUntil", previewUntil);
        if (pinned != null)
            tag.store("pinned", Identifier.CODEC, pinned);
        if (ticket != null)
            tag.store("works_ticket", UUIDUtil.CODEC, ticket);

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

    private VoidPillarTile getPillar()
    {
        if (pillar == null && pillarPos != null && level != null && level.getBlockEntity(pillarPos) instanceof VoidPillarTile pillarTile)
            pillar = pillarTile;
        return pillar;
    }

    @Override
    public Optional<TileSyncElement<?>> getSyncElement(Identifier identifier)
    {
        if (identifier.equals(ShatterForgeCraftingSyncElement.IDENTIFIER))
        {
            if (recipeState != null)
                return Optional.of(new ShatterForgeCraftingSyncElement(recipeState.getInput(ItemStack.class, 0), recipeState.getOutput(ItemStack.class, 0)));
            else
                return Optional.of(new ShatterForgeCraftingSyncElement(ItemStack.EMPTY, ItemStack.EMPTY));
        }
        return Optional.empty();
    }

    @Override
    public void receiveSyncElement(TileSyncElement<?> element)
    {
        if (element.getIdentifier().equals(ShatterForgeCraftingSyncElement.IDENTIFIER))
        {
            var shatterForgeCrafting = (ShatterForgeCraftingSyncElement) element;

            clientRecipeInput = shatterForgeCrafting.ingredient();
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
        if (!isCrafting && sourcePillarPos != null
                && net.voxelindustry.voidheart.common.content.works.OfficiantTile.handOver(level, sourcePillarPos.below(), ticket, stack))
            stack = ItemStack.EMPTY;
        removeItself();
        Containers.dropItemStack(level, pos.getX() + 0.5, pos.getY() + 0.5, pos.getZ() + 0.5, getStack());
        super.preRemoveSideEffects(pos, state);
    }
}
