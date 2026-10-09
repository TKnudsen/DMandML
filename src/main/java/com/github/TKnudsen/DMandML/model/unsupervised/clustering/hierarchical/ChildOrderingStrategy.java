package com.github.TKnudsen.DMandML.model.unsupervised.clustering.hierarchical;

import java.util.List;

import com.github.TKnudsen.DMandML.data.cluster.ICluster;
import com.github.TKnudsen.DMandML.model.distanceMeasure.cluster.ClusterDistanceMeasure;

/**
 * Orders a node's freshly split children before they are attached to the
 * tree, so that visually/semantically similar clusters land next to each
 * other across the whole dendrogram -- not just within one split.
 *
 * @version 1.0
 * @since 2026
 */
public interface ChildOrderingStrategy<T> {

	/**
	 * @param children   the clusters a split just produced, in no particular
	 *                   order
	 * @param parentNode the node being split, not yet given these children --
	 *                   {@link ClusterTreeNode#getPreviousSibling()}/
	 *                   {@link ClusterTreeNode#getNextSibling()} give its
	 *                   already-placed neighbors, if any
	 * @param linkage    distance between two clusters, for comparing a child
	 *                   against a neighboring cluster
	 * @return {@code children}, reordered
	 */
	List<ICluster<T>> order(List<ICluster<T>> children, ClusterTreeNode<T> parentNode,
			ClusterDistanceMeasure<T> linkage);
}
