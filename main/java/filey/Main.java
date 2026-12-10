package filey;

import filey.persistencia.ConexionSQLite;
import filey.persistencia.InicializadorSQLite;
import filey.vista.VentanaFiley;
import java.awt.EventQueue;
import java.io.IOException;
import java.sql.Connection;
import java.sql.SQLException;
import javax.swing.JOptionPane;

public final class Main {
    private Main() { }

    public static void main(String[] argumentos) {
        EventQueue.invokeLater(Main::iniciarAplicacion);
    }

    private static void iniciarAplicacion() {
        Connection conexion = null;
        try {
            conexion = ConexionSQLite.abrirConexion();
            InicializadorSQLite.inicializar(conexion);
            new VentanaFiley(conexion).setVisible(true);
        } catch (SQLException | IOException excepcion) {
            if (conexion != null) {
                try {
                    conexion.close();
                } catch (SQLException errorCierre) {
                    excepcion.addSuppressed(errorCierre);
                }
            }
            JOptionPane.showMessageDialog(null,
                    excepcion.getMessage(),
                    "No se pudo iniciar Filey",
                    JOptionPane.ERROR_MESSAGE);
        }
    }
}
