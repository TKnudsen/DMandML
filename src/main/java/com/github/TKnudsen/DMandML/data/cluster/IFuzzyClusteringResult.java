package com.github.TKnudsen.DMandML.data.cluster;

/**
 * <p>
 * Represents a fuzzy clustering result with membership degrees for objects and
 * clusters. Membership degrees are finite values between zero and one and sum
 * to one across all clusters for each object in the result.
 * </p>
 * <p>
 * The inherited clustering behavior provides a crisp interpretation: each object
 * is assigned to the cluster with its highest membership degree. If several
 * clusters share the highest membership, the first in {@link #getClusters()}
 * determines the assignment. Cluster elements represent these crisp assignments;
 * fuzzy memberships may also be positive for other clusters.
 * </p>
 *
 * @param <T> the type of clustered objects
 * @param <C> the type of clusters
 * @version 1.00
 * @since 2026
 */
public interface IFuzzyClusteringResult<T, C extends ICluster<T>> extends IClusteringResult<T, C> {

	/**
	 * Retrieves the membership degree of an object in a cluster. A membership
	 * degree expresses fuzzy membership rather than a calibrated probability.
	 * Objects outside the clustering input are not assigned a membership by this
	 * method, even if {@link #retrieveCluster(Object)} can retrieve a cluster for
	 * them.
	 *
	 * @param object the query object from the clustering input
	 * @param cluster the query cluster belonging to this result
	 * @return the membership degree between zero and one, inclusive
	 * @throws IllegalArgumentException if the object or cluster is null, the object
	 *                                  is outside the clustering input, or the
	 *                                  cluster does not belong to this result
	 */
	double getMembership(T object, C cluster);
}
