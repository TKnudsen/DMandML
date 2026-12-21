package com.github.TKnudsen.DMandML.model.distanceMeasure.cluster;

import static org.junit.Assert.assertEquals;

import java.util.Arrays;

import org.junit.Test;

import com.github.TKnudsen.ComplexDataObject.model.distanceMeasure.Long.AbsoluteLongDistance;
import com.github.TKnudsen.DMandML.data.cluster.ICluster;
import com.github.TKnudsen.DMandML.data.cluster.general.GeneralCluster;

/**
 * <p>
 * Checks complete-linkage distances between clusters and the empty-cluster sentinel.
 * </p>
 *
 * @version 1.0
 * @since 2026
 */
public class CompleteLinkageDistanceMeasureTest {

	private final CompleteLinkageDistanceMeasure<Long> distance =
			new CompleteLinkageDistanceMeasure<>(new AbsoluteLongDistance());

	@Test
	public void usesMaximumCrossClusterDistanceRatherThanEitherClusterDiameter() {
		ICluster<Long> first = cluster(0L, 100L);
		ICluster<Long> second = cluster(49L, 51L);

		assertEquals(51.0, distance.getDistance(first, second), 0.0);
		assertEquals(51.0, distance.getDistance(second, first), 0.0);
	}

	@Test
	public void singletonClustersUseTheirElementDistanceThroughTheFunctionInterface() {
		assertEquals(5.0, distance.applyAsDouble(cluster(2L), cluster(7L)), 0.0);
	}

	@Test
	public void coincidentSingletonsHaveZeroDistance() {
		assertEquals(0.0, distance.getDistance(cluster(3L), cluster(3L)), 0.0);
	}

	@Test
	public void comparingAClusterWithItselfReturnsItsDiameter() {
		ICluster<Long> cluster = cluster(0L, 4L, 10L);

		assertEquals(10.0, distance.getDistance(cluster, cluster), 0.0);
	}

	@Test
	public void emptyClustersRetainTheMaximumValueSentinel() {
		ICluster<Long> empty = cluster();
		ICluster<Long> nonempty = cluster(2L, 7L);

		assertEquals(Double.MAX_VALUE, distance.getDistance(empty, nonempty), 0.0);
		assertEquals(Double.MAX_VALUE, distance.getDistance(nonempty, empty), 0.0);
		assertEquals(Double.MAX_VALUE, distance.getDistance(empty, empty), 0.0);
	}

	private static ICluster<Long> cluster(Long... elements) {
		return new GeneralCluster<>(Arrays.asList(elements), new AbsoluteLongDistance(), null, null);
	}
}
