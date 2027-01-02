package net.voxelindustry.voidheart.common.content.abomination.organ;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.NonNullList;
import net.minecraft.core.UUIDUtil;
import net.minecraft.core.particles.DustParticleOptions;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.Containers;
import net.minecraft.util.Prediction;
import net.minecraft.world.ContainerHelper;
import net.minecraft.world.WorldlyContainer;
import net.minecraft.world.entity.EntitySpawnReason;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.ContainerData;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.storage.ValueInput;
import net.minecraft.world.level.storage.ValueOutput;
import net.minecraft.world.phys.Vec3;
import net.voxelindustry.steamlayer.tile.TileBase;
import net.voxelindustry.voidheart.common.advancement.Milestone;
import net.voxelindustry.voidheart.common.content.abomination.Abomination;
import net.voxelindustry.voidheart.common.content.abomination.AbominationBalance;
import net.voxelindustry.voidheart.common.content.abomination.AbominationContent;
import net.voxelindustry.voidheart.common.content.abomination.AbominationDesign;
import net.voxelindustry.voidheart.common.content.abomination.AbominationPart;
import net.voxelindustry.voidheart.common.content.abomination.AbominationRoster;
import net.voxelindustry.voidheart.common.content.abomination.BloodTier;
import net.voxelindustry.voidheart.common.content.abomination.BodyShape;
import net.voxelindustry.voidheart.common.content.abomination.Calling;
import net.voxelindustry.voidheart.common.content.abomination.FrameForm;
import net.voxelindustry.voidheart.common.content.abomination.FrameItem;
import net.voxelindustry.voidheart.common.content.abomination.FrameSize;
import net.voxelindustry.voidheart.common.content.abomination.MakingIngredients;
import net.voxelindustry.voidheart.common.content.abomination.MakingRules;
import net.voxelindustry.voidheart.common.content.abomination.OrganStop;
import net.voxelindustry.voidheart.common.content.abomination.ReagentItem;
import net.voxelindustry.voidheart.common.content.abomination.jar.GlassJarItem;
import net.voxelindustry.voidheart.common.content.conquest.factory.ScoreWriting;
import net.voxelindustry.voidheart.common.content.essence.EssenceRegistry;
import net.voxelindustry.voidheart.common.content.essence.EssenceType;
import net.voxelindustry.voidheart.common.content.essence.IEssenceReceiver;
import net.voxelindustry.voidheart.common.content.research.Knowledge;
import net.voxelindustry.voidheart.common.curse.Corruption;
import net.voxelindustry.voidheart.common.setup.VoidHeartItems;
import net.voxelindustry.voidheart.common.setup.VoidHeartSounds;
import org.jspecify.annotations.Nullable;

import java.util.ArrayList;
import java.util.EnumSet;
import java.util.List;
import java.util.Set;
import java.util.UUID;
import java.util.function.Predicate;

import static net.voxelindustry.voidheart.VoidHeart.MODID;

/**
 * An Amalgamation Organ's console: a frame, the reagents for its parts and an empty glass jar lie in it, and its calling, stops and seed are set from its
 * screen. Played, it draws its maker's blood into the font and the frame's essence from relays, bar by bar, and once the hymn closes what it made fills
 * the jar.
 * <p>
 * The hymn only plays on while its maker stands at the font with blood to spare and the essence keeps pace. Short of either it holds its note, and held
 * {@link AbominationBalance#HOLD_TICKS} it spoils: the blood and essence are lost, the frame and reagents stay.
 * <p>
 * With no frame and the Shoulder Eye's three reagents laid, it plays the first small making instead, and a Shoulder Eye rises from the font.
 */
public class AmalgamationOrganTile extends TileBase implements WorldlyContainer, IEssenceReceiver
{
    public static final int FRAME    = 0;
    public static final int REAGENT  = 1;
    public static final int REAGENTS = 7;
    public static final int JAR      = REAGENT + REAGENTS;
    public static final int SLOTS    = JAR + 1;

    public static final int DATA_RANKS           = 0;
    public static final int DATA_TICK            = 1;
    public static final int DATA_TOTAL           = 2;
    public static final int DATA_DRAUGHTS        = 3;
    public static final int DATA_DRAUGHTS_NEEDED = 4;
    public static final int DATA_ESSENCE         = 5;
    public static final int DATA_ESSENCE_NEEDED  = 6;
    public static final int DATA_SEED_LOW        = 7;
    public static final int DATA_SEED_HIGH       = 8;
    public static final int DATA_STOPS           = 9;
    /** Why the laid making can't be played, as bits: {@link MakingRules.Refusal} ordinals, then the organ's own from {@link #REFUSE_NO_FRAME}. */
    public static final int DATA_REFUSALS        = 10;
    /**
     * 0 while idle, 1 while the hymn plays on, 2 while it holds its note; the blood over that, then {@link #STATE_VIEWER_MAKES}, {@link #STATE_VIEWER_STANDS} and
     * {@link #STATE_VIEWER_WRITES} for each viewer.
     */
    public static final int DATA_STATE           = 11;
    public static final int DATA_HELD            = 12;
    public static final int DATA_CALLING         = 13;
    /** The bottled blood standing in the font, its {@link FontBlood} ordinal over its draughts' eight bits. */
    public static final int DATA_FONT            = 14;
    /** The refusal bits past the sixteen {@link #DATA_REFUSALS} carries, as a menu's data travels in shorts. */
    public static final int DATA_REFUSALS_HIGH   = 15;
    public static final int DATA_SHAPE           = 16;
    public static final int DATA_COUNT           = 17;

