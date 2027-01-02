package net.voxelindustry.voidheart.common.content.rune;

import lombok.Getter;
import net.fabricmc.fabric.api.networking.v1.PayloadTypeRegistry;
import net.fabricmc.fabric.api.networking.v1.ServerPlayNetworking;
import net.minecraft.core.BlockPos;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.Identifier;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.SimpleContainer;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.util.Prediction;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.inventory.ContainerData;
import net.minecraft.world.inventory.SimpleContainerData;
import net.minecraft.world.inventory.Slot;
import net.minecraft.world.item.ItemStack;
import net.voxelindustry.voidheart.common.content.crystal.CrystalBundles;
import net.voxelindustry.voidheart.common.content.crystal.CrystalHabit;
import net.voxelindustry.voidheart.common.content.crystal.CrystalKind;
import net.voxelindustry.voidheart.common.content.research.Knowledge;
import net.voxelindustry.voidheart.common.content.rune.mark.GravenMarks;
import net.voxelindustry.voidheart.common.content.rune.Rune.Placement;
import net.voxelindustry.voidheart.common.content.rune.complex.ComplexDesign;
import net.voxelindustry.voidheart.common.content.rune.complex.ComplexPattern;
import net.voxelindustry.voidheart.common.content.rune.complex.ComplexPatterns;
import net.voxelindustry.voidheart.common.content.rune.complex.ComplexRules;
import net.voxelindustry.voidheart.common.content.rune.complex.RuneRubbings;
import net.voxelindustry.voidheart.common.content.works.Purse;
import net.voxelindustry.voidheart.common.curse.Corruption;
import net.voxelindustry.voidheart.common.setup.VoidHeartDataComponents;
import net.voxelindustry.voidheart.common.setup.VoidHeartItems;
import org.jspecify.annotations.Nullable;

import java.util.Arrays;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Objects;
import java.util.Set;
import java.util.function.Predicate;

import static net.voxelindustry.voidheart.VoidHeart.MODID;

/**
 * The inscribing grid of a Graving Table, editing the rune of the slate, Rune Staff, weapon or armor piece laid in its one slot. Glyphs come from what the player knows, through menu
 * buttons that carry the glyph and the cell, so the server checks every edit, takes its price and refuses a rune heavier than the player can bear. Lifting a
 * glyph off gives nothing back.
 */
public class GravingMenu extends AbstractContainerMenu
{
    private static final Identifier WORK_ICON = Identifier.fromNamespaceAndPath(MODID, "container/slots/rune_slate");
    public static final int WORK_X      = 129;
    public static final int WORK_Y      = 27;
    public static final int INVENTORY_X = 49;
    public static final int INVENTORY_Y = 158;
    private static final int HOTBAR_GAP = 4;

    private static final int PLACE      = 0;
    private static final int TAKE       = 1;
    private static final int SET_SLATE  = 2;
    private static final int TAKE_SLATE = 3;
    private static final int LINK       = 4;
    private static final int TAKE_NODE  = 5;
    private static final int REHEARSE   = 6;
    private static final int LAY_PATTERN = 7;
    /** The place a press names for the rubbing on the tablet when no research lists it, past any pattern's. */
    private static final int RUBBING    = 63;
    /** Bits of a button that name the tablet node it edits, above the glyph's. */
    private static final int NODE_SHIFT = 19;
    /** Bits of a lift that name the corner of the glyph seen, above the node's. */
    private static final int ORIGIN_SHIFT = 23;
    /** The top bit marks a glyph edit aimed at a tablet node, so one never lands on a staff or slate set there since, nor the other way round. */
    private static final int ON_TABLET  = 1 << 31;

    private static final int WORK_SLOT  = 0;
    private static final int FIRST_INV  = 1;
    private static final int MAIN_END   = FIRST_INV + 27;
    private static final int ALL_END    = FIRST_INV + 36;

    // Known glyphs as 16-bit masks, the bearable strain, the table's six tanks, then what the player's hoard holds toward each price: whether it is
    // reached at all, its ink, its shard of each temper's habit, its reserve of each element's essence and its memoriam shards, capped to fit a synced short
    // A button carries a glyph's id in six bits, so there are never more than 64 glyphs, see Glyphs.MOST
    private static final int KNOWN_WORDS = (Glyphs.MOST + 15) / 16;
    // The tempers paid in a shard of their habit: every one but the profane Teeth, paid in corruption
    private static final Glyph[] TEMPERS = Glyph.of(GlyphRole.TEMPER).stream().filter(temper -> temper.habit() != null).toArray(Glyph[]::new);
    private static final int STRAIN      = KNOWN_WORDS;
    private static final int TANKS       = STRAIN + 1;
    private static final Glyph[] TANK_ELEMENTS = {Glyph.FIERY, Glyph.STILLNESS, Glyph.SUFFERING, Glyph.CONTRAVOID, Glyph.VOID, Glyph.OFFERING};
    private static final int LINKED      = TANKS + TANK_ELEMENTS.length;
    private static final int HOARD_INK   = LINKED + 1;
    private static final int HOARD_SHARD = HOARD_INK + 1;
    private static final int RESERVE     = HOARD_SHARD + TEMPERS.length;
    private static final int HOARD_MEMORIAM = RESERVE + TANK_ELEMENTS.length;
    /** The blank slates of each size the hoard holds. */
    private static final int HOARD_SLATE    = HOARD_MEMORIAM + 1;
    /** The most runes a complex may hold for this player, from their research. */
    private static final int COMPLEX_NODES  = HOARD_SLATE + SlateSize.values().length;
    /** Whether the player has learned to set runes into weapons and armor. */
    private static final int ARMS        = COMPLEX_NODES + 1;
    /** The patterns the player's research taught, a bit each, by their place in {@link ComplexPatterns#all}. */
    private static final int PATTERNS    = ARMS + 1;
    private static final int DATA_SIZE   = PATTERNS + 1;
    private static final int SHORT_CAP   = Short.MAX_VALUE;

    @Getter
    private final BlockPos        pos;
    private final Player          player;
    /** The table's own slot, so what lies on it stays there when the grid closes. */
    private final SimpleContainer work;
    private final ContainerData   data;
    /** The node of a Graven Tablet the grid edits, which every button naming a node sets first. */
    private int                   selected;
    private @Nullable ComplexDesign  rubbed;
    private @Nullable ComplexPattern rubbing;

