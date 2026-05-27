package proyectosimulacion.dashboard;

import proyectosimulacion.metricas.ReporteSimulacion;
import proyectosimulacion.nucleo.Reloj;
import javax.swing.*;
import java.awt.*;
import java.awt.geom.*;

/**
 * Panel Swing que dibuja gráficas de evolución temporal del sistema
 * usando Graphics2D sin librerías externas de graficación.
 *
 * Visualiza los snapshots del ReporteSimulacion como líneas de tiempo:
 *   - Tamaño de cola por área
 *   - Porcentaje de ocupación de camas
 *   - Número de pacientes en el sistema
 *
 * El usuario selecciona qué métrica visualizar mediante un JComboBox.
 */
public class GraficaTemporalidad extends JPanel {

    // ── Opciones de métricas a graficar ───────────────────────────────────────

    private static final String[] OPCIONES_METRICAS = {
        "Cola Urgencias",
        "Cola Consulta Externa",
        "Cola Hospitalización",
        "Ocupación de Camas (%)",
        "Pacientes en Sistema"
    };

    // ── Colores de las líneas ─────────────────────────────────────────────────

    private static final Color[] COLORES_LINEA = {
        new Color(220, 50,  50),   // Rojo     — Urgencias
        new Color(50,  120, 200),  // Azul     — Consulta Externa
        new Color(50,  160, 80),   // Verde    — Hospitalización
        new Color(180, 100, 200),  // Violeta  — Ocupación camas
        new Color(200, 140, 30)    // Naranja  — Pacientes sistema
    };

    // ── Márgenes del área de dibujo ───────────────────────────────────────────

    private static final int MARGEN_IZQ   = 65;
    private static final int MARGEN_DER   = 20;
    private static final int MARGEN_SUP   = 30;
    private static final int MARGEN_INF   = 50;
    private static final int NUM_DIVISIONES_Y = 8;

    // ── Componentes Swing ─────────────────────────────────────────────────────

    private JComboBox<String> comboMetrica;
    private JCheckBox         chkMostrarTodas;
    private JLabel            lblInfo;
    private AreaGrafica       areaGrafica;

    // ── Datos del reporte ─────────────────────────────────────────────────────

    private ReporteSimulacion reporte;
    private int               metricaSeleccionada;

    // ── Constructor ───────────────────────────────────────────────────────────

    public GraficaTemporalidad() {
        setLayout(new BorderLayout(5, 5));
        setBorder(BorderFactory.createEmptyBorder(8, 8, 8, 8));
        metricaSeleccionada = 0;
        construirUI();
    }

    // ── Construcción de la interfaz ───────────────────────────────────────────

    private void construirUI() {

        // ── Panel de controles (norte) ────────────────────────────────────────
        JPanel panelControles = new JPanel(new FlowLayout(FlowLayout.LEFT, 10, 4));
        panelControles.setBorder(BorderFactory.createTitledBorder("Controles"));

        panelControles.add(new JLabel("Métrica:"));

        comboMetrica = new JComboBox<>(OPCIONES_METRICAS);
        comboMetrica.setFont(new Font("SansSerif", Font.PLAIN, 12));
        comboMetrica.addActionListener(e -> {
            metricaSeleccionada = comboMetrica.getSelectedIndex();
            areaGrafica.repaint();
            actualizarInfoLabel();
        });
        panelControles.add(comboMetrica);

        chkMostrarTodas = new JCheckBox("Mostrar todas las métricas");
        chkMostrarTodas.setFont(new Font("SansSerif", Font.PLAIN, 12));
        chkMostrarTodas.addActionListener(e -> {
            comboMetrica.setEnabled(!chkMostrarTodas.isSelected());
            areaGrafica.repaint();
        });
        panelControles.add(chkMostrarTodas);

        add(panelControles, BorderLayout.NORTH);

        // ── Área de dibujo (centro) ───────────────────────────────────────────
        areaGrafica = new AreaGrafica();
        areaGrafica.setBackground(Color.WHITE);
        areaGrafica.setBorder(BorderFactory.createLineBorder(
            Color.LIGHT_GRAY));
        add(areaGrafica, BorderLayout.CENTER);

        // ── Panel de información (sur) ────────────────────────────────────────
        lblInfo = new JLabel(
            "Sin datos — ejecute una simulación para ver la gráfica.",
            JLabel.CENTER
        );
        lblInfo.setFont(new Font("SansSerif", Font.ITALIC, 11));
        lblInfo.setForeground(Color.GRAY);
        lblInfo.setBorder(BorderFactory.createEmptyBorder(4, 0, 0, 0));
        add(lblInfo, BorderLayout.SOUTH);
    }

