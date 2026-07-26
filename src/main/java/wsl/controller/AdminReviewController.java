package wsl.controller;

import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.core.userdetails.UserDetails;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.servlet.mvc.support.RedirectAttributes;
import wsl.model.User;
import wsl.repository.UserRepository;
import wsl.service.OpenPowerliftingSeedService;
import wsl.service.SubmissionService;

import java.util.NoSuchElementException;

@Controller
public class AdminReviewController {

    private static final int SEED_TARGET_COUNT = 50;

    private final SubmissionService submissionService;
    private final UserRepository userRepository;
    private final OpenPowerliftingSeedService openPowerliftingSeedService;

    public AdminReviewController(SubmissionService submissionService, UserRepository userRepository,
                                  OpenPowerliftingSeedService openPowerliftingSeedService) {
        this.submissionService = submissionService;
        this.userRepository = userRepository;
        this.openPowerliftingSeedService = openPowerliftingSeedService;
    }

    @GetMapping("/admin/queue")
    public String queue(Model model) {
        model.addAttribute("submissions", submissionService.pendingQueue());
        return "admin_queue";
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
