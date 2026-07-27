package wsl.repository;

import org.springframework.data.jpa.repository.JpaRepository;
import wsl.model.LiftSubmission;
import wsl.model.SubmissionStatus;
import wsl.model.User;

import java.util.List;

public interface LiftSubmissionRepository extends JpaRepository<LiftSubmission, Long> {

    List<LiftSubmission> findByStatusOrderBySubmittedAtAsc(SubmissionStatus status);

    List<LiftSubmission> findByStatusOrderByDotsScoreDesc(SubmissionStatus status);

    List<LiftSubmission> findBySubmittedByOrderBySubmittedAtDesc(User submittedBy);

    List<LiftSubmission> findBySubmittedBy(User submittedBy);
}
