package com.github.TKnudsen.DMandML.model.transformations.dimensionalityReduction;

import static org.junit.Assert.assertArrayEquals;
import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertNotNull;
import static org.junit.Assert.assertNull;
import static org.junit.Assert.assertSame;
import static org.junit.Assert.assertThrows;
import static org.junit.Assert.assertTrue;

import java.io.BufferedReader;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;

import org.junit.Test;

import com.github.TKnudsen.ComplexDataObject.data.features.numericalData.NumericalFeatureVector;
import com.github.TKnudsen.ComplexDataObject.data.features.numericalData.NumericalFeatureVectors;

import de.javagl.tsne.Tsne;
import weka.core.Instances;

/**
 * <p>
 * Checks t-SNE backend interoperability, preprocessing, framework metadata and Iris neighborhoods.
 * </p>
 *
 * @version 1.0
 * @since 2026
 */
public class TSNEBackendTest {

	@Test
	public void matchesJavaglBackendWithSampleStandardizationAndConfiguredParameters() {
		for (int dimensions : new int[]{2, 3}) {
			List<NumericalFeatureVector> inputs = grid();
			TSNE projection = new TSNE(inputs, dimensions, 2.0, 60);
			projection.calculateDimensionalityReduction();

			double[][] standardized = new double[inputs.size()][3];
			double deviation = Math.sqrt(80.0 / 15.0);
			for (int i = 0; i < inputs.size(); i++) {
				standardized[i][0] = inputs.get(i).get(0) / deviation;
				standardized[i][1] = inputs.get(i).get(1) / deviation;
			}
			Tsne reference = new Tsne();
			reference.setOutputDims(dimensions);
			reference.setInitialDims(3);
			reference.setPerplexity(2.0);
			reference.setMaxIterations(60);
			double[][] expected = reference.run(standardized);
			for (int i = 0; i < inputs.size(); i++) {
				assertArrayEquals(expected[i], projection.getMapping().get(inputs.get(i)).getVector(), 1e-10);
			}
		}
	}

	@Test
	public void preservesInputValuesAndMetadataInTheMappedItemOrder() {
		List<NumericalFeatureVector> inputs = grid();
		List<double[]> before = new ArrayList<>();
		for (int i = 0; i < inputs.size(); i++) {
			var input = inputs.get(i);
			input.setName("item-" + i);
			input.setDescription("description-" + i);
			input.add("category", i % 2);
			before.add(input.getVectorClone());
		}
		TSNE projection = new TSNE(inputs, 2, 2.0, 60);
		projection.calculateDimensionalityReduction();

		assertEquals(inputs, new ArrayList<>(projection.getMapping().keySet()));
		for (int i = 0; i < inputs.size(); i++) {
			var input = inputs.get(i);
			var output = projection.getMapping().get(input);
			assertSame(input, output.getMaster());
			assertEquals(input.getName(), output.getName());
			assertEquals(input.getDescription(), output.getDescription());
			assertEquals(input.getAttribute("category"), output.getAttribute("category"));
			assertArrayEquals(before.get(i), input.getVector(), 0.0);
			assertEquals(2, output.getDimensions());
			for (double value : output.getVector())
				assertTrue(Double.isFinite(value));
		}
	}

	@Test
	public void parameterChangesInvalidateTheMappingAndRecalculationIsReproducible() {
		List<NumericalFeatureVector> inputs = grid();
		TSNE projection = new TSNE(inputs, 2, 2.0, 60);
		projection.calculateDimensionalityReduction();
		double[] initial = projection.transform(inputs.get(0)).get(0).getVectorClone();
		projection.calculateDimensionalityReduction();
		assertArrayEquals(initial, projection.transform(inputs.get(0)).get(0).getVector(), 0.0);
		projection.setPerplexity(3.0);
		assertEquals(3.0, projection.getPerplexity(), 0.0);
		assertNull(projection.getMapping());
		projection.calculateDimensionalityReduction();
		assertEquals(inputs.size(), projection.getMapping().size());
		projection.setIterationsMax(80);
		assertEquals(80, projection.getIterationsMax());
		assertNull(projection.getMapping());
		projection.calculateDimensionalityReduction();
		assertEquals(inputs.size(), projection.getMapping().size());
	}

	@Test
	public void emptyInputRetainsConstructorDefaultsAndReturnsAnEmptyMapping() {
		TSNE projection = new TSNE(List.of(), 2);
		assertEquals(20.0, projection.getPerplexity(), 0.0);
		assertEquals(200, projection.getIterationsMax());
		projection.calculateDimensionalityReduction();
		assertNotNull(projection.getMapping());
		assertTrue(projection.getMapping().isEmpty());
	}

