package com.github.TKnudsen.DMandML.model.sampling;

import static org.junit.Assert.assertArrayEquals;
import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertNotSame;
import static org.junit.Assert.assertThrows;
import static org.junit.Assert.assertTrue;

import java.util.Random;

import org.junit.Test;

/**
 * <p>
 * Checks containment, dimension-correct volume sampling, determinism and input
 * ownership without motion-capture or visualization dependencies.
 * </p>
 *
 * @version 1.0
 * @since 2026
 */
public class EuclideanBallSamplingTest {

	/**
	 * Radial second moments must reflect volume rather than a uniform radius or
	 * surface shell.
	 */
	@Test
	public void samplesVolumeInLowAndHighDimensions() {
		for (int dimensions : new int[]{1, 2, 39, 117}) {
			double[] center = new double[dimensions];
			Random random = new Random(283);
			double sum = 0;
			for (int index = 0; index < 6000; index++) {
				double[] point = EuclideanBallSampling.draw(center, 3, random);
				double squared = 0;
				for (double coordinate : point) {
					squared += coordinate * coordinate;
				}
				assertTrue(squared <= 9 + 1e-10);
				sum += squared / 9;
			}
			assertEquals((double) dimensions / (dimensions + 2), sum / 6000, 0.015);
		}
	}

	/** Callers control reproducibility and retain independent inputs/outputs. */
	@Test
	public void preservesCenterAndDeterministicStreams() {
		double[] center = {12, -8, 4};
		double[] first = EuclideanBallSampling.draw(center, 5, new Random(42));
		assertArrayEquals(first, EuclideanBallSampling.draw(center, 5, new Random(42)), 0);
		assertArrayEquals(new double[]{12, -8, 4}, center, 0);
		double[] zero = EuclideanBallSampling.draw(center, 0, new Random());
		assertNotSame(center, zero);
		assertArrayEquals(center, zero, 0);
	}

	/** Invalid geometry fails before a sample is returned. */
	@Test
	public void rejectsNonfiniteAndInvalidBalls() {
		assertThrows(IllegalArgumentException.class, () -> EuclideanBallSampling.draw(new double[0], 1, new Random()));
		assertThrows(IllegalArgumentException.class,
				() -> EuclideanBallSampling.draw(new double[]{Double.NaN}, 1, new Random()));
		assertThrows(IllegalArgumentException.class,
				() -> EuclideanBallSampling.draw(new double[]{0}, -1, new Random()));
		assertThrows(IllegalArgumentException.class,
				() -> EuclideanBallSampling.draw(new double[]{0}, Double.POSITIVE_INFINITY, new Random()));
	}
}
