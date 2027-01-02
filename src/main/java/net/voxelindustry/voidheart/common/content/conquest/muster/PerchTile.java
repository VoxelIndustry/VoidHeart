package net.voxelindustry.voidheart.common.content.conquest.muster;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.NonNullList;
import net.minecraft.core.UUIDUtil;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.Container;
import net.minecraft.world.ContainerHelper;
import net.minecraft.world.Containers;
import net.minecraft.world.WorldlyContainer;
import net.minecraft.world.entity.player.Player;
import net.minecraft.util.StringUtil;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.storage.ValueInput;
import net.minecraft.world.level.storage.ValueOutput;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import net.voxelindustry.steamlayer.tile.TileBase;
import net.voxelindustry.voidheart.common.content.abomination.Abomination;
import net.voxelindustry.voidheart.common.content.abomination.AbominationDesign;
import net.voxelindustry.voidheart.common.content.conquest.daylight.Betterment;
import net.voxelindustry.voidheart.common.content.conquest.daylight.Daylight;
import net.voxelindustry.voidheart.common.content.conquest.daylight.Daylit;
import net.voxelindustry.voidheart.common.content.conquest.factory.KilnTile;
import net.voxelindustry.voidheart.common.content.conquest.factory.ScoreDrumTile;
import net.voxelindustry.voidheart.common.content.conquest.factory.Soldier;
import net.voxelindustry.voidheart.common.content.conquest.factory.Supplied;
import net.voxelindustry.voidheart.common.content.conquest.muster.MusterSquad.Member;
import net.voxelindustry.voidheart.common.content.conquest.muster.MusterSquad.Phase;
import net.voxelindustry.voidheart.common.content.conquest.war.Doctrine;
import net.voxelindustry.voidheart.common.content.essence.EssenceRegistry;
import net.voxelindustry.voidheart.common.content.essence.EssenceType;
import net.voxelindustry.voidheart.common.content.essence.IEssenceReceiver;
import net.voxelindustry.voidheart.common.content.repair.ExperienceSkullTile;
import net.voxelindustry.voidheart.common.setup.VoidHeartBlocks;
import net.voxelindustry.voidheart.common.setup.VoidHeartDataComponents;
import net.voxelindustry.voidheart.common.setup.VoidHeartItems;
import net.voxelindustry.voidheart.common.setup.VoidHeartSounds;
import org.jspecify.annotations.Nullable;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.UUID;
import java.util.stream.IntStream;
import java.util.stream.Stream;

/**
 * Calls soldiers of the scores set on it to its ranks, casts the skull that is to lead them piece by piece as they fall in, and sends the squad off along the
 * road once it is whole. The Experience Skull laid in it is its mould, kept for good, whose experience it pours.
 */
public class PerchTile extends TileBase implements WorldlyContainer, IEssenceReceiver, Supplied, Daylit
{
    public static final  int   MOULD = 0, BONE = 1, LEAD = 2, SLOTS = 3;
    private static final int[] FED   = { BONE, LEAD };

    public static final int    LONGEST_NAME = 24;

    private static final int   EVERY   = 10, LISTENS_EVERY = 40, TRIED = 3, SHUNNED = 200;
    /** How much Offering it turns to experience a pass, in points. */
    private static final int   DISTILS = 20;
    private static final float REACH   = 8;

    private final NonNullList<ItemStack> items    = NonNullList.withSize(SLOTS, ItemStack.EMPTY);
    private       int                    offering, daylight;
    private       Roll                   roll     = Roll.NONE;
    private       Doctrine               doctrine = Doctrine.PLAIN;
    /** What its squads are called, blank for none. */
    private       String                 name     = "";
    /** Whose its squads are. */
    private @Nullable UUID               setter;
    private       Wait                   wait     = Wait.ROLL;
    /** Whether the hood lies on what is cast, and on a client the game time at which that changed. */
    private       boolean                hooded;
    private       long                   hoodedAt = Long.MIN_VALUE / 2;

