package com.github.TKnudsen.DMandML.model.unsupervised.clustering.hierarchical;

import com.github.TKnudsen.DMandML.data.cluster.ICluster;

/**
 * Decides whether a cluster should be split further while
 * {@link DivisiveHierarchicalClustering} builds its tree. Evaluated per node,
 * against that node's own cluster and depth -- so different branches stop at
 * different depths naturally, without a single global depth limit.
 *
 * @version 1.0
 * @since 2026
 */
public interface SplitStoppingCriterion<T> {

	/**
	 * @param cluster the cluster at this node
	 * @param depth   this node's depth (0 for the root)
	 * @return true if this cluster should NOT be split further
	 */
	boolean shouldStop(ICluster<T> cluster, int depth);
}
