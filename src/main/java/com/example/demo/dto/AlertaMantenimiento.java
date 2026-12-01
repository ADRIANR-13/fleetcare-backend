package com.example.demo.dto;

import java.time.LocalDate;

public record AlertaMantenimiento(
        Long vehiculoId,
        String placa,
        String tipo,
        String estado,
        Double kmActual,
        Double kmProximo,
        Double kmRestantes,
        LocalDate fechaProxima,
        Long diasRestantes,
        String detalle) {}