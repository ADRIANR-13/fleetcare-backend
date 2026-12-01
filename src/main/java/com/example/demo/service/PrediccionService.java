package com.example.demo.service;

import java.time.LocalDate;
import java.time.temporal.ChronoUnit;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.stream.Collectors;

import org.springframework.stereotype.Service;

import com.example.demo.dto.AlertaMantenimiento;
import com.example.demo.dto.PrediccionResponse;
import com.example.demo.dto.RiesgoVehiculo;
import com.example.demo.model.CategoriaMantenimiento;
import com.example.demo.model.EstadoMantenimiento;
import com.example.demo.model.Falla;
import com.example.demo.model.GravedadFalla;
import com.example.demo.model.Mantenimiento;
import com.example.demo.model.TipoMantenimiento;
import com.example.demo.model.Vehiculo;
import com.example.demo.repository.FallaRepository;
import com.example.demo.repository.MantenimientoRepository;
import com.example.demo.repository.TipoMantenimientoRepository;
import com.example.demo.repository.VehiculoRepository;

@Service
public class PrediccionService {

    private static final double UMBRAL_KM = 1000;
    private static final long UMBRAL_DIAS = 15;

    private final VehiculoRepository vehiculoRepository;
    private final TipoMantenimientoRepository tipoRepository;
    private final MantenimientoRepository mantenimientoRepository;
    private final FallaRepository fallaRepository;

    public PrediccionService(VehiculoRepository vehiculoRepository,
                             TipoMantenimientoRepository tipoRepository,
                             MantenimientoRepository mantenimientoRepository,
                             FallaRepository fallaRepository) {
        this.vehiculoRepository = vehiculoRepository;
        this.tipoRepository = tipoRepository;
        this.mantenimientoRepository = mantenimientoRepository;
        this.fallaRepository = fallaRepository;
    }

    public PrediccionResponse calcular() {
        List<Vehiculo> vehiculos = vehiculoRepository.findAll().stream()
                .filter(v -> !"FUERA_DE_SERVICIO".equals(v.getEstado()))
                .toList();

        List<TipoMantenimiento> tipos = tipoRepository.findAll().stream()
                .filter(t -> t.getCategoria() == CategoriaMantenimiento.PREVENTIVO)
                .filter(t -> t.getIntervaloKm() != null || t.getIntervaloDias() != null)
                .toList();

        Map<Long, List<Falla>> fallasPorVehiculo = fallaRepository.findByResueltaFalse().stream()
                .collect(Collectors.groupingBy(f -> f.getVehiculo().getId()));

        List<AlertaMantenimiento> alertas = new ArrayList<>();
        List<RiesgoVehiculo> riesgos = new ArrayList<>();

        for (Vehiculo v : vehiculos) {
            int vencidos = 0;
            int proximos = 0;

            for (TipoMantenimiento t : tipos) {
                AlertaMantenimiento a = evaluar(v, t);
                if ("VENCIDO".equals(a.estado())) {
                    vencidos++;
                } else if ("PROXIMO".equals(a.estado())) {
                    proximos++;
                }
                if (!"AL_DIA".equals(a.estado())) {
                    alertas.add(a);
                }
            }

            List<Falla> fallas = fallasPorVehiculo.getOrDefault(v.getId(), List.of());
            int fallasAltas = (int) fallas.stream()
                    .filter(f -> f.getGravedad() == GravedadFalla.ALTA)
                    .count();

            int puntaje = vencidos * 3 + proximos + fallas.size() * 2 + fallasAltas * 2;
            String nivel = puntaje >= 8 ? "ALTO" : puntaje >= 3 ? "MEDIO" : "BAJO";

            riesgos.add(new RiesgoVehiculo(v.getId(), v.getPlaca(), nivel, puntaje,
                    vencidos, proximos, fallas.size(), fallasAltas));
        }

        alertas.sort(Comparator
                .comparing((AlertaMantenimiento a) -> prioridad(a.estado()))
                .thenComparing(AlertaMantenimiento::placa));
        riesgos.sort(Comparator.comparingInt(RiesgoVehiculo::puntaje).reversed());

        return new PrediccionResponse(alertas, riesgos);
    }

    private int prioridad(String estado) {
        return switch (estado) {
            case "VENCIDO" -> 0;
            case "PROXIMO" -> 1;
            default -> 2;
        };
    }

    private AlertaMantenimiento evaluar(Vehiculo v, TipoMantenimiento t) {
        Optional<Mantenimiento> ultimo = mantenimientoRepository
                .findFirstByVehiculoIdAndTipoIdAndEstadoOrderByFechaDesc(
                        v.getId(), t.getId(), EstadoMantenimiento.COMPLETADO);

        // Sin servicio registrado no hay base para calcular: no se inventa nada.
        if (ultimo.isEmpty()) {
            return new AlertaMantenimiento(v.getId(), v.getPlaca(), t.getNombre(), "SIN_HISTORIAL",
                    v.getKilometraje(), null, null, null, null,
                    "Sin servicio registrado: registra el último para activar el seguimiento");
        }

        Mantenimiento m = ultimo.get();
        Double kmProximo = null;
        Double kmRestantes = null;
        LocalDate fechaProxima = null;
        Long diasRestantes = null;

        if (t.getIntervaloKm() != null) {
            kmProximo = m.getKilometraje() + t.getIntervaloKm();
            kmRestantes = kmProximo - v.getKilometraje();
        }

        if (t.getIntervaloDias() != null && m.getFecha() != null) {
            fechaProxima = m.getFecha().plusDays(t.getIntervaloDias());
            diasRestantes = ChronoUnit.DAYS.between(LocalDate.now(), fechaProxima);
        }

        boolean vencido = (kmRestantes != null && kmRestantes <= 0)
                || (diasRestantes != null && diasRestantes < 0);
        boolean proximo = (kmRestantes != null && kmRestantes <= UMBRAL_KM)
                || (diasRestantes != null && diasRestantes <= UMBRAL_DIAS);

        String estado = vencido ? "VENCIDO" : proximo ? "PROXIMO" : "AL_DIA";

        String detalle = String.format("Último servicio: %s a %.0f km", m.getFecha(), m.getKilometraje());

        return new AlertaMantenimiento(v.getId(), v.getPlaca(), t.getNombre(), estado,
                v.getKilometraje(), kmProximo, kmRestantes, fechaProxima, diasRestantes, detalle);
    }
}