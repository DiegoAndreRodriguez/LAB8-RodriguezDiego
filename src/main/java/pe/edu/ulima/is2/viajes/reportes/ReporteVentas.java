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

        ResumenVentas nacional = resumirVentas(reservas, mes, anio, TipoDestino.NACIONAL);
        ResumenVentas internacional = resumirVentas(reservas, mes, anio, TipoDestino.INTERNACIONAL);
        double totalVendido = nacional.total() + internacional.total();
        reporte += lineaResumen("Nacional:      ", nacional.reservas(), nacional.pasajeros(), nacional.total());
        reporte += lineaResumen("Internacional: ", internacional.reservas(), internacional.pasajeros(),
                internacional.total());
        reporte += lineaResumen("TOTAL:         ", nacional.reservas() + internacional.reservas(),
                nacional.pasajeros() + internacional.pasajeros(), totalVendido);
        reporte += "Comision vendedores: S/ " + String.format(Locale.US, "%.2f",
                calcularComision(totalVendido)) + "\n";
        reporte += "Destino mas vendido: " + destinoMasVendido(reservas, mes, anio) + "\n";
        return reporte;
    }

    private record ResumenVentas(int reservas, int pasajeros, double total) {
    }

    /** Un solo recorrido parametrizado por el tipo de destino (antes eran dos bucles casi idénticos). */
    private ResumenVentas resumirVentas(List<Reserva> reservas, int mes, int anio, TipoDestino tipoDestino) {
        double total = 0;
        int cantidad = 0;
        int pasajeros = 0;
        for (Reserva reserva : reservas) {
            if (esVentaDelPeriodo(reserva, mes, anio) && reserva.getPaquete().getTipoDestino() == tipoDestino) {
                total = total + reserva.getMontoTotal().doubleValue();
                cantidad++;
                pasajeros = pasajeros + reserva.getPasajeros();
            }
        }
        return new ResumenVentas(cantidad, pasajeros, total);
    }

    private static String lineaResumen(String etiqueta, int reservas, int pasajeros, double total) {
        return etiqueta + reservas + " reservas, " + pasajeros + " pasajeros, S/ "
                + String.format(Locale.US, "%.2f", total) + "\n";
    }

    /** Solo cuentan las reservas confirmadas en el mes y año del reporte. */
    private static boolean esVentaDelPeriodo(Reserva reserva, int mes, int anio) {
        return reserva.getEstado() == EstadoReserva.CONFIRMADA
                && reserva.getFechaReserva().getMonthValue() == mes
                && reserva.getFechaReserva().getYear() == anio;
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
            if (esVentaDelPeriodo(reserva, mes, anio)) {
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
