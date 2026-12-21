package com.github.TKnudsen.DMandML.model.distanceMeasure.cluster;

import java.util.function.ToDoubleBiFunction;

import com.github.TKnudsen.DMandML.data.cluster.ICluster;

/**
 * <p>
 * Computes the maximum element distance between two clusters.
 * </p>
 *
 * @version 1.03
 * @since 2016
 */
public class CompleteLinkageDistanceMeasure<T> extends ClusterDistanceMeasure<T> {

	/**
	 * 
	 */
	private static final long serialVersionUID = -1623946820035406623L;

	public CompleteLinkageDistanceMeasure(ToDoubleBiFunction<? super T, ? super T> distanceMeasure) {
		super(distanceMeasure);
	}

	@Override
	public String getName() {
		return "Complete Linkage";
	}

	@Override
	public String getDescription() {
		return "Calculates the similarity of two clusters w.r.t. their most dissimilar elements";
	}

	@Override
	public String toString() {
		return "Complete Linkage Distance";
	}

	/**
	 * Returns the maximum distance over pairs with one element from each cluster.
	 *
	 * @param c1 the first cluster
	 * @param c2 the second cluster
	 * @return the complete-linkage distance, or {@link Double#MAX_VALUE} if either cluster is empty
	 */
	@Override
	public double getDistance(ICluster<T> c1, ICluster<T> c2) {
		if (c1.getElements().isEmpty() || c2.getElements().isEmpty())
			return Double.MAX_VALUE;

		double distance = Double.NEGATIVE_INFINITY;
		for (T idObject1 : c1.getElements()) {
			for (T idObject2 : c2.getElements()) {
				distance = Math.max(distance, getDistanceMeasure().applyAsDouble(idObject1, idObject2));
			}
		}

		return distance;
	}
}
