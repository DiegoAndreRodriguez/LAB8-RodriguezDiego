package pe.edu.ulima.is2.viajes.cajanegra;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import pe.edu.ulima.is2.viajes.modelo.CategoriaCliente;
import pe.edu.ulima.is2.viajes.modelo.Cliente;
import pe.edu.ulima.is2.viajes.modelo.TipoDocumento;
import pe.edu.ulima.is2.viajes.repositorio.ClienteRepositoryEnMemoria;
import pe.edu.ulima.is2.viajes.servicio.RegistroClienteService;
import pe.edu.ulima.is2.viajes.servicio.ValidacionException;

import java.time.Clock;
import java.time.LocalDate;
import java.time.ZoneOffset;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * Parte B — Caja negra: partición equivalente y valores límite sobre
 * RegistroClienteService#registrar (reglas R1–R6).
 *
 * Clases de equivalencia (ver informe, B2):
 *  tipoDocumento      V1 DNI · V2 PASAPORTE (sin distinguir mayúsculas)   | NV1 nulo/vacío · NV2 otro valor
 *  número (DNI)       V3 exactamente 8 dígitos                           | NV3 nulo/vacío · NV4 < 8 · NV5 > 8 · NV6 no dígitos
 *  número (pasaporte) V4 6–12 alfanuméricos A–Z/0–9                      | NV7 < 6 · NV8 > 12 · NV9 símbolos · NV10 letras fuera de A–Z
 *  unicidad           V5 tipo+número no registrado                       | NV11 DNI repetido · NV12 pasaporte repetido · NV13 pasaporte repetido con otra capitalización
 *  nombres            V6 2–60 letras (tildes, ñ, ü) y espacios            | NV14 nulo/vacío · NV15 < 2 · NV16 > 60 · NV17 dígitos · NV18 símbolos
 *  email              V7 usuario@dominio.ext                             | NV19 nulo/vacío · NV20 sin @ · NV21 dominio sin punto · NV22 sin usuario
 *  fecha (formato)    V8 AAAA-MM-DD existente                            | NV23 nulo/vacío · NV24 otro formato · NV25 fecha inexistente
 *  fecha (edad)       V9 18 años o más (incluye cumplirlos hoy)          | NV26 menor de 18 · NV27 fecha futura
 */
class RegistrarClienteTest {

    /** "Hoy" fijo para que las pruebas de edad no dependan del día de ejecución. */
    private static final LocalDate HOY = LocalDate.of(2026, 11, 27);
    private static final Clock RELOJ = Clock.fixed(HOY.atStartOfDay(ZoneOffset.UTC).toInstant(), ZoneOffset.UTC);

    private ClienteRepositoryEnMemoria repositorio;
    private RegistroClienteService service;

    @BeforeEach
    void setUp() {
        repositorio = new ClienteRepositoryEnMemoria();
        service = new RegistroClienteService(repositorio, RELOJ);
    }

    // ================================================================ casos válidos

    @Test
    @DisplayName("CN01 · V1 V3 V5 V6 V7 V8 V9 · DNI en minúsculas, datos con espacios y correo en mayúsculas → registra")
    void cn01_registraClienteConDni() {
        Cliente cliente = service.registrar("dni", "  12345678  ", "  José Ñúñez Güemes  ",
                "Jose.Nunez@ULima.edu.PE", "1995-06-15");

        assertEquals(TipoDocumento.DNI, cliente.getTipoDocumento());
        assertEquals("12345678", cliente.getNumeroDocumento());
        assertEquals("José Ñúñez Güemes", cliente.getNombres());
        assertEquals("jose.nunez@ulima.edu.pe", cliente.getEmail());
        assertEquals(LocalDate.of(1995, 6, 15), cliente.getFechaNacimiento());
        assertEquals(CategoriaCliente.REGULAR, cliente.getCategoria());
        assertSame(cliente, repositorio.buscarPorDocumento(TipoDocumento.DNI, "12345678").orElseThrow());
    }

    @Test
    @DisplayName("CN02 · V2 V4 V5 V6 V7 V8 V9 · pasaporte en minúsculas → se guarda en MAYÚSCULAS")
    void cn02_registraClienteConPasaporte() {
        Cliente cliente = service.registrar("Pasaporte", "ab12cd34", "Anne Müller",
                "anne.muller@mail.de", "1980-12-01");

        assertEquals(TipoDocumento.PASAPORTE, cliente.getTipoDocumento());
        assertEquals("AB12CD34", cliente.getNumeroDocumento());
        assertEquals("Anne Müller", cliente.getNombres());
        assertEquals("anne.muller@mail.de", cliente.getEmail());
        assertEquals(CategoriaCliente.REGULAR, cliente.getCategoria());
        assertSame(cliente, repositorio.buscarPorDocumento(TipoDocumento.PASAPORTE, "AB12CD34").orElseThrow());
    }

