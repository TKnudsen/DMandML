package com.github.TKnudsen.DMandML.model.sampling;

import static org.junit.Assert.assertArrayEquals;
import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertThrows;
import static org.junit.Assert.assertTrue;

import java.util.List;
import java.util.Random;

import org.junit.Test;

/**
 * <p>
 * Checks covariance directions, boundedness, scale invariance and ownership
 * independently of projection or a motion application.
 * </p>
 *
 * @version 1.0
 * @since 2026
 */
public class EmpiricalCovarianceSamplingTest {

	/**
	 * Correlated dimensions remain correlated and constant dimensions acquire no
	 * invented variance.
	 */
	@Test
	public void preservesObservedDirectionsAndBounds() {
		var sampler = new EmpiricalCovarianceSampling(List.of(new double[]{-2, -4, 7},
				new double[]{0, 0, 7}, new double[]{2, 4, 7}));
		Random random = new Random(31);
		double energy = 0;
		for (int index = 0; index < 5000; index++) {
			double[] point = sampler.draw(new double[]{10, 20, 7}, 0.6, 0.35, random);
			assertEquals(2 * point[0], point[1], 1e-12);
			assertEquals(7, point[2], 0);
			double length = Math.hypot(point[0] - 10, point[1] - 20);
			assertTrue(length <= 0.6 + 1e-12);
			energy += length;
		}
		assertTrue(energy > 100);
	}

	/**
	 * Scaling a dataset and its radius scales identical seeded samples by the same
	 * amount.
	 */
	@Test
	public void scaleEquivarianceAndPrivateSupport() {
		double[] first = {-1, 3};
		var sampler = new EmpiricalCovarianceSampling(List.of(first, new double[]{0, 5}, new double[]{1, 7}));
		var scaled = new EmpiricalCovarianceSampling(
				List.of(new double[]{-10, 30}, new double[]{0, 50}, new double[]{10, 70}));
		first[0] = 999;
		Random a = new Random(17);
		Random b = new Random(17);
		double[] center = {0, 5};
		for (int index = 0; index < 100; index++) {
			double[] point = sampler.draw(center, 0.5, 0.4, a);
			double[] other = scaled.draw(new double[]{0, 50}, 5, 0.4, b);
			assertEquals(point[0] * 10, other[0], 1e-12);
			assertEquals(point[1] * 10, other[1], 1e-12);
		}
		assertArrayEquals(new double[]{0, 5}, center, 0);
	}

	/**
	 * Singleton and identical support stay at the center; invalid settings fail
	 * before arithmetic.
	 */
	@Test
	public void degenerateAndInvalidInputs() {
		for (var support : List.of(List.of(new double[]{0.1, 7}),
				List.of(new double[]{0.1, 7}, new double[]{0.1, 7}, new double[]{0.1, 7}))) {
			assertArrayEquals(new double[]{2, 3}, new EmpiricalCovarianceSampling(support)
					.draw(new double[]{2, 3}, 5, 1, new Random(1)), 0);
		}
		assertThrows(IllegalArgumentException.class, () -> new EmpiricalCovarianceSampling(List.of()));
		assertThrows(IllegalArgumentException.class,
				() -> new EmpiricalCovarianceSampling(List.of(new double[]{Double.NaN})));
		var sampler = new EmpiricalCovarianceSampling(List.of(new double[]{1}));
		assertThrows(IllegalArgumentException.class, () -> sampler.draw(new double[]{1, 2}, 1, 1, new Random()));
		assertThrows(IllegalArgumentException.class, () -> sampler.draw(new double[]{1}, -1, 1, new Random()));
		assertThrows(IllegalArgumentException.class, () -> sampler.draw(new double[]{1}, 1, Double.NaN, new Random()));
	}
}