    // Past the rules' thirteen refusals; the menu sends them in two shorts, DATA_REFUSALS and DATA_REFUSALS_HIGH
    public static final int REFUSE_NO_FRAME       = 1 << 13;
    public static final int REFUSE_NO_FONT        = 1 << 14;
    public static final int REFUSE_STRAY_REAGENT  = 1 << 15;
    public static final int REFUSE_NOT_RESEARCHED = 1 << 16;
    public static final int REFUSE_PLAYING        = 1 << 17;
    public static final int REFUSE_NO_JAR         = 1 << 18;
    /** The laid body is to stand upright, which its maker hasn't studied. */
    public static final int REFUSE_UNKNOWN_SHAPE  = 1 << 19;
    /** A score is written on leather, and its writer carries none. */
    public static final int REFUSE_NO_LEATHER     = 1 << 20;

    public static final int BUTTON_STOP   = 0;
    public static final int BUTTON_RECAST = 10;
    public static final int BUTTON_CALLING = 20;
    public static final int BUTTON_SHAPE  = 21;
    public static final int BUTTON_PLAY   = 30;
    public static final int BUTTON_BREAK  = 40;
    /** The roster's dismissals, one per frame size, handled by the menu since they act on the viewer's roster rather than the organ. */
    public static final int BUTTON_DISMISS = 50;
    /** Likewise one per place, writing its creature's design out as a soldier's score. */
    public static final int BUTTON_WRITE   = 60;

    public static final int STATE_VIEWER_MAKES = 1 << 4;
    /** The viewer has studied how to stand a body upright. */
    public static final int STATE_VIEWER_STANDS = 1 << 5;
    /** The viewer has studied how to write a soldier's score. */
    public static final int STATE_VIEWER_WRITES = 1 << 6;

    /** Sent to clients as the hymn closes, so they draw the body into the jar. */
    public static final int EVENT_CLOSE = 1;

    // The breath out of a sounding pipe's mouth, in blocks a tick
    private static final double BREATH_SPEED  = 0.075;
    private static final double BREATH_SPREAD = 0.02;
    private static final double BREATH_RISE   = 0.012;
    private static final int    BREATH_PUFFS  = 2;
    private static final float  BREATH_PITCH  = 0.8F;
    private static final int    DRONE_TICKS   = 30;
    private static final double RIPPLE_LIFT   = 0.005;

    /** Seeds are kept to 30 bits, so they cross to the screen in two halves of a menu's short data. */
    private static final int SEED_BITS = 15;
    private static final int SEED_MASK = (1 << SEED_BITS) - 1;

    /** What stands a body upright. */
    public static final Identifier  IN_OUR_IMAGE  = Identifier.fromNamespaceAndPath(MODID, "in_our_image");
    private static final Identifier MAKER_OF_LIFE = Identifier.fromNamespaceAndPath(MODID, "maker_of_life");
    private static final Identifier SHOULDER_EYE  = Identifier.fromNamespaceAndPath(MODID, "shoulder_eye");
    private static final Identifier QUICKENED     = Identifier.fromNamespaceAndPath(MODID, "quickened_blood");
    private static final Identifier ICHOR         = Identifier.fromNamespaceAndPath(MODID, "ichor");

    private final NonNullList<ItemStack> items = NonNullList.withSize(SLOTS, ItemStack.EMPTY);

    // Set from the screen
    private final Set<OrganStop> stops   = EnumSet.noneOf(OrganStop.class);
    private       int            seed;
    private       Calling        calling = Calling.COMPANION;
    private       BodyShape      shape   = BodyShape.BEAST;

    // The making under way, if any
    private @Nullable UUID               maker;
    private @Nullable AbominationDesign  making;
    private           boolean            lesson;
    private           int                tick;
    private           int                total;
    private           int                draughts;
    private           int                draughtsNeeded;
    private           int                essence;
    private           int                essenceNeeded;
    private           int                held;

    // The ranks its ghosts show after a sneaking use, and until when
    private int  previewRanks;
    private long previewUntil;

    // Server only, refreshed now and then
    private int       ranks;
    private boolean   font;
    private FontBlood fontBlood = FontBlood.EMPTY;
    private int       fontDraughts;
    private boolean   holding;

    // Client only, for the renderer
    private           long              syncedAt;
    private @Nullable AbominationDesign lastMaking;
    private @Nullable AbominationDesign closing;
    private           long              closedAt = Long.MIN_VALUE;

    private final ContainerData data = new ContainerData()
    {
        @Override
        public int get(int index)
        {
            return switch (index)
            {
                case DATA_RANKS -> ranks;
                case DATA_TICK -> tick;
                case DATA_TOTAL -> total;
                case DATA_DRAUGHTS -> draughts;
                case DATA_DRAUGHTS_NEEDED -> draughtsNeeded;
                case DATA_ESSENCE -> essence;
                case DATA_ESSENCE_NEEDED -> essenceNeeded;
                case DATA_SEED_LOW -> seed & SEED_MASK;
                case DATA_SEED_HIGH -> seed >>> SEED_BITS & SEED_MASK;
                case DATA_STOPS -> stopBits();
                case DATA_STATE -> (isPlaying() ? (holding ? 2 : 1) : 0) | playingBlood().ordinal() << 2;
                case DATA_HELD -> held;
                case DATA_CALLING -> calling.ordinal();
                case DATA_SHAPE -> shape.ordinal();
                case DATA_FONT -> packFont(fontBlood, fontDraughts);
                default -> 0;
            };
        }

        @Override
        public void set(int index, int value)
        {
        }

        @Override
        public int getCount()
        {
            return DATA_COUNT;
        }
    };

    public AmalgamationOrganTile(BlockPos pos, BlockState state)
    {
        super(AbominationContent.AMALGAMATION_ORGAN_TILE, pos, state);
    }

    public ContainerData data()
    {
        return data;
    }

    public boolean isPlaying()
    {
        return maker != null;
    }

    public boolean makes(Player player)
    {
        return player.getUUID().equals(maker);
    }

