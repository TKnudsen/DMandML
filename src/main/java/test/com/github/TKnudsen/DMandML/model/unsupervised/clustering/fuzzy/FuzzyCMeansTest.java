package test.com.github.TKnudsen.DMandML.model.unsupervised.clustering.fuzzy;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;

import com.github.TKnudsen.ComplexDataObject.data.features.numericalData.NumericalFeature;
import com.github.TKnudsen.ComplexDataObject.data.features.numericalData.NumericalFeatureVector;
import com.github.TKnudsen.DMandML.data.cluster.featureVector.FeatureVectorCluster;
import com.github.TKnudsen.DMandML.data.cluster.featureVector.numerical.FuzzyNumericalFeatureVectorClusterResult;
import com.github.TKnudsen.DMandML.data.cluster.featureVector.numerical.NumericalFeatureVectorCluster;
import com.github.TKnudsen.DMandML.model.unsupervised.clustering.INumericalClusteringAlgorithm;
import com.github.TKnudsen.DMandML.model.unsupervised.clustering.fuzzy.FuzzyCMeans;

/**
 * <p>
 * Standalone regression checks for fuzzy c-means, numerical edge cases, and
 * compatibility with crisp clustering consumers. Run main without additional
 * test dependencies.
 * </p>
 *
 * @version 1.01
 * @since 2026
 */
public final class FuzzyCMeansTest {

	private static int checks;

