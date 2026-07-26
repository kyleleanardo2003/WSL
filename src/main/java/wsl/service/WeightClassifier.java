package wsl.service;

import java.util.ArrayList;
import java.util.List;

/**
 * USPA raw weight classes (kg): the same bands whether the lifter is
 * raw/wraps — equipment doesn't change the weight class, only the division.
 */
final class WeightClassifier {

    private static final List<Double> MEN_CLASSES = List.of(
            52.0, 56.0, 60.0, 67.5, 75.0, 82.5, 90.0, 100.0, 110.0, 125.0, 140.0);
    private static final List<Double> WOMEN_CLASSES = List.of(
            44.0, 48.0, 52.0, 56.0, 60.0, 67.5, 75.0, 82.5, 90.0, 100.0, 110.0);

    private WeightClassifier() {
    }

    static String classify(double bodyweightKg, String gender) {
        List<Double> classes = "female".equalsIgnoreCase(gender) ? WOMEN_CLASSES : MEN_CLASSES;
        for (double upperBound : classes) {
            if (bodyweightKg <= upperBound) {
                return formatNumber(upperBound) + " kg";
            }
        }
        return formatNumber(classes.get(classes.size() - 1)) + "+ kg";
    }

    static List<String> orderedClasses(String gender) {
        List<Double> classes = "female".equalsIgnoreCase(gender) ? WOMEN_CLASSES : MEN_CLASSES;
        List<String> labels = new ArrayList<>();
        for (double upperBound : classes) {
            labels.add(formatNumber(upperBound) + " kg");
        }
        labels.add(formatNumber(classes.get(classes.size() - 1)) + "+ kg");
        return labels;
    }

    private static String formatNumber(double value) {
        return value == Math.floor(value) ? String.valueOf((long) value) : String.valueOf(value);
    }
}
