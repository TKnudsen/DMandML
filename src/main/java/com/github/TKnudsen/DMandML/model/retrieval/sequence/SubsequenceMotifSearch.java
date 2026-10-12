package com.github.TKnudsen.DMandML.model.retrieval.sequence;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Objects;

import com.github.TKnudsen.ComplexDataObject.data.entry.EntryWithComparableKey;
import com.github.TKnudsen.ComplexDataObject.data.ranking.Ranking;

/**
 * Subsequence motif search: given an ordered sequence of items and two sets
 * of scored "region" candidates (start, end), finds the best-fitting
 * occurrence of "leaves the start region, later reaches the end region"
 * within each sequence, ranked by combined start+end cost (lower is
 * better).
 *
 * <p>
 * Domain-agnostic: {@code T} is whatever a sequence is made of (a pose
 * frame, a time-series sample, ...). This class only needs each sequence's
 * own ordering and the two candidate maps -- it has no notion of clustering,
 * feature vectors, or distance measures itself; the caller decides which
 * items qualify as start/end candidates and at what cost (e.g. a clustering
 * algorithm's centroid distance).
 * </p>
 *
 * <p>
 * Candidate membership is whatever {@code startCandidates}/{@code
 * endCandidates} themselves implement -- queried directly, never copied into
 * a map of this class's own choosing. For a {@code T} with no meaningful
 * {@code equals()}/{@code hashCode()} (identity is what matters, e.g. a pose
 * frame), the caller must pass an identity-based map ({@code
 * IdentityHashMap}); for a {@code T} where content equality is correct, a
 * plain {@code HashMap} is fine. This class does not get to decide that
 * either way.
 * </p>
 *
 * <p>
 * Generalized from a motion-capture subsequence-retrieval routine (locate
 * where a motion leaves one pose region and later reaches another) to
 * arbitrary {@code T}: that logic was always a generic sequence-retrieval
 * algorithm, never actually specific to poses or motion data.
 * </p>
 *
 * @param <T> the sequence item type
 * @version 1.0
 * @since 2026
 */
public class SubsequenceMotifSearch<T> {

	private enum SearchStatus {
		noHit, findOptimalStart, search, findOptimalEnd, addRetrievedSegment
	}

	private final List<List<T>> sequences;

	/** @param sequences every sequence to search, each in its own natural order */
	public SubsequenceMotifSearch(List<List<T>> sequences) {
		this.sequences = Objects.requireNonNull(sequences);
	}

	/**
	 * @param startCandidates items eligible as a segment's start, mapped to
	 *                        their cost (lower is better); an item absent from
	 *                        this map is never chosen as a start
	 * @param endCandidates   same, for a segment's end
	 * @param maxCount        maximum number of hits to keep, best (lowest
	 *                        combined cost) first
	 * @return up to {@code maxCount} hits across all sequences, each the items
	 *         from the chosen start occurrence to the chosen end occurrence
	 *         (inclusive) within one sequence, ranked ascending by combined
	 *         start+end cost (best first)
	 */
	public Ranking<EntryWithComparableKey<Double, List<T>>> search(Map<T, Double> startCandidates,
			Map<T, Double> endCandidates, int maxCount) {
		Objects.requireNonNull(startCandidates);
		Objects.requireNonNull(endCandidates);

		Ranking<EntryWithComparableKey<Double, List<T>>> searchRanking = new Ranking<>();

		for (List<T> sequence : sequences)
			searchSequence(sequence, startCandidates, endCandidates, maxCount, searchRanking);

		return searchRanking;
	}

	private void searchSequence(List<T> items, Map<T, Double> startCandidates, Map<T, Double> endCandidates,
			int maxCount, Ranking<EntryWithComparableKey<Double, List<T>>> searchRanking) {
		if (items.stream().noneMatch(startCandidates::containsKey))
			return;
		if (items.stream().noneMatch(endCandidates::containsKey))
			return;

		SearchStatus searchStatus = SearchStatus.noHit;
		int startIndex = -1;
		int endIndex = -1;
		double distStart = Double.NaN;
		double distEnd = Double.NaN;

		for (int f = 0; f < items.size(); f++) {
			T item = items.get(f);

			if (searchStatus == SearchStatus.noHit) {
				Double distance = startCandidates.get(item);
				if (distance != null) {
					searchStatus = SearchStatus.findOptimalStart;
					startIndex = f;
					distStart = distance;
				}
			}

			else if (searchStatus == SearchStatus.findOptimalStart) {
				searchStatus = SearchStatus.search;
				Double distance = startCandidates.get(item);
				if (distance != null) {
					searchStatus = SearchStatus.findOptimalStart;
					if (distance < distStart) {
						startIndex = f;
						distStart = distance;
					}
				}

				// switching from start to end needs to decrement the index
				if (searchStatus == SearchStatus.search)
					f--;
			}

			else if (searchStatus == SearchStatus.search) {
				Double distance = endCandidates.get(item);
				if (distance != null) {
					searchStatus = SearchStatus.findOptimalEnd;
					endIndex = f;
					distEnd = distance;
				}
			}

			else if (searchStatus == SearchStatus.findOptimalEnd) {
				searchStatus = SearchStatus.addRetrievedSegment;
				Double distance = endCandidates.get(item);
				if (distance != null) {
					searchStatus = SearchStatus.findOptimalEnd;
					if (distance < distEnd) {
						endIndex = f;
						distEnd = distance;
					}
				}
			}

			else if (searchStatus == SearchStatus.addRetrievedSegment) {
				List<T> hit = new ArrayList<>(items.subList(startIndex, endIndex + 1));

				if (!hit.isEmpty()) {
					searchRanking.add(new EntryWithComparableKey<>(distStart + distEnd, hit));
					if (searchRanking.size() > maxCount)
						searchRanking.removeLast();
				}

				searchStatus = SearchStatus.noHit;
				startIndex = -1;
				endIndex = -1;
				distStart = Double.NaN;
				distEnd = Double.NaN;
			}
		}
	}
}
