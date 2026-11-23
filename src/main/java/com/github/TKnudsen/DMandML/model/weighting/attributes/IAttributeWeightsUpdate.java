package com.github.TKnudsen.DMandML.model.weighting.attributes;

import java.util.List;
import java.util.Map;
import java.util.Map.Entry;

import com.github.TKnudsen.ComplexDataObject.data.features.mixedData.MixedDataFeatureVector;

/**
 * <p>
 * Strategy for revising per-column weights from sparse pairwise distance or
 * similarity feedback.
 * </p>
 *
 * @version 1.0
 * @since 2026
 */
public interface IAttributeWeightsUpdate {

	/**
	 * Returns one finite nonnegative weight per dataset column, in input column
	 * order.
	 */
	double[] updateWeights(List<MixedDataFeatureVector> featureVectors,
			Map<Entry<MixedDataFeatureVector, MixedDataFeatureVector>, Double> distances);
}
