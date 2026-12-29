package com.reservas.practica.admin;

import com.reservas.practica.admin.dto.CanchaRequest;
import com.reservas.practica.admin.dto.CanchaResponse;
import com.reservas.practica.common.exception.RecursoNoEncontradoException;
import com.reservas.practica.complejo.Cancha;
import com.reservas.practica.complejo.CanchaRepository;
import com.reservas.practica.complejo.Complejo;
import com.reservas.practica.complejo.ComplejoRepository;
import com.reservas.practica.tarifa.TarifaHoraria;
import com.reservas.practica.tarifa.TarifaHorariaRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.util.List;

@Service
public class AdminCanchaService {

    private final CanchaRepository canchaRepository;
    private final ComplejoRepository complejoRepository;
    private final TarifaHorariaRepository tarifaHorariaRepository;

    public AdminCanchaService(
            CanchaRepository canchaRepository,
            ComplejoRepository complejoRepository,
            TarifaHorariaRepository tarifaHorariaRepository) {
        this.canchaRepository = canchaRepository;
        this.complejoRepository = complejoRepository;
        this.tarifaHorariaRepository = tarifaHorariaRepository;
    }

    @Transactional(readOnly = true)
    public List<CanchaResponse> listar(Long complejoId) {
        List<Cancha> canchas = complejoId != null
                ? canchaRepository.findByComplejoIdWithComplejo(complejoId)
                : canchaRepository.findAllWithComplejo();

        return canchas.stream()
                .map(cancha -> CanchaResponse.from(cancha, obtenerPrecioVigente(cancha.getId())))
                .toList();
    }

    @Transactional
    public CanchaResponse crear(CanchaRequest request) {
        Complejo complejo = buscarComplejo(request.complejoId());

        Cancha cancha = new Cancha(complejo, request.nombre().trim(), request.activo());
        cancha.setDeporte(request.deporte());
        Cancha guardada = canchaRepository.save(cancha);

        tarifaHorariaRepository.save(new TarifaHoraria(guardada, request.precioHora()));
        return CanchaResponse.from(guardada, request.precioHora());
    }

    @Transactional
    public CanchaResponse actualizar(Long id, CanchaRequest request) {
        Cancha cancha = buscarCancha(id);
        Complejo complejo = buscarComplejo(request.complejoId());

        cancha.setComplejo(complejo);
        cancha.setNombre(request.nombre().trim());
        cancha.setDeporte(request.deporte());
        cancha.setActiva(request.activo());
        Cancha guardada = canchaRepository.save(cancha);

        BigDecimal precioActual = obtenerPrecioVigente(guardada.getId());
        if (precioActual == null || precioActual.compareTo(request.precioHora()) != 0) {
            tarifaHorariaRepository.save(new TarifaHoraria(guardada, request.precioHora()));
        }

        return CanchaResponse.from(guardada, request.precioHora());
    }

    @Transactional
    public CanchaResponse cambiarEstado(Long id, boolean activo) {
        Cancha cancha = buscarCancha(id);
        cancha.setActiva(activo);
        Cancha guardada = canchaRepository.save(cancha);
        return CanchaResponse.from(guardada, obtenerPrecioVigente(guardada.getId()));
    }

    private Cancha buscarCancha(Long id) {
        return canchaRepository.findByIdWithComplejo(id)
                .orElseThrow(() -> new RecursoNoEncontradoException("Cancha no encontrada con id: " + id));
    }

    private Complejo buscarComplejo(Long id) {
        return complejoRepository.findById(id)
                .orElseThrow(() -> new RecursoNoEncontradoException("Complejo no encontrado con id: " + id));
    }

    private BigDecimal obtenerPrecioVigente(Long canchaId) {
        return tarifaHorariaRepository.findFirstByCanchaIdOrderByCreadaEnDescIdDesc(canchaId)
                .map(TarifaHoraria::getPrecio)
                .orElse(null);
    }
}
