import { HttpClient, HttpParams } from '@angular/common/http';
import { inject, Injectable } from '@angular/core';
import { Observable } from 'rxjs';
import {
  CrearReservaRequest,
  DisponibilidadResponse,
  ReservaResponse,
} from './disponibilidad.models';

@Injectable({
  providedIn: 'root',
})
export class DisponibilidadService {
  private readonly http = inject(HttpClient);
  private readonly apiUrl = '/api/v1';

  consultarDisponibilidad(
    canchaId: number,
    fecha: string,
  ): Observable<DisponibilidadResponse> {
    const params = new HttpParams().set('fecha', fecha);
    return this.http.get<DisponibilidadResponse>(
      `${this.apiUrl}/canchas/${canchaId}/disponibilidad`,
      { params },
    );
  }

  crearReserva(request: CrearReservaRequest): Observable<ReservaResponse> {
    return this.http.post<ReservaResponse>(`${this.apiUrl}/reservas`, request);
  }
}
