package pe.edu.ulima.is2.viajes.reportes;

import pe.edu.ulima.is2.viajes.modelo.CategoriaCliente;
import pe.edu.ulima.is2.viajes.modelo.EstadoReserva;
import pe.edu.ulima.is2.viajes.modelo.Reserva;
import pe.edu.ulima.is2.viajes.modelo.TipoDestino;

import java.time.LocalDate;
import java.util.Locale;

/**
 * Genera el texto del comprobante de pago (boleta o factura) de una reserva.
 */
public class GeneradorComprobante {

    private int correlativoBoleta = 1;
    private int correlativoFactura = 1;

    public String generar(Reserva reserva, String tipo, String ruc, String razonSocial, String direccion,
                          boolean detalle, LocalDate fecha) {
        String texto = "";
        double total = reserva.getMontoTotal().doubleValue();
        if (reserva.getEstado() == EstadoReserva.CANCELADA) {
            throw new IllegalStateException("No se emite comprobante de una reserva cancelada");
        }
        if (tipo.equals("BOLETA")) {
            // cabecera
            texto += "========================================\n";
            texto += "       AGENCIA DE VIAJES ULIMA TOURS\n";
            texto += "            RUC 20123456789\n";
            texto += "========================================\n";
            texto += "BOLETA DE VENTA ELECTRONICA B001-" + String.format("%06d", correlativoBoleta) + "\n";
            correlativoBoleta++;
            texto += "Fecha de emision: " + (fecha.getDayOfMonth() < 10 ? "0" : "") + fecha.getDayOfMonth() + "/"
                    + (fecha.getMonthValue() < 10 ? "0" : "") + fecha.getMonthValue() + "/" + fecha.getYear() + "\n";
            texto += "Cliente: " + reserva.getCliente().getNombres() + "\n";
            // si el monto supera 700 se debe mostrar el documento del cliente
            if (total > 700) {
                texto += "Documento: " + reserva.getCliente().getTipoDocumento() + " "
                        + reserva.getCliente().getNumeroDocumento() + "\n";
            }
            texto += "----------------------------------------\n";
            if (detalle) {
                // detalle del paquete
                texto += "Paquete: " + reserva.getPaquete().getCodigo() + " - " + reserva.getPaquete().getDestino() + "\n";
                texto += "Salida: " + (reserva.getPaquete().getFechaSalida().getDayOfMonth() < 10 ? "0" : "")
                        + reserva.getPaquete().getFechaSalida().getDayOfMonth() + "/"
                        + (reserva.getPaquete().getFechaSalida().getMonthValue() < 10 ? "0" : "")
                        + reserva.getPaquete().getFechaSalida().getMonthValue() + "/"
                        + reserva.getPaquete().getFechaSalida().getYear() + " (" + reserva.getPaquete().getDuracionDias()
                        + " dias)\n";
                texto += "Pasajeros: " + reserva.getPasajeros() + " x S/ "
                        + String.format(Locale.US, "%.2f", reserva.getPaquete().getPrecioPorPersona().doubleValue()) + "\n";
                if (reserva.isSeguroCancelacion()) {
                    texto += "Incluye seguro de cancelacion\n";
                }
                texto += "----------------------------------------\n";
            }
            texto += "TOTAL: S/ " + String.format(Locale.US, "%.2f", total) + "\n";
        } else if (tipo.equals("FACTURA")) {
            // validar ruc
            if (ruc == null || ruc.length() != 11 || !(ruc.startsWith("10") || ruc.startsWith("20"))) {
                throw new IllegalArgumentException("RUC invalido");
            }
            if (razonSocial == null || razonSocial.trim().isEmpty()) {
                throw new IllegalArgumentException("La razon social es obligatoria");
            }
            // cabecera
            texto += "========================================\n";
            texto += "       AGENCIA DE VIAJES ULIMA TOURS\n";
            texto += "            RUC 20123456789\n";
            texto += "========================================\n";
            texto += "FACTURA ELECTRONICA F001-" + String.format("%06d", correlativoFactura) + "\n";
            correlativoFactura++;
            texto += "Fecha de emision: " + (fecha.getDayOfMonth() < 10 ? "0" : "") + fecha.getDayOfMonth() + "/"
                    + (fecha.getMonthValue() < 10 ? "0" : "") + fecha.getMonthValue() + "/" + fecha.getYear() + "\n";
            texto += "Senor(es): " + razonSocial.trim() + "\n";
            texto += "RUC: " + ruc + "\n";
            if (direccion != null && !direccion.trim().isEmpty()) {
                texto += "Direccion: " + direccion.trim() + "\n";
            }
            texto += "----------------------------------------\n";
            if (detalle) {
                // detalle del paquete
                texto += "Paquete: " + reserva.getPaquete().getCodigo() + " - " + reserva.getPaquete().getDestino() + "\n";
                texto += "Salida: " + (reserva.getPaquete().getFechaSalida().getDayOfMonth() < 10 ? "0" : "")
                        + reserva.getPaquete().getFechaSalida().getDayOfMonth() + "/"
                        + (reserva.getPaquete().getFechaSalida().getMonthValue() < 10 ? "0" : "")
                        + reserva.getPaquete().getFechaSalida().getMonthValue() + "/"
                        + reserva.getPaquete().getFechaSalida().getYear() + " (" + reserva.getPaquete().getDuracionDias()
                        + " dias)\n";
                texto += "Pasajeros: " + reserva.getPasajeros() + " x S/ "
                        + String.format(Locale.US, "%.2f", reserva.getPaquete().getPrecioPorPersona().doubleValue()) + "\n";
                if (reserva.isSeguroCancelacion()) {
                    texto += "Incluye seguro de cancelacion\n";
                }
                texto += "----------------------------------------\n";
            }
            // los paquetes internacionales son exportacion de servicios y no pagan IGV
            if (reserva.getPaquete().getTipoDestino() == TipoDestino.INTERNACIONAL) {
                texto += "OP. EXONERADA: S/ " + String.format(Locale.US, "%.2f", total) + "\n";
                texto += "IGV (18%): S/ " + String.format(Locale.US, "%.2f", 0.0) + "\n";
            } else {
                double baseImponible = total / 1.18;
                double igv = total - baseImponible;
                texto += "OP. GRAVADA: S/ " + String.format(Locale.US, "%.2f", baseImponible) + "\n";
                texto += "IGV (18%): S/ " + String.format(Locale.US, "%.2f", igv) + "\n";
            }
            texto += "TOTAL: S/ " + String.format(Locale.US, "%.2f", total) + "\n";
        } else {
            throw new IllegalArgumentException("Tipo de comprobante desconocido: " + tipo);
        }
        // pie
        texto += "========================================\n";
        if (reserva.getCliente().getCategoria() == CategoriaCliente.VIP) {
            texto += "Gracias por ser cliente VIP!\n";
        } else if (reserva.getCliente().getCategoria() == CategoriaCliente.FRECUENTE) {
            texto += "Gracias por viajar nuevamente con nosotros\n";
        } else {
            texto += "Gracias por su preferencia\n";
        }
        return texto;
    }
}
