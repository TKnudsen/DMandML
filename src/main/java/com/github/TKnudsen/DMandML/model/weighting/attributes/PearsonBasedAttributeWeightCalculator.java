package com.github.TKnudsen.DMandML.model.weighting.attributes;

import java.util.logging.Level;
import java.util.logging.Logger;

import java.util.List;
import java.util.Objects;

import com.github.TKnudsen.ComplexDataObject.data.features.FeatureType;
import com.github.TKnudsen.ComplexDataObject.data.features.mixedData.MixedDataFeature;
import com.github.TKnudsen.ComplexDataObject.data.features.mixedData.MixedDataFeatureVector;

/**
 * <p>
 * Learns nonnegative Pearson weights from attribute differences and feedback
 * distances.
 * </p>
 *
 * @version 1.0
 * @since 2017
 */
public class PearsonBasedAttributeWeightCalculator {
	private static final Logger LOG = Logger.getLogger(PearsonBasedAttributeWeightCalculator.class.getName());


	/**
	 * Uses the matrix's upper triangle; NaN denotes missing feedback. Undefined
	 * correlations yield zero.
	 */
	public double[] computeWeights(List<MixedDataFeatureVector> featureVectors,
			List<MixedDataFeatureVector> feedbackInstances, double[][] feedbackDistances) {
		MixedDataFeatureVector schema = validateRows(featureVectors, null);
		validateRows(feedbackInstances, schema);
		int n = feedbackInstances.size();
		if (feedbackDistances == null || feedbackDistances.length != n)
			throw new IllegalArgumentException("Feedback matrix must match the instance count.");
		double distanceScale = 0.0;
		for (int i = 0; i < n; i++) {
			if (feedbackDistances[i] == null || feedbackDistances[i].length != n)
				throw new IllegalArgumentException("Feedback matrix must be square.");
			for (int j = i + 1; j < n; j++) {
				double distance = feedbackDistances[i][j];
				if (!Double.isNaN(distance) && (!Double.isFinite(distance) || distance < 0))
					throw new IllegalArgumentException("Feedback distances must be nonnegative and finite, or NaN.");
				if (Double.isFinite(distance))
					distanceScale = Math.max(distanceScale, distance);
			}
		}
		if (schema == null && n != 0)
			throw new IllegalArgumentException("Feedback requires a dataset schema.");
		double[] weights = new double[schema == null ? 0 : schema.sizeOfFeatures()];
		for (int column = 0; column < weights.length; column++) {
			boolean numerical = schema.getFeature(column).getFeatureType() == FeatureType.DOUBLE;
			double scale = 0.0;
			if (numerical)
				for (MixedDataFeatureVector vector : feedbackInstances) {
					Double value = (Double) vector.getFeature(column).getFeatureValue();
					if (value != null && Double.isFinite(value))
						scale = Math.max(scale, Math.abs(value));
				}
			if (scale == 0)
				scale = 1.0;
			int count = 0;
			double meanX = 0, meanY = 0, sumX = 0, sumY = 0, covariance = 0;
			for (int i = 0; i < n; i++)
				for (int j = i + 1; j < n; j++) {
					Object a = feedbackInstances.get(i).getFeature(column).getFeatureValue();
					Object b = feedbackInstances.get(j).getFeature(column).getFeatureValue();
					double distance = feedbackDistances[i][j];
					if (!Double.isFinite(distance) || a == null || b == null)
						continue;
					double difference;
					if (numerical) {
						double x = (Double) a, y = (Double) b;
						if (!Double.isFinite(x) || !Double.isFinite(y))
							continue;
						double delta = x - y;
						difference = Math.abs(Double.isFinite(delta) ? delta / scale : x / scale - y / scale);
					} else
						difference = a.equals(b) ? 0.0 : 1.0;
					double x = distanceScale == 0 ? 0 : distance / distanceScale;
					double dx = x - meanX, dy = difference - meanY;
					meanX += dx / ++count;
					meanY += dy / count;
					sumX += dx * (x - meanX);
					sumY += dy * (difference - meanY);
					covariance += dx * (difference - meanY);
				}
			if (count >= 2 && sumX > 0 && sumY > 0)
				weights[column] = Math.max(0, Math.min(1, covariance / Math.sqrt(sumX) / Math.sqrt(sumY)));
		}
		LOG.log(Level.FINE, "PearsonBasedAttributeWeightCalculator: calculated {0} weights from {1} feedback instances",
				new Object[] { weights.length, n });
		return weights;
	}

	static MixedDataFeatureVector validateRows(List<MixedDataFeatureVector> rows, MixedDataFeatureVector schema) {
		if (rows == null)
			throw new IllegalArgumentException("Feature vectors must not be null.");
		for (MixedDataFeatureVector vector : rows) {
			if (vector == null)
				throw new IllegalArgumentException("Rows must not be null.");
			if (schema == null)
				schema = vector;
			if (vector.sizeOfFeatures() != schema.sizeOfFeatures())
				throw new IllegalArgumentException("Rows must have matching column counts.");
			for (int i = 0; i < vector.sizeOfFeatures(); i++) {
				MixedDataFeature feature = vector.getFeature(i), expected = schema.getFeature(i);
				if (feature == null || expected == null || feature.getFeatureType() == null
						|| feature.getFeatureType() != expected.getFeatureType()
						|| !Objects.equals(feature.getFeatureName(), expected.getFeatureName()))
					throw new IllegalArgumentException("Rows must have matching column names and types.");
				Object value = feature.getFeatureValue();
				if (value != null && !switch (feature.getFeatureType()) {
				case DOUBLE -> value instanceof Double;
				case STRING -> value instanceof String;
				case BOOLEAN -> value instanceof Boolean;
				})
					throw new IllegalArgumentException("Value must match its declared feature type.");
			}
		}
		return schema;
	}
}
