package com.github.TKnudsen.DMandML.model.weighting.attributes;

import java.util.List;

import com.github.TKnudsen.ComplexDataObject.data.features.mixedData.MixedDataFeatureVector;

/**
 * <p>
 * Strategy for initial per-column weights before user feedback; mixed column
 * types are supported.
 * </p>
 *
 * @version 1.0
 * @since 2026
 */
public interface IAttributeWeightsInitialization {

	/**
	 * Returns one finite nonnegative weight per column, in input column order.
	 */
	List<Double> initializeWeights(List<MixedDataFeatureVector> featureVectors);
}
