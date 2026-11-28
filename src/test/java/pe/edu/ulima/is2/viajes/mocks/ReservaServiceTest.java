package pe.edu.ulima.is2.viajes.mocks;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import pe.edu.ulima.is2.viajes.integracion.Notificador;
import pe.edu.ulima.is2.viajes.integracion.PasarelaPago;
import pe.edu.ulima.is2.viajes.integracion.ResultadoPago;
import pe.edu.ulima.is2.viajes.modelo.CategoriaCliente;
import pe.edu.ulima.is2.viajes.modelo.Cliente;
import pe.edu.ulima.is2.viajes.modelo.EstadoReserva;
import pe.edu.ulima.is2.viajes.modelo.PaqueteTuristico;
import pe.edu.ulima.is2.viajes.modelo.Reserva;
import pe.edu.ulima.is2.viajes.modelo.TipoDestino;
import pe.edu.ulima.is2.viajes.modelo.TipoDocumento;
import pe.edu.ulima.is2.viajes.repositorio.ClienteRepository;
import pe.edu.ulima.is2.viajes.repositorio.PaqueteRepository;
import pe.edu.ulima.is2.viajes.repositorio.ReservaRepository;
import pe.edu.ulima.is2.viajes.servicio.CalculadoraPrecio;
import pe.edu.ulima.is2.viajes.servicio.PagoRechazadoException;
import pe.edu.ulima.is2.viajes.servicio.PoliticaCancelacion;
import pe.edu.ulima.is2.viajes.servicio.ReservaException;
import pe.edu.ulima.is2.viajes.servicio.ReservaService;

import java.math.BigDecimal;
import java.time.Clock;
import java.time.LocalDate;
import java.time.ZoneId;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.doAnswer;
import static org.mockito.Mockito.doThrow;
import static org.mockito.Mockito.lenient;
import static org.mockito.Mockito.when;

/**
 * Pruebas unitarias de ReservaService aislando TODAS sus dependencias con stubs de Mockito (Parte C).
 * El caso MK01 es un ejemplo resuelto: úselo como modelo para el resto.
 *
 * Solo se programan respuestas (when/thenReturn, thenAnswer, thenThrow, doThrow) y se verifica el
 * RESULTADO observable: valor devuelto, excepción lanzada y estado de los objetos.
 */
@ExtendWith(MockitoExtension.class)
class ReservaServiceTest {

    private static final LocalDate HOY = LocalDate.of(2026, 11, 27);
    private static final String TARJETA = "4111111111111111";

    @Mock private ClienteRepository clienteRepository;
    @Mock private PaqueteRepository paqueteRepository;
    @Mock private ReservaRepository reservaRepository;
    @Mock private CalculadoraPrecio calculadoraPrecio;
    @Mock private PoliticaCancelacion politicaCancelacion;
    @Mock private PasarelaPago pasarelaPago;
    @Mock private Notificador notificador;

    private ReservaService service;
    private Cliente cliente;
    private PaqueteTuristico paquete;

    @BeforeEach
    void setUp() {
        Clock reloj = Clock.fixed(HOY.atStartOfDay(ZoneId.systemDefault()).toInstant(), ZoneId.systemDefault());
        service = new ReservaService(clienteRepository, paqueteRepository, reservaRepository, calculadoraPrecio,
                politicaCancelacion, pasarelaPago, notificador, reloj);
        cliente = new Cliente(TipoDocumento.DNI, "45678912", "Ana Torres", "ana@correo.pe",
                LocalDate.of(1990, 5, 12), CategoriaCliente.FRECUENTE);
        paquete = new PaqueteTuristico("CUS-01", "Cusco", TipoDestino.NACIONAL, HOY.plusDays(40), 4,
                new BigDecimal("1450.00"), 10);
    }

    // =========================================================================== reservar

