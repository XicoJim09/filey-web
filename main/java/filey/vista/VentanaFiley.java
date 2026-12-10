package filey.vista;

import filey.controlador.ControladorFiley;
import filey.modelo.EditorialPagoRegistro;
import filey.modelo.EditorialRegistro;
import filey.modelo.PagoRegistro;
import filey.modelo.ReservaRegistro;
import filey.modelo.StandRegistro;
import java.awt.BorderLayout;
import java.awt.Dimension;
import java.awt.GridLayout;
import java.awt.event.WindowAdapter;
import java.awt.event.WindowEvent;
import java.math.BigDecimal;
import java.math.RoundingMode;
import java.sql.Connection;
import java.sql.SQLException;
import java.time.DateTimeException;
import java.time.LocalDate;
import java.util.List;
import java.util.function.Function;
import javax.swing.BorderFactory;
import javax.swing.JButton;
import javax.swing.JFrame;
import javax.swing.JLabel;
import javax.swing.JOptionPane;
import javax.swing.JPanel;
import javax.swing.JScrollPane;
import javax.swing.JSplitPane;
import javax.swing.JTabbedPane;
import javax.swing.JTable;
import javax.swing.JTextField;
import javax.swing.ListSelectionModel;
import javax.swing.SwingConstants;
import javax.swing.table.DefaultTableModel;

public final class VentanaFiley extends JFrame {
    private final Connection conexion;
    private final ControladorFiley controlador;
    private final JLabel mensajeEstado = new JLabel("Listo");

    private final DefaultTableModel modeloStands = crearModelo(
            "ID", "Ancho (m)", "Largo (m)", "Precio/m²", "Estado");
    private final DefaultTableModel modeloEditoriales = crearModelo("ID", "Editorial");
    private final DefaultTableModel modeloReservas = crearModelo(
            "ID", "ID editorial", "Editorial", "ID stand", "Creación", "Vencimiento",
            "Liquidación", "Total", "Estado");
    private final DefaultTableModel modeloPagos = crearModelo(
            "ID pago", "ID reserva", "ID editorial", "Editorial", "Importe", "Fecha");
    private final DefaultTableModel modeloPagosCompletos = crearModelo(
            "ID editorial", "Editorial", "Reservado", "Pagado", "Saldo");
    private final DefaultTableModel modeloPagosPendientes = crearModelo(
            "ID editorial", "Editorial", "Reservado", "Pagado", "Saldo");

    private final JTable tablaStands = crearTabla(modeloStands);
    private final JTable tablaEditoriales = crearTabla(modeloEditoriales);
    private final JTable tablaReservas = crearTabla(modeloReservas);
    private final JTable tablaPagos = crearTabla(modeloPagos);
    private final JTable tablaPagosCompletos = crearTabla(modeloPagosCompletos);
    private final JTable tablaPagosPendientes = crearTabla(modeloPagosPendientes);

    private final JTextField standId = new JTextField();
    private final JTextField standAncho = new JTextField();
    private final JTextField standLargo = new JTextField();
    private final JTextField standPrecio = new JTextField();
    private final JTextField editorialId = new JTextField();
    private final JTextField editorialNombre = new JTextField();
    private final JTextField reservaId = new JTextField();
    private final JTextField reservaEditorialId = new JTextField();
    private final JTextField reservaStandId = new JTextField();
    private final JTextField reservaCreacion = new JTextField(LocalDate.now().toString());
    private final JTextField reservaVencimiento = new JTextField();
    private final JTextField reservaLiquidacion = new JTextField();
    private final JTextField reservaTotal = new JTextField();
    private final JTextField reservaEstado = new JTextField("RESERVADA");
    private final JTextField pagoReservaId = new JTextField();
    private final JTextField pagoImporte = new JTextField();
    private final JTextField pagoFecha = new JTextField(LocalDate.now().toString());

    private List<StandRegistro> stands = List.of();
    private List<EditorialRegistro> editoriales = List.of();
    private List<ReservaRegistro> reservas = List.of();
    private ReservaRegistro reservaSeleccionada;
    private StandRegistro standSeleccionado;

