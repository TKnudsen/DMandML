package com.github.TKnudsen.DMandML.model.distanceMeasure.Double;

import com.github.TKnudsen.ComplexDataObject.model.distanceMeasure.Double.DoubleDistanceMeasure;

/**
 * <p>
 * Preserves the historical spherical-coordinate distance on the first three
 * Cartesian components. Computes the Euclidean difference of polar angles and
 * wrapped azimuths in radians, rather than the conventional angle between vectors.
 * Additional components are ignored, as in the original backend.
 * </p>
 *
 * @version 1.0
 * @since 2019
 */
public class AngularDistance extends DoubleDistanceMeasure {

	private static final long serialVersionUID = -5013586463338851442L;

	@Override
	public double getDistance(double[] o1, double[] o2) {
		if (o1 == null || o2 == null)
			throw new NullPointerException(getName() + ": given array was null");

		double thetaDifference = Math.abs(theta(o1) - theta(o2));
		double phiDifference = Math.abs(phi(o1) - phi(o2));
		if (phiDifference > Math.PI)
			phiDifference = 2 * Math.PI - phiDifference;
		double squared = thetaDifference * thetaDifference + phiDifference * phiDifference;
		return squared == 0 ? squared : Math.sqrt(squared);
	}

	private static double theta(double[] values) {
		return Math.atan2(Math.sqrt(values[0] * values[0] + values[1] * values[1]), values[2]);
	}

	private static double phi(double[] values) {
		double phi = Math.atan2(values[1], values[0]);
		return phi < 0 ? phi + 2 * Math.PI : phi;
	}

	@Override
	public String getName() {
		return "Angular Distance";
	}
}
