package wsl.service;

import org.springframework.stereotype.Service;

@Service
public class RankingService {

    // Published DOTS coefficients (denominator polynomial in bodyweight, kg), separate per gender.
    private static final double[] MEN = {-0.000001093, 0.0007391293, -0.1918759221, 24.0900756, -307.75076};
    private static final double[] WOMEN = {-0.0000010706, 0.0005158568, -0.1126655495, 13.6175032, -57.96288};

    public double calculateDots(double liftKg, double bodyweightKg, String gender) {
        double[] c = isFemale(gender) ? WOMEN : MEN;
        double bw = bodyweightKg;
        double denom = c[0] * Math.pow(bw, 4) + c[1] * Math.pow(bw, 3) + c[2] * Math.pow(bw, 2) + c[3] * bw + c[4];
        return liftKg * 500.0 / denom;
    }

    private boolean isFemale(String gender) {
        return gender != null && gender.trim().equalsIgnoreCase("female");
    }
}