    public VentanaFiley(Connection conexion) throws SQLException {
        super("Filey - Administración");
        this.conexion = conexion;
        controlador = new ControladorFiley(conexion);
        configurarVentana();
        actualizarTablas();
    }

    private void configurarVentana() {
        setDefaultCloseOperation(DISPOSE_ON_CLOSE);
        setMinimumSize(new Dimension(900, 600));
        setSize(1120, 760);
        setLocationRelativeTo(null);

        JPanel encabezado = new JPanel(new BorderLayout(8, 0));
        JLabel titulo = new JLabel("Administración de la Feria del Libro", SwingConstants.LEFT);
        titulo.setFont(titulo.getFont().deriveFont(20f));
        titulo.setBorder(BorderFactory.createEmptyBorder(8, 10, 8, 10));
        JButton actualizar = new JButton("Actualizar listas");
        actualizar.addActionListener(evento ->
                ejecutarOperacion("Listas actualizadas.", this::actualizarTablas));
        encabezado.add(titulo, BorderLayout.CENTER);
        encabezado.add(actualizar, BorderLayout.EAST);

        JTabbedPane pestanas = new JTabbedPane();
        pestanas.addTab("Editoriales", crearPanelEditoriales());
        pestanas.addTab("Stands", crearPanelStands());
        pestanas.addTab("Reservas", crearPanelReservas());
        pestanas.addTab("Pagos", crearPanelPagos());
        pestanas.addTab("Estado de pagos", crearPanelEstadoPagos());

        mensajeEstado.setBorder(BorderFactory.createEmptyBorder(5, 10, 5, 10));
        add(encabezado, BorderLayout.NORTH);
        add(pestanas, BorderLayout.CENTER);
        add(mensajeEstado, BorderLayout.SOUTH);
        addWindowListener(new WindowAdapter() {
            @Override
            public void windowClosed(WindowEvent evento) {
                try {
                    conexion.close();
                } catch (SQLException excepcion) {
                    mostrarError(excepcion);
                }
            }
        });
    }

    private JPanel crearPanelEditoriales() {
        JButton crear = new JButton("Crear editorial");
        crear.addActionListener(evento -> ejecutarOperacion("Editorial creada.", () -> {
            controlador.crearEditorial(new EditorialRegistro(
                    entero(editorialId, "ID de editorial"),
                    editorialNombre.getText().strip()));
            limpiarEditorial();
            actualizarTablas();
        }));
        JButton guardar = new JButton("Guardar nombre");
        guardar.addActionListener(evento -> ejecutarOperacion("Editorial actualizada.", () -> {
            controlador.actualizarEditorial(new EditorialRegistro(
                    entero(editorialId, "ID de editorial"),
                    editorialNombre.getText().strip()));
            actualizarTablas();
        }));
        JButton limpiar = new JButton("Limpiar");
        limpiar.addActionListener(evento -> limpiarEditorial());

        tablaEditoriales.getSelectionModel().addListSelectionListener(evento -> {
            if (evento.getValueIsAdjusting()) {
                return;
            }
            int fila = tablaEditoriales.getSelectedRow();
            if (fila >= 0 && fila < editoriales.size()) {
                EditorialRegistro seleccionada = editoriales.get(fila);
                editorialId.setText(Integer.toString(seleccionada.identificadorEditorial()));
                editorialNombre.setText(seleccionada.nombreEditorial());
            }
        });
        return panelConTabla(
                formulario("ID editorial", editorialId, "Nombre", editorialNombre),
                tablaEditoriales, crear, guardar, limpiar);
    }

