package com.github.TKnudsen.DMandML.model.distanceMeasure.Double;

import java.util.ArrayList;
import java.util.List;
import java.util.Objects;

import org.apache.commons.math3.optim.MaxIter;
import org.apache.commons.math3.optim.linear.LinearConstraint;
import org.apache.commons.math3.optim.linear.LinearConstraintSet;
import org.apache.commons.math3.optim.linear.LinearObjectiveFunction;
import org.apache.commons.math3.optim.linear.NonNegativeConstraint;
import org.apache.commons.math3.optim.linear.PivotSelectionRule;
import org.apache.commons.math3.optim.linear.Relationship;
import org.apache.commons.math3.optim.linear.SimplexSolver;
import org.apache.commons.math3.optim.nonlinear.scalar.GoalType;

import com.github.TKnudsen.ComplexDataObject.model.distanceMeasure.IDistanceMeasure;
import com.github.TKnudsen.ComplexDataObject.model.distanceMeasure.Double.DoubleDistanceMeasure;
import com.github.TKnudsen.ComplexDataObject.model.distanceMeasure.Double.EuclideanDistanceMeasure;

/**
 * <p>
 * Computes mean optimal transport cost between equally weighted samples of two
 * equally sized curves. Values become [time, amplitude] points on the uniform
 * time grid i / (n - 1), or time zero for a single sample. Amplitudes are not
 * normalized. The configurable CDO ground distance controls time/amplitude
 * scaling; the default is Euclidean distance. Matching may cross chronological
 * order, unlike DTW. This recovers ToolsLib's curve-transport idea rather than
 * its defective recursive solver or CDO's distinct histogram-mass distance.
 * </p>
 * <p>
 * Commons Math's SimplexSolver solves the balanced assignment relaxation using
 * n squared variables and dense constraints with cubic storage. Use for small
 * sampled curves, not full recordings. Requests whose conservative dense-storage
 * estimate exceeds half the JVM maximum heap are rejected before LP allocation.
 * All per-comparison state is local.
 * Inputs must be finite, nonempty and equally sized; ground costs must be finite
 * and nonnegative. Solver failures are propagated rather than approximated.
 * </p>
 *
 * @version 1.01
 * @since 2011
 */
public class CurveTransportDistance extends DoubleDistanceMeasure {

	private static final long serialVersionUID = 1L;

	private final IDistanceMeasure<double[]> groundDistance;

	public CurveTransportDistance() {
		this(new EuclideanDistanceMeasure());
	}

	/**
	 * @param groundDistance distance between [time, amplitude] points; for example,
	 *		CDO's weighted Euclidean distance with weights in that coordinate order
	 */
	public CurveTransportDistance(IDistanceMeasure<double[]> groundDistance) {
		this.groundDistance = Objects.requireNonNull(groundDistance);
	}

	@Override
	public double getDistance(double[] first, double[] second) {
		Objects.requireNonNull(first, "First curve");
		Objects.requireNonNull(second, "Second curve");
		if (first.length == 0 || first.length != second.length)
			throw new IllegalArgumentException("Curves must be nonempty and have equal sample counts");
		int count = first.length;
		long variableCount = (long) count * count;
		// Constraint vectors, normalized copies and the solver tableau coexist.
		double estimatedBytes = 3.0 * (2.0 * count - 1) * (variableCount + 3.0 * count) * Double.BYTES;
		if (variableCount > Integer.MAX_VALUE || estimatedBytes > Runtime.getRuntime().maxMemory() / 2.0)
			throw new IllegalArgumentException("Dense curve transport exceeds its memory budget; resample the curves");
		int variables = (int) variableCount;
		double[][] firstPoints = new double[count][2];
		double[][] secondPoints = new double[count][2];
		for (int i = 0; i < count; i++) {
			if (!Double.isFinite(first[i]) || !Double.isFinite(second[i]))
				throw new IllegalArgumentException("Curve samples must be finite");
			double time = count == 1 ? 0 : i / (double) (count - 1);
			firstPoints[i][0] = secondPoints[i][0] = time;
			firstPoints[i][1] = first[i];
			secondPoints[i][1] = second[i];
		}

		double[] costs = new double[variables];
		double scale = 0, diagonalCost = 0;
		for (int i = 0; i < count; i++) {
			for (int j = 0; j < count; j++) {
				double cost = groundDistance.getDistance(firstPoints[i], secondPoints[j]);
				if (!Double.isFinite(cost) || cost < 0)
					throw new IllegalArgumentException("Ground distance must return finite, nonnegative costs");
				costs[i * count + j] = cost;
				scale = Math.max(scale, cost);
				if (i == j)
					diagonalCost += cost;
			}
		}
		// Zero-cost identity matching is already optimal for nonnegative costs.
		if (diagonalCost == 0)
			return 0;
		if (count == 1)
			return costs[0];

		// Common positive scaling preserves the optimum and controls numerical range.
		for (int i = 0; i < costs.length; i++)
			costs[i] /= scale;
		List<LinearConstraint> constraints = new ArrayList<>(2 * count - 1);
		for (int row = 0; row < count; row++) {
			double[] coefficients = new double[variables];
			for (int column = 0; column < count; column++)
				coefficients[row * count + column] = 1;
			constraints.add(new LinearConstraint(coefficients, Relationship.EQ, 1));
		}
		// The final column sum is implied by all row sums and the other columns.
		for (int column = 0; column < count - 1; column++) {
			double[] coefficients = new double[variables];
			for (int row = 0; row < count; row++)
				coefficients[row * count + column] = 1;
			constraints.add(new LinearConstraint(coefficients, Relationship.EQ, 1));
		}
		var solution = new SimplexSolver(1e-10, 10, 1e-12).optimize(
				new MaxIter(100_000), new LinearObjectiveFunction(costs, 0),
				new LinearConstraintSet(constraints), GoalType.MINIMIZE,
				new NonNegativeConstraint(true), PivotSelectionRule.DANTZIG);
		double[] plan = solution.getPoint();
		double[] rowSums = new double[count], columnSums = new double[count];
		for (int i = 0; i < plan.length; i++) {
			if (!Double.isFinite(plan[i]) || plan[i] < -1e-7)
				throw new IllegalStateException("Solver returned an invalid transport plan");
			rowSums[i / count] += plan[i];
			columnSums[i % count] += plan[i];
		}
		for (int i = 0; i < count; i++)
			if (Math.abs(rowSums[i] - 1) > 1e-7 || Math.abs(columnSums[i] - 1) > 1e-7)
				throw new IllegalStateException("Solver returned an unbalanced transport plan");
		// Divide before restoring the cost scale to avoid overflowing the total cost.
		return Math.max(0, solution.getValue() / count) * scale;
	}

	@Override
	public String getName() {
		return "Curve Transport Distance";
	}

	@Override
	public String getDescription() {
		return "Mean optimal transport cost between uniform time/amplitude samples; matching need not preserve order";
	}
}
