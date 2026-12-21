package com.github.TKnudsen.DMandML.model.distanceMeasure;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertNotNull;
import static org.junit.Assert.assertThrows;
import static org.junit.Assert.assertTrue;

import java.io.BufferedReader;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.util.Arrays;
import java.util.Random;

import org.junit.Test;

import com.github.TKnudsen.ComplexDataObject.data.features.numericalData.NumericalFeatureVectors;
import com.github.TKnudsen.ComplexDataObject.model.distanceMeasure.featureVector.NumericalFeatureVectorDistanceMeasure;
import com.github.TKnudsen.DMandML.model.distanceMeasure.Double.DynamicTimeWarping;

/**
 * <p>
 * Preserves FastDTW costs and radius behavior against results captured from the
 * previous backend, including singleton paths and radius-zero recursion.
 * </p>
 *
 * @version 1.0
 * @since 2026
 */
public class FastDtwCompatibilityTest {

	@Test
	public void capturedLegacyDistancesRemainBitwiseEquivalent() throws Exception {
		var resource = getClass().getResourceAsStream("/distance/fastdtw-legacy.tsv");
		assertNotNull(resource);
		int comparisons = 0;
		try (var reader = new BufferedReader(new InputStreamReader(resource, StandardCharsets.UTF_8))) {
			String line;
			while ((line = reader.readLine()) != null) {
				if (line.startsWith("#"))
					continue;
				String[] parts = line.split("\t");
				int radius = Integer.parseInt(parts[0]);
				double expected = Double.parseDouble(parts[1]);
				double actual = new DynamicTimeWarping(radius).getDistance(parse(parts[2]), parse(parts[3]));
				assertEquals("Fixture " + comparisons + ", radius " + radius,
						Double.doubleToLongBits(expected), Double.doubleToLongBits(actual));
				comparisons++;
			}
		}
		assertEquals(216, comparisons);
	}

	@Test
	public void changingRadiusChangesTheCalculationAndRetainsApproximation() {
		var random = new Random(7);
		double[] first = random.ints(40, 0, 8).asDoubleStream().toArray();
		double[] second = random.ints(45, 0, 8).asDoubleStream().toArray();
		var dtw = new DynamicTimeWarping(2);
		int[] radii = {4, 1, 2, 0, -1, 4};
		double[] expected = {52, 79, 69, 80, 80, 52};
		for (int i = 0; i < radii.length; i++) {
			dtw.setRadius(radii[i]);
			assertEquals(radii[i], dtw.getRadius());
			assertEquals(expected[i], dtw.getDistance(first, second), 0);
		}
	}

	@Test
	public void singletonCostsAndRecursiveSingletonPathsDoNotUseBrokenBackendAllocation() {
		for (int radius : new int[]{0, 1, 2, -1}) {
			var dtw = new DynamicTimeWarping(radius);
			assertEquals(3, dtw.getDistance(new double[]{2}, new double[]{-1}), 0);
			assertEquals(3, dtw.getDistance(new double[]{0, 0, 0}, new double[]{1, 1, 1}), 0);
		}
	}

	@Test
	public void bothFeatureVectorAdaptersPreserveCostsAndRadiusUpdates() {
		var first = NumericalFeatureVectors.createNumericalFeatureVector(new double[]{0, 0, 0});
		var second = NumericalFeatureVectors.createNumericalFeatureVector(new double[]{1, 1, 1});
		var legacy = new com.github.TKnudsen.DMandML.model.distanceMeasure.featureVector.DynamicTimeWarping(2);
		for (int radius : new int[]{0, 1, 4}) {
			legacy.setRadius(radius);
			assertEquals(radius, legacy.getRadius());
			assertEquals(3, legacy.getDistance(first, second), 0);
			assertEquals(3, new NumericalFeatureVectorDistanceMeasure(new DynamicTimeWarping(radius))
					.getDistance(first, second), 0);
		}
	}

	@Test
	public void invalidAndUndefinedInputPoliciesRemainAvailable() {
		var dtw = new DynamicTimeWarping(0);
		assertThrows(NullPointerException.class, () -> dtw.getDistance(null, new double[]{1}));
		assertThrows(NullPointerException.class, () -> dtw.getDistance(new double[]{1}, null));
		assertThrows(ArrayIndexOutOfBoundsException.class, () -> dtw.getDistance(new double[0], new double[]{1}));
		assertThrows(ArrayIndexOutOfBoundsException.class, () -> dtw.getDistance(new double[]{1}, new double[0]));
		assertTrue(Double.isNaN(dtw.getDistance(new double[]{Double.NaN}, new double[]{1})));
		assertEquals(Double.POSITIVE_INFINITY,
				dtw.getDistance(new double[]{Double.POSITIVE_INFINITY}, new double[]{1}), 0);
	}

	private static double[] parse(String text) {
		return Arrays.stream(text.substring(1, text.length() - 1).split(", "))
				.mapToDouble(Double::parseDouble).toArray();
	}
}
