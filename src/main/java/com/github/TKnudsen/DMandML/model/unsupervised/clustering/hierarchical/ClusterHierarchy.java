package com.github.TKnudsen.DMandML.model.unsupervised.clustering.hierarchical;

import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.BitSet;
import java.util.Comparator;
import java.util.IdentityHashMap;
import java.util.List;
import java.util.Objects;
import java.util.PriorityQueue;

import com.github.TKnudsen.DMandML.data.cluster.ClusteringResult;
import com.github.TKnudsen.DMandML.data.cluster.ICluster;
import com.github.TKnudsen.DMandML.data.cluster.IClusteringResult;

/**
 * Single-thread-confined view state for a structurally stable ClusterTree.
 *
 * Aggregation uses the original largest-cluster-first policy, with FIFO
 * tie-breaking among equally sized candidates. A multi-furcating expansion may
 * yield more clusters than requested. Filtering changes the rendered view, not
 * the underlying clustering result.
 *
 * The tree structure and cluster sizes must remain unchanged after
 * construction.
 * 
 * @version 1.1
 * @since 2026
 */
public final class ClusterHierarchy<T> {
	private final ClusterTree<T> tree;
	private final List<ClusterTreeNode<T>> preorder = new ArrayList<>();
	private final IdentityHashMap<ClusterTreeNode<T>, Integer> index = new IdentityHashMap<>();
	private final IdentityHashMap<ICluster<T>, ClusterTreeNode<T>> byCluster = new IdentityHashMap<>();
	private int[] subtreeEnd;
	private int[] rank;
	private int[] expansionNodes;
	private int[] frontierSizes;

	private final BitSet filtered = new BitSet();
	private final BitSet frontier = new BitSet();
	private int appliedExpansions;
	private int aggregationLevel = 1;
	private int frontierCount = 1;

	public ClusterHierarchy(ClusterTree<T> tree) {
		this.tree = Objects.requireNonNull(tree, "tree");
		indexTree();
		computeRank();
		computeExpansions();
		frontier.set(0);
	}

	/** Iterative pre-order indexing with exclusive subtree ends. */
	private void indexTree() {
		final class Frame {
			final ClusterTreeNode<T> node;
			int nextChild;

			Frame(ClusterTreeNode<T> node) {
				this.node = node;
			}
		}
		ArrayDeque<Frame> stack = new ArrayDeque<>();
		stack.push(new Frame(tree.getRoot()));
		ArrayList<Integer> ends = new ArrayList<>();
		while (!stack.isEmpty()) {
			Frame frame = stack.peek();
			if (frame.nextChild == 0) {
				if (index.containsKey(frame.node))
					throw new IllegalArgumentException("Repeated node or cycle in hierarchy");
				index.put(frame.node, preorder.size());
				preorder.add(frame.node);
				ends.add(-1);
				byCluster.putIfAbsent(frame.node.getCluster(), frame.node);
			}
			List<ClusterTreeNode<T>> children = frame.node.getChildren();
			if (frame.nextChild < children.size()) {
				ClusterTreeNode<T> child = children.get(frame.nextChild++);
				if (child == null || child.getParent() != frame.node)
					throw new IllegalArgumentException("Invalid parent/child relationship");
				stack.push(new Frame(child));
			} else {
				ends.set(index.get(frame.node), preorder.size());
				stack.pop();
			}
		}
		subtreeEnd = new int[ends.size()];
		for (int i = 0; i < ends.size(); i++)
			subtreeEnd[i] = ends.get(i);
	}

	private static final class Entry<U> {
		final ClusterTreeNode<U> node;
		final long sequence;

		Entry(ClusterTreeNode<U> node, long sequence) {
			this.node = node;
			this.sequence = sequence;
		}
	}

	private PriorityQueue<Entry<T>> newQueue() {
		Comparator<Entry<T>> cmp = (a, b) -> {
			int sizes = Integer.compare(b.node.getCluster().size(), a.node.getCluster().size());
			return sizes != 0 ? sizes : Long.compare(a.sequence, b.sequence);
		};
		return new PriorityQueue<>(cmp);
	}

