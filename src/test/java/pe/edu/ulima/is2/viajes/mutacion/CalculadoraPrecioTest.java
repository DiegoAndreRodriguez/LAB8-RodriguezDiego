package pe.edu.ulima.is2.viajes.mutacion;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import pe.edu.ulima.is2.viajes.modelo.CategoriaCliente;
import pe.edu.ulima.is2.viajes.modelo.PaqueteTuristico;
import pe.edu.ulima.is2.viajes.modelo.TipoDestino;
import pe.edu.ulima.is2.viajes.servicio.CalculadoraPrecio;

import java.math.BigDecimal;
import java.time.LocalDate;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * Suite heredada de otro equipo. Ejecuta todas las líneas de CalculadoraPrecio (revise JaCoCo),
 * pero... ¿realmente verifica algo? Use PIT para averiguarlo (Parte D).
 *
 * D3: a partir de "VALORES LÍMITE" se agregan casos que comparan el monto EXACTO, derivados de las
 * reglas P1–P8. Todos usan un precio por persona de S/ 1000.00 salvo que se indique otro.
 */
class CalculadoraPrecioTest {

    private final CalculadoraPrecio calculadora = new CalculadoraPrecio();

    private PaqueteTuristico paquete(TipoDestino tipo, LocalDate salida) {
        return new PaqueteTuristico("P-01", "Destino", tipo, salida, 5, new BigDecimal("1000.00"), 30);
    }

    @Test
    @DisplayName("Un pasajero regular en temporada baja")
    void unPasajeroRegular() {
        BigDecimal total = calculadora.calcular(paquete(TipoDestino.NACIONAL, LocalDate.of(2027, 5, 10)),
                1, CategoriaCliente.REGULAR, false);
        assertNotNull(total);
    }

    @Test
    @DisplayName("Temporada alta cuesta más")
    void temporadaAlta() {
        BigDecimal total = calculadora.calcular(paquete(TipoDestino.NACIONAL, LocalDate.of(2027, 1, 10)),
                2, CategoriaCliente.REGULAR, false);
        assertTrue(total.compareTo(BigDecimal.ZERO) > 0);
    }

    @Test
    @DisplayName("Grupo mediano de un cliente frecuente")
    void grupoMediano() {
        BigDecimal total = calculadora.calcular(paquete(TipoDestino.NACIONAL, LocalDate.of(2027, 7, 10)),
                5, CategoriaCliente.FRECUENTE, false);
        assertTrue(total.compareTo(new BigDecimal("1000.00")) > 0);
    }

    @Test
    @DisplayName("Grupo grande VIP con seguro internacional")
    void grupoGrandeVip() {
        BigDecimal total = calculadora.calcular(paquete(TipoDestino.INTERNACIONAL, LocalDate.of(2027, 12, 1)),
                10, CategoriaCliente.VIP, true);
        assertNotNull(total);
    }

    @Test
    @DisplayName("Seguro nacional")
    void seguroNacional() {
        BigDecimal conSeguro = calculadora.calcular(paquete(TipoDestino.NACIONAL, LocalDate.of(2027, 2, 1)),
                3, CategoriaCliente.REGULAR, true);
        assertTrue(conSeguro.signum() > 0);
    }

    @Test
    @DisplayName("Más de 20 pasajeros no se permite")
    void demasiadosPasajeros() {
        assertThrows(IllegalArgumentException.class, () -> calculadora.calcular(
                paquete(TipoDestino.NACIONAL, LocalDate.of(2027, 5, 10)), 25, CategoriaCliente.REGULAR, false));
    }

    // ============================================================== D3: VALORES LÍMITE (P1–P8)

    @ParameterizedTest(name = "{0} · {1} pasajeros → IllegalArgumentException")
    @CsvSource({
            "D01 P1 límite inferior inválido, 0",
            "D02 P1 límite superior inválido, 21",
    })
    void pasajerosFueraDeRango(String id, int pasajeros) {
        PaqueteTuristico p = paquete(TipoDestino.NACIONAL, LocalDate.of(2027, 5, 10));

        assertThrows(IllegalArgumentException.class,
                () -> calculadora.calcular(p, pasajeros, CategoriaCliente.REGULAR, false));
    }

