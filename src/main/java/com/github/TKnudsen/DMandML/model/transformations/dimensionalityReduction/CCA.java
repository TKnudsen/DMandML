package com.github.TKnudsen.DMandML.model.transformations.dimensionalityReduction;

import java.util.Arrays;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.function.ToDoubleBiFunction;

import com.github.TKnudsen.ComplexDataObject.data.features.AbstractFeatureVector;
import com.github.TKnudsen.ComplexDataObject.data.features.numericalData.NumericalFeatureVector;
import com.github.TKnudsen.ComplexDataObject.data.features.numericalData.NumericalFeatureVectors;
import com.github.TKnudsen.ComplexDataObject.model.transformations.dimensionalityReduction.DimensionalityReduction;
import com.github.TKnudsen.ComplexDataObject.model.transformations.dimensionalityReduction.DimensionalityReductions;
import com.github.TKnudsen.DMandML.model.transformations.dimensionalityReduction.generic.GenericCCA;

/**
 * Feature-vector adapter for {@link GenericCCA}, an independently implemented
 * Curvilinear Component Analysis (CCA) optimizer, applied to feature vector
 * objects.
 *
 * <p>Reference: P. Demartines and J. Herault (1997), "Curvilinear Component
 * Analysis: A Self-Organizing Neural Network for Nonlinear Mapping of Data
 * Sets", IEEE Transactions on Neural Networks 8(1), 148-154.
 *
 * @version 1.0
 * @since 2026
 */
public class CCA<X extends AbstractFeatureVector<?, ?>> extends DimensionalityReduction<X> {
	private final int maxIterations;
	private final int pairsPerPoint;
	private final long seed;
	private boolean printout = false;
	private double[][] output;

	public CCA(List<? extends X> featureVectors,
			ToDoubleBiFunction<? super X, ? super X> distanceMeasure,
			int outputDimensionality) {
		this(featureVectors, distanceMeasure, outputDimensionality, 200, 20, 42L);
	}

	public CCA(List<? extends X> featureVectors,
			ToDoubleBiFunction<? super X, ? super X> distanceMeasure,
			int outputDimensionality, int maxIterations, int pairsPerPoint, long seed) {
		this.featureVectors = Objects.requireNonNull(featureVectors, "featureVectors");
		this.distanceMeasure = Objects.requireNonNull(distanceMeasure, "distanceMeasure");
		this.outputDimensionality = outputDimensionality;
		this.maxIterations = maxIterations;
		this.pairsPerPoint = pairsPerPoint;
		this.seed = seed;
	}

	@Override
	public void calculateDimensionalityReduction() {
		GenericCCA<X> model = new GenericCCA<X>(featureVectors, distanceMeasure,
				outputDimensionality, maxIterations, pairsPerPoint, seed);
		model.setPrintout(printout);
		double[][] computed = model.compute();
		output = computed;
		mapping = null;
	}

	@Override
	public Map<X, NumericalFeatureVector> getMapping() {
		if (output == null)
			throw new IllegalStateException("Calculate dimensionality reduction first");
		if (mapping == null) {
			mapping = new LinkedHashMap<X, NumericalFeatureVector>();
			for (int i = 0; i < featureVectors.size(); i++) {
				X input = featureVectors.get(i);
				NumericalFeatureVector projected = NumericalFeatureVectors.createNumericalFeatureVector(
						output[i].clone(), input.getName(), input.getDescription());
				DimensionalityReductions.synchronizeFeatureVectorMetadata(input, projected);
				mapping.put(input, projected);
			}
		}
		return mapping;
	}

	public double[][] getOutput() {
		if (output == null)
			throw new IllegalStateException("Calculate dimensionality reduction first");
		return Arrays.stream(output).map(double[]::clone).toArray(double[][]::new);
	}

	public boolean isPrintout() { return printout; }
	public void setPrintout(boolean printout) { this.printout = printout; }
}
