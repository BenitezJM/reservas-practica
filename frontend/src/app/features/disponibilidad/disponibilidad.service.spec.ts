import { provideHttpClient } from '@angular/common/http';
import {
  HttpTestingController,
  provideHttpClientTesting,
} from '@angular/common/http/testing';
import { TestBed } from '@angular/core/testing';
import {
  CrearReservaRequest,
  DisponibilidadResponse,
  ReservaResponse,
} from './disponibilidad.models';
import { DisponibilidadService } from './disponibilidad.service';

describe('DisponibilidadService', () => {
  let service: DisponibilidadService;
  let httpTesting: HttpTestingController;

  beforeEach(() => {
    TestBed.configureTestingModule({
      providers: [provideHttpClient(), provideHttpClientTesting()],
    });
    service = TestBed.inject(DisponibilidadService);
    httpTesting = TestBed.inject(HttpTestingController);
  });

  afterEach(() => {
    httpTesting.verify();
  });

  it('should fetch disponibilidad for a cancha and fecha', () => {
    const mockResponse: DisponibilidadResponse = {
      canchaId: 1,
      fecha: '2026-12-10',
      turnos: [
        { horaInicio: '08:00', horaFin: '09:00', precio: 10000, disponible: true },
        { horaInicio: '09:00', horaFin: '10:00', precio: 10000, disponible: false },
      ],
    };

    let actual: DisponibilidadResponse | undefined;
    service.consultarDisponibilidad(1, '2026-12-10').subscribe((res) => {
      actual = res;
    });

    const req = httpTesting.expectOne(
      (r) =>
        r.method === 'GET' &&
        r.url === '/api/v1/canchas/1/disponibilidad' &&
        r.params.get('fecha') === '2026-12-10',
    );
    req.flush(mockResponse);

    expect(actual).toEqual(mockResponse);
  });

  it('should create a reserva via POST /api/v1/reservas', () => {
    const request: CrearReservaRequest = {
      canchaId: 1,
      usuarioId: 1,
      fechaInicio: '2026-12-10T08:00:00-03:00',
      fechaFin: '2026-12-10T09:00:00-03:00',
    };
    const mockResponse: ReservaResponse = {
      id: 42,
      canchaId: 1,
      usuarioId: 1,
      fechaInicio: '2026-12-10T08:00:00-03:00',
      fechaFin: '2026-12-10T09:00:00-03:00',
      estado: 'CONFIRMADA',
      precioFinal: 10000,
      creadaEn: '2026-12-08T18:45:00-03:00',
    };

    let actual: ReservaResponse | undefined;
    service.crearReserva(request).subscribe((res) => {
      actual = res;
    });

    const req = httpTesting.expectOne('/api/v1/reservas');
    expect(req.request.method).toBe('POST');
    expect(req.request.body).toEqual(request);
    req.flush(mockResponse);

    expect(actual).toEqual(mockResponse);
  });
});
