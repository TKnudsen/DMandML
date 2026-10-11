package com.github.TKnudsen.DMandML.model.weighting.attributes;

import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Map.Entry;
import java.util.logging.Level;
import java.util.logging.Logger;

import com.github.TKnudsen.ComplexDataObject.data.features.mixedData.MixedDataFeatureVector;

/**
 * Learns attribute weights from similarities in [0,1], using distance = 1 -
 * similarity.
 */
public class PairwiseFeatureVectorSimilarityUpdate implements IAttributeWeightsUpdate {
	private static final Logger LOG = Logger.getLogger(PairwiseFeatureVectorSimilarityUpdate.class.getName());

	// Similarity conversion

	@Override
	public double[] updateWeights(List<MixedDataFeatureVector> featureVectors,
			Map<Entry<MixedDataFeatureVector, MixedDataFeatureVector>, Double> similarities) {
		if (similarities == null)
			throw new IllegalArgumentException("Feedback must not be null.");
		LOG.log(Level.FINE, "PairwiseFeatureVectorSimilarityUpdate: converting {0} similarity pairs",
				similarities.size());
		Map<Entry<MixedDataFeatureVector, MixedDataFeatureVector>, Double> distances = new LinkedHashMap<>();
		for (var observation : similarities.entrySet()) {
			Double similarity = observation.getValue();
			if (similarity == null || (!Double.isNaN(similarity)
					&& (!Double.isFinite(similarity) || similarity < 0 || similarity > 1)))
				throw new IllegalArgumentException("Similarities must lie in [0,1], or be NaN for missing feedback.");
			distances.put(observation.getKey(), 1.0 - similarity);
		}
		return new PairwiseFeatureVectorDistanceUpdate().updateWeights(featureVectors, distances);
	}
}
