package com.github.TKnudsen.DMandML.model.semiSupervised.activeLearning.scoreBased;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertNull;
import static org.junit.Assert.assertTrue;

import java.util.List;

import org.junit.Test;

/**
 * <p>
 * Verifies weighted selection, cache invalidation and candidate-pool
 * boundaries.
 * </p>
 *
 * @version 1.00
 * @since 2026
 */
public class ScoreBasedActiveLearningTest {
	@Test
	public void normalizesCriteriaBeforeWeightingAndInvalidatesCachedResults() {
		var model = new ScoreBasedActiveLearning<Integer>("weighted");
		model.addCriterion(x -> x * 100, 1);
		model.setCandidates(List.of(1, 2, 3));
		assertEquals(List.of(3, 2, 1), model.suggestCandidates(3));
		assertEquals(1, model.getCandidateScore(3), 0);
		model.addCriterion(x -> -x, 2);
		assertEquals(List.of(1, 2, 3), model.suggestCandidates(3));
		assertEquals(2, model.getCandidateScore(1), 0);
		assertEquals(1, model.getCandidateScore(3), 0);
		assertEquals(1.5, model.getRemainingUncertainty(), 0);
	}

	@Test
	public void tiesFollowPoolOrderAndZeroWeightDoesNotEvaluateCriterion() {
		var model = new ScoreBasedActiveLearning<Integer>("ties");
		model.addCriterion(x -> 4, 1).addCriterion(x -> {
			throw new AssertionError("Disabled criterion");
		}, 0);
		model.setCandidates(List.of(3, 1, 2));
		assertEquals(List.of(3, 1, 2), model.suggestCandidates(99));
		assertEquals(0, model.getRemainingUncertainty(), 0);
		assertTrue(model.suggestCandidates(0).isEmpty());
	}

	@Test
	public void candidatePoolChangesAndEmptyPoolsResetScores() {
		var model = new ScoreBasedActiveLearning<Integer>("pool");
		assertNull(model.suggestCandidate());
		model.addCriterion(x -> x, 1);
		model.setCandidates(List.of(1, 3));
		assertEquals(Integer.valueOf(3), model.suggestCandidate());
		model.setCandidates(List.of(4));
		assertEquals(List.of(4), model.suggestCandidates(99));
		assertTrue(Double.isNaN(model.getCandidateScore(3)));
		model.setCandidates(List.of());
		assertNull(model.suggestCandidate());
		assertTrue(model.suggestCandidates(5).isEmpty());
		assertEquals(0, model.getRemainingUncertainty(), 0);
	}
}
