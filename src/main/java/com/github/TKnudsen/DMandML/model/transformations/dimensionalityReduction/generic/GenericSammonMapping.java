package com.github.TKnudsen.DMandML.model.transformations.dimensionalityReduction.generic;

import java.util.ArrayList;
import java.util.List;
import java.util.Objects;
import java.util.Random;
import java.util.function.ToDoubleBiFunction;

/**
 * Native Sammon mapping for arbitrary objects and dissimilarity functions.
 *
 * <p>Minimizes normalized Sammon stress using full-batch gradient descent and
 * backtracking. Input dissimilarities are evaluated once per unordered pair
 * and stored in a packed upper triangle. Coordinates use Euclidean geometry.
 * Zero dissimilarities are supported through a scale-relative denominator
 * regularization; this is a regularized extension of classical Sammon stress.
 *
 * <p>Reference: J. W. Sammon, Jr. (1969), "A Nonlinear Mapping for Data
 * Structure Analysis", IEEE Transactions on Computers 18(5), 401-409.
 * See also Smile's Apache-2.0-licensed Sammon mapping implementation as an
 * independent open-source point of comparison; no Smile code is used here.
 *
 * <p>Not thread-safe. Input dissimilarities must be nonnegative and finite.
 * Symmetry is assumed because each unordered pair is evaluated only once.
 *
 * @param <T> input object type
 * @version 1.0
 * @since 2026
 */
public final class GenericSammonMapping<T> {
	private final List<T> items;
	private final ToDoubleBiFunction<? super T, ? super T> distance;
	private final int dimensions, maxIterations;
	private final long seed;
	private double relativeRegularization = 1e-3;
	private double relativeMinimumDistance = 0.0;
	private double tolerance = 1e-8;
	private boolean printout;
	private double stress = Double.NaN;
	private int iterations;
	private boolean converged;

	public GenericSammonMapping(List<? extends T> items,
			ToDoubleBiFunction<? super T, ? super T> distance, int dimensions) {
		this(items, distance, dimensions, 300, 42L);
	}

	public GenericSammonMapping(List<? extends T> items,
			ToDoubleBiFunction<? super T, ? super T> distance,
			int dimensions, int maxIterations, long seed) {
		Objects.requireNonNull(items, "items");
		this.distance = Objects.requireNonNull(distance, "distance");
		if (items.isEmpty()) throw new IllegalArgumentException("items must not be empty");
		if (dimensions < 1) throw new IllegalArgumentException("dimensions must be positive");
		if (maxIterations < 1) throw new IllegalArgumentException("maxIterations must be positive");
		this.items = new ArrayList<T>(items);
		for (T item : this.items) Objects.requireNonNull(item, "null item");
		this.dimensions = dimensions;
		this.maxIterations = maxIterations;
		this.seed = seed;
	}

	/** Denominator floor relative to mean strictly positive input dissimilarity. */
	public void setRelativeRegularization(double value) {
		if (!Double.isFinite(value) || value <= 0.0)
			throw new IllegalArgumentException("relativeRegularization must be finite and > 0");
		relativeRegularization = value;
	}

	/**
	 * Optional floor for zero dissimilarities, relative to the mean positive
	 * distance. Default 0 retains a target distance of zero for duplicates.
	 * A positive value replaces only exact zero dissimilarities in the target.
	 */
	public void setRelativeMinimumDistance(double value) {
		if (!Double.isFinite(value) || value < 0.0)
			throw new IllegalArgumentException("relativeMinimumDistance must be finite and >= 0");
		relativeMinimumDistance = value;
	}

	public void setTolerance(double value) {
		if (!Double.isFinite(value) || value <= 0.0)
			throw new IllegalArgumentException("tolerance must be finite and > 0");
		tolerance = value;
	}

	public void setPrintout(boolean value) { printout = value; }
	public boolean isPrintout() { return printout; }
	public double getStress() { return stress; }
	public int getIterations() { return iterations; }
	public boolean isConverged() { return converged; }

