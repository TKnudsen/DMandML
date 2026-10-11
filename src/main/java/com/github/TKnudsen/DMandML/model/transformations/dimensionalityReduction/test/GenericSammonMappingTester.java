package com.github.TKnudsen.DMandML.model.transformations.dimensionalityReduction.test;

import java.util.Arrays;
import java.util.List;
import java.util.concurrent.atomic.AtomicInteger;

import com.github.TKnudsen.DMandML.model.transformations.dimensionalityReduction.generic.GenericSammonMapping;

/** Run with java -ea ...GenericSammonMappingTester */
public final class GenericSammonMappingTester {
	private static void check(boolean value, String message) {
		if (!value) throw new AssertionError(message);
	}
	public static void main(String[] args) {
		List<Double> data = Arrays.asList(0.0, 0.0, 1.0, 2.0, 3.0);
		AtomicInteger calls = new AtomicInteger();
		GenericSammonMapping<Double> model = new GenericSammonMapping<>(data,
				(a, b) -> { calls.incrementAndGet(); return Math.abs(a - b); }, 2, 500, 7L);
		double[][] a = model.compute();
		check(calls.get() == 10, "Distances must be evaluated once per unordered pair");
		check(Double.isFinite(model.getStress()), "Stress must be finite");
		for (double[] row : a) for (double v : row) check(Double.isFinite(v), "Coordinates must be finite");
		double[][] b = model.compute();
		for (int i = 0; i < a.length; i++)
			check(Arrays.equals(a[i], b[i]), "Fixed seed must be reproducible");
		check(model.getStress() < 0.1, "Simple 1D geometry should fit reasonably well: " + model.getStress());
		GenericSammonMapping<Double> zeros = new GenericSammonMapping<>(Arrays.asList(1.0, 1.0, 1.0),
				(x, y) -> 0.0, 2);
		double[][] z = zeros.compute();
		check(zeros.getStress() == 0.0, "All-zero distances must have zero stress");
		for (double[] row : z) for (double v : row) check(v == 0.0, "All-zero input must coincide");
		GenericSammonMapping<Double> floor = new GenericSammonMapping<>(data,
				(x, y) -> Math.abs(x - y), 2);
		floor.setRelativeMinimumDistance(0.01);
		floor.compute();
		check(Double.isFinite(floor.getStress()), "Optional floor must be supported");
		System.out.println("GenericSammonMapping tests passed; final stress=" + model.getStress());
	}
}
