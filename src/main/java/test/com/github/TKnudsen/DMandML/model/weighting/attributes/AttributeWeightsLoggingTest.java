package test.com.github.TKnudsen.DMandML.model.weighting.attributes;

import java.lang.reflect.Modifier;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.logging.Handler;
import java.util.logging.Level;
import java.util.logging.LogRecord;
import java.util.logging.Logger;

import com.github.TKnudsen.ComplexDataObject.data.features.FeatureType;
import com.github.TKnudsen.ComplexDataObject.data.features.mixedData.MixedDataFeature;
import com.github.TKnudsen.ComplexDataObject.data.features.mixedData.MixedDataFeatureVector;
import com.github.TKnudsen.DMandML.model.weighting.attributes.AttributeWeightsInitialization;
import com.github.TKnudsen.DMandML.model.weighting.attributes.PairwiseFeatureVectorDistanceUpdate;
import com.github.TKnudsen.DMandML.model.weighting.attributes.PairwiseFeatureVectorSimilarityUpdate;
import com.github.TKnudsen.DMandML.model.weighting.attributes.PearsonBasedAttributeWeightCalculator;
import com.github.TKnudsen.DMandML.model.weighting.attributes.SimilarityController;

/**
 * <p>
 * Executable checks for quiet normal cases, class-specific progress, and
 * single failure logging.
 * </p>
 *
 * @version 1.0
 * @since 2026
 */
public final class AttributeWeightsLoggingTest {
    private static final List<LogRecord> RECORDS = new ArrayList<>();
    private static int checks;

    public static void main(String[] args) throws ReflectiveOperationException {
        Class<?>[] classes = { AttributeWeightsInitialization.class, PearsonBasedAttributeWeightCalculator.class,
                PairwiseFeatureVectorDistanceUpdate.class, PairwiseFeatureVectorSimilarityUpdate.class, SimilarityController.class };
        Handler capture = new Handler() {
            public void publish(LogRecord record) { RECORDS.add(record); }
            public void flush() { }
            public void close() { }
        };
        capture.setLevel(Level.ALL);
        List<Logger> loggers = new ArrayList<>();
        List<Level> levels = new ArrayList<>();
        List<Boolean> parents = new ArrayList<>();
        try {
            for (Class<?> type : classes) {
                var field = type.getDeclaredField("LOG");
                int modifiers = field.getModifiers();
                check(field.getType() == Logger.class && Modifier.isPrivate(modifiers)
                        && Modifier.isStatic(modifiers) && Modifier.isFinal(modifiers), "Expected private static final Logger LOG");
                field.setAccessible(true);
                Logger logger = (Logger) field.get(null);
                check(logger.getName().equals(type.getName()), "Incorrect logger name");
                loggers.add(logger);
                levels.add(logger.getLevel());
                parents.add(logger.getUseParentHandlers());
                logger.setLevel(Level.FINE);
                logger.setUseParentHandlers(false);
                logger.addHandler(capture);
            }
            runChecks(classes);
        } finally {
            for (int i = 0; i < loggers.size(); i++) {
                Logger logger = loggers.get(i);
                logger.removeHandler(capture);
                logger.setLevel(levels.get(i));
                logger.setUseParentHandlers(parents.get(i));
            }
        }
        System.out.println("AttributeWeightsLogging: " + checks + " regression checks passed.");
    }

    private static void runChecks(Class<?>[] classes) {
        var rows = List.of(new MixedDataFeatureVector(List.of(new MixedDataFeature("value", 1.0, FeatureType.DOUBLE))),
                new MixedDataFeatureVector(List.of(new MixedDataFeature("value", 1.0, FeatureType.DOUBLE))));
        var initializer = new AttributeWeightsInitialization();
        initializer.initializeWeights(List.of());
        initializer.initializeWeights(rows);
        new PairwiseFeatureVectorDistanceUpdate().updateWeights(rows, Map.of());
        new PairwiseFeatureVectorSimilarityUpdate().updateWeights(rows, Map.of());
        var controller = new SimilarityController(rows, initializer, new PairwiseFeatureVectorDistanceUpdate(), List.of());
        controller.initializeWeights();
        controller.getDataProjection();
        check(RECORDS.stream().noneMatch(record -> record.getLevel().intValue() >= Level.WARNING.intValue()),
                "Empty/constant/insufficient-feedback cases must not warn");
        for (Class<?> type : classes)
            check(RECORDS.stream().anyMatch(record -> record.getLevel() == Level.FINE && record.getLoggerName().equals(type.getName())),
                    "Missing FINE progress for " + type.getSimpleName());

        RuntimeException marker = new IllegalStateException("Strategy failure");
        var originalMatrix = controller.getDistanceMatrix();
        controller.setAttributeWeightInitialization(vectors -> { throw marker; });
        RuntimeException propagated = expectWarning(controller::initializeWeights, "initialize attribute weights");
        check(propagated == marker, "Logging must preserve the original exception");
        check(controller.getDistanceMatrix() == originalMatrix, "Failure replaced the active matrix");
        expectWarning(() -> controller.update(null), "apply attribute weight feedback");
        check(controller.getDistanceMatrix() == originalMatrix, "Invalid feedback replaced the active matrix");
        var uninitialized = new SimilarityController(rows);
        expectWarning(uninitialized::getDataProjection, "calculate 2D projection");
        expectWarning(() -> new SimilarityController(null), "construct controller");

        RECORDS.clear();
        try { initializer.initializeWeights(null); throw new AssertionError("Invalid input was accepted"); }
        catch (IllegalArgumentException expected) { checks++; }
        check(RECORDS.stream().noneMatch(record -> record.getLevel().intValue() >= Level.WARNING.intValue()),
                "Leaf validation must not duplicate controller warnings");
    }

    private static RuntimeException expectWarning(Runnable action, String context) {
        RECORDS.clear();
        RuntimeException failure;
        try { action.run(); throw new AssertionError("Failure was swallowed"); }
        catch (RuntimeException expected) { failure = expected; }
        var warnings = RECORDS.stream().filter(record -> record.getLevel().intValue() >= Level.WARNING.intValue()).toList();
        check(warnings.size() == 1, "Expected exactly one warning, got " + warnings.size());
        LogRecord record = warnings.get(0);
        check(record.getLoggerName().equals(SimilarityController.class.getName()), "Warning belongs at controller boundary");
        check(record.getMessage().contains(context), "Missing operation context");
        check(record.getThrown() == failure, "Warning must include the propagated exception");
        return failure;
    }

    private static void check(boolean condition, String message) {
        if (!condition) throw new AssertionError(message);
        checks++;
    }
}
