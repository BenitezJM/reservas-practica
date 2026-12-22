package com.reservas.practica.admin;

import com.reservas.practica.admin.dto.ComplejoRequest;
import com.reservas.practica.admin.dto.ComplejoResponse;
import com.reservas.practica.admin.dto.EstadoRequest;
import jakarta.validation.Valid;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.*;

import java.util.List;

@RestController
@RequestMapping("/api/v1/admin/complejos")
public class AdminComplejoController {

    private final AdminComplejoService adminComplejoService;

    public AdminComplejoController(AdminComplejoService adminComplejoService) {
        this.adminComplejoService = adminComplejoService;
    }

    @GetMapping
    public List<ComplejoResponse> listar() {
        return adminComplejoService.listar();
    }

    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    public ComplejoResponse crear(@Valid @RequestBody ComplejoRequest request) {
        return adminComplejoService.crear(request);
    }

    @PutMapping("/{id}")
    public ComplejoResponse actualizar(@PathVariable Long id, @Valid @RequestBody ComplejoRequest request) {
        return adminComplejoService.actualizar(id, request);
    }

    @PatchMapping("/{id}/estado")
    public ComplejoResponse cambiarEstado(@PathVariable Long id, @Valid @RequestBody EstadoRequest request) {
        return adminComplejoService.cambiarEstado(id, request.activo());
    }
}
