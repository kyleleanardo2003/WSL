package wsl.service;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.multipart.MultipartFile;
import wsl.model.LiftEquipment;
import wsl.model.LiftSubmission;
import wsl.model.LiftType;
import wsl.model.SubmissionStatus;
import wsl.model.User;
import wsl.repository.LiftSubmissionRepository;

import java.time.LocalDateTime;
import java.util.List;
import java.util.NoSuchElementException;

@Service
public class SubmissionService {

    private final LiftSubmissionRepository submissionRepository;
    private final FileStorageService fileStorageService;
    private final RankingService rankingService;

    public SubmissionService(LiftSubmissionRepository submissionRepository,
                              FileStorageService fileStorageService,
                              RankingService rankingService) {
        this.submissionRepository = submissionRepository;
        this.fileStorageService = fileStorageService;
        this.rankingService = rankingService;
    }

    public LiftSubmission submit(User submitter, LiftType liftType, double weightKg, double bodyweightKg,
                                  String gender, LiftEquipment equipment, MultipartFile media) {
        validate(liftType, weightKg, bodyweightKg, gender);

        String storedFilename = fileStorageService.store(media);
        try {
            LiftSubmission submission = new LiftSubmission();
            submission.setSubmittedBy(submitter);
            submission.setLiftType(liftType);
            submission.setWeightKg(weightKg);
            submission.setBodyweightKg(bodyweightKg);
            submission.setGender(gender);
            submission.setEquipment(equipment == null ? LiftEquipment.RAW : equipment);
            submission.setMediaFilename(storedFilename);
            submission.setMediaContentType(media.getContentType());
            submission.setStatus(SubmissionStatus.PENDING);
            return submissionRepository.save(submission);
        } catch (RuntimeException e) {
            fileStorageService.delete(storedFilename);
            throw e;
        }
    }

    /**
     * Admin-entered lift on behalf of a lifter (who may not have an account
     * yet — see {@link UserService#findOrCreateLifter}). No proof media and
     * no review queue: the admin is the reviewer by virtue of entering it.
     */
    public LiftSubmission submitByAdmin(User lifter, LiftType liftType, double weightKg, double bodyweightKg,
                                         String gender, LiftEquipment equipment, User reviewer) {
        validate(liftType, weightKg, bodyweightKg, gender);

        LiftSubmission submission = new LiftSubmission();
        submission.setSubmittedBy(lifter);
        submission.setLiftType(liftType);
        submission.setWeightKg(weightKg);
        submission.setBodyweightKg(bodyweightKg);
        submission.setGender(gender);
        submission.setEquipment(equipment == null ? LiftEquipment.RAW : equipment);
        submission.setStatus(SubmissionStatus.APPROVED);
        submission.setDotsScore(rankingService.calculateDots(weightKg, bodyweightKg, gender));
        submission.setReviewedBy(reviewer);
        submission.setReviewedAt(LocalDateTime.now());
        return submissionRepository.save(submission);
    }

    private void validate(LiftType liftType, double weightKg, double bodyweightKg, String gender) {
        if (liftType == null) {
            throw new IllegalArgumentException("Choose a lift type.");
        }
        if (!Double.isFinite(weightKg) || weightKg <= 0 || weightKg > 500) {
            throw new IllegalArgumentException("Weight lifted must be between 0 and 500 kg.");
        }
        if (!Double.isFinite(bodyweightKg) || bodyweightKg < 25 || bodyweightKg > 300) {
            throw new IllegalArgumentException("Bodyweight must be between 25 and 300 kg.");
        }
        if (!"male".equalsIgnoreCase(gender) && !"female".equalsIgnoreCase(gender)) {
            throw new IllegalArgumentException("Gender must be 'male' or 'female' for DOTS scoring.");
        }
    }

    public LiftSubmission approve(Long submissionId, User reviewer) {
        LiftSubmission submission = getPendingOrThrow(submissionId);
        double dots = rankingService.calculateDots(submission.getWeightKg(), submission.getBodyweightKg(), submission.getGender());
        submission.setDotsScore(dots);
        submission.setStatus(SubmissionStatus.APPROVED);
        submission.setReviewedBy(reviewer);
        submission.setReviewedAt(LocalDateTime.now());
        return submissionRepository.save(submission);
    }

    public LiftSubmission reject(Long submissionId, User reviewer, String reason) {
        LiftSubmission submission = getPendingOrThrow(submissionId);
        submission.setStatus(SubmissionStatus.REJECTED);
        submission.setRejectionReason(reason);
        submission.setReviewedBy(reviewer);
        submission.setReviewedAt(LocalDateTime.now());
        return submissionRepository.save(submission);
    }

    public List<LiftSubmission> pendingQueue() {
        return submissionRepository.findByStatusOrderBySubmittedAtAsc(SubmissionStatus.PENDING);
    }

    public List<LiftSubmission> leaderboard() {
        return submissionRepository.findByStatusOrderByDotsScoreDesc(SubmissionStatus.APPROVED);
    }

    public List<LiftSubmission> submissionsFor(User user) {
        return submissionRepository.findBySubmittedByOrderBySubmittedAtDesc(user);
    }

    /**
     * Wipes a lifter's submissions (and their proof media) as part of clearing
     * the athlete entirely — see {@link UserService#deleteAthlete}.
     */
    @Transactional
    public void deleteAllSubmissionsFor(User user) {
        List<LiftSubmission> submissions = submissionRepository.findBySubmittedBy(user);
        submissionRepository.deleteAll(submissions);
        for (LiftSubmission submission : submissions) {
            if (submission.getMediaFilename() != null) {
                fileStorageService.delete(submission.getMediaFilename());
            }
        }
    }

    private LiftSubmission getPendingOrThrow(Long id) {
        LiftSubmission submission = submissionRepository.findById(id)
                .orElseThrow(() -> new NoSuchElementException("Submission not found: " + id));
        if (submission.getStatus() != SubmissionStatus.PENDING) {
            throw new IllegalStateException("Submission " + id + " was already reviewed.");
        }
        return submission;
    }
}
