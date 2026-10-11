package com.github.TKnudsen.DMandML.view.layout;

import java.awt.geom.Point2D;
import java.util.ArrayList;
import java.util.IdentityHashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.function.Function;

import com.github.TKnudsen.ComplexDataObject.data.distanceMatrix.IDistanceMatrix;
import com.github.TKnudsen.ComplexDataObject.data.features.AbstractFeatureVector;
import com.github.TKnudsen.ComplexDataObject.data.features.numericalData.NumericalFeatureVector;
import com.github.TKnudsen.ComplexDataObject.model.distanceMeasure.IDistanceMeasure;
import com.github.TKnudsen.ComplexDataObject.model.transformations.dimensionalityReduction.DimensionalityReduction;
import com.github.TKnudsen.DMandML.model.transformations.dimensionalityReduction.MDS;

/**
 * Bridges ML-heavy backend tooling (any {@link DimensionalityReduction}
 * technique -- MDS, PCA, t-SNE, Sammon mapping, CCA, ...) to
 * visualization-heavy frontend components without either side depending on
 * the other: returns a plain {@code Function<X, Point2D>} -- the exact
 * contract a node-link diagram's target-position provider expects (e.g.
 * {@code com.github.TKnudsen.infoVis.view.panels.layout.NodeLinkDiagram}'s
 * constructor), with positions already normalized to {@code [0,1] x [0,1]}.
 * DMandML stays free of any view-library dependency; the consumer only needs
 * to know the standard JDK {@code Function} type.
 *
 * <p>
 * The core method ({@link #from(DimensionalityReduction, List)}) takes any
 * already-configured {@link DimensionalityReduction} instance, so the choice
 * of technique (and its technique-specific parameters, e.g. t-SNE's
 * perplexity) is entirely up to the caller; {@link #fromDistanceMatrix} and
 * {@link #fromFeatureVectors} are MDS-specific convenience overloads for the
 * common case.
 * </p>
 *
 * <p>
 * Deliberately scoped to just the position provider, not a whole
 * ready-to-use diagram/panel -- a painter factory and an edge-weight
 * function are inherently type-specific and can't be derived generically
 * from a projection alone.
 * </p>
 *
 * @version 1.0
 * @since 2026
 */
public final class DimensionalityReductionPositionProviders {

	/** Runs the given (already-configured) dimensionality reduction technique and normalizes its output. */
	public static <X> Function<X, Point2D> from(DimensionalityReduction<X> dimensionalityReduction,
			List<X> elements) {
		Objects.requireNonNull(dimensionalityReduction, "dimensionalityReduction must not be null");
		Objects.requireNonNull(elements, "elements must not be null");

		dimensionalityReduction.calculateDimensionalityReduction();

		return normalizedPositionMap(elements, dimensionalityReduction.transform(elements));
	}

	/** Convenience: runs MDS directly on an existing distance matrix. */
	public static <X extends AbstractFeatureVector<?, ?>> Function<X, Point2D> fromDistanceMatrix(
			IDistanceMatrix<X> distanceMatrix) {
		Objects.requireNonNull(distanceMatrix, "distanceMatrix must not be null");

		List<X> elements = new ArrayList<>(distanceMatrix.getElements());
		return from(new MDS<>(distanceMatrix, 2), elements);
	}

	/** Convenience: builds the distance matrix internally from the given feature vectors/measure, then runs MDS. */
	public static <X extends AbstractFeatureVector<?, ?>> Function<X, Point2D> fromFeatureVectors(
			List<X> featureVectors, IDistanceMeasure<X> distanceMeasure) {
		Objects.requireNonNull(featureVectors, "featureVectors must not be null");
		Objects.requireNonNull(distanceMeasure, "distanceMeasure must not be null");

		return from(new MDS<>(featureVectors, distanceMeasure, 2), featureVectors);
	}

	/** Maps each element to its projected position, min-max normalized per dimension to {@code [0,1]}. */
	private static <X> Function<X, Point2D> normalizedPositionMap(List<X> elements,
			List<NumericalFeatureVector> projected) {
		double minX = Double.POSITIVE_INFINITY;
		double maxX = Double.NEGATIVE_INFINITY;
		double minY = Double.POSITIVE_INFINITY;
		double maxY = Double.NEGATIVE_INFINITY;

		for (NumericalFeatureVector featureVector : projected) {
			double x = featureVector.getFeature(0).getFeatureValue();
			double y = featureVector.getFeature(1).getFeatureValue();
			minX = Math.min(minX, x);
			maxX = Math.max(maxX, x);
			minY = Math.min(minY, y);
			maxY = Math.max(maxY, y);
		}

		double rangeX = maxX - minX;
		double rangeY = maxY - minY;

		// identity-keyed: feature vectors have no guaranteed value-based equals/hashCode,
		// and the caller's own list may contain duplicates that must stay distinguishable
		Map<X, Point2D> positions = new IdentityHashMap<>();
		for (int i = 0; i < elements.size(); i++) {
			NumericalFeatureVector featureVector = projected.get(i);
			double x = featureVector.getFeature(0).getFeatureValue();
			double y = featureVector.getFeature(1).getFeatureValue();
			double relativeX = rangeX > 0 ? (x - minX) / rangeX : 0.5;
			double relativeY = rangeY > 0 ? (y - minY) / rangeY : 0.5;
			positions.put(elements.get(i), new Point2D.Double(relativeX, relativeY));
		}

		return positions::get;
	}

	private DimensionalityReductionPositionProviders() {
	}
}
