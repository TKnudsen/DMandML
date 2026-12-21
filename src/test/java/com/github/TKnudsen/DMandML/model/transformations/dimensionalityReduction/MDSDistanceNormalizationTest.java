package com.github.TKnudsen.DMandML.model.transformations.dimensionalityReduction;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertThrows;
import static org.junit.Assert.assertTrue;

import java.util.List;

import org.junit.Test;

import com.github.TKnudsen.ComplexDataObject.data.distanceMatrix.DistanceMatrix;
import com.github.TKnudsen.ComplexDataObject.data.features.numericalData.NumericalFeatureVector;
import com.github.TKnudsen.ComplexDataObject.data.features.numericalData.NumericalFeatureVectors;
import com.github.TKnudsen.ComplexDataObject.model.distanceMeasure.featureVector.EuclideanDistanceMeasure;

/**
 * <p>
 * Checks zero-preserving MDS distance scaling and degenerate or invalid input distances.
 * </p>
 *
 * @version 1.0
 * @since 2026
 */
public class MDSDistanceNormalizationTest {

	@Test
	public void normalizationKeepsZeroAsTheDistanceOrigin() {
		var data = List.of(vector(0), vector(1), vector(3));
		var mds = new MDS<>(new DistanceMatrix<>(data, new EuclideanDistanceMeasure()), 1);
		mds.setMaxIterations(1);
		mds.calculateDimensionalityReduction();

		assertEquals(0.0, mds.getDmMin(), 0.0);
	}

	@Test
	public void coincidentInputsHaveCoincidentFiniteOutput() {
		var data = List.of(vector(2), vector(2), vector(2));
		var mds = new MDS<>(new DistanceMatrix<>(data, new EuclideanDistanceMeasure()), 2);
		mds.calculateDimensionalityReduction();

		for (var output : mds.transform(data)) {
			for (double value : output.getVector()) {
				assertEquals(0.0, value, 0.0);
			}
		}
	}

	@Test
	public void singletonInputHasAFiniteEmbedding() {
		var input = vector(7);
		var data = List.of(input);
		var mds = new MDS<>(new DistanceMatrix<>(data, new EuclideanDistanceMeasure()), 1);
		mds.calculateDimensionalityReduction();

		assertTrue(Double.isFinite(mds.transform(input).get(0).get(0)));
	}

	@Test
	public void invalidDistancesFailInsteadOfReturningRandomCoordinates() {
		var data = List.of(vector(0), vector(1), vector(3));
		for (double invalid : new double[]{Double.NaN, Double.POSITIVE_INFINITY, -1.0}) {
			var matrix = new DistanceMatrix<>(data, new EuclideanDistanceMeasure());
			matrix.getDistanceMatrix()[0][1] = invalid;
			var mds = new MDS<>(matrix, 1);

			assertThrows(IllegalArgumentException.class, mds::calculateDimensionalityReduction);
		}
	}

	private static NumericalFeatureVector vector(double value) {
		return NumericalFeatureVectors.createNumericalFeatureVector(new double[]{value}, null, null);
	}
}
