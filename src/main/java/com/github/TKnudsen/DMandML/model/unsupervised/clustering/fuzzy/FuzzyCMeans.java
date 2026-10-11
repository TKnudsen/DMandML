package com.github.TKnudsen.DMandML.model.unsupervised.clustering.fuzzy;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.HashSet;
import java.util.List;
import java.util.Random;

import com.github.TKnudsen.ComplexDataObject.data.features.numericalData.NumericalFeatureVector;
import com.github.TKnudsen.DMandML.data.cluster.featureVector.numerical.FuzzyNumericalFeatureVectorClusterResult;
import com.github.TKnudsen.DMandML.model.unsupervised.clustering.INumericalClusteringAlgorithm;

/**
 * <p>
 * Clusters numerical feature vectors using Euclidean fuzzy c-means. Alternating
 * membership and weighted-center updates minimize the sum of squared distances
 * weighted by membership degrees raised to the fuzziness exponent.
 * </p>
 * <p>
 * Distance-based center initialization is reproducible for the same seed and
 * input ordering. Features must have matching dimensions and contain only finite
 * values. A common scale
 * is used internally for numerical stability; features are not standardized
 * individually. Features with larger numerical ranges dominate Euclidean
 * distance; applications should choose feature normalization deliberately.
 * Extreme differences in magnitude can lose information during scaling.
 * Instances are intended for use by one thread at a time.
 * </p>
 * <p>
 * Mathematical reference: J. C. Bezdek (1981), Pattern Recognition with Fuzzy
 * Objective Function Algorithms. Implemented independently from the mathematical
 * definition, without using an external clustering implementation.
 * </p>
 *
 * @version 1.01
 * @since 2026
 */
public class FuzzyCMeans implements INumericalClusteringAlgorithm {

	private final int k;
	private final double fuzziness;
	private final int maxIterations;
	private final double tolerance;
	private final long seed;
	private List<NumericalFeatureVector> featureVectors;
	private FuzzyNumericalFeatureVectorClusterResult result;
	private int iterations;
	private boolean converged;
	private double objectiveValue = Double.NaN;

	/**
	 * Creates a model with two clusters and the defaults of {@link #FuzzyCMeans(int)}.
	 */
	public FuzzyCMeans() {
		this(2);
	}

	/**
	 * Creates a model with fuzziness 2, at most 300 iterations, membership tolerance
	 * 1e-6, and seed 17.
	 *
	 * @param k the positive number of clusters
	 */
	public FuzzyCMeans(int k) {
		this(k, 2.0, 300, 1e-6, 17L);
	}

	/**
	 * Creates a configured fuzzy c-means model. Convergence is reached when the
	 * largest absolute membership change in an iteration is at most the tolerance.
	 *
	 * @param k             the positive number of clusters, at most the input size
	 * @param fuzziness     the finite membership exponent, greater than one
	 * @param maxIterations the positive maximum number of update iterations
	 * @param tolerance     the finite membership tolerance, greater than zero and
	 *                      less than one
	 * @param seed          the seed for distance-based center initialization
	 * @throws IllegalArgumentException if a configuration value is invalid
	 */
	public FuzzyCMeans(int k, double fuzziness, int maxIterations, double tolerance, long seed) {
		if (k < 1 || !Double.isFinite(fuzziness) || fuzziness <= 1 || maxIterations < 1
				|| !Double.isFinite(tolerance) || tolerance <= 0 || tolerance >= 1)
			throw new IllegalArgumentException("Require k > 0, fuzziness > 1, iterations > 0, and 0 < tolerance < 1");
		this.k = k;
		this.fuzziness = fuzziness;
		this.maxIterations = maxIterations;
		this.tolerance = tolerance;
		this.seed = seed;
	}

