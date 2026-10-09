package com.github.TKnudsen.DMandML.model.unsupervised.clustering.hierarchical;

import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Deque;
import java.util.List;
import java.util.Objects;

import com.github.TKnudsen.ComplexDataObject.model.distanceMeasure.IDistanceMeasure;
import com.github.TKnudsen.DMandML.data.cluster.Clusters;
import com.github.TKnudsen.DMandML.data.cluster.ClusteringResult;
import com.github.TKnudsen.DMandML.data.cluster.ICluster;
import com.github.TKnudsen.DMandML.data.cluster.IClusteringResult;
import com.github.TKnudsen.DMandML.model.distanceMeasure.cluster.AverageLinkageDistanceMeasure;
import com.github.TKnudsen.DMandML.model.distanceMeasure.cluster.ClusterDistanceMeasure;
import com.github.TKnudsen.DMandML.model.unsupervised.clustering.IClusterSplittingAlgorithm;
import com.github.TKnudsen.DMandML.model.unsupervised.clustering.IClusteringAlgorithm;
import com.github.TKnudsen.DMandML.model.unsupervised.clustering.splitting.MaximumDistanceSplitting;

/**
 * Top-down (divisive) hierarchical clustering: starts with one cluster
 * holding every element and recursively splits it, building a
 * {@link ClusterTree}. Replaces the old {@code com.JB.clustering}
 * {@code AgglomerativeClustering}/{@code ClusterTree}/
 * {@code AgglomerativeClusteringThreadedCreator} (misnamed -- that was
 * divisive too, not agglomerative merging), fixing their concurrency race
 * (tree consumed before the background workers finished), broken
 * {@code Node.clone()}, and the crash/empty-result risks in cluster
 * extraction on a leaf or non-finite variance.
 *
 * <p>
 * Three seams, each with the old code's default so an unparameterized
 * instance reproduces the same behavior as before:
 * </p>
 * <ul>
 * <li>{@code splitter} -- how one cluster becomes several. Default
 * {@link MaximumDistanceSplitting}, unchanged, bisecting by farthest pair.
 * Not limited to two children: a different {@link IClusterSplittingAlgorithm}
 * may return any number.</li>
 * <li>{@code stoppingCriterion} -- whether a cluster is split further,
 * decided per node against its own cluster and depth, so branches stop at
 * different depths naturally. Default {@link MinimumClusterSizeStoppingCriterion}.</li>
 * <li>{@code childOrdering} -- how a node's new children are ordered among
 * themselves and against their neighbors. Default
 * {@link NearestNeighborChildOrdering}.</li>
 * </ul>
 *
 * <p>
 * Tree construction is synchronous: {@link #calculateClustering()} does not
 * return until the whole tree is built, so there is no race between building
 * and reading it (the old threaded creator's background workers could still
 * be running when the caller read the tree). An instance itself is not
 * thread-safe, though: concurrent calls to {@link #setFeatureVectors},
 * {@link #calculateClustering()} and {@link #getClusterTree()} on the same
 * instance are not synchronized against each other. Use one instance per
 * thread, or synchronize externally, if that matters for a given caller.
 * </p>
 *
 * @version 1.1
 * @since 2026
 */
public class DivisiveHierarchicalClustering<T> implements IClusteringAlgorithm<T> {

	private List<T> elements;
	private final IDistanceMeasure<T> distanceMeasure;
	private final IClusterSplittingAlgorithm<T, ICluster<T>> splitter;
	private final SplitStoppingCriterion<T> stoppingCriterion;
	private final ChildOrderingStrategy<T> childOrdering;
	private final ClusterDistanceMeasure<T> linkage;

	private int k = 5;

	private ClusterTree<T> tree;
	private boolean calculated = false;

	public DivisiveHierarchicalClustering(List<? extends T> elements, IDistanceMeasure<T> distanceMeasure) {
		this(elements, distanceMeasure, new MaximumDistanceSplitting<>(distanceMeasure),
				new MinimumClusterSizeStoppingCriterion<>(6), new NearestNeighborChildOrdering<>(),
				new AverageLinkageDistanceMeasure<>(distanceMeasure));
	}

