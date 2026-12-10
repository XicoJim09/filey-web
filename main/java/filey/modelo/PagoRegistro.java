package filey.modelo;

import java.math.BigDecimal;
import java.time.LocalDate;

public record PagoRegistro(int identificadorPago, int identificadorReserva,
                           int identificadorEditorial, String nombreEditorial,
                           BigDecimal importePago, LocalDate fechaPago) {
}
