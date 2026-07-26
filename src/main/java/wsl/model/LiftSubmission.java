package wsl.model;

import jakarta.persistence.*;

import java.time.LocalDateTime;

@Entity
public class LiftSubmission {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne(optional = false)
    private User submittedBy;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false)
    private LiftType liftType;

    private double weightKg;

    private double bodyweightKg;

    private String gender;

    @Enumerated(EnumType.STRING)
    private LiftEquipment equipment;

    private String mediaFilename;

    private String mediaContentType;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false)
    private SubmissionStatus status = SubmissionStatus.PENDING;

    private Double dotsScore;

    @ManyToOne
    private User reviewedBy;

    private String rejectionReason;

    private LocalDateTime submittedAt = LocalDateTime.now();

    private LocalDateTime reviewedAt;

    public Long getId() {
        return id;
    }

    public User getSubmittedBy() {
        return submittedBy;
    }

    public void setSubmittedBy(User submittedBy) {
        this.submittedBy = submittedBy;
    }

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

    public LiftEquipment getEquipment() {
        return equipment;
    }

    public void setEquipment(LiftEquipment equipment) {
        this.equipment = equipment;
    }

    public boolean isEquipped() {
        return equipment == LiftEquipment.EQUIPPED;
    }

    public String getMediaFilename() {
        return mediaFilename;
    }

    public void setMediaFilename(String mediaFilename) {
        this.mediaFilename = mediaFilename;
    }

    public String getMediaContentType() {
        return mediaContentType;
    }

    public void setMediaContentType(String mediaContentType) {
        this.mediaContentType = mediaContentType;
    }

    public SubmissionStatus getStatus() {
        return status;
    }

    public void setStatus(SubmissionStatus status) {
        this.status = status;
    }

    public Double getDotsScore() {
        return dotsScore;
    }

    public void setDotsScore(Double dotsScore) {
        this.dotsScore = dotsScore;
    }

    public User getReviewedBy() {
        return reviewedBy;
    }

    public void setReviewedBy(User reviewedBy) {
        this.reviewedBy = reviewedBy;
    }

    public String getRejectionReason() {
        return rejectionReason;
    }

    public void setRejectionReason(String rejectionReason) {
        this.rejectionReason = rejectionReason;
    }

    public LocalDateTime getSubmittedAt() {
        return submittedAt;
    }

    public void setSubmittedAt(LocalDateTime submittedAt) {
        this.submittedAt = submittedAt;
    }

    public LocalDateTime getReviewedAt() {
        return reviewedAt;
    }

    public void setReviewedAt(LocalDateTime reviewedAt) {
        this.reviewedAt = reviewedAt;
    }

    public boolean isVideo() {
        return mediaContentType != null && mediaContentType.startsWith("video");
    }
}
