package com.github.TKnudsen.DMandML.model.sampling;

import java.util.Objects;
import java.util.random.RandomGenerator;

/**
 * <p>
 * Draws independent points uniformly in the volume of a Euclidean ball.
 * Gaussian directions are isotropic; the radial distribution accounts for the
 * dimensionality. The caller owns random state and can stream samples without
 * retaining a high-dimensional point collection.
 * </p>
 *
 * @version 1.0
 * @since 2026
 */
public final class EuclideanBallSampling {

	/** Utility class. */
	private EuclideanBallSampling() {
	}

	/**
	 * Creates one sample without modifying the supplied center.
	 *
	 * @param center
	 *            finite coordinates in at least one dimension
	 * @param radius
	 *            finite, nonnegative radius
	 * @param random
	 *            caller-owned random generator
	 * @return independent coordinates; a zero radius returns a copy of the center
	 * @throws IllegalArgumentException
	 *             for invalid geometry
	 */
	public static double[] draw(double[] center, double radius, RandomGenerator random) {
		Objects.requireNonNull(random);
		if (center.length == 0 || !Double.isFinite(radius) || radius < 0) {
			throw new IllegalArgumentException("A ball requires dimensions and a finite nonnegative radius.");
		}
		double[] result = center.clone();
		for (double coordinate : center) {
			if (!Double.isFinite(coordinate)) {
				throw new IllegalArgumentException("Ball coordinates must be finite.");
			}
		}
		if (radius == 0) {
			return result;
		}
		double length = 0;
		while (length == 0) {
			for (int axis = 0; axis < result.length; axis++) {
				result[axis] = random.nextGaussian();
				length = Math.hypot(length, result[axis]);
			}
		}
		double fraction = Math.exp(Math.log1p(-random.nextDouble()) / result.length);
		for (int axis = 0; axis < result.length; axis++) {
			result[axis] = center[axis] + radius * fraction * (result[axis] / length);
		}
		return result;
	}
}
