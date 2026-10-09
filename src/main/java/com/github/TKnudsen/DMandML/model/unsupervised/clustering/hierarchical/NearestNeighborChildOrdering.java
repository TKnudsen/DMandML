package com.github.TKnudsen.DMandML.model.unsupervised.clustering.hierarchical;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;

import com.github.TKnudsen.DMandML.data.cluster.ICluster;
import com.github.TKnudsen.DMandML.model.distanceMeasure.cluster.ClusterDistanceMeasure;

/**
 * Default {@link ChildOrderingStrategy}: generalizes the old left-/right-
 * "uncle" heuristic to any number of children. Each child is assigned to
 * whichever already-placed neighbor (previous or next sibling of the node
 * being split) it is closer to, then each side is sorted so its nearest
 * child ends up adjacent to that neighbor. A side with no neighbor gets no
 * preference -- unlike the old code, which treated a missing neighbor's
 * distance as exactly 0 and therefore always "closest".
 *
 * <p>
 * Every child's distance to a neighbor is computed exactly once and reused
 * for both classification and sorting -- {@code linkage} (average linkage by
 * default) is {@code O(|A||B|)} per call, so leaving it inside a
 * {@code Comparator} would call it repeatedly per element over the course of
 * a sort instead of once.
 * </p>
 *
 * @version 1.1
 * @since 2026
 */
public final class NearestNeighborChildOrdering<T> implements ChildOrderingStrategy<T> {

	private record Scored<T>(ICluster<T> cluster, double distance) {
	}

	@Override
	public List<ICluster<T>> order(List<ICluster<T>> children, ClusterTreeNode<T> parentNode,
			ClusterDistanceMeasure<T> linkage) {
		ClusterTreeNode<T> previous = parentNode.getPreviousSibling();
		ClusterTreeNode<T> next = parentNode.getNextSibling();
		ICluster<T> leftNeighbor = previous == null ? null : previous.getCluster();
		ICluster<T> rightNeighbor = next == null ? null : next.getCluster();

		if (leftNeighbor == null && rightNeighbor == null)
			return new ArrayList<>(children);

		if (rightNeighbor == null)
			return sortedByDistance(scoreAll(children, leftNeighbor, linkage), true);

		if (leftNeighbor == null)
			return sortedByDistance(scoreAll(children, rightNeighbor, linkage), false);

		List<Scored<T>> toLeft = scoreAll(children, leftNeighbor, linkage);
		List<Scored<T>> toRight = scoreAll(children, rightNeighbor, linkage);

		List<Scored<T>> left = new ArrayList<>();
		List<Scored<T>> right = new ArrayList<>();
		for (int i = 0; i < children.size(); i++)
			if (toLeft.get(i).distance() <= toRight.get(i).distance())
				left.add(toLeft.get(i));
			else
				right.add(toRight.get(i));

		left.sort(Comparator.comparingDouble(Scored::distance));
		right.sort(Comparator.<Scored<T>>comparingDouble(Scored::distance).reversed());

		List<ICluster<T>> ordered = new ArrayList<>(left.size() + right.size());
		for (Scored<T> scored : left)
			ordered.add(scored.cluster());
		for (Scored<T> scored : right)
			ordered.add(scored.cluster());
		return ordered;
	}

	private List<Scored<T>> scoreAll(List<ICluster<T>> children, ICluster<T> neighbor,
			ClusterDistanceMeasure<T> linkage) {
		List<Scored<T>> scored = new ArrayList<>(children.size());
		for (ICluster<T> child : children)
			scored.add(new Scored<>(child, linkage.getDistance(neighbor, child)));
		return scored;
	}

	private List<ICluster<T>> sortedByDistance(List<Scored<T>> scored, boolean ascending) {
		Comparator<Scored<T>> comparator = Comparator.comparingDouble(Scored::distance);
		scored.sort(ascending ? comparator : comparator.reversed());

		List<ICluster<T>> ordered = new ArrayList<>(scored.size());
		for (Scored<T> s : scored)
			ordered.add(s.cluster());
		return ordered;
	}
}