	/**
	 * Copies the input list and clears the previous result. Vector values are read
	 * when clustering starts; the feature vectors themselves are not copied.
	 * Repeated coordinate values are allowed. Objects equal by framework identity
	 * (normally the same class and numeric ID) must occur only once, consistently
	 * with the equality-based sets used by crisp clusters.
	 *
	 * @param featureVectors the nonempty input with distinct, non-null objects
	 * @throws IllegalArgumentException if the list is null, empty, contains null or
	 *                                  equal objects, or contains fewer than k objects
	 */
	@Override
	public void setFeatureVectors(List<? extends NumericalFeatureVector> featureVectors) {
		if (featureVectors == null || featureVectors.size() < k || featureVectors.stream().anyMatch(v -> v == null)
				|| new HashSet<>(featureVectors).size() != featureVectors.size())
			throw new IllegalArgumentException("Require at least k distinct, non-null feature vectors");
		this.featureVectors = new ArrayList<>(featureVectors);
		result = null;
		iterations = 0;
		converged = false;
		objectiveValue = Double.NaN;
	}

	/**
	 * Calculates fuzzy memberships and their crisp projection. If a point coincides
	 * with several centers, its membership is shared equally among those centers.
	 * A center with no positive memberships retains its previous position.
	 * Returned centers are weighted means of the returned memberships. Those
	 * memberships were calculated from the preceding centers and need not exactly
	 * match memberships recomputed from the final centers, particularly when the
	 * iteration limit is reached.
	 *
	 * @throws IllegalStateException if input has not been supplied
	 * @throws IllegalArgumentException if vectors have inconsistent or zero
	 *                                  dimensions, or non-finite values
	 */
	@Override
	public void calculateClustering() {
		result = null;
		iterations = 0;
		converged = false;
		objectiveValue = Double.NaN;
		if (featureVectors == null)
			throw new IllegalStateException("Set feature vectors before clustering");
		double[][] data = new double[featureVectors.size()][];
		double scale = 0;
		for (int i = 0; i < data.length; i++) {
			data[i] = featureVectors.get(i).getVector();
			if (data[i].length == 0 || data[i].length != data[0].length)
				throw new IllegalArgumentException("Feature vectors must have matching, positive dimensions");
			for (double value : data[i]) {
				if (!Double.isFinite(value))
					throw new IllegalArgumentException("Feature values must be finite");
				scale = Math.max(scale, Math.abs(value));
			}
		}
		if (scale == 0)
			scale = 1;
		for (double[] row : data)
			for (int d = 0; d < row.length; d++)
				row[d] /= scale;

		double[][] centers = initializeCenters(data, new Random(seed));
		double[][] memberships = new double[data.length][k];
		double[] weights = new double[data.length];
		double[] distances = new double[k];
		updateMemberships(data, centers, memberships, distances);
		updateCenters(data, memberships, centers, weights);
		while (iterations < maxIterations) {
			double change = updateMemberships(data, centers, memberships, distances);
			updateCenters(data, memberships, centers, weights);
			iterations++;
			if (change <= tolerance) {
				converged = true;
				break;
			}
		}
		double objective = calculateObjective(data, memberships, centers, scale);
		for (double[] center : centers)
			for (int d = 0; d < center.length; d++)
				center[d] *= scale;
		result = new FuzzyNumericalFeatureVectorClusterResult(featureVectors, memberships, centers);
		objectiveValue = objective;
	}

	/**
	 * Selects centers using probabilities proportional to squared nearest-center
	 * distance. When all remaining distances are zero, the first unused object is
	 * selected, allowing repeated coordinates without selecting an object twice.
	 */
	private double[][] initializeCenters(double[][] data, Random random) {
		double[][] centers = new double[k][];
		double[] nearest = new double[data.length];
		Arrays.fill(nearest, Double.POSITIVE_INFINITY);
		boolean[] selected = new boolean[data.length];
		int next = random.nextInt(data.length);
		for (int c = 0; c < k; c++) {
			centers[c] = data[next].clone();
			selected[next] = true;
			if (c == k - 1)
				break;
			double maximum = 0;
			for (int i = 0; i < data.length; i++) {
				nearest[i] = Math.min(nearest[i], distance(data[i], centers[c]));
				if (nearest[i] > maximum) {
					maximum = nearest[i];
					next = i;
				}
			}
			if (maximum == 0) {
				next = 0;
				while (selected[next])
					next++;
			} else {
				double sum = 0;
				for (double value : nearest)
					sum += Math.pow(value / maximum, 2);
				double target = random.nextDouble() * sum;
				for (int i = 0; i < data.length; i++) {
					target -= Math.pow(nearest[i] / maximum, 2);
					if (target < 0) {
						next = i;
						break;
					}
				}
			}
		}
		return centers;
	}

