package com.reservas.practica.admin;

import com.reservas.practica.admin.dto.CanchaRequest;
import com.reservas.practica.admin.dto.CanchaResponse;
import com.reservas.practica.admin.dto.EstadoRequest;
import jakarta.validation.Valid;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.*;

import java.util.List;

@RestController
@RequestMapping("/api/v1/admin/canchas")
public class AdminCanchaController {

    private final AdminCanchaService adminCanchaService;

    public AdminCanchaController(AdminCanchaService adminCanchaService) {
        this.adminCanchaService = adminCanchaService;
    }

    @GetMapping
    public List<CanchaResponse> listar(@RequestParam(required = false) Long complejoId) {
        return adminCanchaService.listar(complejoId);
    }

    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    public CanchaResponse crear(@Valid @RequestBody CanchaRequest request) {
        return adminCanchaService.crear(request);
    }

    @PutMapping("/{id}")
    public CanchaResponse actualizar(@PathVariable Long id, @Valid @RequestBody CanchaRequest request) {
        return adminCanchaService.actualizar(id, request);
    }

    @PatchMapping("/{id}/estado")
    public CanchaResponse cambiarEstado(@PathVariable Long id, @Valid @RequestBody EstadoRequest request) {
        return adminCanchaService.cambiarEstado(id, request.activo());
    }
}
