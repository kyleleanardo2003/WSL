package wsl.dto;

public class SubmissionForm {

    private double bodyweightKg;
    private String gender;
    private String equipment = "raw";
    private Double squatWeightKg;
    private Double benchWeightKg;
    private Double deadliftWeightKg;
    private Double totalWeightKg;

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

    public String getEquipment() {
        return equipment;
    }

    public void setEquipment(String equipment) {
        this.equipment = equipment;
    }

    public Double getSquatWeightKg() {
        return squatWeightKg;
    }

    public void setSquatWeightKg(Double squatWeightKg) {
        this.squatWeightKg = squatWeightKg;
    }

    public Double getBenchWeightKg() {
        return benchWeightKg;
    }

    public void setBenchWeightKg(Double benchWeightKg) {
        this.benchWeightKg = benchWeightKg;
    }

    public Double getDeadliftWeightKg() {
        return deadliftWeightKg;
    }

    public void setDeadliftWeightKg(Double deadliftWeightKg) {
        this.deadliftWeightKg = deadliftWeightKg;
    }

    public Double getTotalWeightKg() {
        return totalWeightKg;
    }

    public void setTotalWeightKg(Double totalWeightKg) {
        this.totalWeightKg = totalWeightKg;
    }
}
