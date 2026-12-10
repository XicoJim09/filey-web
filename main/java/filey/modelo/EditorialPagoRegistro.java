package filey.modelo;

import java.math.BigDecimal;

public record EditorialPagoRegistro(int identificadorEditorial, String nombreEditorial,
                                    BigDecimal totalReservado, BigDecimal totalPagado) {
    public BigDecimal saldoPendiente() {
        return totalReservado.subtract(totalPagado);
    }

    public boolean tienePagosCompletos() {
        return saldoPendiente().signum() == 0;
    }
}
