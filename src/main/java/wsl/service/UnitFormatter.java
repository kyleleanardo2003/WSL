package wsl.service;

import org.springframework.stereotype.Component;

/**
 * Exposed to Thymeleaf as {@code @units} so templates can render the same
 * canonical kg values in kg or lb without duplicating conversion math.
 */
@Component("units")
public class UnitFormatter {

    private static final double KG_TO_LB = 2.2046226218;

    public double forDisplay(double kg, String unit) {
        return "lb".equals(unit) ? kg * KG_TO_LB : kg;
    }

    /**
     * Inverse of {@link #forDisplay}: converts a value entered in the given
     * unit back to the canonical kg used for storage, DOTS, and weight-class
     * classification.
     */
    public double toKg(double value, String unit) {
        return "lb".equals(unit) ? value / KG_TO_LB : value;
    }
}
