package test.com.github.TKnudsen.DMandML.model.weighting.attributes;

import com.github.TKnudsen.DMandML.model.weighting.attributes.AttributeWeightsInitialization;
import com.github.TKnudsen.DMandML.model.weighting.attributes.PearsonBasedAttributeWeightCalculator;
import com.github.TKnudsen.DMandML.model.weighting.attributes.PairwiseFeatureVectorDistanceUpdate;
import com.github.TKnudsen.DMandML.model.weighting.attributes.PairwiseFeatureVectorSimilarityUpdate;
import com.github.TKnudsen.DMandML.model.weighting.attributes.SimilarityController;

import java.util.AbstractMap.SimpleImmutableEntry;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Map.Entry;

import com.github.TKnudsen.ComplexDataObject.data.features.FeatureType;
import com.github.TKnudsen.ComplexDataObject.data.features.mixedData.MixedDataFeature;
import com.github.TKnudsen.ComplexDataObject.data.features.mixedData.MixedDataFeatureVector;

/**
 * <p>
 * Standalone analytical regression checks for feedback learning and controller
 * orchestration.
 * </p>
 *
 * @version 1.0
 * @since 2026
 */
public final class AttributeWeightsFeedbackTest {
	private static int checks;
	private static final FeatureType[] MIXED = { FeatureType.DOUBLE, FeatureType.STRING, FeatureType.BOOLEAN,
			FeatureType.DOUBLE };