    private List<ScoreDrumTile>   heard   = List.of();
    private long                  listens;
    /** Soldiers that had no way here, until when they aren't asked again. */
    private final Map<UUID, Long> shunned = new HashMap<>();

    public PerchTile(BlockPos pos, BlockState state)
    {
        super(MusterContent.PERCH_TILE, pos, state);
    }

    public Direction front()
    {
        return getBlockState().getValue(PerchBlock.FRONT);
    }

    void setSetter(UUID setter)
    {
        this.setter = setter;
        setChanged();
    }

    public Roll roll()
    {
        return roll;
    }

    public void setRoll(Roll roll)
    {
        this.roll = roll;
        setChanged();
    }

    public Doctrine doctrine()
    {
        return doctrine;
    }

    public void setDoctrine(Doctrine doctrine)
    {
        this.doctrine = doctrine;
        setChanged();
    }

    public String name()
    {
        return name;
    }

    public void setName(String name)
    {
        this.name = cleanName(name);
        setChanged();
    }

    /** A name as a squad may bear it: printable, trimmed and at most {@link #LONGEST_NAME} long. */
    public static String cleanName(String name)
    {
        var clean = StringUtil.filterText(name).strip();
        return clean.length() > LONGEST_NAME ? clean.substring(0, LONGEST_NAME).strip() : clean;
    }

    public Wait waits()
    {
        return wait;
    }

    public boolean hooded()
    {
        return hooded;
    }

    public long hoodedAt()
    {
        return hoodedAt;
    }

    public int offering()
    {
        return offering;
    }

    @Override
    public Betterment betterment()
    {
        return Betterment.PERCH;
    }

    @Override
    public int daylight()
    {
        return daylight;
    }

    @Override
    public void setDaylight(int daylight)
    {
        this.daylight = betterment().clamp(daylight);
        changed();
    }

    /** How many a squad of its may be at most. */
    public int leads()
    {
        return bettered() ? MusterBalance.GREATER : MusterBalance.MOST;
    }

    // Its mould -------------------------------------------------------------------------------------------------------

    private static boolean isMould(ItemStack stack)
    {
        return stack.is(VoidHeartBlocks.EXPERIENCE_SKULL.asItem());
    }

    public boolean moulded()
    {
        return !items.get(MOULD).isEmpty();
    }

    public int experience()
    {
        return items.get(MOULD).getOrDefault(VoidHeartDataComponents.EXPERIENCE, 0);
    }

    private void setExperience(int experience)
    {
        var mould = items.get(MOULD);
        mould.set(VoidHeartDataComponents.EXPERIENCE, experience);
        mould.setDamageValue(ExperienceSkullTile.MAX_EXPERIENCE - experience);
        setChanged();
    }

    /** What its mould still lacks for a skull to lead as many as its scores ask for. */
    public int lacksExperience()
    {
        return moulded() ? Math.max(0, owed() - experience()) : 0;
    }

    private int owed()
    {
        var squad = level instanceof ServerLevel server ? MusterState.of(server).at(worldPosition) : null;
        return MusterBalance.experience(roll.total()) - (squad == null || squad.phase != Phase.GATHERING ? 0 : squad.poured);
    }

    /** Has a player pour in what it lacks, as far as they have it. */
    public void pour(Player player)
    {
        int poured = Math.min(lacksExperience(), player.totalExperience);
        if (poured <= 0)
            return;
        player.giveExperiencePoints(-poured);
        setExperience(experience() + poured);
        if (level != null)
            level.playSound(null, worldPosition, SoundEvents.EXPERIENCE_ORB_PICKUP, SoundSource.BLOCKS, 0.3F, 0.7F);
    }

    // Working ---------------------------------------------------------------------------------------------------------

    static void tick(Level level, BlockPos pos, BlockState state, PerchTile perch)
    {
        if (level instanceof ServerLevel server && Math.floorMod(level.getGameTime() + pos.asLong(), EVERY) == 0)
            perch.work(server);
    }