	public static void main(String[] args) {
		List<NumericalFeatureVector> data = rows(new double[] { -11, -1 }, new double[] { -10, 0 },
				new double[] { -9, 1 }, new double[] { 9, -1 }, new double[] { 10, 0 }, new double[] { 11, 1 });
		double[][] originalValues = data.stream().map(NumericalFeatureVector::getVector).toArray(double[][]::new);
		FuzzyCMeans model = fit(data, 2, 2, 300);
		FuzzyNumericalFeatureVectorClusterResult result = model.getClusteringResult();
		check(model.isConverged(), "Separated groups should converge");
		check(result.getCluster(data.get(0)) == result.getCluster(data.get(2)), "First group assignment");
		check(result.getCluster(data.get(3)) == result.getCluster(data.get(5)), "Second group assignment");
		check(result.getCluster(data.get(0)) != result.getCluster(data.get(3)), "Groups must be distinct");
		verify(data, result, 2);
		FuzzyNumericalFeatureVectorClusterResult repeat = fit(data, 2, 2, 300).getClusteringResult();
		for (int i = 0; i < data.size(); i++)
			check(Arrays.equals(originalValues[i], data.get(i).getVector()), "Feature values must remain unchanged");
		near(model.getObjectiveValue(), objective(data, result, 2), 1e-10);
		double previousObjective = Double.POSITIVE_INFINITY;
		for (int limit = 1; limit <= 10; limit++) {
			FuzzyCMeans run = fit(data, 2, 2, limit);
			check(run.getObjectiveValue() <= previousObjective + 1e-12, "Further iterations must not increase objective");
			previousObjective = run.getObjectiveValue();
		}
		for (NumericalFeatureVector object : data)
			for (int c = 0; c < result.size(); c++)
				near(result.getMembership(object, result.getClusters().get(c)),
						repeat.getMembership(object, repeat.getClusters().get(c)), 0);
		INumericalClusteringAlgorithm compatible = model;
		check(compatible.getClusteringResult() == result, "Numerical clustering compatibility");
		check(result.getCluster(vector(123, 456)) == null, "Unknown objects have no crisp assignment");
		check(result.retrieveCluster(vector(123, 456)) != null, "Nearest-center retrieval remains available");
		reject(() -> result.getMembership(null, result.getClusters().get(0)));
		reject(() -> result.getMembership(data.get(0), null));
		reject(() -> result.getMembership(vector(123, 456), result.getClusters().get(0)));
		reject(() -> result.getMembership(data.get(0), repeat.getClusters().get(0)));
		immutable(() -> result.getClusters().clear());
		immutable(() -> result.addCluster(result.getClusters().get(0)));
		immutable(() -> result.removeCluster(result.getClusters().get(0)));
		immutable(() -> result.getClusters().get(0).getElements().clear());
		immutable(() -> ((NumericalFeatureVectorCluster) result.getClusters().get(0)).addFeatureVector(data.get(0)));

		List<NumericalFeatureVector> same = rows(new double[] { 5, -2 }, new double[] { 5, -2 },
				new double[] { 5, -2 });
		FuzzyNumericalFeatureVectorClusterResult tied = fit(same, 3, 2, 300).getClusteringResult();
		for (NumericalFeatureVector object : same) {
			check(tied.getCluster(object) == tied.getClusters().get(0), "First cluster wins exact ties");
			near(tied.getMembership(object, tied.getClusters().get(2)), 1.0 / 3, 1e-15);
		}
		check(tied.getClusters().get(1).size() == 0, "Empty crisp cluster is retained");
		near(tied.getClusters().get(1).getCentroid().getData().get(0), 5, 0);
		check(((NumericalFeatureVectorCluster) tied.getClusters().get(1)).getDimensionality() == 2,
				"Empty crisp cluster retains center dimensions");

		List<NumericalFeatureVector> single = rows(new double[] { 1, 3 }, new double[] { 3, 7 });
		FuzzyNumericalFeatureVectorClusterResult mean = fit(single, 1, 2, 300).getClusteringResult();
		near(mean.getClusters().get(0).getCentroid().getData().get(0), 2, 1e-14);
		near(mean.getClusters().get(0).getCentroid().getData().get(1), 5, 1e-14);
		verify(single, mean, 2);
		near(fit(single, 1, 2, 300).getObjectiveValue(), 10, 1e-12);
		near(fit(rows(new double[] { -1e150 }, new double[] { 1e150 }), 1, 2, 300).getObjectiveValue()
				/ 2e300, 1, 1e-12);
		check(fit(rows(new double[] { -Double.MAX_VALUE }, new double[] { Double.MAX_VALUE }), 1, 2, 300)
				.getObjectiveValue() == Double.POSITIVE_INFINITY, "Unrepresentable objective reports overflow");
		near(fit(rows(new double[] { -1e-300 }, new double[] { 1e-300 }), 1, 2, 300).getObjectiveValue(), 0, 0);
		List<NumericalFeatureVector> tinyDistances = rows(new double[] { 0 }, new double[] { 1e-200 },
				new double[] { 1 });
		FuzzyCMeans tinyModel = fit(tinyDistances, 3, 2, 300);
		check(tinyModel.getClusteringResult().getCluster(tinyDistances.get(0))
				!= tinyModel.getClusteringResult().getCluster(tinyDistances.get(1)),
				"Tiny nonzero distances must not be treated as coincident");
		near(tinyModel.getObjectiveValue(), 0, 0);
		List<NumericalFeatureVector> groups = new ArrayList<>();
		for (int group = -1; group <= 1; group++)
			for (int i = 0; i < 20; i++)
				groups.add(vector(group * 100 + i * 0.01, group * 100));
		for (int seed = 0; seed < 5; seed++) {
			FuzzyCMeans spread = new FuzzyCMeans(3, 2, 300, 1e-8, seed);
			spread.setFeatureVectors(groups);
			spread.calculateClustering();
			var grouping = spread.getClusteringResult();
			check(grouping.getCluster(groups.get(0)) != grouping.getCluster(groups.get(20))
					&& grouping.getCluster(groups.get(20)) != grouping.getCluster(groups.get(40))
					&& grouping.getCluster(groups.get(0)) != grouping.getCluster(groups.get(40)),
					"Spread initialization must recover the three separated groups");
			for (int i = 0; i < groups.size(); i++)
				check(grouping.getCluster(groups.get(i)) == grouping.getCluster(groups.get((i / 20) * 20)),
						"Each separated group must remain together");
		}
		verify(data, fit(data, 2, Math.nextUp(1.0), 300).getClusteringResult(), Math.nextUp(1.0));
		verify(data, fit(data, 2, 1000, 300).getClusteringResult(), 1000);
		FuzzyCMeans limited = fit(data, 2, 2, 1);
		check(limited.getIterations() == 1 && !limited.isConverged(), "Iteration limit is honored");
		verify(data, limited.getClusteringResult(), 2);
		for (double magnitude : new double[] { 1e-300, Double.MAX_VALUE }) {
			List<NumericalFeatureVector> extremes = rows(new double[] { -magnitude }, new double[] { magnitude });
			FuzzyNumericalFeatureVectorClusterResult stable = fit(extremes, 1, 2, 300).getClusteringResult();
			near(stable.getClusters().get(0).getCentroid().getData().get(0), 0, 0);
			verify(extremes, stable, 2);
		}

		reject(() -> new FuzzyCMeans(0));
		reject(() -> new FuzzyCMeans(2, 1, 100, 1e-6, 17));
		reject(() -> new FuzzyCMeans(2, Double.NaN, 100, 1e-6, 17));
		reject(() -> new FuzzyCMeans(2, 2, 0, 1e-6, 17));
		reject(() -> new FuzzyCMeans(2, 2, 100, 0, 17));
		reject(() -> model.setFeatureVectors(null));
		reject(() -> model.setFeatureVectors(List.of()));
		reject(() -> model.setFeatureVectors(Arrays.asList(data.get(0), null)));
		reject(() -> model.setFeatureVectors(List.of(data.get(0), data.get(0))));
		reject(() -> model.setFeatureVectors(List.of(data.get(0), data.get(0).clone())));
		reject(() -> fit(rows(new double[] {}, new double[] {}), 2, 2, 300));
		reject(() -> fit(rows(new double[] { 1 }, new double[] { 1, 2 }), 2, 2, 300));
		reject(() -> fit(rows(new double[] { Double.NaN }, new double[] { 1 }), 2, 2, 300));
		reject(() -> fit(rows(new double[] { Double.POSITIVE_INFINITY }, new double[] { 1 }), 2, 2, 300));
		List<NumericalFeatureVector> copied = new ArrayList<>(single);
		model.setFeatureVectors(copied);
		copied.clear();
		check(model.getClusteringResult() == null && model.getIterations() == 0
				&& Double.isNaN(model.getObjectiveValue()), "Input change resets the result and objective");
		model.calculateClustering();
		check(model.getClusteringResult() != null, "Input list is copied");
		single.get(0).setVector(new double[] { Double.NaN, 3 });
		reject(model::calculateClustering);
		check(model.getClusteringResult() == null && Double.isNaN(model.getObjectiveValue()),
				"Failure must not expose a stale result or objective");

		List<NumericalFeatureVector> object = List.of(vector(1));
		double[][] memberships = { { 0.5, 0.5 } };
		double[][] centers = { { 0 }, { 2 } };
		FuzzyNumericalFeatureVectorClusterResult snapshot = new FuzzyNumericalFeatureVectorClusterResult(object,
				memberships, centers);
		memberships[0][0] = 0;
		centers[0][0] = 999;
		near(snapshot.getMembership(object.get(0), snapshot.getClusters().get(0)), 0.5, 0);
		near(snapshot.getClusters().get(0).getCentroid().getData().get(0), 0, 0);
		reject(() -> new FuzzyNumericalFeatureVectorClusterResult(object, new double[][] { { 0.2, 0.2 } }, centers));
		reject(() -> new FuzzyNumericalFeatureVectorClusterResult(object, new double[][] { { Double.NaN, 1 } }, centers));
		reject(() -> new FuzzyNumericalFeatureVectorClusterResult(List.of(object.get(0), object.get(0).clone()),
				new double[][] { { 0.5, 0.5 }, { 0.5, 0.5 } }, centers));
		System.out.println("FuzzyCMeans: " + checks + " regression checks passed.");
	}