	public DivisiveHierarchicalClustering(List<? extends T> elements, IDistanceMeasure<T> distanceMeasure,
			IClusterSplittingAlgorithm<T, ICluster<T>> splitter, SplitStoppingCriterion<T> stoppingCriterion,
			ChildOrderingStrategy<T> childOrdering, ClusterDistanceMeasure<T> linkage) {
		this.distanceMeasure = Objects.requireNonNull(distanceMeasure, "distanceMeasure was null");
		this.splitter = Objects.requireNonNull(splitter, "splitter was null");
		this.stoppingCriterion = Objects.requireNonNull(stoppingCriterion, "stoppingCriterion was null");
		this.childOrdering = Objects.requireNonNull(childOrdering, "childOrdering was null");
		this.linkage = Objects.requireNonNull(linkage, "linkage was null");
		setFeatureVectors(elements);
	}

	@Override
	public void setFeatureVectors(List<? extends T> featureVectors) {
		this.elements = new ArrayList<>(featureVectors);
		this.calculated = false;
		this.tree = null;
	}

	/** The number of clusters {@link #getClusteringResult()} cuts the tree to. */
	public void setK(int k) {
		if (k < 1)
			throw new IllegalArgumentException("DivisiveHierarchicalClustering: k must be at least 1");
		this.k = k;
	}

	public int getK() {
		return k;
	}

	@Override
	public void calculateClustering() {
		ICluster<T> rootCluster = Clusters.create(elements, distanceMeasure, "root cluster", "");
		ClusterTreeNode<T> root = new ClusterTreeNode<>(rootCluster);

		// an explicit work stack, not recursion: a pathologically unbalanced
		// splitter could otherwise drive recursion depth towards O(n) and risk a
		// StackOverflowError
		Deque<PendingSplit<T>> pending = new ArrayDeque<>();
		pending.push(new PendingSplit<>(root, 0));
		while (!pending.isEmpty()) {
			PendingSplit<T> next = pending.pop();
			ClusterTreeNode<T> node = next.node();
			int depth = next.depth();

			if (stoppingCriterion.shouldStop(node.getCluster(), depth))
				continue;

			List<ICluster<T>> children = splitter.splitCluster(node.getCluster());
			if (!isValidSplit(node.getCluster(), children))
				continue;

			for (ICluster<T> childCluster : childOrdering.order(children, node, linkage))
				node.addChild(new ClusterTreeNode<>(childCluster));

			for (ClusterTreeNode<T> child : node.getChildren())
				pending.push(new PendingSplit<>(child, depth + 1));
		}

		this.tree = new ClusterTree<>(root);
		this.calculated = true;
	}

	/**
	 * Rejects a split that would not make progress: fewer than two children, any
	 * empty child, or a child as large as the cluster it came from. A splitter
	 * is injectable, so this is enforced here rather than trusted from the
	 * splitter -- without it, a splitter that returns its input unchanged (plus
	 * e.g. an empty cluster) would recurse without ever terminating.
	 */
	private boolean isValidSplit(ICluster<T> parent, List<ICluster<T>> children) {
		if (children == null || children.size() < 2)
			return false;
		for (ICluster<T> child : children)
			if (child == null || child.size() == 0 || child.size() >= parent.size())
				return false;
		return true;
	}

	/**
	 * @return the full hierarchy, computing it first if necessary
	 */
	public ClusterTree<T> getClusterTree() {
		if (!calculated)
			calculateClustering();
		return tree;
	}

	/**
	 * @return {@link #getClusterTree()} cut to {@link #getK()} clusters -- for
	 *         callers that only need a flat partition, e.g. existing code
	 *         written against {@link IClusteringAlgorithm}
	 */
	@Override
	public IClusteringResult<T, ICluster<T>> getClusteringResult() {
		List<ICluster<T>> clusters = getClusterTree().cut(k);
		return new ClusteringResult<>(clusters, getName());
	}

	@Override
	public String getName() {
		return "Divisive Hierarchical Clustering";
	}

	@Override
	public String getDescription() {
		return "Top-down hierarchical clustering: recursively splits clusters until a stopping criterion is met.";
	}

	/** One node awaiting {@link #calculateClustering()}'s split, with its depth. */
	private record PendingSplit<T>(ClusterTreeNode<T> node, int depth) {
	}
}