    @Test
    @DisplayName("MK01 - Reserva exitosa: cobra el monto calculado, confirma la reserva y notifica")
    void reservaExitosa() {
        // Arrange: se programa (stubbing) la respuesta de cada dependencia
        when(clienteRepository.buscarPorDocumento(TipoDocumento.DNI, "45678912")).thenReturn(Optional.of(cliente));
        when(paqueteRepository.buscarPorCodigo("CUS-01")).thenReturn(Optional.of(paquete));
        when(calculadoraPrecio.calcular(paquete, 2, CategoriaCliente.FRECUENTE, false))
                .thenReturn(new BigDecimal("2813.00"));
        when(pasarelaPago.cobrar("4111111111111111", new BigDecimal("2813.00")))
                .thenReturn(ResultadoPago.aprobado("AUT123"));
        when(reservaRepository.guardar(any(Reserva.class))).thenAnswer(inv -> {
            Reserva guardada = inv.getArgument(0);   // el stub simula que la BD asigna el id
            guardada.setId(1L);
            return guardada;
        });

        // Act
        Reserva reserva = service.reservar(TipoDocumento.DNI, "45678912", "CUS-01", 2, false, "4111111111111111");

        // Assert: resultado y estado observable
        assertEquals(1L, reserva.getId());                       // pasó por reservaRepository.guardar
        assertEquals(EstadoReserva.CONFIRMADA, reserva.getEstado());
        assertEquals("AUT123", reserva.getCodigoAutorizacion());  // viene del stub de la pasarela
        assertEquals(new BigDecimal("2813.00"), reserva.getMontoTotal());
        assertEquals(HOY, reserva.getFechaReserva());             // viene del reloj fijo
        assertEquals(8, paquete.getCuposDisponibles());           // 10 - 2 pasajeros
    }

    @Test
    @DisplayName("MK02 - RN1: cliente no registrado → ReservaException")
    void clienteNoRegistrado() {
        when(clienteRepository.buscarPorDocumento(TipoDocumento.DNI, "99999999")).thenReturn(Optional.empty());

        ReservaException ex = assertThrows(ReservaException.class,
                () -> service.reservar(TipoDocumento.DNI, "99999999", "CUS-01", 2, false, TARJETA));

        assertEquals("Cliente no registrado", ex.getMessage());
        assertEquals(10, paquete.getCuposDisponibles());
    }

    @Test
    @DisplayName("MK03 - RN2: el paquete no existe → ReservaException")
    void paqueteNoExiste() {
        when(clienteRepository.buscarPorDocumento(TipoDocumento.DNI, "45678912")).thenReturn(Optional.of(cliente));
        when(paqueteRepository.buscarPorCodigo("XXX-99")).thenReturn(Optional.empty());

        ReservaException ex = assertThrows(ReservaException.class,
                () -> service.reservar(TipoDocumento.DNI, "45678912", "XXX-99", 2, false, TARJETA));

        assertTrue(ex.getMessage().contains("XXX-99"));
    }

    @Test
    @DisplayName("MK04 - RN3 (límite): el paquete sale HOY → ReservaException, cupos sin cambio")
    void paqueteSaleHoy() {
        PaqueteTuristico saleHoy = new PaqueteTuristico("LIM-01", "Lima", TipoDestino.NACIONAL, HOY, 2,
                new BigDecimal("300.00"), 10);
        when(clienteRepository.buscarPorDocumento(TipoDocumento.DNI, "45678912")).thenReturn(Optional.of(cliente));
        when(paqueteRepository.buscarPorCodigo("LIM-01")).thenReturn(Optional.of(saleHoy));

        assertThrows(ReservaException.class,
                () -> service.reservar(TipoDocumento.DNI, "45678912", "LIM-01", 2, false, TARJETA));

        assertEquals(10, saleHoy.getCuposDisponibles());
    }

    @Test
    @DisplayName("MK05 - RN4 (límite): 11 pasajeros con 10 cupos → ReservaException, no se cobra, cupos sin cambio")
    void sinCuposSuficientes() {
        when(clienteRepository.buscarPorDocumento(TipoDocumento.DNI, "45678912")).thenReturn(Optional.of(cliente));
        when(paqueteRepository.buscarPorCodigo("CUS-01")).thenReturn(Optional.of(paquete));
        // A propósito NO se programa la calculadora ni la pasarela: si el código intentara cobrar,
        // cobrar(...) devolvería null y la prueba fallaría con NullPointerException (ver C4-a).

        ReservaException ex = assertThrows(ReservaException.class,
                () -> service.reservar(TipoDocumento.DNI, "45678912", "CUS-01", 11, false, TARJETA));

        assertTrue(ex.getMessage().contains("cupos"));
        assertEquals(10, paquete.getCuposDisponibles());
    }

