package com.github.TKnudsen.DMandML.model.distanceMeasure;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertThrows;
import static org.junit.Assert.assertTrue;

import org.junit.Test;

import com.github.TKnudsen.DMandML.model.distanceMeasure.Double.AngularDistance;

/**
 * <p>
 * Preserves the historical spherical-coordinate distance rather than silently
 * replacing it with the conventional angle between arbitrary-dimensional vectors.
 * </p>
 *
 * @version 1.0
 * @since 2026
 */
public class AngularDistanceCompatibilityTest {

	private final AngularDistance distance = new AngularDistance();

	@Test
	public void measuresDifferencesInTheSphericalAngleChartInRadians() {
		assertEquals(Math.PI / 2, distance.getDistance(new double[]{1, 0, 1}, new double[]{0, 1, 1}), 0);
		assertEquals(Math.PI, distance.getDistance(new double[]{1, 0, 0}, new double[]{-1, 0, 0}), 0);
		assertEquals(Math.PI / 2, distance.getDistance(new double[]{0, 0, 1}, new double[]{1, 0, 0}), 0);
	}

	@Test
	public void wrapsAzimuthAcrossTheBoundaryAndIgnoresAdditionalComponents() {
		double angle = 0.01;
		double[] first = {Math.cos(angle), Math.sin(angle), 0, 123};
		double[] second = {Math.cos(angle), -Math.sin(angle), 0, -987, 42};
		assertEquals(2 * angle, distance.getDistance(first, second), 1e-15);
		assertEquals(0, distance.getDistance(new double[]{1, 2, 3, 4}, new double[]{1, 2, 3}), 0);
	}

	@Test
	public void retainsZeroVectorAndInvalidInputBehavior() {
		assertEquals(0, distance.getDistance(new double[3], new double[3]), 0);
		assertEquals(Math.PI / 2, distance.getDistance(new double[3], new double[]{1, 0, 0}), 0);
		assertTrue(Double.isNaN(distance.getDistance(new double[]{Double.NaN, 0, 1}, new double[]{1, 0, 0})));
		assertThrows(NullPointerException.class, () -> distance.getDistance(null, new double[3]));
		assertThrows(ArrayIndexOutOfBoundsException.class, () -> distance.getDistance(new double[2], new double[3]));
	}
}
