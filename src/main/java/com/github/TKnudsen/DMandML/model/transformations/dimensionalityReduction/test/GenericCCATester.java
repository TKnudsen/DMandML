package com.github.TKnudsen.DMandML.model.transformations.dimensionalityReduction.test;

import java.util.Arrays;
import java.util.Collections;
import java.util.List;

import com.github.TKnudsen.DMandML.model.transformations.dimensionalityReduction.generic.GenericCCA;

/** Run with java -ea ...GenericCCATester */
public class GenericCCATester {
	private static void check(boolean value, String message) {
		if (!value) throw new AssertionError(message);
	}

	public static void main(String[] args) {
		List<Double> x = Arrays.asList(0., 1., 2., 3., 4.);
		GenericCCA<Double> cca = new GenericCCA<>(x, (a, b) -> Math.abs(a - b), 2, 100, 20, 42);
		double[][] y = cca.compute();
		for (double[] row : y)
			for (double v : row)
				if (!Double.isFinite(v))
					throw new AssertionError();
		if (!Arrays.deepEquals(y, cca.compute()))
			throw new AssertionError("not deterministic");
		if (new GenericCCA<>(Collections.singletonList(1.), (a, b) -> 0., 2).compute().length != 1)
			throw new AssertionError();

		checkGeometryRecovery();

		System.out.println("GenericCCA tests passed");
	}

	/**
	 * Embeds simple, well-separated 1D geometry and checks the output distances
	 * are proportional to the input distances -- not just finite/deterministic,
	 * but actually a faithful (scaled) reconstruction of the input geometry.
	 */
	private static void checkGeometryRecovery() {
		List<Double> x = Arrays.asList(0., 1., 2., 3., 4.);
		GenericCCA<Double> cca = new GenericCCA<>(x, (a, b) -> Math.abs(a - b), 2, 300, 30, 42);
		double[][] y = cca.compute();

		int n = x.size();
		double[] input = new double[n * (n - 1) / 2];
		double[] output = new double[input.length];
		for (int i = 0, at = 0; i < n; i++)
			for (int j = i + 1; j < n; j++, at++) {
				input[at] = Math.abs(x.get(i) - x.get(j));
				double dx = y[i][0] - y[j][0];
				double dy = y[i][1] - y[j][1];
				output[at] = Math.sqrt(dx * dx + dy * dy);
			}

		// Least-squares scale factor minimizing sum((input - scale * output)^2).
		double num = 0, denom = 0;
		for (int p = 0; p < input.length; p++) {
			num += input[p] * output[p];
			denom += output[p] * output[p];
		}
		check(denom > 0, "Output distances must not all be zero for well-separated input");
		double scale = num / denom;

		double residual = 0, reference = 0;
		for (int p = 0; p < input.length; p++) {
			double diff = input[p] - scale * output[p];
			residual += diff * diff;
			reference += input[p] * input[p];
		}
		double normalizedError = residual / reference;
		check(normalizedError < 0.05,
				"Simple 1D geometry should be recovered (up to scale) reasonably well: " + normalizedError);
	}
}
