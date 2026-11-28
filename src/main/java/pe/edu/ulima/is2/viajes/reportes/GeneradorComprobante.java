package pe.edu.ulima.is2.viajes.reportes;

import pe.edu.ulima.is2.viajes.modelo.CategoriaCliente;
import pe.edu.ulima.is2.viajes.modelo.EstadoReserva;
import pe.edu.ulima.is2.viajes.modelo.PaqueteTuristico;
import pe.edu.ulima.is2.viajes.modelo.Reserva;
import pe.edu.ulima.is2.viajes.modelo.TipoDestino;

import java.time.LocalDate;

/**
 * Genera el texto del comprobante de pago (boleta o factura) de una reserva.
 */
public class GeneradorComprobante {

    static final String BOLETA = "BOLETA";
    static final String FACTURA = "FACTURA";
    /** Desde este total (exclusive) la boleta debe identificar al cliente con su documento. */
    static final double MONTO_MINIMO_PARA_IDENTIFICAR_CLIENTE = 700;
    static final double FACTOR_IGV = 1.18;
    static final int LONGITUD_RUC = 11;
    private static final String LINEA_DOBLE = "========================================\n";
    private static final String LINEA_SIMPLE = "----------------------------------------\n";

    private int correlativoBoleta = 1;
    private int correlativoFactura = 1;

    public String generar(Reserva reserva, String tipo, String ruc, String razonSocial, String direccion,
                          boolean detalle, LocalDate fecha) {
        String texto = "";
        double total = reserva.getMontoTotal().doubleValue();
        if (reserva.getEstado() == EstadoReserva.CANCELADA) {
            throw new IllegalStateException("No se emite comprobante de una reserva cancelada");
        }
        texto += cabecera();
        if (tipo.equals(BOLETA)) {
            texto += "BOLETA DE VENTA ELECTRONICA B001-" + String.format("%06d", correlativoBoleta) + "\n";
            correlativoBoleta++;
            texto += "Fecha de emision: " + Formato.fecha(fecha) + "\n";
            texto += "Cliente: " + reserva.getCliente().getNombres() + "\n";
            if (debeIdentificarAlCliente(total)) {
                texto += "Documento: " + reserva.getCliente().getTipoDocumento() + " "
                        + reserva.getCliente().getNumeroDocumento() + "\n";
            }
            texto += LINEA_SIMPLE;
            if (detalle) {
                texto += detallePaquete(reserva);
            }
        } else if (tipo.equals(FACTURA)) {
            if (!esRucValido(ruc)) {
                throw new IllegalArgumentException("RUC invalido");
            }
            if (estaEnBlanco(razonSocial)) {
                throw new IllegalArgumentException("La razon social es obligatoria");
            }
            texto += "FACTURA ELECTRONICA F001-" + String.format("%06d", correlativoFactura) + "\n";
            correlativoFactura++;
            texto += "Fecha de emision: " + Formato.fecha(fecha) + "\n";
            texto += "Senor(es): " + razonSocial.trim() + "\n";
            texto += "RUC: " + ruc + "\n";
            if (!estaEnBlanco(direccion)) {
                texto += "Direccion: " + direccion.trim() + "\n";
            }
            texto += LINEA_SIMPLE;
            if (detalle) {
                texto += detallePaquete(reserva);
            }
            texto += desgloseIgv(reserva, total);
        } else {
            throw new IllegalArgumentException("Tipo de comprobante desconocido: " + tipo);
        }
        texto += "TOTAL: S/ " + Formato.monto(total) + "\n";
        texto += LINEA_DOBLE;
        texto += mensajeDeDespedida(reserva.getCliente().getCategoria());
        return texto;
    }

    /** RUC de 11 dígitos que empieza en 10 (persona natural) o 20 (persona jurídica). */
    private static boolean esRucValido(String ruc) {
        return ruc != null && ruc.length() == LONGITUD_RUC && (ruc.startsWith("10") || ruc.startsWith("20"));
    }

    private static boolean estaEnBlanco(String valor) {
        return valor == null || valor.trim().isEmpty();
    }

    private static boolean debeIdentificarAlCliente(double total) {
        return total > MONTO_MINIMO_PARA_IDENTIFICAR_CLIENTE;
    }

    private String cabecera() {
        return LINEA_DOBLE
                + "       AGENCIA DE VIAJES ULIMA TOURS\n"
                + "            RUC 20123456789\n"
                + LINEA_DOBLE;
    }

    private String detallePaquete(Reserva reserva) {
        PaqueteTuristico paquete = reserva.getPaquete();
        String detalle = "Paquete: " + paquete.getCodigo() + " - " + paquete.getDestino() + "\n"
                + "Salida: " + Formato.fecha(paquete.getFechaSalida()) + " (" + paquete.getDuracionDias() + " dias)\n"
                + "Pasajeros: " + reserva.getPasajeros() + " x S/ "
                + Formato.monto(paquete.getPrecioPorPersona().doubleValue()) + "\n";
        if (reserva.isSeguroCancelacion()) {
            detalle += "Incluye seguro de cancelacion\n";
        }
        return detalle + LINEA_SIMPLE;
    }

    /** Los paquetes internacionales son exportación de servicios y no pagan IGV. */
    private String desgloseIgv(Reserva reserva, double total) {
        if (reserva.getPaquete().getTipoDestino() == TipoDestino.INTERNACIONAL) {
            return "OP. EXONERADA: S/ " + Formato.monto(total) + "\n"
                    + "IGV (18%): S/ " + Formato.monto(0.0) + "\n";
        }
        double baseImponible = total / FACTOR_IGV;
        double igv = total - baseImponible;
        return "OP. GRAVADA: S/ " + Formato.monto(baseImponible) + "\n"
                + "IGV (18%): S/ " + Formato.monto(igv) + "\n";
    }

    private String mensajeDeDespedida(CategoriaCliente categoria) {
        if (categoria == CategoriaCliente.VIP) {
            return "Gracias por ser cliente VIP!\n";
        } else if (categoria == CategoriaCliente.FRECUENTE) {
            return "Gracias por viajar nuevamente con nosotros\n";
        }
        return "Gracias por su preferencia\n";
    }
}
