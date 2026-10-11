package com.github.TKnudsen.DMandML.model.weighting.attributes;

import java.util.logging.Level;
import java.util.logging.Logger;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Map.Entry;

import com.github.TKnudsen.ComplexDataObject.data.features.mixedData.MixedDataFeatureVector;

/**
 * <p>
 * Converts sparse undirected feedback into Pearson-based attribute weights.
 * </p>
 *
 * @version 1.0
 * @since 2026
 */
public class PairwiseFeatureVectorDistanceUpdate implements IAttributeWeightsUpdate {
	private static final Logger LOG = Logger.getLogger(PairwiseFeatureVectorDistanceUpdate.class.getName());


	@Override
	public double[] updateWeights(List<MixedDataFeatureVector> featureVectors,
			Map<Entry<MixedDataFeatureVector, MixedDataFeatureVector>, Double> distances) {
		if (distances == null)
			throw new IllegalArgumentException("Feedback must not be null.");
		LOG.log(Level.FINE, "PairwiseFeatureVectorDistanceUpdate: applying {0} feedback pairs", distances.size());
		Map<MixedDataFeatureVector, Integer> indices = new LinkedHashMap<>();
		for (var observation : distances.entrySet()) {
			var pair = observation.getKey();
			Double distance = observation.getValue();
			if (pair == null || pair.getKey() == null || pair.getValue() == null || distance == null)
				throw new IllegalArgumentException("Feedback pairs and values must not be null.");
			if (!Double.isNaN(distance) && (!Double.isFinite(distance) || distance < 0))
				throw new IllegalArgumentException("Distances must be nonnegative and finite, or NaN.");
			indices.computeIfAbsent(pair.getKey(), ignored -> indices.size());
			indices.computeIfAbsent(pair.getValue(), ignored -> indices.size());
		}
		List<MixedDataFeatureVector> instances = new ArrayList<>(indices.keySet());
		double[][] matrix = new double[instances.size()][instances.size()];
		for (double[] row : matrix)
			Arrays.fill(row, Double.NaN);

		for (var observation : distances.entrySet()) {
			int i = indices.get(observation.getKey().getKey()), j = indices.get(observation.getKey().getValue());
			double distance = observation.getValue();
			if (Double.isNaN(distance))
				continue;
			if (i == j && distance != 0)
				throw new IllegalArgumentException("Self-feedback distance must be zero.");
			if (!Double.isNaN(matrix[i][j]) && matrix[i][j] != distance)
				throw new IllegalArgumentException("Reversed feedback pairs must agree.");
			matrix[i][j] = matrix[j][i] = distance;
		}
		return new PearsonBasedAttributeWeightCalculator().computeWeights(featureVectors, instances, matrix);
	}
}
