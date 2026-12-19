package com.github.TKnudsen.DMandML.model.semiSupervised.activeLearning.scoreBased;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertNull;
import static org.junit.Assert.assertTrue;

import java.util.List;
import java.util.Map;

import org.junit.Test;

/**
 * <p>
 * Checks diversity against prior selections when requesting just one next item.
 * </p>
 *
 * @version 1.0
 * @since 2026
 */
public class CoverageDiversityReferenceTest {
	@Test
	public void referenceChangesTheFirstSuggestionAndSurvivesPoolChanges() {
		Map<String, Double> scores = Map.of("near", 4d, "far", 3d, "middle", 2d, "last", 1d);
		Map<String, Double> positions = Map.of("anchor", 0d, "near", .1d, "far", 10d, "middle", 5d, "last", 2d);
		var base = new ScoreBasedActiveLearning<String>("fixture");
		base.addCriterion(scores::get, 1);
		var selection = new CoverageDiversityActiveLearning<String>(base,
				(a, b) -> Math.abs(positions.get(a) - positions.get(b)), .3);
		List<String> pool = List.of("near", "far", "middle", "last");
		selection.setCandidates(pool);
		assertEquals("near", selection.suggestCandidate());
		selection.setReferenceCandidates(List.of("anchor"));
		assertEquals("far", selection.suggestCandidate());
		selection.setCandidates(pool);
		assertEquals("far", selection.suggestCandidate());
		assertFalse(selection.suggestCandidates(4).contains("anchor"));
		selection.setReferenceCandidates(List.of());
		assertEquals("near", selection.suggestCandidate());
	}

	@Test
	public void requestedPrefixesMatchFullGreedyOrder() {
		var base = new ScoreBasedActiveLearning<Integer>("rank");
		base.addCriterion(x -> -x, 1);
		var selection = new CoverageDiversityActiveLearning<Integer>(base, (a, b) -> Math.abs(a - b), .6);
		var pool = List.of(0, 1, 2, 3, 10, 20);
		for (var references : List.of(List.<Integer>of(), List.of(-1, 5))) {
			selection.setCandidates(pool);
			selection.setReferenceCandidates(references);
			var full = selection.suggestCandidates(99);
			selection.setCandidates(pool);
			for (int count = 1; count <= pool.size(); count++) {
				assertEquals(full.subList(0, count), selection.suggestCandidates(count));
			}
			assertTrue(selection.suggestCandidates(0).isEmpty());
		}
	}

	@Test
	public void singleSuggestionUsesLinearDistanceWorkForLargePool() {
		var pool = java.util.stream.IntStream.range(0, 1000).boxed().toList();
		var base = new ScoreBasedActiveLearning<Integer>("rank");
		base.addCriterion(x -> -x, 1);
		int[] calls = {0};
		var selection = new CoverageDiversityActiveLearning<Integer>(base, (a, b) -> {
			calls[0]++;
			return Math.abs(a - b);
		}, .6);
		selection.setCandidates(pool);
		assertEquals(Integer.valueOf(0), selection.suggestCandidate());
		assertEquals(0, calls[0]);
		selection.setReferenceCandidates(List.of(-1));
		selection.suggestCandidate();
		assertTrue("Single selection must not compute the complete pairwise order", calls[0] <= 2 * pool.size());
		int previous = calls[0];
		selection.suggestCandidate();
		assertEquals(previous, calls[0]);
	}

	@Test
	public void zeroDiversityTiesAndEmptyPoolsPreserveBaseSelection() {
		var base = new ScoreBasedActiveLearning<Integer>("ties");
		base.addCriterion(x -> 1, 1);
		var selection = new CoverageDiversityActiveLearning<Integer>(base, (a, b) -> Math.abs(a - b), 0);
		selection.setCandidates(List.of(3, 1, 2));
		selection.setReferenceCandidates(List.of(3));
		assertEquals(List.of(3, 1, 2), selection.suggestCandidates(9));
		selection.setCandidates(List.of());
		assertNull(selection.suggestCandidate());
		assertTrue(selection.suggestCandidates(9).isEmpty());
	}
}
