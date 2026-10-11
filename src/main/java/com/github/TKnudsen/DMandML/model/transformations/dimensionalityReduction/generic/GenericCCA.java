package com.github.TKnudsen.DMandML.model.transformations.dimensionalityReduction.generic;

import java.util.ArrayList;
import java.util.List;
import java.util.Objects;
import java.util.Random;
import java.util.function.ToDoubleBiFunction;

/**
 * Curvilinear Component Analysis (CCA), independently implemented from the
 * distance-preservation objective described by Demartines and Herault (1997),
 * IEEE Transactions on Neural Networks 8(1), 148-154.
 *
 * <p>The implementation optimizes pairs of observations using a smooth
 * neighborhood weighting in the <em>output</em> space. For scalability it
 * samples a bounded number of pairs per epoch rather than storing an NxN
 * distance matrix. The resulting stochastic optimizer is an approximation
 * to full-pair CCA, not a reproduction of any historical Java implementation.</p>
 *
 * <p>Input distances must be finite, nonnegative, symmetric, and zero on
 * identical objects. Coordinates are Euclidean. Instances are not thread safe.</p>
 *
 * @param <X> input object type
 * @version 1.0
 * @since 2026
 */
public final class GenericCCA<X> {
	private final List<X> items;
	private final ToDoubleBiFunction<? super X, ? super X> distance;
	private final int dimensions;
	private final int epochs;
	private final int pairsPerEpoch;
	private final long seed;
	private boolean printout;

	/** Uses 200 epochs, up to 20N sampled pairs per epoch, and a fixed seed. */
	public GenericCCA(List<? extends X> items,
			ToDoubleBiFunction<? super X, ? super X> distance, int dimensions) {
		this(items, distance, dimensions, 200, 20, 42L);
	}

	/**
	 * @param epochs number of optimization epochs (positive)
	 * @param pairsPerPoint number of sampled pairs per point and epoch (positive)
	 * @param seed deterministic random seed
	 */
	public GenericCCA(List<? extends X> items,
			ToDoubleBiFunction<? super X, ? super X> distance, int dimensions,
			int epochs, int pairsPerPoint, long seed) {
		Objects.requireNonNull(items, "items");
		this.distance = Objects.requireNonNull(distance, "distance");
		if (items.isEmpty()) throw new IllegalArgumentException("items must not be empty");
		if (dimensions < 1) throw new IllegalArgumentException("dimensions must be positive");
		if (epochs < 1) throw new IllegalArgumentException("epochs must be positive");
		if (pairsPerPoint < 1) throw new IllegalArgumentException("pairsPerPoint must be positive");
		this.items = new ArrayList<X>(items);
		for (X item : this.items) Objects.requireNonNull(item, "null item");
		this.dimensions = dimensions;
		this.epochs = epochs;
		this.pairsPerEpoch = (int) Math.min((long) Integer.MAX_VALUE,
				Math.max(1L, (long) items.size() * pairsPerPoint));
		this.seed = seed;
	}

	public void setPrintout(boolean printout) { this.printout = printout; }
	public boolean isPrintout() { return printout; }

	/** Returns an N-by-d embedding; each call starts from the same seed. */
	public double[][] compute() {
		final int n = items.size();
		final double[][] y = new double[n][dimensions];
		if (n == 1) return y;
		final Random random = new Random(seed);

		// Estimate the input distance scale from bounded random pairs.
		final int samples = Math.min(10000, Math.max(100, pairsPerEpoch));
		double scaleSum = 0.0;
		int positive = 0;
		for (int s = 0; s < samples; s++) {
			int i = random.nextInt(n);
			int j = distinctIndex(random, n, i);
			double d = checkedDistance(i, j);
			if (d > 0) { scaleSum += d; positive++; }
		}
		if (positive == 0) {
			// The sample may miss rare nonzero distances; an all-zero
			// embedding is still a valid solution for an all-zero metric.
			return y;
		}
		final double scale = scaleSum / positive;
		if (!Double.isFinite(scale) || scale <= 0)
			throw new IllegalArgumentException("input distance scale is not finite");

		// Centered small random initialization in output space.
		final double init = scale / Math.sqrt(dimensions);
		for (int i = 0; i < n; i++)
			for (int k = 0; k < dimensions; k++)
				y[i][k] = (random.nextDouble() - 0.5) * init;

		// CCA: minimize 1/2 sum (d_input - d_output)^2 * w(d_output, radius).
		// As in stochastic CCA, treat w as fixed during each pair update.
		// Gaussian output-space neighborhoods give smooth annealing.
		final double startRadius = 2.0 * scale;
		final double endRadius = 0.1 * scale;
		final double startRate = 0.12;
		final double endRate = 0.01;
		final double[] diff = new double[dimensions];
		for (int epoch = 0; epoch < epochs; epoch++) {
			double progress = epochs == 1 ? 0.0 : epoch / (double) (epochs - 1);
			double radius = geometric(startRadius, endRadius, progress);
			double rate = geometric(startRate, endRate, progress);
			double radiusSq = radius * radius;
			double squaredError = 0.0;
			for (int s = 0; s < pairsPerEpoch; s++) {
				int i = random.nextInt(n);
				int j = distinctIndex(random, n, i);
				double target = checkedDistance(i, j);
				double squared = 0.0;
				for (int k = 0; k < dimensions; k++) {
					diff[k] = y[i][k] - y[j][k];
					squared += diff[k] * diff[k];
				}
				double actual = Math.sqrt(squared);
				double weight = Math.exp(-0.5 * squared / radiusSq);
				squaredError += weight * (target - actual) * (target - actual);
				if (weight < 1e-12) continue;
				if (actual < 1e-12 * scale) {
					// Deterministically break coincident positions, including duplicates.
					squared = 0.0;
					for (int k = 0; k < dimensions; k++) {
						diff[k] = random.nextDouble() - 0.5;
						squared += diff[k] * diff[k];
					}
					actual = Math.sqrt(squared);
					if (actual == 0.0) { diff[0] = 1.0; actual = 1.0; }
				}
				// Equal and opposite displacement preserves the pair midpoint.
				// Limit displacement to avoid overshoot for large target distances.
				double step = rate * weight * (target - Math.sqrt(
						distanceSquared(y[i], y[j]))) * 0.5;
				step = Math.max(-0.25 * scale, Math.min(0.25 * scale, step));
				double factor = step / actual;
				for (int k = 0; k < dimensions; k++) {
					double delta = factor * diff[k];
					y[i][k] += delta;
					y[j][k] -= delta;
				}
			}
			if (printout && (epoch == 0 || (epoch + 1) % 25 == 0 || epoch == epochs - 1))
				System.out.printf("CCA epoch %d/%d, sampled weighted error %.6g%n",
						epoch + 1, epochs, squaredError / pairsPerEpoch);
		}
		return y;
	}

	private double checkedDistance(int i, int j) {
		double value = distance.applyAsDouble(items.get(i), items.get(j));
		if (!Double.isFinite(value) || value < 0.0)
			throw new IllegalArgumentException("invalid input distance for pair (" + i + ", " + j + "): " + value);
		return value;
	}

	private static int distinctIndex(Random random, int n, int i) {
		int j = random.nextInt(n - 1);
		return j >= i ? j + 1 : j;
	}

	private static double geometric(double start, double end, double progress) {
		return start * Math.pow(end / start, progress);
	}

	private static double distanceSquared(double[] a, double[] b) {
		double sum = 0.0;
		for (int k = 0; k < a.length; k++) {
			double d = a[k] - b[k];
			sum += d * d;
		}
		return sum;
	}
}