    /** What the state carries for one viewer alone, as {@link #DATA_STATE} bits. */
    public int viewerState(ServerPlayer viewer)
    {
        return (makes(viewer) ? STATE_VIEWER_MAKES : 0)
               | (Knowledge.hasCompleted(viewer.level().getServer(), viewer.getUUID(), IN_OUR_IMAGE) ? STATE_VIEWER_STANDS : 0)
               | (ScoreWriting.writes(viewer) ? STATE_VIEWER_WRITES : 0);
    }

    public int ranks()
    {
        return ranks;
    }

    public boolean hasFont()
    {
        return font;
    }

    /** Whether a making under way waits on its maker, its blood, its essence or its organ. */
    public boolean isHolding()
    {
        return isPlaying() && holding;
    }

    private Direction facing()
    {
        return getBlockState().getValue(AmalgamationOrganBlock.FACING);
    }

    public BlockPos fontPos()
    {
        return OrganLayout.font(worldPosition, facing());
    }

    /** How many ranks its ghosts show, none once they have faded or while it plays. */
    public int previewRanks()
    {
        return !isPlaying() && level != null && level.getGameTime() < previewUntil ? previewRanks : 0;
    }

    /** Shows the pipes and font the next size of frame lacks, then at each use the next size round. */
    public void stepPreview(Player player)
    {
        survey();
        previewRanks = previewRanks() == 0 ? Math.min(OrganLayout.MAX_RANKS, ranks + 1) : previewRanks % OrganLayout.MAX_RANKS + 1;
        previewUntil = level.getGameTime() + AbominationBalance.ORGAN_PREVIEW_TICKS;
        var whole = ranks >= previewRanks && font ? ".whole" : "";
        player.sendOverlayMessage(Component.translatable("voidheart.organ.preview." + previewRanks + whole));
        setChanged();
        sync();
    }

    // Ticking ---------------------------------------------------------------------------------------------------------

    public static void tick(Level level, BlockPos pos, BlockState state, AmalgamationOrganTile organ)
    {
        if (!(level instanceof ServerLevel serverLevel))
            return;
        if (level.getGameTime() % 20 == 0 || organ.isPlaying())
            organ.survey();
        if (organ.isPlaying())
            organ.play(serverLevel);
    }

    /** Counts the ranks standing behind the console and looks for the font before it. */
    public void survey()
    {
        if (level == null)
            return;
        ranks = OrganLayout.ranks(worldPosition, facing(), place -> level.getBlockState(place).getBlock() instanceof OrganPipeBlock pipe ? pipe.grade() : 0);
        if (!level.isClientSide())
            dressRanks(ranks);
        var fontState = level.getBlockState(fontPos());
        font = fontState.getBlock() instanceof OrganFontBlock;
        fontBlood = font ? OrganFontBlock.blood(fontState) : FontBlood.EMPTY;
        fontDraughts = font ? OrganFontBlock.draughts(fontState) : 0;
    }

    /** Cases the pipes behind the console to it, sets each column's mouth, and spills the standing ranks' flesh forward, the console included. */
    private void dressRanks(int standing)
    {
        dress(worldPosition, OrganLayout.creep(0, standing), false);
        for (int rank = 1; rank <= OrganLayout.MAX_RANKS; rank++)
            for (var place : OrganLayout.rank(worldPosition, facing(), rank))
            {
                join(place);
                dress(place, OrganLayout.creep(rank, standing), place.getY() - worldPosition.getY() == OrganLayout.mouthHeight(rank));
            }
    }

    private void join(BlockPos place)
    {
        var state = level.getBlockState(place);
        if (!(state.getBlock() instanceof OrganPipeBlock))
            return;
        var joined = OrganPipeBlock.cased(state, worldPosition, facing(), place);
        if (joined != state)
            level.setBlock(place, joined, Block.UPDATE_CLIENTS);
    }

    private void unjoin(BlockPos place)
    {
        var state = level.getBlockState(place);
        if (state.getBlock() instanceof OrganPipeBlock)
            level.setBlock(place, state.setValue(OrganPipeBlock.CASE, OrganPipeBlock.CasePart.NONE).setValue(OrganPipeBlock.FOOT, false), Block.UPDATE_CLIENTS);
    }

    private void dress(BlockPos place, int creep, boolean mouth)
    {
        var state = level.getBlockState(place);
        if (!state.hasProperty(OrganPipeBlock.CREEP))
            return;
        var dressed = state.setValue(OrganPipeBlock.CREEP, creep);
        if (dressed.hasProperty(OrganPipeBlock.MOUTH))
            dressed = dressed.setValue(OrganPipeBlock.MOUTH, mouth);
        if (dressed != state)
            level.setBlock(place, dressed, Block.UPDATE_CLIENTS);
    }

    /** The font's blood and draughts as one menu value. */
    public static int packFont(FontBlood blood, int draughts)
    {
        return blood.ordinal() << 8 | draughts & 0xFF;
    }

    public static FontBlood fontBloodOf(int packed)
    {
        int ordinal = packed >> 8 & 0x3;
        return ordinal < FontBlood.values().length ? FontBlood.values()[ordinal] : FontBlood.EMPTY;
    }

    public static int fontDraughtsOf(int packed)
    {
        return packed & 0xFF;
    }