    public GravingMenu(int containerId, Inventory inventory, BlockPos pos)
    {
        super(RuneContent.GRAVING_MENU, containerId);
        this.pos = pos;
        this.player = inventory.player;
        this.data = inventory.player instanceof ServerPlayer serverPlayer ? new ServerData(serverPlayer, pos) : new SimpleContainerData(DATA_SIZE);
        this.work = inventory.player.level().getBlockEntity(pos) instanceof GravingTableTile table ? table.work() : new SimpleContainer(1);
        addDataSlots(data);

        addSlot(new Slot(work, 0, WORK_X, WORK_Y)
        {
            @Override
            public boolean mayPlace(ItemStack stack)
            {
                return stack.getItem() instanceof RuneSlateItem || stack.getItem() instanceof GravenTabletItem || RuneHolders.carrierOf(stack) != null;
            }

            @Override
            public int getMaxStackSize()
            {
                return 1;
            }

            /** A slate's outline while the slot is empty, so a first look finds where the work goes. */
            @Override
            public Identifier getNoItemIcon()
            {
                return WORK_ICON;
            }
        });
        for (int row = 0; row < 3; row++)
            for (int column = 0; column < 9; column++)
                addSlot(new Slot(inventory, column + row * 9 + 9, INVENTORY_X + column * 18, INVENTORY_Y + row * 18));
        for (int column = 0; column < 9; column++)
            addSlot(new Slot(inventory, column, INVENTORY_X + column * 18, INVENTORY_Y + 3 * 18 + HOTBAR_GAP));
    }

    /**
     * Keeps the known glyphs, the strain the player bears and the table's tanks current for the screen.
     */
    private static final class ServerData implements ContainerData
    {
        private final ServerPlayer player;
        private final BlockPos     pos;
        private final int[]        hoardCounts = new int[COMPLEX_NODES - LINKED];
        private long               largestAt   = Long.MIN_VALUE;
        private int                largest     = 1;
        private long               countedAt   = Long.MIN_VALUE;
        private long               knownAt     = Long.MIN_VALUE;
        private Set<Glyph>         known       = Set.of();
        private @Nullable Object   countedStamp;

        ServerData(ServerPlayer player, BlockPos pos)
        {
            this.player = player;
            this.pos = pos;
        }

        @Override
        public int get(int index)
        {
            if (index < KNOWN_WORDS)
                return knownWord(known(), index);
            // What the player's Graven Marks weigh is held back from every rune they grave
            if (index == STRAIN)
                return GravenMarks.bearable(player);
            if (index < LINKED && player.level().getBlockEntity(pos) instanceof GravingTableTile table)
            {
                var essence = GravingTableTile.essenceOf(TANK_ELEMENTS[index - TANKS]);
                return essence == null ? 0 : table.held(essence);
            }
            if (index == COMPLEX_NODES)
                return largestComplex();
            if (index == ARMS)
                return RuneGates.passes(player, RuneGates.INSCRIBED_ARMS) ? 1 : 0;
            if (index == PATTERNS)
                return knownPatterns();
            if (index >= LINKED && index < COMPLEX_NODES)
            {
                countHoard();
                return hoardCounts[index - LINKED];
            }
            return 0;
        }

        /**
         * The glyphs the player knows, learned or taught by research, gathered once a tick for every word.
         */
        private Set<Glyph> known()
        {
            long now = player.level().getGameTime();
            if (now != knownAt)
            {
                knownAt = now;
                known = Knowledge.of(player.level().getServer(), player.getUUID()).knownGlyphs(Knowledge.tree(player.level().registryAccess()));
            }
            return known;
        }

        private int knownPatterns()
        {
            int bits = 0;
            var patterns = ComplexPatterns.all();
            for (int i = 0; i < patterns.size(); i++)
                if (hasStudied(player, patterns.get(i)))
                    bits |= 1 << i;
            return bits;
        }

        private int largestComplex()
        {
            long now = player.level().getGameTime();
            if (now != largestAt)
            {
                largestAt = now;
                var server = player.level().getServer();
                largest = ComplexRules.largest(research -> Knowledge.hasCompleted(server, player.getUUID(), research));
            }
            return largest;
        }

        /**
         * Looks the hoard up once a tick, however many of its slots are read, and counts it again only when it has changed.
         */
        private void countHoard()
        {
            long now = player.level().getGameTime();
            if (now == countedAt)
                return;
            countedAt = now;
            var purse = player.level().getBlockEntity(pos) instanceof GravingTableTile table ? table.purseFor(player) : null;
            var stamp = purse == null ? null : purse.stamp();
            if (Objects.equals(stamp, countedStamp))
                return;
            countedStamp = stamp;
            Arrays.fill(hoardCounts, 0);
            if (purse == null || purse.isBare())
                return;
            hoardCounts[0] = 1;
            for (var entry : purse.view().entrySet())
            {
                var stack = entry.getKey().toStack();
                if (stack.is(RuneContent.GRAVING_INK))
                    hoardCounts[HOARD_INK - LINKED] = cap(hoardCounts[HOARD_INK - LINKED] + entry.getValue());
                if (stack.is(VoidHeartItems.MEMORIAM_SHARD))
                    hoardCounts[HOARD_MEMORIAM - LINKED] = cap(hoardCounts[HOARD_MEMORIAM - LINKED] + entry.getValue());
                for (var size : SlateSize.values())
                    if (isBlankSlate(stack, size))
                        hoardCounts[HOARD_SLATE - LINKED + size.ordinal()] = cap(hoardCounts[HOARD_SLATE - LINKED + size.ordinal()] + entry.getValue());
                for (int i = 0; i < TEMPERS.length; i++)
                    if (isShardOf(stack, TEMPERS[i].habit()))
                        hoardCounts[HOARD_SHARD - LINKED + i] = cap(hoardCounts[HOARD_SHARD - LINKED + i] + entry.getValue());
            }
            for (int i = 0; i < TANK_ELEMENTS.length; i++)
                hoardCounts[RESERVE - LINKED + i] = cap(purse.essence(GravingTableTile.essenceOf(TANK_ELEMENTS[i])));
        }

        private static int cap(long value)
        {
            return (int) Math.min(SHORT_CAP, value);
        }

        @Override
        public void set(int index, int value)
        {
        }

        @Override
        public int getCount()
        {
            return DATA_SIZE;
        }
    }