    private void work(ServerLevel level)
    {
        var state = MusterState.of(level);
        if (!state.roads().has(worldPosition))
            Musters.perch(level, worldPosition);
        listen(level);
        var squad = state.at(worldPosition);
        if (squad == null && moulded() && roll.total() >= MusterBalance.LEAST && !Musters.crowded(state, worldPosition))
            squad = state.raise(worldPosition, front(), roll, doctrine, name, setter);
        ask(squad);
        distil(squad);
        if (squad == null)
            wait = !moulded() ? Wait.MOULD : roll.total() < MusterBalance.LEAST ? Wait.ROLL : Wait.FULL;
        else if (squad.phase == Phase.GATHERING)
            wait = squad.wait = gather(level, state, squad);
        else
            wait = Wait.NOTHING;
        hood(squad != null && squad.phase == Phase.GATHERING && squad.pieces >= MusterBalance.HOODED);
    }

    private void listen(ServerLevel level)
    {
        if (level.getGameTime() < listens && heard.stream().noneMatch(ScoreDrumTile::isRemoved))
            return;
        listens = level.getGameTime() + LISTENS_EVERY;
        heard = Musters.drums(level, worldPosition);
        shunned.values().removeIf(until -> until < level.getGameTime());
    }

    /** The scores of every line near, and those it still asks for that none has any more. */
    List<AbominationDesign> scores()
    {
        var scores = new ArrayList<AbominationDesign>();
        Stream.concat(heard.stream().flatMap(drum -> drum.scores().stream()), roll.entries().stream().map(Roll.Entry::design))
                .filter(score -> scores.stream().noneMatch(known -> Roll.same(known, score))).forEach(scores::add);
        return scores;
    }

    List<ScoreDrumTile> heard()
    {
        return heard;
    }

    /** Has every line near make what it lacks. */
    private void ask(@Nullable MusterSquad squad)
    {
        if (roll.total() < MusterBalance.LEAST)
            return;
        var demand = new Demand(lacking(squad), lacking(null));
        heard.forEach(drum -> drum.order(worldPosition, demand));
    }

    /** Whoever a squad has nobody for yet, or all of them for none. */
    private List<AbominationDesign> lacking(@Nullable MusterSquad squad)
    {
        return IntStream.range(0, roll.total()).filter(place -> squad == null || !squad.members.containsKey(place)).mapToObj(roll::at).toList();
    }

    /** Whether some line near makes a score. */
    boolean makes(AbominationDesign design)
    {
        return heard.stream().anyMatch(drum -> drum.scores().stream().anyMatch(score -> Roll.same(score, design) && drum.canMake(score)));
    }

    /** Turns Offering to the experience it lacks, once there is enough for all the casting left. */
    private void distil(@Nullable MusterSquad squad)
    {
        int casting = 0;
        for (int piece = squad == null || squad.phase != Phase.GATHERING ? 0 : squad.pieces; piece < MusterBalance.PIECES; piece++)
            casting += MusterBalance.offering(piece);
        int points = Math.min(Math.min(DISTILS, lacksExperience()), (offering - casting) / MusterBalance.OFFERING_A_POINT);
        if (points <= 0)
            return;
        offering -= points * MusterBalance.OFFERING_A_POINT;
        setExperience(experience() + points);
    }

    private Wait gather(ServerLevel level, MusterState state, MusterSquad squad)
    {
        squad.doctrine = doctrine;
        squad.name = name;
        if (!squad.roll.equals(roll))
            seat(level, squad);
        if (roll.total() < MusterBalance.LEAST)
            return Wait.ROLL;
        var called = squad.members.size() < roll.total() ? call(level, squad) : Wait.NOTHING;
        int standing = (int) squad.members.values().stream().filter(member -> Musters.stands(level, member)).count();
        var cast = cast(level, squad, standing);
        if (called != Wait.NOTHING || cast != Wait.NOTHING)
            return called.lacks() ? called : cast.lacks() ? cast : called == Wait.SOLDIERS ? called : Wait.FALLING_IN;
        if (standing < roll.total())
            return Wait.FALLING_IN;
        return leave(level, state, squad);
    }