	private static double objective(List<NumericalFeatureVector> data,
			FuzzyNumericalFeatureVectorClusterResult result, double fuzziness) {
		double objective = 0;
		for (NumericalFeatureVector object : data)
			for (FeatureVectorCluster<NumericalFeatureVector> cluster : result) {
				double squaredDistance = 0;
				for (int d = 0; d < object.getSize(); d++) {
					double difference = object.get(d) - cluster.getCentroid().getData().get(d);
					squaredDistance += difference * difference;
				}
				objective += Math.pow(result.getMembership(object, cluster), fuzziness) * squaredDistance;
			}
		return objective;
	}

	private static void verify(List<NumericalFeatureVector> data, FuzzyNumericalFeatureVectorClusterResult result,
			double fuzziness) {
		int assigned = 0;
		for (FeatureVectorCluster<NumericalFeatureVector> cluster : result) {
			assigned += cluster.size();
			for (int d = 0; d < data.get(0).getSize(); d++) {
				double maximum = 0;
				for (NumericalFeatureVector object : data)
					maximum = Math.max(maximum, result.getMembership(object, cluster));
				if (maximum == 0)
					continue;
				double sum = 0;
				double weighted = 0;
				for (NumericalFeatureVector object : data) {
					double weight = Math.pow(result.getMembership(object, cluster) / maximum, fuzziness);
					sum += weight;
					weighted += weight * object.get(d);
				}
				double actual = cluster.getCentroid().getData().get(d);
				check(Double.isFinite(actual), "Centers must remain finite");
				near(actual, weighted / sum, Math.max(1e-12, Math.abs(actual) * 1e-12));
			}
		}
		check(assigned == data.size(), "Every object must have one crisp assignment");
		for (NumericalFeatureVector object : data) {
			double sum = 0;
			int best = 0;
			for (int c = 0; c < result.size(); c++) {
				double value = result.getMembership(object, result.getClusters().get(c));
				check(Double.isFinite(value) && value >= 0 && value <= 1, "Membership range");
				sum += value;
				if (value > result.getMembership(object, result.getClusters().get(best)))
					best = c;
			}
			near(sum, 1, 1e-14);
			check(result.getClusterIndex(object) == best, "Crisp assignment follows maximum membership");
			check(result.getCluster(object).contains(object), "Crisp cluster elements agree with assignment");
		}
	}