    @Test
    @DisplayName("CN03 · V5 · mismo número que un DNI existente pero con tipo PASAPORTE → registra")
    void cn03_mismoNumeroDistintoTipo() {
        service.registrar("DNI", "12345678", "Juan Pérez", "juan@correo.pe", "1995-06-15");

        Cliente cliente = service.registrar("PASAPORTE", "12345678", "Luis Díaz", "luis@correo.pe", "1990-01-20");

        assertEquals(TipoDocumento.PASAPORTE, cliente.getTipoDocumento());
        assertEquals(2, repositorio.listar().size());
    }

    @ParameterizedTest(name = "{0} · {1} · {2} {3} · {4} · nacido {5} → registra")
    @CsvSource(delimiter = '|', value = {
            "CN04 | V4 límite inferior (6)      | PASAPORTE | abc123       | Juan Pérez | 1995-06-15 | ABC123",
            "CN05 | V4 límite superior (12)     | PASAPORTE | A1B2C3D4E5F6 | Juan Pérez | 1995-06-15 | A1B2C3D4E5F6",
            "CN06 | V6 límite inferior (2)      | DNI       | 12345678     | Lu         | 1995-06-15 | 12345678",
            "CN07 | V6 límite superior (60)     | DNI       | 12345678     | María Fernanda de los Ángeles Gutiérrez Villanueva y Montoya | 1995-06-15 | 12345678",
            "CN08 | V9 cumple 18 años hoy       | DNI       | 12345678     | Juan Pérez | 2008-11-27 | 12345678",
            "CN09 | V8 29 de febrero bisiesto   | DNI       | 12345678     | Juan Pérez | 2004-02-29 | 12345678",
    })
    void valoresLimiteValidos(String id, String clases, String tipo, String numero, String nombres,
                              String fecha, String numeroGuardado) {
        Cliente cliente = service.registrar(tipo, numero, nombres, "juan@correo.pe", fecha);

        assertEquals(numeroGuardado, cliente.getNumeroDocumento());
        assertEquals(nombres, cliente.getNombres());
        assertEquals(LocalDate.parse(fecha), cliente.getFechaNacimiento());
        assertEquals(1, repositorio.listar().size());
    }

    // ============================================================== casos inválidos
    // Cada fila cubre UNA sola clase inválida; el resto de datos son válidos.
    // Celda vacía = null; '' = cadena vacía; '   ' = solo espacios.

