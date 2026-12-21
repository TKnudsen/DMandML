package com.github.TKnudsen.DMandML.model.distanceMeasure;

import static org.junit.Assert.assertArrayEquals;
import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertThrows;
import static org.junit.Assert.assertTrue;

import java.util.List;
import java.util.Random;

import org.junit.Test;

import com.github.TKnudsen.ComplexDataObject.data.features.numericalData.NumericalFeatureVectors;
import com.github.TKnudsen.ComplexDataObject.model.distanceMeasure.Double.DoubleDistanceMeasure;
import com.github.TKnudsen.ComplexDataObject.model.distanceMeasure.Double.WeightedEuclideanDistanceMeasure;
import com.github.TKnudsen.ComplexDataObject.model.distanceMeasure.featureVector.NumericalFeatureVectorDistanceMeasure;
import com.github.TKnudsen.DMandML.model.distanceMeasure.Double.CurveTransportDistance;

/**
 * <p>
 * Checks curve transport against exhaustive small assignments and verifies
 * mean-cost normalization, temporal costs, repeated calls and CDO integration.
 * </p>
 *
 * @version 1.0
 * @since 2026
 */
public class CurveTransportDistanceTest {

	@Test
	public void returnsMeanCostRatherThanAnUnnormalizedSum() {
		var distance = new CurveTransportDistance();
		assertEquals(3, distance.getDistance(new double[]{2}, new double[]{5}), 1e-10);
		assertEquals(2, distance.getDistance(new double[]{0, 0}, new double[]{2, 2}), 1e-10);
		assertEquals(2, distance.getDistance(new double[]{0, 0, 0, 0}, new double[]{2, 2, 2, 2}), 1e-10);
		assertEquals(0, distance.getDistance(new double[]{-2, 3, 0}, new double[]{-2, 3, 0}), 0);
	}

	@Test
	public void temporalDisplacementHasNonzeroCostAndCrossingAssignmentsAreAllowed() {
		var distance = new CurveTransportDistance();
		// Matching equal amplitudes swaps the points and moves each across the unit time interval.
		assertEquals(1, distance.getDistance(new double[]{0, 10}, new double[]{10, 0}), 1e-10);
		assertEquals(1, distance.getDistance(new double[]{-10, 0}, new double[]{0, -10}), 1e-10);
	}

	@Test
	public void configuredCdoGroundDistanceControlsTimeAndAmplitudeWeights() {
		double[] first = {0, 10}, second = {10, 0};
		var temporalWeight = new CurveTransportDistance(new WeightedEuclideanDistanceMeasure(List.of(4.0, 1.0)));
		assertEquals(2, temporalWeight.getDistance(first, second), 1e-10);
		var ignoreTime = new CurveTransportDistance(new WeightedEuclideanDistanceMeasure(List.of(0.0, 1.0)));
		assertEquals(0, ignoreTime.getDistance(first, second), 1e-10);
		var ignoreAmplitude = new CurveTransportDistance(new WeightedEuclideanDistanceMeasure(List.of(1.0, 0.0)));
		assertEquals(0, ignoreAmplitude.getDistance(first, second), 1e-10);
	}

	@Test
	public void smallAssignmentsMatchExhaustiveIndependentOptimization() {
		var random = new Random(731);
		var distance = new CurveTransportDistance();
		for (int count = 2; count <= 6; count++) {
			for (int run = 0; run < 5; run++) {
				double[] first = random.doubles(count, -5, 5).toArray();
				double[] second = random.doubles(count, -5, 5).toArray();
				double expected = bruteForce(first, second, 0, new boolean[count]) / count;
				assertEquals(expected, distance.getDistance(first, second), 1e-8);
				assertEquals(expected, distance.getDistance(second, first), 1e-8);
			}
		}
	}

	@Test
	public void repeatedAndParallelCallsDoNotReuseSolverStateOrMutateInputs() {
		var distance = new CurveTransportDistance();
		double[] first = {-2, 0, 3}, second = {2, -1, 4};
		double[] before = first.clone(), secondBefore = second.clone();
		double expected = bruteForce(first, second, 0, new boolean[3]) / 3;
		for (int run = 0; run < 3; run++) {
			assertEquals(expected, distance.getDistance(first, second), 1e-8);
			assertEquals(4, distance.getDistance(new double[]{-1}, new double[]{3}), 1e-10);
		}
		java.util.stream.IntStream.range(0, 8).parallel().forEach(index ->
				assertEquals(expected, distance.getDistance(first, second), 1e-8));
		assertArrayEquals(before, first, 0);
		assertArrayEquals(secondBefore, second, 0);
	}

