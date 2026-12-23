package net.voxelindustry.voidheart.common.content.armillary;

import io.netty.buffer.ByteBuf;
import net.fabricmc.fabric.api.networking.v1.PayloadTypeRegistry;
import net.fabricmc.fabric.api.networking.v1.ServerPlayNetworking;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.ComponentSerialization;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.Identifier;
import net.voxelindustry.voidheart.common.energy.machine.MachinePower;
import net.voxelindustry.voidheart.common.world.daedalus.DaedalusTheme;
import net.voxelindustry.voidheart.common.world.daedalus.DistrictPos;
import net.voxelindustry.voidheart.common.world.daedalus.VoidDaedalus;
import net.voxelindustry.voidheart.common.world.dungeon.DungeonTheme;

import java.util.ArrayList;
import java.util.List;
import java.util.Optional;

import static net.voxelindustry.voidheart.VoidHeart.MODID;

public final class ArmillaryPayloads
{
    public static final int HIDDEN_THEME = -1;

    /**
     * A bubble as its chart shows it. The theme stays hidden from clients until a root has reached the bubble.
     */
    public record BubbleView(int id, int difficulty, int size, int theme, float x, long seed, int age, int fadesIn, int searchDuration, boolean broken)
    {
        public static final int NEVER = -1;

        private static final StreamCodec<ByteBuf, BubbleView> STREAM_CODEC = new StreamCodec<>()
        {
            @Override
            public BubbleView decode(ByteBuf buffer)
            {
                return new BubbleView(ByteBufCodecs.VAR_INT.decode(buffer), ByteBufCodecs.VAR_INT.decode(buffer), ByteBufCodecs.VAR_INT.decode(buffer), ByteBufCodecs.VAR_INT.decode(buffer),
                        ByteBufCodecs.FLOAT.decode(buffer), ByteBufCodecs.LONG.decode(buffer), ByteBufCodecs.VAR_INT.decode(buffer), ByteBufCodecs.VAR_INT.decode(buffer),
                        ByteBufCodecs.VAR_INT.decode(buffer), ByteBufCodecs.BOOL.decode(buffer));
            }

            @Override
            public void encode(ByteBuf buffer, BubbleView view)
            {
                ByteBufCodecs.VAR_INT.encode(buffer, view.id());
                ByteBufCodecs.VAR_INT.encode(buffer, view.difficulty());
                ByteBufCodecs.VAR_INT.encode(buffer, view.size());
                ByteBufCodecs.VAR_INT.encode(buffer, view.theme());
                ByteBufCodecs.FLOAT.encode(buffer, view.x());
                ByteBufCodecs.LONG.encode(buffer, view.seed());
                ByteBufCodecs.VAR_INT.encode(buffer, view.age());
                ByteBufCodecs.VAR_INT.encode(buffer, view.fadesIn());
                ByteBufCodecs.VAR_INT.encode(buffer, view.searchDuration());
                ByteBufCodecs.BOOL.encode(buffer, view.broken());
            }
        };

        static BubbleView of(VoidBubble bubble, ArmillaryChart chart, ArmillaryChart.Rules rules)
        {
            boolean revealed = bubble.id() == chart.getTargetId() && chart.getPhase().ordinal() >= ArmillaryChart.Phase.REACHED.ordinal();
            long age = chart.age() - bubble.foundAt();
            int fadesIn = bubble.fadeAt() == VoidBubble.NEVER ? NEVER : (int) Math.max(0, bubble.fadeAt() - chart.age());
            return new BubbleView(bubble.id(), bubble.difficulty(), bubble.size().ordinal(), revealed ? bubble.theme().id() : HIDDEN_THEME, bubble.x(), bubble.seed(), (int) age, fadesIn,
                    ArmillaryChart.searchDuration(bubble.difficulty(), rules), bubble.broken());
        }
    }

