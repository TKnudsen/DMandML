package com.github.TKnudsen.DMandML.model.semiSupervised.activeLearning.scoreBased;

import java.util.ArrayList;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.function.ToDoubleFunction;

import com.github.TKnudsen.ComplexDataObject.data.entry.EntryWithComparableKey;
import com.github.TKnudsen.ComplexDataObject.data.interfaces.ISelfDescription;
import com.github.TKnudsen.ComplexDataObject.data.ranking.Ranking;
import com.github.TKnudsen.DMandML.model.semiSupervised.activeLearning.IActiveLearningModel;

/**
 * <p>
 * Active learning candidate selection that ranks candidates by a weighted sum
 * of one or more caller-supplied informativeness criteria, independent of any
 * classifier. Each criterion is a {@code ToDoubleFunction} over the candidate
 * (higher means more informative) and is min-max normalized across the current
 * candidate set before weighting, so criteria on different scales (e.g. a [0,1]
 * uncertainty and an unbounded ranking score) combine meaningfully.
 *
 * In contrast to the uncertainty-sampling strategies in the sibling packages,
 * this model derives informativeness from arbitrary per-item scores rather than
 * from classifier posteriors, which makes it applicable to scoring and ranking
 * settings where no classification result exists.
 * </p>
 *
 * @param <FV>
 *            candidate type
 *
 * @version 1.0
 * @since 2026
 */
public class ScoreBasedActiveLearning<FV> implements IActiveLearningModel<FV, Object>, ISelfDescription {

	private final String name;

	private final List<ToDoubleFunction<FV>> criteria = new ArrayList<>();
	private final List<Double> weights = new ArrayList<>();

	private List<FV> candidates;

	private Ranking<EntryWithComparableKey<Double, FV>> ranking;
	private Map<FV, Double> candidateScores;
	private double remainingUncertainty;

	/**
	 * @param name
	 *            a short, human-readable name (used by {@link #getName()})
	 */
	public ScoreBasedActiveLearning(String name) {
		this.name = name;
	}

	/**
	 * Adds a weighted informativeness criterion. A weight of 0 disables the
	 * criterion without removing it.
	 *
	 * @param criterion
	 *            the per-candidate informativeness (higher means more informative)
	 * @param weight
	 *            the (typically non-negative) weight
	 * @return this, for chaining
	 */
	public ScoreBasedActiveLearning<FV> addCriterion(ToDoubleFunction<FV> criterion, double weight) {
		this.criteria.add(criterion);
		this.weights.add(weight);
		this.ranking = null;
		this.candidateScores = null;
		return this;
	}

	@Override
	public void setCandidates(List<? extends FV> candidates) {
		this.candidates = Collections.unmodifiableList(new ArrayList<>(candidates));
		this.ranking = null;
		this.candidateScores = null;
	}

	@Override
	public FV suggestCandidate() {
		List<FV> suggested = suggestCandidates(1);
		return suggested.isEmpty() ? null : suggested.get(0);
	}

	@Override
	public List<FV> suggestCandidates(int count) {
		if (ranking == null)
			calculateRanking();

		List<FV> result = new ArrayList<>();
		int limit = Math.min(count, ranking.size());
		for (int i = 0; i < limit; i++)
			result.add(ranking.get(i).getValue());
		return result;
	}

	@Override
	public double getCandidateScore(FV candidate) {
		if (candidateScores == null)
			calculateRanking();
		Double score = candidateScores.get(candidate);
		return (score != null) ? score : Double.NaN;
	}

	@Override
	public double getRemainingUncertainty() {
		if (ranking == null)
			calculateRanking();
		return remainingUncertainty;
	}

	private void calculateRanking() {
		ranking = new Ranking<>();
		candidateScores = new LinkedHashMap<>();
		remainingUncertainty = 0.0;

		if (candidates == null || candidates.isEmpty())
			return;

		// Weighted sum of min-max normalized criteria -> informativeness per candidate.
		Map<FV, Double> informativeness = new LinkedHashMap<>();
		for (FV candidate : candidates)
			informativeness.put(candidate, 0.0);

		for (int c = 0; c < criteria.size(); c++) {
			double weight = weights.get(c);
			if (weight == 0.0)
				continue;

			ToDoubleFunction<FV> criterion = criteria.get(c);
			double min = Double.POSITIVE_INFINITY;
			double max = Double.NEGATIVE_INFINITY;
			Map<FV, Double> raw = new LinkedHashMap<>();
			for (FV candidate : candidates) {
				double value = criterion.applyAsDouble(candidate);
				if (!Double.isFinite(value))
					value = 0.0;
				raw.put(candidate, value);
				min = Math.min(min, value);
				max = Math.max(max, value);
			}

			double span = max - min;
			for (FV candidate : candidates) {
				double normalized = (span > 0.0) ? (raw.get(candidate) - min) / span : 0.0;
				informativeness.merge(candidate, weight * normalized, Double::sum);
			}
		}

		double sum = 0.0;
		for (FV candidate : candidates) {
			double score = informativeness.get(candidate);
			candidateScores.put(candidate, score);
			// Ranking is ascending by key and the most informative must come first,
			// so the key is the negated informativeness.
			ranking.add(new EntryWithComparableKey<>(-score, candidate));
			sum += score;
		}
		remainingUncertainty = sum / candidates.size();
	}

	@Override
	public String getName() {
		return name;
	}

	@Override
	public String getDescription() {
		return "Score-based active learning selection with " + criteria.size() + " weighted criteria";
	}

	@Override
	public String toString() {
		return getName();
	}
}
