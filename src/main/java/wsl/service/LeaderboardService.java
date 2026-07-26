package wsl.service;

import org.springframework.stereotype.Service;
import wsl.model.LiftSubmission;
import wsl.model.LiftType;
import wsl.model.User;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.EnumMap;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.stream.Collectors;

/**
 * Builds one leaderboard row per lifter, aggregating their squat/bench/
 * deadlift/total together and boosting each lift to the lifter's
 * OpenPowerlifting best for that lift type when it's higher than what they
 * submitted in-app.
 */
@Service
public class LeaderboardService {

    private final SubmissionService submissionService;
    private final OpenPowerliftingService openPowerliftingService;
    private final RankingService rankingService;

    public LeaderboardService(SubmissionService submissionService,
                               OpenPowerliftingService openPowerliftingService,
                               RankingService rankingService) {
        this.submissionService = submissionService;
        this.openPowerliftingService = openPowerliftingService;
        this.rankingService = rankingService;
    }

    public List<LeaderboardRow> buildLeaderboard(LeaderboardSort sort, SquatEquipmentFilter squatFilter,
                                                  boolean includeEquipped) {
        List<LeaderboardRow> rows = new ArrayList<>(aggregateByLifter(squatFilter, includeEquipped).values());

        Comparator<LeaderboardRow> comparator = sort == LeaderboardSort.TOTAL
                ? Comparator.comparingDouble((LeaderboardRow r) -> r.totalKg() == null ? 0.0 : r.totalKg()).reversed()
                : Comparator.comparingDouble(LeaderboardRow::dotsScore).reversed();
        rows.sort(comparator);
        return rows;
    }

    public Map<String, List<LeaderboardRow>> buildWeightClassLeaderboard(SquatEquipmentFilter squatFilter,
                                                                          boolean includeEquipped) {
        List<LeaderboardRow> eligible = aggregateByLifter(squatFilter, includeEquipped).values().stream()
                .filter(row -> row.totalKg() != null)
                .collect(Collectors.toList());

        Map<String, List<LeaderboardRow>> byGroup = new HashMap<>();
        for (LeaderboardRow row : eligible) {
            byGroup.computeIfAbsent(groupLabel(row.gender(), row.weightClass()), k -> new ArrayList<>()).add(row);
        }
        for (List<LeaderboardRow> group : byGroup.values()) {
            group.sort(Comparator.comparingDouble(LeaderboardRow::totalKg).reversed());
        }

        Map<String, List<LeaderboardRow>> ordered = new LinkedHashMap<>();
        for (String gender : List.of("male", "female")) {
            for (String weightClass : WeightClassifier.orderedClasses(gender)) {
                String key = groupLabel(gender, weightClass);
                if (byGroup.containsKey(key)) {
                    ordered.put(key, byGroup.get(key));
                }
            }
        }
        return ordered;
    }

