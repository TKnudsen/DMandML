package test.com.github.TKnudsen.DMandML.model.weighting.attributes;

import com.github.TKnudsen.DMandML.model.weighting.attributes.AttributeWeightsInitialization;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.List;

import com.github.TKnudsen.ComplexDataObject.data.features.FeatureType;
import com.github.TKnudsen.ComplexDataObject.data.features.mixedData.MixedDataFeature;
import com.github.TKnudsen.ComplexDataObject.data.features.mixedData.MixedDataFeatureVector;

/**
 * <p>
 * Standalone regression suite; run main without additional test dependencies.
 * </p>
 *
 * @version 1.0
 * @since 2026
 */
public final class AttributeWeightsInitializationTest {
	private static final AttributeWeightsInitialization INITIALIZER = new AttributeWeightsInitialization();
	private static int checks;

	public static void main(String[] args) {
		FeatureType[] mixed = { FeatureType.DOUBLE, FeatureType.STRING, FeatureType.DOUBLE, FeatureType.BOOLEAN };
		List<MixedDataFeatureVector> data = rows(mixed, new Object[] { 1.0, "a", 2.0, true },
				new Object[] { 2.0, "a", 4.0, false }, new Object[] { 3.0, "b", 6.0, true });
		expect(INITIALIZER.initializeWeights(data), 0.25, 2.0 / 3, 1.0, 2.0 / 3);
		// Result column indices and values must survive mixed-type input and row
		// permutation.
		Collections.reverse(data);
		expect(INITIALIZER.initializeWeights(data), 0.25, 2.0 / 3, 1.0, 2.0 / 3);
		expect(INITIALIZER.initializeWeights(
				rows(new FeatureType[] { FeatureType.STRING, FeatureType.BOOLEAN }, new Object[] { "a", true },
						new Object[] { "b", false }, new Object[] { "c", true }, new Object[] { "d", false })),
				1.0, 2.0 / 3);
		expect(INITIALIZER.initializeWeights(
				rows(mixed, new Object[] { 7.0, "same", -2.0, true }, new Object[] { 7.0, "same", -2.0, true })), 0, 0,
				0, 0);
		expect(INITIALIZER.initializeWeights(rows(mixed, new Object[] { 7.0, "single", -2.0, false })), 0, 0, 0, 0);
		expect(INITIALIZER.initializeWeights(rows(mixed, new Object[] { null, null, Double.NaN, null },
				new Object[] { Double.POSITIVE_INFINITY, null, Double.NEGATIVE_INFINITY, null })), 0, 0, 0, 0);
		expect(INITIALIZER.initializeWeights(
				rows(new FeatureType[] { FeatureType.DOUBLE, FeatureType.STRING }, new Object[] { null, null },
						new Object[] { 1.0, "a" }, new Object[] { 3.0, "b" }, new Object[] { Double.NaN, null })),
				1, 1);
		// These raw sample variances overflow; their ratio is still representable.
		expect(INITIALIZER.initializeWeights(rows(new FeatureType[] { FeatureType.DOUBLE, FeatureType.DOUBLE },
				new Object[] { -Double.MAX_VALUE, -Double.MAX_VALUE / 2 },
				new Object[] { Double.MAX_VALUE, Double.MAX_VALUE / 2 })), 1, 0.25);
		// These raw sample variances underflow, but are both nonzero mathematically.
		expect(INITIALIZER.initializeWeights(rows(new FeatureType[] { FeatureType.DOUBLE, FeatureType.DOUBLE },
				new Object[] { -1e-300, -2e-300 }, new Object[] { 1e-300, 2e-300 })), 0.25, 1);
		expect(INITIALIZER.initializeWeights(rows(new FeatureType[] { FeatureType.DOUBLE, FeatureType.DOUBLE },
				new Object[] { 1e15, 0.0 }, new Object[] { 1e15 + 1, 1.0 }, new Object[] { 1e15 + 2, 2.0 })), 1, 1);
		expect(INITIALIZER.initializeWeights(List.of()));
		expect(INITIALIZER.initializeWeights(rows(new FeatureType[0], new Object[0], new Object[0])));
		reject(() -> INITIALIZER.initializeWeights(null));
		reject(() -> INITIALIZER.initializeWeights(Arrays.asList((MixedDataFeatureVector) null)));
		reject(() -> INITIALIZER.initializeWeights(List.of(data.get(0),
				new MixedDataFeatureVector(List.of(new MixedDataFeature("c0", 1.0, FeatureType.DOUBLE))))));
		reject(() -> INITIALIZER
				.initializeWeights(rows(new FeatureType[] { FeatureType.DOUBLE }, new Object[] { "wrong" })));
		reject(() -> INITIALIZER
				.initializeWeights(rows(new FeatureType[] { FeatureType.BOOLEAN }, new Object[] { "true" })));
		reject(() -> INITIALIZER.initializeWeights(
				List.of(new MixedDataFeatureVector(List.of(new MixedDataFeature("a", 1.0, FeatureType.DOUBLE))),
						new MixedDataFeatureVector(List.of(new MixedDataFeature("b", 2.0, FeatureType.DOUBLE))))));
		reject(() -> INITIALIZER.initializeWeights(
				List.of(new MixedDataFeatureVector(List.of(new MixedDataFeature("a", 1.0, FeatureType.DOUBLE))),
						new MixedDataFeatureVector(List.of(new MixedDataFeature("a", "x", FeatureType.STRING))))));
		List<Double> result = INITIALIZER.initializeWeights(data);
		result.set(0, 0.0);
		expect(INITIALIZER.initializeWeights(data), 0.25, 2.0 / 3, 1.0, 2.0 / 3);
		if (!data.get(0).getFeature(0).getFeatureValue().equals(3.0))
			throw new AssertionError("Input was modified");
		System.out.println("AttributeWeightsInitialization: " + checks + " regression checks passed.");
	}

	private static List<MixedDataFeatureVector> rows(FeatureType[] types, Object[]... values) {
		List<MixedDataFeatureVector> result = new ArrayList<>();
		for (Object[] row : values) {
			List<MixedDataFeature> features = new ArrayList<>();
			for (int i = 0; i < types.length; i++)
				features.add(new MixedDataFeature("c" + i, row[i], types[i]));
			result.add(new MixedDataFeatureVector(features));
		}
		return result;
	}

	private static void expect(List<Double> actual, double... expected) {
		if (actual.size() != expected.length)
			throw new AssertionError("Unexpected column count: " + actual);
		for (int i = 0; i < expected.length; i++)
			if (!Double.isFinite(actual.get(i)) || Math.abs(actual.get(i) - expected[i]) > 1e-12)
				throw new AssertionError("Column " + i + ": expected " + expected[i] + ", got " + actual.get(i));
		checks++;
	}

	private static void reject(Runnable action) {
		try {
			action.run();
		} catch (IllegalArgumentException expected) {
			checks++;
			return;
		}
		throw new AssertionError("Malformed input was accepted");
	}
}
