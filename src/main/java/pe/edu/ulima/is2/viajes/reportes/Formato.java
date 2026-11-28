package pe.edu.ulima.is2.viajes.reportes;

import java.time.LocalDate;
import java.util.Locale;

/** Formatos de texto compartidos por los comprobantes y los reportes. */
final class Formato {

    private Formato() {
    }

    /** dd/mm/aaaa */
    static String fecha(LocalDate fecha) {
        return dosDigitos(fecha.getDayOfMonth()) + "/" + dosDigitos(fecha.getMonthValue()) + "/" + fecha.getYear();
    }

    /** Dos decimales con punto decimal, sin separador de miles. */
    static String monto(double monto) {
        return String.format(Locale.US, "%.2f", monto);
    }

    static String dosDigitos(int valor) {
        return (valor < 10 ? "0" : "") + valor;
    }
}