    private JPanel crearPanelStands() {
        JButton crear = new JButton("Crear stand");
        crear.addActionListener(evento -> ejecutarOperacion("Stand creado.", () -> {
            controlador.crearStand(new StandRegistro(
                    entero(standId, "ID de stand"),
                    decimal(standAncho, "Ancho"),
                    decimal(standLargo, "Largo"),
                    decimal(standPrecio, "Precio por metro cuadrado"),
                    "DISPONIBLE"));
            limpiarStand();
            actualizarTablas();
        }));
        JButton guardar = new JButton("Guardar medidas");
        guardar.addActionListener(evento -> ejecutarOperacion("Stand actualizado.", () -> {
            StandRegistro actual = exigirStandSeleccionado();
            controlador.actualizarStand(new StandRegistro(
                    actual.identificadorStand(),
                    decimal(standAncho, "Ancho"),
                    decimal(standLargo, "Largo"),
                    decimal(standPrecio, "Precio por metro cuadrado"),
                    actual.estado()));
            actualizarTablas();
        }));
        JButton bloquear = new JButton("Bloquear");
        bloquear.addActionListener(evento -> cambiarEstadoStand("BLOQUEADO"));
        JButton desbloquear = new JButton("Desbloquear");
        desbloquear.addActionListener(evento -> cambiarEstadoStand("DISPONIBLE"));
        JButton limpiar = new JButton("Limpiar");
        limpiar.addActionListener(evento -> limpiarStand());

        tablaStands.getSelectionModel().addListSelectionListener(evento -> {
            if (evento.getValueIsAdjusting()) {
                return;
            }
            int fila = tablaStands.getSelectedRow();
            if (fila >= 0 && fila < stands.size()) {
                standSeleccionado = stands.get(fila);
                standId.setText(Integer.toString(standSeleccionado.identificadorStand()));
                standAncho.setText(standSeleccionado.anchoEnMetros().toPlainString());
                standLargo.setText(standSeleccionado.largoEnMetros().toPlainString());
                standPrecio.setText(standSeleccionado.precioPorMetroCuadrado().toPlainString());
                standId.setEditable(false);
            }
        });
        return panelConTabla(
                formulario("ID stand", standId, "Ancho (m)", standAncho,
                        "Largo (m)", standLargo, "Precio/m²", standPrecio),
                tablaStands, crear, guardar, bloquear, desbloquear, limpiar);
    }

    private JPanel crearPanelReservas() {
        reservaEstado.setEditable(false);
        reservaStandId.addActionListener(evento -> completarTotalDesdeStand());
        JButton crear = new JButton("Crear reserva");
        crear.addActionListener(evento -> ejecutarOperacion("Reserva creada.", () -> {
            ReservaRegistro nueva = new ReservaRegistro(
                    entero(reservaId, "ID de reserva"),
                    entero(reservaEditorialId, "ID de editorial"),
                    nombreEditorial(entero(reservaEditorialId, "ID de editorial")),
                    entero(reservaStandId, "ID de stand"),
                    fecha(reservaCreacion, "Fecha de creación"),
                    fecha(reservaVencimiento, "Fecha de vencimiento"),
                    fecha(reservaLiquidacion, "Fecha límite de liquidación"),
                    decimal(reservaTotal, "Total de la reserva"),
                    "RESERVADA");
            controlador.crearReserva(nueva);
            limpiarReserva();
            actualizarTablas();
        }));
        JButton guardar = new JButton("Guardar cambios");
        guardar.addActionListener(evento -> ejecutarOperacion("Reserva actualizada.", () -> {
            ReservaRegistro actual = exigirReservaSeleccionada();
            controlador.actualizarReserva(new ReservaRegistro(
                    actual.identificadorReserva(),
                    actual.identificadorEditorial(),
                    actual.nombreEditorial(),
                    actual.identificadorStand(),
                    actual.fechaCreacion(),
                    fecha(reservaVencimiento, "Fecha de vencimiento"),
                    fecha(reservaLiquidacion, "Fecha límite de liquidación"),
                    decimal(reservaTotal, "Total de la reserva"),
                    actual.estado()));
            actualizarTablas();
        }));
        JButton cancelar = new JButton("Cancelar reserva sin pagos");
        cancelar.addActionListener(evento -> {
            if (reservaSeleccionada == null) {
                mostrarError(new IllegalStateException("Selecciona una reserva de la tabla."));
                return;
            }
            int confirmacion = JOptionPane.showConfirmDialog(this,
                    "Se cancelará la reserva " + reservaSeleccionada.identificadorReserva()
                            + ". Esta acción solo está permitida si no tiene pagos.",
                    "Confirmar cancelación", JOptionPane.YES_NO_OPTION);
            if (confirmacion == JOptionPane.YES_OPTION) {
                ejecutarOperacion("Reserva cancelada.", () -> {
                    controlador.cancelarReserva(reservaSeleccionada.identificadorReserva());
                    limpiarReserva();
                    actualizarTablas();
                });
            }
        });
        JButton limpiar = new JButton("Limpiar");
        limpiar.addActionListener(evento -> limpiarReserva());

        tablaReservas.getSelectionModel().addListSelectionListener(evento -> {
            if (evento.getValueIsAdjusting()) {
                return;
            }
            int fila = tablaReservas.getSelectedRow();
            if (fila >= 0 && fila < reservas.size()) {
                reservaSeleccionada = reservas.get(fila);
                reservaId.setText(Integer.toString(reservaSeleccionada.identificadorReserva()));
                reservaEditorialId.setText(Integer.toString(
                        reservaSeleccionada.identificadorEditorial()));
                reservaStandId.setText(Integer.toString(reservaSeleccionada.identificadorStand()));
                reservaCreacion.setText(reservaSeleccionada.fechaCreacion().toString());
                reservaVencimiento.setText(reservaSeleccionada.fechaVencimiento().toString());
                reservaLiquidacion.setText(
                        reservaSeleccionada.fechaLimiteLiquidacion().toString());
                reservaTotal.setText(reservaSeleccionada.precioTotal().toPlainString());
                reservaEstado.setText(reservaSeleccionada.estado());
                reservaId.setEditable(false);
                reservaEditorialId.setEditable(false);
                reservaStandId.setEditable(false);
                reservaCreacion.setEditable(false);
            }
        });
        return panelConTabla(
                formulario("ID reserva", reservaId, "ID editorial", reservaEditorialId,
                        "ID stand", reservaStandId, "Fecha de creación (AAAA-MM-DD)", reservaCreacion,
                        "Fecha de vencimiento", reservaVencimiento,
                        "Fecha límite de liquidación", reservaLiquidacion,
                        "Total", reservaTotal, "Estado", reservaEstado),
                tablaReservas, crear, guardar, cancelar, limpiar);
    }