    static int knownWord(Set<Glyph> known, int word)
    {
        int bits = 0;
        for (var glyph : known)
            if (Glyphs.rawId(glyph) / 16 == word)
                bits |= 1 << Glyphs.rawId(glyph) % 16;
        return bits;
    }

    public boolean knows(Glyph glyph)
    {
        return (data.get(Glyphs.rawId(glyph) / 16) & 1 << Glyphs.rawId(glyph) % 16) != 0;
    }

    public int bearableStrain()
    {
        return data.get(STRAIN);
    }

    public int tank(Glyph element)
    {
        for (int i = 0; i < TANK_ELEMENTS.length; i++)
            if (TANK_ELEMENTS[i] == element)
                return data.get(TANKS + i);
        return 0;
    }

    /**
     * Whether hoards back what this player graves here: only at a table they or their covenant placed, where hoards can be reached.
     */
    public boolean linked()
    {
        return data.get(LINKED) != 0;
    }

    public int hoardInk()
    {
        return data.get(HOARD_INK);
    }

    public int reserve(Glyph element)
    {
        for (int i = 0; i < TANK_ELEMENTS.length; i++)
            if (TANK_ELEMENTS[i] == element)
                return data.get(RESERVE + i);
        return 0;
    }

    public int hoardShards(Glyph temper)
    {
        for (int i = 0; i < TEMPERS.length; i++)
            if (TEMPERS[i] == temper)
                return data.get(HOARD_SHARD + i);
        return 0;
    }

    public int hoardMemoriam()
    {
        return data.get(HOARD_MEMORIAM);
    }

    public int hoardSlates(SlateSize size)
    {
        return data.get(HOARD_SLATE + size.ordinal());
    }

    public boolean knowsPattern(ComplexPattern pattern)
    {
        int index = ComplexPatterns.all().indexOf(pattern);
        // One no research lists only waits for the research that joins runes
        return index < 0 ? largestComplex() > 1 : (data.get(PATTERNS) & 1 << index) != 0;
    }

    /** The complex the tablet on the table holds a rubbing of, as a pattern to lay on it, or null with none there or other runes set in it since. */
    public @Nullable ComplexPattern rubbing()
    {
        var held = onTablet() ? workStack().get(VoidHeartDataComponents.RUNE_RUBBING) : null;
        if (!Objects.equals(held, rubbed))
        {
            rubbed = held;
            rubbing = held == null || held.isEmpty() ? null : RuneRubbings.pattern(held);
        }
        return rubbing != null && fit(rubbing) != PatternFit.HELD ? rubbing : null;
    }

    public ItemStack workStack()
    {
        return work.getItem(0);
    }

    /** The most runes this player may lay in one complex. */
    public int largestComplex()
    {
        return Math.max(1, data.get(COMPLEX_NODES));
    }

    /** Whether a Graven Tablet lies on the table, so the grid edits one of its nodes. */
    public boolean onTablet()
    {
        return workStack().getItem() instanceof GravenTabletItem;
    }

    public ComplexDesign design()
    {
        return onTablet() ? GravenTabletItem.design(workStack()) : ComplexDesign.EMPTY;
    }

    public int selected()
    {
        return selected;
    }

    /** Chooses the tablet node the grid edits, on the client as the screen picks it; the server follows from the buttons. */
    public void select(int node)
    {
        selected = Math.max(0, node);
    }

    /**
     * The weight the grid's bar shows against what the player bears: the whole complex for a tablet, the rune otherwise.
     */
    public int weight()
    {
        if (onTablet())
            return design().weight();
        var rune = rune();
        return rune == null ? 0 : rune.weight();
    }

    /**
     * The rune being edited, or null when the slot holds nothing to inscribe, such as a staff with no slate set in it.
     */
    public @Nullable Rune rune()
    {
        var stack = workStack();
        if (stack.getItem() instanceof RuneSlateItem slate)
            return slate.rune(stack);
        if (stack.getItem() instanceof GravenTabletItem)
        {
            var design = design();
            return selected < design.size() ? design.nodes().get(selected) : null;
        }
        return RuneHolders.rune(stack);
    }

    /**
     * What the rune is read against: the item it is set in, or for a bare slate, the carrier its trigger belongs to.
     */
    public RuneCarrier carrier()
    {
        if (onTablet())
            return RuneCarrier.COMPLEX_NODE;
        var holder = RuneHolders.carrierOf(workStack());
        if (holder != null)
            return holder;
        var rune = rune();
        return rune == null ? RuneCarrier.STAFF : RuneHolders.meantFor(rune);
    }

    /**
     * A press on the table aimed at what the player saw: the button, the digest of the slate or tablet seen and the serial of the tablet node it edits, -1
     * for none. The digest is too wide to share the button's int, so these go to the server as an {@link Edit} rather than a menu button.
     */
    public record Press(int button, int revision, int serial)
    {
    }

    /** Sent for a {@link Press}, which the server only takes from the menu the player has open. */
    public record Edit(int containerId, int button, int revision, int serial) implements CustomPacketPayload
    {
        public static final Type<Edit> TYPE = new Type<>(Identifier.fromNamespaceAndPath(MODID, "graving_edit"));

        public static final StreamCodec<RegistryFriendlyByteBuf, Edit> STREAM_CODEC = StreamCodec.composite(
                ByteBufCodecs.VAR_INT, Edit::containerId,
                ByteBufCodecs.VAR_INT, Edit::button,
                ByteBufCodecs.INT, Edit::revision,
                ByteBufCodecs.VAR_INT, Edit::serial,
                Edit::new);

        public Edit(int containerId, Press press)
        {
            this(containerId, press.button(), press.revision(), press.serial());
        }

        @Override
        public Type<? extends CustomPacketPayload> type()
        {
            return TYPE;
        }
    }

    public static void registerEdits()
    {
        PayloadTypeRegistry.serverboundPlay().register(Edit.TYPE, Edit.STREAM_CODEC);
        ServerPlayNetworking.registerGlobalReceiver(Edit.TYPE, (edit, context) ->
        {
            var player = context.player();
            player.resetLastActionTime();
            if (player.containerMenu instanceof GravingMenu menu && menu.containerId == edit.containerId() && !player.isSpectator() && menu.stillValid(player)
                    && menu.press(player, new Press(edit.button(), edit.revision(), edit.serial())))
                menu.broadcastChanges();
        });
    }

