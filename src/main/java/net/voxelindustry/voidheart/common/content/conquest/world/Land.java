package net.voxelindustry.voidheart.common.content.conquest.world;

import net.voxelindustry.voidheart.common.content.essence.EssenceRegistry;
import net.voxelindustry.voidheart.common.content.essence.EssenceType;

import java.util.Arrays;
import java.util.List;
import java.util.function.Supplier;

public enum Land
{
    FROZEN(0.10, 0.22, 0.04, 0.22, () -> EssenceRegistry.FIERY),
    VOLCANIC(0.08, 0.30, 0.02, 0.06, () -> EssenceRegistry.STILLNESS),
    DROWNED(0.30, 0.08, 0.16, 0.08, () -> EssenceRegistry.SUFFERING),
    VERDANT(0.10, 0.12, 0.10, 0.45, () -> EssenceRegistry.SUFFERING),
    HIGHLAND(0.06, 0.50, 0.02, 0.12, () -> EssenceRegistry.OFFERING),
    ARID(0.03, 0.16, 0, 0.04, () -> EssenceRegistry.OFFERING);

    final double waterShare;
    final double hillShare;
    final double marshShare;
    final double treeShare;
    private final Supplier<EssenceType> lacks;

    Land(double waterShare, double hillShare, double marshShare, double treeShare, Supplier<EssenceType> lacks)
    {
        this.waterShare = waterShare;
        this.hillShare = hillShare;
        this.marshShare = marshShare;
        this.treeShare = treeShare;
        this.lacks = lacks;
    }

    /** The essence it is steeped with beside Void. */
    public EssenceType lacks()
    {
        return lacks.get();
    }

    /** The lands an essence draws nearer: those that lack its opposite. */
    public static List<Land> calledBy(EssenceType essence)
    {
        var opposite = essence == EssenceRegistry.FIERY ? EssenceRegistry.STILLNESS
                : essence == EssenceRegistry.STILLNESS ? EssenceRegistry.FIERY
                : essence == EssenceRegistry.SUFFERING ? EssenceRegistry.OFFERING
                : essence == EssenceRegistry.OFFERING ? EssenceRegistry.SUFFERING : null;
        return opposite == null ? List.of() : Arrays.stream(values()).filter(land -> land.lacks() == opposite).toList();
    }
}