    // ── Actualización de datos ────────────────────────────────────────────────

    /**
     * Actualiza la gráfica con los datos del nuevo reporte.
     *
     * @param reporte ReporteSimulacion con los snapshots
     */
    public void actualizarConReporte(ReporteSimulacion reporte) {
        this.reporte = reporte;
        areaGrafica.repaint();
        actualizarInfoLabel();
    }

    /**
     * Actualiza el label de información con estadísticas de la métrica.
     */
    private void actualizarInfoLabel() {
        if (reporte == null || reporte.getNumSnapshots() == 0) {
            lblInfo.setText(
                "Sin datos — ejecute una simulación para ver la gráfica.");
            return;
        }

        double[] datos = obtenerDatos(metricaSeleccionada);
        if (datos == null || datos.length == 0) return;

        double min = datos[0], max = datos[0], suma = 0;
        for (double v : datos) {
            if (v < min) min = v;
            if (v > max) max = v;
            suma += v;
        }
        double media = suma / datos.length;

        lblInfo.setText(String.format(
            "Métrica: %s  |  Min: %.2f  |  Max: %.2f  |  " +
            "Promedio: %.2f  |  Puntos: %d",
            OPCIONES_METRICAS[metricaSeleccionada],
            min, max, media, datos.length
        ));
    }

    // ── Obtención de datos por métrica ────────────────────────────────────────

    /**
     * Retorna el arreglo de valores de la métrica seleccionada.
     *
     * @param indice Índice de la métrica (0-4)
     * @return Arreglo de doubles con los valores de los snapshots
     */
    private double[] obtenerDatos(int indice) {
        if (reporte == null) return null;
        int n = reporte.getNumSnapshots();

        switch (indice) {
            case 0:
                return intADouble(reporte.getSnapColaUrgencias(), n);
            case 1:
                return intADouble(reporte.getSnapColaConsulta(), n);
            case 2:
                return intADouble(reporte.getSnapColaHospitalizacion(), n);
            case 3: {
                double[] raw = reporte.getSnapOcupacionCamas();
                double[] pct = new double[n];
                for (int i = 0; i < n; i++) pct[i] = raw[i] * 100.0;
                return pct;
            }
            case 4:
                return intADouble(reporte.getSnapPacientesEnSistema(), n);
            default:
                return null;
        }
    }

    /** Convierte int[] a double[] tomando solo los primeros n elementos */
    private double[] intADouble(int[] arr, int n) {
        double[] res = new double[n];
        for (int i = 0; i < n && i < arr.length; i++) res[i] = arr[i];
        return res;
    }

    // ── Clase interna: área de dibujo ─────────────────────────────────────────

    /**
     * Componente interno que realiza el renderizado de la gráfica
     * con Graphics2D directamente sobre el canvas de Swing.
     */
    private class AreaGrafica extends JPanel {

