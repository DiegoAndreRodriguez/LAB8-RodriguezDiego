package pe.edu.ulima.is2.viajes.cajablanca;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import pe.edu.ulima.is2.viajes.modelo.CategoriaCliente;
import pe.edu.ulima.is2.viajes.modelo.Cliente;
import pe.edu.ulima.is2.viajes.modelo.EstadoReserva;
import pe.edu.ulima.is2.viajes.modelo.PaqueteTuristico;
import pe.edu.ulima.is2.viajes.modelo.Reserva;
import pe.edu.ulima.is2.viajes.modelo.TipoDestino;
import pe.edu.ulima.is2.viajes.modelo.TipoDocumento;
import pe.edu.ulima.is2.viajes.servicio.PoliticaCancelacion;

import java.math.BigDecimal;
import java.time.LocalDate;

import static org.junit.jupiter.api.Assertions.assertEquals;

/**
 * Parte A — Caja blanca: camino básico sobre PoliticaCancelacion#porcentajeReembolso.
 *
 * Numeración de nodos (ver informe, A1):
 *  1  estado != CONFIRMADA ?           2  return 0
 *  3  diasAntes = ...; diasAntes < 0 ? 4  return 0
 *  5  seguroCancelacion ?              6  return 100
 *  7  categoria = ...; diasAntes >= 30 ? 8  return 90
 *  9  diasAntes >= 15 ?
 * 10  categoria == VIP ?              11  return 75      12  return 50
 * 13  diasAntes >= 7 ?
 * 14  categoria != REGULAR ?          15  return 25      16  return 0
 * 17  fin
 *
 * V(G) = 9  →  9 caminos básicos (CB01–CB09).
 */
class PoliticaCancelacionTest {

    private static final LocalDate HOY = LocalDate.of(2026, 11, 27);

    private final PoliticaCancelacion politica = new PoliticaCancelacion();

    // ---------------------------------------------------------------- caminos básicos

    @Test
    @DisplayName("CB01 · camino 1-2-17 · reserva PENDIENTE (no confirmada) → 0 %")
    void cb01_reservaNoConfirmada() {
        Reserva reserva = reserva(EstadoReserva.PENDIENTE, false, CategoriaCliente.REGULAR, 40);

        assertEquals(0, politica.porcentajeReembolso(reserva, HOY));
    }

    @Test
    @DisplayName("CB02 · camino 1-3-4-17 · confirmada, el paquete salió ayer (−1 día) → 0 %")
    void cb02_paqueteYaSalio() {
        Reserva reserva = reserva(EstadoReserva.CONFIRMADA, false, CategoriaCliente.REGULAR, -1);

        assertEquals(0, politica.porcentajeReembolso(reserva, HOY));
    }

    @Test
    @DisplayName("CB03 · camino 1-3-5-6-17 · confirmada, con seguro, 5 días antes → 100 %")
    void cb03_conSeguro() {
        Reserva reserva = reserva(EstadoReserva.CONFIRMADA, true, CategoriaCliente.REGULAR, 5);

        assertEquals(100, politica.porcentajeReembolso(reserva, HOY));
    }

    @Test
    @DisplayName("CB04 · camino 1-3-5-7-8-17 · sin seguro, REGULAR, 45 días antes → 90 %")
    void cb04_anticipacionAlta() {
        Reserva reserva = reserva(EstadoReserva.CONFIRMADA, false, CategoriaCliente.REGULAR, 45);

        assertEquals(90, politica.porcentajeReembolso(reserva, HOY));
    }

    @Test
    @DisplayName("CB05 · camino 1-3-5-7-9-10-11-17 · sin seguro, VIP, 20 días antes → 75 %")
    void cb05_anticipacionMediaVip() {
        Reserva reserva = reserva(EstadoReserva.CONFIRMADA, false, CategoriaCliente.VIP, 20);

        assertEquals(75, politica.porcentajeReembolso(reserva, HOY));
    }

    @Test
    @DisplayName("CB06 · camino 1-3-5-7-9-10-12-17 · sin seguro, FRECUENTE, 20 días antes → 50 %")
    void cb06_anticipacionMediaNoVip() {
        Reserva reserva = reserva(EstadoReserva.CONFIRMADA, false, CategoriaCliente.FRECUENTE, 20);

        assertEquals(50, politica.porcentajeReembolso(reserva, HOY));
    }

