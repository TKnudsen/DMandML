package com.github.TKnudsen.DMandML.model.unsupervised.clustering.hierarchical.test;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.Random;

import com.github.TKnudsen.ComplexDataObject.data.features.numericalData.NumericalFeature;
import com.github.TKnudsen.ComplexDataObject.data.features.numericalData.NumericalFeatureVector;
import com.github.TKnudsen.ComplexDataObject.model.distanceMeasure.featureVector.EuclideanDistanceMeasure;
import com.github.TKnudsen.DMandML.data.cluster.ICluster;
import com.github.TKnudsen.DMandML.model.unsupervised.clustering.hierarchical.ClusterTree;
import com.github.TKnudsen.DMandML.model.unsupervised.clustering.hierarchical.ClusterTreeNode;
import com.github.TKnudsen.DMandML.model.unsupervised.clustering.hierarchical.DivisiveHierarchicalClustering;

/**
 * Manual smoke test that runs {@link DivisiveHierarchicalClustering} on
 * synthetic, well-separated 2D blobs (self-contained -- no dataset file
 * dependency) and prints, to the console:
 * <ol>
 * <li>the full tree, indented by depth, one line per node (size and
 * variance) -- the breakdown the splitting produced;</li>
 * <li>the same splitting procedure step by step: at each step, which node
 * was expanded (the one {@link ClusterTree#cut(int)} would pick next) and
 * the sizes of the children it was replaced by.</li>
 * </ol>
 */
public class DivisiveHierarchicalClusteringTester {

	public static void main(String[] args) {
		List<NumericalFeatureVector> fvs = syntheticBlobs();

		DivisiveHierarchicalClustering<NumericalFeatureVector> clustering = new DivisiveHierarchicalClustering<>(fvs,
				new EuclideanDistanceMeasure());

		ClusterTree<NumericalFeatureVector> tree = clustering.getClusterTree();

		System.out.println("===== tree breakdown (" + tree.preorder().size() + " nodes, " + tree.leaves().size()
				+ " leaves) =====");
		printTree(tree.getRoot());

		System.out.println();
		System.out.println("===== splitting procedure, step by step =====");
		printSplittingSteps(tree, Math.min(10, tree.leaves().size()));
	}

	/** Four well-separated Gaussian blobs of 2D points, 25 points each. */
	private static List<NumericalFeatureVector> syntheticBlobs() {
		double[][] centers = { { 0, 0 }, { 10, 0 }, { 0, 10 }, { 10, 10 } };
		Random random = new Random(42);

		List<NumericalFeatureVector> fvs = new ArrayList<>();
		for (double[] center : centers)
			for (int i = 0; i < 25; i++) {
				double x = center[0] + random.nextGaussian();
				double y = center[1] + random.nextGaussian();
				fvs.add(new NumericalFeatureVector(
						List.of(new NumericalFeature("x", x), new NumericalFeature("y", y))));
			}
		return fvs;
	}

	private static void printTree(ClusterTreeNode<NumericalFeatureVector> node) {
		String indent = "  ".repeat(node.depth());
		ICluster<NumericalFeatureVector> cluster = node.getCluster();
		System.out.println(
				indent + "- size=" + cluster.size() + ", variance=" + format(cluster.getVariance())
						+ (node.isLeaf() ? " (leaf)" : ""));
		for (ClusterTreeNode<NumericalFeatureVector> child : node.getChildren())
			printTree(child);
	}

	/**
	 * Re-runs {@link ClusterTree#cut(int)}'s own node-selection logic one step
	 * at a time, printing the node it picks and what it was replaced by -- the
	 * same "expand the highest-variance splittable candidate" procedure, made
	 * visible.
	 */
	private static void printSplittingSteps(ClusterTree<NumericalFeatureVector> tree, int steps) {
		List<ClusterTreeNode<NumericalFeatureVector>> candidates = new ArrayList<>();
		candidates.add(tree.getRoot());
		System.out.println("step 0: " + sizesOf(candidates));

		for (int step = 1; step <= steps; step++) {
			int index = highestVarianceSplittableIndex(candidates);
			if (index < 0) {
				System.out.println("(no more splittable candidates -- stopping)");
				break;
			}

			ClusterTreeNode<NumericalFeatureVector> expand = candidates.remove(index);
			candidates.addAll(expand.getChildren());

			System.out.println("step " + step + ": split size=" + expand.getCluster().size() + " (variance="
					+ format(expand.getCluster().getVariance()) + ") into " + childSizesOf(expand) + " -> now "
					+ sizesOf(candidates));
		}
	}

	private static int highestVarianceSplittableIndex(List<ClusterTreeNode<NumericalFeatureVector>> candidates) {
		int index = -1;
		double best = Double.NEGATIVE_INFINITY;
		for (int i = 0; i < candidates.size(); i++) {
			ClusterTreeNode<NumericalFeatureVector> candidate = candidates.get(i);
			if (candidate.isLeaf())
				continue;
			double variance = candidate.getCluster().getVariance();
			if (!Double.isFinite(variance))
				continue;
			if (index < 0 || variance > best) {
				best = variance;
				index = i;
			}
		}
		return index;
	}

	private static String sizesOf(List<ClusterTreeNode<NumericalFeatureVector>> nodes) {
		List<Integer> sizes = new ArrayList<>();
		for (ClusterTreeNode<NumericalFeatureVector> node : nodes)
			sizes.add(node.getCluster().size());
		return sizes.toString();
	}

	private static String childSizesOf(ClusterTreeNode<NumericalFeatureVector> node) {
		List<Integer> sizes = new ArrayList<>();
		for (ClusterTreeNode<NumericalFeatureVector> child : node.getChildren())
			sizes.add(child.getCluster().size());
		return sizes.toString();
	}

	private static String format(double value) {
		return String.format(Locale.ROOT, "%.3f", value);
	}
}
