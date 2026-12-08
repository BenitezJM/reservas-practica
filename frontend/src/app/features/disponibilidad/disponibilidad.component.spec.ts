import { ComponentFixture, TestBed } from '@angular/core/testing';
import { of, throwError } from 'rxjs';
import { vi } from 'vitest';
import { DisponibilidadComponent } from './disponibilidad.component';
import { DisponibilidadResponse, ReservaResponse } from './disponibilidad.models';
import { DisponibilidadService } from './disponibilidad.service';

describe('DisponibilidadComponent', () => {
  let fixture: ComponentFixture<DisponibilidadComponent>;
  let component: DisponibilidadComponent;
  let mockService: {
    consultarDisponibilidad: ReturnType<typeof vi.fn>;
    crearReserva: ReturnType<typeof vi.fn>;
  };

  const mockDisponibilidad: DisponibilidadResponse = {
    canchaId: 1,
    fecha: '2026-12-10',
    turnos: [
      { horaInicio: '08:00', horaFin: '09:00', precio: 10000, disponible: true },
      { horaInicio: '09:00', horaFin: '10:00', precio: 10000, disponible: false },
    ],
  };

  beforeEach(async () => {
    mockService = {
      consultarDisponibilidad: vi.fn().mockReturnValue(of(mockDisponibilidad)),
      crearReserva: vi.fn(),
    };

    await TestBed.configureTestingModule({
      imports: [DisponibilidadComponent],
      providers: [{ provide: DisponibilidadService, useValue: mockService }],
    }).compileComponents();

    fixture = TestBed.createComponent(DisponibilidadComponent);
    component = fixture.componentInstance;
    fixture.detectChanges();
  });

  it('should load turnos on init and compute available count', () => {
    expect(mockService.consultarDisponibilidad).toHaveBeenCalledTimes(1);
    expect(component.turnos().length).toBe(2);
    expect(component.turnosDisponibles()).toBe(1);

    const buttons = fixture.nativeElement.querySelectorAll('.turno-card');
    expect(buttons.length).toBe(2);
    expect(buttons[0].disabled).toBe(false);
    expect(buttons[1].disabled).toBe(true);
  });

  it('should select an available turno and confirm reserva', () => {
    const reservaMock: ReservaResponse = {
      id: 99,
      canchaId: 1,
      usuarioId: 1,
      fechaInicio: '2026-12-10T08:00:00-03:00',
      fechaFin: '2026-12-10T09:00:00-03:00',
      estado: 'CONFIRMADA',
      precioFinal: 10000,
      creadaEn: '2026-12-08T18:50:00-03:00',
    };
    mockService.crearReserva.mockReturnValue(of(reservaMock));

    const firstButton: HTMLButtonElement =
      fixture.nativeElement.querySelector('.turno-card--disponible');
    firstButton.click();
    fixture.detectChanges();

    const confirmButton: HTMLButtonElement =
      fixture.nativeElement.querySelector('.btn-confirmar');
    expect(confirmButton).toBeTruthy();
    confirmButton.click();
    fixture.detectChanges();

    expect(mockService.crearReserva).toHaveBeenCalledTimes(1);
    expect(component.reservaConfirmada()?.id).toBe(99);
  });

  it('should show error message when loading disponibilidad fails', () => {
    mockService.consultarDisponibilidad.mockReturnValue(
      throwError(() => new Error('Network error')),
    );

    component.onFechaChange('2026-12-11');
    fixture.detectChanges();

    const errorEl = fixture.nativeElement.querySelector('.disponibilidad__error');
    expect(errorEl?.textContent).toContain('No se pudo cargar la disponibilidad.');
  });
});