	/**
	 * Calculates weighted centers, clamping only rounding drift outside the scaled
	 * data bounds so rescaling cannot overflow a finite center.
	 */
	private void updateCenters(double[][] data, double[][] memberships, double[][] centers, double[] weights) {
		for (int c = 0; c < k; c++) {
			double maximum = 0;
			for (double[] row : memberships)
				maximum = Math.max(maximum, row[c]);
			if (maximum == 0)
				continue;
			double sum = 0;
			for (int i = 0; i < data.length; i++)
				sum += weights[i] = Math.pow(memberships[i][c] / maximum, fuzziness);
			for (int d = 0; d < centers[c].length; d++) {
				double origin = data[0][d];
				double value = 0;
				for (int i = 0; i < data.length; i++)
					value += (weights[i] / sum) * (data[i][d] - origin);
				centers[c][d] = Math.max(-1, Math.min(1, origin + value));
			}
		}
	}

	private double updateMemberships(double[][] data, double[][] centers, double[][] memberships, double[] distances) {
		double change = 0;
		double exponent = 2 / (fuzziness - 1);
		for (int i = 0; i < data.length; i++) {
			int coincident = 0;
			double minimum = Double.POSITIVE_INFINITY;
			for (int c = 0; c < k; c++) {
				double distance = distance(data[i], centers[c]);
				distances[c] = distance;
				minimum = Math.min(minimum, distance);
				if (distance == 0)
					coincident++;
			}
			double sum = 0;
			for (int c = 0; c < k; c++) {
				distances[c] = coincident > 0 ? (distances[c] == 0 ? 1.0 / coincident : 0)
						: Math.exp(exponent * (Math.log(minimum) - Math.log(distances[c])));
				sum += distances[c];
			}
			for (int c = 0; c < k; c++) {
				double membership = distances[c] / sum;
				change = Math.max(change, Math.abs(membership - memberships[i][c]));
				memberships[i][c] = membership;
			}
		}
		return change;
	}

	private static double distance(double[] first, double[] second) {
		double distance = 0;
		for (int d = 0; d < first.length; d++)
			distance = Math.hypot(distance, first[d] - second[d]);
		return distance;
	}

	private double calculateObjective(double[][] data, double[][] memberships, double[][] centers, double scale) {
		double logarithm = Double.NEGATIVE_INFINITY;
		for (int i = 0; i < data.length; i++)
			for (int c = 0; c < k; c++) {
				double distance = distance(data[i], centers[c]);
				if (distance == 0 || memberships[i][c] == 0)
					continue;
				double term = fuzziness * Math.log(memberships[i][c])
						+ 2 * (Math.log(distance) + Math.log(scale));
				if (term == Double.NEGATIVE_INFINITY)
					continue;
				double maximum = Math.max(logarithm, term);
				logarithm = maximum + Math.log1p(Math.exp(Math.min(logarithm, term) - maximum));
			}
		return Math.exp(logarithm);
	}

	/**
	 * Retrieves the sum of squared Euclidean distances weighted by membership raised
	 * to the fuzziness exponent, evaluated at the returned memberships and centers
	 * in original feature units. Compare seeds with the same input, cluster count,
	 * and fuzziness; this value alone does not select the cluster count.
	 *
	 * @return the objective, NaN before a successful calculation, positive infinity
	 *         on overflow, or zero if the objective is zero or underflows
	 */
	public double getObjectiveValue() {
		return objectiveValue;
	}

	/**
	 * Retrieves the most recent successful result.
	 *
	 * @return the fuzzy result, or null before a successful calculation
	 */
	@Override
	public FuzzyNumericalFeatureVectorClusterResult getClusteringResult() {
		return result;
	}

	/**
	 * @return the number of update iterations in the most recent calculation
	 */
	public int getIterations() {
		return iterations;
	}

	/**
	 * @return whether the most recent calculation reached the membership tolerance
	 */
	public boolean isConverged() {
		return converged;
	}

	@Override
	public String getName() {
		return "Fuzzy c-means";
	}

	@Override
	public String getDescription() {
		return "Euclidean fuzzy c-means with membership-weighted centers and a crisp projection.";
	}
}
