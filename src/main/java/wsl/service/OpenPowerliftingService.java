package wsl.service;

import org.apache.commons.csv.CSVFormat;
import org.apache.commons.csv.CSVParser;
import org.apache.commons.csv.CSVRecord;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.http.client.SimpleClientHttpRequestFactory;
import org.springframework.stereotype.Service;
import org.springframework.web.client.RestClient;
import org.springframework.web.client.RestClientException;
import wsl.model.LiftType;

import java.io.IOException;
import java.io.StringReader;
import java.time.Duration;
import java.time.Instant;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;
import java.util.Set;
import java.util.concurrent.ConcurrentHashMap;
import java.util.regex.Pattern;

/**
 * Looks up a lifter's competition history from OpenPowerlifting's public
 * per-lifter CSV endpoint (openpowerlifting.org/api/liftercsv/&lt;username&gt;)
 * so their in-app leaderboard entry can be boosted to their real-world best.
 */
@Service
public class OpenPowerliftingService {

    private static final Logger log = LoggerFactory.getLogger(OpenPowerliftingService.class);
    private static final Duration CACHE_TTL = Duration.ofHours(6);
    private static final Set<String> RAW_EQUIPMENT = Set.of("Raw", "Wraps");
    private static final Set<String> EQUIPPED_EQUIPMENT = Set.of("Single-ply", "Multi-ply");
    private static final Pattern NON_ALPHANUMERIC = Pattern.compile("[^a-z0-9]");
    private static final int MAX_NAME_SEARCH_SUFFIX = 8;
    private static final int MAX_NAME_SEARCH_INPUT_LENGTH = 60;
    private static final Set<String> RECOGNIZED_SEX_VALUES = Set.of("M", "F");

    private final RestClient restClient;
    private final Map<String, CacheEntry> cache = new ConcurrentHashMap<>();

    public OpenPowerliftingService() {
        SimpleClientHttpRequestFactory requestFactory = new SimpleClientHttpRequestFactory();
        requestFactory.setConnectTimeout(4000);
        requestFactory.setReadTimeout(5000);
        this.restClient = RestClient.builder()
                .baseUrl("https://www.openpowerlifting.org")
                .requestFactory(requestFactory)
                .build();
    }

    public List<OpMeetRow> fetchMeetRows(String username) {
        if (username == null || username.isBlank()) {
            return List.of();
        }
        String key = username.trim().toLowerCase(Locale.ROOT);
        CacheEntry cached = cache.get(key);
        if (cached != null && cached.isFresh()) {
            return cached.rows();
        }
        Optional<List<OpMeetRow>> result = fetchAndParse(key);
        if (result.isEmpty()) {
            // Transient failure (timeout, 5xx, etc.) — don't poison the cache with a
            // false "no data" for the full TTL; fall back to stale data if we have it.
            return cached != null ? cached.rows() : List.of();
        }
        cache.put(key, new CacheEntry(result.get(), Instant.now()));
        return result.get();
    }

    public Optional<OpenPowerliftingBest> bestFor(List<OpMeetRow> rows, LiftType liftType,
                                                   SquatEquipmentFilter squatFilter, boolean includeEquipped) {
        OpMeetRow bestRow = null;
        double bestWeight = Double.NEGATIVE_INFINITY;
        for (OpMeetRow row : rows) {
            if (row.bodyweightKg() == null || row.sex() == null
                    || !RECOGNIZED_SEX_VALUES.contains(row.sex().toUpperCase(Locale.ROOT))) {
                continue;
            }
            if (liftType == LiftType.SQUAT) {
                if (!matchesSquatFilter(row.equipment(), squatFilter, includeEquipped)) {
                    continue;
                }
            } else if (!RAW_EQUIPMENT.contains(row.equipment())
                    && !(includeEquipped && EQUIPPED_EQUIPMENT.contains(row.equipment()))) {
                continue;
            }
            Double weight = valueFor(row, liftType);
            if (weight != null && weight > bestWeight) {
                bestWeight = weight;
                bestRow = row;
            }
        }
        if (bestRow == null) {
            return Optional.empty();
        }
        return Optional.of(new OpenPowerliftingBest(bestWeight, bestRow.bodyweightKg(), bestRow.sex()));
    }

    public List<OpenPowerliftingCandidate> searchCandidates(String name) {
        if (name == null || name.isBlank() || name.length() > MAX_NAME_SEARCH_INPUT_LENGTH) {
            return List.of();
        }
        String baseSlug = toBaseSlug(name);
        if (baseSlug.isEmpty()) {
            return List.of();
        }
        List<OpenPowerliftingCandidate> candidates = new ArrayList<>();
        candidateFor(baseSlug).ifPresent(candidates::add);
        for (int suffix = 2; suffix <= MAX_NAME_SEARCH_SUFFIX; suffix++) {
            candidateFor(baseSlug + suffix).ifPresent(candidates::add);
        }
        return candidates;
    }

