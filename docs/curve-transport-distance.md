# Curve transport distance

`com.github.TKnudsen.DMandML.model.distanceMeasure.Double.CurveTransportDistance`
recovers the curve-transport idea from ToolsLib's original 2011 implementation.
It does not reuse that implementation's recursive optimizer, mutable solver
state or integer-divided temporal cost. Its original `@since 2011` is retained.

## Contract and reuse

Each input is a finite, nonempty `double[]` of amplitudes. The two curves must
have equal sample counts. Sample i becomes the point `[i / (n - 1), amplitude]`;
a one-sample curve uses time zero. This gives a common normalized time interval,
not absolute timestamps or physical duration. Amplitudes are not standardized.
Irregular timestamps and unequal sample counts need explicit preparation by
the caller. The distance does not resample silently.

Every sample has equal mass. The result is the minimum **mean** cost of matching
the two point sets, not the total cost returned by the old ToolsLib routine.
Matching may cross chronological order: this is optimal assignment, not DTW.
Negative amplitudes are valid coordinates and are not interpreted as histogram
mass. CDO's existing histogram Earth Mover distance is unchanged.

The default point cost is CDO's existing array Euclidean distance:

```java
CurveTransportDistance distance = new CurveTransportDistance();
double cost = distance.getDistance(firstCurve, secondCurve);
```

Time/amplitude scaling is configured through an existing CDO distance:

```java
CurveTransportDistance distance = new CurveTransportDistance(
        new WeightedEuclideanDistanceMeasure(List.of(4.0, 1.0)));
```

The weights multiply squared coordinate differences: the first controls time
and the second amplitude. No new point-distance formula was introduced.
The existing `NumericalFeatureVectorDistanceMeasure` adapter can wrap this
distance when vector coordinates deliberately represent an ordered curve.

## Optimization and limitations

Commons Math's existing `SimplexSolver` solves the balanced linear assignment
relaxation. Row and column mass constraints, nonnegative flows, and nonnegative
finite ground costs define the problem. One redundant column equality is omitted.
The output transport plan is checked for finite, nonnegative and balanced flow
within floating-point tolerance. Small cases are compared with exhaustive
permutation search in regression tests.

The final implementation uses Commons Math's Dantzig pivot rule. The initial
Bland setting stalled at the iteration limit on the real benchmark curves from
32 samples upward. Dantzig completed those cases without relaxing the distance
or regression assertions. Solver iteration and numerical failures are propagated;
the implementation does not return an unverified approximation.

There are n squared LP variables and approximately 2n constraints. Commons Math
stores dense constraint vectors and a dense tableau, giving cubic storage.
A conservative estimate for three coexisting dense representations must fit
within half the JVM's maximum heap; otherwise an `IllegalArgumentException`
asks the caller to resample. This estimate is a protective budget, not a promise
that every admitted request is inexpensive. The iteration limit is 100,000.

Use roughly 32-64 sampled points initially. Do not run comparisons on the Swing
event thread. Whole recordings or all-pairs analyses can be expensive even with
this sampling. A specialized assignment solver would be the next optimization
if a real application needs substantially larger curves; no new dependency or
handwritten assignment algorithm was introduced here.

## Real-data benchmark

Measured on this workstation using Temurin Java 21.0.11 and a separate JVM with
`-Xmx768m`. Input trajectories were pelvis-centered left-wrist X coordinates from:

- `HDM_bd_jumpingJack1Reps_001_120.C3D`: 141 original frames.
- `HDM_bd_jumpingJack1Reps_002_120.C3D`: 130 original frames.

The existing motion-capturing reader and `MotionDataModelLoader` prepared the
recordings. `MotionSequence.resolveMarkerLabel("LWRA")` resolved the anatomical
marker. Source `POINT:UNITS` was mm; the exported amplitudes were converted to
meters. Linear interpolation onto each benchmark grid was performed only by the
manual benchmark harness, not by the distance implementation. No motion-capturing
dependency was added to DMandML.

| Samples per curve | Time per comparison | Summed peak heap-pool usage | Repetitions |
| --- | ---: | ---: | ---: |
| 16 | 4.7 ms median | 11.0 MiB | 3 |
| 32 | 24.5 ms median | 27.0 MiB | 3 |
| 64 | 299.5 ms median | 65.4 MiB | 3 |
| 128 | 14,275 ms | 300.8 MiB | 1 completed run |
| 256 | Rejected by memory budget | No dense LP allocated | 1 attempted run |

The 128-sample case also completed two earlier comparisons in 15,858 and
15,632 ms; that three-repetition process was stopped at its 35-second external
timeout. The separate one-repetition process above completed normally. The
initial implementation without the memory guard exhausted the 768 MiB heap at
256 samples, motivating the explicit rejection. Timings are observations, not
cross-machine guarantees or unit-test thresholds. Memory is the sum of heap-pool
peak usages reported by the JVM, not process resident memory.

The successful costs at 16, 32, 64 and 128 samples were checked independently
using SciPy 1.18.1's `linear_sum_assignment`; agreement was within 4e-13 after
rounding the Java benchmark output. Costs were approximately 0.006396, 0.006420,
0.006407 and 0.006400 respectively. Python is used only for this independent
validation, not by the Java implementation.

## Repeating the benchmark

`CurveTransportDistanceBenchmark` is a manual main class under `src/test/java`,
excluded from normal test discovery by its name. It takes:

1. A CSV file containing exactly two rows, one comma-separated amplitude
   trajectory per row. The rows may have different original lengths.
2. The common requested sample count.
3. An optional repetition count, defaulting to three.

With the compiled test and main classes and Maven dependencies on the classpath:

```text
java -Xmx768m -cp <test-classes;classes;dependencies> com.github.TKnudsen.DMandML.model.distanceMeasure.CurveTransportDistanceBenchmark trajectories.csv 64 3
```

The harness interpolates both rows, warms up on eight samples, prints each
comparison cost/runtime, and reports minimum/median/maximum runtimes plus heap
pool peaks. Keep a process timeout when exploring larger grids. The raw C3D
files and the locally exported benchmark CSV were not added to this repository.

## Validation and release state

Regression tests cover the independent small-case optimum, normalization,
nonzero temporal costs, crossing matches, CDO weights, repeated/parallel calls,
invalid input, numerical scales, the memory guard, and feature-vector adaptation.
Full Maven verification uses DMandML together with the existing working CDO
dependency in the local validation reactor. CDO source and its existing
behavior were not changed by this implementation. The earlier migration's CDO
release coordination remains necessary before publishing DMandML.