    private void play(ServerLevel level)
    {
        var player = maker == null ? null : level.getServer().getPlayerList().getPlayer(maker);
        var fontCenter = Vec3.atBottomCenterOf(fontPos()).add(0, 0.8, 0);
        // Bottled blood stands in the font, so its maker may go about their business; their own is only bled standing by it
        var blood = playingBlood();
        boolean bottled = blood != BloodTier.MAKER;
        boolean online = player != null && player.isAlive();
        boolean present = online && (bottled || player.level() == level && player.position().distanceTo(fontCenter.subtract(0, 0.8, 0)) <= AbominationBalance.FONT_REACH);
        boolean standing = font && ranks >= (making == null ? 1 : making.size().ranks());
        // Another organ may have filled the place this making was started for: it holds rather than take that body's place
        boolean placeFree = making == null || AbominationRoster.get(level.getServer())
                .placeFor(maker, making.size(), making.calling(), AbominationRoster.openTo(level.getServer(), maker)).isPresent();
        boolean fed = essence >= (long) essenceNeeded * (tick + 1) / total;

        boolean draws = MakingRules.drawsOn(tick, draughtsNeeded, total) && draughts < draughtsNeeded;
        boolean bled = !draws || (bottled ? FontBlood.heldFor(blood, fontBlood, fontDraughts) > 0
                : present && player.getHealth() > AbominationBalance.MAKER_FLOOR_HEALTH + AbominationBalance.MAKER_DRAUGHT_HEALTH);

        boolean wasHolding = holding;
        if (present && standing && placeFree && fed && bled)
        {
            if (draws && bottled)
                pour(level, fontCenter, blood);
            else if (draws)
                bleed(level, player, fontCenter);
            var notes = notesAt(tick);
            OrganPipes.send(level, worldPosition, tick, ranks, notes);
            for (var note : notes)
                sound(level, note);
            holding = false;
            held = 0;
            tick++;
            if (tick >= total)
                finish(level, player, fontCenter);
            else if (wasHolding || tick % OrganHymn.BEAT == 0)
                sync();
            setChanged();
            return;
        }

        holding = true;
        if (!wasHolding)
            sync();
        held++;
        if (held % 40 == 1)
            OrganPipes.send(level, worldPosition, tick, ranks, List.of(new OrganHymn.Note(OrganHymn.Voice.PEDAL, 0, DRONE_TICKS)));
        if (held >= AbominationBalance.HOLD_TICKS)
            spoil(level, player);
        setChanged();
    }

    /**
     * Breathes a note out of the mouth of the pipe its pitch picks, in the rank that carries its voice, while the players near hear the pipe itself
     * from {@link OrganPipes}; a pedal note shivers the font.
     */
    private void sound(ServerLevel level, OrganHymn.Note note)
    {
        var voice = note.voice();
        level.playSound(null, worldPosition, VoidHeartSounds.ORGAN_BREATH, SoundSource.BLOCKS, voice == OrganHymn.Voice.PEDAL ? 0.5F : 0.25F,
                Math.clamp(note.pitch() * BREATH_PITCH, 0.5F, 2F));

        var facing = facing();
        var mouth = OrganLayout.mouth(worldPosition, facing, OrganLayout.voiceRank(voice, ranks), OrganLayout.pipeFor(note.semitone()));
        var out = Vec3.atLowerCornerOf(facing.getUnitVec3i());
        var random = level.getRandom();
        int puffs = voice == OrganHymn.Voice.PEDAL ? BREATH_PUFFS + 1 : BREATH_PUFFS;
        for (int puff = 0; puff < puffs; puff++)
        {
            double speed = BREATH_SPEED * (0.75 + random.nextDouble() * 0.5);
            level.sendParticles(AbominationContent.ORGAN_BREATH, mouth.x, mouth.y, mouth.z, 0, out.x * speed + (random.nextDouble() - 0.5) * BREATH_SPREAD,
                    BREATH_RISE * (0.5 + random.nextDouble()), out.z * speed + (random.nextDouble() - 0.5) * BREATH_SPREAD, 1);
        }
        level.sendParticles(AbominationContent.ORGAN_GLINT, mouth.x, mouth.y, mouth.z, 1, 0, 0, 0, 0);

        if (voice == OrganHymn.Voice.PEDAL)
        {
            var font = fontPos();
            level.sendParticles(AbominationContent.FONT_RIPPLE, font.getX() + 0.5, font.getY() + OrganLayout.FONT_SURFACE + RIPPLE_LIFT, font.getZ() + 0.5,
                    1, 0, 0, 0, 0);
            level.playSound(null, font, VoidHeartSounds.ORGAN_WET, SoundSource.BLOCKS, 0.5F, 0.6F);
        }
    }

    private void bleed(ServerLevel level, ServerPlayer player, Vec3 fontCenter)
    {
        player.setHealth(player.getHealth() - AbominationBalance.MAKER_DRAUGHT_HEALTH);
        draughts++;
        level.playSound(null, player.blockPosition(), SoundEvents.PLAYER_HURT_SWEET_BERRY_BUSH, SoundSource.PLAYERS, 0.8F, 0.7F);
        var from = player.position().add(0, player.getBbHeight() * 0.6, 0);
        var blood = new DustParticleOptions(0x6E0B12, 1.2F);
        for (int step = 0; step <= 8; step++)
        {
            var at = from.lerp(fontCenter, step / 8D);
            level.sendParticles(blood, at.x, at.y, at.z, 2, 0.05, 0.05, 0.05, 0);
        }
    }

    /** Draws a draught of the bottled blood standing in the font into the making. */
    private void pour(ServerLevel level, Vec3 fontCenter, BloodTier blood)
    {
        if (!OrganFontBlock.draw(level, fontPos()))
            return;
        draughts++;
        survey();
        level.playSound(null, fontPos(), SoundEvents.HONEY_DRINK.value(), SoundSource.BLOCKS, 0.6F, 0.5F);
        var dust = new DustParticleOptions(blood == BloodTier.ICHOR ? 0xD8A62A : 0x5A0610, 1.1F);
        level.sendParticles(dust, fontCenter.x, fontCenter.y + 0.1, fontCenter.z, 4, 0.15, 0.2, 0.15, 0);
    }

