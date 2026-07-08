package wsl.controller;

import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.GetMapping;
import wsl.service.SubmissionService;

@Controller
public class LeaderboardController {

    private final SubmissionService submissionService;

    public LeaderboardController(SubmissionService submissionService) {
        this.submissionService = submissionService;
    }

    @GetMapping("/leaderboard")
    public String leaderboard(Model model) {
        model.addAttribute("submissions", submissionService.leaderboard());
        return "leaderboard";
    }
}