    private JPanel crearPanelPagos() {
        JButton registrar = new JButton("Registrar pago");
        registrar.addActionListener(evento -> ejecutarOperacion("Pago registrado.", () -> {
            controlador.registrarPago(
                    entero(pagoReservaId, "ID de reserva"),
                    decimal(pagoImporte, "Importe del pago"),
                    fecha(pagoFecha, "Fecha del pago"));
            pagoImporte.setText("");
            actualizarTablas();
        }));
        JButton limpiar = new JButton("Limpiar");
        limpiar.addActionListener(evento -> {
            pagoReservaId.setText("");
            pagoImporte.setText("");
            pagoFecha.setText(LocalDate.now().toString());
        });
        return panelConTabla(
                formulario("ID reserva", pagoReservaId, "Importe", pagoImporte,
                        "Fecha de pago (AAAA-MM-DD)", pagoFecha),
                tablaPagos, registrar, limpiar);
    }

    private JPanel crearPanelEstadoPagos() {
        JPanel panelCompleto = new JPanel(new BorderLayout());
        panelCompleto.add(new JLabel("Editoriales con pagos completos"), BorderLayout.NORTH);
        panelCompleto.add(new JScrollPane(tablaPagosCompletos), BorderLayout.CENTER);
        JPanel panelPendiente = new JPanel(new BorderLayout());
        panelPendiente.add(new JLabel("Saldo de cada editorial"), BorderLayout.NORTH);
        panelPendiente.add(new JScrollPane(tablaPagosPendientes), BorderLayout.CENTER);
        JSplitPane separador = new JSplitPane(
                JSplitPane.VERTICAL_SPLIT, panelCompleto, panelPendiente);
        separador.setResizeWeight(0.5);
        JPanel panel = new JPanel(new BorderLayout());
        panel.setBorder(BorderFactory.createEmptyBorder(8, 8, 8, 8));
        panel.add(separador, BorderLayout.CENTER);
        return panel;
    }

