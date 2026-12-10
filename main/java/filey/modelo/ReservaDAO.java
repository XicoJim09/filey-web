package filey.modelo;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;

public final class ReservaDAO {
    private final Connection conexion;

    public ReservaDAO(Connection conexion) {
        this.conexion = Objects.requireNonNull(conexion);
    }

    public List<ReservaRegistro> listarTodas() throws SQLException {
        String consulta = """
                SELECT r.id, r.editorial_id, e.nombre AS nombre_editorial, r.stand_id,
                       r.fecha_creacion, r.fecha_vencimiento, r.fecha_limite_liquidacion,
                       r.precio_total, r.estado
                FROM reservas r
                JOIN editoriales e ON e.id = r.editorial_id
                JOIN stands s ON s.id = r.stand_id
                ORDER BY r.id
                """;
        List<ReservaRegistro> reservas = new ArrayList<>();
        try (PreparedStatement sentencia = conexion.prepareStatement(consulta);
             ResultSet resultados = sentencia.executeQuery()) {
            while (resultados.next()) {
                reservas.add(mapear(resultados));
            }
        }
        return List.copyOf(reservas);
    }

    public Optional<ReservaRegistro> buscarPorId(int identificador) throws SQLException {
        validarIdentificador(identificador);
        String consulta = """
                SELECT r.id, r.editorial_id, e.nombre AS nombre_editorial, r.stand_id,
                       r.fecha_creacion, r.fecha_vencimiento, r.fecha_limite_liquidacion,
                       r.precio_total, r.estado
                FROM reservas r
                JOIN editoriales e ON e.id = r.editorial_id
                JOIN stands s ON s.id = r.stand_id
                WHERE r.id = ?
                """;
        try (PreparedStatement sentencia = conexion.prepareStatement(consulta)) {
            sentencia.setInt(1, identificador);
            try (ResultSet resultado = sentencia.executeQuery()) {
                return resultado.next() ? Optional.of(mapear(resultado)) : Optional.empty();
            }
        }
    }

    public List<EditorialPagoRegistro> listarEditorialesConPagosCompletos() throws SQLException {
        return listarEstadosPago().stream()
                .filter(EditorialPagoRegistro::tienePagosCompletos)
                .toList();
    }

    public List<EditorialPagoRegistro> listarEditorialesConPagosPendientes() throws SQLException {
        return listarEstadosPago().stream()
                .filter(registro -> !registro.tienePagosCompletos())
                .toList();
    }

    public List<EditorialPagoRegistro> listarEstadosPago() throws SQLException {
        String consulta = """
                SELECT e.id AS editorial_id, e.nombre AS nombre_editorial,
                       r.precio_total
                FROM reservas r
                JOIN editoriales e ON e.id = r.editorial_id
                ORDER BY e.id, r.id
                """;
        Map<Integer, EditorialPagoRegistro> acumulados = new LinkedHashMap<>();
        try (PreparedStatement sentencia = conexion.prepareStatement(consulta);
             ResultSet resultados = sentencia.executeQuery()) {
            while (resultados.next()) {
                int identificadorEditorial = resultados.getInt("editorial_id");
                String nombreEditorial = resultados.getString("nombre_editorial");
                BigDecimal precioReserva =
                        new BigDecimal(resultados.getString("precio_total")).setScale(2);
                EditorialPagoRegistro anterior =
                        acumulados.get(identificadorEditorial);
                if (anterior == null) {
                    acumulados.put(identificadorEditorial, new EditorialPagoRegistro(
                            identificadorEditorial, nombreEditorial,
                            precioReserva, BigDecimal.ZERO.setScale(2)));
                } else {
                    acumulados.put(identificadorEditorial, new EditorialPagoRegistro(
                            identificadorEditorial, nombreEditorial,
                            anterior.totalReservado().add(precioReserva),
                            anterior.totalPagado()));
                }
            }
        }

        try (PreparedStatement sentencia = conexion.prepareStatement("""
                SELECT r.editorial_id, p.importe
                FROM pagos p
                JOIN reservas r ON r.id = p.reserva_id
                ORDER BY r.editorial_id, p.id
                """);
             ResultSet resultados = sentencia.executeQuery()) {
            while (resultados.next()) {
                int identificadorEditorial = resultados.getInt("editorial_id");
                EditorialPagoRegistro anterior = acumulados.get(identificadorEditorial);
                if (anterior != null) {
                    acumulados.put(identificadorEditorial, new EditorialPagoRegistro(
                            identificadorEditorial, anterior.nombreEditorial(),
                            anterior.totalReservado(),
                            anterior.totalPagado().add(
                                    new BigDecimal(resultados.getString("importe")))));
                }
            }
        }
        return List.copyOf(acumulados.values());
    }

