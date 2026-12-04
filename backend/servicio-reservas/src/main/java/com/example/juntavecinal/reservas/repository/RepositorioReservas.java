package com.example.juntavecinal.reservas.repository;
import com.example.juntavecinal.reservas.model.*;
import org.springframework.data.domain.*;
import org.springframework.data.jpa.repository.*;
import org.springframework.data.repository.query.Param;
import java.time.*;
import java.util.*;
public interface RepositorioReservas extends JpaRepository<Reserva, UUID> {
    @Query("select r from Reserva r where r.idSolicitante = :idSolicitante")
    Page<Reserva> listarPorSolicitante(@Param("idSolicitante") UUID idSolicitante, Pageable pagina);
    @Query("select r.hora from Reserva r where r.fecha = :fecha and r.estado = :estado")
    List<LocalTime> listarHorasPorEstado(@Param("fecha") LocalDate fecha, @Param("estado") EstadoReserva estado);
    @Query("select count(r) > 0 from Reserva r where r.fecha = :fecha and r.hora = :hora and r.estado = :estado")
    boolean existeEnBloque(@Param("fecha") LocalDate fecha, @Param("hora") LocalTime hora, @Param("estado") EstadoReserva estado);
}