	private static FuzzyCMeans fit(List<NumericalFeatureVector> data, int k, double fuzziness, int iterations) {
		FuzzyCMeans model = new FuzzyCMeans(k, fuzziness, iterations, 1e-8, 17);
		model.setFeatureVectors(data);
		model.calculateClustering();
		return model;
	}

	private static List<NumericalFeatureVector> rows(double[]... values) {
		List<NumericalFeatureVector> data = new ArrayList<>();
		for (double[] row : values)
			data.add(vector(row));
		return data;
	}

	private static NumericalFeatureVector vector(double... values) {
		NumericalFeatureVector vector = new NumericalFeatureVector(new NumericalFeature[0]);
		vector.setVector(values);
		return vector;
	}

	private static void near(double actual, double expected, double tolerance) {
		check(Double.isFinite(actual) && Double.isFinite(expected) && Math.abs(actual - expected) <= tolerance,
				"Expected " + expected + ", got " + actual);
	}

	private static void check(boolean condition, String message) {
		checks++;
		if (!condition)
			throw new AssertionError(message);
	}

	private static void reject(Runnable action) {
		try {
			action.run();
		} catch (IllegalArgumentException expected) {
			checks++;
			return;
		}
		throw new AssertionError("Expected IllegalArgumentException");
	}

	private static void immutable(Runnable action) {
		try {
			action.run();
		} catch (UnsupportedOperationException expected) {
			checks++;
			return;
		}
		throw new AssertionError("Expected UnsupportedOperationException");
	}
}