    public Map<String, List<RecordEntry>> buildRecordsBoard(SquatEquipmentFilter squatFilter, boolean includeEquipped) {
        Map<String, Map<LiftType, RecordEntry>> byGroup = new HashMap<>();
        for (Map<LiftType, EffectiveLift> byType : aggregateEffectiveLifts(squatFilter, includeEquipped).values()) {
            EffectiveLift squat = byType.get(LiftType.SQUAT);
            EffectiveLift bench = byType.get(LiftType.BENCH);
            EffectiveLift deadlift = byType.get(LiftType.DEADLIFT);
            EffectiveLift total = byType.get(LiftType.TOTAL);

            // Each lift is classified by its own bodyweight/gender, not a row-level
            // representative one — a lifter's squat/bench/deadlift PRs can come from
            // different meets (and bodyweights) than their total.
            considerRecord(byGroup, squat, LiftType.SQUAT, squat != null ? squat.weightKg() : null);
            considerRecord(byGroup, bench, LiftType.BENCH, bench != null ? bench.weightKg() : null);
            considerRecord(byGroup, deadlift, LiftType.DEADLIFT, deadlift != null ? deadlift.weightKg() : null);

            if (total != null) {
                considerRecord(byGroup, total, LiftType.TOTAL, total.weightKg());
            } else if (squat != null && bench != null && deadlift != null) {
                double computedTotal = squat.weightKg() + bench.weightKg() + deadlift.weightKg();
                double avgBodyweight = (squat.bodyweightKg() + bench.bodyweightKg() + deadlift.bodyweightKg()) / 3.0;
                boolean sourced = squat.sourced() || bench.sourced() || deadlift.sourced();
                recordCandidate(byGroup, squat.lifter(), squat.gender(), avgBodyweight,
                        LiftType.TOTAL, computedTotal, sourced);
            }
        }

        Map<String, List<RecordEntry>> ordered = new LinkedHashMap<>();
        for (String gender : List.of("male", "female")) {
            for (String weightClass : WeightClassifier.orderedClasses(gender)) {
                String key = groupLabel(gender, weightClass);
                Map<LiftType, RecordEntry> records = byGroup.get(key);
                if (records == null) {
                    continue;
                }
                List<RecordEntry> entries = new ArrayList<>();
                for (LiftType liftType : LiftType.values()) {
                    RecordEntry entry = records.get(liftType);
                    if (entry != null) {
                        entries.add(entry);
                    }
                }
                ordered.put(key, entries);
            }
        }
        return ordered;
    }

    private void considerRecord(Map<String, Map<LiftType, RecordEntry>> byGroup, EffectiveLift lift,
                                 LiftType liftType, Double weightKg) {
        if (lift == null || weightKg == null) {
            return;
        }
        recordCandidate(byGroup, lift.lifter(), lift.gender(), lift.bodyweightKg(), liftType, weightKg, lift.sourced());
    }

    private void recordCandidate(Map<String, Map<LiftType, RecordEntry>> byGroup, User lifter, String gender,
                                  double bodyweightKg, LiftType liftType, double weightKg, boolean sourced) {
        String group = groupLabel(gender, WeightClassifier.classify(bodyweightKg, gender));
        Map<LiftType, RecordEntry> records = byGroup.computeIfAbsent(group, k -> new EnumMap<>(LiftType.class));
        RecordEntry existing = records.get(liftType);
        if (existing == null || weightKg > existing.weightKg()) {
            records.put(liftType, new RecordEntry(liftType, lifter.getUsername(), weightKg,
                    lifter.getOpenPowerliftingUsername(), lifter.getInstagramHandle()));
        }
    }

    private Map<Long, LeaderboardRow> aggregateByLifter(SquatEquipmentFilter squatFilter, boolean includeEquipped) {
        Map<Long, LeaderboardRow> rows = new LinkedHashMap<>();
        for (Map<LiftType, EffectiveLift> byType : aggregateEffectiveLifts(squatFilter, includeEquipped).values()) {
            LeaderboardRow row = buildRow(byType);
            rows.put(byType.values().iterator().next().lifter().getId(), row);
        }
        return rows;
    }

    private Map<Long, Map<LiftType, EffectiveLift>> aggregateEffectiveLifts(SquatEquipmentFilter squatFilter,
                                                                             boolean includeEquipped) {
        Map<Long, Map<LiftType, EffectiveLift>> byLifter = new LinkedHashMap<>();
        for (LiftSubmission submission : submissionService.leaderboard()) {
            if (submission.isEquipped()) {
                boolean squatFilterExcludesEquipped = submission.getLiftType() == LiftType.SQUAT
                        && squatFilter != SquatEquipmentFilter.ANY;
                if (!includeEquipped || squatFilterExcludesEquipped) {
                    continue;
                }
            }
            User lifter = submission.getSubmittedBy();
            EffectiveLift lift = effectiveLift(submission, squatFilter, includeEquipped);
            byLifter.computeIfAbsent(lifter.getId(), id -> new EnumMap<>(LiftType.class))
                    .merge(lift.liftType(), lift, (a, b) -> a.weightKg() >= b.weightKg() ? a : b);
        }
        return byLifter;
    }