    /**
     * The Daedalus as this viewer's chart shows it: only a shadow until they have studied it. Where the root comes down and the district it opens on stay unknown until the root gets there.
     */
    public record StrataView(boolean known, boolean studied, boolean reveal, boolean deep, float x, long seed, int theme, Optional<Component> district, int searchDuration, int cost)
    {
        public static final StrataView NONE = new StrataView(false, false, false, false, 0, 0, HIDDEN_THEME, Optional.empty(), 0, 0);

        private static final StreamCodec<RegistryFriendlyByteBuf, StrataView> STREAM_CODEC = StreamCodec.composite(
                ByteBufCodecs.BOOL, StrataView::known,
                ByteBufCodecs.BOOL, StrataView::studied,
                ByteBufCodecs.BOOL, StrataView::reveal,
                ByteBufCodecs.BOOL, StrataView::deep,
                ByteBufCodecs.FLOAT, StrataView::x,
                ByteBufCodecs.LONG, StrataView::seed,
                ByteBufCodecs.VAR_INT, StrataView::theme,
                ComponentSerialization.TRUSTED_OPTIONAL_STREAM_CODEC, StrataView::district,
                ByteBufCodecs.VAR_INT, StrataView::searchDuration,
                ByteBufCodecs.VAR_INT, StrataView::cost,
                StrataView::new);

        /**
         * @param studied whether this viewer has the research that teaches them to read the strata's carving, read or not
         * @param reveal whether this viewer is seeing it come into focus, the first time they look after studying it
         * (deep, sent alongside, is whether the owner has opened enough of the deepest bubbles to feel the strata, which brings the study into reach)
         */
        static StrataView of(ArmillaryChart chart, ArmillaryChart.Rules rules, boolean known, boolean studied, boolean reveal, boolean deep, int cost, long worldSeed)
        {
            var point = chart.getStrata();
            if (point == null)
                return new StrataView(known, studied, reveal, deep, 0, 0, HIDDEN_THEME, Optional.empty(), rules.strataSearchTicks(), cost);

            boolean revealed = chart.getPhase().ordinal() >= ArmillaryChart.Phase.REACHED.ordinal();
            var district = new DistrictPos(point.districtX(), point.districtZ());
            return new StrataView(known, studied, reveal, deep, point.x(), point.seed(), revealed && known ? DaedalusTheme.at(district).ordinal() : HIDDEN_THEME,
                    revealed && known ? Optional.of(VoidDaedalus.nameOf(worldSeed, district)) : Optional.empty(), rules.strataSearchTicks(), cost);
        }
    }

    /**
     * The Shores as this viewer's chart shows it: nothing until they have studied it, then light through the strata's cracks, and the coast itself once they
     * have read its mosaic, which the chart scrolls down to.
     *
     * @param known    whether this viewer has read the mosaic, so the chart scrolls down to the coast and may reach for it
     * @param studied  whether this viewer has studied the Shores, which lights the strata's cracks from under
     * @param portolan whether the Portolan lies in the core, without which the rings can't reach for the Shores
     * @param x        where the root comes down on the coast, while the Shores is the target
     */
    public record ShoresView(boolean known, boolean studied, boolean portolan, float x, long seed, int searchDuration, int cost)
    {
        public static final ShoresView NONE = new ShoresView(false, false, false, 0, 0, 0, 0);

        private static final StreamCodec<RegistryFriendlyByteBuf, ShoresView> STREAM_CODEC = StreamCodec.composite(
                ByteBufCodecs.BOOL, ShoresView::known,
                ByteBufCodecs.BOOL, ShoresView::studied,
                ByteBufCodecs.BOOL, ShoresView::portolan,
                ByteBufCodecs.FLOAT, ShoresView::x,
                ByteBufCodecs.LONG, ShoresView::seed,
                ByteBufCodecs.VAR_INT, ShoresView::searchDuration,
                ByteBufCodecs.VAR_INT, ShoresView::cost,
                ShoresView::new);

        static ShoresView of(ArmillaryChart chart, ArmillaryChart.Rules rules, boolean known, boolean studied, boolean portolan, int cost)
        {
            var point = chart.getShores();
            if (point == null)
                return new ShoresView(known, studied, portolan, 0, 0, rules.shoresSearchTicks(), cost);
            return new ShoresView(known, studied, portolan, point.x(), point.seed(), rules.shoresSearchTicks(), cost);
        }
    }

