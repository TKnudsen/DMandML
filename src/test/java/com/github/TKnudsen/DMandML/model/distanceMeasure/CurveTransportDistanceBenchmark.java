package com.github.TKnudsen.DMandML.model.distanceMeasure;

import java.lang.management.ManagementFactory;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Arrays;
import java.util.Locale;

import com.github.TKnudsen.DMandML.model.distanceMeasure.Double.CurveTransportDistance;

/**
 * <p>
 * Manual benchmark for curve transport on two supplied trajectories. The input
 * file has two rows of comma-separated amplitudes, which are independently
 * interpolated onto the same requested sample grid. Run outside the unit suite
 * in a heap-limited JVM; this is a measurement tool, not a timing assertion.
 * </p>
 *
 * @version 1.0
 * @since 2026
 */
public class CurveTransportDistanceBenchmark {

	public static void main(String[] args) throws Exception {
		if (args.length < 2)
			throw new IllegalArgumentException("Arguments: two-row CSV file, samples, optional repetitions");
		var lines = Files.readAllLines(Path.of(args[0]));
		if (lines.size() != 2)
			throw new IllegalArgumentException("Expected two rows of comma-separated amplitudes");
		int count = Integer.parseInt(args[1]);
		int repetitions = args.length > 2 ? Integer.parseInt(args[2]) : 3;
		if (count < 1 || repetitions < 1)
			throw new IllegalArgumentException("Samples and repetitions must be positive");
		double[] rawFirst = parse(lines.get(0)), rawSecond = parse(lines.get(1));
		double[] first = resample(rawFirst, count), second = resample(rawSecond, count);
		var distance = new CurveTransportDistance();
		distance.getDistance(resample(rawFirst, 8), resample(rawSecond, 8));
		var pools = ManagementFactory.getMemoryPoolMXBeans().stream()
				.filter(pool -> pool.getType() == java.lang.management.MemoryType.HEAP).toList();
		pools.forEach(pool -> pool.resetPeakUsage());
		double[] milliseconds = new double[repetitions];
		double result = Double.NaN;
		for (int run = 0; run < repetitions; run++) {
			long start = System.nanoTime();
			double current = distance.getDistance(first, second);
			milliseconds[run] = (System.nanoTime() - start) / 1e6;
			if (run > 0 && Math.abs(current - result) > 1e-8)
				throw new AssertionError("Repeated benchmark results disagree");
			result = current;
			System.out.printf(Locale.ROOT, "RUN samples=%d repetition=%d cost=%.10g elapsed_ms=%.3f%n",
					count, run + 1, result, milliseconds[run]);
		}
		Arrays.sort(milliseconds);
		double peakMiB = pools.stream().mapToLong(pool -> pool.getPeakUsage().getUsed()).sum() / 1048576.0;
		System.out.printf(Locale.ROOT,
				"RESULT samples=%d repetitions=%d cost=%.10g min_ms=%.3f median_ms=%.3f max_ms=%.3f peak_heap_pools_mib=%.1f%n",
				count, repetitions, result, milliseconds[0], milliseconds[repetitions / 2],
				milliseconds[repetitions - 1], peakMiB);
	}

	private static double[] parse(String line) {
		return Arrays.stream(line.split(",")).mapToDouble(Double::parseDouble).toArray();
	}

	private static double[] resample(double[] input, int count) {
		if (input.length == 0)
			throw new IllegalArgumentException("Trajectory is empty");
		double[] result = new double[count];
		for (int i = 0; i < count; i++) {
			double position = count == 1 ? 0 : i * (input.length - 1.0) / (count - 1.0);
			int lower = (int) position, upper = Math.min(lower + 1, input.length - 1);
			double fraction = position - lower;
			result[i] = input[lower] * (1 - fraction) + input[upper] * fraction;
		}
		return result;
	}
}
