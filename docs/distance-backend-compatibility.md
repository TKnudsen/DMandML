# Distance backend compatibility

DMandML's public cosine, angular and FastDTW wrappers no longer require Java-ML.
Their existing class names and public methods remain available. Array-based
distances can also be used through CDO's `NumericalFeatureVectorDistanceMeasure`.

## Cosine distance

The DMandML wrapper delegates to CDO's signed cosine distance and caps the result
at one. Thus opposite vectors still have distance 1 in this compatibility wrapper,
while CDO's canonical `CosineDistance` returns 2. Zero-norm inputs remain undefined
(`NaN`); null inputs fail and unequal dimensions are rejected.

CDO's rescaling avoids overflow and underflow in cases where the former backend
produced an undefined result. Results near floating-point limits are deliberately
more stable; bitwise equality with the former cosine arithmetic is not promised.

## Historical angular distance

`AngularDistance` preserves the former spherical-coordinate calculation on the
first three Cartesian components. It computes the Euclidean difference of polar
angles and wrapped azimuths, in radians. Further components are ignored; shorter
arrays fail. The historical treatment of zero vectors is retained.

This is different from the angle between arbitrary-dimensional vectors. In
particular, de.javagl's angular distance computes `acos(cosineSimilarity) / PI` and
cannot replace this wrapper without changing its meaning. The compatibility
calculation is small and uses only `Math` operations.

The original 2019 introduction is recorded in Git history. FastDTW retains its
original 2016 year, and cosine retains 2019.

## FastDTW

The wrapper now uses `com.github.davidmoten:fastdtw:0.1` from Maven Central.
Scalar samples are placed at their array indices, exactly as in the previous
backend. Costs remain accumulated rather than normalized by path length. Radius
updates affect the next calculation, and negative radii are evaluated as zero
while the configured value remains available from `getRadius()`.

The standalone backend has a path-capacity defect for singleton pairs. At radius
zero, recursive aggregation can also reach that case. The wrapper supplies the
singleton cost/path and otherwise reuses the backend's PAA aggregation,
`ExpandedResWindow` and DTW solver APIs. It does not substitute unrestricted DTW
for radius-zero FastDTW or raise the requested radius.

Before replacement, a comparison against the bundled Java-ML 0.1.7 artifact covered
4,704 cases: lengths 1 through 129 (including odd and unequal lengths), constant,
periodic, random integer and random floating-point samples, and radii -1, 0, 1, 2,
4 and 10. All adapted FastDTW results were bitwise equal. This is compatibility
evidence for that corpus, not a proof for every possible input.

The test resource `src/test/resources/distance/fastdtw-legacy.tsv` retains 216
representative results captured from Java-ML before removal. It contains only
input samples, radii and expected costs; tests do not depend on Java-ML. Additional
tests cover radius changes, feature-vector adapters and invalid inputs. The
TimeSeriesLib consumer tests retain their previous radius-sensitive results.

## Build and dependency resolution

The obsolete Java-ML Maven dependency, bundled artifact and checkout-local Maven
profile have been removed. The replacement FastDTW artifact has no runtime
dependencies of its own. The release profile is selected with `-Prelease`.

This source uses newly added CDO distance APIs and now declares CDO 0.3.2.
That version is prepared but not published yet. Validate both projects together
in a Maven reactor until CDO 0.3.2 is available. The published CDO 0.3.1 binary
does not contain the new APIs and must remain unchanged.