    public static int placeButton(Glyph glyph, int x, int y, int rotation)
    {
        return button(PLACE, x, y, rotation) | Glyphs.rawId(glyph) << 13;
    }

    /** Lays a glyph on a tablet node, carrying which node of the design seen it was aimed at. */
    public static Press placeOnNode(Glyph glyph, int x, int y, int rotation, int node, ComplexDesign seen)
    {
        return new Press(placeButton(glyph, x, y, rotation) | node << NODE_SHIFT | ON_TABLET, revision(seen, node), seen.serial(node));
    }

    /**
     * Lifts the glyph seen at that cell, carried along so a grid that changed under the click lifts nothing.
     */
    public static Press take(Placement seen, int x, int y, @Nullable Rune rune)
    {
        return new Press(takeButton(seen, x, y), revision(rune), -1);
    }

    /**
     * Lifts the glyph seen at that cell of a tablet node, carrying which node of the design seen it was aimed at. The glyph's own place and turn go along,
     * since the node's digest leaves its glyphs out so quick placements follow each other, and one laid there since in place of the one seen is not lifted.
     */
    public static Press takeFromNode(Placement seen, int x, int y, int node, ComplexDesign design)
    {
        return new Press(takeButton(seen, x, y) | node << NODE_SHIFT | ON_TABLET, revision(design, node), design.serial(node));
    }

    /** A lift at a cell, naming the glyph seen there with where its corner lay and how it was turned. */
    private static int takeButton(Placement seen, int x, int y)
    {
        return button(TAKE, x, y, seen.rotation()) | Glyphs.rawId(seen.glyph()) << 13 | (seen.x() & 15) << ORIGIN_SHIFT | (seen.y() & 15) << ORIGIN_SHIFT + 4;
    }

    /**
     * The slate's digest, the same on both sides, so a lift aimed at one slate lifts nothing from another laid there since.
     */
    static int revision(@Nullable Rune rune)
    {
        return rune == null ? 0 : rune.digest();
    }

    /**
     * The tablet's digest over every node and edge, so a node lifted or an edge drawn by index on one design does nothing to another, as when someone else
     * at the same table lifted a node before it.
     */
    static int revision(ComplexDesign design)
    {
        return revision(design, -1);
    }

    /**
     * The tablet's digest with the edited node's own glyphs left out, so a player's quick placements on one node follow each other, while a node lifted or
     * set before it, or redrawn beside it, sends the edit nowhere.
     */
    static int revision(ComplexDesign design, int edited)
    {
        // FNV-1a over every value, finished so each bit of them moves every bit of the digest
        int hash = mix(0x811C9DC5, edited + 1);
        hash = mix(hash, design.size());
        for (int i = 0; i < design.size(); i++)
        {
            var node = design.nodes().get(i);
            hash = mix(hash, design.serial(i));
            hash = mix(hash, i == edited ? node.slate().ordinal() : node.digest());
        }
        hash = mix(hash, design.edges().size());
        for (var edge : design.edges())
            hash = mix(mix(hash, edge.from()), edge.to());
        hash ^= hash >>> 16;
        hash *= 0x85EBCA6B;
        hash ^= hash >>> 13;
        hash *= 0xC2B2AE35;
        return hash ^ hash >>> 16;
    }

    private static int mix(int hash, int value)
    {
        return (hash ^ value) * 0x01000193;
    }

    public static int setSlateButton()
    {
        return SET_SLATE;
    }

    /** Lifts the slate out of a staff, weapon or armor piece. */
    public static int takeSlateButton()
    {
        return TAKE_SLATE;
    }

    /** Lifts a node's slate out of the tablet design seen. */
    public static Press takeNode(int node, ComplexDesign seen)
    {
        return new Press(TAKE_NODE | node << NODE_SHIFT, revision(seen), seen.serial(node));
    }

    /** Lays a whole pattern on the blank tablet or slate seen on the table. */
    public Press layPattern(ComplexPattern pattern)
    {
        int index = ComplexPatterns.all().indexOf(pattern);
        int named = index < 0 ? RUBBING : index;
        return new Press(LAY_PATTERN | named << 13, patternRevision(named), -1);
    }

    /** The work's digest, with the rubbing on it for a press that lays that one, so another tablet's rubbing is never laid in place of the one seen. */
    private int patternRevision(int pattern)
    {
        var held = pattern == RUBBING ? workStack().get(VoidHeartDataComponents.RUNE_RUBBING) : null;
        return held == null ? workRevision() : mix(workRevision(), revision(held));
    }

    private int workRevision()
    {
        return onTablet() ? revision(design()) : revision(rune());
    }

    /** What the table's work comes to for a pattern. */
    public enum PatternFit
    {
        /** No tablet nor slate lies there. */
        NOTHING,
        /** A slate, where the pattern has more than one rune. */
        SLATE,
        /** A tablet or slate that holds something else already. */
        HELD,
        LAID,
        BLANK
    }

    public PatternFit fit(ComplexPattern pattern)
    {
        if (onTablet())
            return design().isEmpty() ? PatternFit.BLANK : pattern.matches(design()) ? PatternFit.LAID : PatternFit.HELD;
        if (!(workStack().getItem() instanceof RuneSlateItem slate))
            return PatternFit.NOTHING;
        if (!pattern.single() || !pattern.design().nodes().getFirst().slate().fitsWithin(slate.size()))
            return PatternFit.SLATE;
        var rune = slate.rune(workStack());
        return rune.isEmpty() ? PatternFit.BLANK : pattern.matches(rune) ? PatternFit.LAID : PatternFit.HELD;
    }

    /** What laying the pattern on the table's work takes: its glyphs alone on a slate, and each rune's slate, memoriam and ink too on a tablet. */
    public GravingPrice price(ComplexPattern pattern)
    {
        return pattern.single() && workStack().getItem() instanceof RuneSlateItem ? GravingPrice.of(pattern.design().nodes().getFirst().placements())
                : GravingPrice.of(pattern.design());
    }

    private static boolean hasStudied(ServerPlayer player, ComplexPattern pattern)
    {
        return pattern.research().stream().allMatch(research -> Knowledge.hasCompleted(player.level().getServer(), player.getUUID(), research));
    }