    @ParameterizedTest(name = "{0} · {1} → ValidacionException en {7}")
    @CsvSource(delimiter = '|', value = {
            "CN10 | NV1 tipo nulo                 |           | 12345678      | Juan Pérez   | juan@correo.pe | 1995-06-15 | tipoDocumento",
            "CN11 | NV2 tipo no soportado         | CE        | 12345678      | Juan Pérez   | juan@correo.pe | 1995-06-15 | tipoDocumento",
            "CN12 | NV3 número solo espacios      | DNI       | '   '         | Juan Pérez   | juan@correo.pe | 1995-06-15 | numeroDocumento",
            "CN13 | NV4 DNI de 7 dígitos (límite) | DNI       | 1234567       | Juan Pérez   | juan@correo.pe | 1995-06-15 | numeroDocumento",
            "CN14 | NV5 DNI de 9 dígitos (límite) | DNI       | 123456789     | Juan Pérez   | juan@correo.pe | 1995-06-15 | numeroDocumento",
            "CN15 | NV6 DNI con una letra         | DNI       | 1234567A      | Juan Pérez   | juan@correo.pe | 1995-06-15 | numeroDocumento",
            "CN16 | NV7 pasaporte de 5 (límite)   | PASAPORTE | AB123         | Juan Pérez   | juan@correo.pe | 1995-06-15 | numeroDocumento",
            "CN17 | NV8 pasaporte de 13 (límite)  | PASAPORTE | AB12345678901 | Juan Pérez   | juan@correo.pe | 1995-06-15 | numeroDocumento",
            "CN18 | NV9 pasaporte con guion       | PASAPORTE | AB-12345      | Juan Pérez   | juan@correo.pe | 1995-06-15 | numeroDocumento",
            "CN19 | NV10 pasaporte con Ñ          | PASAPORTE | ÑB123456      | Juan Pérez   | juan@correo.pe | 1995-06-15 | numeroDocumento",
            "CN20 | NV14 nombres solo espacios    | DNI       | 12345678      | '   '        | juan@correo.pe | 1995-06-15 | nombres",
            "CN21 | NV15 nombres de 1 (límite)    | DNI       | 12345678      | J            | juan@correo.pe | 1995-06-15 | nombres",
            "CN22 | NV16 nombres de 61 (límite)   | DNI       | 12345678      | María Fernanda de los Ángeles Gutiérrez Villanueva y Montoyas | juan@correo.pe | 1995-06-15 | nombres",
            "CN23 | NV17 nombres con dígito       | DNI       | 12345678      | Juan Pérez 2 | juan@correo.pe | 1995-06-15 | nombres",
            "CN24 | NV18 nombres con guion        | DNI       | 12345678      | Juan-Pérez   | juan@correo.pe | 1995-06-15 | nombres",
            "CN25 | NV19 correo nulo              | DNI       | 12345678      | Juan Pérez   |                | 1995-06-15 | email",
            "CN26 | NV20 correo sin @             | DNI       | 12345678      | Juan Pérez   | juan.correo.pe | 1995-06-15 | email",
            "CN27 | NV21 dominio sin punto        | DNI       | 12345678      | Juan Pérez   | juan@correo    | 1995-06-15 | email",
            "CN28 | NV22 correo sin usuario       | DNI       | 12345678      | Juan Pérez   | @correo.pe     | 1995-06-15 | email",
            "CN29 | NV23 fecha vacía              | DNI       | 12345678      | Juan Pérez   | juan@correo.pe | ''         | fechaNacimiento",
            "CN30 | NV24 fecha DD/MM/AAAA         | DNI       | 12345678      | Juan Pérez   | juan@correo.pe | 15/06/1995 | fechaNacimiento",
            "CN31 | NV25 30 de febrero            | DNI       | 12345678      | Juan Pérez   | juan@correo.pe | 2001-02-30 | fechaNacimiento",
            "CN32 | NV26 cumple 18 mañana (límite)| DNI       | 12345678      | Juan Pérez   | juan@correo.pe | 2008-11-28 | fechaNacimiento",
            "CN33 | NV27 fecha futura             | DNI       | 12345678      | Juan Pérez   | juan@correo.pe | 2030-01-01 | fechaNacimiento",
    })
    void datosInvalidos(String id, String clase, String tipo, String numero, String nombres, String email,
                        String fecha, String campoEsperado) {
        ValidacionException ex = assertThrows(ValidacionException.class,
                () -> service.registrar(tipo, numero, nombres, email, fecha));

        assertEquals(campoEsperado, ex.getCampo());
        assertTrue(repositorio.listar().isEmpty(), "No debe guardarse ningún cliente");
    }

    // ---------------------------------------------- unicidad (R3): requieren un cliente previo

    @Test
    @DisplayName("CN34 · NV11 · DNI ya registrado → ValidacionException en numeroDocumento, no se guarda")
    void cn34_dniDuplicado() {
        Cliente original = service.registrar("DNI", "12345678", "Juan Pérez", "juan@correo.pe", "1995-06-15");

        ValidacionException ex = assertThrows(ValidacionException.class,
                () -> service.registrar("DNI", " 12345678 ", "Otro Nombre", "otro@correo.pe", "1990-01-01"));

        assertEquals("numeroDocumento", ex.getCampo());
        assertEquals(List.of(original), repositorio.listar());
    }

    @Test
    @DisplayName("CN35 · NV12 · pasaporte ya registrado (misma capitalización) → ValidacionException")
    void cn35_pasaporteDuplicado() {
        Cliente original = service.registrar("PASAPORTE", "AB123456", "Anne Müller", "anne@mail.de", "1980-12-01");

        ValidacionException ex = assertThrows(ValidacionException.class,
                () -> service.registrar("PASAPORTE", "AB123456", "Otra Persona", "otra@mail.de", "1985-03-03"));

        assertEquals("numeroDocumento", ex.getCampo());
        assertEquals(List.of(original), repositorio.listar());
    }

    /**
     * DEF-01: R3 exige que la comparación de pasaportes no distinga mayúsculas/minúsculas, pero el
     * servicio busca el duplicado con el número tal como se escribió y recién después lo pasa a
     * mayúsculas. "ab123456" no encuentra a "AB123456", se acepta y además REEMPLAZA al cliente original.
     */
    @Test
    @Tag("defecto")
    @DisplayName("CN36 · NV13 · DEF-01 · pasaporte ya registrado escrito en minúsculas → debería rechazarse")
    void cn36_pasaporteDuplicadoOtraCapitalizacion() {
        Cliente original = service.registrar("PASAPORTE", "AB123456", "Anne Müller", "anne@mail.de", "1980-12-01");

        ValidacionException ex = assertThrows(ValidacionException.class,
                () -> service.registrar("PASAPORTE", "ab123456", "Otra Persona", "otra@mail.de", "1985-03-03"));

        assertEquals("numeroDocumento", ex.getCampo());
        assertEquals(List.of(original), repositorio.listar());
    }
}
