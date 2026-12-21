package com.github.TKnudsen.DMandML.model.distanceMeasure.Double;

import com.github.TKnudsen.ComplexDataObject.model.distanceMeasure.Double.MeanPairedEuclideanDistance;

/**
 * <p>
 * Mean distance between corresponding perceptually important points, stored
 * as all times followed by all measured values. Point correspondence and
 * compatible time/value scales are supplied by the caller. Preserves the
 * ToolsLib calculation; point extraction and alignment are not performed.
 * </p>
 *
 * @version 1.01
 * @since 2011
 */
public class EuclideanPIPDistance extends MeanPairedEuclideanDistance {

	private static final long serialVersionUID = 1L;

	@Override
	public String getName() {
		return "EuclideanPIPDistance";
	}
}