    @ParameterizedTest(name = "{0} · salida {1}, {2} pax, {3}, seguro={4} {5} → S/ {6}")
    @CsvSource({
            // id                                   salida      pax  categoría  seguro destino        esperado
            "D03 P1 mínimo (1) y P2 base,           2027-05-10,  1, REGULAR,   false, NACIONAL,       1000.00",
            "D04 P1 máximo (20) y P4 10 %,          2027-05-10, 20, REGULAR,   false, NACIONAL,       18000.00",
            "D05 P3 diciembre,                      2027-12-01,  1, REGULAR,   false, NACIONAL,       1150.00",
            "D06 P3 enero,                          2027-01-31,  1, REGULAR,   false, NACIONAL,       1150.00",
            "D07 P3 febrero,                        2027-02-28,  1, REGULAR,   false, NACIONAL,       1150.00",
            "D08 P3 julio,                          2027-07-15,  1, REGULAR,   false, NACIONAL,       1150.00",
            "D09 P3 noviembre (antes de diciembre), 2027-11-30,  1, REGULAR,   false, NACIONAL,       1000.00",
            "D10 P3 marzo (después de febrero),     2027-03-01,  1, REGULAR,   false, NACIONAL,       1000.00",
            "D11 P3 junio (antes de julio),         2027-06-30,  1, REGULAR,   false, NACIONAL,       1000.00",
            "D12 P3 agosto (después de julio),      2027-08-01,  1, REGULAR,   false, NACIONAL,       1000.00",
            "D13 P4 3 pax sin descuento,            2027-05-10,  3, REGULAR,   false, NACIONAL,       3000.00",
            "D14 P4 4 pax 5 %,                      2027-05-10,  4, REGULAR,   false, NACIONAL,       3800.00",
            "D15 P4 7 pax 5 %,                      2027-05-10,  7, REGULAR,   false, NACIONAL,       6650.00",
            "D16 P4 8 pax 10 %,                     2027-05-10,  8, REGULAR,   false, NACIONAL,       7200.00",
            "D17 P5 FRECUENTE 3 %,                  2027-05-10,  1, FRECUENTE, false, NACIONAL,       970.00",
            "D18 P5 VIP 7 %,                        2027-05-10,  1, VIP,       false, NACIONAL,       930.00",
            "D19 P6 suma 5 % + 3 % = 8 %,           2027-05-10,  4, FRECUENTE, false, NACIONAL,       3680.00",
            "D20 P6 suma 10 % + 3 % = 13 %,         2027-05-10,  8, FRECUENTE, false, NACIONAL,       6960.00",
            "D21 P6 tope 10 % + 7 % → 15 %,         2027-05-10,  8, VIP,       false, NACIONAL,       6800.00",
            "D22 P3 + P6 sobre subtotal con recargo, 2027-01-10, 4, VIP,       false, NACIONAL,       4048.00",
            "D23 P7 seguro nacional 35 x pax,       2027-05-10,  2, REGULAR,   true,  NACIONAL,       2070.00",
            "D24 P7 seguro internacional 60 x pax,  2027-05-10,  2, REGULAR,   true,  INTERNACIONAL,  2120.00",
            "D25 P7 el seguro no recibe descuento,  2027-12-01,  8, VIP,       true,  INTERNACIONAL,  8300.00",
    })
    void montoExacto(String id, LocalDate salida, int pasajeros, CategoriaCliente categoria, boolean seguro,
                     TipoDestino destino, BigDecimal esperado) {
        BigDecimal total = calculadora.calcular(paquete(destino, salida), pasajeros, categoria, seguro);

        assertEquals(esperado, total);
    }

    @Test
    @DisplayName("D26 · P8 redondeo HALF_UP: 10.50 − 3 % = 10.185 → 10.19")
    void redondeoHalfUp() {
        PaqueteTuristico barato = new PaqueteTuristico("P-02", "Destino", TipoDestino.NACIONAL,
                LocalDate.of(2027, 5, 10), 1, new BigDecimal("10.50"), 30);

        assertEquals(new BigDecimal("10.19"), calculadora.calcular(barato, 1, CategoriaCliente.FRECUENTE, false));
    }
}