    @Test
    @DisplayName("MK06 - RN6: la pasarela rechaza el cobro → PagoRechazadoException con el motivo, cupos sin cambio")
    void pagoRechazado() {
        when(clienteRepository.buscarPorDocumento(TipoDocumento.DNI, "45678912")).thenReturn(Optional.of(cliente));
        when(paqueteRepository.buscarPorCodigo("CUS-01")).thenReturn(Optional.of(paquete));
        when(calculadoraPrecio.calcular(any(), eq(2), any(), eq(false))).thenReturn(new BigDecimal("2813.00"));
        when(pasarelaPago.cobrar(anyString(), any())).thenReturn(ResultadoPago.rechazado("Fondos insuficientes"));

        PagoRechazadoException ex = assertThrows(PagoRechazadoException.class,
                () -> service.reservar(TipoDocumento.DNI, "45678912", "CUS-01", 2, false, TARJETA));

        assertTrue(ex.getMessage().contains("Fondos insuficientes"));
        assertEquals(10, paquete.getCuposDisponibles());
    }

    @Test
    @DisplayName("MK07 - RN5, RN7: con seguro, el monto es el de la calculadora y se devuelve la reserva del repositorio")
    void reservaConSeguro() {
        when(clienteRepository.buscarPorDocumento(TipoDocumento.DNI, "45678912")).thenReturn(Optional.of(cliente));
        when(paqueteRepository.buscarPorCodigo("CUS-01")).thenReturn(Optional.of(paquete));
        when(calculadoraPrecio.calcular(eq(paquete), eq(3), eq(CategoriaCliente.FRECUENTE), eq(true)))
                .thenReturn(new BigDecimal("4324.65"));
        when(pasarelaPago.cobrar(eq(TARJETA), eq(new BigDecimal("4324.65"))))
                .thenReturn(ResultadoPago.aprobado("AUT777"));
        when(reservaRepository.guardar(any(Reserva.class))).thenAnswer(inv -> {
            Reserva guardada = inv.getArgument(0);
            guardada.setId(7L);
            return guardada;
        });

        Reserva reserva = service.reservar(TipoDocumento.DNI, "45678912", "CUS-01", 3, true, TARJETA);

        assertEquals(7L, reserva.getId());
        assertTrue(reserva.isSeguroCancelacion());
        assertEquals(3, reserva.getPasajeros());
        assertEquals(new BigDecimal("4324.65"), reserva.getMontoTotal());
        assertEquals("AUT777", reserva.getCodigoAutorizacion());
        assertEquals(EstadoReserva.CONFIRMADA, reserva.getEstado());
        assertEquals(7, paquete.getCuposDisponibles());
    }

    @Test
    @DisplayName("MK08 - RN8: falla el envío de la confirmación → la reserva igual se devuelve confirmada")
    void fallaNotificacionDeConfirmacion() {
        when(clienteRepository.buscarPorDocumento(TipoDocumento.DNI, "45678912")).thenReturn(Optional.of(cliente));
        when(paqueteRepository.buscarPorCodigo("CUS-01")).thenReturn(Optional.of(paquete));
        when(calculadoraPrecio.calcular(any(), eq(2), any(), eq(false))).thenReturn(new BigDecimal("2813.00"));
        when(pasarelaPago.cobrar(anyString(), any())).thenReturn(ResultadoPago.aprobado("AUT123"));
        when(reservaRepository.guardar(any(Reserva.class))).thenAnswer(inv -> inv.getArgument(0));
        doThrow(new RuntimeException("Servidor de correo caído")).when(notificador).enviarConfirmacion(any());

        Reserva reserva = service.reservar(TipoDocumento.DNI, "45678912", "CUS-01", 2, false, TARJETA);

        assertEquals(EstadoReserva.CONFIRMADA, reserva.getEstado());
        assertEquals("AUT123", reserva.getCodigoAutorizacion());
        assertEquals(8, paquete.getCuposDisponibles());
    }

    // =========================================================================== cancelar

    @Test
    @DisplayName("MK09 - RN9: la reserva no existe → ReservaException")
    void cancelarReservaInexistente() {
        when(reservaRepository.buscarPorId(99L)).thenReturn(Optional.empty());

        ReservaException ex = assertThrows(ReservaException.class, () -> service.cancelar(99L));

        assertTrue(ex.getMessage().contains("99"));
    }