    private void actualizarTablas() throws SQLException {
        standSeleccionado = null;
        reservaSeleccionada = null;
        stands = controlador.listarStands();
        editoriales = controlador.listarEditoriales();
        reservas = controlador.listarReservas();
        reemplazarFilas(modeloStands, stands, stand -> new Object[]{
                stand.identificadorStand(), stand.anchoEnMetros(), stand.largoEnMetros(),
                stand.precioPorMetroCuadrado(), stand.estado()});
        reemplazarFilas(modeloEditoriales, editoriales, editorial -> new Object[]{
                editorial.identificadorEditorial(), editorial.nombreEditorial()});
        reemplazarFilas(modeloReservas, reservas, reserva -> new Object[]{
                reserva.identificadorReserva(), reserva.identificadorEditorial(),
                reserva.nombreEditorial(), reserva.identificadorStand(), reserva.fechaCreacion(),
                reserva.fechaVencimiento(), reserva.fechaLimiteLiquidacion(),
                reserva.precioTotal(), reserva.estado()});
        reemplazarFilas(modeloPagos, controlador.listarPagos(), pago -> new Object[]{
                pago.identificadorPago(), pago.identificadorReserva(),
                pago.identificadorEditorial(), pago.nombreEditorial(),
                pago.importePago(), pago.fechaPago()});
        reemplazarFilas(modeloPagosCompletos,
                controlador.listarEditorialesConPagosCompletos(), VentanaFiley::filaPagoEditorial);
        reemplazarFilas(modeloPagosPendientes,
                controlador.listarSaldosPorEditorial(), VentanaFiley::filaPagoEditorial);
    }

    private void cambiarEstadoStand(String nuevoEstado) {
        ejecutarOperacion("Estado del stand actualizado.", () -> {
            StandRegistro actual = exigirStandSeleccionado();
            String estadoRequerido = "BLOQUEADO".equals(nuevoEstado)
                    ? "DISPONIBLE" : "BLOQUEADO";
            if (!estadoRequerido.equals(actual.estado())) {
                throw new IllegalStateException("El stand debe estar "
                        + estadoRequerido.toLowerCase() + " para realizar esta acción.");
            }
            controlador.actualizarStand(new StandRegistro(
                    actual.identificadorStand(), actual.anchoEnMetros(), actual.largoEnMetros(),
                    actual.precioPorMetroCuadrado(), nuevoEstado));
            actualizarTablas();
        });
    }

    private void completarTotalDesdeStand() {
        try {
            int identificador = entero(reservaStandId, "ID de stand");
            StandRegistro stand = controlador.buscarStand(identificador).orElseThrow(
                    () -> new IllegalArgumentException("El stand indicado no existe."));
            if ("DISPONIBLE".equals(stand.estado())) {
                BigDecimal total = stand.anchoEnMetros().multiply(stand.largoEnMetros())
                        .multiply(stand.precioPorMetroCuadrado())
                        .setScale(2, RoundingMode.HALF_UP);
                reservaTotal.setText(total.toPlainString());
            }
        } catch (SQLException | IllegalArgumentException error) {
            mostrarError(error);
        }
    }

    private String nombreEditorial(int identificador) throws SQLException {
        return controlador.buscarEditorial(identificador).orElseThrow(
                () -> new IllegalArgumentException("La editorial indicada no existe."))
                .nombreEditorial();
    }

    private JPanel formulario(Object... elementos) {
        JPanel formulario = new JPanel(new GridLayout(0, 4, 8, 6));
        formulario.setBorder(BorderFactory.createEmptyBorder(8, 8, 8, 8));
        for (int indice = 0; indice < elementos.length; indice += 2) {
            formulario.add(new JLabel((String) elementos[indice]));
            formulario.add((JTextField) elementos[indice + 1]);
        }
        return formulario;
    }

    private JPanel panelConTabla(JPanel formulario, JTable tabla, JButton... botones) {
        JPanel panel = new JPanel(new BorderLayout(8, 8));
        JPanel acciones = new JPanel();
        for (JButton boton : botones) {
            acciones.add(boton);
        }
        panel.setBorder(BorderFactory.createEmptyBorder(4, 8, 8, 8));
        panel.add(formulario, BorderLayout.NORTH);
        panel.add(new JScrollPane(tabla), BorderLayout.CENTER);
        panel.add(acciones, BorderLayout.SOUTH);
        return panel;
    }

