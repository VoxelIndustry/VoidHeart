package net.voxelindustry.voidheart.common.content.palatine.seneschal;

import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.resources.Identifier;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.saveddata.SavedData;
import net.minecraft.world.level.saveddata.SavedDataType;
import net.voxelindustry.voidheart.common.world.palatine.Statue;

import java.util.ArrayList;
import java.util.List;

import static net.voxelindustry.voidheart.VoidHeart.MODID;

/**
 * Which of the halls' statues stand without their arms, so that they are given them back even if the High Seneschal went with its chunks or its game, and whether a
 * call already paid for still stands. Kept with the halls' own level.
 */
final class CourtState extends SavedData
{
    private record Worn(BlockPos seat, Direction facing)
    {
        static final Codec<Worn> CODEC = RecordCodecBuilder.create(instance -> instance.group(
                BlockPos.CODEC.fieldOf("seat").forGetter(Worn::seat),
                Direction.CODEC.fieldOf("facing").forGetter(Worn::facing)
        ).apply(instance, Worn::new));

        static Worn of(Statue statue)
        {
            return new Worn(statue.seat(), statue.direction());
        }
    }

    private static final Codec<CourtState> CODEC = RecordCodecBuilder.create(instance -> instance.group(
            Worn.CODEC.listOf().optionalFieldOf("worn", List.of()).forGetter(state -> state.worn),
            Codec.BOOL.optionalFieldOf("paid", false).forGetter(state -> state.paid)
    ).apply(instance, CourtState::new));

    static final SavedDataType<CourtState> TYPE = new SavedDataType<>(Identifier.fromNamespaceAndPath(MODID, "palatine_court"), CourtState::new, CODEC, null);

    private final List<Worn> worn = new ArrayList<>();
    private boolean paid;

    CourtState()
    {
    }

    private CourtState(List<Worn> worn, boolean paid)
    {
        this.worn.addAll(worn);
        this.paid = paid;
    }

    static CourtState get(ServerLevel halls)
    {
        return halls.getDataStorage().computeIfAbsent(TYPE);
    }

    void take(Statue statue)
    {
        if (!worn.contains(Worn.of(statue)))
            worn.add(Worn.of(statue));
        setDirty();
    }

    void giveBack(Statue statue)
    {
        worn.remove(Worn.of(statue));
        setDirty();
    }

    List<Statue> worn()
    {
        return worn.stream().map(one -> Statue.of(one.seat(), one.facing())).toList();
    }

    boolean isPaid()
    {
        return paid;
    }

    void setPaid(boolean paid)
    {
        this.paid = paid;
        setDirty();
    }
}
