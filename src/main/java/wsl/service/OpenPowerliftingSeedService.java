package wsl.service;

import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import wsl.model.LiftSubmission;
import wsl.model.LiftType;
import wsl.model.Role;
import wsl.model.SubmissionStatus;
import wsl.model.User;
import wsl.repository.LiftSubmissionRepository;
import wsl.repository.UserRepository;

import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

/**
 * One-shot admin action that populates the leaderboard with real
 * OpenPowerlifting competitors. There's no bulk "top N lifters" API, so this
 * reuses {@link OpenPowerliftingService#searchCandidates(String)} — the same
 * mechanism the profile-linking search uses — against a pool of common names
 * to harvest genuine, verified profiles. Every accepted lifter is real data
 * pulled live from OpenPowerlifting; a name that doesn't resolve is simply
 * skipped, never fabricated.
 */
@Service
public class OpenPowerliftingSeedService {

    private static final List<String> COMMON_NAME_POOL = List.of(
            "John Smith", "Jennifer Smith", "Michael Johnson", "Jessica Johnson",
            "David Miller", "Amanda Miller", "James Wilson", "Sarah Wilson",
            "Robert Brown", "Ashley Brown", "Christopher Anderson", "Emily Davis",
            "Mark Thompson", "Daniel Garcia", "Matthew Martinez"
    );

    private final OpenPowerliftingService openPowerliftingService;
    private final RankingService rankingService;
    private final UserRepository userRepository;
    private final LiftSubmissionRepository liftSubmissionRepository;
    private final PasswordEncoder passwordEncoder;

    public OpenPowerliftingSeedService(OpenPowerliftingService openPowerliftingService,
                                        RankingService rankingService,
                                        UserRepository userRepository,
                                        LiftSubmissionRepository liftSubmissionRepository,
                                        PasswordEncoder passwordEncoder) {
        this.openPowerliftingService = openPowerliftingService;
        this.rankingService = rankingService;
        this.userRepository = userRepository;
        this.liftSubmissionRepository = liftSubmissionRepository;
        this.passwordEncoder = passwordEncoder;
    }

    public int seedFromOpenPowerlifting(int targetCount, User triggeredBy) {
        int created = 0;
        for (String name : COMMON_NAME_POOL) {
            if (created >= targetCount) {
                break;
            }
            for (OpenPowerliftingCandidate candidate : openPowerliftingService.searchCandidates(name)) {
                if (created >= targetCount) {
                    break;
                }
                if (userRepository.existsByOpenPowerliftingUsername(candidate.username())) {
                    continue;
                }
                if (createLifter(candidate, triggeredBy)) {
                    created++;
                }
            }
        }
        return created;
    }

    private boolean createLifter(OpenPowerliftingCandidate candidate, User triggeredBy) {
        List<OpMeetRow> rows = openPowerliftingService.fetchMeetRows(candidate.username());
        List<LiftSubmission> submissions = new ArrayList<>();
        for (LiftType liftType : LiftType.values()) {
            Optional<OpenPowerliftingBest> best = openPowerliftingService.bestFor(rows, liftType, SquatEquipmentFilter.ANY, false);
            best.ifPresent(b -> submissions.add(buildSubmission(liftType, b, triggeredBy)));
        }
        if (submissions.isEmpty()) {
            return false;
        }

        String displayName = candidate.displayName() == null || candidate.displayName().isBlank()
                ? candidate.username()
                : candidate.displayName();
        User lifter = new User(uniqueUsername(displayName),
                passwordEncoder.encode(UUID.randomUUID().toString()), Role.USER);
        lifter.setOpenPowerliftingUsername(candidate.username());
        lifter.setClaimed(false);
        userRepository.save(lifter);

        for (LiftSubmission submission : submissions) {
            submission.setSubmittedBy(lifter);
        }
        try {
            liftSubmissionRepository.saveAll(submissions);
        } catch (RuntimeException e) {
            userRepository.delete(lifter);
            throw e;
        }
        return true;
    }

    private LiftSubmission buildSubmission(LiftType liftType, OpenPowerliftingBest best, User triggeredBy) {
        String gender = "F".equalsIgnoreCase(best.sex()) ? "female" : "male";
        LiftSubmission submission = new LiftSubmission();
        submission.setLiftType(liftType);
        submission.setWeightKg(best.weightKg());
        submission.setBodyweightKg(best.bodyweightKg());
        submission.setGender(gender);
        submission.setStatus(SubmissionStatus.APPROVED);
        submission.setDotsScore(rankingService.calculateDots(best.weightKg(), best.bodyweightKg(), gender));
        submission.setReviewedBy(triggeredBy);
        submission.setReviewedAt(LocalDateTime.now());
        return submission;
    }

    private String uniqueUsername(String displayName) {
        String candidate = displayName;
        int suffix = 2;
        while (userRepository.existsByUsername(candidate)) {
            candidate = displayName + " (" + suffix + ")";
            suffix++;
        }
        return candidate;
    }
}
