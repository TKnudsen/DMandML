package com.github.TKnudsen.DMandML.model.semiSupervised.activeLearning.scoreBased;

import java.util.ArrayList;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.function.ToDoubleBiFunction;

import com.github.TKnudsen.ComplexDataObject.data.interfaces.ISelfDescription;
import com.github.TKnudsen.DMandML.model.semiSupervised.activeLearning.IActiveLearningModel;

/**
 * <p>
 * Active learning decorator that re-ranks a base model's candidate selection so
 * that candidates dissimilar to those already selected are preferred, spreading
 * the selection across the data instead of dwelling on near-duplicates.
 *
 * This complements {@code InformationDensityActiveLearning}, which prefers
 * candidates representative of the data distribution (typical points); coverage
 * diversity instead maximizes dissimilarity within the selected set.
 *
 * Greedy selection without references starts with the base model's top
 * candidate; each further candidate maximizes
 * {@code (1 - w) * baseScore + w * minDistance}, where baseScore is normalized
 * base rank (first 1, last 0), minDistance is the normalized distance to
 * references and already selected candidates, and {@code w} is the diversity
 * weight in [0,1]. The injected distance keeps this model independent of the
 * candidate representation. With references, the first candidate also balances
 * base rank and diversity. Only the requested prefix is calculated; selecting
 * one item does not build a complete greedy ordering.
 *
 * </p>
 *
 * @param <FV>
 *            candidate type
 *
 * @version 1.0
 * @since 2026
 */
public class CoverageDiversityActiveLearning<FV> implements IActiveLearningModel<FV, Object>, ISelfDescription {

	private final IActiveLearningModel<FV, ?> baseModel;
	private final ToDoubleBiFunction<FV, FV> distance;
	private final double diversityWeight;

	private List<FV> candidates;
	private List<FV> order;
	private List<FV> references = List.of();

	/**
	 * @param baseModel
	 *            the base selection to re-rank
	 * @param distance
	 *            a symmetric, non-negative distance between two candidates
	 * @param diversityWeight
	 *            weight of the diversity term in [0,1]
	 */
	public CoverageDiversityActiveLearning(IActiveLearningModel<FV, ?> baseModel, ToDoubleBiFunction<FV, FV> distance,
			double diversityWeight) {
		this.baseModel = baseModel;
		this.distance = distance;
		this.diversityWeight = Math.max(0.0, Math.min(1.0, diversityWeight));
	}

	@Override
	public void setCandidates(List<? extends FV> candidates) {
		this.candidates = Collections.unmodifiableList(new ArrayList<>(candidates));
		this.baseModel.setCandidates(this.candidates);
		this.order = null;
	}

	/**
	 * Retains independent references across candidate-pool changes. Reset with an
	 * empty list for a new session. References are defensively copied and never
	 * returned as candidates unless explicitly included in the candidate pool.
	 *
	 * @param references
	 *            previously presented or labeled items
	 */
	@Override
	public void setReferenceCandidates(List<? extends FV> references) {
		this.references = new ArrayList<>(references);
		this.order = null;
	}

	@Override
	public FV suggestCandidate() {
		List<FV> suggested = suggestCandidates(1);
		return suggested.isEmpty() ? null : suggested.get(0);
	}

	@Override
	public List<FV> suggestCandidates(int count) {
		if (count <= 0)
			return new ArrayList<>();
		if (order == null || order.size() < Math.min(count, candidates == null ? 0 : candidates.size()))
			calculateOrder(count);

		List<FV> result = new ArrayList<>();
		int limit = Math.min(count, order.size());
		for (int i = 0; i < limit; i++)
			result.add(order.get(i));
		return result;
	}

	@Override
	public double getCandidateScore(FV candidate) {
		return baseModel.getCandidateScore(candidate);
	}

	@Override
	public double getRemainingUncertainty() {
		return baseModel.getRemainingUncertainty();
	}

	private void calculateOrder(int count) {
		order = new ArrayList<>();
		if (candidates == null || candidates.isEmpty())
			return;

		List<FV> baseOrder = baseModel.suggestCandidates(candidates.size());
		int n = baseOrder.size();
		if (n == 0)
			baseOrder = new ArrayList<>(candidates);
		n = baseOrder.size();

		if (count == 1 && references.isEmpty()) {
			order.add(baseOrder.get(0));
			return;
		}

		if (n == 1 || diversityWeight == 0.0 || n < 3 && references.isEmpty()) {
			order = new ArrayList<>(baseOrder);
			return;
		}

		// Normalized base score by rank: top candidate 1.0, last candidate ~0.0.
		Map<FV, Double> baseScore = new LinkedHashMap<>();
		for (int i = 0; i < n; i++)
			baseScore.put(baseOrder.get(i), 1.0 - i / (double) (n - 1));

		List<FV> anchors = references.isEmpty() ? List.of(baseOrder.get(0)) : references;
		double distScale = 0.0;
		for (FV candidate : baseOrder) {
			double nearest = Double.POSITIVE_INFINITY;
			for (FV anchor : anchors)
				nearest = Math.min(nearest, safeDistance(anchor, candidate));
			distScale = Math.max(distScale, nearest);
		}
		if (distScale <= 0.0) {
			order = new ArrayList<>(baseOrder);
			return;
		}

		List<FV> remaining = new ArrayList<>(baseOrder);
		if (references.isEmpty())
			order.add(remaining.remove(0));
		Map<FV, Double> minDistance = new LinkedHashMap<>();
		for (FV candidate : remaining) {
			double nearest = Double.POSITIVE_INFINITY;
			for (FV anchor : anchors)
				nearest = Math.min(nearest, safeDistance(anchor, candidate));
			minDistance.put(candidate, nearest);
		}

		while (!remaining.isEmpty() && order.size() < count) {
			FV best = null;
			double bestScore = Double.NEGATIVE_INFINITY;
			for (FV candidate : remaining) {
				double diversity = Math.min(1.0, minDistance.get(candidate) / distScale);
				double score = (1.0 - diversityWeight) * baseScore.get(candidate) + diversityWeight * diversity;
				if (score > bestScore) {
					bestScore = score;
					best = candidate;
				}
			}

			order.add(best);
			remaining.remove(best);
			if (order.size() >= count)
				break;
			for (FV candidate : remaining)
				minDistance.merge(candidate, safeDistance(best, candidate), Math::min);
		}
	}

	private double safeDistance(FV a, FV b) {
		double d = distance.applyAsDouble(a, b);
		return Double.isFinite(d) ? Math.max(0.0, d) : 0.0;
	}

	@Override
	public String getName() {
		return "CoverageDiversity[" + baseName() + "]";
	}

	@Override
	public String getDescription() {
		return "Coverage-diversity re-ranking (weight " + diversityWeight + ") over " + baseName();
	}

	private String baseName() {
		return (baseModel instanceof ISelfDescription)
				? ((ISelfDescription) baseModel).getName()
				: baseModel.toString();
	}

	@Override
	public String toString() {
		return getName();
	}
}