    /** Seats those of a squad its new roll still has a place for, and lets the others go. */
    private void seat(ServerLevel level, MusterSquad squad)
    {
        squad.roll = roll;
        for (int before : List.copyOf(squad.members.keySet()))
        {
            var member = squad.members.get(before);
            if (before < roll.total() && Roll.same(Objects.requireNonNull(roll.at(before)), member.design))
                continue;
            int place = free(squad, member.design);
            var post = place < 0 ? null : post(level, place, member.design);
            if (post == null)
            {
                Musters.dismiss(level, squad, before);
                continue;
            }
            var moved = new Member(member.design, member.arms, post);
            moved.body = member.body;
            squad.members.remove(before);
            squad.members.put(place, moved);
            if (member.body != null && level.getEntity(member.body) instanceof Soldier soldier)
                soldier.enlist(squad.id, place);
        }
    }

    private int free(MusterSquad squad, AbominationDesign design)
    {
        for (int place = 0; place < roll.total(); place++)
            if (!squad.members.containsKey(place) && Roll.same(Objects.requireNonNull(roll.at(place)), design))
                return place;
        return -1;
    }

    private @Nullable Vec3 post(ServerLevel level, int place, AbominationDesign design)
    {
        return KilnTile.post(level, MusterRanks.at(worldPosition, front(), place), Abomination.dimensionsOf(design));
    }

    /** Calls the nearest soldier of any score its ranks lack that can come here. */
    private Wait call(ServerLevel level, MusterSquad squad)
    {
        long now = level.getGameTime();
        var near = level.getEntitiesOfClass(Soldier.class, new AABB(worldPosition).inflate(MusterBalance.REACH), Soldier::waits);
        near.sort(Comparator.comparingDouble(soldier -> soldier.distanceToSqr(Vec3.atBottomCenterOf(worldPosition))));
        boolean cutOff = false, noRoom = false;
        int tried = 0;
        for (var soldier : near)
        {
            int place = free(squad, soldier.design());
            if (place < 0)
                continue;
            var post = post(level, place, soldier.design());
            noRoom |= post == null;
            cutOff |= shunned.getOrDefault(soldier.getUUID(), 0L) >= now;
            if (post == null || shunned.getOrDefault(soldier.getUUID(), 0L) >= now || tried++ >= TRIED)
                continue;
            var path = soldier.getNavigation().createPath(post.x, post.y, post.z, 1);
            if (path == null || !path.canReach())
            {
                shunned.put(soldier.getUUID(), now + SHUNNED);
                cutOff = true;
                continue;
            }
            var member = new Member(soldier.design(), soldier.arms(), post);
            member.body = soldier.getUUID();
            squad.members.put(place, member);
            soldier.enlist(squad.id, place);
            MusterState.of(level).setDirty();
            return Wait.NOTHING;
        }
        return noRoom ? Wait.ROOM : cutOff ? Wait.CUT_OFF : lacking(squad).stream().allMatch(this::makes) ? Wait.SOLDIERS : Wait.UNMADE;
    }

    /** Casts the next piece of a squad's skull, if enough of it stand there, and pours in what it needs with the last. */
    private Wait cast(ServerLevel level, MusterSquad squad, int standing)
    {
        if (!moulded())
            return Wait.MOULD;
        int piece = squad.pieces;
        if (piece < MusterBalance.PIECES)
        {
            if (piece >= MusterBalance.pieces(standing, roll.total()))
                return Wait.NOTHING;
            int slot = MusterBalance.isLead(piece) ? LEAD : BONE;
            if (items.get(slot).isEmpty())
                return slot == LEAD ? Wait.LEAD : Wait.BONE;
            if (offering < MusterBalance.offering(piece))
                return Wait.OFFERING;
            offering -= MusterBalance.offering(piece);
            items.get(slot).shrink(1);
            squad.pieces++;
            changed();
            var at = Vec3.atBottomCenterOf(worldPosition).add(0, Musters.PERCHED + 0.35, 0);
            Musters.spark(level, at, 3);
            level.playSound(null, at.x, at.y, at.z, slot == LEAD ? VoidHeartSounds.PERCH_LEAD : VoidHeartSounds.PERCH_BONE, SoundSource.BLOCKS, 0.8F, 0.85F + piece * 0.04F);
        }
        if (squad.pieces < MusterBalance.PIECES)
            return Wait.NOTHING;
        int owed = MusterBalance.experience(roll.total()) - squad.poured, poured = Math.clamp(owed, experience() - ExperienceSkullTile.MAX_EXPERIENCE, experience());
        if (poured != 0)
        {
            setExperience(experience() - poured);
            squad.poured += poured;
        }
        return poured < owed ? Wait.EXPERIENCE : Wait.NOTHING;
    }

