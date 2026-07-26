package wsl.service;

public record LeaderboardRow(String lifterUsername, String gender, double bodyweightKg, String weightClass,
                              Double squatKg, boolean squatSourced,
                              Double benchKg, boolean benchSourced,
                              Double deadliftKg, boolean deadliftSourced,
                              Double totalKg, boolean totalSourced, double dotsScore,
                              String openPowerliftingUsername, String instagramHandle) {
}
