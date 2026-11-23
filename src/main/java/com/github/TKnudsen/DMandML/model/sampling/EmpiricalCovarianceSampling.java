package com.github.TKnudsen.DMandML.model.sampling;

import java.util.Arrays;
import java.util.List;
import java.util.Objects;
import java.util.random.RandomGenerator;

/**
 * <p>
 * Draws correlated perturbations from an empirical covariance without forming a
 * dense covariance matrix or adding variation in unobserved directions. Support
 * deviations are capped at their 90th-percentile length to reduce outlier
 * influence. Samples are centered at a caller-supplied vector and bounded in
 * Euclidean norm.
 * </p>
 *
 * @version 1.0
 * @since 2026
 */
public final class EmpiricalCovarianceSampling {

	private final double[][] deviations;
	private final int dimensions;
	private final double divisor;

	/**
	 * Fits a private snapshot of empirical directions. A single or constant support
	 * set has zero spread and produces copies of the requested center.
	 *
	 * @param support
	 *            nonempty finite vectors of equal dimension
	 */
	public EmpiricalCovarianceSampling(List<double[]> support) {
		if (support.isEmpty() || support.get(0).length == 0) {
			throw new IllegalArgumentException("Empirical support must contain nonempty vectors.");
		}
		dimensions = support.get(0).length;
		double[] mean = support.get(0).clone();
		double[] meanOffset = new double[dimensions];
		for (double[] vector : support) {
			validate(vector);
			for (int axis = 0; axis < dimensions; axis++) {
				meanOffset[axis] += (vector[axis] - support.get(0)[axis]) / support.size();
			}
		}
		for (int axis = 0; axis < dimensions; axis++) {
			mean[axis] += meanOffset[axis];
		}
		deviations = new double[support.size()][dimensions];
		double[] lengths = new double[support.size()];
		for (int index = 0; index < support.size(); index++) {
			for (int axis = 0; axis < dimensions; axis++) {
				deviations[index][axis] = support.get(index)[axis] - mean[axis];
				lengths[index] = Math.hypot(lengths[index], deviations[index][axis]);
			}
		}
		double[] sorted = lengths.clone();
		Arrays.sort(sorted);
		double limit = sorted[(int) Math.floor(0.9 * (sorted.length - 1))];
		for (int index = 0; index < deviations.length; index++) {
			double factor = lengths[index] > limit && lengths[index] > 0 ? limit / lengths[index] : 1;
			for (int axis = 0; axis < dimensions; axis++) {
				deviations[index][axis] *= factor;
			}
		}
		divisor = Math.sqrt(Math.max(1, support.size() - 1));
	}

	/**
	 * Draws a bounded correlated sample. Gaussian coefficients reproduce the fitted
	 * covariance before Euclidean clipping; no claim of uniform ball density is
	 * made. Input and support arrays remain untouched.
	 *
	 * @param center
	 *            requested finite center
	 * @param maximumRadius
	 *            maximum perturbation length, including zero
	 * @param scale
	 *            nonnegative covariance standard-deviation multiplier
	 * @param random
	 *            caller-owned deterministic or nondeterministic source
	 * @return independent coordinates
	 */
	public double[] draw(double[] center, double maximumRadius, double scale, RandomGenerator random) {
		validate(center);
		Objects.requireNonNull(random);
		if (!Double.isFinite(maximumRadius) || maximumRadius < 0 || !Double.isFinite(scale) || scale < 0) {
			throw new IllegalArgumentException("Sampling radius and scale must be finite and nonnegative.");
		}
		double[] result = center.clone();
		if (maximumRadius == 0 || scale == 0) {
			return result;
		}
		double[] offset = new double[dimensions];
		for (double[] deviation : deviations) {
			double coefficient = random.nextGaussian() * scale / divisor;
			for (int axis = 0; axis < dimensions; axis++) {
				offset[axis] += coefficient * deviation[axis];
			}
		}
		double length = 0;
		for (double value : offset) {
			length = Math.hypot(length, value);
		}
		double factor = length > maximumRadius ? maximumRadius / length : 1;
		for (int axis = 0; axis < dimensions; axis++) {
			result[axis] += offset[axis] * factor;
		}
		return result;
	}

	/** Rejects invalid geometry before covariance or sampling arithmetic. */
	private void validate(double[] vector) {
		if (vector.length != dimensions) {
			throw new IllegalArgumentException("Empirical sampling dimensions differ.");
		}
		for (double value : vector) {
			if (!Double.isFinite(value)) {
				throw new IllegalArgumentException("Empirical sampling coordinates must be finite.");
			}
		}
	}
}
