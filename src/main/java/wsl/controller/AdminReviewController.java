package wsl.controller;

import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.core.userdetails.UserDetails;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.ModelAttribute;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.servlet.mvc.support.RedirectAttributes;
import wsl.dto.AdminLiftForm;
import wsl.model.LiftEquipment;
import wsl.model.LiftType;
import wsl.model.User;
import wsl.repository.UserRepository;
import wsl.service.OpenPowerliftingSeedService;
import wsl.service.SubmissionService;
import wsl.service.UnitFormatter;
import wsl.service.UserService;

import java.util.ArrayList;
import java.util.List;
import java.util.NoSuchElementException;

@Controller
public class AdminReviewController {

    private static final int SEED_TARGET_COUNT = 50;

    private final SubmissionService submissionService;
    private final UserRepository userRepository;
    private final OpenPowerliftingSeedService openPowerliftingSeedService;
    private final UserService userService;
    private final UnitFormatter unitFormatter;

    public AdminReviewController(SubmissionService submissionService, UserRepository userRepository,
                                  OpenPowerliftingSeedService openPowerliftingSeedService,
                                  UserService userService, UnitFormatter unitFormatter) {
        this.submissionService = submissionService;
        this.userRepository = userRepository;
        this.openPowerliftingSeedService = openPowerliftingSeedService;
        this.userService = userService;
        this.unitFormatter = unitFormatter;
    }

    @GetMapping("/admin/queue")
    public String queue(Model model) {
        model.addAttribute("submissions", submissionService.pendingQueue());
        model.addAttribute("adminLiftForm", new AdminLiftForm());
        return "admin_queue";
    }

    @PostMapping("/admin/lifts/add")
    public String addLift(@ModelAttribute AdminLiftForm form, @AuthenticationPrincipal UserDetails principal,
                           Model model) {
        User reviewer = currentUser(principal);
        String unit = "lb".equalsIgnoreCase(form.getUnit()) ? "lb" : "kg";
        LiftEquipment equipment = "equipped".equalsIgnoreCase(form.getEquipment())
                ? LiftEquipment.EQUIPPED
                : LiftEquipment.RAW;

        List<String> errors = new ArrayList<>();
        int addedCount = 0;
        try {
            User lifter = userService.findOrCreateLifter(form.getLifterName());
            double bodyweightKg = unitFormatter.toKg(form.getBodyweight(), unit);

            record Entry(LiftType liftType, Double weight) {
            }
            List<Entry> entries = List.of(
                    new Entry(LiftType.SQUAT, toKgOrNull(form.getSquatWeight(), unit)),
                    new Entry(LiftType.BENCH, toKgOrNull(form.getBenchWeight(), unit)),
                    new Entry(LiftType.DEADLIFT, toKgOrNull(form.getDeadliftWeight(), unit)),
                    new Entry(LiftType.TOTAL, toKgOrNull(form.getTotalWeight(), unit))
            );
            for (Entry entry : entries) {
                if (entry.weight() == null || entry.weight() <= 0) {
                    continue;
                }
                try {
                    submissionService.submitByAdmin(lifter, entry.liftType(), entry.weight(), bodyweightKg,
                            form.getGender(), equipment, reviewer);
                    addedCount++;
                } catch (IllegalArgumentException e) {
                    errors.add(entry.liftType() + ": " + e.getMessage());
                }
            }
            if (addedCount == 0 && errors.isEmpty()) {
                errors.add("Enter at least one lift weight.");
            }
        } catch (IllegalArgumentException e) {
            errors.add(e.getMessage());
        }

        if (!errors.isEmpty()) {
            model.addAttribute("addLiftError", String.join(" ", errors));
        }
        if (addedCount > 0) {
            model.addAttribute("addLiftResult", addedCount + " lift(s) added for " + form.getLifterName() + ".");
        }
        model.addAttribute("submissions", submissionService.pendingQueue());
        model.addAttribute("adminLiftForm", errors.isEmpty() ? new AdminLiftForm() : form);
        return "admin_queue";
    }

    private Double toKgOrNull(Double value, String unit) {
        return value == null ? null : unitFormatter.toKg(value, unit);
    }

    @PostMapping("/admin/queue/{id}/approve")
    public String approve(@PathVariable Long id, @AuthenticationPrincipal UserDetails principal) {
        submissionService.approve(id, currentUser(principal));
        return "redirect:/admin/queue";
    }

    @PostMapping("/admin/queue/{id}/reject")
    public String reject(@PathVariable Long id, @RequestParam(required = false) String reason,
                          @AuthenticationPrincipal UserDetails principal) {
        submissionService.reject(id, currentUser(principal), reason);
        return "redirect:/admin/queue";
    }

    @PostMapping("/admin/users/reset-password")
    public String resetPassword(@RequestParam String username, RedirectAttributes redirectAttributes) {
        try {
            userService.resetPasswordToDefault(username);
            redirectAttributes.addFlashAttribute("resetPasswordResult",
                    "Password for " + username + " reset to \"" + UserService.DEFAULT_RESET_PASSWORD + "\".");
        } catch (IllegalArgumentException e) {
            redirectAttributes.addFlashAttribute("resetPasswordError", e.getMessage());
        }
        return "redirect:/admin/queue";
    }

    @PostMapping("/admin/users/clear")
    public String clearAthlete(@RequestParam String username, RedirectAttributes redirectAttributes) {
        try {
            userService.deleteAthlete(username);
            redirectAttributes.addFlashAttribute("clearAthleteResult", username + " and all their lifts were cleared.");
        } catch (IllegalArgumentException e) {
            redirectAttributes.addFlashAttribute("clearAthleteError", e.getMessage());
        }
        return "redirect:/admin/queue";
    }

    @PostMapping("/admin/seed-lifters")
    public String seedLifters(@AuthenticationPrincipal UserDetails principal, RedirectAttributes redirectAttributes) {
        int created = openPowerliftingSeedService.seedFromOpenPowerlifting(SEED_TARGET_COUNT, currentUser(principal));
        redirectAttributes.addFlashAttribute("seedResult", created + " lifter(s) added from OpenPowerlifting.");
        return "redirect:/admin/queue";
    }

    private User currentUser(UserDetails principal) {
        return userRepository.findByUsername(principal.getUsername())
                .orElseThrow(() -> new NoSuchElementException("Logged-in user not found: " + principal.getUsername()));
    }
}