    private boolean layPattern(Player player, @Nullable ComplexPattern pattern)
    {
        if (pattern == null || !(player instanceof ServerPlayer graver) || fit(pattern) != PatternFit.BLANK)
            return false;
        var server = graver.level().getServer();
        // Asked for now rather than read from the synced words, as for a glyph laid by hand
        if (!hasStudied(graver, pattern)
                || !Knowledge.of(server, graver.getUUID()).knownGlyphs(Knowledge.tree(graver.level().registryAccess())).containsAll(pattern.glyphs()))
            return false;
        if (onTablet() && pattern.design().size() > Math.min(largestComplex(), ComplexRules.MOST_NODES) || pattern.design().weight() > bearableStrain())
            return false;
        if (!graver.isCreative() && !payWhole(graver, price(pattern)))
            return false;
        if (onTablet())
        {
            // Built onto the design there, so an emptied tablet never gives a serial twice
            var design = design();
            for (var rune : pattern.design().nodes())
                design = design.withNode(rune);
            for (var edge : pattern.design().edges())
                design = design.toggled(edge.from(), edge.to());
            workStack().set(VoidHeartDataComponents.RUNE_COMPLEX, design);
        }
        else
            workStack().set(VoidHeartDataComponents.RUNE, new Rune(rune().slate(), pattern.design().nodes().getFirst().placements()));
        work.setChanged();
        sound(graver, true);
        return true;
    }

    /** Takes a whole price or none of it: everything is counted afresh before anything is taken. */
    private boolean payWhole(ServerPlayer graver, GravingPrice price)
    {
        var items = new LinkedHashMap<Predicate<ItemStack>, Integer>();
        price.slates().forEach((size, count) -> items.put(stack -> isBlankSlate(stack, size), count));
        items.put(stack -> stack.is(RuneContent.GRAVING_INK), price.ink());
        // A shard of memoriam may carry a temper's habit too, so tempers take the other crystals first and no memoriam is counted for both
        int memoriam = price.memoriam();
        for (var shard : price.shards().entrySet())
        {
            var habit = shard.getKey().habit();
            Predicate<ItemStack> other = stack -> isShardOf(stack, habit) && !isMemoriam(stack);
            int fromOther = (int) Math.min(shard.getValue(), countInInventory(graver, other) + inPurse(purse(graver), other));
            items.put(other, fromOther);
            items.put(stack -> isShardOf(stack, habit) && isMemoriam(stack), shard.getValue() - fromOther);
            memoriam += shard.getValue() - fromOther;
        }
        if (!holds(graver, GravingMenu::isMemoriam, memoriam))
            return false;
        // Taken last, from what the tempers leave
        items.put(GravingMenu::isMemoriam, price.memoriam());
        for (var item : items.entrySet())
            if (!holds(graver, item.getKey(), item.getValue()))
                return false;
        for (var essence : price.essence().entrySet())
            if (!takeEssence(graver, essence.getKey(), essence.getValue(), false))
                return false;
        items.forEach((matches, count) -> take(graver, matches, count));
        price.essence().forEach((element, amount) -> takeEssence(graver, element, amount, true));
        if (price.corruption() > 0)
            Corruption.raise(graver, price.corruption());
        return true;
    }

    public static boolean isBlankSlate(ItemStack stack, SlateSize size)
    {
        return stack.is(RuneContent.slate(size)) && !stack.has(VoidHeartDataComponents.RUNE);
    }

    /** Rehearses the face rune or the tablet on the table in the world, keeping the tablet's chosen node. */
    public static int rehearseButton(int node)
    {
        return REHEARSE | node << NODE_SHIFT;
    }

    /**
     * Whether what lies on the table can be rehearsed in the world: a rune read as a face rune, or a tablet with a design.
     */
    public boolean rehearsable()
    {
        if (onTablet())
            return !design().isEmpty();
        var rune = rune();
        return rune != null && carrier() == RuneCarrier.FACE && RuneGrammar.reads(rune, RuneCarrier.FACE);
    }

    private boolean rehearse(Player player)
    {
        if (!rehearsable())
            return false;
        if (!(player instanceof ServerPlayer rehearser))
            return true;
        if (onTablet())
        {
            var design = design();
            return net.voxelindustry.voidheart.common.content.rune.face.RuneRehearsals.start(rehearser, pos, design.nodes(), design.graph(), true);
        }
        var rune = rune();
        return net.voxelindustry.voidheart.common.content.rune.face.RuneRehearsals.start(rehearser, pos, List.of(rune),
                new net.voxelindustry.voidheart.common.content.rune.complex.ComplexGraph(List.of(rune.slate()), List.of()), false);
    }

    /**
     * Draws an edge from one tablet node to another, or erases it where it already runs, on the design seen. Which of the two is carried along, so a second
     * click meant to draw the edge never erases it.
     */
    public static Press link(int from, int to, ComplexDesign seen)
    {
        return new Press(button(LINK, to, seen.linked(from, to) ? 1 : 0, 0) | from << NODE_SHIFT, revision(seen), -1);
    }

    private static int button(int action, int x, int y, int rotation)
    {
        return action | (rotation & 3) << 3 | (x & 15) << 5 | (y & 15) << 9;
    }

    /** Takes only the presses aimed at nothing in particular; the rest come as an {@link Edit}. */
    @Override
    public boolean clickMenuButton(Player player, int id)
    {
        int action = id & 7;
        boolean aimed = action == TAKE || action == TAKE_NODE || action == LINK || action == LAY_PATTERN || (id & ON_TABLET) != 0;
        return act(player, id, aimed ? null : new Press(id, 0, -1));
    }

    /** Takes a press aimed at what the player saw, on either side. */
    public boolean press(Player player, Press press)
    {
        return act(player, press.button(), press);
    }

    private boolean act(Player player, int id, @Nullable Press press)
    {
        int action = id & 7;
        int rotation = id >> 3 & 3;
        int x = id >> 5 & 15;
        int y = id >> 9 & 15;
        int glyph = id >>> 13 & 63;
        if (action != SET_SLATE)
            selected = id >>> NODE_SHIFT & 15;
        boolean accepted = press != null && switch (action)
        {
            case PLACE -> aimedHere(id, press) && glyph < Glyphs.count() && place(player, Glyphs.byRawId(glyph), x, y, rotation);
            case TAKE -> aimedHere(id, press) && glyph < Glyphs.count()
                         && take(player, new Placement(Glyphs.byRawId(glyph), id >>> ORIGIN_SHIFT & 15, id >>> ORIGIN_SHIFT + 4 & 15, rotation), x, y, press.revision());
            case SET_SLATE -> setSlate(player);
            case TAKE_SLATE -> !onTablet() && takeSlate(player);
            // A node or an edge named by index on a design that changed since is not this one's
            case TAKE_NODE -> onTablet() && sameNode(press) && revision(design()) == press.revision() && takeNode(player);
            case LINK -> revision(design()) == press.revision() && link(player, x, y == 1);
            case REHEARSE -> rehearse(player);
            case LAY_PATTERN -> patternRevision(glyph) == press.revision() && layPattern(player, glyph == RUBBING ? rubbing() : ComplexPatterns.at(glyph));
            default -> false;
        };
        if (!accepted && player instanceof ServerPlayer)
            sendAllDataToRemote();
        return accepted;
    }

