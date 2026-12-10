package filey.modelo;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.time.LocalDate;
import java.time.YearMonth;
import java.util.ArrayList;
import java.util.List;
import java.util.Objects;

public final class PagoDAO {
    private final Connection conexion;

    public PagoDAO(Connection conexion) {
        this.conexion = Objects.requireNonNull(conexion);
    }

    public void registrarPago(int identificadorReserva, BigDecimal importePago, LocalDate fechaPago)
            throws SQLException {
        validarIdentificador(identificadorReserva);
        Objects.requireNonNull(fechaPago, "La fecha del pago es obligatoria.");
        BigDecimal importeValidado = validarImporte(importePago);

        boolean autoCommit = conexion.getAutoCommit();
        if (autoCommit) {
            conexion.setAutoCommit(false);
        }
        try {
            ReservaRegistro reserva = obtenerReserva(identificadorReserva);
            validarPago(reserva, importeValidado, fechaPago);
            try (PreparedStatement sentencia = conexion.prepareStatement("""
                    INSERT INTO pagos (reserva_id, importe, fecha)
                    VALUES (?, ?, ?)
                    """)) {
                sentencia.setInt(1, identificadorReserva);
                sentencia.setString(2, importeValidado.toPlainString());
                sentencia.setString(3, fechaPago.toString());
                sentencia.executeUpdate();
            }
            actualizarEstadoStand(
                    reserva, obtenerTotalAbonado(reserva.identificadorReserva()));
            if (autoCommit) {
                conexion.commit();
            }
        } catch (SQLException | RuntimeException excepcion) {
            try {
                if (autoCommit) {
                    conexion.rollback();
                }
            } catch (SQLException errorRollback) {
                excepcion.addSuppressed(errorRollback);
            }
            throw excepcion;
        } finally {
            if (autoCommit) {
                conexion.setAutoCommit(true);
            }
        }
    }

    private void actualizarEstadoStand(ReservaRegistro reserva, BigDecimal totalAbonado)
            throws SQLException {
        BigDecimal minimo = reserva.precioTotal().multiply(new BigDecimal("0.15"));
        if (totalAbonado.compareTo(minimo) < 0) {
            return;
        }
        try (PreparedStatement sentencia = conexion.prepareStatement("""
                UPDATE stands SET estado = 'OCUPADO'
                WHERE id = ? AND estado = 'RESERVADO'
                """)) {
            sentencia.setInt(1, reserva.identificadorStand());
            sentencia.executeUpdate();
        }
    }

    public List<PagoRegistro> listarPorMes(YearMonth mes) throws SQLException {
        Objects.requireNonNull(mes, "El mes es obligatorio.");
        return consultar("""
                WHERE p.fecha >= ? AND p.fecha < ?
                ORDER BY p.fecha, p.id
                """, mes.atDay(1).toString(), mes.plusMonths(1).atDay(1).toString());
    }

    public List<PagoRegistro> listarTodos() throws SQLException {
        return consultar("ORDER BY p.fecha, p.id");
    }

    public List<PagoRegistro> listarPorReservaEditorial(int identificadorReserva,
                                                         int identificadorEditorial)
            throws SQLException {
        validarIdentificador(identificadorReserva);
        validarIdentificador(identificadorEditorial);
        return consultar("""
                WHERE p.reserva_id = ? AND r.editorial_id = ?
                ORDER BY p.fecha, p.id
                """, identificadorReserva, identificadorEditorial);
    }

    private List<PagoRegistro> consultar(String filtro, Object... parametros) throws SQLException {
        String consulta = """
                SELECT p.id, p.reserva_id, r.editorial_id, e.nombre AS nombre_editorial,
                       p.importe, p.fecha
                FROM pagos p
                JOIN reservas r ON r.id = p.reserva_id
                JOIN editoriales e ON e.id = r.editorial_id
                """ + filtro;
        List<PagoRegistro> pagos = new ArrayList<>();
        try (PreparedStatement sentencia = conexion.prepareStatement(consulta)) {
            for (int indice = 0; indice < parametros.length; indice++) {
                sentencia.setObject(indice + 1, parametros[indice]);
            }
            try (ResultSet resultados = sentencia.executeQuery()) {
                while (resultados.next()) {
                    pagos.add(new PagoRegistro(
                            resultados.getInt("id"),
                            resultados.getInt("reserva_id"),
                            resultados.getInt("editorial_id"),
                            resultados.getString("nombre_editorial"),
                            new BigDecimal(resultados.getString("importe")),
                            LocalDate.parse(resultados.getString("fecha"))));
                }
            }
        }
        return List.copyOf(pagos);
    }

