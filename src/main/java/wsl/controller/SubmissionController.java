package wsl.controller;

import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.core.userdetails.UserDetails;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.ModelAttribute;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.multipart.MultipartFile;
import wsl.dto.SubmissionForm;
import wsl.model.LiftEquipment;
import wsl.model.LiftType;
import wsl.model.User;
import wsl.repository.UserRepository;
import wsl.service.OpenPowerliftingService;
import wsl.service.SubmissionService;
import wsl.service.UnitFormatter;
import wsl.service.UserService;

import java.util.ArrayList;
import java.util.List;
import java.util.NoSuchElementException;

@Controller
public class SubmissionController {

    private final SubmissionService submissionService;
    private final UserRepository userRepository;
    private final UserService userService;
    private final OpenPowerliftingService openPowerliftingService;
    private final UnitFormatter unitFormatter;

    public SubmissionController(SubmissionService submissionService, UserRepository userRepository,
                                 UserService userService, OpenPowerliftingService openPowerliftingService,
                                 UnitFormatter unitFormatter) {
        this.submissionService = submissionService;
        this.userRepository = userRepository;
        this.userService = userService;
        this.openPowerliftingService = openPowerliftingService;
        this.unitFormatter = unitFormatter;
    }

    @GetMapping("/submit")
    public String submitForm(Model model) {
        model.addAttribute("submissionForm", new SubmissionForm());
        return "submit";
    }

    @PostMapping("/submit")
    public String submit(@ModelAttribute SubmissionForm submissionForm,
                          @RequestParam(value = "squatMedia", required = false) MultipartFile squatMedia,
                          @RequestParam(value = "benchMedia", required = false) MultipartFile benchMedia,
                          @RequestParam(value = "deadliftMedia", required = false) MultipartFile deadliftMedia,
                          @RequestParam(value = "totalMedia", required = false) MultipartFile totalMedia,
                          @AuthenticationPrincipal UserDetails principal,
                          Model model) {
        User submitter = currentUser(principal);
        LiftEquipment equipment = "equipped".equalsIgnoreCase(submissionForm.getEquipment())
                ? LiftEquipment.EQUIPPED
                : LiftEquipment.RAW;
        String unit = "lb".equalsIgnoreCase(submissionForm.getUnit()) ? "lb" : "kg";
        double bodyweightKg = unitFormatter.toKg(submissionForm.getBodyweight(), unit);

        record Entry(LiftType liftType, Double weightKg, MultipartFile media) {
        }
        List<Entry> entries = List.of(
                new Entry(LiftType.SQUAT, toKgOrNull(submissionForm.getSquatWeight(), unit), squatMedia),
                new Entry(LiftType.BENCH, toKgOrNull(submissionForm.getBenchWeight(), unit), benchMedia),
                new Entry(LiftType.DEADLIFT, toKgOrNull(submissionForm.getDeadliftWeight(), unit), deadliftMedia),
                new Entry(LiftType.TOTAL, toKgOrNull(submissionForm.getTotalWeight(), unit), totalMedia)
        );

        List<String> errors = new ArrayList<>();
        int submittedCount = 0;
        for (Entry entry : entries) {
            boolean hasWeight = entry.weightKg() != null && entry.weightKg() > 0;
            boolean hasMedia = entry.media() != null && !entry.media().isEmpty();
            if (!hasWeight && !hasMedia) {
                continue;
            }
            if (!hasWeight || !hasMedia) {
                errors.add(entry.liftType() + ": enter a weight and upload proof to submit this lift.");
                continue;
            }
            try {
                submissionService.submit(submitter, entry.liftType(), entry.weightKg(),
                        bodyweightKg, submissionForm.getGender(), equipment, entry.media());
                submittedCount++;
            } catch (IllegalArgumentException e) {
                errors.add(entry.liftType() + ": " + e.getMessage());
            }
        }

        if (submittedCount == 0) {
            String message = errors.isEmpty()
                    ? "Add at least one lift — enter a weight and upload proof."
                    : String.join(" ", errors);
            model.addAttribute("error", message);
            model.addAttribute("submissionForm", submissionForm);
            return "submit";
        }
        return "redirect:/my-submissions";
    }

    @GetMapping("/my-submissions")
    public String mySubmissions(@AuthenticationPrincipal UserDetails principal, Model model) {
        User user = currentUser(principal);
        populateMySubmissionsModel(model, user);
        return "my_submissions";
    }

    @PostMapping("/my-submissions/openpowerlifting-search")
    public String searchOpenPowerlifting(@RequestParam("name") String name,
                                          @AuthenticationPrincipal UserDetails principal,
                                          Model model) {
        User user = currentUser(principal);
        populateMySubmissionsModel(model, user);
        model.addAttribute("opSearchName", name);
        model.addAttribute("opCandidates", openPowerliftingService.searchCandidates(name));
        return "my_submissions";
    }

    @PostMapping("/my-submissions/openpowerlifting-username")
    public String updateOpenPowerliftingUsername(@RequestParam("openPowerliftingUsername") String openPowerliftingUsername,
                                                   @AuthenticationPrincipal UserDetails principal,
                                                   Model model) {
        User user = currentUser(principal);
        try {
            userService.updateOpenPowerliftingUsername(user, openPowerliftingUsername);
        } catch (IllegalArgumentException e) {
            populateMySubmissionsModel(model, user);
            model.addAttribute("error", e.getMessage());
            return "my_submissions";
        }
        return "redirect:/my-submissions";
    }

    @PostMapping("/my-submissions/instagram-handle")
    public String updateInstagramHandle(@RequestParam("instagramHandle") String instagramHandle,
                                         @AuthenticationPrincipal UserDetails principal,
                                         Model model) {
        User user = currentUser(principal);
        try {
            userService.updateInstagramHandle(user, instagramHandle);
        } catch (IllegalArgumentException e) {
            populateMySubmissionsModel(model, user);
            model.addAttribute("error", e.getMessage());
            return "my_submissions";
        }
        return "redirect:/my-submissions";
    }

    private void populateMySubmissionsModel(Model model, User user) {
        model.addAttribute("submissions", submissionService.submissionsFor(user));
        model.addAttribute("user", user);
    }

    private Double toKgOrNull(Double value, String unit) {
        return value == null ? null : unitFormatter.toKg(value, unit);
    }

    private User currentUser(UserDetails principal) {
        return userRepository.findByUsername(principal.getUsername())
                .orElseThrow(() -> new NoSuchElementException("Logged-in user not found: " + principal.getUsername()));
    }
}
