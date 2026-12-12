package pl.groupbuy.bench;

import java.util.List;
import java.util.UUID;

/**
 * Order-independent fingerprint of the set of ids in a result: the number of ids and the sum of
 * their 64-bit hashes. M2 must give the same fingerprint as M3 for every query (docs/benchmark.md,
 * section 2). Keeping the fingerprint instead of the ids keeps the memory small at 1 million rows;
 * a collision of two different sets with the same count is practically impossible.
 *
 * @param count  number of ids
 * @param hash   sum of the hashes of the ids (overflow wraps around)
 */
public record ResultFingerprint(int count, long hash) {

    public static ResultFingerprint of(List<Hit> hits) {
        long hash = 0;
        for (Hit hit : hits) {
            hash += mix(hit.id());
        }
        return new ResultFingerprint(hits.size(), hash);
    }

    /** SplitMix64 finalizer over both halves of the UUID. */
    private static long mix(UUID id) {
        long z = id.getMostSignificantBits() * 0x9E3779B97F4A7C15L ^ id.getLeastSignificantBits();
        z = (z ^ (z >>> 30)) * 0xBF58476D1CE4E5B9L;
        z = (z ^ (z >>> 27)) * 0x94D049BB133111EBL;
        return z ^ (z >>> 31);
    }
}
