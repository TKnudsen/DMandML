package com.github.TKnudsen.DMandML.model.unsupervised.clustering.hierarchical;

import java.util.ArrayList;
import java.util.List;
import java.util.Objects;
import java.util.function.Consumer;
import java.util.function.ToDoubleFunction;

import com.github.TKnudsen.DMandML.data.cluster.ICluster;

/**
 * A hierarchical clustering result: a tree of {@link ClusterTreeNode}s,
 * explorable at any depth -- what a dendrogram view needs, as opposed to the
 * single flat k-partition {@code IClusteringResult} exposes.
 *
 * @version 1.0
 * @since 2026
 */
public final class ClusterTree<T> {

	private final ClusterTreeNode<T> root;

	public ClusterTree(ClusterTreeNode<T> root) {
		this.root = Objects.requireNonNull(root, "ClusterTree: root was null");
	}

	public ClusterTreeNode<T> getRoot() {
		return root;
	}

	/** @return every node, in pre-order (a node before its children) */
	public List<ClusterTreeNode<T>> preorder() {
		List<ClusterTreeNode<T>> nodes = new ArrayList<>();
		collect(root, nodes);
		return nodes;
	}

	private static <T> void collect(ClusterTreeNode<T> node, List<ClusterTreeNode<T>> out) {
		out.add(node);
		for (ClusterTreeNode<T> child : node.getChildren())
			collect(child, out);
	}

	public void forEach(Consumer<ClusterTreeNode<T>> visitor) {
		for (ClusterTreeNode<T> node : preorder())
			visitor.accept(node);
	}

	public List<ClusterTreeNode<T>> leaves() {
		List<ClusterTreeNode<T>> leaves = new ArrayList<>();
		for (ClusterTreeNode<T> node : preorder())
			if (node.isLeaf())
				leaves.add(node);
		return leaves;
	}

	/**
	 * The clusters obtained by repeatedly expanding the highest-priority
	 * splittable candidate, starting from the root, until there are at least
	 * {@code k} candidates or none are left to expand.
	 *
	 * <p>
	 * Leaves are never expanded (they have no children to replace them with) and
	 * a non-finite priority (e.g. NaN) is skipped rather than selected -- both
	 * previously corrupted or crashed the old implementation's equivalent loop.
	 * If every remaining candidate is a leaf or non-finite, the loop stops with
	 * fewer than {@code k} clusters rather than failing.
	 * </p>
	 *
	 * <p>
	 * This is a best-effort cut, not an exact one: for a splitter that always
	 * returns exactly two children (the default {@code MaximumDistanceSplitting}),
	 * one expansion adds exactly one candidate, so the loop stops at exactly
	 * {@code k}. A splitter returning more than two children at once can
	 * overshoot {@code k} -- expanding a node with {@code m} children adds
	 * {@code m - 1} candidates in one step, which can land above {@code k}, not
	 * just at or below it. Callers that need an exact count with such a
	 * splitter must trim or otherwise post-process the result themselves.
	 * </p>
	 *
	 * @param k        the number of clusters requested; actual count may be
	 *                 fewer if the tree cannot support it, or more if a step
	 *                 expands a node with more than two children
	 * @param priority higher expands first, e.g. {@code ICluster::getVariance}
	 */
	public List<ICluster<T>> cut(int k, ToDoubleFunction<ICluster<T>> priority) {
		if (k < 1)
			throw new IllegalArgumentException("ClusterTree: k must be at least 1");

		List<ClusterTreeNode<T>> candidates = new ArrayList<>();
		candidates.add(root);

		while (candidates.size() < k) {
			int index = highestPrioritySplittableIndex(candidates, priority);
			if (index < 0)
				break;

			ClusterTreeNode<T> expand = candidates.remove(index);
			candidates.addAll(expand.getChildren());
		}

		List<ICluster<T>> clusters = new ArrayList<>(candidates.size());
		for (ClusterTreeNode<T> node : candidates)
			clusters.add(node.getCluster());
		return clusters;
	}

	/** {@link #cut(int, ToDoubleFunction)}, prioritized by {@link ICluster#getVariance()}. */
	public List<ICluster<T>> cut(int k) {
		return cut(k, ICluster::getVariance);
	}

	private static <T> int highestPrioritySplittableIndex(List<ClusterTreeNode<T>> candidates,
			ToDoubleFunction<ICluster<T>> priority) {
		int index = -1;
		double best = Double.NEGATIVE_INFINITY;
		for (int i = 0; i < candidates.size(); i++) {
			ClusterTreeNode<T> candidate = candidates.get(i);
			if (candidate.isLeaf())
				continue;
			double value = priority.applyAsDouble(candidate.getCluster());
			if (!Double.isFinite(value))
				continue;
			if (index < 0 || value > best) {
				best = value;
				index = i;
			}
		}
		return index;
	}
}