    private void ejecutarOperacion(String exito, Operacion accion) {
        try {
            accion.ejecutar();
            mensajeEstado.setText(exito);
        } catch (SQLException | IllegalArgumentException | IllegalStateException
                 | DateTimeException excepcion) {
            mostrarError(excepcion);
        }
    }

    private void mostrarError(Exception excepcion) {
        String mensaje = excepcion.getMessage();
        JOptionPane.showMessageDialog(this,
                mensaje == null || mensaje.isBlank() ? excepcion.toString() : mensaje,
                "No se pudo completar la operación", JOptionPane.ERROR_MESSAGE);
        mensajeEstado.setText("Error: " + (mensaje == null ? excepcion.getClass().getSimpleName() : mensaje));
    }

    private void limpiarEditorial() {
        editorialId.setText("");
        editorialNombre.setText("");
        tablaEditoriales.clearSelection();
    }

    private void limpiarStand() {
        standSeleccionado = null;
        standId.setEditable(true);
        standId.setText("");
        standAncho.setText("");
        standLargo.setText("");
        standPrecio.setText("");
        tablaStands.clearSelection();
    }

    private void limpiarReserva() {
        reservaSeleccionada = null;
        reservaId.setEditable(true);
        reservaEditorialId.setEditable(true);
        reservaStandId.setEditable(true);
        reservaCreacion.setEditable(true);
        reservaId.setText("");
        reservaEditorialId.setText("");
        reservaStandId.setText("");
        reservaCreacion.setText(LocalDate.now().toString());
        reservaVencimiento.setText("");
        reservaLiquidacion.setText("");
        reservaTotal.setText("");
        reservaEstado.setText("RESERVADA");
        tablaReservas.clearSelection();
    }

    private StandRegistro exigirStandSeleccionado() {
        if (standSeleccionado == null) {
            throw new IllegalStateException("Selecciona un stand de la tabla.");
        }
        return standSeleccionado;
    }

    private ReservaRegistro exigirReservaSeleccionada() {
        if (reservaSeleccionada == null) {
            throw new IllegalStateException("Selecciona una reserva de la tabla.");
        }
        return reservaSeleccionada;
    }

    private static int entero(JTextField campo, String nombre) {
        try {
            return Integer.parseInt(campo.getText().strip());
        } catch (NumberFormatException excepcion) {
            throw new IllegalArgumentException(nombre + " debe ser un número entero.", excepcion);
        }
    }

    private static BigDecimal decimal(JTextField campo, String nombre) {
        try {
            return new BigDecimal(campo.getText().strip().replace(',', '.'));
        } catch (NumberFormatException excepcion) {
            throw new IllegalArgumentException(nombre + " debe ser un número válido.", excepcion);
        }
    }

    private static LocalDate fecha(JTextField campo, String nombre) {
        try {
            return LocalDate.parse(campo.getText().strip());
        } catch (DateTimeException excepcion) {
            throw new IllegalArgumentException(
                    nombre + " debe tener formato AAAA-MM-DD.", excepcion);
        }
    }

    private static Object[] filaPagoEditorial(EditorialPagoRegistro editorial) {
        return new Object[]{editorial.identificadorEditorial(), editorial.nombreEditorial(),
                editorial.totalReservado(), editorial.totalPagado(), editorial.saldoPendiente()};
    }

    private static DefaultTableModel crearModelo(String... columnas) {
        return new DefaultTableModel(columnas, 0) {
            @Override
            public boolean isCellEditable(int fila, int columna) {
                return false;
            }
        };
    }

    private static JTable crearTabla(DefaultTableModel modelo) {
        JTable tabla = new JTable(modelo);
        tabla.setSelectionMode(ListSelectionModel.SINGLE_SELECTION);
        tabla.setFillsViewportHeight(true);
        return tabla;
    }

    private static <T> void reemplazarFilas(
            DefaultTableModel modelo, List<T> registros, Function<T, Object[]> convertir) {
        modelo.setRowCount(0);
        registros.stream().map(convertir).forEach(modelo::addRow);
    }

    @FunctionalInterface
    private interface Operacion {
        void ejecutar() throws SQLException;
    }
}