    /** Sends a whole squad off, if its road leads anywhere. */
    private Wait leave(ServerLevel level, MusterState state, MusterSquad squad)
    {
        var first = state.roads().next(worldPosition);
        if (first == null)
            return Wait.ROAD;
        if (level.getGameTime() < squad.looksAgain)
            return squad.wait;
        var front = front().getUnitVec3i();
        squad.outward = (first.getX() - worldPosition.getX()) * front.getX() + (first.getZ() - worldPosition.getZ()) * front.getZ() > 0;
        double floor = squad.members.get(0).post.y;
        var forms = MusterRanks.along(worldPosition, front(), MusterRanks.formsAt(roll.total(), squad.outward));
        var found = Musters.look(level, squad, new Vec3(forms.x, floor, forms.z), Vec3.atBottomCenterOf(first));
        if (found.way() == null)
            return found.why();
        squad.phase = Phase.LEAVING;
        squad.since = 0;
        return Wait.NOTHING;
    }

    private void hood(boolean on)
    {
        if (hooded == on)
            return;
        hooded = on;
        if (level != null)
            level.playSound(null, worldPosition.above(2), VoidHeartSounds.PERCH_HOOD, SoundSource.BLOCKS, 0.7F, on ? 0.9F : 1.1F);
        changed();
    }

    // What it is brought ----------------------------------------------------------------------------------------------

    private static @Nullable Item stuff(int slot)
    {
        return slot == BONE ? Items.BONE : slot == LEAD ? VoidHeartItems.LISTLESS_LEAD_INGOT : null;
    }

    static boolean mayLie(int slot, ItemStack stack)
    {
        return slot == MOULD ? isMould(stack) : stack.is(Objects.requireNonNull(stuff(slot)));
    }

    static int most(int slot)
    {
        return slot == MOULD ? 1 : MusterBalance.STACK;
    }

    private int slotFor(ItemStack stack)
    {
        for (int slot = 0; slot < SLOTS; slot++)
            if (mayLie(slot, stack) && items.get(slot).getCount() < most(slot))
                return slot;
        return -1;
    }

    boolean takes(ItemStack stack)
    {
        return !stack.isEmpty() && slotFor(stack) >= 0;
    }

    @Override
    public void give(ItemStack stack, @Nullable Player giver)
    {
        int slot = slotFor(stack);
        if (slot < 0)
            return;
        int given = Math.min(stack.getCount(), most(slot) - items.get(slot).getCount());
        var laid = stack.copyWithCount(items.get(slot).getCount() + given);
        if (giver == null || !giver.hasInfiniteMaterials())
            stack.shrink(given);
        setItem(slot, laid);
    }

    @Override
    public boolean asks()
    {
        return moulded() && roll.total() >= MusterBalance.LEAST;
    }

    @Override
    public boolean lacks(ItemStack stack)
    {
        return asks() && (stack.is(Items.BONE) && items.get(BONE).getCount() < MusterBalance.BONES * MusterBalance.KEPT_SKULLS
                || stack.is(VoidHeartItems.LISTLESS_LEAD_INGOT) && items.get(LEAD).getCount() < MusterBalance.LEADS * MusterBalance.KEPT_SKULLS);
    }

    @Override
    public int spaceFor(EssenceType type)
    {
        return type.equals(EssenceRegistry.OFFERING) && asks() ? MusterBalance.TANK - offering : 0;
    }

