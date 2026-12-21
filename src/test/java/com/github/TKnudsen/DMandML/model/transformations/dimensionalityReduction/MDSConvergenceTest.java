package com.github.TKnudsen.DMandML.model.transformations.dimensionalityReduction;

import static org.junit.Assert.assertEquals;

import java.util.List;
import java.util.concurrent.atomic.AtomicInteger;

import org.junit.Test;

import com.github.TKnudsen.ComplexDataObject.data.distanceMatrix.DistanceMatrix;
import com.github.TKnudsen.ComplexDataObject.data.features.numericalData.NumericalFeatureVector;
import com.github.TKnudsen.ComplexDataObject.data.features.numericalData.NumericalFeatureVectors;
import com.github.TKnudsen.ComplexDataObject.model.distanceMeasure.featureVector.EuclideanDistanceMeasure;

/**
 * <p>
 * Checks fresh convergence state and stopping before another coordinate update.
 * </p>
 *
 * @version 1.0
 * @since 2026
 */
public class MDSConvergenceTest {
	@Test
	public void convergedRunStopsWithoutAnAdditionalCoordinateUpdate() {
		var data = data();
		AtomicInteger offDiagonalReads = new AtomicInteger();
		var matrix = new DistanceMatrix<NumericalFeatureVector>(data, new EuclideanDistanceMeasure()) {
			@Override
			public double getDistance(NumericalFeatureVector first, NumericalFeatureVector second) {
				if (first != second)
					offDiagonalReads.incrementAndGet();
				return super.getDistance(first, second);
			}
		};
		var mds = new MDS<>(matrix, 1);
		mds.setMaxIterations(2);
		mds.setStressDifferenceRateToBreak(Double.POSITIVE_INFINITY);
		mds.calculateDimensionalityReduction();
		// Six statistics reads, two stress evaluations and one coordinate update.
		assertEquals(6 + 2 * 6 + 6, offDiagonalReads.get());
	}

	@Test
	public void recalculationDoesNotCompareAgainstStressFromThePreviousRun() {
		var data = data();
		AtomicInteger diagonalReads = new AtomicInteger();
		var matrix = new DistanceMatrix<NumericalFeatureVector>(data, new EuclideanDistanceMeasure()) {
			@Override
			public double getDistance(NumericalFeatureVector first, NumericalFeatureVector second) {
				if (first == second)
					diagonalReads.incrementAndGet();
				return super.getDistance(first, second);
			}
		};
		var mds = new MDS<>(matrix, 1);
		mds.setMaxIterations(2);
		mds.setStressDifferenceRateToBreak(Double.POSITIVE_INFINITY);
		mds.calculateDimensionalityReduction();
		diagonalReads.set(0);
		mds.calculateDimensionalityReduction();
		// Both stress evaluations must belong to this run, each reading three diagonal entries.
		assertEquals(6, diagonalReads.get());
	}

	private static List<NumericalFeatureVector> data() {
		return List.of(vector(0), vector(1), vector(3));
	}

	private static NumericalFeatureVector vector(double value) {
		return NumericalFeatureVectors.createNumericalFeatureVector(new double[]{value}, null, null);
	}
}
