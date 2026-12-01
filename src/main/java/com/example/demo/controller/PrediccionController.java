package com.example.demo.controller;

import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import com.example.demo.dto.PrediccionResponse;
import com.example.demo.service.PrediccionService;

@RestController
@RequestMapping("/api/reportes/prediccion")
public class PrediccionController {

    private final PrediccionService service;

    public PrediccionController(PrediccionService service) {
        this.service = service;
    }

    @GetMapping
    public PrediccionResponse calcular() {
        return service.calcular();
    }
}