    /** Whether a glyph edit was aimed at what lies on the table: the staff or slate itself, or the very tablet node it names on the design seen. */
    private boolean aimedHere(int id, Press press)
    {
        if ((id & ON_TABLET) == 0)
            return !onTablet();
        return onTablet() && sameNode(press) && revision(design(), selected) == press.revision();
    }

    /** Whether the node selected is the one the press saw there, and not another slate set in its place since. */
    private boolean sameNode(Press press)
    {
        var design = design();
        return selected < design.size() && design.serial(selected) == press.serial();
    }

    /**
     * Why a glyph can't be laid there, or null when it can. The price is checked only on the server, which holds the table and the inventory.
     */
    public @Nullable String refusal(Glyph glyph, int x, int y, int rotation)
    {
        return refusal(glyph, x, y, rotation, knows(glyph));
    }

    /**
     * Why a glyph can't be laid there, with whether the player knows it told rather than read from the synced words.
     */
    private @Nullable String refusal(Glyph glyph, int x, int y, int rotation, boolean known)
    {
        var rune = rune();
        if (rune == null)
            return "nothing";
        if (!known)
            return "unknown";
        if (rune.refusal(glyph, x, y, rotation) != null)
            return "space";
        if (weight() + glyph.weight() > bearableStrain())
            return "strain";
        if (!canAfford(glyph))
            return "price";
        return null;
    }

    /**
     * Whether the table, the player's hoard or their inventory holds the glyph's price. Both sides know: the tanks are synced, and so is the inventory.
     */
    public boolean canAfford(Glyph glyph)
    {
        if (player.isCreative())
            return true;
        var cost = RuneBalance.cost(glyph);
        return switch (cost.payment())
        {
            case ESSENCE -> tank(glyph) + reserve(glyph) >= cost.amount();
            case INK -> countInInventory(player, stack -> stack.is(RuneContent.GRAVING_INK)) + data.get(HOARD_INK) >= cost.amount();
            case SHARD -> countInInventory(player, stack -> isShardOf(stack, glyph.habit())) + hoardShards(glyph) >= cost.amount();
            // Corruption can always be paid
            case CORRUPTION -> true;
        };
    }

    private static int countInInventory(Player player, Predicate<ItemStack> matches)
    {
        var inventory = player.getInventory();
        int found = 0;
        for (int i = 0; i < inventory.getContainerSize(); i++)
            if (matches.test(inventory.getItem(i)))
                found += inventory.getItem(i).getCount();
        return found;
    }

    private boolean place(Player player, Glyph glyph, int x, int y, int rotation)
    {
        if (player.level().isClientSide())
            return false;
        // The synced words and stock are read once a tick: what the player knows now is asked for, a glyph learned this very tick included, and the price
        // itself is judged by pay, against what the table, hoard and inventory hold now
        boolean known = Knowledge.of(player.level().getServer(), player.getUUID()).knownGlyphs(Knowledge.tree(player.level().registryAccess())).contains(glyph);
        var refused = refusal(glyph, x, y, rotation, known);
        if (refused != null && !"price".equals(refused))
            return false;
        if (!pay(player, glyph))
            return false;
        store(rune().with(new Placement(glyph, x, y, rotation)));
        sound(player, true);
        return true;
    }

    private boolean take(Player player, Placement seen, int x, int y, int revision)
    {
        var rune = rune();
        // A tablet node was already matched against the design seen
        if (rune == null || !onTablet() && revision(rune) != revision)
            return false;
        var placement = rune.at(x, y);
        if (placement == null || !placement.equals(seen))
            return false;
        store(rune.without(placement));
        sound(player, false);
        return true;
    }

    private void store(Rune rune)
    {
        var stack = workStack();
        if (stack.getItem() instanceof GravenTabletItem)
        {
            stack.set(VoidHeartDataComponents.RUNE_COMPLEX, design().withRune(selected, rune));
            work.setChanged();
            return;
        }
        // A slate cleared again stacks with blank ones; a staff keeps its empty slate
        if (rune.isEmpty() && stack.getItem() instanceof RuneSlateItem)
            stack.remove(VoidHeartDataComponents.RUNE);
        else
            stack.set(VoidHeartDataComponents.RUNE, rune);
        work.setChanged();
    }

    /**
     * Why the slate on the cursor can't be set into what lies in the slot, or null when it can: the item must take a slate, hold none yet and take one that
     * size. A weapon or armor piece must also be made to remember the rune, with memoriam and Graving Ink, from the inventory or the hoards the table draws on.
     */
    public @Nullable String setRefusal()
    {
        if (onTablet())
            return nodeRefusal();
        var holder = workStack();
        var carrier = RuneHolders.carrierOf(holder);
        if (carrier == null || !(getCarried().getItem() instanceof RuneSlateItem slate))
            return "nothing";
        if (RuneHolders.rune(holder) != null)
            return "held";
        if (!slate.size().fitsWithin(carrier.largest()))
            return "slate_size";
        if (rememberedBy(carrier) && data.get(ARMS) == 0)
            return "arms";
        if (rememberedBy(carrier) && !player.isCreative()
                && (countInInventory(player, stack -> stack.is(VoidHeartItems.MEMORIAM_SHARD)) + data.get(HOARD_MEMORIAM) < RuneBalance.GEAR_MEMORIAM
                    || countInInventory(player, stack -> stack.is(RuneContent.GRAVING_INK)) + data.get(HOARD_INK) < RuneBalance.GEAR_INK))
            return "memory";
        return null;
    }

