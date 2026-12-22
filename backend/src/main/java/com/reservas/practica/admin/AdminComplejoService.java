package com.reservas.practica.admin;

import com.reservas.practica.admin.dto.ComplejoRequest;
import com.reservas.practica.admin.dto.ComplejoResponse;
import com.reservas.practica.common.exception.RecursoNoEncontradoException;
import com.reservas.practica.common.exception.ReglaNegocioException;
import com.reservas.practica.complejo.Complejo;
import com.reservas.practica.complejo.ComplejoRepository;
import org.springframework.data.domain.Sort;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalTime;
import java.util.List;

@Service
public class AdminComplejoService {

    private final ComplejoRepository complejoRepository;

    public AdminComplejoService(ComplejoRepository complejoRepository) {
        this.complejoRepository = complejoRepository;
    }

    @Transactional(readOnly = true)
    public List<ComplejoResponse> listar() {
        return complejoRepository.findAll(Sort.by("id")).stream()
                .map(ComplejoResponse::from)
                .toList();
    }

    @Transactional
    public ComplejoResponse crear(ComplejoRequest request) {
        validarHorarios(request.horarioApertura(), request.horarioCierre());

        Complejo complejo = new Complejo(
                request.nombre().trim(),
                request.horarioApertura(),
                request.horarioCierre()
        );
        complejo.setDireccion(request.direccion().trim());
        complejo.setActivo(request.activo());

        return ComplejoResponse.from(complejoRepository.save(complejo));
    }

    @Transactional
    public ComplejoResponse actualizar(Long id, ComplejoRequest request) {
        validarHorarios(request.horarioApertura(), request.horarioCierre());

        Complejo complejo = buscarComplejo(id);
        complejo.setNombre(request.nombre().trim());
        complejo.setDireccion(request.direccion().trim());
        complejo.setHoraApertura(request.horarioApertura());
        complejo.setHoraCierre(request.horarioCierre());
        complejo.setActivo(request.activo());

        return ComplejoResponse.from(complejoRepository.save(complejo));
    }

    @Transactional
    public ComplejoResponse cambiarEstado(Long id, boolean activo) {
        Complejo complejo = buscarComplejo(id);
        complejo.setActivo(activo);
        return ComplejoResponse.from(complejoRepository.save(complejo));
    }

    private Complejo buscarComplejo(Long id) {
        return complejoRepository.findById(id)
                .orElseThrow(() -> new RecursoNoEncontradoException("Complejo no encontrado con id: " + id));
    }

    private void validarHorarios(LocalTime apertura, LocalTime cierre) {
        if (!apertura.isBefore(cierre)) {
            throw new ReglaNegocioException("El horario de apertura debe ser anterior al horario de cierre");
        }
    }
}
