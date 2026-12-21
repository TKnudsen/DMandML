package com.github.TKnudsen.DMandML.model.distanceMeasure;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertThrows;

import java.util.Random;

import org.junit.Test;

import com.github.TKnudsen.ComplexDataObject.data.features.numericalData.NumericalFeatureVectors;
import com.github.TKnudsen.ComplexDataObject.model.distanceMeasure.featureVector.NumericalFeatureVectorDistanceMeasure;
import com.github.TKnudsen.DMandML.model.distanceMeasure.Double.EuclideanDFTDistance;
import com.github.TKnudsen.DMandML.model.distanceMeasure.Double.EuclideanPIPDistance;

/**
 * <p>
 * Verifies the ToolsLib DFT/PIP formulas through the shared numerical kernel.
 * </p>
 *
 * @version 1.0
 * @since 2026
 */
public class ToolsLibDistanceMigrationTest {

	@Test
	public void bothRepresentationsMatchTheOriginalCalculationAcrossValidInputs() {
		var random = new Random(42);
		var dft = new EuclideanDFTDistance();
		var pip = new EuclideanPIPDistance();
		for (int count = 1; count <= 20; count++) {
			double[] first = random.doubles(count * 2, -100, 100).toArray();
			double[] second = random.doubles(count * 2, -100, 100).toArray();
			double expected = 0;
			for (int i = 0; i < count; i++) {
				double dx = first[i] - second[i], dy = first[count + i] - second[count + i];
				expected += Math.sqrt(dx * dx + dy * dy);
			}
			expected /= count;
			assertEquals(expected, dft.getDistance(first, second), 1e-12);
			assertEquals(expected, pip.getDistance(first, second), 1e-12);
		}
	}

	@Test
	public void dftAndPipCanBothBeUsedWithTheSharedFeatureVectorAdapter() {
		var first = NumericalFeatureVectors.createNumericalFeatureVector(new double[]{0, 0, 0, 0});
		var second = NumericalFeatureVectors.createNumericalFeatureVector(new double[]{3, 0, 4, 6});
		assertEquals(5.5, new NumericalFeatureVectorDistanceMeasure(new EuclideanDFTDistance())
				.getDistance(first, second), 0);
		assertEquals(5.5, new NumericalFeatureVectorDistanceMeasure(new EuclideanPIPDistance())
				.getDistance(first, second), 0);
	}

	@Test
	public void invalidDftDoesNotReturnZeroAndOddPipDoesNotDropTheLastValue() {
		assertThrows(IllegalArgumentException.class,
				() -> new EuclideanDFTDistance().getDistance(new double[]{1, 2}, new double[]{1, 2, 3, 4}));
		assertThrows(IllegalArgumentException.class,
				() -> new EuclideanPIPDistance().getDistance(new double[]{1, 2, 3}, new double[]{1, 2, 3}));
	}
}