    @Test
    @DisplayName("MK10 - RN9: la reserva ya está CANCELADA → ReservaException, cupos sin cambio")
    void cancelarReservaNoConfirmada() {
        Reserva reserva = reservaConfirmada(new BigDecimal("2813.00"));
        reserva.cancelar();
        when(reservaRepository.buscarPorId(5L)).thenReturn(Optional.of(reserva));

        assertThrows(ReservaException.class, () -> service.cancelar(5L));

        assertEquals(EstadoReserva.CANCELADA, reserva.getEstado());
        assertEquals(8, paquete.getCuposDisponibles());
    }

    @Test
    @DisplayName("MK11 - RN10, RN11, RN13: 25 % de 1234.58 = 308.645 → 308.65 (HALF_UP); se cancela y libera cupos")
    void cancelacionConReembolsoParcial() {
        Reserva reserva = reservaConfirmada(new BigDecimal("1234.58"));
        when(reservaRepository.buscarPorId(5L)).thenReturn(Optional.of(reserva));
        when(politicaCancelacion.porcentajeReembolso(reserva, HOY)).thenReturn(25);
        when(pasarelaPago.reembolsar("AUT123", new BigDecimal("308.65")))
                .thenReturn(ResultadoPago.aprobado("R-AUT123"));

        BigDecimal reembolso = service.cancelar(5L);

        assertEquals(new BigDecimal("308.65"), reembolso);
        assertEquals(EstadoReserva.CANCELADA, reserva.getEstado());
        assertEquals(10, paquete.getCuposDisponibles());           // 8 + 2 liberados
    }

    /**
     * DEF-02: RN11 dice que con reembolso cero NO se recurre a la pasarela, pero ReservaService#cancelar
     * usa {@code if (porcentaje >= 0)} y la llama siempre. Con la pasarela caída la cancelación falla.
     * lenient(): el stub es la "pasarela no disponible", que el código correcto NO debería llegar a usar.
     */
    @Test
    @Tag("defecto")
    @DisplayName("MK12 - RN11 · DEF-02: reembolso 0 % con la pasarela caída → debería cancelar igual y devolver 0.00")
    void cancelacionSinReembolsoNoUsaPasarela() {
        Reserva reserva = reservaConfirmada(new BigDecimal("2813.00"));
        when(reservaRepository.buscarPorId(5L)).thenReturn(Optional.of(reserva));
        when(politicaCancelacion.porcentajeReembolso(reserva, HOY)).thenReturn(0);
        lenient().when(pasarelaPago.reembolsar(any(), any()))
                .thenThrow(new IllegalStateException("Pasarela no disponible"));

        BigDecimal reembolso = service.cancelar(5L);

        assertEquals(new BigDecimal("0.00"), reembolso);
        assertEquals(EstadoReserva.CANCELADA, reserva.getEstado());
        assertEquals(10, paquete.getCuposDisponibles());
    }

    @Test
    @DisplayName("MK13 - RN12: la pasarela rechaza el reembolso → PagoRechazadoException; sigue CONFIRMADA y no libera cupos")
    void reembolsoRechazado() {
        Reserva reserva = reservaConfirmada(new BigDecimal("2813.00"));
        when(reservaRepository.buscarPorId(5L)).thenReturn(Optional.of(reserva));
        when(politicaCancelacion.porcentajeReembolso(any(), any())).thenReturn(50);
        when(pasarelaPago.reembolsar(eq("AUT123"), any())).thenReturn(ResultadoPago.rechazado("Operación vencida"));

        PagoRechazadoException ex = assertThrows(PagoRechazadoException.class, () -> service.cancelar(5L));

        assertTrue(ex.getMessage().contains("Operación vencida"));
        assertEquals(EstadoReserva.CONFIRMADA, reserva.getEstado());
        assertEquals(8, paquete.getCuposDisponibles());
    }

