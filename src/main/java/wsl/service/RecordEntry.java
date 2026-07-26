package wsl.service;

import wsl.model.LiftType;

public record RecordEntry(LiftType liftType, String lifterUsername, double weightKg,
                           String openPowerliftingUsername, String instagramHandle) {
}