    @Override
    public int receive(EssenceType type, int amount)
    {
        int taken = Math.min(amount, spaceFor(type));
        if (taken <= 0)
            return 0;
        offering += taken;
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

    /** Lays all it needs for a skull that leads as many as may be, for review. */
    public void stock()
    {
        items.set(MOULD, new ItemStack(VoidHeartBlocks.EXPERIENCE_SKULL));
        setExperience(ExperienceSkullTile.MAX_EXPERIENCE);
        items.set(BONE, new ItemStack(Items.BONE, MusterBalance.STACK));
        items.set(LEAD, new ItemStack(VoidHeartItems.LISTLESS_LEAD_INGOT, MusterBalance.STACK));
        offering = MusterBalance.TANK;
        changed();
    }

    // Container -------------------------------------------------------------------------------------------------------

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
        var taken = ContainerHelper.removeItem(items, slot, amount);
        if (!taken.isEmpty())
            changed();
        return taken;
    }

    @Override
    public ItemStack removeItemNoUpdate(int slot)
    {
        var taken = ContainerHelper.takeItem(items, slot);
        changed();
        return taken;
    }

    @Override
    public void setItem(int slot, ItemStack stack)
    {
        items.set(slot, stack);
        changed();
    }

    @Override
    public boolean canPlaceItem(int slot, ItemStack stack)
    {
        return mayLie(slot, stack) && items.get(slot).getCount() < most(slot);
    }

    @Override
    public boolean stillValid(Player player)
    {
        return Container.stillValidBlockEntity(this, player, REACH);
    }

    @Override
    public void clearContent()
    {
        items.replaceAll(stack -> ItemStack.EMPTY);
        changed();
    }

    @Override
    public int[] getSlotsForFace(Direction side)
    {
        return FED;
    }

    @Override
    public boolean canPlaceItemThroughFace(int slot, ItemStack stack, @Nullable Direction side)
    {
        return canPlaceItem(slot, stack);
    }

    @Override
    public boolean canTakeItemThroughFace(int slot, ItemStack stack, Direction side)
    {
        return false;
    }

    // Kept ------------------------------------------------------------------------------------------------------------

    private void changed()
    {
        setChanged();
        if (level != null && !level.isClientSide())
            sync();
    }

    @Override
    public void preRemoveSideEffects(BlockPos pos, BlockState state)
    {
        super.preRemoveSideEffects(pos, state);
        if (level == null || level.isClientSide())
            return;
        Containers.dropContents(level, pos, items);
        items.replaceAll(stack -> ItemStack.EMPTY);
        Daylight.giveBack(level, pos, daylight);
    }

    @Override
    protected void saveAdditional(ValueOutput tag)
    {
        super.saveAdditional(tag);
        ContainerHelper.saveAllItems(tag, items);
        tag.putInt("offering", offering);
        tag.store("roll", Roll.CODEC, roll);
        tag.store("doctrine", Doctrine.CODEC, doctrine);
        tag.putString("name", name);
        tag.storeNullable("setter", UUIDUtil.CODEC, setter);
        tag.putBoolean("hooded", hooded);
        tag.putInt("daylight", daylight);
    }

    @Override
    protected void loadAdditional(ValueInput tag)
    {
        super.loadAdditional(tag);
        items.replaceAll(stack -> ItemStack.EMPTY);
        ContainerHelper.loadAllItems(tag, items);
        offering = tag.getIntOr("offering", 0);
        daylight = tag.getIntOr("daylight", 0);
        roll = tag.read("roll", Roll.CODEC).orElse(Roll.NONE);
        doctrine = tag.read("doctrine", Doctrine.CODEC).orElse(Doctrine.PLAIN);
        name = tag.getStringOr("name", "");
        setter = tag.read("setter", UUIDUtil.CODEC).orElse(null);
        boolean was = hooded;
        hooded = tag.getBooleanOr("hooded", false);
        if (level != null && level.isClientSide() && was != hooded)
            hoodedAt = level.getGameTime();
    }
}
