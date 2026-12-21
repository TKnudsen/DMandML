package com.github.TKnudsen.DMandML.model.supervised.classifier;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertTrue;

import java.util.Arrays;
import java.util.Collections;
import java.util.List;

import org.junit.Test;

import com.github.TKnudsen.ComplexDataObject.data.features.numericalData.NumericalFeatureVector;
import com.github.TKnudsen.ComplexDataObject.data.features.numericalData.NumericalFeatureVectors;

/**
 * <p>
 * Checks empty weighted training and prediction cache invalidation when retraining.
 * </p>
 *
 * @version 1.0
 * @since 2026
 */
public class WekaClassifierWrapperTest {
	@Test
	public void emptyWeightedTrainingHasTheSameBehaviorAsOrdinaryEmptyTraining() {
		var classifier = classifier();
		classifier.trainWithWeights(Collections.emptyList(), new double[0]);
		assertTrue(classifier.getLabelAlphabet().isEmpty());
		assertTrue(classifier.getLabelDistribution(vector(3, null)).isEmpty());
		assertTrue(classifier.test(Collections.emptyList()).isEmpty());
	}

	@Test
	public void emptyWeightedRetrainingClearsPreviousPredictions() {
		var classifier = classifier();
		classifier.trainWithWeights(training(), new double[]{1, 1, 1});
		NumericalFeatureVector query = vector(3, null);
		assertEquals(3.0 / 5.0, classifier.getLabelDistribution(query).get("A"), 1e-12);
		classifier.trainWithWeights(Collections.emptyList(), new double[0]);
		assertTrue(classifier.getLabelAlphabet().isEmpty());
		assertTrue(classifier.getLabelDistribution(query).isEmpty());
		assertEquals(Arrays.asList((String) null), classifier.test(List.of(query)));
	}

	@Test
	public void repeatedPredictionAndOrdinaryRetrainingUseTheCurrentModel() {
		var classifier = classifier();
		classifier.train(training());
		NumericalFeatureVector query = vector(3, null);
		assertEquals(List.of("A"), classifier.test(List.of(query)));
		assertEquals(List.of("A"), classifier.test(List.of(query)));
		classifier.train(List.of(vector(1, "B"), vector(2, "B")));
		assertEquals(List.of("B"), classifier.test(List.of(query)));
		assertEquals(1.0, classifier.getLabelDistribution(query).get("B"), 0.0);
	}

	private static WekaClassifierWrapper<NumericalFeatureVector> classifier() {
		return new WekaClassifierWrapper<>() {
			@Override
			protected void initializeClassifier() {
				setWekaClassifier(new weka.classifiers.rules.ZeroR());
			}
		};
	}

	private static List<NumericalFeatureVector> training() {
		return List.of(vector(1, "A"), vector(2, "A"), vector(4, "B"));
	}

	private static NumericalFeatureVector vector(double value, String label) {
		var vector = NumericalFeatureVectors.createNumericalFeatureVector(new double[]{value}, null, null);
		if (label != null)
			vector.add("class", label);
		return vector;
	}
}