    private EffectiveLift effectiveLift(LiftSubmission submission, SquatEquipmentFilter squatFilter,
                                         boolean includeEquipped) {
        User lifter = submission.getSubmittedBy();
        LiftType liftType = submission.getLiftType();
        double weightKg = submission.getWeightKg();
        double bodyweightKg = submission.getBodyweightKg();
        String gender = submission.getGender();
        boolean sourced = false;

        String opUsername = lifter.getOpenPowerliftingUsername();
        if (opUsername != null) {
            List<OpMeetRow> meetRows = openPowerliftingService.fetchMeetRows(opUsername);
            Optional<OpenPowerliftingBest> best = openPowerliftingService.bestFor(meetRows, liftType, squatFilter, includeEquipped);
            if (best.isPresent() && best.get().weightKg() > weightKg) {
                weightKg = best.get().weightKg();
                bodyweightKg = best.get().bodyweightKg();
                gender = genderFor(best.get().sex());
                sourced = true;
            }
        }
        return new EffectiveLift(lifter, liftType, weightKg, bodyweightKg, gender, sourced);
    }

    private LeaderboardRow buildRow(Map<LiftType, EffectiveLift> byType) {
        User lifter = byType.values().iterator().next().lifter();

        EffectiveLift squat = byType.get(LiftType.SQUAT);
        EffectiveLift bench = byType.get(LiftType.BENCH);
        EffectiveLift deadlift = byType.get(LiftType.DEADLIFT);
        EffectiveLift total = byType.get(LiftType.TOTAL);

        Double totalKg;
        double bodyweightKg;
        String gender;
        boolean totalSourced;
        if (total != null) {
            totalKg = total.weightKg();
            bodyweightKg = total.bodyweightKg();
            gender = total.gender();
            totalSourced = total.sourced();
        } else if (squat != null && bench != null && deadlift != null) {
            // No direct TOTAL submission — sum the three lifts, which may come from
            // different meets (e.g. OP-boosted independently), so the bodyweight
            // used for DOTS/weight class is an average rather than an arbitrary pick.
            totalKg = squat.weightKg() + bench.weightKg() + deadlift.weightKg();
            bodyweightKg = (squat.bodyweightKg() + bench.bodyweightKg() + deadlift.bodyweightKg()) / 3.0;
            gender = squat.gender();
            totalSourced = squat.sourced() || bench.sourced() || deadlift.sourced();
        } else {
            EffectiveLift representative = squat != null ? squat : bench != null ? bench : deadlift;
            totalKg = null;
            bodyweightKg = representative.bodyweightKg();
            gender = representative.gender();
            totalSourced = false;
        }

        double dotsScore = totalKg != null ? rankingService.calculateDots(totalKg, bodyweightKg, gender) : 0.0;

        return new LeaderboardRow(
                lifter.getUsername(), gender, bodyweightKg, WeightClassifier.classify(bodyweightKg, gender),
                squat != null ? squat.weightKg() : null, squat != null && squat.sourced(),
                bench != null ? bench.weightKg() : null, bench != null && bench.sourced(),
                deadlift != null ? deadlift.weightKg() : null, deadlift != null && deadlift.sourced(),
                totalKg, totalSourced, dotsScore,
                lifter.getOpenPowerliftingUsername(), lifter.getInstagramHandle());
    }

    private String groupLabel(String gender, String weightClass) {
        String genderLabel = "female".equalsIgnoreCase(gender) ? "Women" : "Men";
        return genderLabel + " — " + weightClass;
    }

    private String genderFor(String sex) {
        return "F".equalsIgnoreCase(sex) ? "female" : "male";
    }

    private record EffectiveLift(User lifter, LiftType liftType, double weightKg, double bodyweightKg,
                                  String gender, boolean sourced) {
    }
}