	@Test
	public void irisEmbeddingPreservesUsefulLocalNeighborhoods() throws Exception {
		List<NumericalFeatureVector> inputs = new ArrayList<>();
		try (BufferedReader reader = Files.newBufferedReader(Path.of("data", "iris.arff"))) {
			Instances iris = new Instances(reader);
			for (var instance : iris) {
				double[] values = new double[4];
				for (int column = 0; column < values.length; column++)
					values[column] = instance.value(column);
				var input = vector(values);
				input.add("species", instance.stringValue(4));
				inputs.add(input);
			}
		}
		TSNE projection = new TSNE(inputs, 2);
		projection.setIterationsMax(500);
		projection.calculateDimensionalityReduction();
		var outputs = projection.transform(inputs);
		assertEquals(150, outputs.size());
		int sameSpecies = 0;
		for (int i = 0; i < outputs.size(); i++) {
			int closest = -1;
			double minimum = Double.POSITIVE_INFINITY;
			for (int j = 0; j < outputs.size(); j++) {
				if (i == j)
					continue;
				double distance = Math.hypot(outputs.get(i).get(0) - outputs.get(j).get(0),
						outputs.get(i).get(1) - outputs.get(j).get(1));
				if (distance < minimum) {
					minimum = distance;
					closest = j;
				}
			}
			assertTrue("Each Iris item must have a finite-distance neighbor", closest >= 0);
			if (inputs.get(i).getAttribute("species").equals(inputs.get(closest).getAttribute("species")))
				sameSpecies++;
		}
		System.out.println("TSNE Iris nearest-neighbor species agreement: " + sameSpecies + "/150");
		assertTrue("Expected at least 80% nearest-neighbor species agreement; got " + sameSpecies + "/150",
				sameSpecies >= 120);
	}

	@Test
	public void rejectsNonfiniteInputsBeforeRunningTheBackend() {
		List<NumericalFeatureVector> inputs = grid();
		inputs.set(0, vector(Double.NaN, 0, 7));
		assertThrows(IllegalArgumentException.class,
				() -> new TSNE(inputs, 2, 2.0, 60).calculateDimensionalityReduction());
	}

	@Test
	public void rejectsAllConstantInputInsteadOfFittingUndefinedSimilarities() {
		List<NumericalFeatureVector> inputs = new ArrayList<>();
		for (int i = 0; i < 16; i++)
			inputs.add(vector(7, 7));
		assertThrows(IllegalArgumentException.class,
				() -> new TSNE(inputs, 2, 2.0, 60).calculateDimensionalityReduction());
	}

	@Test
	public void disablingStandardizationMatchesBackendWithOriginalFeatureScales() {
		List<NumericalFeatureVector> inputs = grid();
		double[][] centered = new double[inputs.size()][3];
		for (int i = 0; i < inputs.size(); i++) {
			double x = inputs.get(i).get(0), y = inputs.get(i).get(1);
			inputs.set(i, vector(100 * x - 500, y - 20, -7));
			centered[i][0] = 100 * x;
			centered[i][1] = y;
		}
		TSNE projection = new TSNE(inputs, 2, 2.0, 500);
		projection.setStandardizeInput(false);
		projection.calculateDimensionalityReduction();
		Tsne reference = new Tsne();
		reference.setInitialDims(3);
		reference.setOutputDims(2);
		reference.setPerplexity(2.0);
		reference.setMaxIterations(500);
		double[][] expected = reference.run(centered);
		for (int i = 0; i < inputs.size(); i++) {
			assertArrayEquals(expected[i], projection.getMapping().get(inputs.get(i)).getVector(), 1e-10);
			assertEquals(centered[i][0] - 500, inputs.get(i).get(0), 0.0);
			assertEquals(centered[i][1] - 20, inputs.get(i).get(1), 0.0);
		}
	}

	@Test
	public void standardizationDefaultsToEnabledAndChangingItInvalidatesTheMapping() {
		TSNE projection = new TSNE(grid(), 2, 2.0, 60);
		assertTrue(projection.isStandardizeInput());
		projection.calculateDimensionalityReduction();
		var previous = projection.getMapping();
		projection.setStandardizeInput(true);
		assertSame(previous, projection.getMapping());
		projection.setStandardizeInput(false);
		assertTrue(!projection.isStandardizeInput());
		assertNull(projection.getMapping());
		projection.calculateDimensionalityReduction();
		assertEquals(16, projection.getMapping().size());
		projection.setStandardizeInput(true);
		assertNull(projection.getMapping());
	}

	@Test
	public void disablingStandardizationStillRejectsNonfiniteAndConstantInputs() {
		List<NumericalFeatureVector> inputs = grid();
		inputs.set(0, vector(Double.NaN, 0, 7));
		TSNE projection = new TSNE(inputs, 2, 2.0, 60);
		projection.setStandardizeInput(false);
		assertThrows(IllegalArgumentException.class, projection::calculateDimensionalityReduction);
		inputs.clear();
		for (int i = 0; i < 16; i++)
			inputs.add(vector(-7, -7));
		assertThrows(IllegalArgumentException.class, projection::calculateDimensionalityReduction);
	}

	private static List<NumericalFeatureVector> grid() {
		List<NumericalFeatureVector> inputs = new ArrayList<>();
		for (int x : new int[]{-3, -1, 1, 3})
			for (int y : new int[]{-3, -1, 1, 3})
				inputs.add(vector(x, y, 7));
		return inputs;
	}

	private static NumericalFeatureVector vector(double... values) {
		return NumericalFeatureVectors.createNumericalFeatureVector(values, null, null);
	}
}