    public void crear(ReservaRegistro reserva) throws SQLException {
        validar(reserva);
        String consulta = """
                INSERT INTO reservas
                (id, editorial_id, stand_id, fecha_creacion, fecha_vencimiento,
                 fecha_limite_liquidacion, precio_total, estado)
                VALUES (?, ?, ?, ?, ?, ?, ?, ?)
                """;
        try (PreparedStatement sentencia = conexion.prepareStatement(consulta)) {
            asignarCampos(sentencia, reserva);
            sentencia.executeUpdate();
        }
    }

    public void actualizar(ReservaRegistro reserva) throws SQLException {
        validar(reserva);
        validarPagosExistentes(reserva);
        String consulta = """
                UPDATE reservas
                SET editorial_id = ?, stand_id = ?, fecha_creacion = ?, fecha_vencimiento = ?,
                    fecha_limite_liquidacion = ?, precio_total = ?, estado = ?
                WHERE id = ?
                """;
        try (PreparedStatement sentencia = conexion.prepareStatement(consulta)) {
            sentencia.setInt(1, reserva.identificadorEditorial());
            sentencia.setInt(2, reserva.identificadorStand());
            sentencia.setString(3, reserva.fechaCreacion().toString());
            sentencia.setString(4, reserva.fechaVencimiento().toString());
            sentencia.setString(5, reserva.fechaLimiteLiquidacion().toString());
            sentencia.setString(6, reserva.precioTotal().toPlainString());
            sentencia.setString(7, reserva.estado());
            sentencia.setInt(8, reserva.identificadorReserva());
            if (sentencia.executeUpdate() == 0) {
                throw new RegistroNoEncontradoException("Reserva", reserva.identificadorReserva());
            }
        }
    }

    private void validarPagosExistentes(ReservaRegistro reserva) throws SQLException {
        BigDecimal totalAbonado = BigDecimal.ZERO.setScale(2);
        BigDecimal pagoMinimo = reserva.precioTotal().multiply(new BigDecimal("0.15"));
        try (PreparedStatement sentencia = conexion.prepareStatement("""
                SELECT importe, fecha
                FROM pagos
                WHERE reserva_id = ?
                ORDER BY fecha, id
                """)) {
            sentencia.setInt(1, reserva.identificadorReserva());
            try (ResultSet resultados = sentencia.executeQuery()) {
                while (resultados.next()) {
                    BigDecimal importe = new BigDecimal(resultados.getString("importe"));
                    LocalDate fecha = LocalDate.parse(resultados.getString("fecha"));
                    if (fecha.isBefore(reserva.fechaCreacion())
                            || fecha.isAfter(reserva.fechaLimiteLiquidacion())) {
                        throw new IllegalArgumentException(
                                "Las nuevas fechas de la reserva dejarían un pago fuera del plazo.");
                    }
                    if (totalAbonado.compareTo(pagoMinimo) < 0
                            && fecha.isAfter(reserva.fechaVencimiento())) {
                        throw new IllegalArgumentException(
                                "La fecha de vencimiento no puede dejar pagos mínimos fuera de plazo.");
                    }
                    totalAbonado = totalAbonado.add(importe);
                }
            }
        }
        if (totalAbonado.compareTo(reserva.precioTotal()) > 0) {
            throw new IllegalArgumentException(
                    "El total de la reserva no puede ser menor que los pagos registrados.");
        }
    }

    public void eliminar(int identificador) throws SQLException {
        validarIdentificador(identificador);
        try (PreparedStatement sentencia = conexion.prepareStatement("DELETE FROM reservas WHERE id = ?")) {
            sentencia.setInt(1, identificador);
            if (sentencia.executeUpdate() == 0) {
                throw new RegistroNoEncontradoException("Reserva", identificador);
            }
        }
    }

