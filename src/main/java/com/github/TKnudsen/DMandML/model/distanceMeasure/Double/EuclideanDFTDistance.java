package com.github.TKnudsen.DMandML.model.distanceMeasure.Double;

import com.github.TKnudsen.ComplexDataObject.model.distanceMeasure.Double.MeanPairedEuclideanDistance;

/**
 * <p>
 * Mean distance between corresponding complex DFT coefficients, stored as
 * all real parts followed by all imaginary parts. This is not the Euclidean
 * norm of the entire coefficient vector. Preserves the ToolsLib calculation.
 * </p>
 *
 * @version 1.01
 * @since 2011
 */
public class EuclideanDFTDistance extends MeanPairedEuclideanDistance {

	private static final long serialVersionUID = 1L;

	@Override
	public String getName() {
		return "EuclideanDFTDistance";
	}
}
