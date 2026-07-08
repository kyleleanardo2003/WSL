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
import wsl.model.LiftType;
import wsl.model.User;
import wsl.repository.UserRepository;
import wsl.service.SubmissionService;

import java.util.NoSuchElementException;

@Controller
public class SubmissionController {

    private final SubmissionService submissionService;
    private final UserRepository userRepository;

    public SubmissionController(SubmissionService submissionService, UserRepository userRepository) {
        this.submissionService = submissionService;
        this.userRepository = userRepository;
    }

    @GetMapping("/submit")
    public String submitForm(Model model) {
        model.addAttribute("submissionForm", new SubmissionForm());
        model.addAttribute("liftTypes", LiftType.values());
        return "submit";
    }

    @PostMapping("/submit")
    public String submit(@ModelAttribute SubmissionForm submissionForm,
                          @RequestParam("mediaFile") MultipartFile mediaFile,
                          @AuthenticationPrincipal UserDetails principal,
                          Model model) {
        User submitter = currentUser(principal);
        try {
            submissionService.submit(submitter, submissionForm.getLiftType(), submissionForm.getWeightKg(),
                    submissionForm.getBodyweightKg(), submissionForm.getGender(), mediaFile);
        } catch (IllegalArgumentException e) {
            model.addAttribute("error", e.getMessage());
            model.addAttribute("submissionForm", submissionForm);
            model.addAttribute("liftTypes", LiftType.values());
            return "submit";
        }
        return "redirect:/my-submissions";
    }

    @GetMapping("/my-submissions")
    public String mySubmissions(@AuthenticationPrincipal UserDetails principal, Model model) {
        User user = currentUser(principal);
        model.addAttribute("submissions", submissionService.submissionsFor(user));
        return "my_submissions";
    }

    private User currentUser(UserDetails principal) {
        return userRepository.findByUsername(principal.getUsername())
                .orElseThrow(() -> new NoSuchElementException("Logged-in user not found: " + principal.getUsername()));
    }
}