	/** Preserves the original computeRank() dequeue order, including leaves. */
	private void computeRank() {
		rank = new int[preorder.size()];
		PriorityQueue<Entry<T>> queue = newQueue();
		long sequence = 0;
		queue.add(new Entry<>(tree.getRoot(), sequence++));
		int next = 0;
		while (!queue.isEmpty()) {
			ClusterTreeNode<T> node = queue.remove().node;
			rank[index.get(node)] = next++;
			for (ClusterTreeNode<T> child : node.getChildren())
				queue.add(new Entry<>(child, sequence++));
		}
	}

	/** Precomputes the canonical largest-splittable-first expansion history. */
	private void computeExpansions() {
		PriorityQueue<Entry<T>> queue = newQueue();
		long sequence = 0;
		if (!tree.getRoot().isLeaf())
			queue.add(new Entry<>(tree.getRoot(), sequence++));
		ArrayList<Integer> nodes = new ArrayList<>();
		ArrayList<Integer> sizes = new ArrayList<>();
		sizes.add(1);
		int count = 1;
		while (!queue.isEmpty()) {
			ClusterTreeNode<T> node = queue.remove().node;
			nodes.add(index.get(node));
			count += node.getChildren().size() - 1;
			sizes.add(count);
			for (ClusterTreeNode<T> child : node.getChildren())
				if (!child.isLeaf())
					queue.add(new Entry<>(child, sequence++));
		}
		expansionNodes = new int[nodes.size()];
		for (int i = 0; i < nodes.size(); i++)
			expansionNodes[i] = nodes.get(i);
		frontierSizes = new int[sizes.size()];
		for (int i = 0; i < sizes.size(); i++)
			frontierSizes[i] = sizes.get(i);
	}

	public ClusterTreeNode<T> getRootElement() {
		return tree.getRoot();
	}

	/** Historical API: this is greedy traversal rank, not structural depth. */
	@Deprecated
	public int getDepth(ClusterTreeNode<T> node) {
		return getExpansionRank(node);
	}

	public int getExpansionRank(ClusterTreeNode<T> node) {
		return rank[requireIndex(node)];
	}

	public int getAggregationLevel() {
		return aggregationLevel;
	}

	public int getActualClusterCount() {
		return frontierCount;
	}

	public int getMaximumClusterCount() {
		return frontierSizes[frontierSizes.length - 1];
	}

	/**
	 * Uses the earliest expansion prefix producing at least k clusters. Values
	 * beyond the maximum achievable count saturate at the maximum.
	 */
	public void setAggregationLevel(int k) {
		if (k < 1)
			throw new IllegalArgumentException("k must be >= 1");
		int target = Math.min(k, getMaximumClusterCount());
		int lo = 0, hi = frontierSizes.length - 1;
		while (lo < hi) {
			int mid = (lo + hi) >>> 1;
			if (frontierSizes[mid] >= target)
				hi = mid;
			else
				lo = mid + 1;
		}
		int targetExpansions = lo;
		while (appliedExpansions > targetExpansions)
			undoExpansion();
		while (appliedExpansions < targetExpansions)
			applyExpansion();
		aggregationLevel = k;
	}

	private void applyExpansion() {
		ClusterTreeNode<T> node = preorder.get(expansionNodes[appliedExpansions]);
		int parentIndex = index.get(node);
		if (!frontier.get(parentIndex))
			throw new IllegalStateException("Invalid expansion frontier");
		frontier.clear(parentIndex);
		for (ClusterTreeNode<T> child : node.getChildren())
			frontier.set(index.get(child));
		appliedExpansions++;
		frontierCount = frontierSizes[appliedExpansions];
	}