    private Optional<OpenPowerliftingCandidate> candidateFor(String slug) {
        List<OpMeetRow> rows = fetchMeetRows(slug);
        if (rows.isEmpty()) {
            return Optional.empty();
        }
        return Optional.of(buildCandidate(slug, rows));
    }

    private OpenPowerliftingCandidate buildCandidate(String slug, List<OpMeetRow> rows) {
        OpMeetRow mostRecent = rows.stream()
                .filter(row -> row.date() != null)
                .max(Comparator.comparing(OpMeetRow::date))
                .orElse(rows.get(0));
        Double bestTotal = rows.stream()
                .map(OpMeetRow::totalKg)
                .filter(Objects::nonNull)
                .max(Double::compareTo)
                .orElse(null);
        StringBuilder summary = new StringBuilder();
        if (mostRecent.federation() != null) {
            summary.append(mostRecent.federation()).append(' ');
        }
        summary.append(mostRecent.meetName() != null ? mostRecent.meetName() : "meet");
        if (mostRecent.date() != null) {
            summary.append(" — ").append(mostRecent.date());
        }
        return new OpenPowerliftingCandidate(slug, mostRecent.name(), mostRecent.sex(),
                summary.toString().trim(), bestTotal);
    }

    private String toBaseSlug(String name) {
        if (name == null) {
            return "";
        }
        return NON_ALPHANUMERIC.matcher(name.toLowerCase(Locale.ROOT)).replaceAll("");
    }

    private Optional<List<OpMeetRow>> fetchAndParse(String username) {
        try {
            String csv = restClient.get()
                    .uri("/api/liftercsv/{username}", username)
                    .retrieve()
                    .body(String.class);
            if (csv == null || csv.isBlank()) {
                return Optional.of(List.of());
            }
            return Optional.of(parseCsv(csv));
        } catch (RestClientException e) {
            log.warn("OpenPowerlifting lookup failed for '{}': {}", username, e.getMessage());
            return Optional.empty();
        }
    }

    private List<OpMeetRow> parseCsv(String csv) {
        List<OpMeetRow> rows = new ArrayList<>();
        CSVFormat format = CSVFormat.DEFAULT.builder().setHeader().setSkipHeaderRecord(true).build();
        try (CSVParser parser = format.parse(new StringReader(csv))) {
            for (CSVRecord record : parser) {
                rows.add(new OpMeetRow(
                        record.get("Name"),
                        record.get("Sex"),
                        record.get("Equipment"),
                        parseDouble(record.get("BodyweightKg")),
                        parseDouble(record.get("Best3SquatKg")),
                        parseDouble(record.get("Best3BenchKg")),
                        parseDouble(record.get("Best3DeadliftKg")),
                        parseDouble(record.get("TotalKg")),
                        blankToNull(record.get("Date")),
                        blankToNull(record.get("Federation")),
                        blankToNull(record.get("MeetName"))
                ));
            }
        } catch (IOException | IllegalArgumentException e) {
            log.warn("Failed to parse OpenPowerlifting CSV: {}", e.getMessage());
        }
        return rows;
    }

    private boolean matchesSquatFilter(String equipment, SquatEquipmentFilter filter, boolean includeEquipped) {
        return switch (filter) {
            case ANY -> RAW_EQUIPMENT.contains(equipment)
                    || (includeEquipped && EQUIPPED_EQUIPMENT.contains(equipment));
            case SLEEVES -> "Raw".equals(equipment);
            case WRAPS -> "Wraps".equals(equipment);
        };
    }

    private Double valueFor(OpMeetRow row, LiftType liftType) {
        return switch (liftType) {
            case SQUAT -> row.best3SquatKg();
            case BENCH -> row.best3BenchKg();
            case DEADLIFT -> row.best3DeadliftKg();
            case TOTAL -> row.totalKg();
        };
    }

    private String blankToNull(String value) {
        return (value == null || value.isBlank()) ? null : value;
    }

    private Double parseDouble(String value) {
        if (value == null || value.isBlank()) {
            return null;
        }
        try {
            return Double.parseDouble(value);
        } catch (NumberFormatException e) {
            return null;
        }
    }

    private record CacheEntry(List<OpMeetRow> rows, Instant fetchedAt) {
        boolean isFresh() {
            return Instant.now().isBefore(fetchedAt.plus(CACHE_TTL));
        }
    }
}
