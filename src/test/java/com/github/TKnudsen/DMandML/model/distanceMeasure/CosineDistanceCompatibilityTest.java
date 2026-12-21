package com.github.TKnudsen.DMandML.model.distanceMeasure;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertThrows;
import static org.junit.Assert.assertTrue;

import org.junit.Test;

/**
 * <p>
 * Keeps DMandML's existing clipped cosine behavior distinct from CDO's signed
 * cosine distance, without transferring ToolsLib's similarity convention.
 * </p>
 *
 * @version 1.0
 * @since 2026
 */
public class CosineDistanceCompatibilityTest {

	@Test
	public void existingCosineRetainsNegativeSimilarityClipping() {
		var legacy = new com.github.TKnudsen.DMandML.model.distanceMeasure.Double.CosineDistance();
		var canonical = new com.github.TKnudsen.ComplexDataObject.model.distanceMeasure.Double.CosineDistance();
		double[] first = {1, 0};
		assertEquals(1, legacy.getDistance(first, new double[]{-1, 0}), 0);
		assertEquals(2, canonical.getDistance(first, new double[]{-1, 0}), 0);
		assertEquals(1, legacy.getDistance(first, new double[]{-1, 1}), 0);
		assertEquals(1 + 1 / Math.sqrt(2), canonical.getDistance(first, new double[]{-1, 1}), 1e-12);
		for (double[] second : new double[][]{{1, 0}, {0, 1}, {1, 1}})
			assertEquals(legacy.getDistance(first, second), canonical.getDistance(first, second), 1e-12);
	}

	@Test
	public void cdoArithmeticAvoidsOverflowAndUnderflowWithoutChangingTheClippedScale() {
		var distance = new com.github.TKnudsen.DMandML.model.distanceMeasure.Double.CosineDistance();
		for (double magnitude : new double[]{1e-200, 1e200}) {
			assertEquals(0, distance.getDistance(new double[]{magnitude, 0}, new double[]{magnitude, 0}), 0);
			assertEquals(1, distance.getDistance(new double[]{magnitude, 0}, new double[]{-magnitude, 0}), 0);
			assertEquals(1 - 1 / Math.sqrt(2),
					distance.getDistance(new double[]{magnitude, 0}, new double[]{magnitude, magnitude}), 1e-15);
		}
	}

	@Test
	public void existingUndefinedAndInvalidInputPoliciesAreUnchanged() {
		var legacy = new com.github.TKnudsen.DMandML.model.distanceMeasure.Double.CosineDistance();
		assertTrue(Double.isNaN(legacy.getDistance(new double[]{0, 0}, new double[]{1, 2})));
		assertThrows(NullPointerException.class, () -> legacy.getDistance(null, new double[]{1}));
		assertThrows(RuntimeException.class, () -> legacy.getDistance(new double[]{1}, new double[]{1, 2}));
	}
}
