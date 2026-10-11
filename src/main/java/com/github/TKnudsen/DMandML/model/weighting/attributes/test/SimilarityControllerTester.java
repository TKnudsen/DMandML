package com.github.TKnudsen.DMandML.model.weighting.attributes.test;

import java.util.logging.Level;
import java.util.logging.Logger;

import java.util.AbstractMap.SimpleImmutableEntry;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Random;

import com.github.TKnudsen.ComplexDataObject.data.features.FeatureType;
import com.github.TKnudsen.ComplexDataObject.data.features.mixedData.MixedDataFeature;
import com.github.TKnudsen.ComplexDataObject.data.features.mixedData.MixedDataFeatureVector;
import com.github.TKnudsen.DMandML.model.weighting.attributes.AttributeWeightsInitialization;
import com.github.TKnudsen.DMandML.model.weighting.attributes.PairwiseFeatureVectorDistanceUpdate;
import com.github.TKnudsen.DMandML.model.weighting.attributes.SimilarityController;

/**
 * <p>
 * Executable example of initialization, feedback, and 2D projection.
 * </p>
 *
 * @version 1.0
 * @since 2026
 */
public final class SimilarityControllerTester {
	private static final Logger LOG = Logger.getLogger(SimilarityControllerTester.class.getName());

	public static void main(String[] args) {
		var data = syntheticMixedData(12, new Random(7));
		var controller = new SimilarityController(data, new AttributeWeightsInitialization(),
				new PairwiseFeatureVectorDistanceUpdate(), List.of());
		check(controller.initializeWeights(), "Weights were not initialized");
		check(controller.getWeightAssignments().size() == 4, "Expected four attribute weights");
		var initialMatrix = controller.getDistanceMatrix();
		check(controller.getDataProjection().size() == data.size(), "Missing initial projection points");
		Map<Map.Entry<MixedDataFeatureVector, MixedDataFeatureVector>, Double> feedback = Map.of(
				new SimpleImmutableEntry<>(data.get(0), data.get(1)), 1.0,
				new SimpleImmutableEntry<>(data.get(0), data.get(2)), 3.0,
				new SimpleImmutableEntry<>(data.get(1), data.get(2)), 2.0);
		check(controller.update(feedback), "Feedback was not applied");
		check(initialMatrix != controller.getDistanceMatrix(), "Matrix cache was not refreshed");
		var projection = controller.getDataProjection();
		check(projection.size() == data.size(), "Missing updated projection points");
		projection.values()
				.forEach(point -> check(point.length == 2 && Double.isFinite(point[0]) && Double.isFinite(point[1]),
						"Non-finite 2D position"));
		LOG.log(Level.INFO, "SimilarityControllerTester: example passed with weights {0}", controller.getWeightAssignments());
	}

	private static List<MixedDataFeatureVector> syntheticMixedData(int n, Random random) {
		List<MixedDataFeatureVector> rows = new ArrayList<>();
		for (int i = 0; i < n; i++) {
			var row = new MixedDataFeatureVector(
					List.of(new MixedDataFeature("numeric1", (double) i, FeatureType.DOUBLE),
							new MixedDataFeature("numeric2", random.nextGaussian(), FeatureType.DOUBLE),
							new MixedDataFeature("category", "group" + (i % 3), FeatureType.STRING),
							new MixedDataFeature("flag", i % 2 == 0, FeatureType.BOOLEAN)));
			row.setName("row" + i);
			rows.add(row);
		}
		return rows;
	}

	private static void check(boolean value, String message) {
		if (!value)
			throw new AssertionError(message);
	}
}