	private void undoExpansion() {
		ClusterTreeNode<T> node = preorder.get(expansionNodes[appliedExpansions - 1]);
		for (ClusterTreeNode<T> child : node.getChildren()) {
			int childIndex = index.get(child);
			if (!frontier.get(childIndex))
				throw new IllegalStateException("Invalid rollback frontier");
			frontier.clear(childIndex);
		}
		frontier.set(index.get(node));
		appliedExpansions--;
		frontierCount = frontierSizes[appliedExpansions];
	}

	/**
	 * The smallest aggregation level (as {@link #setAggregationLevel(int)}
	 * understands it) at which {@code node} is part of the visible frontier --
	 * the level right after whichever expansion step split {@code node}'s
	 * parent, read directly off the same {@link #expansionNodes}/{@link
	 * #frontierSizes} schedule {@link #setAggregationLevel(int)} itself walks,
	 * so it is exact by construction rather than inferred from {@link
	 * #getExpansionRank(ClusterTreeNode)} (a different, generic traversal order
	 * that also ranks leaves and does not directly encode frontier sizes).
	 */
	public int getMinimumAggregationLevelFor(ClusterTreeNode<T> node) {
		requireIndex(node);
		ClusterTreeNode<T> parent = node.getParent();
		if (parent == null)
			return 1;

		int parentIndex = requireIndex(parent);
		for (int i = 0; i < expansionNodes.length; i++)
			if (expansionNodes[i] == parentIndex)
				return frontierSizes[i + 1];
		throw new IllegalStateException("ClusterHierarchy: parent of a non-root node was never expanded");
	}

	/** Frontier membership, independent of filtering. */
	public boolean isVisible(ClusterTreeNode<T> node) {
		return frontier.get(requireIndex(node));
	}

	/** Effective filtering is represented directly; later subtree updates win. */
	public void setFilterStatus(ClusterTreeNode<T> node, boolean filteredOutStatus) {
		int start = requireIndex(node);
		if (filteredOutStatus)
			filtered.set(start, subtreeEnd[start]);
		else
			filtered.clear(start, subtreeEnd[start]);
	}

	public boolean isFilteredOut(ClusterTreeNode<T> node) {
		return filtered.get(requireIndex(node));
	}

	public boolean isRendered(ClusterTreeNode<T> node) {
		int i = requireIndex(node);
		return frontier.get(i) && !filtered.get(i);
	}

	/** Frontier in structural pre-order, matching the original traversal order. */
	public List<ClusterTreeNode<T>> getVisibleNodes() {
		List<ClusterTreeNode<T>> result = new ArrayList<>(frontierCount);
		for (int i = frontier.nextSetBit(0); i >= 0; i = frontier.nextSetBit(i + 1))
			result.add(preorder.get(i));
		return result;
	}

	public List<ClusterTreeNode<T>> getRenderedNodes() {
		List<ClusterTreeNode<T>> result = new ArrayList<>();
		for (int i = frontier.nextSetBit(0); i >= 0; i = frontier.nextSetBit(i + 1))
			if (!filtered.get(i))
				result.add(preorder.get(i));
		return result;
	}

	public List<ICluster<T>> getVisibleClusters() {
		List<ICluster<T>> result = new ArrayList<>(frontierCount);
		for (int i = frontier.nextSetBit(0); i >= 0; i = frontier.nextSetBit(i + 1))
			result.add(preorder.get(i).getCluster());
		return result;
	}

	/** Identity lookup; content-equal but distinct clusters are not conflated. */
	public ClusterTreeNode<T> getNode(ICluster<T> cluster) {
		return byCluster.get(cluster);
	}

	/** Fresh result; callers may mutate ClusteringResult.getClusters(). */
	public IClusteringResult<T, ? extends ICluster<T>> getClusterResultSet() {
		return new ClusteringResult<T, ICluster<T>>(getVisibleClusters(), "ClusterHierarchy");
	}

	private int requireIndex(ClusterTreeNode<T> node) {
		Integer i = index.get(node);
		if (i == null)
			throw new IllegalArgumentException("Node is not part of this hierarchy");
		return i;
	}
}
