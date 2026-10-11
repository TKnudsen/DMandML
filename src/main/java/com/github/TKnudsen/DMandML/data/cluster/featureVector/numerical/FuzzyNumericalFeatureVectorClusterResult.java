package com.github.TKnudsen.DMandML.data.cluster.featureVector.numerical;

import java.util.ArrayList;
import java.util.Collections;
import java.util.HashSet;
import java.util.IdentityHashMap;
import java.util.Iterator;
import java.util.List;
import java.util.Map;

import com.github.TKnudsen.ComplexDataObject.data.features.numericalData.NumericalFeature;
import com.github.TKnudsen.ComplexDataObject.data.features.numericalData.NumericalFeatureVector;
import com.github.TKnudsen.DMandML.data.cluster.Centroid;
import com.github.TKnudsen.DMandML.data.cluster.IFuzzyClusteringResult;
import com.github.TKnudsen.DMandML.data.cluster.featureVector.FeatureVectorCluster;

/**
 * <p>
 * Stores fuzzy memberships of numerical feature vectors alongside their crisp
 * cluster assignments. The first cluster with maximum membership receives an
 * object. Supplied fuzzy centers are preserved, including centers of clusters
 * with no crisp assignments.
 * Distinct observations may have identical coordinates, but objects equal by
 * framework identity (normally the same class and numeric ID) are rejected to
 * remain consistent with the equality-based sets used by crisp clusters.
 * </p>
 * <p>
 * Memberships and cluster structure cannot be modified after construction.
 * Objects and clusters are identified by instance. Input vectors are retained;
 * callers must not mutate their features or the returned center vectors. As in
 * other numerical cluster results, construction writes the crisp cluster ID to
 * each input object's ClusterIndex attribute. Cluster statistics describe the
 * crisp elements relative to the fuzzy center, rather than weighted statistics.
 * </p>
 *
 * @version 1.01
 * @since 2026
 */
