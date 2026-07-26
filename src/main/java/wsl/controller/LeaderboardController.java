package wsl.controller;

import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestParam;
import wsl.service.LeaderboardService;
import wsl.service.LeaderboardSort;
import wsl.service.SquatEquipmentFilter;

@Controller
public class LeaderboardController {

    private final LeaderboardService leaderboardService;

    public LeaderboardController(LeaderboardService leaderboardService) {
        this.leaderboardService = leaderboardService;
    }

    @GetMapping("/leaderboard")
    public String leaderboard(@RequestParam(defaultValue = "dots") String sort,
                               @RequestParam(defaultValue = "any") String squat,
                               @RequestParam(defaultValue = "kg") String unit,
                               @RequestParam(defaultValue = "false") boolean equipped,
                               Model model) {
        LeaderboardSort leaderboardSort = parseSort(sort);
        SquatEquipmentFilter squatFilter = parseSquatFilter(squat);
        String resolvedUnit = parseUnit(unit);

        model.addAttribute("rows", leaderboardService.buildLeaderboard(leaderboardSort, squatFilter, equipped));
        model.addAttribute("sort", leaderboardSort.name().toLowerCase());
        model.addAttribute("squat", squatFilter.name().toLowerCase());
        model.addAttribute("unit", resolvedUnit);
        model.addAttribute("equipped", equipped);
        return "leaderboard";
    }

    @GetMapping("/leaderboard/weight-class")
    public String weightClassLeaderboard(@RequestParam(defaultValue = "any") String squat,
                                          @RequestParam(defaultValue = "kg") String unit,
                                          @RequestParam(defaultValue = "false") boolean equipped,
                                          Model model) {
        SquatEquipmentFilter squatFilter = parseSquatFilter(squat);
        String resolvedUnit = parseUnit(unit);

        model.addAttribute("groups", leaderboardService.buildWeightClassLeaderboard(squatFilter, equipped));
        model.addAttribute("squat", squatFilter.name().toLowerCase());
        model.addAttribute("unit", resolvedUnit);
        model.addAttribute("equipped", equipped);
        return "leaderboard_weight_class";
    }

    @GetMapping("/leaderboard/records")
    public String recordsBoard(@RequestParam(defaultValue = "any") String squat,
                                @RequestParam(defaultValue = "kg") String unit,
                                @RequestParam(defaultValue = "false") boolean equipped,
                                Model model) {
        SquatEquipmentFilter squatFilter = parseSquatFilter(squat);
        String resolvedUnit = parseUnit(unit);

        model.addAttribute("groups", leaderboardService.buildRecordsBoard(squatFilter, equipped));
        model.addAttribute("squat", squatFilter.name().toLowerCase());
        model.addAttribute("unit", resolvedUnit);
        model.addAttribute("equipped", equipped);
        return "leaderboard_records";
    }

    private LeaderboardSort parseSort(String sort) {
        try {
            return LeaderboardSort.valueOf(sort.toUpperCase());
        } catch (IllegalArgumentException e) {
            return LeaderboardSort.DOTS;
        }
    }

    private SquatEquipmentFilter parseSquatFilter(String squat) {
        try {
            return SquatEquipmentFilter.valueOf(squat.toUpperCase());
        } catch (IllegalArgumentException e) {
            return SquatEquipmentFilter.ANY;
        }
    }

    private String parseUnit(String unit) {
        return "lb".equals(unit) ? "lb" : "kg";
    }
}
