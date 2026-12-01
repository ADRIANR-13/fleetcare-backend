package com.example.demo.dto;

import java.util.List;

public record PrediccionResponse(
        List<AlertaMantenimiento> alertas,
        List<RiesgoVehiculo> riesgos) {}