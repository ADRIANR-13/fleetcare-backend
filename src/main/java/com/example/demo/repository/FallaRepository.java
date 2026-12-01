package com.example.demo.repository;

import java.util.List;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;

import com.example.demo.dto.FallasPorVehiculo;
import com.example.demo.model.Falla;

public interface FallaRepository extends JpaRepository<Falla, Long> {

    List<Falla> findByVehiculoIdOrderByFechaDesc(Long vehiculoId);

    long countByResueltaFalse();

    List<Falla> findByResueltaFalse();

    @Query("select new com.example.demo.dto.FallasPorVehiculo(v.placa, count(f)) " +
           "from Falla f join f.vehiculo v group by v.placa order by count(f) desc")
    List<FallasPorVehiculo> fallasPorVehiculo();
}