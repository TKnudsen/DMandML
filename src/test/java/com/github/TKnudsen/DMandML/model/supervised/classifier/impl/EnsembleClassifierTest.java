package com.github.TKnudsen.DMandML.model.supervised.classifier.impl;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertNull;

import java.util.List;
import java.util.Map;

import org.junit.Test;

import com.github.TKnudsen.ComplexDataObject.data.complexDataObject.ComplexDataObject;
import com.github.TKnudsen.DMandML.model.supervised.classifier.Classifier;
import com.github.TKnudsen.DMandML.model.supervised.classifier.IClassifier;

/**
 * <p>
 * Checks ensemble prediction when member models return unusable probabilities.
 * </p>
 *
 * @version 1.0
 * @since 2026
 */
public class EnsembleClassifierTest {

	@Test
	public void allUnknownProbabilitiesDoNotProduceAnArbitraryWinningLabel() {
		var ensemble = new EnsembleClassifier<>(List.of(member(Map.of("A", Double.NaN, "B", Double.NaN))));
		assertNull(ensemble.test(List.of(new ComplexDataObject())).get(0));
	}

	@Test
	public void validMemberDistributionsKeepTheirExistingAverageAndWinningLabel() {
		var ensemble = new EnsembleClassifier<>(List.of(member(Map.of("A", 0.8, "B", 0.2)),
				member(Map.of("A", 0.4, "B", 0.6))));
		var item = new ComplexDataObject();

		assertEquals(0.6, ensemble.getLabelDistribution(item).get("A"), 1e-12);
		assertEquals(0.4, ensemble.getLabelDistribution(item).get("B"), 1e-12);
		assertEquals(List.of("A"), ensemble.test(List.of(item)));
	}

	private static IClassifier<ComplexDataObject> member(Map<String, Double> probabilities) {
		return new Classifier<>("class") {
			@Override
			protected void buildClassifier(List<ComplexDataObject> items) {
				// The test model has a fixed distribution and requires no training.
			}

			@Override
			public List<String> getLabelAlphabet() {
				return List.of("A", "B");
			}

			@Override
			public Map<String, Double> getLabelDistribution(ComplexDataObject item) {
				return probabilities;
			}

			@Override
			public List<String> test(List<ComplexDataObject> items) {
				throw new UnsupportedOperationException("The ensemble must obtain member distributions directly.");
			}
		};
	}
}
