package com.github.TKnudsen.DMandML.model.weighting.attributes;

import java.util.logging.Level;
import java.util.logging.Logger;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;

import com.github.TKnudsen.ComplexDataObject.data.features.FeatureType;
import com.github.TKnudsen.ComplexDataObject.data.features.mixedData.MixedDataFeature;
import com.github.TKnudsen.ComplexDataObject.data.features.mixedData.MixedDataFeatureVector;

/**
 * <p>
 * Initializes column weights using relative sample variance or Simpson
 * diversity. Missing/non-finite values are ignored; constant or undersampled
 * columns get zero. Rows must match in column count, names, types, and
 * declared value types. Empty input yields an empty mutable list; input
 * vectors remain unchanged.
 *
 * Concept: Bernard et al., "User-Based Visual-Interactive Similarity
 * Definition for Mixed Data Objects - Concept and First Implementation", WSCG
 * 2014, pp. 329-338.
 * </p>
 *
 * @version 1.0
 * @since 2026
 */
public class AttributeWeightsInitialization implements IAttributeWeightsInitialization {
	private static final Logger LOG = Logger.getLogger(AttributeWeightsInitialization.class.getName());


	@Override
	public List<Double> initializeWeights(List<MixedDataFeatureVector> featureVectors) {
		validateRows(featureVectors);
		LOG.log(Level.FINE, "AttributeWeightsInitialization: initializing weights for {0} rows", featureVectors.size());
		List<Double> weights = new ArrayList<>();
		if (featureVectors.isEmpty())
			return weights;

		int columns = featureVectors.get(0).sizeOfFeatures();
		double[] logVariances = new double[columns];
		Arrays.fill(logVariances, Double.NEGATIVE_INFINITY);
		double largest = Double.NEGATIVE_INFINITY;
		for (int column = 0; column < columns; column++) {
			boolean numerical = featureVectors.get(0).getFeature(column).getFeatureType() == FeatureType.DOUBLE;
			weights.add(numerical ? 0.0 : categoricalDiversity(featureVectors, column));
			if (numerical) {
				logVariances[column] = logSampleVariance(featureVectors, column);
				largest = Math.max(largest, logVariances[column]);
			}
		}
		for (int column = 0; column < columns; column++)
			if (logVariances[column] != Double.NEGATIVE_INFINITY)
				weights.set(column, Math.exp(logVariances[column] - largest));
		return weights;
	}

	private static void validateRows(List<MixedDataFeatureVector> rows) {
		if (rows == null || (!rows.isEmpty() && rows.get(0) == null))
			throw new IllegalArgumentException("Feature vectors and rows must not be null.");
		if (rows.isEmpty())
			return;
		MixedDataFeatureVector first = rows.get(0);
		for (int row = 0; row < rows.size(); row++) {
			MixedDataFeatureVector vector = rows.get(row);
			if (vector == null || vector.sizeOfFeatures() != first.sizeOfFeatures())
				throw new IllegalArgumentException("Incompatible column count at row " + row + ".");
			for (int column = 0; column < first.sizeOfFeatures(); column++) {
				MixedDataFeature feature = vector.getFeature(column), expected = first.getFeature(column);
				if (feature == null || expected == null || feature.getFeatureType() == null
						|| feature.getFeatureType() != expected.getFeatureType()
						|| !Objects.equals(feature.getFeatureName(), expected.getFeatureName()))
					throw new IllegalArgumentException(
							"Incompatible feature at row " + row + ", column " + column + ".");
				Object value = feature.getFeatureValue();
				boolean valid = value == null || switch (feature.getFeatureType()) {
				case DOUBLE -> value instanceof Double;
				case STRING -> value instanceof String;
				case BOOLEAN -> value instanceof Boolean;
				};
				if (!valid)
					throw new IllegalArgumentException("Invalid value at row " + row + ", column " + column + ".");
			}
		}
	}

	/**
	 * Scaled Welford accumulation; logarithms preserve ratios of extreme variances.
	 */
	private static double logSampleVariance(List<MixedDataFeatureVector> rows, int column) {
		double[] values = rows.stream().map(row -> (Double) row.getFeature(column).getFeatureValue())
				.filter(value -> value != null && Double.isFinite(value)).mapToDouble(Double::doubleValue).toArray();
		double scale = Arrays.stream(values).map(Math::abs).max().orElse(0.0);
		if (values.length < 2 || scale == 0.0)
			return Double.NEGATIVE_INFINITY;
		int count = 0;
		double origin = values[0], mean = 0.0, squaredDeviations = 0.0;
		for (double value : values) {
			double difference = value - origin;
			double offset = Double.isFinite(difference) ? difference / scale : value / scale - origin / scale;
			double delta = offset - mean;
			mean += delta / ++count;
			squaredDeviations += delta * (offset - mean);
		}
		return squaredDeviations <= 0.0 ? Double.NEGATIVE_INFINITY
				: 2.0 * Math.log(scale) + Math.log(squaredDeviations) - Math.log(count - 1.0);
	}

	/**
	 * Probability of different values in two draws without replacement.
	 */
	private static double categoricalDiversity(List<MixedDataFeatureVector> rows, int column) {
		Map<Object, Integer> frequencies = new HashMap<>();
		int count = 0;
		for (MixedDataFeatureVector row : rows) {
			Object value = row.getFeature(column).getFeatureValue();
			if (value != null) {
				frequencies.merge(value, 1, Integer::sum);
				count++;
			}
		}
		if (count < 2)
			return 0.0;
		double unlikePairs = 0.0;
		for (int frequency : frequencies.values())
			unlikePairs += (double) frequency * (count - frequency);
		return unlikePairs / ((double) count * (count - 1));
	}

}
