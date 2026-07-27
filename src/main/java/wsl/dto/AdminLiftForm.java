package wsl.dto;

public class AdminLiftForm {

    private String lifterName;
    private double bodyweight;
    private String unit = "kg";
    private String gender;
    private String equipment = "raw";
    private Double squatWeight;
    private Double benchWeight;
    private Double deadliftWeight;
    private Double totalWeight;

    public String getLifterName() {
        return lifterName;
    }

    public void setLifterName(String lifterName) {
        this.lifterName = lifterName;
    }

    public double getBodyweight() {
        return bodyweight;
    }

    public void setBodyweight(double bodyweight) {
        this.bodyweight = bodyweight;
    }

    public String getUnit() {
        return unit;
    }

    public void setUnit(String unit) {
        this.unit = unit;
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

    public Double getSquatWeight() {
        return squatWeight;
    }

    public void setSquatWeight(Double squatWeight) {
        this.squatWeight = squatWeight;
    }

    public Double getBenchWeight() {
        return benchWeight;
    }

    public void setBenchWeight(Double benchWeight) {
        this.benchWeight = benchWeight;
    }

    public Double getDeadliftWeight() {
        return deadliftWeight;
    }

    public void setDeadliftWeight(Double deadliftWeight) {
        this.deadliftWeight = deadliftWeight;
    }

    public Double getTotalWeight() {
        return totalWeight;
    }

    public void setTotalWeight(Double totalWeight) {
        this.totalWeight = totalWeight;
    }
}
