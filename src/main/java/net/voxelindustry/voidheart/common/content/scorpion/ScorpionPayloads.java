package net.voxelindustry.voidheart.common.content.scorpion;

import net.fabricmc.fabric.api.networking.v1.PayloadTypeRegistry;
import net.fabricmc.fabric.api.networking.v1.ServerPlayNetworking;
import net.minecraft.core.Direction;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.Identifier;
import org.jspecify.annotations.Nullable;

import java.util.function.Consumer;

import static net.voxelindustry.voidheart.VoidHeart.MODID;

/** What a scorpion's driver, whose client moves it, tells the server beyond where it is. */
public final class ScorpionPayloads
{
    /** How a driver's client sends word, set by the client alone since a server has no such thing. */
    public static Consumer<CustomPacketPayload> toServer = payload ->
    {
    };

    private ScorpionPayloads()
    {
    }

    /**
     * @param wall    which way the wall it now clings to lies, as {@link #pack} has it
     * @param pounced whether it just leapt
     */
    public record Moves(byte wall, boolean pounced) implements CustomPacketPayload
    {
        public static final Type<Moves> TYPE = new Type<>(Identifier.fromNamespaceAndPath(MODID, "scorpion_moves"));
        public static final StreamCodec<RegistryFriendlyByteBuf, Moves> CODEC = StreamCodec.composite(
                ByteBufCodecs.BYTE, Moves::wall,
                ByteBufCodecs.BOOL, Moves::pounced,
                Moves::new);

        @Override
        public Type<Moves> type()
        {
            return TYPE;
        }
    }

    /** What a rider with their hands on the controls holds down. */
    public record Keys(boolean attack, boolean use) implements CustomPacketPayload
    {
        public static final Type<Keys> TYPE = new Type<>(Identifier.fromNamespaceAndPath(MODID, "scorpion_keys"));
        public static final StreamCodec<RegistryFriendlyByteBuf, Keys> CODEC = StreamCodec.composite(
                ByteBufCodecs.BOOL, Keys::attack,
                ByteBufCodecs.BOOL, Keys::use,
                Keys::new);

        @Override
        public Type<Keys> type()
        {
            return TYPE;
        }
    }

    /** A lone driver has it plant itself to take the tail, or stand up again. */
    public record Plant(boolean planted) implements CustomPacketPayload
    {
        public static final Type<Plant> TYPE = new Type<>(Identifier.fromNamespaceAndPath(MODID, "scorpion_plant"));
        public static final StreamCodec<RegistryFriendlyByteBuf, Plant> CODEC = StreamCodec.composite(ByteBufCodecs.BOOL, Plant::planted, Plant::new);

        @Override
        public Type<Plant> type()
        {
            return TYPE;
        }
    }

    static byte pack(@Nullable Direction wall)
    {
        return wall == null ? 0 : (byte) (wall.get2DDataValue() + 1);
    }

    /** Whatever was sent, a level way or none. */
    static @Nullable Direction unpack(byte wall)
    {
        return wall < 1 || wall > 4 ? null : Direction.from2DDataValue(wall - 1);
    }

    static void register()
    {
        PayloadTypeRegistry.serverboundPlay().register(Moves.TYPE, Moves.CODEC);
        ServerPlayNetworking.registerGlobalReceiver(Moves.TYPE, (moves, context) ->
        {
            var player = context.player();
            if (player.getVehicle() instanceof KernacianScorpion scorpion && scorpion.getControllingPassenger() == player)
                scorpion.driven(unpack(moves.wall()), moves.pounced());
        });
        PayloadTypeRegistry.serverboundPlay().register(Keys.TYPE, Keys.CODEC);
        ServerPlayNetworking.registerGlobalReceiver(Keys.TYPE, (keys, context) ->
        {
            if (context.player().getVehicle() instanceof KernacianScorpion scorpion)
                scorpion.held(context.player(), keys.attack(), keys.use());
        });
        PayloadTypeRegistry.serverboundPlay().register(Plant.TYPE, Plant.CODEC);
        ServerPlayNetworking.registerGlobalReceiver(Plant.TYPE, (plant, context) ->
        {
            if (context.player().getVehicle() instanceof KernacianScorpion scorpion && scorpion.getControllingPassenger() == context.player())
                scorpion.plant(plant.planted());
        });
    }
}
