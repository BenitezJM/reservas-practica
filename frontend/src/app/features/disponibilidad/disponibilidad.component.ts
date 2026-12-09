import { HttpErrorResponse } from '@angular/common/http';
import { Component, computed, inject, OnInit, signal } from '@angular/core';
import {
  CrearReservaRequest,
  ReservaResponse,
  TurnoDto,
} from './disponibilidad.models';
import { DisponibilidadService } from './disponibilidad.service';

function todayIso(): string {
  return new Date().toISOString().slice(0, 10);
}

@Component({
  selector: 'app-disponibilidad',
  templateUrl: './disponibilidad.component.html',
  styleUrl: './disponibilidad.component.css',
})
export class DisponibilidadComponent implements OnInit {
  private readonly disponibilidadService = inject(DisponibilidadService);

  readonly canchaId = signal<number>(1);
  readonly fecha = signal<string>(todayIso());
  readonly turnos = signal<TurnoDto[]>([]);
  readonly turnoSeleccionado = signal<TurnoDto | null>(null);
  readonly cargando = signal<boolean>(false);
  readonly error = signal<string | null>(null);
  readonly reservaConfirmada = signal<ReservaResponse | null>(null);

  readonly turnosDisponibles = computed(
    () => this.turnos().filter((t) => t.disponible).length,
  );

  ngOnInit(): void {
    this.cargarDisponibilidad();
  }

  onFechaChange(nuevaFecha: string): void {
    if (!nuevaFecha) {
      return;
    }
    this.fecha.set(nuevaFecha);
    this.turnoSeleccionado.set(null);
    this.reservaConfirmada.set(null);
    this.cargarDisponibilidad();
  }

  cargarDisponibilidad(): void {
    this.cargando.set(true);
    this.error.set(null);

    this.disponibilidadService
      .consultarDisponibilidad(this.canchaId(), this.fecha())
      .subscribe({
        next: (res) => {
          this.turnos.set(res.turnos);
          this.cargando.set(false);
        },
        error: () => {
          this.turnos.set([]);
          this.error.set('No se pudo cargar la disponibilidad.');
          this.cargando.set(false);
        },
      });
  }

  seleccionarTurno(turno: TurnoDto): void {
    if (!turno.disponible) {
      return;
    }
    this.turnoSeleccionado.set(turno);
    this.reservaConfirmada.set(null);
  }

  confirmarReserva(): void {
    const turno = this.turnoSeleccionado();
    if (!turno) {
      return;
    }

    this.cargando.set(true);
    this.error.set(null);

    const request: CrearReservaRequest = {
      canchaId: this.canchaId(),
      usuarioId: 1,
      fechaInicio: `${this.fecha()}T${turno.horaInicio}:00Z`,
      fechaFin: `${this.fecha()}T${turno.horaFin}:00Z`,
    };

    this.disponibilidadService.crearReserva(request).subscribe({
      next: (res) => {
        this.reservaConfirmada.set(res);
        this.turnoSeleccionado.set(null);
        this.cargarDisponibilidad();
      },
      error: (err: HttpErrorResponse) => {
        const detail =
          typeof err.error?.detail === 'string'
            ? err.error.detail
            : 'No se pudo confirmar la reserva.';
        this.error.set(detail);
        this.cargando.set(false);
      },
    });
  }
}
