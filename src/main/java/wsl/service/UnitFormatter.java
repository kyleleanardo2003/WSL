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
}
