# WSL Website Project — Context

"The Well's Strongest Lifter" — a Spring Boot web app where users submit powerlifting
lift attempts (with photo/video proof), admins review and approve/reject them, and
approved lifts are ranked on a public leaderboard by DOTS score.

## Stack

- Java 21, Spring Boot 3.4.5 (web, data-jpa, thymeleaf, security)
- H2 file-based database (`./data/wsl`, gitignored) — Postgres driver also on the
  classpath but not wired up as the active profile
- Thymeleaf server-rendered templates + `thymeleaf-extras-springsecurity6`
- Uploaded media stored on disk under `./uploads` (gitignored), served via a
  `/uploads/**` resource handler
- Maven build (`mvnw`)

## Package layout (`src/main/java/wsl`)

- `WslApplication` — entry point
- `config/`
  - `SecurityConfig` — form login/logout, BCrypt password encoder, route
    authorization rules (public: `/`, `/leaderboard`, `/login`, `/register`,
    `/app.css`, `/uploads/**`; `/admin/**` requires `ROLE_ADMIN`; `/submit` and
    `/my-submissions` require auth), H2 console permitted + CSRF exempted for it,
    same-origin frame options (needed for the H2 console)
  - `FileStorageConfig` — maps `/uploads/**` to the configured upload directory
- `model/` — JPA entities/enums: `User` (username/email/passwordHash/role),
  `LiftSubmission` (submitter, lift type, weight, bodyweight, gender, media
  filename + content type, status, DOTS score, reviewer, rejection reason,
  timestamps), `LiftType` (SQUAT/BENCH/DEADLIFT/TOTAL), `Role` (USER/ADMIN),
  `SubmissionStatus` (PENDING/APPROVED/REJECTED)
- `repository/` — Spring Data JPA repos for `User` and `LiftSubmission`
  (queries by status, by submitter, existence checks by username/email/role)
- `service/`
  - `UserService` — implements `UserDetailsService`; registration validation
    (username ≥3 chars, email must contain "@" — not real format/deliverability
    validation, password ≥8 chars, uniqueness); seeds a single ADMIN account on
    startup from `WSL_ADMIN_USERNAME`/`WSL_ADMIN_PASSWORD` env vars if neither is
    blank and no admin exists yet (`WSL_ADMIN_EMAIL` is optional, defaults to
    `admin@wsl.local`)
  - `FileStorageService` — allowlists the **client-declared** `Content-Type`
    header (jpeg/png/webp/gif, mp4/mov/webm) and derives the stored extension
    from that map rather than the client-supplied filename, so a spoofed
    filename extension can't smuggle a script in with a matching MIME type.
    This is declared-header allowlisting only — it does not sniff magic bytes
    or otherwise inspect file contents, so a file whose bytes don't match its
    declared `Content-Type` would still pass. Stores files under a random UUID
    name; served publicly and unauthenticated via `/uploads/**`.
  - `RankingService` — computes DOTS score from lift weight, bodyweight, and
    gender using published polynomial coefficients (separate men/women curves)
  - `SubmissionService` — validation (weight 0–500kg, bodyweight 25–300kg,
    gender must be male/female), create/approve/reject workflows, leaderboard
    and per-user submission queries; deletes the stored file if saving the
    submission entity fails
- `controller/`
  - `HomeController` — `/`
  - `AuthController` — `/login`, `/register`
  - `SubmissionController` — `/submit` (GET/POST), `/my-submissions`
  - `AdminReviewController` — `/admin/queue`, approve/reject POST endpoints
  - `LeaderboardController` — `/leaderboard`
- `dto/` — `RegistrationForm`, `SubmissionForm` (plain form-binding objects)

## Templates (`src/main/resources/templates`)

`index.html`, `login.html`, `register.html`, `submit.html`, `my_submissions.html`,
`admin_queue.html`, `leaderboard.html`, plus a shared `fragments/nav.html`.
Styling in `static/app.css`.

## Data & auth flow

1. User registers (`UserService.register`) → stored with BCrypt password hash,
   role `USER`.
2. Logged-in user submits a lift (`SubmissionController` → `SubmissionService.submit`)
   with a media file; status starts `PENDING`.
3. Admin (`ROLE_ADMIN`) reviews the queue at `/admin/queue` and approves or
   rejects. Approval computes and stores the DOTS score via `RankingService`.
4. `/leaderboard` (public) lists `APPROVED` submissions ordered by DOTS score
   descending.
5. `/my-submissions` (authenticated) shows a user's own submission history.

## Notable conventions / gotchas

- DB and uploads directories are gitignored — fresh checkouts start empty;
  `spring.jpa.hibernate.ddl-auto=update` will (re)create schema automatically.
- No admin exists until `WSL_ADMIN_USERNAME`/`WSL_ADMIN_PASSWORD` are set as
  env vars on first boot (one-time seed, skipped if any ADMIN already exists).
- **H2 console is a real exposure risk as configured**, not just a local-dev
  nicety: it's mounted at `/h2-console`, `permitAll` (no auth required), CSRF
  is exempted for it, and frame options are relaxed so it can render — and it
  logs in with `sa`/blank password (`application.properties`). If this app is
  ever reachable outside localhost with this config unchanged, anyone can open
  the console and read/write the entire database. Disable it (or restrict
  `SecurityConfig`'s `/h2-console/**` matcher) before any non-local deployment.
- Only one admin is seeded via `existsByRole(ADMIN)` check; there's no UI to
  promote additional users to ADMIN.