    public void cancelarSinPagos(int identificador) throws SQLException {
        validarIdentificador(identificador);
        boolean autoCommit = conexion.getAutoCommit();
        if (autoCommit) {
            conexion.setAutoCommit(false);
        }
        try {
            int identificadorStand;
            try (PreparedStatement sentencia = conexion.prepareStatement("""
                    SELECT stand_id FROM reservas WHERE id = ?
                    """)) {
                sentencia.setInt(1, identificador);
                try (ResultSet resultado = sentencia.executeQuery()) {
                    if (!resultado.next()) {
                        throw new RegistroNoEncontradoException("Reserva", identificador);
                    }
                    identificadorStand = resultado.getInt("stand_id");
                }
            }

            try (PreparedStatement sentencia = conexion.prepareStatement("""
                    SELECT 1 FROM pagos WHERE reserva_id = ? LIMIT 1
                    """)) {
                sentencia.setInt(1, identificador);
                try (ResultSet resultado = sentencia.executeQuery()) {
                    if (resultado.next()) {
                        throw new IllegalStateException(
                                "No se puede cancelar una reserva que ya tiene pagos registrados.");
                    }
                }
            }

            try (PreparedStatement sentencia = conexion.prepareStatement(
                    "DELETE FROM reservas WHERE id = ?")) {
                sentencia.setInt(1, identificador);
                sentencia.executeUpdate();
            }
            try (PreparedStatement sentencia = conexion.prepareStatement("""
                    UPDATE stands SET estado = 'DISPONIBLE'
                    WHERE id = ? AND estado = 'RESERVADO'
                    """)) {
                sentencia.setInt(1, identificadorStand);
                sentencia.executeUpdate();
            }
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

    private static ReservaRegistro mapear(ResultSet resultado) throws SQLException {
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

    private static void asignarCampos(PreparedStatement sentencia, ReservaRegistro reserva)
            throws SQLException {
        sentencia.setInt(1, reserva.identificadorReserva());
        sentencia.setInt(2, reserva.identificadorEditorial());
        sentencia.setInt(3, reserva.identificadorStand());
        sentencia.setString(4, reserva.fechaCreacion().toString());
        sentencia.setString(5, reserva.fechaVencimiento().toString());
        sentencia.setString(6, reserva.fechaLimiteLiquidacion().toString());
        sentencia.setString(7, reserva.precioTotal().toPlainString());
        sentencia.setString(8, reserva.estado());
    }

    private static void validar(ReservaRegistro reserva) {
        Objects.requireNonNull(reserva, "La reserva es obligatoria.");
        validarIdentificador(reserva.identificadorReserva());
        validarIdentificador(reserva.identificadorEditorial());
        validarIdentificador(reserva.identificadorStand());
        Objects.requireNonNull(reserva.fechaCreacion(), "La fecha de creación es obligatoria.");
        Objects.requireNonNull(reserva.fechaVencimiento(), "La fecha de vencimiento es obligatoria.");
        Objects.requireNonNull(reserva.fechaLimiteLiquidacion(),
                "La fecha límite de liquidación es obligatoria.");
        if (reserva.fechaVencimiento().isBefore(reserva.fechaCreacion())
                || reserva.fechaLimiteLiquidacion().isBefore(reserva.fechaVencimiento())) {
            throw new IllegalArgumentException("Las fechas de la reserva no son válidas.");
        }
        BigDecimal precioTotal = Objects.requireNonNull(
                reserva.precioTotal(), "El precio total es obligatorio.");
        if (precioTotal.signum() <= 0) {
            throw new IllegalArgumentException("El precio total debe ser positivo.");
        }
        try {
            precioTotal.setScale(2, RoundingMode.UNNECESSARY);
        } catch (ArithmeticException excepcion) {
            throw new IllegalArgumentException("El precio total debe tener como máximo dos decimales.",
                    excepcion);
        }
        if (reserva.estado() == null || reserva.estado().isBlank()) {
            throw new IllegalArgumentException("El estado de la reserva es obligatorio.");
        }
    }

    private static void validarIdentificador(int identificador) {
        if (identificador <= 0) {
            throw new IllegalArgumentException("Los IDs deben ser positivos.");
        }
    }
}