    /**
     * Why the slate on the cursor can't be set into the tablet as a new node, or null when it can: a complex takes nothing larger than a Greater slate, no more
     * runes than the player's research allows, no more weight than they bear, and memoriam and ink to remember each.
     */
    private @Nullable String nodeRefusal()
    {
        if (!(getCarried().getItem() instanceof RuneSlateItem slate))
            return "nothing";
        if (!slate.size().fitsWithin(RuneCarrier.COMPLEX_NODE.largest()))
            return "slate_size";
        var design = design();
        if (design.size() >= Math.min(largestComplex(), ComplexRules.MOST_NODES))
            return "full";
        if (design.weight() + slate.rune(getCarried()).weight() > bearableStrain())
            return "strain";
        if (!player.isCreative()
                && (countInInventory(player, stack -> stack.is(VoidHeartItems.MEMORIAM_SHARD)) + data.get(HOARD_MEMORIAM) < RuneBalance.TABLET_NODE_MEMORIAM
                    || countInInventory(player, stack -> stack.is(RuneContent.GRAVING_INK)) + data.get(HOARD_INK) < RuneBalance.TABLET_NODE_INK))
            return "memory";
        return null;
    }

    /**
     * Whether setting a slate into the carrier costs memoriam and ink. The staff's memoriam core already remembers.
     */
    public static boolean rememberedBy(RuneCarrier carrier)
    {
        return carrier == RuneCarrier.WEAPON || carrier == RuneCarrier.ARMOR;
    }

    /**
     * Sets the slate on the cursor into the staff, weapon or armor piece in the slot.
     */
    private boolean setSlate(Player player)
    {
        if (setRefusal() != null)
            return false;
        if (onTablet())
            return setNode(player);
        var holder = workStack();
        var carried = getCarried();
        var slate = (RuneSlateItem) carried.getItem();
        var carrier = RuneHolders.carrierOf(holder);
        if (rememberedBy(carrier) && !player.isCreative() && !player.level().isClientSide())
        {
            Predicate<ItemStack> memoriam = stack -> stack.is(VoidHeartItems.MEMORIAM_SHARD);
            Predicate<ItemStack> ink = stack -> stack.is(RuneContent.GRAVING_INK);
            // Both are counted afresh before either is taken, so a shortfall of one never spends the other
            if (!holds(player, memoriam, RuneBalance.GEAR_MEMORIAM) || !holds(player, ink, RuneBalance.GEAR_INK)
                    || !take(player, memoriam, RuneBalance.GEAR_MEMORIAM) || !take(player, ink, RuneBalance.GEAR_INK))
                return false;
        }
        holder.set(VoidHeartDataComponents.RUNE, slate.rune(carried));
        carried.shrink(1);
        work.setChanged();
        sound(player, true);
        return true;
    }

    /**
     * Sets the slate on the cursor into the tablet as its last node, paying the memoriam and ink that remember it.
     */
    private boolean setNode(Player player)
    {
        var carried = getCarried();
        var slate = (RuneSlateItem) carried.getItem();
        if (!player.isCreative() && !player.level().isClientSide())
        {
            Predicate<ItemStack> memoriam = stack -> stack.is(VoidHeartItems.MEMORIAM_SHARD);
            Predicate<ItemStack> ink = stack -> stack.is(RuneContent.GRAVING_INK);
            if (!holds(player, memoriam, RuneBalance.TABLET_NODE_MEMORIAM) || !holds(player, ink, RuneBalance.TABLET_NODE_INK)
                    || !take(player, memoriam, RuneBalance.TABLET_NODE_MEMORIAM) || !take(player, ink, RuneBalance.TABLET_NODE_INK))
                return false;
        }
        var design = design().withNode(slate.rune(carried));
        workStack().set(VoidHeartDataComponents.RUNE_COMPLEX, design);
        selected = design.size() - 1;
        carried.shrink(1);
        work.setChanged();
        sound(player, true);
        return true;
    }

    /**
     * Lifts the selected node out of the tablet as its slate, glyphs and all, with its edges. The memoriam that remembered it comes back, while its ink is
     * spent.
     */
    private boolean takeNode(Player player)
    {
        var design = design();
        if (selected >= design.size())
            return false;
        var rune = design.nodes().get(selected);
        var slate = new ItemStack(RuneContent.slate(rune.slate()));
        if (!rune.isEmpty())
            slate.set(VoidHeartDataComponents.RUNE, rune);
        if (getCarried().isEmpty())
            setCarried(slate);
        else if (!moveItemStackTo(slate, FIRST_INV, ALL_END, false))
            return false;
        // An emptied tablet keeps its design, so the serials it gave are never given again
        var left = design.withoutNode(selected);
        workStack().set(VoidHeartDataComponents.RUNE_COMPLEX, left);
        selected = Math.max(0, Math.min(selected, left.size() - 1));
        returnMemoriam(player, RuneBalance.TABLET_NODE_MEMORIAM);
        work.setChanged();
        sound(player, false);
        return true;
    }

    /** Gives back the memoriam a lifted slate was remembered with, never to a creative player, who set it in for free. */
    private static void returnMemoriam(Player player, int count)
    {
        if (!player.isCreative() && !player.level().isClientSide())
            player.getInventory().placeItemBackInInventory(new ItemStack(VoidHeartItems.MEMORIAM_SHARD, count), Prediction.SERVER_ONLY);
    }

    /**
     * Why an edge from the selected node to another can't be drawn, or null when it can. Erasing one always can.
     */
    public @Nullable String linkRefusal(int from, int to)
    {
        var design = design();
        if (!onTablet() || from == to || from >= design.size() || to >= design.size())
            return "nothing";
        if (!design.linked(from, to) && design.weight() + RuneBalance.EDGE_WEIGHT > bearableStrain())
            return "strain";
        return null;
    }

    private boolean link(Player player, int to, boolean erasing)
    {
        if (linkRefusal(selected, to) != null || design().linked(selected, to) != erasing)
            return false;
        workStack().set(VoidHeartDataComponents.RUNE_COMPLEX, design().toggled(selected, to));
        work.setChanged();
        sound(player, true);
        return true;
    }

    /**
     * Lifts the slate out of what lies in the slot, glyphs and all, onto the cursor or into the inventory. The memoriam a weapon or armor piece was made to
     * remember it with comes back, while its ink is spent.
     */
    private boolean takeSlate(Player player)
    {
        var holder = workStack();
        var rune = RuneHolders.rune(holder);
        if (rune == null)
            return false;
        var slate = new ItemStack(RuneContent.slate(rune.slate()));
        if (!rune.isEmpty())
            slate.set(VoidHeartDataComponents.RUNE, rune);
        if (getCarried().isEmpty())
            setCarried(slate);
        else if (!moveItemStackTo(slate, FIRST_INV, ALL_END, false))
            return false;
        holder.remove(VoidHeartDataComponents.RUNE);
        if (rememberedBy(RuneHolders.carrierOf(holder)))
            returnMemoriam(player, RuneBalance.GEAR_MEMORIAM);
        work.setChanged();
        sound(player, false);
        return true;
    }