	public static void main(String[] args) {
		var calculator = new PearsonBasedAttributeWeightCalculator();
		var data = rows(MIXED, new Object[] { 0.0, "a", true, 7.0 }, new Object[] { 1.0, "b", false, 7.0 },
				new Object[] { 3.0, "b", false, 7.0 });
		double[][] distances = { { 0, 1, 3 }, { 1, 0, 2 }, { 3, 2, 0 } };
		// Attribute differences [1,3,2] perfectly track feedback. Binary differences
		// [1,1,0] are uncorrelated.
		expect(calculator.computeWeights(data, data, distances), 1, 0, 0, 0);
		expect(calculator.computeWeights(data, data, new double[][] { { 0, 3, 1 }, { 3, 0, 2 }, { 1, 2, 0 } }), 0, 0, 0,
				0);
		expect(calculator.computeWeights(data, data, new double[][] { { 0, 1, 1 }, { 1, 0, 1 }, { 1, 1, 0 } }), 0, 0, 0,
				0);
		expect(calculator.computeWeights(data, data.subList(0, 2), new double[][] { { 0, 1 }, { 1, 0 } }), 0, 0, 0, 0);
		var pairs = feedback(data, 1, 3, 2);
		expect(new PairwiseFeatureVectorDistanceUpdate().updateWeights(data, pairs), 1, 0, 0, 0);
		var reversed = new LinkedHashMap<Entry<MixedDataFeatureVector, MixedDataFeatureVector>, Double>();
		new ArrayList<>(pairs.entrySet()).reversed()
				.forEach(e -> reversed.put(pair(e.getKey().getValue(), e.getKey().getKey()), e.getValue()));
		expect(new PairwiseFeatureVectorDistanceUpdate().updateWeights(data, reversed), 1, 0, 0, 0);
		expect(new PairwiseFeatureVectorDistanceUpdate().updateWeights(data, Map.of()), 0, 0, 0, 0);
		var similarities = feedback(data, 2.0 / 3, 0, 1.0 / 3);
		expect(new PairwiseFeatureVectorSimilarityUpdate().updateWeights(data, similarities), 1, 0, 0, 0);
		var categorical = rows(new FeatureType[] { FeatureType.STRING, FeatureType.BOOLEAN },
				new Object[] { "a", true }, new Object[] { "b", false }, new Object[] { "b", false });
		expect(new PairwiseFeatureVectorDistanceUpdate().updateWeights(categorical, feedback(categorical, 1, 1, 0)), 1,
				1);
		var missing = rows(new FeatureType[] { FeatureType.DOUBLE }, new Object[] { null }, new Object[] { 0.0 },
				new Object[] { 1.0 }, new Object[] { 3.0 });
		double[][] sparse = { { 0, 9, 9, 9 }, { 9, 0, 1, 3 }, { 9, 1, 0, 2 }, { 9, 3, 2, 0 } };
		expect(calculator.computeWeights(missing, missing, sparse), 1);
		for (double magnitude : new double[] { 1e-300, 1e300 }) {
			var extremes = rows(new FeatureType[] { FeatureType.DOUBLE }, new Object[] { -magnitude },
					new Object[] { 0.0 }, new Object[] { magnitude });
			expect(calculator.computeWeights(extremes, extremes, new double[][] { { 0, magnitude, 2 * magnitude },
					{ magnitude, 0, magnitude }, { 2 * magnitude, magnitude, 0 } }), 1);
		}
		var overflowDifferences = rows(new FeatureType[] { FeatureType.DOUBLE }, new Object[] { -Double.MAX_VALUE },
				new Object[] { 0.0 }, new Object[] { Double.MAX_VALUE });
		expect(calculator.computeWeights(overflowDifferences, overflowDifferences,
				new double[][] { { 0, 1, 2 }, { 1, 0, 1 }, { 2, 1, 0 } }), 1);
		reject(() -> calculator.computeWeights(data, data, new double[2][2]));
		reject(() -> calculator.computeWeights(data, data, new double[][] { { 0 }, { 0 }, { 0 } }));
		reject(() -> new PairwiseFeatureVectorDistanceUpdate().updateWeights(data, feedback(data, -1, 3, 2)));
		reject(() -> new PairwiseFeatureVectorSimilarityUpdate().updateWeights(data, feedback(data, 1.1, 0, 0)));
		var conflict = feedback(data, 1, 3, 2);
		conflict.put(pair(data.get(1), data.get(0)), 2.0);
		reject(() -> new PairwiseFeatureVectorDistanceUpdate().updateWeights(data, conflict));
		reject(() -> new PairwiseFeatureVectorDistanceUpdate().updateWeights(data,
				Map.of(pair(data.get(0), data.get(0)), 1.0)));
		reject(() -> new PairwiseFeatureVectorDistanceUpdate().updateWeights(data, null));
		reject(() -> calculator.computeWeights(data,
				rows(new FeatureType[] { FeatureType.STRING }, new Object[] { "x" }), new double[1][1]));

		var controller = new SimilarityController(data, new AttributeWeightsInitialization(),
				new PairwiseFeatureVectorDistanceUpdate(), List.of());
		check(controller.initializeWeights(), "Initialization strategy was not used");
		expectMap(controller.getWeightAssignments(), 1, 2.0 / 3, 2.0 / 3, 0);
		check(controller.getDistanceMatrix().getDistance(data.get(0), data.get(0)) == 0, "Diagonal must be zero");
		// Three available type weights blend Euclidean=1, Jaccard=1, Goodall1=1.
		close(controller.getDistanceMatrix().getDistance(data.get(0), data.get(1)), 1);
		check(controller.update(pairs), "Feedback strategy was not used");
		expectMap(controller.getWeightAssignments(), 1, 0, 0, 0);
		close(controller.getDistanceMatrix().getDistance(data.get(0), data.get(2)), 3);
		finiteProjection(controller.getDataProjection(), 3);
		var projection = controller.getDataProjection();
		projection.get(0)[0] = Double.NaN;
		finiteProjection(controller.getDataProjection(), 3);
		var assignments = controller.getWeightAssignments();
		assignments.put("c0", 999.0);
		expectMap(controller.getWeightAssignments(), 1, 0, 0, 0);
		var before = controller.getDistanceMatrix();
		controller.setAttributeWeightUpdate((vectors, feedback) -> new double[] { 1 });
		reject(() -> controller.update(pairs));
		check(controller.getDistanceMatrix() == before, "Invalid result replaced distance matrix");
		controller.setAttributeWeightUpdate((vectors, feedback) -> new double[] { Double.NaN, 0, 0, 0 });
		reject(() -> controller.update(pairs));
		expectMap(controller.getWeightAssignments(), 1, 0, 0, 0);
		controller.setAttributeWeightInitialization(vectors -> List.of());
		reject(controller::initializeWeights);
		check(controller.getDistanceMatrix() == before, "Invalid initialization replaced distance matrix");
		var uninitialized = new SimilarityController(data);
		check(!uninitialized.initializeWeights() && !uninitialized.update(pairs), "Absent strategies must be no-ops");
		try {
			uninitialized.getDataProjection();
			throw new AssertionError("Projection before weights was accepted");
		} catch (IllegalStateException expected) {
			checks++;
		}
		uninitialized.setAttributeWeightUpdate(new PairwiseFeatureVectorDistanceUpdate());
		check(uninitialized.update(pairs), "Update before initialization must work");
		close(uninitialized.getDistanceMatrix().getDistance(data.get(0), data.get(2)), 3);
		check(uninitialized.getAttributeWeightUpdate() != null, "Strategy accessor lost update");
		controller.setAttributeWeightInitialization(new AttributeWeightsInitialization());
		check(controller.getAttributeWeightInitialization() != null && controller.getFeatureVectors().size() == 3,
				"Accessors lost state");
		controller.setAttributeWeightUpdate((vectors, feedback) -> new double[4]);
		controller.update(pairs);
		close(controller.getDistanceMatrix().getDistance(data.get(0), data.get(2)), 0);
		controller.getDataProjection().values().forEach(p -> {
			close(p[0], 0);
			close(p[1], 0);
		});
		check(controller.getDistanceMatrix() != before, "Updated weights must refresh the matrix");
		for (var emptyOrSingleton : List.of(List.<MixedDataFeatureVector>of(), data.subList(0, 1))) {
			var small = new SimilarityController(emptyOrSingleton, new AttributeWeightsInitialization(), null,
					List.of());
			small.initializeWeights();
			finiteProjection(small.getDataProjection(), emptyOrSingleton.size());
		}
		var booleans = rows(new FeatureType[] { FeatureType.BOOLEAN, FeatureType.BOOLEAN },
				new Object[] { true, false }, new Object[] { true, true });
		var boolController = new SimilarityController(booleans,
				vectors -> vectors.get(0).sizeOfFeatures() == 0 ? List.of() : List.of(2.0, 1.0), null, List.of());
		boolController.initializeWeights();
		close(boolController.getDistanceMatrix().getDistance(booleans.get(0), booleans.get(1)), 1.0 / 3);
		var strings = rows(new FeatureType[] { FeatureType.STRING }, new Object[] { "common" },
				new Object[] { "common" }, new Object[] { "common" }, new Object[] { "rare" }, new Object[] { "rare" });
		var stringController = new SimilarityController(strings,
				vectors -> vectors.get(0).sizeOfFeatures() == 0 ? List.of() : List.of(1.0), null, List.of());
		stringController.initializeWeights();
		close(stringController.getDistanceMatrix().getDistance(strings.get(0), strings.get(1)), 0.4);
		close(stringController.getDistanceMatrix().getDistance(strings.get(3), strings.get(4)), 0.1);
		close(stringController.getDistanceMatrix().getDistance(strings.get(0), strings.get(3)), 1);
		var missingController = new SimilarityController(missing, new AttributeWeightsInitialization(), null,
				List.of());
		missingController.initializeWeights();
		close(missingController.getDistanceMatrix().getDistance(missing.get(0), missing.get(1)), 0);
		boolean[] processed = { false };
		var processedController = new SimilarityController(data, null, null, List.of(
				new com.github.TKnudsen.ComplexDataObject.model.processors.features.mixedData.IMixedDataFeatureVectorProcessor() {
					public void process(List<MixedDataFeatureVector> vectors) {
						processed[0] = true;
					}

					public void process(
							com.github.TKnudsen.ComplexDataObject.data.features.mixedData.MixedDataFeatureContainer container) {
						processed[0] = true;
					}

					public com.github.TKnudsen.ComplexDataObject.model.processors.complexDataObject.DataProcessingCategory getPreprocessingCategory() {
						return null;
					}
				}));
		check(processed[0] && processedController.getFeatureVectors().size() == 3, "Preprocessor was not run");
		reject(() -> new SimilarityController(Arrays.asList(data.get(0), null)));
		reject(() -> new SimilarityController(List.of(data.get(0), data.get(0))));
		System.out.println("AttributeWeightsFeedback: " + checks + " regression checks passed.");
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

	private static Entry<MixedDataFeatureVector, MixedDataFeatureVector> pair(MixedDataFeatureVector a,
			MixedDataFeatureVector b) {
		return new SimpleImmutableEntry<>(a, b);
	}

	private static Map<Entry<MixedDataFeatureVector, MixedDataFeatureVector>, Double> feedback(
			List<MixedDataFeatureVector> rows, double ab, double ac, double bc) {
		var result = new LinkedHashMap<Entry<MixedDataFeatureVector, MixedDataFeatureVector>, Double>();
		result.put(pair(rows.get(0), rows.get(1)), ab);
		result.put(pair(rows.get(0), rows.get(2)), ac);
		result.put(pair(rows.get(1), rows.get(2)), bc);
		return result;
	}

	private static void expect(double[] actual, double... expected) {
		check(actual.length == expected.length, "Unexpected column count");
		for (int i = 0; i < actual.length; i++)
			close(actual[i], expected[i]);
	}

	private static void expectMap(Map<String, Double> actual, double... expected) {
		check(actual.size() == expected.length, "Unexpected assignment count");
		for (int i = 0; i < expected.length; i++)
			close(actual.get("c" + i), expected[i]);
	}

	private static void finiteProjection(Map<Integer, double[]> positions, int count) {
		check(positions.size() == count, "Unexpected projection size");
		for (int i = 0; i < count; i++) {
			double[] p = positions.get(i);
			check(p != null && p.length == 2 && Double.isFinite(p[0]) && Double.isFinite(p[1]),
					"Non-finite projection");
		}
	}

	private static void close(double actual, double expected) {
		check(Double.isFinite(actual) && Math.abs(actual - expected) < 1e-12,
				"Expected " + expected + ", got " + actual);
	}

	private static void check(boolean condition, String message) {
		if (!condition)
			throw new AssertionError(message);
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
