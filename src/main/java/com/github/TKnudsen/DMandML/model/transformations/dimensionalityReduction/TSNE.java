package com.github.TKnudsen.DMandML.model.transformations.dimensionalityReduction;

import java.util.LinkedHashMap;
import java.util.List;

import org.apache.commons.math3.stat.descriptive.DescriptiveStatistics;

import com.github.TKnudsen.ComplexDataObject.data.features.numericalData.NumericalFeatureVector;
import com.github.TKnudsen.ComplexDataObject.data.features.numericalData.NumericalFeatureVectors;
import com.github.TKnudsen.ComplexDataObject.model.transformations.dimensionalityReduction.DimensionalityReduction;
import com.github.TKnudsen.ComplexDataObject.model.transformations.dimensionalityReduction.DimensionalityReductions;
import de.javagl.tsne.Tsne;

/**
 * <p>
 * Computes t-SNE embeddings using the Barnes-Hut implementation from
 * {@code de.javagl.tsne}. Input columns are centered and, by default, scaled by
 * their sample standard deviations before fitting. Scaling can be disabled to
 * preserve the input distance geometry. The backend's default fixed random seed
 * makes repeated fits reproducible. Output vectors retain input item metadata.
 * </p>
 *
 * @version 2.0
 * @since 2016
 */
public class TSNE extends DimensionalityReduction<NumericalFeatureVector> {

	/**
	 * Model parameters
	 */
	private double perplexity = 20.0;

	/**
	 * 
	 */
	private int iterationsMax = 200;

	private boolean standardizeInput = true;


	public TSNE(List<NumericalFeatureVector> featureVectors, int outputDimensionality) {
		this(featureVectors, outputDimensionality, 20.0, 200);
	}

	public TSNE(List<NumericalFeatureVector> featureVectors, int outputDimensionality, double perplexity,
			int interationsMax) {
		this.featureVectors = featureVectors;
		this.outputDimensionality = outputDimensionality;
		this.perplexity = perplexity;
		this.iterationsMax = interationsMax;
	}

	@Override
	public void calculateDimensionalityReduction() {
		if (featureVectors == null)
			throw new NullPointerException("TSNE: feature vectors null");

		mapping = new LinkedHashMap<>();

		if (featureVectors.size() == 0)
			return;

		// assess input dimensionality
		int dimensionality = 0;
		NumericalFeatureVector numericalFeatureVector = featureVectors.get(0);
		dimensionality = numericalFeatureVector.getDimensions();

		// convert to matrix (not a distance matrix!)
		double[][] inputAsDoubleMatrix = new double[featureVectors.size()][dimensionality];
		for (int r = 0; r < featureVectors.size(); r++)
			for (int c = 0; c < dimensionality; c++)
				inputAsDoubleMatrix[r][c] = featureVectors.get(r).get(c);
		inputAsDoubleMatrix = prepareInput(inputAsDoubleMatrix);

		Tsne tsne = new Tsne();
		tsne.setOutputDims(outputDimensionality);
		tsne.setInitialDims(dimensionality);
		tsne.setPerplexity(perplexity);
		tsne.setMaxIterations(iterationsMax);
		tsne.setTheta(0.5);
		double[][] outputAsDoubleMatrix = tsne.run(inputAsDoubleMatrix);

		// convert to low-dim FeatureVectors
		for (int i = 0; i < outputAsDoubleMatrix.length; i++) {
			NumericalFeatureVector inputFeatureVector = featureVectors.get(i);

			NumericalFeatureVector outputFeatureVector = NumericalFeatureVectors.createNumericalFeatureVector(
					outputAsDoubleMatrix[i], inputFeatureVector.getName(), inputFeatureVector.getDescription());

			DimensionalityReductions.synchronizeFeatureVectorMetadata(inputFeatureVector, outputFeatureVector);

			mapping.put(featureVectors.get(i), outputFeatureVector);
		}
	}

	/** Centers columns and optionally standardizes them without changing input items. */
	private double[][] prepareInput(double[][] input) {
		boolean hasVariation = false;
		for (int column = 0; column < input[0].length; column++) {
			DescriptiveStatistics statistics = new DescriptiveStatistics();
			for (double[] row : input) {
				if (!Double.isFinite(row[column]))
					throw new IllegalArgumentException("TSNE requires finite input values");
				statistics.addValue(row[column]);
			}
			double mean = statistics.getMean();
			double deviation = statistics.getStandardDeviation();
			if (!Double.isFinite(mean) || !Double.isFinite(deviation))
				throw new IllegalArgumentException("TSNE input cannot be standardized to finite values");
			hasVariation |= deviation > 0.0;
			for (double[] row : input)
				row[column] = (row[column] - mean) / (standardizeInput && deviation > 0.0 ? deviation : 1.0);
		}
		if (!hasVariation)
			throw new IllegalArgumentException("TSNE requires at least one varying input feature");
		return input;
	}

	/**
	 * @return whether input columns are scaled to unit sample standard deviation; true by default
	 */
	public boolean isStandardizeInput() {
		return standardizeInput;
	}

	/**
	 * Controls per-column scaling. Disabling it preserves relative feature scales
	 * and Euclidean distances; centering still protects the backend from offsets.
	 * Changing this setting invalidates the fitted mapping.
	 *
	 * @param standardizeInput whether to scale input columns to unit sample standard deviation
	 */
	public void setStandardizeInput(boolean standardizeInput) {
		if (this.standardizeInput == standardizeInput)
			return;
		this.standardizeInput = standardizeInput;
		mapping = null;
	}

	public double getPerplexity() {
		return perplexity;
	}

	public void setPerplexity(double perplexity) {
		this.perplexity = perplexity;

		mapping = null;
	}

	public int getIterationsMax() {
		return iterationsMax;
	}

	public void setIterationsMax(int interationsMax) {
		this.iterationsMax = interationsMax;

		mapping = null;
	}

}
