package com.github.TKnudsen.DMandML.data.elki;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertNotSame;
import static org.junit.Assert.assertSame;
import static org.junit.Assert.assertThrows;

import java.util.ArrayList;
import java.util.List;

import org.junit.Test;

import com.github.TKnudsen.ComplexDataObject.data.features.numericalData.NumericalFeatureVector;
import com.github.TKnudsen.ComplexDataObject.data.features.numericalData.NumericalFeatureVectors;

import de.lmu.ifi.dbs.elki.database.ids.DBIDIter;

/**
 * <p>
 * Checks ELKI row identity and coherent wrapper state after rejected updates.
 * </p>
 *
 * @version 1.0
 * @since 2026
 */
public class ELKIDataWrapperTest {
	@Test
	public void preservesInputIdentityIncludingDuplicateCoordinatesAndReorderedRows() {
		NumericalFeatureVector first = vector(2);
		NumericalFeatureVector duplicate = vector(2);
		List<NumericalFeatureVector> inputs = new ArrayList<>(List.of(vector(8), duplicate, first));
		ELKIDataWrapper wrapper = new ELKIDataWrapper(inputs);
		inputs.clear();
		int index = 0;
		for (DBIDIter id = wrapper.getRelation().iterDBIDs(); id.valid(); id.advance()) {
			assertSame(wrapper.getFeatureVectors().get(index++), wrapper.getFeatureVector(wrapper.getRelation().get(id)));
		}
		assertEquals(3, index);
		assertNotSame(first, duplicate);
	}

	@Test
	public void rejectedReplacementPreservesThePreviousDatabaseAndMapping() {
		NumericalFeatureVector input = vector(3);
		ELKIDataWrapper wrapper = new ELKIDataWrapper(List.of(input));
		var database = wrapper.getDB();
		var vector = wrapper.getRelation().get(wrapper.getRelation().iterDBIDs());
		assertThrows(IllegalArgumentException.class, () -> wrapper.setFeatureVectors(List.of()));
		assertSame(database, wrapper.getDB());
		assertEquals(List.of(input), wrapper.getFeatureVectors());
		assertSame(input, wrapper.getFeatureVector(vector));
		assertThrows(NullPointerException.class, () -> wrapper.setFeatureVectors(null));
		assertSame(database, wrapper.getDB());
	}

	@Test
	public void successfulReplacementRebuildsAllViews() {
		ELKIDataWrapper wrapper = new ELKIDataWrapper(List.of(vector(1)));
		var previous = wrapper.getDB();
		NumericalFeatureVector replacement = vector(9);
		wrapper.setFeatureVectors(List.of(replacement));
		assertNotSame(previous, wrapper.getDB());
		var relation = wrapper.getRelation();
		assertSame(replacement, wrapper.getFeatureVector(relation.get(relation.iterDBIDs())));
	}

	private static NumericalFeatureVector vector(double value) {
		return NumericalFeatureVectors.createNumericalFeatureVector(new double[]{value}, null, null);
	}
}
