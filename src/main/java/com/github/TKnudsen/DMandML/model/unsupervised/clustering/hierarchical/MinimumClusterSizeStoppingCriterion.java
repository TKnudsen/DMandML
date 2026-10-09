package com.github.TKnudsen.DMandML.model.unsupervised.clustering.hierarchical;

import com.github.TKnudsen.DMandML.data.cluster.ICluster;

/**
 * Stops splitting once a cluster has fewer elements than
 * {@link #getMinSizeForDivision()} -- the same rule the old
 * {@code AgglomerativeClustering}'s {@code minSizeForDivision} applied, kept
 * as the default stopping criterion so existing configurations behave the
 * same.
 *
 * <p>
 * This bounds the size of the cluster a split is <em>attempted</em> on, not
 * the size of the children it produces: a cluster of size 6 with a minimum
 * of 2 is still a candidate for splitting even if the split happens to
 * produce children of size 1 and 5. Bounding child sizes directly would be a
 * different, additional criterion.
 * </p>
 *
 * @version 1.1
 * @since 2026
 */
public class MinimumClusterSizeStoppingCriterion<T> implements SplitStoppingCriterion<T> {

	private final int minSizeForDivision;

	/**
	 * @param minSizeForDivision a cluster smaller than this is never split;
	 *                           must be at least 2, since splitting a cluster
	 *                           of 1 or fewer elements can never produce two
	 *                           non-empty children
	 */
	public MinimumClusterSizeStoppingCriterion(int minSizeForDivision) {
		if (minSizeForDivision < 2)
			throw new IllegalArgumentException(
					"MinimumClusterSizeStoppingCriterion: minSizeForDivision must be at least 2, got "
							+ minSizeForDivision);
		this.minSizeForDivision = minSizeForDivision;
	}

	@Override
	public boolean shouldStop(ICluster<T> cluster, int depth) {
		return cluster.size() < minSizeForDivision;
	}

	public int getMinSizeForDivision() {
		return minSizeForDivision;
	}
}
