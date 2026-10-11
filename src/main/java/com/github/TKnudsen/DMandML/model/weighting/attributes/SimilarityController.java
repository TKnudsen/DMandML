package com.github.TKnudsen.DMandML.model.weighting.attributes;

import java.util.logging.Level;
import java.util.logging.Logger;

import java.util.ArrayList;
import java.util.EnumMap;
import java.util.HashMap;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Map.Entry;

import com.github.TKnudsen.ComplexDataObject.data.distanceMatrix.DistanceMatrixBlockedParallel;
import com.github.TKnudsen.ComplexDataObject.data.distanceMatrix.IDistanceMatrix;
import com.github.TKnudsen.ComplexDataObject.data.features.FeatureType;
import com.github.TKnudsen.ComplexDataObject.data.features.mixedData.MixedDataFeature;
import com.github.TKnudsen.ComplexDataObject.data.features.mixedData.MixedDataFeatureVector;
import com.github.TKnudsen.ComplexDataObject.model.processors.features.mixedData.IMixedDataFeatureVectorProcessor;
import com.github.TKnudsen.DMandML.model.transformations.dimensionalityReduction.MDS;

/**
 * <p>
 * Coordinates attribute weighting, mixed-data distances, and a cached 2D MDS
 * projection. Missing observations are skipped. Zero-weight datasets have zero
 * distances/projections. Strategies may be absent; update can precede
 * initialization. Reinitialize after editing rows.
 *
 * Concept: Bernard et al., "User-Based Visual-Interactive Similarity
 * Definition for Mixed Data Objects - Concept and First Implementation", WSCG
 * 2014, pp. 329-338.
 * </p>
 *
 * @version 1.0
 * @since 2026
 */
public class SimilarityController  {
	private static final Logger LOG = Logger.getLogger(SimilarityController.class.getName());

	private final List<MixedDataFeatureVector> featureVectors;
	private IAttributeWeightsInitialization attributeWeightInitialization;
	private IAttributeWeightsUpdate attributeWeightUpdate;
	private final Map<FeatureType, List<MixedDataFeatureVector>> featureVectorsByType = new EnumMap<>(
			FeatureType.class);
	private Map<FeatureType, List<Double>> weights = new EnumMap<>(FeatureType.class);
	private List<Map<String, Double>> pSquares;
	private IDistanceMatrix<MixedDataFeatureVector> distanceMatrix;
	private Map<Integer, double[]> dataProjection;
	private final Map<String, Double> weightAssignments = new LinkedHashMap<>();

	public SimilarityController(List<MixedDataFeatureVector> featureVectors) {
		this(featureVectors, null, null, List.of());
	}

	public SimilarityController(List<MixedDataFeatureVector> featureVectors,
			IAttributeWeightsInitialization attributeWeightInitialization,
			IAttributeWeightsUpdate attributeWeightUpdate, List<IMixedDataFeatureVectorProcessor> preprocessors) {
		try {
			if (featureVectors == null || preprocessors == null || preprocessors.stream().anyMatch(p -> p == null))
				throw new IllegalArgumentException("Dataset and preprocessors must not be null.");
			for (var processor : preprocessors)
				processor.process(featureVectors);
			PearsonBasedAttributeWeightCalculator.validateRows(featureVectors, null);
			if (new HashSet<>(featureVectors).size() != featureVectors.size())
				throw new IllegalArgumentException("Dataset instances must be distinct.");
			this.featureVectors = List.copyOf(featureVectors);
			this.attributeWeightInitialization = attributeWeightInitialization;
			this.attributeWeightUpdate = attributeWeightUpdate;
			groupFeatureVectorsByType();
		} catch (RuntimeException e) {
			LOG.log(Level.WARNING, "SimilarityController: failed to construct controller", e);
			throw e;
		}
	}

	private void groupFeatureVectorsByType() {
		PearsonBasedAttributeWeightCalculator.validateRows(featureVectors, null);
		if (!featureVectors.isEmpty()) {
			var names = new HashSet<String>();
			for (var feature : featureVectors.get(0).getVectorRepresentation())
				if (feature.getFeatureName() == null || !names.add(feature.getFeatureName()))
					throw new IllegalArgumentException("Attribute names must be non-null and unique.");
		}
		for (FeatureType type : FeatureType.values()) {
			List<MixedDataFeatureVector> rows = new ArrayList<>();
			for (var vector : featureVectors)
				rows.add(namedCopy(vector, vector.getVectorRepresentation().stream()
						.filter(feature -> feature.getFeatureType() == type).map(MixedDataFeature::clone).toList()));
			featureVectorsByType.put(type, rows);
		}
		pSquares = null;
	}

	private static MixedDataFeatureVector namedCopy(MixedDataFeatureVector source, List<MixedDataFeature> features) {
		var copy = new MixedDataFeatureVector(new ArrayList<>(features));
		copy.setName(source.getName());
		copy.setDescription(source.getDescription());
		return copy;
	}

