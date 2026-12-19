package com.github.TKnudsen.DMandML.model.transformations.dimensionalityReduction;

import static org.junit.Assert.assertEquals;

import java.util.ArrayList;
import java.util.List;

import org.junit.Test;

import com.github.TKnudsen.ComplexDataObject.data.features.numericalData.NumericalFeature;
import com.github.TKnudsen.ComplexDataObject.data.features.numericalData.NumericalFeatureVector;

/**
 * <p>
 * Verifies covariance and standardized PCA using distances unaffected by
 * eigenvector signs.
 * </p>
 *
 * @version 1.00
 * @since 2026
 */
public class PCAConfigurationTest {
	@Test
	public void covariancePreservesOriginalScaleAndDefaultUsesCovariance() {
		var data = data(10);
		PCA projection = new PCA(data, 2);
		projection.setMinimumRemainingVariance(1);
		projection.calculateDimensionalityReduction();
		var points = projection.transform(data);
		assertEquals(4, points.size());
		assertEquals(20, distance(points.get(0), points.get(2)), 1e-9);
		assertEquals(2, distance(points.get(0), points.get(1)), 1e-9);
	}

	@Test
	public void standardizedPcaIsInvariantUnderFeatureRescaling() {
		for (double scale : new double[]{1, 10, 100}) {
			var data = data(scale);
			PCA projection = new PCA(data, true, 2);
			projection.setMinimumRemainingVariance(1);
			projection.calculateDimensionalityReduction();
			var points = projection.transform(data);
			assertEquals(4, points.size());
			assertEquals(Math.sqrt(3), distance(points.get(0), points.get(2)), 1e-9);
			assertEquals(Math.sqrt(3), distance(points.get(0), points.get(1)), 1e-9);
		}
	}

	private static List<NumericalFeatureVector> data(double scale) {
		List<NumericalFeatureVector> data = new ArrayList<>();
		for (double x : new double[]{-scale, scale}) {
			for (double y : new double[]{-1, 1}) {
				data.add(new NumericalFeatureVector(
						List.of(new NumericalFeature("x", x), new NumericalFeature("y", y))));
			}
		}
		return data;
	}

	private static double distance(NumericalFeatureVector a, NumericalFeatureVector b) {
		return Math.hypot(a.get(0) - b.get(0), a.get(1) - b.get(1));
	}
}
