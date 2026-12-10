package filey.vista;

import filey.modelo.EditorialRegistro;
import filey.modelo.EditorialPagoRegistro;
import filey.modelo.PagoRegistro;
import filey.modelo.ReservaRegistro;
import filey.modelo.StandRegistro;
import java.util.List;

public final class VistaConsola {
    public void mostrarConexion(String urlConexion) {
        System.out.println("Conexión JDBC establecida: " + urlConexion);
    }

    public void mostrarOperacionesDisponibles() {
        System.out.println("\n--- Operaciones disponibles en ControladorFiley ---");
        System.out.println("Stands: crearStand, buscarStand, listarStands, actualizarStand, eliminarStand");
        System.out.println("Editoriales: crearEditorial, buscarEditorial, listarEditoriales, "
                + "actualizarEditorial, eliminarEditorial");
        System.out.println("Reservas: crearReserva, buscarReserva, listarReservas, "
                + "actualizarReserva, eliminarReserva");
        System.out.println("Pagos: registrarPago, listarPagosPorMes, listarPagosPorReservaEditorial");
        System.out.println("Estado de pago: listarEditorialesConPagosCompletos, "
                + "listarEditorialesConPagosPendientes");
    }

    public void mostrarStands(List<StandRegistro> stands) {
        System.out.println("\n--- Tabla stands ---");
        if (stands.isEmpty()) {
            System.out.println("(sin registros)");
            return;
        }
        for (StandRegistro stand : stands) {
            System.out.printf("ID: %d | dimensiones: %s x %s m | precio/m²: $%s | estado: %s%n",
                    stand.identificadorStand(), stand.anchoEnMetros(), stand.largoEnMetros(),
                    stand.precioPorMetroCuadrado(), stand.estado());
        }
    }

    public void mostrarEditoriales(List<EditorialRegistro> editoriales) {
        System.out.println("\n--- Tabla editoriales ---");
        if (editoriales.isEmpty()) {
            System.out.println("(sin registros)");
            return;
        }
        for (EditorialRegistro editorial : editoriales) {
            System.out.printf("ID: %d | nombre: %s%n",
                    editorial.identificadorEditorial(), editorial.nombreEditorial());
        }
    }

    public void mostrarReservas(List<ReservaRegistro> reservas) {
        System.out.println("\n--- Tabla reservas ---");
        if (reservas.isEmpty()) {
            System.out.println("(sin registros)");
            return;
        }
        for (ReservaRegistro reserva : reservas) {
            System.out.printf("ID: %d | editorial: %s (%d) | stand: %d | total: $%s"
                            + " | creación: %s | vence: %s | liquidación: %s | estado: %s%n",
                    reserva.identificadorReserva(), reserva.nombreEditorial(),
                    reserva.identificadorEditorial(), reserva.identificadorStand(),
                    reserva.precioTotal(), reserva.fechaCreacion(), reserva.fechaVencimiento(),
                    reserva.fechaLimiteLiquidacion(), reserva.estado());
        }
    }

    public void mostrarPagos(List<PagoRegistro> pagos, String titulo) {
        System.out.println("\n--- " + titulo + " ---");
        if (pagos.isEmpty()) {
            System.out.println("(sin registros)");
            return;
        }
        for (PagoRegistro pago : pagos) {
            System.out.printf("ID: %d | reserva: %d | editorial: %s (%d) | importe: $%s | fecha: %s%n",
                    pago.identificadorPago(), pago.identificadorReserva(), pago.nombreEditorial(),
                    pago.identificadorEditorial(), pago.importePago(), pago.fechaPago());
        }
    }

    public void mostrarEditorialesPorEstadoPago(
            List<EditorialPagoRegistro> editoriales, String titulo) {
        System.out.println("\n--- " + titulo + " ---");
        if (editoriales.isEmpty()) {
            System.out.println("(sin registros)");
            return;
        }
        for (EditorialPagoRegistro editorial : editoriales) {
            System.out.printf("ID: %d | editorial: %s | total reservado: $%s"
                            + " | total pagado: $%s | saldo pendiente: $%s%n",
                    editorial.identificadorEditorial(), editorial.nombreEditorial(),
                    editorial.totalReservado(), editorial.totalPagado(),
                    editorial.saldoPendiente());
        }
    }
}
