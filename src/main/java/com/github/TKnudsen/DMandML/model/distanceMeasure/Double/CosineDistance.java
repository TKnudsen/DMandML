package com.github.TKnudsen.DMandML.model.distanceMeasure.Double;

import com.github.TKnudsen.ComplexDataObject.model.distanceMeasure.Double.DoubleDistanceMeasure;

/**
 * <p>
 * Preserves Java-ML's legacy cosine distance, which clips negative similarities
 * to zero before subtracting from one. Opposite vectors therefore have distance
 * one, rather than the conventional distance two returned by CDO's CosineDistance.
 * Retained for compatibility; use CDO for the conventional signed definition.
 * </p>
 *
 * @version 1.1
 * @since 2019
 */
public class CosineDistance extends DoubleDistanceMeasure {

	/**
	 * 
	 */
	private static final long serialVersionUID = 1112922341874963975L;

	private final com.github.TKnudsen.ComplexDataObject.model.distanceMeasure.Double.CosineDistance cd =
			new com.github.TKnudsen.ComplexDataObject.model.distanceMeasure.Double.CosineDistance();

	@Override
	public double getDistance(double[] o1, double[] o2) {
		if (o1 == null || o2 == null)
			throw new NullPointerException(getName() + ": given array was null");

		return Math.min(1.0, cd.getDistance(o1, o2));
	}

	@Override
	public String getName() {
		return "Cosine Distance";
	}

}