        @Override
        protected void paintComponent(Graphics g) {
            super.paintComponent(g);
            Graphics2D g2 = (Graphics2D) g.create();
            g2.setRenderingHint(RenderingHints.KEY_ANTIALIASING,
                RenderingHints.VALUE_ANTIALIAS_ON);
            g2.setRenderingHint(RenderingHints.KEY_TEXT_ANTIALIASING,
                RenderingHints.VALUE_TEXT_ANTIALIAS_ON);

            int ancho   = getWidth();
            int alto    = getHeight();
            int areaW   = ancho - MARGEN_IZQ - MARGEN_DER;
            int areaH   = alto  - MARGEN_SUP  - MARGEN_INF;

            if (areaW <= 0 || areaH <= 0) { g2.dispose(); return; }

            // Fondo del área de dibujo
            g2.setColor(new Color(252, 252, 252));
            g2.fillRect(MARGEN_IZQ, MARGEN_SUP, areaW, areaH);

            if (reporte == null || reporte.getNumSnapshots() < 2) {
                dibujarMensajeSinDatos(g2, ancho, alto);
                g2.dispose();
                return;
            }

            // Dibujar grilla, ejes y datos
            dibujarGrilla(g2, areaW, areaH);
            dibujarEjes(g2, areaW, areaH);

            if (chkMostrarTodas.isSelected()) {
                for (int i = 0; i < OPCIONES_METRICAS.length; i++) {
                    dibujarLinea(g2, i, areaW, areaH);
                }
                dibujarLeyenda(g2, ancho);
            } else {
                dibujarLinea(g2, metricaSeleccionada, areaW, areaH);
            }

            dibujarEtiquetasEjes(g2, areaW, areaH);
            g2.dispose();
        }

        // ── Métodos de dibujo ─────────────────────────────────────────────────

        private void dibujarMensajeSinDatos(Graphics2D g2,
                int ancho, int alto) {
            g2.setColor(Color.GRAY);
            g2.setFont(new Font("SansSerif", Font.ITALIC, 14));
            String msg = "Sin datos disponibles";
            FontMetrics fm = g2.getFontMetrics();
            g2.drawString(msg,
                (ancho - fm.stringWidth(msg)) / 2,
                alto / 2
            );
        }

        private void dibujarGrilla(Graphics2D g2, int areaW, int areaH) {
            g2.setColor(new Color(230, 230, 230));
            g2.setStroke(new BasicStroke(0.5f,
                BasicStroke.CAP_BUTT, BasicStroke.JOIN_MITER,
                10f, new float[]{4f}, 0f));

            for (int i = 0; i <= NUM_DIVISIONES_Y; i++) {
                int y = MARGEN_SUP + (areaH * i / NUM_DIVISIONES_Y);
                g2.drawLine(MARGEN_IZQ, y, MARGEN_IZQ + areaW, y);
            }

            int numDivX = Math.min(10, reporte.getNumSnapshots() - 1);
            for (int i = 0; i <= numDivX; i++) {
                int x = MARGEN_IZQ + (areaW * i / numDivX);
                g2.drawLine(x, MARGEN_SUP, x, MARGEN_SUP + areaH);
            }
        }

        private void dibujarEjes(Graphics2D g2, int areaW, int areaH) {
            g2.setColor(Color.DARK_GRAY);
            g2.setStroke(new BasicStroke(1.5f));

            // Eje Y
            g2.drawLine(MARGEN_IZQ, MARGEN_SUP,
                MARGEN_IZQ, MARGEN_SUP + areaH);
            // Eje X
            g2.drawLine(MARGEN_IZQ, MARGEN_SUP + areaH,
                MARGEN_IZQ + areaW, MARGEN_SUP + areaH);
        }

        private void dibujarLinea(Graphics2D g2, int indiceMetrica,
                int areaW, int areaH) {

            double[] datos = obtenerDatos(indiceMetrica);
            if (datos == null || datos.length < 2) return;

            int n = reporte.getNumSnapshots();

            // Calcular máximo para escala
            double maximo = 1.0;
            for (int i = 0; i < n && i < datos.length; i++) {
                if (datos[i] > maximo) maximo = datos[i];
            }
            // Redondear máximo para escala limpia
            maximo = Math.ceil(maximo * 1.1);

            g2.setColor(COLORES_LINEA[indiceMetrica]);
            g2.setStroke(new BasicStroke(2.0f,
                BasicStroke.CAP_ROUND, BasicStroke.JOIN_ROUND));

            GeneralPath path = new GeneralPath();
            boolean primero = true;

            for (int i = 0; i < n && i < datos.length; i++) {
                double fx = (double) i / (n - 1);
                double fy = datos[i] / maximo;

                int px = MARGEN_IZQ + (int)(fx * areaW);
                int py = MARGEN_SUP + areaH - (int)(fy * areaH);

                if (primero) {
                    path.moveTo(px, py);
                    primero = false;
                } else {
                    path.lineTo(px, py);
                }
            }

            g2.draw(path);

            // Dibujar puntos en los nodos
            g2.setStroke(new BasicStroke(1.0f));
            for (int i = 0; i < n && i < datos.length; i++) {
                double fx = (double) i / (n - 1);
                double fy = datos[i] / maximo;
                int px = MARGEN_IZQ + (int)(fx * areaW);
                int py = MARGEN_SUP + areaH - (int)(fy * areaH);
                g2.fillOval(px - 3, py - 3, 6, 6);
            }
        }