	/** Recomputes from scratch; returns an independent N-by-d coordinate array. */
	public double[][] compute() {
		stress = Double.NaN;
		iterations = 0;
		converged = false;
		final int n = items.size();
		final double[][] y = new double[n][dimensions];
		if (n == 1) { stress = 0; converged = true; return y; }
		final long pairCount = (long) n * (n - 1) / 2;
		if (pairCount > Integer.MAX_VALUE - 8L)
			throw new IllegalArgumentException("Packed distance cache exceeds Java array limit: " + pairCount);
		final double[] input = new double[(int) pairCount];
		double mean = 0;
		long positive = 0;
		for (int i = 0, at = 0; i < n; i++) {
			for (int j = i + 1; j < n; j++, at++) {
				double d = distance.applyAsDouble(items.get(i), items.get(j));
				if (!Double.isFinite(d) || d < 0)
					throw new IllegalArgumentException("Invalid dissimilarity for pair (" + i + ", " + j + "): " + d);
				input[at] = d;
				if (d > 0) {
					positive++;
					// Running mean avoids overflow from summing many large distances.
					mean += (d - mean) / positive;
				}
			}
		}
		if (positive == 0) { stress = 0; converged = true; return y; }
		if (!Double.isFinite(mean) || mean <= 0)
			throw new IllegalArgumentException("Cannot determine a finite positive distance scale");

		// Dimensionless optimization: mean positive dissimilarity is 1.
		for (int p = 0; p < input.length; p++) input[p] /= mean;
		final double epsilon = relativeRegularization;
		final double minTarget = relativeMinimumDistance;
		double normalizer = 0;
		for (double d : input) normalizer += d == 0 ? minTarget : d;
		if (!(normalizer > 0) || !Double.isFinite(normalizer)) {
			// A positive dissimilarity was observed, so this should be impossible
			// for ordinary finite inputs unless the sum overflows.
			throw new IllegalArgumentException("Invalid stress normalization");
		}
		final Random random = new Random(seed);
		for (int i = 0; i < n; i++)
			for (int k = 0; k < dimensions; k++)
				y[i][k] = (random.nextDouble() - 0.5) / Math.sqrt(dimensions);
		center(y);
		double current = evaluate(input, y, epsilon, minTarget, normalizer, null);
		double[][] gradient = new double[n][dimensions];
		double[][] candidate = new double[n][dimensions];
		double step = 1.0;
		for (int iter = 0; iter < maxIterations; iter++) {
			evaluate(input, y, epsilon, minTarget, normalizer, gradient);
			double g2 = 0;
			for (double[] row : gradient)
				for (double v : row) g2 += v * v;
			if (!Double.isFinite(g2)) throw new ArithmeticException("Non-finite Sammon gradient");
			if (g2 <= tolerance * tolerance) { converged = true; break; }
			boolean accepted = false;
			double trial = Math.min(step, 100.0);
			double next = current;
			for (int bt = 0; bt < 40; bt++) {
				for (int i = 0; i < n; i++)
					for (int k = 0; k < dimensions; k++)
						candidate[i][k] = y[i][k] - trial * gradient[i][k];
				next = evaluate(input, candidate, epsilon, minTarget, normalizer, null);
				if (Double.isFinite(next) && next <= current - 1e-4 * trial * g2) {
					accepted = true;
					break;
				}
				trial *= 0.5;
			}
			if (!accepted) {
				// No numerically meaningful decrease found; report non-convergence.
				break;
			}
			double improvement = current - next;
			for (int i = 0; i < n; i++)
				System.arraycopy(candidate[i], 0, y[i], 0, dimensions);
			current = next;
			iterations++;
			step = Math.min(trial * 1.5, 100.0);
			if (printout && (iterations % 25 == 0 || iterations == 1))
				System.out.println("Sammon iteration " + iterations + ", stress=" + current);
			if (improvement <= tolerance * Math.max(1.0, current)) {
				converged = true;
				break;
			}
		}
		center(y);
		for (double[] row : y)
			for (int k = 0; k < row.length; k++) row[k] *= mean;
		stress = current;
		return y;
	}

	/** Computes normalized objective and, if supplied, its full gradient. */
	private static double evaluate(double[] input, double[][] y, double epsilon,
			double minTarget, double normalizer, double[][] gradient) {
		final int n = y.length, dims = y[0].length;
		if (gradient != null)
			for (double[] row : gradient) java.util.Arrays.fill(row, 0);
		double loss = 0;
		int at = 0;
		for (int i = 0; i < n; i++) {
			for (int j = i + 1; j < n; j++, at++) {
				double d = input[at];
				double target = d == 0 ? minTarget : d;
				double weight = 1.0 / Math.max(target, epsilon);
				double r2 = 0;
				for (int k = 0; k < dims; k++) {
					double delta = y[i][k] - y[j][k];
					r2 += delta * delta;
				}
				double r = Math.sqrt(r2);
				double error = r - target;
				loss += weight * error * error;
				if (gradient != null && r > 0) {
					double factor = 2.0 * weight * error / (r * normalizer);
					for (int k = 0; k < dims; k++) {
						double v = factor * (y[i][k] - y[j][k]);
						gradient[i][k] += v;
						gradient[j][k] -= v;
					}
				}
			}
		}
		return loss / normalizer;
	}

	private static void center(double[][] y) {
		int n = y.length;
		for (int k = 0; k < y[0].length; k++) {
			double mean = 0;
			for (double[] row : y) mean += row[k] / n;
			for (double[] row : y) row[k] -= mean;
		}
	}
}
