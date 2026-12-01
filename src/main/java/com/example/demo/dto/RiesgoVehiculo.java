package com.example.demo.dto;

public record RiesgoVehiculo(
        Long vehiculoId,
        String placa,
        String nivel,
        int puntaje,
        int vencidos,
        int proximos,
        int fallasAbiertas,
        int fallasAltas) {}