    private void finish(ServerLevel level, @Nullable ServerPlayer player, Vec3 fontCenter)
    {
        var rise = Vec3.atBottomCenterOf(fontPos().above());
        if (lesson)
        {
            var eye = new ItemEntity(level, rise.x, rise.y, rise.z, new ItemStack(VoidHeartItems.SHOULDER_EYE));
            eye.setDeltaMovement(0, 0.15, 0);
            level.addFreshEntity(eye);
            for (int slot = REAGENT; slot < JAR; slot++)
                if (!items.get(slot).isEmpty())
                    items.get(slot).shrink(1);
            if (player != null)
                Corruption.raise(player, AbominationBalance.LESSON_CORRUPTION);
        }
        else if (making != null && maker != null)
        {
            var body = Abomination.typeOf(making.size()).create(level, EntitySpawnReason.MOB_SUMMONED);
            if (body != null)
            {
                body.snapTo(rise.x, rise.y, rise.z, facing().toYRot(), 0);
                // By id, so a making closed while its maker is away is still theirs
                body.formFor(making, maker);
                body.setPersistenceRequired();
                // It takes shape in the jar laid for it; only played to its close by an operator with no jar laid does it rise from the font
                boolean jarred = isEmptyJar(items.get(JAR));
                if (jarred)
                    items.set(JAR, GlassJarItem.holding(body));
                else
                {
                    level.addFreshEntity(body);
                    body.settle(level);
                }
                var roster = AbominationRoster.get(level.getServer());
                // Closed by an operator with no place left, it takes its size's own
                if (roster.claim(maker, making.size(), making.calling(), AbominationRoster.openTo(level.getServer(), maker), body.getUUID()).isEmpty())
                    roster.keep(maker, making.size(), body.getUUID());
                // Known from the start, so that one released before it is next seen still has its loss listed
                body.sight(jarred);
                made(level, making, maker);
            }
            items.get(FRAME).shrink(1);
            for (int slot = REAGENT; slot < JAR; slot++)
                if (!items.get(slot).isEmpty())
                    items.get(slot).shrink(1);
            if (player != null)
                Corruption.raise(player, MakingRules.corruption(making));
        }

        if (lesson)
            level.sendParticles(ParticleTypes.REVERSE_PORTAL, fontCenter.x, fontCenter.y + 0.4, fontCenter.z, 40, 0.3, 0.4, 0.3, 0.05);
        else
            level.blockEvent(worldPosition, getBlockState().getBlock(), EVENT_CLOSE, 0);
        level.playSound(null, fontPos(), SoundEvents.SCULK_SHRIEKER_SHRIEK, SoundSource.BLOCKS, 0.7F, 0.6F);
        seed = newSeed(level);
        reset();
    }

    /** What a making closed was, for its maker's advancements. */
    private static void made(ServerLevel level, AbominationDesign making, UUID maker)
    {
        var server = level.getServer();
        Milestone.CREATURE_MADE.reach(server, maker);
        if (making.size() == FrameSize.LARGE)
            Milestone.CREATURE_LARGE.reach(server, maker);
        if (making.blood() == BloodTier.ICHOR)
            Milestone.CREATURE_ICHOR.reach(server, maker);
        switch (making.form().kind())
        {
            // An addon's form is none of the mod's own
            case null ->
            {
            }
            case FLESH -> Milestone.CREATURE_FLESH.reach(server, maker);
            case EARTH -> Milestone.CREATURE_EARTH.reach(server, maker);
            case METAL -> Milestone.CREATURE_METAL.reach(server, maker);
            case WRAITH -> Milestone.CREATURE_WRAITH.reach(server, maker);
        }
    }

    private void spoil(ServerLevel level, @Nullable ServerPlayer player)
    {
        level.playSound(null, worldPosition, SoundEvents.NOTE_BLOCK_BASS.value(), SoundSource.BLOCKS, 2F, 0.5F);
        level.playSound(null, fontPos(), SoundEvents.HONEY_BLOCK_BREAK, SoundSource.BLOCKS, 1F, 0.5F);
        if (player != null)
            player.sendOverlayMessage(Component.translatable("voidheart.organ.spoiled"));
        reset();
    }

    private void reset()
    {
        maker = null;
        making = null;
        lesson = false;
        tick = 0;
        total = 0;
        draughts = 0;
        draughtsNeeded = 0;
        essence = 0;
        essenceNeeded = 0;
        held = 0;
        holding = false;
        setChanged();
        sync();
    }

    // The screen --------------------------------------------------------------------------------------------------------

    /** Acts on a button pressed on a viewer's screen. */
    public void press(ServerPlayer player, int button)
    {
        if (button == BUTTON_BREAK)
        {
            if (makes(player) && level instanceof ServerLevel server)
                spoil(server, player);
            return;
        }
        if (isPlaying() || level == null)
            return;
        if (button >= BUTTON_STOP && button < BUTTON_STOP + OrganStop.values().length)
        {
            var stop = OrganStop.values()[button - BUTTON_STOP];
            if (!stops.remove(stop))
                stops.add(stop);
        }
        else if (button == BUTTON_RECAST)
            seed = newSeed(level);
        else if (button == BUTTON_CALLING)
            calling = nextCalling(calling, ScoreWriting.writes(player));
        else if (button == BUTTON_SHAPE)
            shape = shape == BodyShape.BEAST ? BodyShape.BIPED : BodyShape.BEAST;
        else if (button == BUTTON_PLAY)
            start(player);
        setChanged();
    }

