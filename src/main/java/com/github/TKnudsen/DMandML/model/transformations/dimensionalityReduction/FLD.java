package com.github.TKnudsen.DMandML.model.transformations.dimensionalityReduction;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Map;

import com.github.TKnudsen.ComplexDataObject.data.features.numericalData.NumericalFeatureVector;
import com.github.TKnudsen.ComplexDataObject.model.processors.complexDataObject.DataTransformationCategory;
import com.github.TKnudsen.ComplexDataObject.model.transformations.dimensionalityReduction.IDimensionalityReduction;

/**
 * <p>
 * Stores the Fisher linear discriminant projection computed by {@link FLDs}
 * using the Smile library. This result object retains the fitted-item mapping,
 * not the Smile model. It retrieves fitted coordinates but cannot project new
 * items or recalculate the projection after the input changes.
 * </p>
 */
public class FLD implements IDimensionalityReduction<NumericalFeatureVector, NumericalFeatureVector> {
	private final int outputDimensionality;
	private final Map<NumericalFeatureVector, NumericalFeatureVector> highToLow;

	FLD(int outputDimensionality, Map<NumericalFeatureVector, NumericalFeatureVector> highToLow) {
		this.outputDimensionality = outputDimensionality;
		this.highToLow = highToLow;
	}

	/**
	 * Looks up an item in the mapping computed by the factory.
	 *
	 * @param numericalFeatureVector item to look up
	 * @return a one-element list containing its fitted coordinates, or a null entry if no mapping exists
	 */
	@Override
	public List<NumericalFeatureVector> transform(NumericalFeatureVector numericalFeatureVector) {
		return transform(Collections.singletonList(numericalFeatureVector));
	}

	/**
	 * Retrieves stored coordinates in input order. Missing keys produce null
	 * entries at their original positions; this method does not fit or interpolate.
	 *
	 * @param numericalFeatureVectors items to look up
	 * @return one entry per input item, including null for items absent from the mapping
	 */
	@Override
	public List<NumericalFeatureVector> transform(List<NumericalFeatureVector> numericalFeatureVectors) {

		List<NumericalFeatureVector> result = new ArrayList<NumericalFeatureVector>();
		for (NumericalFeatureVector high : numericalFeatureVectors) {
			result.add(highToLow.get(high));
		}
		return result;
	}

	@Override
	public DataTransformationCategory getDataTransformationCategory() {
		return DataTransformationCategory.DIMENSION_REDUCTION;
	}

	@Override
	public int getOutputDimensionality() {
		return outputDimensionality;
	}

	@Override
	public Map<NumericalFeatureVector, NumericalFeatureVector> getMapping() {
		return Collections.unmodifiableMap(highToLow);
	}

	/**
	 * Keeps the mapping already computed by {@link FLDs#compute(List, String, int)}.
	 * This result object does not retain the training model for recalculation.
	 */
	@Override
	public void calculateDimensionalityReduction() {
		// The factory supplies a completed mapping; no additional calculation is required.
	}

}
