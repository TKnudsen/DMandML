package com.github.TKnudsen.DMandML.model.distanceMeasure.Double;

import com.github.TKnudsen.ComplexDataObject.model.distanceMeasure.Double.DoubleDistanceMeasure;

import com.fastdtw.dtw.DTW;
import com.fastdtw.dtw.FastDTW;
import com.fastdtw.dtw.WarpPath;
import com.fastdtw.dtw.window.ExpandedResWindow;
import com.fastdtw.timeseries.PAA;
import com.fastdtw.timeseries.TimeSeries;
import com.fastdtw.timeseries.TimeSeriesBase;
import com.fastdtw.util.Distances;

/**
 * <p>
 * FastDTW distance for ordered scalar samples, using the standalone Salvador/Chan
 * implementation. Preserves the historical search radius and accumulated cost;
 * negative radii are evaluated as zero. Includes compatibility handling for the
 * backend's singleton path allocation defect, including radius-zero recursion.
 * </p>
 *
 * @version 1.02
 * @since 2016
 */
public class DynamicTimeWarping extends DoubleDistanceMeasure {

	private static final long serialVersionUID = -1794154088454134546L;

	private int radius;

	private DynamicTimeWarping() {
		setRadius(0);
	}

	public DynamicTimeWarping(int radius) {
		setRadius(radius);
	}

	@Override
	public double getDistance(double[] o1, double[] o2) {
		if (o1 == null || o2 == null)
			throw new NullPointerException(getName() + ": given array was null");
		if (o1.length == 0 || o2.length == 0)
			throw new ArrayIndexOutOfBoundsException("FastDTW requires nonempty arrays");

		// The backend allocates a negative path capacity for a singleton pair.
		if (o1.length == 1 && o2.length == 1)
			return Distances.EUCLIDEAN_DISTANCE.calcDistance(o1, o2);

		TimeSeries first = toTimeSeries(o1);
		TimeSeries second = toTimeSeries(o2);
		if (radius <= 0 && o1.length > 2 && o2.length > 2)
			return DTW.compare(first, second, zeroRadiusWindow(first, second), Distances.EUCLIDEAN_DISTANCE)
					.getDistance();
		return FastDTW.compare(first, second, radius, Distances.EUCLIDEAN_DISTANCE).getDistance();
	}

	private static TimeSeries toTimeSeries(double[] values) {
		var builder = TimeSeriesBase.builder();
		for (int i = 0; i < values.length; i++)
			builder.add(i, values[i]);
		return builder.build();
	}

	/**
	 * Reuses the backend's aggregation, window expansion and DTW solver while
	 * supplying the singleton path that its radius-zero recursion cannot allocate.
	 */
	private static ExpandedResWindow zeroRadiusWindow(TimeSeries first, TimeSeries second) {
		PAA smallFirst = new PAA(first, first.size() / 2);
		PAA smallSecond = new PAA(second, second.size() / 2);
		WarpPath path;
		if (smallFirst.size() == 1 && smallSecond.size() == 1) {
			path = new WarpPath();
			path.addFirst(0, 0);
		} else if (smallFirst.size() <= 2 || smallSecond.size() <= 2) {
			path = DTW.compare(smallFirst, smallSecond, Distances.EUCLIDEAN_DISTANCE).getPath();
		} else {
			path = DTW.compare(smallFirst, smallSecond, zeroRadiusWindow(smallFirst, smallSecond),
					Distances.EUCLIDEAN_DISTANCE).getPath();
		}
		return new ExpandedResWindow(first, second, smallFirst, smallSecond, path, 0);
	}

	@Override
	public String getName() {
		return getClass().getSimpleName();
	}

	@Override
	public String getDescription() {
		return "Dynamic Time Warping distance measure";
	}

	public int getRadius() {
		return radius;
	}

	public void setRadius(int radius) {
		this.radius = radius;
	}
}
