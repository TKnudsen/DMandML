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
import com.github.TKnudsen.DMandML.model.transformations.dimensionalityReduction.generic.GenericSammonMapping;

/**
 * Feature-vector adapter for {@link GenericSammonMapping}, a native, regularized
 * Sammon mapping implementation, applied to feature vector objects.
 *
 * <p>Reference: J. W. Sammon, Jr. (1969), "A Nonlinear Mapping for Data
 * Structure Analysis", IEEE Transactions on Computers 18(5), 401-409.
 * See also Smile's Apache-2.0-licensed Sammon mapping implementation as an
 * independent open-source point of comparison; no Smile code is used here.
 *
 * @version 1.0
 * @since 2026
 */
public class SammonMapping<X extends AbstractFeatureVector<?, ?>> extends DimensionalityReduction<X> {
	private final int maxIterations;
	private final long seed;
	private double relativeRegularization = 1e-3;
	private double relativeMinimumDistance;
	private double tolerance = 1e-8;
	private boolean printout;
	private double[][] output;
	private double stress = Double.NaN;
	private int iterations;
	private boolean converged;

	public SammonMapping(List<? extends X> featureVectors,
			ToDoubleBiFunction<? super X, ? super X> distanceMeasure, int outputDimensionality) {
		this(featureVectors, distanceMeasure, outputDimensionality, 300, 42L);
	}

	public SammonMapping(List<? extends X> featureVectors,
			ToDoubleBiFunction<? super X, ? super X> distanceMeasure,
			int outputDimensionality, int maxIterations, long seed) {
		this.featureVectors = Objects.requireNonNull(featureVectors, "featureVectors");
		this.distanceMeasure = Objects.requireNonNull(distanceMeasure, "distanceMeasure");
		this.outputDimensionality = outputDimensionality;
		this.maxIterations = maxIterations;
		this.seed = seed;
	}

	public void setRelativeRegularization(double value) {
		if (!Double.isFinite(value) || value <= 0)
			throw new IllegalArgumentException("relativeRegularization must be finite and > 0");
		relativeRegularization = value;
	}

	public void setRelativeMinimumDistance(double value) {
		if (!Double.isFinite(value) || value < 0)
			throw new IllegalArgumentException("relativeMinimumDistance must be finite and >= 0");
		relativeMinimumDistance = value;
	}

	public void setTolerance(double value) {
		if (!Double.isFinite(value) || value <= 0)
			throw new IllegalArgumentException("tolerance must be finite and > 0");
		tolerance = value;
	}

	public void setPrintout(boolean value) { printout = value; }
	public boolean isPrintout() { return printout; }
	public double getStress() { return stress; }
	public int getIterations() { return iterations; }
	public boolean isConverged() { return converged; }

	@Override
	public void calculateDimensionalityReduction() {
		GenericSammonMapping<X> model = new GenericSammonMapping<X>(featureVectors,
				distanceMeasure, outputDimensionality, maxIterations, seed);
		model.setRelativeRegularization(relativeRegularization);
		model.setRelativeMinimumDistance(relativeMinimumDistance);
		model.setTolerance(tolerance);
		model.setPrintout(printout);
		double[][] result = model.compute();
		output = result;
		stress = model.getStress();
		iterations = model.getIterations();
		converged = model.isConverged();
		mapping = null;
	}

	@Override
	public Map<X, NumericalFeatureVector> getMapping() {
		if (output == null) throw new IllegalStateException("Calculate dimensionality reduction first");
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
		if (output == null) throw new IllegalStateException("Calculate dimensionality reduction first");
		return Arrays.stream(output).map(double[]::clone).toArray(double[][]::new);
	}
}
