export interface TurnoDto {
  horaInicio: string;
  horaFin: string;
  precio: number;
  disponible: boolean;
}

export interface DisponibilidadResponse {
  canchaId: number;
  fecha: string;
  turnos: TurnoDto[];
}

export interface CrearReservaRequest {
  canchaId: number;
  usuarioId: number;
  fechaInicio: string;
  fechaFin: string;
}

export type EstadoReserva = 'CONFIRMADA' | 'CANCELADA';

export interface ReservaResponse {
  id: number;
  canchaId: number;
  usuarioId: number;
  fechaInicio: string;
  fechaFin: string;
  estado: EstadoReserva;
  precioFinal: number;
  creadaEn: string;
}