    private ReservaRegistro obtenerReserva(int identificadorReserva) throws SQLException {
        try (PreparedStatement sentencia = conexion.prepareStatement("""
                SELECT r.id, r.editorial_id, e.nombre AS nombre_editorial, r.stand_id,
                       r.fecha_creacion, r.fecha_vencimiento, r.fecha_limite_liquidacion,
                       r.precio_total, r.estado
                FROM reservas r
                JOIN editoriales e ON e.id = r.editorial_id
                WHERE r.id = ?
                """)) {
            sentencia.setInt(1, identificadorReserva);
            try (ResultSet resultado = sentencia.executeQuery()) {
                if (!resultado.next()) {
                    throw new RegistroNoEncontradoException("Reserva", identificadorReserva);
                }
                return new ReservaRegistro(
                        resultado.getInt("id"),
                        resultado.getInt("editorial_id"),
                        resultado.getString("nombre_editorial"),
                        resultado.getInt("stand_id"),
                        LocalDate.parse(resultado.getString("fecha_creacion")),
                        LocalDate.parse(resultado.getString("fecha_vencimiento")),
                        LocalDate.parse(resultado.getString("fecha_limite_liquidacion")),
                        new BigDecimal(resultado.getString("precio_total")),
                        resultado.getString("estado"));
            }
        }
    }

    private void validarPago(ReservaRegistro reserva, BigDecimal importePago, LocalDate fechaPago)
            throws SQLException {
        if (fechaPago.isBefore(reserva.fechaCreacion())) {
            throw new IllegalArgumentException("La fecha del pago no puede ser anterior a la reserva.");
        }
        if (fechaPago.isAfter(reserva.fechaLimiteLiquidacion())) {
            throw new IllegalStateException("El plazo para liquidar la reserva ha vencido.");
        }

        BigDecimal totalAbonado = obtenerTotalAbonado(reserva.identificadorReserva());
        if (totalAbonado.compareTo(BigDecimal.ZERO) > 0
                && fechaPago.isBefore(obtenerUltimaFechaPago(reserva.identificadorReserva()))) {
            throw new IllegalArgumentException("La fecha del pago no puede ser anterior al último pago.");
        }
        BigDecimal importeTotal = reserva.precioTotal().setScale(2, RoundingMode.UNNECESSARY);
        if (importePago.compareTo(importeTotal.subtract(totalAbonado)) > 0) {
            throw new IllegalArgumentException("El pago supera el saldo pendiente.");
        }
        if (totalAbonado.multiply(new BigDecimal("100"))
                .compareTo(importeTotal.multiply(new BigDecimal("15"))) < 0
                && fechaPago.isAfter(reserva.fechaVencimiento())) {
            throw new IllegalStateException("Venció el plazo para cubrir el pago mínimo de la reserva.");
        }
    }

    private BigDecimal obtenerTotalAbonado(int identificadorReserva) throws SQLException {
        try (PreparedStatement sentencia = conexion.prepareStatement("""
                SELECT importe FROM pagos WHERE reserva_id = ?
                """)) {
            sentencia.setInt(1, identificadorReserva);
            try (ResultSet resultado = sentencia.executeQuery()) {
                BigDecimal total = BigDecimal.ZERO.setScale(2);
                while (resultado.next()) {
                    total = total.add(new BigDecimal(resultado.getString(1)));
                }
                return total;
            }
        }
    }

    private LocalDate obtenerUltimaFechaPago(int identificadorReserva) throws SQLException {
        try (PreparedStatement sentencia = conexion.prepareStatement("""
                SELECT MAX(fecha) FROM pagos WHERE reserva_id = ?
                """)) {
            sentencia.setInt(1, identificadorReserva);
            try (ResultSet resultado = sentencia.executeQuery()) {
                resultado.next();
                return LocalDate.parse(resultado.getString(1));
            }
        }
    }

    private static BigDecimal validarImporte(BigDecimal importePago) {
        Objects.requireNonNull(importePago, "El importe del pago es obligatorio.");
        if (importePago.signum() <= 0) {
            throw new IllegalArgumentException("El pago debe ser positivo.");
        }
        try {
            return importePago.setScale(2, RoundingMode.UNNECESSARY);
        } catch (ArithmeticException excepcion) {
            throw new IllegalArgumentException("El importe debe tener como máximo dos decimales.",
                    excepcion);
        }
    }

    private static void validarIdentificador(int identificador) {
        if (identificador <= 0) {
            throw new IllegalArgumentException("Los IDs deben ser positivos.");
        }
    }
}
