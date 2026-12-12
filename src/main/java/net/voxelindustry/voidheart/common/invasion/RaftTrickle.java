package net.voxelindustry.voidheart.common.invasion;

/**
 * What a breach's raft feeds it: the flesh laid over the water filters the sea under it, each block of it a little mass a minute up to a cap, so a breach
 * over open ocean, where its lampreys find little, still grows. Cutting holes in the raft starves it until its front lays raft there again. How much raft
 * stands is never counted whole: a few of the columns its front took are looked at now and then, and the share of them rafted is smoothed over time.
 * Pure, so it is unit tested.
 */
public final class RaftTrickle
{
    private RaftTrickle()
    {
    }

    /**
     * Mass a minute from so many blocks of raft.
     */
    public static double perMinute(double raftBlocks)
    {
        return Math.min(InvasionBalance.RAFT_MASS_CAP, Math.max(0, raftBlocks) * InvasionBalance.RAFT_MASS_PER_BLOCK);
    }

    /**
     * The share of its taken columns rafted, smoothed: a fresh sample's share leans the last one toward it, and the first is taken as it is.
     *
     * @param previous the share so far, or less than 0 before any sample
     */
    public static float share(float previous, int rafted, int sampled)
    {
        if (sampled <= 0)
            return Math.max(0, previous);
        float fresh = rafted / (float) sampled;
        return previous < 0 ? fresh : previous + (fresh - previous) * InvasionBalance.RAFT_SAMPLE_WEIGHT;
    }
}