    @Test
    @DisplayName("MK14 - RN13: falla la notificación de cancelación → igual se cancela y se devuelve el 100 %")
    void fallaNotificacionDeCancelacion() {
        Reserva reserva = reservaConfirmada(new BigDecimal("2813.00"));
        when(reservaRepository.buscarPorId(5L)).thenReturn(Optional.of(reserva));
        when(politicaCancelacion.porcentajeReembolso(any(), any())).thenReturn(100);
        when(pasarelaPago.reembolsar(eq("AUT123"), eq(new BigDecimal("2813.00"))))
                .thenReturn(ResultadoPago.aprobado("R-AUT123"));
        doThrow(new RuntimeException("Servidor de correo caído")).when(notificador).enviarCancelacion(any(), any());

        BigDecimal reembolso = service.cancelar(5L);

        assertEquals(new BigDecimal("2813.00"), reembolso);
        assertEquals(EstadoReserva.CANCELADA, reserva.getEstado());
        assertEquals(10, paquete.getCuposDisponibles());
    }

    // ================================================ D5: refuerzos contra mutantes sobrevivientes
    // PIT mostró que se podían borrar paqueteRepository.guardar(...) y notificador.enviar...(...) sin que
    // ninguna prueba fallara. Sin usar verify, se programa con doAnswer una respuesta que deja registro
    // (estado observable) de lo que recibió cada colaborador.

    @Test
    @DisplayName("MK15 - D5 · RN7: se persiste el paquete con los cupos ya descontados y se notifica la reserva")
    void reservaPersistePaqueteYNotifica() {
        List<Integer> cuposGuardados = new ArrayList<>();
        List<Reserva> confirmaciones = new ArrayList<>();
        when(clienteRepository.buscarPorDocumento(TipoDocumento.DNI, "45678912")).thenReturn(Optional.of(cliente));
        when(paqueteRepository.buscarPorCodigo("CUS-01")).thenReturn(Optional.of(paquete));
        when(calculadoraPrecio.calcular(any(), eq(2), any(), eq(false))).thenReturn(new BigDecimal("2813.00"));
        when(pasarelaPago.cobrar(anyString(), any())).thenReturn(ResultadoPago.aprobado("AUT123"));
        when(reservaRepository.guardar(any(Reserva.class))).thenAnswer(inv -> inv.getArgument(0));
        doAnswer(inv -> cuposGuardados.add(inv.<PaqueteTuristico>getArgument(0).getCuposDisponibles()))
                .when(paqueteRepository).guardar(any());
        doAnswer(inv -> confirmaciones.add(inv.getArgument(0))).when(notificador).enviarConfirmacion(any());

        Reserva reserva = service.reservar(TipoDocumento.DNI, "45678912", "CUS-01", 2, false, TARJETA);

        assertEquals(List.of(8), cuposGuardados);
        assertEquals(List.of(reserva), confirmaciones);
    }

    @Test
    @DisplayName("MK16 - D5 · RN13: se persiste el paquete con los cupos liberados y se notifica el reembolso")
    void cancelacionPersistePaqueteYNotifica() {
        List<Integer> cuposGuardados = new ArrayList<>();
        List<BigDecimal> reembolsosNotificados = new ArrayList<>();
        Reserva reserva = reservaConfirmada(new BigDecimal("2813.00"));
        when(reservaRepository.buscarPorId(5L)).thenReturn(Optional.of(reserva));
        when(politicaCancelacion.porcentajeReembolso(any(), any())).thenReturn(50);
        when(pasarelaPago.reembolsar(eq("AUT123"), any())).thenReturn(ResultadoPago.aprobado("R-AUT123"));
        doAnswer(inv -> cuposGuardados.add(inv.<PaqueteTuristico>getArgument(0).getCuposDisponibles()))
                .when(paqueteRepository).guardar(any());
        doAnswer(inv -> reembolsosNotificados.add(inv.getArgument(1)))
                .when(notificador).enviarCancelacion(any(), any());

        BigDecimal reembolso = service.cancelar(5L);

        assertEquals(new BigDecimal("1406.50"), reembolso);
        assertEquals(List.of(10), cuposGuardados);
        assertEquals(List.of(new BigDecimal("1406.50")), reembolsosNotificados);
    }

    // =========================================================================== utilitarios

    /** Reserva #5 de 2 pasajeros, confirmada con "AUT123"; el paquete queda con 8 cupos (10 - 2). */
    private Reserva reservaConfirmada(BigDecimal monto) {
        paquete.reservarCupos(2);
        Reserva reserva = new Reserva(cliente, paquete, 2, false, monto, HOY.minusDays(10));
        reserva.confirmar("AUT123");
        reserva.setId(5L);
        return reserva;
    }
}