    /**
     * What an armillary's screen draws, sent every second while it is open and after every change.
     */
    public record View(List<BubbleView> bubbles, int target, int phase, int searchTicks, int searchDuration, int stage, int pearls, int connectionTicks, int connectionDuration,
                       StrataView strata, ShoresView shores, int charge, int power, boolean mayCommand) implements CustomPacketPayload
    {
        public static final Type<View> TYPE = new Type<>(Identifier.fromNamespaceAndPath(MODID, "armillary_view"));

        /** In place of a pearl count, for a player who pays nothing. */
        public static final int FREE = -1;
        /** In place of a connection's length, for one that holds until it is severed. */
        public static final int STABLE = -1;
        /** In place of an opening's charge, while no opening is on offer. */
        public static final int NO_CHARGE = -1;

        public static final View EMPTY = new View(List.of(), -1, 0, 0, 0, 0, 0, 0, 0, StrataView.NONE, ShoresView.NONE, NO_CHARGE, 0, false);

        public static final StreamCodec<RegistryFriendlyByteBuf, View> STREAM_CODEC = StreamCodec.composite(
                BubbleView.STREAM_CODEC.apply(ByteBufCodecs.list()), View::bubbles,
                ByteBufCodecs.VAR_INT, View::target,
                ByteBufCodecs.VAR_INT, View::phase,
                ByteBufCodecs.VAR_INT, View::searchTicks,
                ByteBufCodecs.VAR_INT, View::searchDuration,
                ByteBufCodecs.VAR_INT, View::stage,
                ByteBufCodecs.VAR_INT, View::pearls,
                ByteBufCodecs.VAR_INT, View::connectionTicks,
                ByteBufCodecs.VAR_INT, View::connectionDuration,
                StrataView.STREAM_CODEC, View::strata,
                ShoresView.STREAM_CODEC, View::shores,
                ByteBufCodecs.VAR_INT, View::charge,
                ByteBufCodecs.VAR_INT, View::power,
                ByteBufCodecs.BOOL, View::mayCommand,
                View::new);

        static View of(ArmillaryChart chart, ArmillaryChart.Rules rules, ConnectionTimeline.Stage stage, int pearls, int connectionTicks, int connectionDuration, StrataView strata,
                       ShoresView shores, int charge, MachinePower power, boolean mayCommand)
        {
            var bubbles = new ArrayList<BubbleView>();
            for (var bubble : chart.bubbles())
                bubbles.add(BubbleView.of(bubble, chart, rules));
            return new View(bubbles, chart.getTargetId(), chart.getPhase().ordinal(), chart.getSearchTicks(), chart.getSearchDuration(), stage.ordinal(), pearls, connectionTicks, connectionDuration,
                    strata, shores, charge, power.ordinal(), mayCommand);
        }

        public boolean targetsStrata()
        {
            return target == ArmillaryChart.STRATA;
        }

        public boolean targetsShores()
        {
            return target == ArmillaryChart.SHORES;
        }

        public boolean isStable()
        {
            return connectionDuration == STABLE;
        }

        public ArmillaryChart.Phase phaseValue()
        {
            return ArmillaryChart.Phase.values()[phase];
        }

        /**
         * Whether the opening on offer has gathered all its void energy.
         */
        public boolean isCharged()
        {
            return charge == NO_CHARGE || charge >= 100;
        }

        public MachinePower powerValue()
        {
            return MachinePower.byOrdinal(power);
        }

        public ConnectionTimeline.Stage stageValue()
        {
            return ConnectionTimeline.Stage.values()[stage];
        }

        @Override
        public Type<? extends CustomPacketPayload> type()
        {
            return TYPE;
        }
    }

    public enum ActionKind
    {
        TARGET,
        ABANDON,
        OPEN,
        SEVER
    }