    /**
     * Sets the organ to a design and lays what the player carries of its frame, reagents and an empty jar, leaving out what they lack. What lies in it already
     * stays if the design asks for it and otherwise goes back to them. Its blood is still theirs to pour.
     */
    public void layAgain(ServerPlayer player, AbominationDesign design)
    {
        if (isPlaying() || level == null)
            return;
        stops.clear();
        stops.addAll(design.stops());
        calling = design.calling().built() ? design.calling() : Calling.COMPANION;
        shape = design.shape();
        seed = (int) (design.seed() & (1 << 2 * SEED_BITS) - 1);

        var lacking = new ArrayList<>(design.parts());
        for (int slot = REAGENT; slot < JAR; slot++)
        {
            var laid = items.get(slot);
            var paid = lacking.stream().filter(part -> MakingIngredients.pays(design, part, laid)).findFirst();
            if (paid.isPresent())
                lacking.remove(paid.get());
            else
                handBack(player, slot);
        }
        if (!MakingIngredients.isFrameOf(design, items.get(FRAME)))
        {
            handBack(player, FRAME);
            layCarried(player, FRAME, stack -> MakingIngredients.isFrameOf(design, stack));
        }
        for (var part : lacking)
            for (int slot = REAGENT; slot < JAR; slot++)
                if (items.get(slot).isEmpty())
                {
                    layCarried(player, slot, stack -> MakingIngredients.pays(design, part, stack));
                    break;
                }
        // A jar filled by the last making goes back too, or no other could be laid
        if (!isEmptyJar(items.get(JAR)))
        {
            handBack(player, JAR);
            layCarried(player, JAR, AmalgamationOrganTile::isEmptyJar);
        }
        setChanged();
    }

    private void handBack(ServerPlayer player, int slot)
    {
        var laid = removeItemNoUpdate(slot);
        if (!laid.isEmpty())
            player.getInventory().placeItemBackInInventory(laid, Prediction.SERVER_ONLY);
    }

    /** Lays one of the first carried stack that fits in an empty slot. */
    private void layCarried(ServerPlayer player, int slot, Predicate<ItemStack> fits)
    {
        for (var carried : player.getInventory().getNonEquipmentItems())
            if (!carried.isEmpty() && fits.test(carried))
            {
                setItem(slot, carried.split(1));
                return;
            }
    }

    /**
     * The next calling the organ offers after this one, round again to the first.
     *
     * @param writes whether whoever asks can write a soldier's score
     */
    public static Calling nextCalling(Calling calling, boolean writes)
    {
        var callings = Calling.values();
        for (int step = 1; step <= callings.length; step++)
        {
            var next = callings[(calling.ordinal() + step) % callings.length];
            if (next.built() && (writes || next != Calling.SOLDIER))
                return next;
        }
        return Calling.COMPANION;
    }

    public static boolean isEmptyJar(ItemStack stack)
    {
        return stack.is(AbominationContent.GLASS_JAR) && GlassJarItem.jarred(stack) == null;
    }

    private static int newSeed(Level level)
    {
        return level.getRandom().nextInt(1 << 2 * SEED_BITS);
    }

    private int stopBits()
    {
        int bits = 0;
        for (var stop : stops)
            bits |= 1 << stop.ordinal();
        return bits;
    }

    /** Whether the reagents laid with no frame are the Shoulder Eye's, the first small making. */
    public boolean laysLesson()
    {
        if (!items.get(FRAME).isEmpty())
            return false;
        var laid = new ArrayList<ItemStack>();
        for (int slot = REAGENT; slot < JAR; slot++)
            if (!items.get(slot).isEmpty())
                laid.add(items.get(slot));
        return laid.size() == 3
                && laid.stream().anyMatch(stack -> stack.is(Items.SPIDER_EYE))
                && laid.stream().anyMatch(stack -> stack.is(Items.ENDER_EYE))
                && laid.stream().anyMatch(stack -> stack.is(VoidHeartItems.VOID_PEARL));
    }

    /** The making the frame and reagents laid describe, or null without a frame or with something laid that is no reagent. */
    public @Nullable AbominationDesign laidDesign()
    {
        if (!(items.get(FRAME).getItem() instanceof FrameItem frame))
            return null;
        var parts = new ArrayList<AbominationPart>();
        net.voxelindustry.voidheart.common.content.glebe.Genome graft = null;
        for (int slot = REAGENT; slot < JAR; slot++)
        {
            var stack = items.get(slot);
            if (stack.isEmpty())
                continue;
            var part = AbominationPart.ofReagent(stack);
            if (part == null)
                return null;
            // A scion's strain is the graft's; a second scion is a second graft, which the rules refuse
            if (part == AbominationPart.GRAFT)
            {
                if (graft != null)
                    return null;
                graft = net.voxelindustry.voidheart.common.content.glebe.ScionItem.genome(stack);
            }
            parts.add(part);
        }
        return new AbominationDesign(frame.size(), frame.form(), fontBlood.tier(), parts, stops, calling, seed, graft, shape);
    }

    /** Why this player can't play what is laid, as {@link #DATA_REFUSALS} bits, none when they can. */
    public int refusalsFor(ServerPlayer player)
    {
        if (isPlaying())
            return REFUSE_PLAYING;
        var server = player.level().getServer();
        // A soldier is only written: its line bleeds and feeds it, so it needs neither font, jar nor place
        boolean written = writesScore();
        int bits = font || written ? 0 : REFUSE_NO_FONT;
        if (laysLesson())
            return bits | (Knowledge.hasCompleted(server, player.getUUID(), SHOULDER_EYE) ? 0 : REFUSE_NOT_RESEARCHED);

        if (!Knowledge.hasCompleted(server, player.getUUID(), MAKER_OF_LIFE) || written && !ScoreWriting.writes(player))
            bits |= REFUSE_NOT_RESEARCHED;
        // A bottled blood answers only a maker who knows how it is brewed
        if (fontBlood == FontBlood.QUICKENED && !Knowledge.hasCompleted(server, player.getUUID(), QUICKENED)
            || fontBlood == FontBlood.ICHOR && !Knowledge.hasCompleted(server, player.getUUID(), ICHOR))
            bits |= REFUSE_NOT_RESEARCHED;
        if (items.get(FRAME).isEmpty())
            return bits | REFUSE_NO_FRAME;
        var design = laidDesign();
        if (design == null)
            return bits | REFUSE_STRAY_REAGENT;
        if (!written && !isEmptyJar(items.get(JAR)))
            bits |= REFUSE_NO_JAR;
        if (written && !ScoreWriting.hasLeather(player))
            bits |= REFUSE_NO_LEATHER;

        var known = new java.util.HashSet<AbominationPart>();
        for (var part : AbominationPart.values())
            if (Knowledge.hasCompleted(server, player.getUUID(), part.research()))
                known.add(part);
        if (design.biped() && !Knowledge.hasCompleted(server, player.getUUID(), IN_OUR_IMAGE))
            bits |= REFUSE_UNKNOWN_SHAPE;
        boolean taken = !written && AbominationRoster.get(server).placeFor(player.getUUID(), design.size(), design.calling(),
                AbominationRoster.openTo(server, player.getUUID())).isEmpty();
        for (var refusal : MakingRules.check(design, ranks, known, taken, written ? Integer.MAX_VALUE : FontBlood.heldFor(design.blood(), fontBlood, fontDraughts)))
            bits |= 1 << refusal.ordinal();
        return bits;
    }

