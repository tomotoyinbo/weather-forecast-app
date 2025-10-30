package io.pay.bly.weatherforecastapp.controller;

import io.pay.bly.weatherforecastapp.model.WeatherReport;
import io.pay.bly.weatherforecastapp.service.WeatherService;
import jakarta.validation.constraints.NotBlank;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.validation.annotation.Validated;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestParam;

@Controller
@Validated
public class WeatherController {

    private final WeatherService weatherService;

    public WeatherController(WeatherService weatherService) {
        this.weatherService = weatherService;
    }

    @GetMapping("/")
    public String home() {
        return "index";
    }

    @PostMapping("/forecast")
    public String forecast(@RequestParam("address") @NotBlank String address, Model model) {

        try {
            WeatherReport weatherReport = weatherService.getCurrentWeatherReport(address);
            model.addAttribute("report", weatherReport);
        } catch (IllegalArgumentException ex) {
            model.addAttribute("error", ex.getMessage());
        } catch (Exception ex) {
            model.addAttribute("error", "Unable to fetch forecast. Please try again shortly.");
        }

        model.addAttribute("address", address);

        return "index";
    }
}