    public record Action(ActionKind kind, int bubble) implements CustomPacketPayload
    {
        public static final Type<Action> TYPE = new Type<>(Identifier.fromNamespaceAndPath(MODID, "armillary_action"));

        public static final StreamCodec<RegistryFriendlyByteBuf, Action> STREAM_CODEC = StreamCodec.composite(
                ByteBufCodecs.idMapper(index -> ActionKind.values()[index], ActionKind::ordinal), Action::kind,
                ByteBufCodecs.VAR_INT, Action::bubble,
                Action::new);

        @Override
        public Type<? extends CustomPacketPayload> type()
        {
            return TYPE;
        }
    }

    /**
     * What the way a player just opened leads to, told to them alone as their chart closes.
     *
     * @param target     {@link ArmillaryChart#STRATA}, {@link ArmillaryChart#SHORES}, or {@link #BUBBLE}
     * @param difficulty a bubble's depth, 0 for the others
     * @param theme      the bubble's {@link DungeonTheme#id()} or the district's theme's ordinal, or {@link #HIDDEN_THEME} for the Shores
     * @param district   the district's name, for the Daedalus
     */
    public record Opened(int target, int difficulty, int theme, Optional<Component> district) implements CustomPacketPayload
    {
        public static final Type<Opened> TYPE = new Type<>(Identifier.fromNamespaceAndPath(MODID, "armillary_opened"));

        public static final int BUBBLE = 0;

        public static final StreamCodec<RegistryFriendlyByteBuf, Opened> STREAM_CODEC = StreamCodec.composite(
                ByteBufCodecs.VAR_INT, Opened::target,
                ByteBufCodecs.VAR_INT, Opened::difficulty,
                ByteBufCodecs.VAR_INT, Opened::theme,
                ComponentSerialization.TRUSTED_OPTIONAL_STREAM_CODEC, Opened::district,
                Opened::new);

        static Opened bubble(DungeonTheme theme, int difficulty)
        {
            return new Opened(BUBBLE, difficulty, theme.id(), Optional.empty());
        }

        static Opened daedalus(DaedalusTheme theme, Component district)
        {
            return new Opened(ArmillaryChart.STRATA, 0, theme.ordinal(), Optional.of(district));
        }

        static Opened shores()
        {
            return new Opened(ArmillaryChart.SHORES, 0, HIDDEN_THEME, Optional.empty());
        }

        @Override
        public Type<? extends CustomPacketPayload> type()
        {
            return TYPE;
        }
    }

    /**
     * The ground shaking under a player, from 0 to 1. Dies out on its own unless it is sent again.
     */
    public record Tremor(float strength) implements CustomPacketPayload
    {
        public static final Type<Tremor> TYPE = new Type<>(Identifier.fromNamespaceAndPath(MODID, "armillary_tremor"));

        public static final StreamCodec<RegistryFriendlyByteBuf, Tremor> STREAM_CODEC = StreamCodec.composite(
                ByteBufCodecs.FLOAT, Tremor::strength,
                Tremor::new);

        @Override
        public Type<? extends CustomPacketPayload> type()
        {
            return TYPE;
        }
    }

    private ArmillaryPayloads()
    {
    }

    public static void register()
    {
        PayloadTypeRegistry.clientboundPlay().register(View.TYPE, View.STREAM_CODEC);
        PayloadTypeRegistry.clientboundPlay().register(Opened.TYPE, Opened.STREAM_CODEC);
        PayloadTypeRegistry.clientboundPlay().register(Tremor.TYPE, Tremor.STREAM_CODEC);
        PayloadTypeRegistry.serverboundPlay().register(Action.TYPE, Action.STREAM_CODEC);
        ServerPlayNetworking.registerGlobalReceiver(Action.TYPE, ArmillaryPayloads::handle);
    }

    private static void handle(Action action, ServerPlayNetworking.Context context)
    {
        var player = context.player();
        if (player.containerMenu instanceof ArmillaryMenu menu && menu.stillValid(player) && player.level().getBlockEntity(menu.getPos()) instanceof ArmillaryTile armillary)
            armillary.act(player, action);
    }
}