    private boolean pay(Player player, Glyph glyph)
    {
        if (player.isCreative())
            return true;
        var cost = RuneBalance.cost(glyph);
        return switch (cost.payment())
        {
            case ESSENCE -> takeEssence(player, glyph, cost.amount(), true);
            case INK -> take(player, stack -> stack.is(RuneContent.GRAVING_INK), cost.amount());
            case SHARD -> take(player, stack -> isShardOf(stack, glyph.habit()), cost.amount());
            case CORRUPTION ->
            {
                if (player instanceof ServerPlayer graver)
                    Corruption.raise(graver, cost.amount());
                yield true;
            }
        };
    }

    /**
     * Whether the table's tanks and the reserves behind it hold this much of an element's essence, taking it from the tanks first, then from the reserves for
     * what they lack, unless it is only asked for.
     */
    private boolean takeEssence(Player player, Glyph element, int amount, boolean taking)
    {
        var essence = GravingTableTile.essenceOf(element);
        if (essence == null || !(player.level().getBlockEntity(pos) instanceof GravingTableTile table))
            return false;
        int fromTank = Math.min(table.held(essence), amount);
        int fromReserve = amount - fromTank;
        var purse = fromReserve > 0 ? table.purseFor(player) : null;
        if (fromReserve > 0 && (purse == null || purse.essence(essence) < fromReserve))
            return false;
        if (!taking)
            return true;
        table.spend(essence, fromTank);
        if (fromReserve > 0)
            purse.takeEssence(essence, fromReserve);
        return true;
    }

    public static boolean isMemoriam(ItemStack stack)
    {
        return stack.is(VoidHeartItems.MEMORIAM_SHARD);
    }

    public static boolean isShardOf(ItemStack stack, @Nullable CrystalHabit habit)
    {
        if (habit == null || stack.has(VoidHeartDataComponents.CRYSTAL_SOAK))
            return false;
        boolean shard = false;
        for (var kind : CrystalKind.values())
            shard |= stack.is(CrystalBundles.shard(kind));
        return shard && CrystalBundles.habitOf(stack) == habit;
    }

    private @Nullable Purse purse(Player player)
    {
        return player.level().getBlockEntity(pos) instanceof GravingTableTile table ? table.purseFor(player) : null;
    }

    private static long inPurse(@Nullable Purse purse, Predicate<ItemStack> matches)
    {
        return purse == null ? 0 : purse.count(kind -> matches.test(kind.toStack()));
    }

    /**
     * Whether the inventory and the hoard hold this many, counted now rather than from the synced counts.
     */
    private boolean holds(Player player, Predicate<ItemStack> matches, int count)
    {
        int carried = Math.min(count, countInInventory(player, matches));
        return carried >= count || inPurse(purse(player), matches) >= count - carried;
    }

    /**
     * Takes from the inventory first, then from the hoards the table lets the player draw on, all or nothing.
     */
    private boolean take(Player player, Predicate<ItemStack> matches, int count)
    {
        var purse = purse(player);
        int carried = Math.min(count, countInInventory(player, matches));
        int fromHoard = count - carried;
        if (fromHoard > 0)
        {
            if (inPurse(purse, matches) < fromHoard)
                return false;
            purse.take(kind -> matches.test(kind.toStack()), null, fromHoard);
        }
        return carried == 0 || takeFromInventory(player, matches, carried);
    }

    private static boolean takeFromInventory(Player player, Predicate<ItemStack> matches, int count)
    {
        var inventory = player.getInventory();
        if (countInInventory(player, matches) < count)
            return false;
        int left = count;
        for (int i = 0; i < inventory.getContainerSize() && left > 0; i++)
        {
            var stack = inventory.getItem(i);
            if (!matches.test(stack))
                continue;
            int taken = Math.min(left, stack.getCount());
            stack.shrink(taken);
            left -= taken;
        }
        inventory.setChanged();
        return true;
    }

    private void sound(Player player, boolean placed)
    {
        if (!player.level().isClientSide())
            player.level().playSound(null, pos, placed ? SoundEvents.AMETHYST_BLOCK_RESONATE : SoundEvents.AMETHYST_BLOCK_HIT, SoundSource.BLOCKS, 0.7F,
                    placed ? 1.1F : 0.7F);
    }

    @Override
    public ItemStack quickMoveStack(Player player, int index)
    {
        var slot = slots.get(index);
        if (!slot.hasItem())
            return ItemStack.EMPTY;
        var stack = slot.getItem();
        var original = stack.copy();

        boolean moved;
        boolean toWork = index != WORK_SLOT && slots.get(WORK_SLOT).mayPlace(stack) && !slots.get(WORK_SLOT).hasItem();
        if (index == WORK_SLOT)
            moved = moveItemStackTo(stack, FIRST_INV, ALL_END, true);
        else if (toWork)
            moved = moveItemStackTo(stack, WORK_SLOT, WORK_SLOT + 1, false);
        else if (index < MAIN_END)
            moved = moveItemStackTo(stack, MAIN_END, ALL_END, false);
        else
            moved = moveItemStackTo(stack, FIRST_INV, MAIN_END, false);
        if (!moved)
            return ItemStack.EMPTY;
        if (stack.isEmpty())
            slot.setByPlayer(ItemStack.EMPTY);
        else
            slot.setChanged();
        if (stack.getCount() == original.getCount())
            return ItemStack.EMPTY;
        slot.onTake(player, stack);
        // One slate on the table is all it takes; returning the stack would loop and shuffle the rest of it into the hotbar
        return toWork ? ItemStack.EMPTY : original;
    }

    @Override
    public boolean stillValid(Player player)
    {
        // A table broken and set down again holds a new slot, which this menu no longer shows
        return player.isAlive() && player.level().getBlockEntity(pos) instanceof GravingTableTile table && table.work() == work
                && net.voxelindustry.voidheart.common.content.body.farhand.FarHand.keeps(player, pos, 8);
    }
}