    /** Whether what is laid is written out as a soldier's score rather than played. */
    private boolean writesScore()
    {
        return calling == Calling.SOLDIER && !laysLesson();
    }

    private void start(ServerPlayer player)
    {
        survey();
        if (refusalsFor(player) != 0 || level == null)
            return;
        if (writesScore())
        {
            ScoreWriting.write(player, laidDesign(), "", worldPosition);
            return;
        }
        maker = player.getUUID();
        tick = 0;
        draughts = 0;
        essence = 0;
        held = 0;
        if (laysLesson())
        {
            lesson = true;
            making = null;
            total = AbominationBalance.LESSON_TICKS;
            draughtsNeeded = AbominationBalance.LESSON_DRAUGHTS;
            essenceNeeded = AbominationBalance.LESSON_ESSENCE;
        }
        else
        {
            lesson = false;
            making = laidDesign();
            if (making == null)
            {
                maker = null;
                return;
            }
            total = AbominationBalance.hymnTicks(making.size());
            draughtsNeeded = MakingRules.blood(making);
            essenceNeeded = AbominationBalance.essence(making.size());
        }
        setChanged();
        sync();
    }

    /** The blood the making under way is made with, the maker's own for the Shoulder Eye or with nothing playing. */
    public BloodTier playingBlood()
    {
        return lesson || making == null ? BloodTier.MAKER : making.blood();
    }

    /** The essence the making under way draws: its frame's form's, or Suffering for the Shoulder Eye. */
    public @Nullable EssenceType drawing()
    {
        if (!isPlaying())
            return null;
        if (lesson || making == null)
            return EssenceRegistry.SUFFERING;
        return essenceOf(making.form());
    }

    public static EssenceType essenceOf(FrameForm form)
    {
        return switch (form.kind())
        {
            case null -> form.behaviour().essence();
            case FLESH -> EssenceRegistry.SUFFERING;
            case EARTH -> EssenceRegistry.STILLNESS;
            case METAL -> EssenceRegistry.FIERY;
            case WRAITH -> EssenceRegistry.VOID;
        };
    }

    // Essence, through relays -------------------------------------------------------------------------------------------

    @Override
    public int spaceFor(EssenceType type)
    {
        return type == drawing() ? Math.max(0, essenceNeeded - essence) : 0;
    }

    @Override
    public int receive(EssenceType type, int amount)
    {
        int taken = Math.min(amount, spaceFor(type));
        if (taken <= 0)
            return 0;
        essence += taken;
        setChanged();
        return taken;
    }

    @Override
    public int amountOf(EssenceType type)
    {
        return 0;
    }

    @Override
    public int extract(EssenceType type, int amount)
    {
        return 0;
    }

    // Container, for the screen alone ---------------------------------------------------------------------------------

    @Override
    public int getContainerSize()
    {
        return SLOTS;
    }

    @Override
    public boolean isEmpty()
    {
        return items.stream().allMatch(ItemStack::isEmpty);
    }

    @Override
    public ItemStack getItem(int slot)
    {
        return items.get(slot);
    }

    @Override
    public ItemStack removeItem(int slot, int amount)
    {
        if (isPlaying())
            return ItemStack.EMPTY;
        var taken = ContainerHelper.removeItem(items, slot, amount);
        if (!taken.isEmpty())
            changed(slot);
        return taken;
    }

    @Override
    public ItemStack removeItemNoUpdate(int slot)
    {
        if (isPlaying())
            return ItemStack.EMPTY;
        var taken = ContainerHelper.takeItem(items, slot);
        if (slot == JAR && !taken.isEmpty())
            sync();
        return taken;
    }

    @Override
    public void setItem(int slot, ItemStack stack)
    {
        items.set(slot, stack);
        stack.limitSize(getMaxStackSize(stack));
        changed(slot);
    }

    /** The jar stands on the console for all to see, so a change to it is sent to the clients. */
    private void changed(int slot)
    {
        setChanged();
        if (slot == JAR && level != null && !level.isClientSide())
            sync();
    }

    @Override
    public boolean canPlaceItem(int slot, ItemStack stack)
    {
        if (isPlaying())
            return false;
        if (slot == JAR)
            return isEmptyJar(stack);
        return slot == FRAME ? stack.getItem() instanceof FrameItem : true;
    }

    @Override
    public boolean stillValid(Player player)
    {
        return level != null && level.getBlockEntity(worldPosition) == this
                && net.voxelindustry.voidheart.common.content.body.farhand.FarHand.keeps(player, worldPosition, 8);
    }

    @Override
    public void clearContent()
    {
        items.clear();
        setChanged();
    }

    /** Hoppers can't reach it: what lies in it is laid by hand for one making. */
    @Override
    public int[] getSlotsForFace(Direction direction)
    {
        return new int[0];
    }

    @Override
    public boolean canPlaceItemThroughFace(int slot, ItemStack stack, @Nullable Direction direction)
    {
        return false;
    }

    @Override
    public boolean canTakeItemThroughFace(int slot, ItemStack stack, Direction direction)
    {
        return false;
    }