    @Test
    @DisplayName("CB07 · camino 1-3-5-7-9-13-16-17 · sin seguro, VIP, 3 días antes → 0 %")
    void cb07_menosDeSieteDias() {
        Reserva reserva = reserva(EstadoReserva.CONFIRMADA, false, CategoriaCliente.VIP, 3);

        assertEquals(0, politica.porcentajeReembolso(reserva, HOY));
    }

    @Test
    @DisplayName("CB08 · camino 1-3-5-7-9-13-14-15-17 · sin seguro, FRECUENTE, 10 días antes → 25 %")
    void cb08_anticipacionMinimaNoRegular() {
        Reserva reserva = reserva(EstadoReserva.CONFIRMADA, false, CategoriaCliente.FRECUENTE, 10);

        assertEquals(25, politica.porcentajeReembolso(reserva, HOY));
    }

    @Test
    @DisplayName("CB09 · camino 1-3-5-7-9-13-14-16-17 · sin seguro, REGULAR, 10 días antes → 0 %")
    void cb09_anticipacionMinimaRegular() {
        Reserva reserva = reserva(EstadoReserva.CONFIRMADA, false, CategoriaCliente.REGULAR, 10);

        assertEquals(0, politica.porcentajeReembolso(reserva, HOY));
    }

    // ------------------------------------------- complemento: valores límite de los umbrales
    // No forman parte del conjunto básico; refuerzan las fronteras 0, 7, 15 y 30 días
    // (útiles para matar mutantes de límite en la Parte D5).

    @ParameterizedTest(name = "{0} · {1} días, {2}, seguro={3} → {4} %")
    @CsvSource({
            "CBL01, -1, VIP,       true,  0",
            "CBL02,  0, VIP,       true,  100",
            "CBL03,  0, VIP,       false, 0",
            "CBL04, 30, REGULAR,   false, 90",
            "CBL05, 29, VIP,       false, 75",
            "CBL06, 29, REGULAR,   false, 50",
            "CBL07, 15, FRECUENTE, false, 50",
            "CBL08, 14, FRECUENTE, false, 25",
            "CBL09,  7, VIP,       false, 25",
            "CBL10,  7, REGULAR,   false, 0",
            "CBL11,  6, FRECUENTE, false, 0",
    })
    void valoresLimite(String id, int diasAntes, CategoriaCliente categoria, boolean seguro, int esperado) {
        Reserva reserva = reserva(EstadoReserva.CONFIRMADA, seguro, categoria, diasAntes);

        assertEquals(esperado, politica.porcentajeReembolso(reserva, HOY));
    }

    @Test
    @DisplayName("CBL12 · reserva CANCELADA (otro estado no confirmado) → 0 %")
    void reservaCancelada() {
        Reserva reserva = reserva(EstadoReserva.CANCELADA, true, CategoriaCliente.VIP, 40);

        assertEquals(0, politica.porcentajeReembolso(reserva, HOY));
    }

    // ---------------------------------------------------------------- utilitarios

    /** Reserva cuyo paquete sale {@code diasAntes} días después de HOY (la fecha de cancelación). */
    private static Reserva reserva(EstadoReserva estado, boolean seguro, CategoriaCliente categoria,
                                   int diasAntes) {
        Cliente cliente = new Cliente(TipoDocumento.DNI, "45678912", "Ana Torres", "ana@correo.pe",
                LocalDate.of(1990, 3, 10), categoria);
        PaqueteTuristico paquete = new PaqueteTuristico("CUS-01", "Cusco", TipoDestino.NACIONAL,
                HOY.plusDays(diasAntes), 4, new BigDecimal("1200.00"), 10);
        Reserva reserva = new Reserva(cliente, paquete, 2, seguro, new BigDecimal("2400.00"),
                HOY.minusDays(60));
        if (estado == EstadoReserva.CONFIRMADA) {
            reserva.confirmar("AUT001");
        } else if (estado == EstadoReserva.CANCELADA) {
            reserva.confirmar("AUT001");
            reserva.cancelar();
        }
        return reserva;
    }
}
