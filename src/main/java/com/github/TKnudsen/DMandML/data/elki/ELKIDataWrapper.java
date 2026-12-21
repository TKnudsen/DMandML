package com.github.TKnudsen.DMandML.data.elki;

import java.util.ArrayList;
import java.util.Collections;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

import com.github.TKnudsen.ComplexDataObject.data.features.numericalData.NumericalFeatureVector;
import com.github.TKnudsen.DMandML.model.tools.ELKITools;

import de.lmu.ifi.dbs.elki.data.NumberVector;
import de.lmu.ifi.dbs.elki.data.type.TypeUtil;
import de.lmu.ifi.dbs.elki.database.Database;
import de.lmu.ifi.dbs.elki.database.ids.DBIDArrayIter;
import de.lmu.ifi.dbs.elki.database.ids.DBIDUtil;
import de.lmu.ifi.dbs.elki.database.relation.Relation;

/**
 * <p>
 * eases the work with ELKI's data strucutes (NumberVector, Database, etc.)
 * </p>
 *
 * @version 1.01
 * @since 2018
 */
public class ELKIDataWrapper {

	/**
	 * redundant data structure to store the input FVs for the clustering
	 */
	private List<NumericalFeatureVector> featureVectors;

	/**
	 * allows linking back to given feature vectors.
	 */
	private Map<NumberVector, NumericalFeatureVector> lookupTable;

	/**
	 * this is how ELKI handles feature vectors.
	 */
	private Database db;

	public ELKIDataWrapper(List<? extends NumericalFeatureVector> featureVectors) {
		setFeatureVectors(featureVectors);
	}

	public NumericalFeatureVector getFeatureVector(NumberVector numberVector) {
		NumericalFeatureVector fv = lookupTable.get(numberVector);

		if (fv == null)
			System.err.println("ELKIDataWrapper: NumberVector (elki) lookup to NumericalFeatureVector failed.");

		return fv;
	}

	public List<NumericalFeatureVector> getFeatureVectors() {
		return Collections.unmodifiableList(featureVectors);
	}

	public void setFeatureVectors(List<? extends NumericalFeatureVector> featureVectors) {
		List<NumericalFeatureVector> newFeatureVectors = new ArrayList<>(featureVectors);
		Database newDatabase = ELKITools.createAndInitializeELKIDatabase(newFeatureVectors);
		Map<NumberVector, NumericalFeatureVector> newLookupTable = new HashMap<>();
		Relation<NumberVector> relation = newDatabase.getRelation(TypeUtil.NUMBER_VECTOR_FIELD);

		// StaticArrayDatabase assigns array rows to the corresponding DBID array offsets.
		for (DBIDArrayIter it = DBIDUtil.ensureArray(relation.getDBIDs()).iter(); it.valid(); it.advance()) {
			newLookupTable.put(relation.get(it), newFeatureVectors.get(it.getOffset()));
		}

		// Publish the replacement only after initialization and lookup construction succeed.
		this.featureVectors = newFeatureVectors;
		db = newDatabase;
		lookupTable = newLookupTable;
	}

	public Database getDB() {
		return db;
	}

	public Relation<NumberVector> getRelation() {
		return db.getRelation(TypeUtil.NUMBER_VECTOR_FIELD);
	}
}
