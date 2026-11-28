package pe.edu.ulima.is2.viajes.reportes;

import pe.edu.ulima.is2.viajes.modelo.EstadoReserva;
import pe.edu.ulima.is2.viajes.modelo.Reserva;
import pe.edu.ulima.is2.viajes.modelo.TipoDestino;

import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.TreeMap;

/**
 * Reporte mensual de ventas de la agencia.
 */
public class ReporteVentas {

    static final double TRAMO_COMISION_ALTA = 50000;
    static final double TRAMO_COMISION_MEDIA = 20000;
    static final double TASA_COMISION_ALTA = 0.05;
    static final double TASA_COMISION_MEDIA = 0.03;
    static final double TASA_COMISION_BASE = 0.01;
    private static final String LINEA_SIMPLE = "----------------------------------------\n";

    public String generar(List<Reserva> reservas, int mes, int anio) {
        String reporte = "REPORTE DE VENTAS " + (mes < 10 ? "0" : "") + mes + "/" + anio + "\n";
        reporte += LINEA_SIMPLE;

        // ventas nacionales
        double totalNacional = 0;
        int reservasNacionales = 0;
        int pasajerosNacionales = 0;
        for (Reserva reserva : reservas) {
            if (reserva.getEstado() == EstadoReserva.CONFIRMADA && reserva.getFechaReserva().getMonthValue() == mes
                    && reserva.getFechaReserva().getYear() == anio) {
                if (reserva.getPaquete().getTipoDestino() == TipoDestino.NACIONAL) {
                    totalNacional = totalNacional + reserva.getMontoTotal().doubleValue();
                    reservasNacionales++;
                    pasajerosNacionales = pasajerosNacionales + reserva.getPasajeros();
                }
            }
        }
        reporte += "Nacional:      " + reservasNacionales + " reservas, " + pasajerosNacionales + " pasajeros, S/ "
                + String.format(Locale.US, "%.2f", totalNacional) + "\n";

        // ventas internacionales
        double totalInternacional = 0;
        int reservasInternacionales = 0;
        int pasajerosInternacionales = 0;
        for (Reserva reserva : reservas) {
            if (reserva.getEstado() == EstadoReserva.CONFIRMADA && reserva.getFechaReserva().getMonthValue() == mes
                    && reserva.getFechaReserva().getYear() == anio) {
                if (reserva.getPaquete().getTipoDestino() == TipoDestino.INTERNACIONAL) {
                    totalInternacional = totalInternacional + reserva.getMontoTotal().doubleValue();
                    reservasInternacionales++;
                    pasajerosInternacionales = pasajerosInternacionales + reserva.getPasajeros();
                }
            }
        }
        reporte += "Internacional: " + reservasInternacionales + " reservas, " + pasajerosInternacionales + " pasajeros, S/ "
                + String.format(Locale.US, "%.2f", totalInternacional) + "\n";
        reporte += "TOTAL:         " + (reservasNacionales + reservasInternacionales) + " reservas, " + (pasajerosNacionales + pasajerosInternacionales) + " pasajeros, S/ "
                + String.format(Locale.US, "%.2f", totalNacional + totalInternacional) + "\n";

        reporte += "Comision vendedores: S/ " + String.format(Locale.US, "%.2f",
                calcularComision(totalNacional + totalInternacional)) + "\n";
        reporte += "Destino mas vendido: " + destinoMasVendido(reservas, mes, anio) + "\n";
        return reporte;
    }

    /** Comisión para los vendedores según el total vendido en el mes. */
    private double calcularComision(double totalVendido) {
        if (totalVendido > TRAMO_COMISION_ALTA) {
            return totalVendido * TASA_COMISION_ALTA;
        } else if (totalVendido > TRAMO_COMISION_MEDIA) {
            return totalVendido * TASA_COMISION_MEDIA;
        }
        return totalVendido * TASA_COMISION_BASE;
    }

    /** Destino con más pasajeros; ante un empate gana el primero en orden alfabético. */
    private String destinoMasVendido(List<Reserva> reservas, int mes, int anio) {
        Map<String, Integer> pasajerosPorDestino = new TreeMap<>();
        for (Reserva reserva : reservas) {
            if (reserva.getEstado() == EstadoReserva.CONFIRMADA && reserva.getFechaReserva().getMonthValue() == mes
                    && reserva.getFechaReserva().getYear() == anio) {
                String destino = reserva.getPaquete().getDestino();
                if (pasajerosPorDestino.containsKey(destino)) {
                    pasajerosPorDestino.put(destino, pasajerosPorDestino.get(destino) + reserva.getPasajeros());
                } else {
                    pasajerosPorDestino.put(destino, reserva.getPasajeros());
                }
            }
        }
        String destinoMasVendido = "-";
        int maxPasajeros = 0;
        for (String destino : pasajerosPorDestino.keySet()) {
            if (pasajerosPorDestino.get(destino) > maxPasajeros) {
                maxPasajeros = pasajerosPorDestino.get(destino);
                destinoMasVendido = destino;
            }
        }
        return destinoMasVendido + (maxPasajeros > 0 ? " (" + maxPasajeros + " pasajeros)" : "");
    }
}