	public boolean initializeWeights() {
		try {
			if (attributeWeightInitialization == null)
				return false;
			LOG.fine("SimilarityController: initializing attribute weights");
			groupFeatureVectorsByType();
			var next = new EnumMap<FeatureType, List<Double>>(FeatureType.class);
			for (FeatureType type : FeatureType.values())
				next.put(type, attributeWeightInitialization.initializeWeights(featureVectorsByType.get(type)));
			installWeights(next);
			return true;
		} catch (RuntimeException e) {
			LOG.log(Level.WARNING, "SimilarityController: failed to initialize attribute weights", e);
			throw e;
		}
	}

	public boolean update(Map<Entry<MixedDataFeatureVector, MixedDataFeatureVector>, Double> distances) {
		try {
			if (attributeWeightUpdate == null)
				return false;
			LOG.fine("SimilarityController: applying attribute weight feedback");
			double[] updated = attributeWeightUpdate.updateWeights(featureVectors, distances);
			int columns = featureVectors.isEmpty() ? 0 : featureVectors.get(0).sizeOfFeatures();
			if (updated == null || updated.length != columns)
				throw new IllegalArgumentException("Update must return one weight per column.");
			groupFeatureVectorsByType();
			var next = new EnumMap<FeatureType, List<Double>>(FeatureType.class);
			for (FeatureType type : FeatureType.values())
				next.put(type, new ArrayList<>());
			for (int i = 0; i < columns; i++)
				next.get(featureVectors.get(0).getFeature(i).getFeatureType()).add(updated[i]);
			installWeights(next);
			return true;
		} catch (RuntimeException e) {
			LOG.log(Level.WARNING, "SimilarityController: failed to apply attribute weight feedback", e);
			throw e;
		}
	}

	private void installWeights(Map<FeatureType, List<Double>> next) {
		var validated = new EnumMap<FeatureType, List<Double>>(FeatureType.class);
		double total = 0;
		for (FeatureType type : FeatureType.values()) {
			List<Double> values = next.get(type);
			int count = featureVectors.isEmpty() ? 0 : featureVectorsByType.get(type).get(0).sizeOfFeatures();
			if (values == null || values.size() != count)
				throw new IllegalArgumentException("Strategy must return one weight per column.");
			for (Double weight : values) {
				if (weight == null || !Double.isFinite(weight) || weight < 0)
					throw new IllegalArgumentException("Weights must be finite and nonnegative.");
				total += weight;
			}
			validated.put(type, List.copyOf(values));
		}
		if (!Double.isFinite(total))
			throw new IllegalArgumentException("Weight sum exceeds the finite range.");
		var previous = weights;
		weights = validated;
		try {
			rebuildDistanceMatrix();
		} catch (RuntimeException failure) {
			weights = previous;
			throw failure;
		}
	}

	private void rebuildDistanceMatrix() {
		LOG.log(Level.FINE, "SimilarityController: rebuilding distance matrix for {0} rows", featureVectors.size());
		getPSquares(); // Complete frequency tables before parallel distance evaluation.
		var next = new DistanceMatrixBlockedParallel<MixedDataFeatureVector>(featureVectors,
				(a, b) -> a == b ? 0.0 : mixedDistance(a, b));
		for (double[] row : next.getDistanceMatrix())
			for (double value : row)
				if (!Double.isFinite(value) || value < 0)
					throw new IllegalArgumentException("Weighted distances exceed the finite range.");
		distanceMatrix = next;
		dataProjection = null;
		updateWeightAssignments();
	}

	/**
	 * Euclidean, Jaccard, and Goodall1 contributions, blended by available type
	 * weights.
	 */
	private double mixedDistance(MixedDataFeatureVector a, MixedDataFeatureVector b) {
		var indices = new EnumMap<FeatureType, Integer>(FeatureType.class);
		for (FeatureType type : FeatureType.values())
			indices.put(type, 0);
		double numeric = 0, numericWeight = 0, union = 0, xor = 0, booleanWeight = 0, categorical = 0,
				categoricalWeight = 0;
		for (int column = 0; column < a.sizeOfFeatures(); column++) {
			FeatureType type = a.getFeature(column).getFeatureType();
			int index = indices.get(type);
			indices.put(type, index + 1);
			double weight = weights.get(type).get(index);
			Object x = a.getFeature(column).getFeatureValue(), y = b.getFeature(column).getFeatureValue();
			if (weight == 0 || x == null || y == null)
				continue;
			switch (type) {
			case DOUBLE -> {
				double u = (Double) x, v = (Double) y;
				if (!Double.isFinite(u) || !Double.isFinite(v))
					continue;
				numeric += weight * (u - v) * (u - v);
				numericWeight += weight;
			}
			case BOOLEAN -> {
				if ((Boolean) x || (Boolean) y)
					union += weight;
				if (!x.equals(y))
					xor += weight;
				booleanWeight += weight;
			}
			case STRING -> {
				double distance = 1.0;
				if (x.equals(y)) {
					var probabilities = getPSquares().get(index);
					double matching = probabilities.getOrDefault((String) x, 0.0);
					distance = probabilities.values().stream().filter(p -> p <= matching)
							.mapToDouble(Double::doubleValue).sum();
				}
				categorical += weight * distance;
				categoricalWeight += weight;
			}
			}
		}
		double total = numericWeight + booleanWeight + categoricalWeight;
		return total == 0 ? 0.0
				: (numericWeight * Math.sqrt(numeric) + booleanWeight * (union == 0 ? 0 : xor / union) + categorical)
						/ total;
	}