    @Override
    public boolean triggerEvent(int id, int param)
    {
        if (id != EVENT_CLOSE)
            return super.triggerEvent(id, param);
        if (level != null && level.isClientSide())
        {
            closing = making != null ? making : lastMaking;
            closedAt = level.getGameTime();
        }
        return true;
    }

    public @Nullable AbominationDesign making()
    {
        return making;
    }

    /** The notes the making under way strikes on this tick of its hymn: its form's piece, or the hymn its seed writes. */
    public List<OrganHymn.Note> notesAt(int tick)
    {
        return OrganHymn.at(tick, total, seed, ranks, making == null ? null : making.form());
    }

    public int tick()
    {
        return tick;
    }

    public int total()
    {
        return total;
    }

    /** Client only: the game time the last sync arrived, which the rise runs on from. */
    public long syncedAt()
    {
        return syncedAt;
    }

    /** Client only: the body last drawn into the jar, if any. */
    public @Nullable AbominationDesign closing()
    {
        return closing;
    }

    public long closedAt()
    {
        return closedAt;
    }

    // Lifecycle -----------------------------------------------------------------------------------------------------------

    @Override
    public void preRemoveSideEffects(BlockPos pos, BlockState state)
    {
        if (level != null && !level.isClientSide())
        {
            Containers.dropContents(level, pos, items);
            // The flesh it spread dies back off the pipes left standing, and their mouths go back to their feet
            for (int rank = 1; rank <= OrganLayout.MAX_RANKS; rank++)
                for (var place : OrganLayout.rank(pos, state.getValue(AmalgamationOrganBlock.FACING), rank))
                {
                    unjoin(place);
                    dress(place, 0, !(level.getBlockState(place.below()).getBlock() instanceof OrganPipeBlock));
                }
        }
        super.preRemoveSideEffects(pos, state);
    }

    @Override
    protected void loadAdditional(ValueInput tag)
    {
        super.loadAdditional(tag);
        items.clear();
        ContainerHelper.loadAllItems(tag, items);
        stops.clear();
        int bits = tag.getIntOr("stops", 0);
        for (var stop : OrganStop.values())
            if ((bits & 1 << stop.ordinal()) != 0)
                stops.add(stop);
        seed = tag.getIntOr("seed", 0) & (1 << 2 * SEED_BITS) - 1;
        calling = tag.read("calling", Calling.CODEC).filter(Calling::built).orElse(Calling.COMPANION);
        shape = tag.read("shape", BodyShape.CODEC).orElse(BodyShape.BEAST);

        maker = tag.read("maker", UUIDUtil.CODEC).orElse(null);
        making = tag.read("making", AbominationDesign.CODEC).orElse(null);
        lesson = tag.getBooleanOr("lesson", false);
        total = Math.max(0, tag.getIntOr("total", 0));
        // A making saved without its design or hymn is let go rather than played on half-known
        if (maker != null && (total <= 0 || making == null && !lesson))
            maker = null;
        tick = maker == null ? 0 : Math.clamp(tag.getIntOr("tick", 0), 0, total);
        draughts = maker == null ? 0 : Math.max(0, tag.getIntOr("draughts", 0));
        draughtsNeeded = maker == null ? 0 : Math.max(0, tag.getIntOr("draughts_needed", 0));
        essence = maker == null ? 0 : Math.max(0, tag.getIntOr("essence", 0));
        essenceNeeded = maker == null ? 0 : Math.max(0, tag.getIntOr("essence_needed", 0));
        held = maker == null ? 0 : Math.max(0, tag.getIntOr("held", 0));
        holding = maker != null && tag.getBooleanOr("holding", false);
        previewRanks = Math.clamp(tag.getIntOr("preview_ranks", 0), 0, OrganLayout.MAX_RANKS);
        previewUntil = tag.getLongOr("preview_until", 0L);
        if (maker == null)
        {
            making = null;
            lesson = false;
            total = 0;
        }
        if (level != null && level.isClientSide())
        {
            syncedAt = level.getGameTime();
            if (making != null)
                lastMaking = making;
        }
    }

    @Override
    protected void saveAdditional(ValueOutput tag)
    {
        super.saveAdditional(tag);
        ContainerHelper.saveAllItems(tag, items);
        tag.putInt("stops", stopBits());
        tag.putInt("seed", seed);
        tag.store("calling", Calling.CODEC, calling);
        tag.store("shape", BodyShape.CODEC, shape);
        tag.putInt("preview_ranks", previewRanks);
        tag.putLong("preview_until", previewUntil);
        if (maker != null)
        {
            tag.store("maker", UUIDUtil.CODEC, maker);
            if (making != null)
                tag.store("making", AbominationDesign.CODEC, making);
            tag.putBoolean("lesson", lesson);
            tag.putInt("tick", tick);
            tag.putInt("total", total);
            tag.putInt("draughts", draughts);
            tag.putInt("draughts_needed", draughtsNeeded);
            tag.putInt("essence", essence);
            tag.putInt("essence_needed", essenceNeeded);
            tag.putInt("held", held);
            tag.putBoolean("holding", holding);
        }
    }

    /** For review: skips the making under way to this share of its hymn, its blood and essence left as they were. */
    public boolean skipTo(float share)
    {
        if (!isPlaying() || total <= 0)
            return false;
        tick = Math.clamp((int) (total * share), 0, total - 1);
        held = 0;
        setChanged();
        sync();
        return true;
    }

    /** For review: plays the making under way to its close at once. */
    public boolean finishNow()
    {
        if (!(level instanceof ServerLevel serverLevel) || !isPlaying())
            return false;
        var player = maker == null ? null : serverLevel.getServer().getPlayerList().getPlayer(maker);
        finish(serverLevel, player, Vec3.atBottomCenterOf(fontPos()).add(0, 0.8, 0));
        return true;
    }

    public List<ItemStack> items()
    {
        return items;
    }
}
