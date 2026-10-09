package com.github.TKnudsen.DMandML.model.unsupervised.clustering.hierarchical;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Objects;

import com.github.TKnudsen.DMandML.data.cluster.ICluster;

/**
 * One node of a {@link ClusterTree}: a cluster plus its parent and children.
 * Carries no visualization state (visibility, filtering, highlighting,
 * ...) -- that belongs in whatever view consumes the tree, keyed by the
 * node or its cluster, not in the tree itself.
 *
 * <p>
 * Equality is identity (not overridden): two nodes holding
 * content-equal clusters at different tree positions are different nodes.
 * Structural mutation ({@link #addChild(ClusterTreeNode)}) is package-private
 * -- only {@link DivisiveHierarchicalClustering} builds the tree -- so the
 * parent/child relationship can never go out of sync once built.
 * </p>
 *
 * @version 1.0
 * @since 2026
 */
public final class ClusterTreeNode<T> {

	private final ICluster<T> cluster;
	private ClusterTreeNode<T> parent;
	private final List<ClusterTreeNode<T>> children = new ArrayList<>();

	public ClusterTreeNode(ICluster<T> cluster) {
		this.cluster = Objects.requireNonNull(cluster, "ClusterTreeNode: cluster was null");
	}

	public ICluster<T> getCluster() {
		return cluster;
	}

	public ClusterTreeNode<T> getParent() {
		return parent;
	}

	public boolean isRoot() {
		return parent == null;
	}

	public List<ClusterTreeNode<T>> getChildren() {
		return Collections.unmodifiableList(children);
	}

	public boolean isLeaf() {
		return children.isEmpty();
	}

	/** @return the number of ancestors, 0 for the root */
	public int depth() {
		int depth = 0;
		for (ClusterTreeNode<T> n = parent; n != null; n = n.parent)
			depth++;
		return depth;
	}

	/**
	 * @return this node's siblings (its parent's other children), empty for the
	 *         root
	 */
	public List<ClusterTreeNode<T>> getSiblings() {
		if (parent == null)
			return List.of();
		List<ClusterTreeNode<T>> siblings = new ArrayList<>(parent.children);
		siblings.remove(this);
		return siblings;
	}

	/** @return the previous child of this node's parent, or null */
	public ClusterTreeNode<T> getPreviousSibling() {
		if (parent == null)
			return null;
		int index = parent.children.indexOf(this);
		return index <= 0 ? null : parent.children.get(index - 1);
	}

	/** @return the next child of this node's parent, or null */
	public ClusterTreeNode<T> getNextSibling() {
		if (parent == null)
			return null;
		int index = parent.children.indexOf(this);
		return index < 0 || index >= parent.children.size() - 1 ? null : parent.children.get(index + 1);
	}

	/**
	 * Adds a child, detaching it from any previous parent first. Rejects a cycle
	 * (adding an ancestor, or this node itself, as a child).
	 */
	void addChild(ClusterTreeNode<T> child) {
		Objects.requireNonNull(child, "ClusterTreeNode: child was null");
		for (ClusterTreeNode<T> ancestor = this; ancestor != null; ancestor = ancestor.parent)
			if (ancestor == child)
				throw new IllegalArgumentException("ClusterTreeNode: adding child would create a cycle");

		if (child.parent != null)
			child.parent.children.remove(child);
		children.add(child);
		child.parent = this;
	}

	@Override
	public String toString() {
		return "ClusterTreeNode[depth=" + depth() + ", size=" + cluster.size() + ", children=" + children.size()
				+ "]";
	}
}