	private List<Map<String, Double>> getPSquares() {
		if (pSquares != null)
			return pSquares;
		pSquares = new ArrayList<>();
		var rows = featureVectorsByType.get(FeatureType.STRING);
		int columns = rows.isEmpty() ? 0 : rows.get(0).sizeOfFeatures();
		for (int column = 0; column < columns; column++) {
			Map<String, Integer> counts = new HashMap<>();
			int observations = 0;
			for (var vector : rows) {
				String value = (String) vector.getFeature(column).getFeatureValue();
				if (value != null) {
					counts.merge(value, 1, Integer::sum);
					observations++;
				}
			}
			Map<String, Double> probabilities = new HashMap<>();
			double denominator = (double) observations * (observations - 1);
			counts.forEach((value, count) -> probabilities.put(value,
					denominator == 0 ? 0.0 : (double) count * (count - 1) / denominator));
			pSquares.add(probabilities);
		}
		return pSquares;
	}

	private void updateWeightAssignments() {
		weightAssignments.clear();
		if (featureVectors.isEmpty())
			return;
		var indices = new EnumMap<FeatureType, Integer>(FeatureType.class);
		for (FeatureType type : FeatureType.values())
			indices.put(type, 0);
		for (var feature : featureVectors.get(0).getVectorRepresentation()) {
			FeatureType type = feature.getFeatureType();
			int index = indices.get(type);
			indices.put(type, index + 1);
			weightAssignments.put(feature.getFeatureName(), weights.get(type).get(index));
		}
	}

	public Map<Integer, double[]> getDataProjection() {
		try {
			if (dataProjection == null)
				calculateDataProjection();
			Map<Integer, double[]> copy = new LinkedHashMap<>();
			dataProjection.forEach((index, position) -> copy.put(index, position.clone()));
			return copy;
		} catch (RuntimeException e) {
			LOG.log(Level.WARNING, "SimilarityController: failed to calculate 2D projection", e);
			throw e;
		}
	}

	private void calculateDataProjection() {
		if (distanceMatrix == null)
			throw new IllegalStateException("Initialize or update weights before projecting.");
		Map<Integer, double[]> next = new LinkedHashMap<>();
		boolean zeroDistances = java.util.Arrays.stream(distanceMatrix.getDistanceMatrix())
				.flatMapToDouble(java.util.Arrays::stream).allMatch(value -> value == 0);
		if (zeroDistances) {
			for (int i = 0; i < featureVectors.size(); i++)
				next.put(i, new double[2]);
		} else {
			var mds = new MDS<MixedDataFeatureVector>(distanceMatrix, 2);
			mds.setPrintProgress(false);
			mds.setMaxIterations(25);
			mds.calculateDimensionalityReduction();
			var projected = mds.transform(featureVectors);
			for (int i = 0; i < projected.size(); i++) {
				double x = projected.get(i).getFeature(0).getFeatureValue(),
						y = projected.get(i).getFeature(1).getFeatureValue();
				if (!Double.isFinite(x) || !Double.isFinite(y))
					throw new IllegalStateException("MDS produced non-finite positions.");
				next.put(i, new double[] { x, y });
			}
		}
		dataProjection = next;
		LOG.log(Level.FINE, "SimilarityController: calculated {0} projection positions", next.size());
	}

	public IDistanceMatrix<MixedDataFeatureVector> getDistanceMatrix() {
		return distanceMatrix;
	}

	public List<MixedDataFeatureVector> getFeatureVectors() {
		return featureVectors;
	}

	public IAttributeWeightsInitialization getAttributeWeightInitialization() {
		return attributeWeightInitialization;
	}

	public void setAttributeWeightInitialization(IAttributeWeightsInitialization strategy) {
		attributeWeightInitialization = strategy;
	}

	public IAttributeWeightsUpdate getAttributeWeightUpdate() {
		return attributeWeightUpdate;
	}

	public void setAttributeWeightUpdate(IAttributeWeightsUpdate strategy) {
		attributeWeightUpdate = strategy;
	}

	public Map<String, Double> getWeightAssignments() {
		return new LinkedHashMap<>(weightAssignments);
	}
}
