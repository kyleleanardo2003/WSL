A Spring Boot web app where lifters submit powerlifting attempts with photo or video proof, admins review them, and approved lifts are ranked by DOTS score.

## Features
- Register and log in (BCrypt-hashed passwords, form login). Two roles: `USER` and `ADMIN`.
- Submit squat, bench, deadlift and total attempts with bodyweight, gender and an uploaded photo or video (JPEG, PNG, WebP, GIF, MP4, MOV, WebM).
- Kg/lb unit toggle on the submission form; "My submissions" page for each lifter.
- Admin review queue: approve or reject submissions. Admins can also add lifts for lifters who have not registered yet; the account can be claimed at signup.
- Public leaderboards: overall (sorted by DOTS or total), by weight class, and records.
- DOTS scoring using the published coefficients, separate for men and women.
- OpenPowerlifting integration: link a profile by name search or username and pull competition results from its public CSV endpoint; an admin action seeds the leaderboard with real OpenPowerlifting lifters.

## Tech stack
Java, Spring Boot 3.4.5 (Web, Data JPA, Security, Thymeleaf), H2 file database, Apache Commons CSV, Maven wrapper. A PostgreSQL driver is included but the default config uses H2.

## How to run
Prerequisite: a JDK matching `java.version` in `pom.xml` (currently 25).

```
./mvnw spring-boot:run        # Windows: mvnw.cmd spring-boot:run
```

Then open http://localhost:8080 (Spring Boot default port).

Optional configuration (environment variables, values not included here):
- `WSL_ADMIN_USERNAME` and `WSL_ADMIN_PASSWORD`: if both are set, an `ADMIN` account is created on first boot when none exists.

Data is stored in `./data` and uploads in `./uploads` (both git-ignored).

## Project structure
```
src/main/java/wsl/
  config/       security rules, upload resource mapping
  controller/   auth, submissions, admin review, leaderboards
  model/        User, LiftSubmission, enums (Role, LiftType, status, equipment)
  service/      ranking (DOTS), leaderboards, file storage, OpenPowerlifting
  repository/   Spring Data JPA repositories
src/main/resources/templates/   Thymeleaf pages
```

## Screenshots
<!-- Add a screenshot: docs/screenshot.png -->

## What I learned (draft for Kyle to edit)
- Securing routes by role with Spring Security and storing hashed passwords.
- Handling file uploads and serving them back from disk.
- Calling an external data source (OpenPowerlifting) and turning it into ranked results.