	@Test
	public void equalCostDegeneraciesAndTinyOrLargeAmplitudesRemainSolvable() {
		var distance = new CurveTransportDistance();
		assertEquals(2, distance.getDistance(new double[]{1, 1, 1}, new double[]{3, 3, 3}), 1e-10);
		assertEquals(1e100, distance.getDistance(new double[]{0, 0}, new double[]{1e100, 1e100}), 1e86);
		assertEquals(1e-100, distance.getDistance(new double[]{0, 0}, new double[]{1e-100, 1e-100}), 1e-110);
	}

	@Test
	public void rejectsUnsupportedCurveInputs() {
		var distance = new CurveTransportDistance();
		assertThrows(NullPointerException.class, () -> distance.getDistance(null, new double[]{1}));
		assertThrows(NullPointerException.class, () -> distance.getDistance(new double[]{1}, null));
		assertThrows(IllegalArgumentException.class, () -> distance.getDistance(new double[0], new double[0]));
		assertThrows(IllegalArgumentException.class,
				() -> distance.getDistance(new double[]{1}, new double[]{1, 2}));
		for (double invalid : new double[]{Double.NaN, Double.POSITIVE_INFINITY, Double.NEGATIVE_INFINITY})
			assertThrows(IllegalArgumentException.class,
					() -> distance.getDistance(new double[]{1, invalid}, new double[]{1, 2}));
	}

	@Test
	public void rejectsInvalidGroundCostsRatherThanReturningAnApparentDistance() {
		assertThrows(NullPointerException.class, () -> new CurveTransportDistance(null));
		for (double invalid : new double[]{-1, Double.NaN, Double.POSITIVE_INFINITY}) {
			var distance = new CurveTransportDistance(new DoubleDistanceMeasure() {
				@Override
				public double getDistance(double[] first, double[] second) {
					return invalid;
				}

				@Override
				public String getName() {
					return "Invalid ground distance";
				}
			});
			assertThrows(IllegalArgumentException.class,
					() -> distance.getDistance(new double[]{1, 2}, new double[]{1, 2}));
		}
	}

	@Test
	public void integratesWithTheExistingFeatureVectorAdapter() {
		var distance = new NumericalFeatureVectorDistanceMeasure(new CurveTransportDistance());
		var first = NumericalFeatureVectors.createNumericalFeatureVector(new double[]{0, 10});
		var second = NumericalFeatureVectors.createNumericalFeatureVector(new double[]{10, 0});
		assertEquals(1, distance.getDistance(first, second), 1e-10);
		assertEquals(1, distance.applyAsDouble(first, second), 1e-10);
		assertTrue(distance.getName().contains("Curve"));
	}

	@Test
	public void resolvesCloselySpacedSmoothSamplesWithTheExactIdentityOptimum() {
		int count = 32;
		double[] first = new double[count], second = new double[count];
		double expected = 0;
		for (int i = 0; i < count; i++) {
			double time = i / (double) (count - 1);
			first[i] = 0.01 * Math.sin(2 * Math.PI * time);
			second[i] = first[i] + 0.001 * (1 + Math.cos(7 * time));
			// Each diagonal cost is below any off-diagonal time displacement.
			expected += Math.abs(first[i] - second[i]);
		}
		assertEquals(expected / count, new CurveTransportDistance().getDistance(first, second), 1e-10);
	}

	@Test
	public void rejectsUnreasonableDenseProgramsBeforeAllocatingTheCostMatrix() {
		var distance = new CurveTransportDistance();
		assertThrows(IllegalArgumentException.class,
				() -> distance.getDistance(new double[100_000], new double[100_000]));
	}

	private static double bruteForce(double[] first, double[] second, int row, boolean[] used) {
		if (row == first.length)
			return 0;
		double minimum = Double.POSITIVE_INFINITY;
		for (int column = 0; column < second.length; column++) {
			if (used[column])
				continue;
			used[column] = true;
			double cost = Math.hypot((row - column) / (double) (first.length - 1), first[row] - second[column]);
			minimum = Math.min(minimum, cost + bruteForce(first, second, row + 1, used));
			used[column] = false;
		}
		return minimum;
	}
}
