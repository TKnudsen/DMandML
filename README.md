# DMandML

A Java library of data mining and machine learning building blocks --
classification, regression, clustering, outlier detection, dimensionality
reduction, active learning, and the distance measures and evaluation
machinery that tie them together. Builds on
[ComplexDataObject](https://github.com/TKnudsen/ComplexDataObject) and
[statistics](https://github.com/TKnudsen/statistics).

Many algorithms wrap [Weka](https://www.cs.waikato.ac.nz/ml/weka/) and
[ELKI](https://elki-project.github.io/) implementations behind a consistent,
generic API, rather than requiring each caller to deal with those libraries'
own data shapes directly.

## Installation and build

The current source targets **DMandML 0.1.0**, requires **Java 21** and builds with Maven.
Version 0.1.0 is being prepared for publication; it is not yet a published Maven Central release.
The latest historical Central release is 0.0.4.

The source currently depends on the prepared `complex-data-object:0.3.2` and
`statistics:0.1.0`. CDO 0.3.2 is not published yet; until it is available,
validate DMandML and the matching CDO sources together in a Maven reactor.
FastDTW uses `com.github.davidmoten:fastdtw:0.1` from Maven Central, with compatibility
handling for singleton paths and radius-zero recursion. See
[distance backend compatibility](docs/distance-backend-compatibility.md).
The `TSNE` adapter uses `de.javagl:bh-tsne:0.0.1` from Maven Central, preserving column
standardization and item metadata. Its default random seed makes repeated fits reproducible;
coordinates can differ from the former t-SNE backend.

```bash
git clone https://github.com/TKnudsen/DMandML.git
cd DMandML
mvn clean verify
```

This compiles the library, runs its tests and builds the main, source and Javadoc JARs in `target/`.
Run `mvn clean install` to install the current version in your local Maven repository for use by other projects:

```xml
<dependency>
  <groupId>com.github.tknudsen</groupId>
  <artifactId>dm-and-ml</artifactId>
  <version>0.1.0</version>
</dependency>
```

## Usage

Once the dependency above is available in your Java 21 Maven project, save this as
`src/main/java/QuickStart.java`. This example finds the two numbers closest to 5,
using absolute difference as the distance measure:

```java
import java.util.List;

import com.github.TKnudsen.DMandML.model.retrieval.kNN.KNN;

public class QuickStart {
    public static void main(String[] args) {
        KNN<Double> search = new KNN<>(2, (a, b) -> Math.abs(a - b), List.of(1.0, 4.0, 10.0));
        for (var neighbor : search.retrieveNeighbors(5.0)) {
            System.out.println(neighbor.getKey() + " (distance " + neighbor.getValue() + ")");
        }
    }
}
```

Run `QuickStart.main` in your IDE, or run this in your example project's directory:

```bash
mvn compile org.codehaus.mojo:exec-maven-plugin:3.6.4:java -Dexec.mainClass=QuickStart
```

The example prints these neighbors in increasing distance order:

```text
4.0 (distance 1.0)
1.0 (distance 4.0)
```

`KNN<T>` also accepts your own item types and distance functions through
`ToDoubleBiFunction<? super T, ? super T>`. It returns each neighbor with its distance;
an item equal to the query is excluded from the result.

## Supervised Learning

- **Classification** (`model.supervised.classifier`) -- `IClassifier` /
  `INumericalDataClassifier` / `IMixedDataClassifier` define the contract;
  `WekaClassifierWrapper` adapts any Weka classifier to it.
  Ready-to-use implementations include `RandomForest`, `AdaBoost`,
  `BayesNet`, `GaussianProcesses`, `NaiveBayesMultinomial`,
  `DecorateClassifier`, `MINNDClassifier`, `LibSVMClassifier`, and SVM
  variants (`SVMLinearClassifier`, `SVMPolynomialClassifier`, `SMOSVN`).
- **Regression** (`model.supervised.regression`) -- parallel
  `numericFeatures`/`mixedFeatures` implementations of `LinearRegression`,
  `M5P`, `REPTree`, `RandomTree`, `DecisionStump`, `ZeroR`.
- **Evaluation** (`model.supervised.evaluation`) -- `IModelEvaluation` /
  `KFoldCrossValidation` for model assessment; `IPerformanceMeasure` and its
  classification-specific implementations for scoring predictions.

## Unsupervised Learning

- **Clustering** (`model.unsupervised.clustering`) -- `KMeans`, `XMeans`,
  `DBScan`, `OPTICS`, `HierarchicalClustering` (with configurable
  `LinkageStrategy`), `AffinityPropagation`, `ExpectationMaximization`,
  `Canopy`, `FarthestFirst`, `Cobweb`. Cluster quality is assessed via
  `clusterValidity` measures (e.g. `SilhouetteClusterValidityMeasure`,
  `ClusterCompactnessMeasure`); `splitting.MaximumDistanceSplitting` divides
  an existing cluster further.
- **Outlier detection** (`model.unsupervised.outliers`) -- distance-,
  density-, and angle-based detectors: `LocalOutlierFactorOutlierAnalysis`,
  `KNNOutlierAnalysis`, `DistanceBasedOutlierAnalysis`,
  `DensityBasedOutlierAnalysis`, `AngleBasedOutlierDetection`,
  `AggarwalYuNaiveOutlierAnalysis`, `LocalIsolationCoefficientOutlierAnalysis`,
  `DynamicWindowOutlierFactorOutlierAnalysis`, `MedianAbsoluteDeviation`.

## Semi-Supervised: Active Learning

`model.semiSupervised.activeLearning` -- one package per query strategy
family, all selecting the next-most-informative unlabeled instance(s) for a
human/oracle to label:

- **Uncertainty sampling** -- `EntropyBasedActiveLearning`,
  `SmallestMarginActiveLearning`, `LeastSignificantConfidence`,
  `SimpsonsDiversityActiveLearningModel`.
- **Query by committee** -- `AbstractQueryByCommitteeActiveLearning` and
  variants scoring committee disagreement differently: `VoteEntropyQueryByCommittee`,
  `VoteComparisonQueryByCommittee`, `KullbackLeiblerQueryByCommittee`,
  `ProbabilityDistanceBasedQueryByCommittee`, `ActiveDecorateQueryByCommittee`.
- **Expected error/loss reduction** -- `Expected01LossReduction`,
  `ExpectedLogLossReduction`.
- **Expected information gain** -- `ExpectedInformationGainActiveLearning`.
- **Variance reduction** -- `ExpectedVarianceReductionActiveLearning`.
- **Density weighting** -- `InformationDensityActiveLearning`.

## Dimensionality Reduction

`model.transformations.dimensionalityReduction` -- `PCA`, `FLD` (Fisher's
Linear Discriminant, plus `FLDs` for the multi-class case), `MDS` and
`FastMDS` (with a `generic.GenericMDS` variant decoupled from a specific
distance measure), `TSNE` and `BhTSNE` (Barnes-Hut approximation).

## Distance Measures and Matrices

- `model.distanceMeasure` -- distance functions over `Double`, feature
  vectors, and clusters, used throughout the classifiers, clustering
  algorithms, and retrieval below.
- `data.distanceMatrix` -- `AggregationDistanceMatrix` combines multiple
  distance measures/matrices into one, for algorithms that need a single
  aggregated notion of distance across heterogeneous features.

## Retrieval

`model.retrieval` -- `IRetrievalAlgorithm` is the shared contract;
`kNN.KNN` and `epsilon.EpsilonNeighbors` are the two neighbor-retrieval
strategies built on it.

## ELKI Interop

`data.elki` -- `ELKIDataWrapper` bridges this library's data representations
into ELKI's, so ELKI-based algorithms (e.g. `OPTICS`) can be used without
hand-converting data shapes at every call site.

## Contributing

Report bugs and suggest improvements through [GitHub Issues](https://github.com/TKnudsen/DMandML/issues).
For code changes, open a pull request with a focused description and run `mvn clean verify` before submitting.
Follow the existing Java style and add regression coverage for bug fixes.

## Maintainer release build

Ordinary builds require no signing key or publishing credentials. The `release` profile adds GPG signing.
Use the `release` profile for a signed verification build:

```bash
mvn -Prelease clean verify
```

This builds, tests and signs the release artifacts without uploading them. Signing uses the maintainer's
GPG installation and key; configure these outside the repository in Maven settings and the GPG keyring.

Before publication, verify that the release dependency versions expose all APIs used by this source.
A successful multi-project source build does not establish compatibility with previously published binaries.

When those prerequisites are satisfied, `mvn -Prelease clean deploy` uploads the signed artifacts to
Central Portal using the `central` server credentials from Maven settings. Automatic publication is disabled;
the validated deployment requires manual publication in the Portal. Do not put tokens or passphrases in this repository.

## License

DMandML is released under the Apache License 2.0. See [LICENSE](LICENSE).

## Citation

If you use DMandML in research, please cite the software using the metadata in
[CITATION.cff](CITATION.cff). It credits the named authors and the collective
DMandML contributors. On GitHub, use **Cite this repository** to obtain a formatted citation.
