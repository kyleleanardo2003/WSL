package wsl.dto;

import wsl.model.LiftType;

public class SubmissionForm {

    private LiftType liftType;
    private double weightKg;
    private double bodyweightKg;
    private String gender;

    public LiftType getLiftType() {
        return liftType;
    }

    public void setLiftType(LiftType liftType) {
        this.liftType = liftType;
    }

    public double getWeightKg() {
        return weightKg;
    }

    public void setWeightKg(double weightKg) {
        this.weightKg = weightKg;
    }

    public double getBodyweightKg() {
        return bodyweightKg;
    }

    public void setBodyweightKg(double bodyweightKg) {
        this.bodyweightKg = bodyweightKg;
    }

    public String getGender() {
        return gender;
    }

    public void setGender(String gender) {
        this.gender = gender;
    }
}