        private void dibujarEtiquetasEjes(Graphics2D g2,
                int areaW, int areaH) {

            g2.setColor(Color.DARK_GRAY);
            g2.setFont(new Font("SansSerif", Font.PLAIN, 10));
            FontMetrics fm = g2.getFontMetrics();

            int n = reporte.getNumSnapshots();
            double[] tiempos = reporte.getSnapTiempos();

            // Etiquetas eje X (tiempo)
            int numDivX = Math.min(6, n - 1);
            for (int i = 0; i <= numDivX; i++) {
                int idxSnap = (n - 1) * i / numDivX;
                int x = MARGEN_IZQ + (areaW * i / numDivX);
                double t = idxSnap < tiempos.length
                    ? tiempos[idxSnap] : 0;

                String etiq = Reloj.formatearTiempo(t);
                g2.drawString(etiq,
                    x - fm.stringWidth(etiq) / 2,
                    MARGEN_SUP + areaH + 18
                );
                // Marca en eje X
                g2.drawLine(x, MARGEN_SUP + areaH,
                    x, MARGEN_SUP + areaH + 4);
            }

            // Obtener datos para calcular escala Y
            double[] datos = obtenerDatos(metricaSeleccionada);
            double maximo = 1.0;
            if (datos != null) {
                for (double v : datos) if (v > maximo) maximo = v;
                maximo = Math.ceil(maximo * 1.1);
            }

            // Etiquetas eje Y
            for (int i = 0; i <= NUM_DIVISIONES_Y; i++) {
                int y = MARGEN_SUP + (areaH * i / NUM_DIVISIONES_Y);
                double valor = maximo * (NUM_DIVISIONES_Y - i)
                    / NUM_DIVISIONES_Y;
                String etiq = String.format("%.1f", valor);
                g2.drawString(etiq,
                    MARGEN_IZQ - fm.stringWidth(etiq) - 5,
                    y + fm.getAscent() / 2
                );
                // Marca en eje Y
                g2.drawLine(MARGEN_IZQ - 3, y, MARGEN_IZQ, y);
            }

            // Título del eje X
            String tituloX = "Tiempo simulado";
            g2.setFont(new Font("SansSerif", Font.BOLD, 11));
            g2.drawString(tituloX,
                MARGEN_IZQ + areaW / 2
                    - g2.getFontMetrics().stringWidth(tituloX) / 2,
                MARGEN_SUP + areaH + 40
            );
        }

        private void dibujarLeyenda(Graphics2D g2, int ancho) {
            int x = MARGEN_IZQ + 10;
            int y = MARGEN_SUP + 10;
            int altoCaja = 16;
            int ancho_caja = 22;
            int espaciado = 20;

            g2.setFont(new Font("SansSerif", Font.PLAIN, 11));
            FontMetrics fm = g2.getFontMetrics();

            for (int i = 0; i < OPCIONES_METRICAS.length; i++) {
                // Caja de color
                g2.setColor(COLORES_LINEA[i]);
                g2.fillRect(x, y + i * espaciado,
                    ancho_caja, altoCaja - 4);
                // Texto
                g2.setColor(Color.DARK_GRAY);
                g2.drawString(OPCIONES_METRICAS[i],
                    x + ancho_caja + 5,
                    y + i * espaciado + altoCaja - 6
                );
            }
        }
    }

    // ── Getter ────────────────────────────────────────────────────────────────

    public ReporteSimulacion getReporte() { return reporte; }
}