public class FuzzyNumericalFeatureVectorClusterResult extends NumericalFeatureVectorClusterResult
		implements IFuzzyClusteringResult<NumericalFeatureVector, FeatureVectorCluster<NumericalFeatureVector>> {

	private final Map<NumericalFeatureVector, double[]> memberships = new IdentityHashMap<>();
	private final Map<FeatureVectorCluster<NumericalFeatureVector>, Integer> clusterIndices = new IdentityHashMap<>();
	private final Map<NumericalFeatureVector, Integer> assignments = new IdentityHashMap<>();

	/**
	 * Constructs a result from membership rows and cluster centers. Arrays are
	 * copied. Row order corresponds to the objects; column and center order defines
	 * the cluster ordering. Feature coordinates are interpreted in index order.
	 *
	 * @param objects     the distinct, non-null input objects
	 * @param memberships the object-by-cluster membership matrix, with finite values
	 *                    in [0, 1] and row sums within 1e-9 of one
	 * @param centers     the nonempty array of finite, equally dimensioned centers
	 * @throws IllegalArgumentException if input is null or inconsistent
	 */
	public FuzzyNumericalFeatureVectorClusterResult(List<? extends NumericalFeatureVector> objects,
			double[][] memberships, double[][] centers) {
		super(List.of(), "Fuzzy c-means result");
		if (objects == null || objects.isEmpty() || objects.stream().anyMatch(v -> v == null)
				|| new HashSet<>(objects).size() != objects.size() || memberships == null
				|| memberships.length != objects.size() || centers == null || centers.length == 0)
			throw new IllegalArgumentException("Require distinct objects, membership rows, and cluster centers");
		int dimensions = centers[0] == null ? 0 : centers[0].length;
		for (double[] center : centers) {
			if (center == null || dimensions == 0 || center.length != dimensions)
				throw new IllegalArgumentException("Centers must have matching, positive dimensions");
			for (double value : center)
				if (!Double.isFinite(value))
					throw new IllegalArgumentException("Centers must be finite");
		}
		List<List<NumericalFeatureVector>> elements = new ArrayList<>();
		for (int c = 0; c < centers.length; c++)
			elements.add(new ArrayList<>());
		for (int i = 0; i < objects.size(); i++) {
			if (objects.get(i).getSize() != dimensions || memberships[i] == null
					|| memberships[i].length != centers.length)
				throw new IllegalArgumentException("Objects, memberships, and centers have inconsistent dimensions");
			double[] row = memberships[i].clone();
			double sum = 0;
			int best = 0;
			for (int c = 0; c < row.length; c++) {
				if (!Double.isFinite(row[c]) || row[c] < 0 || row[c] > 1)
					throw new IllegalArgumentException("Memberships must be finite values in [0, 1]");
				sum += row[c];
				if (row[c] > row[best])
					best = c;
			}
			if (Math.abs(sum - 1) > 1e-9)
				throw new IllegalArgumentException("Membership rows must sum to one");
			this.memberships.put(objects.get(i), row);
			assignments.put(objects.get(i), best);
			elements.get(best).add(objects.get(i));
		}
		for (int c = 0; c < centers.length; c++) {
			NumericalFeatureVectorCluster cluster = new FuzzyCenterCluster(elements.get(c), centers[c], c);
			super.getClusters().add(cluster);
			clusterIndices.put(cluster, c);
		}
	}

	@Override
	public double getMembership(NumericalFeatureVector object, FeatureVectorCluster<NumericalFeatureVector> cluster) {
		double[] row = memberships.get(object);
		Integer index = clusterIndices.get(cluster);
		if (row == null || index == null)
			throw new IllegalArgumentException("Object and cluster must belong to this result");
		return row[index];
	}

	@Override
	public FeatureVectorCluster<NumericalFeatureVector> getCluster(NumericalFeatureVector object) {
		Integer index = assignments.get(object);
		return index == null ? null : getClusters().get(index);
	}

	@Override
	public int getClusterIndex(NumericalFeatureVector object) {
		return assignments.getOrDefault(object, -1);
	}

	@Override
	public boolean containsCluster(FeatureVectorCluster<NumericalFeatureVector> cluster) {
		return clusterIndices.containsKey(cluster);
	}

	@Override
	public List<FeatureVectorCluster<NumericalFeatureVector>> getClusters() {
		return Collections.unmodifiableList(super.getClusters());
	}

	@Override
	public Iterator<FeatureVectorCluster<NumericalFeatureVector>> iterator() {
		return getClusters().iterator();
	}

	/**
	 * Rejects structural changes that would invalidate the membership matrix.
	 *
	 * @param cluster the cluster to add
	 * @throws UnsupportedOperationException always
	 */
	@Override
	public void addCluster(FeatureVectorCluster<NumericalFeatureVector> cluster) {
		throw new UnsupportedOperationException("Fuzzy result cluster structure is fixed");
	}

	/**
	 * Rejects structural changes that would invalidate the membership matrix.
	 *
	 * @param cluster the cluster to remove
	 * @return never returns normally
	 * @throws UnsupportedOperationException always
	 */
	@Override
	public boolean removeCluster(FeatureVectorCluster<NumericalFeatureVector> cluster) {
		throw new UnsupportedOperationException("Fuzzy result cluster structure is fixed");
	}

	/**
	 * Prevents inherited cloning from losing fuzzy memberships.
	 *
	 * @return never returns normally
	 * @throws UnsupportedOperationException always
	 */
	@Override
	public Object clone() {
		throw new UnsupportedOperationException("Fuzzy results do not support cloning");
	}

	/**
	 * <p>
	 * Preserves the supplied fuzzy center rather than calculating a crisp mean.
	 * </p>
	 *
	 * @version 1.00
	 * @since 2026
	 */
	private static final class FuzzyCenterCluster extends NumericalFeatureVectorCluster {
		private final int dimensions;

		private FuzzyCenterCluster(List<NumericalFeatureVector> elements, double[] center, int index) {
			super(elements, "Cluster " + (index + 1));
			dimensions = center.length;
			NumericalFeatureVector vector = new NumericalFeatureVector(new NumericalFeature[0]);
			vector.setVector(center.clone());
			vector.setName("Center of " + getName());
			vector.setMaster(this);
			super.setCentroid(new Centroid<>(this, vector));
		}

		@Override
		protected void calculateCentroid() {
		}

		@Override
		public int getDimensionality() {
			return dimensions;
		}

		@Override
		public void setCentroid(Centroid<NumericalFeatureVector> centroid) {
			throw new UnsupportedOperationException("Fuzzy center is fixed");
		}

		@Override
		public void addFeatureVector(NumericalFeatureVector feature) {
			throw new UnsupportedOperationException("Fuzzy assignments are fixed");
		}

		@Override
		public void removeFeatureVector(NumericalFeatureVector feature) {
			throw new UnsupportedOperationException("Fuzzy assignments are fixed");
		}
	}
}
