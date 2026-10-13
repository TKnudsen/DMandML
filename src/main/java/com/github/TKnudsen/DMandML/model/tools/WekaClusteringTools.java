package com.github.TKnudsen.DMandML.model.tools;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;

import com.github.TKnudsen.ComplexDataObject.data.features.numericalData.NumericalFeatureVector;
import com.github.TKnudsen.ComplexDataObject.model.tools.WekaConversion;
import com.github.TKnudsen.DMandML.data.cluster.featureVector.numerical.NumericalFeatureVectorCluster;
import com.github.TKnudsen.DMandML.data.cluster.featureVector.numerical.NumericalFeatureVectorClusterResult;

import weka.core.Instance;
import weka.core.Instances;

/**
 * <p>
 * little helpers supporting the clustering with WEKA and other WEKA-related
 * capability.
 * </p>
 *
 * @version 1.08
 * @since 2016
 */
public class WekaClusteringTools {
	public static NumericalFeatureVectorClusterResult getClusterResultFromWekaClusterer(
			weka.clusterers.AbstractClusterer clusterer, Instances data,
			List<? extends NumericalFeatureVector> featureVectors, String clusteringName) {

		try {
			if (data == null && featureVectors != null) {
				data = WekaConversion.getInstances(featureVectors, false);
			}
			clusterer.buildClusterer(data);

			HashMap<Integer, List<NumericalFeatureVector>> fvs = new HashMap<Integer, List<NumericalFeatureVector>>();
			int unclustered = 0;
			for (int i = 0; i < data.numInstances(); i++) {
				Instance inst = data.instance(i);
				int c;

				try {
					c = clusterer.clusterInstance(inst);

					if (!fvs.containsKey(c))
						fvs.put(c, new ArrayList<NumericalFeatureVector>());
					fvs.get(c).add((NumericalFeatureVector) featureVectors.get(i));
				} catch (Exception e) {
					// e.g. DBSCAN throws a message-less Exception for every instance it
					// classifies as noise (not an error, just unclustered); counted and
					// reported once below instead of a full stack trace per instance.
					unclustered++;
				}
			}
			if (unclustered > 0)
				System.err.println("WekaClusteringTools: " + clusteringName + " ("
						+ clusterer.getClass().getSimpleName() + ") left " + unclustered + " of "
						+ data.numInstances() + " instances unclustered (e.g. DBSCAN noise points); if this"
						+ " is most of the data, the clusterer's parameters are likely mismatched to this"
						+ " feature space.");

			List<NumericalFeatureVectorCluster> clusters = new ArrayList<>();
			for (Integer i : fvs.keySet())
				clusters.add(new NumericalFeatureVectorCluster(fvs.get(i), clusteringName + " Cluster " + i));

			return new NumericalFeatureVectorClusterResult(clusters, clusteringName);

		} catch (Exception e) {
			e.printStackTrace();
		}

		return null;
	}
}
