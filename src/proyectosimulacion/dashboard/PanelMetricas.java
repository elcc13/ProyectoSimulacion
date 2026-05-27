package proyectosimulacion.dashboard;

import proyectosimulacion.metricas.ReporteSimulacion;
import proyectosimulacion.metricas.IntervaloConfianza;
import javax.swing.*;
import javax.swing.table.DefaultTableModel;
import javax.swing.table.DefaultTableCellRenderer;
import java.awt.*;

/**
 * Panel Swing que muestra todas las métricas de simulación en formato
 * tabular organizado por área hospitalaria.
 *
 * Se actualiza automáticamente al recibir un nuevo ReporteSimulacion
 * mediante el método actualizarConReporte().
 *
 * Estructura visual:
 *   - Tabla superior: métricas por área (urgencias, consulta, hosp.)
 *   - Tabla inferior: intervalos de confianza al 95%
 *   - Panel lateral: métricas globales y botón de exportación
 */
public class PanelMetricas extends JPanel {

    // ── Componentes Swing ─────────────────────────────────────────────────────

    /** Tabla principal de métricas por área */
    private JTable tablaMetricas;
    private DefaultTableModel modeloMetricas;

    /** Tabla de intervalos de confianza */
    private JTable tablaIntervalos;
    private DefaultTableModel modeloIntervalos;

    /** Labels de métricas globales */
    private JLabel lblTotalPacientes;
    private JLabel lblTotalAltas;
    private JLabel lblTotalAbandonos;
    private JLabel lblPorcentajeAbandono;
    private JLabel lblDuracion;
    private JLabel lblEstado;

    /** Área de texto para resumen ejecutivo */
    private JTextArea areaResumen;

    /** Referencia al exportador de reportes */
    private ExportadorReportes exportador;

    /** Último reporte recibido */
    private ReporteSimulacion ultimoReporte;

    // ── Constructor ───────────────────────────────────────────────────────────

    /**
     * Constructor principal.
     *
     * @param exportador Exportador para guardar reportes a disco
     */
    public PanelMetricas(ExportadorReportes exportador) {
        this.exportador = exportador;
        setLayout(new BorderLayout(8, 8));
        setBorder(BorderFactory.createEmptyBorder(10, 10, 10, 10));
        construirUI();
    }

    // ── Construcción de la interfaz ───────────────────────────────────────────

    /**
     * Construye todos los componentes del panel.
     */
    private void construirUI() {

        // ── Panel norte: estado y métricas globales ───────────────────────────
        JPanel panelNorte = new JPanel(new BorderLayout(5, 5));

        // Etiqueta de estado
        lblEstado = new JLabel("Sin simulación ejecutada", JLabel.CENTER);
        lblEstado.setFont(new Font("SansSerif", Font.BOLD, 13));
        lblEstado.setForeground(Color.GRAY);
        lblEstado.setBorder(BorderFactory.createEmptyBorder(4, 0, 4, 0));
        panelNorte.add(lblEstado, BorderLayout.NORTH);

        // Panel de métricas globales
        JPanel panelGlobal = new JPanel(new GridLayout(1, 5, 10, 0));
        panelGlobal.setBorder(BorderFactory.createTitledBorder(
            "Resumen Global"));

        lblTotalPacientes    = crearLabelMetrica("Pacientes", "—");
        lblTotalAltas        = crearLabelMetrica("Altas", "—");
        lblTotalAbandonos    = crearLabelMetrica("Abandonos", "—");
        lblPorcentajeAbandono = crearLabelMetrica("% Abandono", "—");
        lblDuracion          = crearLabelMetrica("Duración", "—");

        panelGlobal.add(lblTotalPacientes);
        panelGlobal.add(lblTotalAltas);
        panelGlobal.add(lblTotalAbandonos);
        panelGlobal.add(lblPorcentajeAbandono);
        panelGlobal.add(lblDuracion);

        panelNorte.add(panelGlobal, BorderLayout.CENTER);
        add(panelNorte, BorderLayout.NORTH);

        // ── Panel central: tablas ─────────────────────────────────────────────
        JSplitPane splitCentral = new JSplitPane(
            JSplitPane.VERTICAL_SPLIT,
            construirPanelTablaMetricas(),
            construirPanelTablaIntervalos()
        );
        splitCentral.setResizeWeight(0.6);
        splitCentral.setDividerSize(5);
        add(splitCentral, BorderLayout.CENTER);

        // ── Panel sur: resumen y botones ──────────────────────────────────────
        add(construirPanelSur(), BorderLayout.SOUTH);
    }

    /**
     * Construye el panel con la tabla principal de métricas.
     */
    private JPanel construirPanelTablaMetricas() {
        JPanel panel = new JPanel(new BorderLayout());
        panel.setBorder(BorderFactory.createTitledBorder("Métricas por Área"));

        String[] columnas = {
            "Métrica",
            "Urgencias",
            "Consulta Externa",
            "Hospitalización"
        };

        modeloMetricas = new DefaultTableModel(columnas, 0) {
            @Override
            public boolean isCellEditable(int row, int col) {
                return false;
            }
        };

        tablaMetricas = new JTable(modeloMetricas);
        tablaMetricas.setRowHeight(22);
        tablaMetricas.setFont(new Font("Monospaced", Font.PLAIN, 12));
        tablaMetricas.getTableHeader().setFont(
            new Font("SansSerif", Font.BOLD, 12));
        tablaMetricas.setSelectionBackground(new Color(184, 207, 229));
        tablaMetricas.setGridColor(Color.LIGHT_GRAY);

        // Alinear columnas numéricas al centro
        DefaultTableCellRenderer centradorCeldas =
            new DefaultTableCellRenderer();
        centradorCeldas.setHorizontalAlignment(JLabel.CENTER);
        for (int i = 1; i < columnas.length; i++) {
            tablaMetricas.getColumnModel().getColumn(i)
                .setCellRenderer(centradorCeldas);
        }
        tablaMetricas.getColumnModel().getColumn(0).setPreferredWidth(200);

        panel.add(new JScrollPane(tablaMetricas), BorderLayout.CENTER);
        return panel;
    }

    /**
     * Construye el panel con la tabla de intervalos de confianza.
     */
    private JPanel construirPanelTablaIntervalos() {
        JPanel panel = new JPanel(new BorderLayout());
        panel.setBorder(BorderFactory.createTitledBorder(
            "Intervalos de Confianza (95%)"));

        String[] columnas = {
            "Métrica", "Media", "Desv. Std.",
            "Límite Inferior", "Límite Superior",
            "n", "CV (%)"
        };

        modeloIntervalos = new DefaultTableModel(columnas, 0) {
            @Override
            public boolean isCellEditable(int row, int col) {
                return false;
            }
        };

        tablaIntervalos = new JTable(modeloIntervalos);
        tablaIntervalos.setRowHeight(22);
        tablaIntervalos.setFont(new Font("Monospaced", Font.PLAIN, 12));
        tablaIntervalos.getTableHeader().setFont(
            new Font("SansSerif", Font.BOLD, 12));
        tablaIntervalos.setGridColor(Color.LIGHT_GRAY);

        DefaultTableCellRenderer centradorCeldas =
            new DefaultTableCellRenderer();
        centradorCeldas.setHorizontalAlignment(JLabel.CENTER);
        for (int i = 1; i < columnas.length; i++) {
            tablaIntervalos.getColumnModel().getColumn(i)
                .setCellRenderer(centradorCeldas);
        }

        panel.add(new JScrollPane(tablaIntervalos), BorderLayout.CENTER);
        return panel;
    }

    /**
     * Construye el panel sur con el resumen de texto y botones.
     */
    private JPanel construirPanelSur() {
        JPanel panel = new JPanel(new BorderLayout(5, 5));
        panel.setBorder(BorderFactory.createTitledBorder(
            "Resumen Ejecutivo"));
        panel.setPreferredSize(new Dimension(0, 150));

        areaResumen = new JTextArea();
        areaResumen.setFont(new Font("Monospaced", Font.PLAIN, 11));
        areaResumen.setEditable(false);
        areaResumen.setBackground(new Color(245, 245, 245));
        areaResumen.setText("Los resultados aparecerán aquí al " +
            "finalizar la simulación.");

        JScrollPane scrollResumen = new JScrollPane(areaResumen);
        panel.add(scrollResumen, BorderLayout.CENTER);

        // Botones
        JPanel panelBotones = new JPanel(new FlowLayout(FlowLayout.RIGHT, 5, 0));

        JButton btnExportar = new JButton("Exportar Reporte");
        btnExportar.setFont(new Font("SansSerif", Font.PLAIN, 12));
        btnExportar.addActionListener(e -> exportarReporte());

        JButton btnLimpiar = new JButton("Limpiar");
        btnLimpiar.setFont(new Font("SansSerif", Font.PLAIN, 12));
        btnLimpiar.addActionListener(e -> limpiar());

        panelBotones.add(btnLimpiar);
        panelBotones.add(btnExportar);
        panel.add(panelBotones, BorderLayout.SOUTH);

        return panel;
    }

    // ── Actualización de datos ────────────────────────────────────────────────

    /**
     * Actualiza el panel con los datos de un nuevo reporte.
     * Se llama desde PanelPrincipal al terminar cada corrida.
     *
     * @param reporte ReporteSimulacion con los resultados
     */
    public void actualizarConReporte(ReporteSimulacion reporte) {
        if (reporte == null) return;
        this.ultimoReporte = reporte;

        actualizarLabelsGlobales(reporte);
        actualizarTablaMetricas(reporte);
        actualizarTablaIntervalos(reporte);
        actualizarResumen(reporte);

        lblEstado.setText("Simulación completada — " +
            reporte.getTotalPacientes() + " pacientes procesados");
        lblEstado.setForeground(new Color(0, 128, 0));
    }

    /**
     * Actualiza los labels de métricas globales.
     */
    private void actualizarLabelsGlobales(ReporteSimulacion r) {
        lblTotalPacientes.setText("<html><center><b>" +
            r.getTotalPacientes() + "</b><br/>Pacientes</center></html>");
        lblTotalAltas.setText("<html><center><b>" +
            r.getTotalAltas() + "</b><br/>Altas</center></html>");
        lblTotalAbandonos.setText("<html><center><b>" +
            r.getTotalAbandonos() + "</b><br/>Abandonos</center></html>");
        lblPorcentajeAbandono.setText("<html><center><b>" +
            String.format("%.1f%%", r.getPorcentajeAbandono() * 100) +
            "</b><br/>% Abandono</center></html>");
        lblDuracion.setText("<html><center><b>" +
            String.format("%.0f min", r.getDuracionSimulacion()) +
            "</b><br/>Duración</center></html>");
    }

    /**
     * Puebla la tabla de métricas por área con los datos del reporte.
     */
    private void actualizarTablaMetricas(ReporteSimulacion r) {
        modeloMetricas.setRowCount(0);

        agregarFila("Llegadas",
            r.getLlegadasUrgencias(),
            r.getLlegadasConsulta(),
            r.getLlegadasHospitalizacion());

        agregarFila("Atendidos / Altas",
            r.getAtendidosUrgencias(),
            r.getAtendidosConsulta(),
            r.getAltasHospitalizacion());

        agregarFila("Abandonos / Citas perdidas",
            r.getAbandonosUrgencias(),
            r.getCitasPerdidas(),
            0);

        agregarFilaDouble("Espera promedio (min)",
            r.getEsperaPromedioUrgencias(),
            r.getEsperaPromedioConsulta(),
            0.0);

        agregarFilaDouble("Cola promedio",
            r.getTamanioPromedioColaUrgencias(),
            0.0, 0.0);

        agregarFilaDouble("Estancia promedio (min)",
            0.0, 0.0,
            r.getEstanciaPromedioHospitalizacion());

        agregarFilaDouble("Ocupación camas (%)",
            0.0, 0.0,
            r.getOcupacionHospitalaria() * 100);

        agregarFilaDouble("P(saturación) (%)",
            r.getProbSaturacionUrgencias() * 100,
            0.0, 0.0);

        agregarFilaDouble("% Citas perdidas",
            0.0,
            r.getPorcentajeCitasPerdidas() * 100,
            0.0);
    }

    /**
     * Puebla la tabla de intervalos de confianza.
     */
    private void actualizarTablaIntervalos(ReporteSimulacion r) {
        modeloIntervalos.setRowCount(0);

        agregarFilaIC(r.getIcEsperaUrgencias());
        agregarFilaIC(r.getIcEsperaConsulta());
        agregarFilaIC(r.getIcEstanciaHosp());
        agregarFilaIC(r.getIcTiempoEnSistema());
    }

    /**
     * Actualiza el área de texto con el resumen ejecutivo.
     */
    private void actualizarResumen(ReporteSimulacion r) {
        areaResumen.setText(r.generarResumenEjecutivo());
        areaResumen.setCaretPosition(0);
    }

    // ── Helpers de filas ──────────────────────────────────────────────────────

    private void agregarFila(String metrica, int v1, int v2, int v3) {
        modeloMetricas.addRow(new Object[]{
            metrica,
            v1 > 0 ? String.valueOf(v1) : "—",
            v2 > 0 ? String.valueOf(v2) : "—",
            v3 > 0 ? String.valueOf(v3) : "—"
        });
    }

    private void agregarFilaDouble(String metrica,
            double v1, double v2, double v3) {
        modeloMetricas.addRow(new Object[]{
            metrica,
            v1 > 0 ? String.format("%.2f", v1) : "—",
            v2 > 0 ? String.format("%.2f", v2) : "—",
            v3 > 0 ? String.format("%.2f", v3) : "—"
        });
    }

    private void agregarFilaIC(IntervaloConfianza ic) {
        if (ic == null) return;
        modeloIntervalos.addRow(new Object[]{
            ic.getNombreMetrica(),
            String.format("%.3f", ic.getMedia()),
            String.format("%.3f", ic.getDesviacionEstandar()),
            String.format("%.3f", ic.getLimiteInferior()),
            String.format("%.3f", ic.getLimiteSuperior()),
            ic.getN(),
            String.format("%.1f", ic.getCoeficienteVariacion())
        });
    }

    // ── Acciones de botones ───────────────────────────────────────────────────

    /**
     * Exporta el último reporte a un archivo de texto.
     */
    private void exportarReporte() {
        if (ultimoReporte == null) {
            JOptionPane.showMessageDialog(this,
                "No hay reporte disponible para exportar.",
                "Sin datos", JOptionPane.WARNING_MESSAGE);
            return;
        }

        JFileChooser selector = new JFileChooser();
        selector.setDialogTitle("Guardar reporte");
        selector.setSelectedFile(
            new java.io.File("reporte_simulacion.txt"));

        if (selector.showSaveDialog(this) ==
                JFileChooser.APPROVE_OPTION) {
            String ruta = selector.getSelectedFile()
                .getAbsolutePath().replace(".txt", "");
            exportador.setDirectorioSalida(
                selector.getSelectedFile().getParent());
            boolean ok = exportador.exportarReporte(
                ultimoReporte,
                selector.getSelectedFile().getName()
                    .replace(".txt", "")
            );
            JOptionPane.showMessageDialog(this,
                ok ? "Reporte exportado correctamente."
                   : "Error al exportar el reporte.",
                ok ? "Éxito" : "Error",
                ok ? JOptionPane.INFORMATION_MESSAGE
                   : JOptionPane.ERROR_MESSAGE);
        }
    }

    /**
     * Limpia las tablas y labels del panel.
     */
    public void limpiar() {
        modeloMetricas.setRowCount(0);
        modeloIntervalos.setRowCount(0);
        areaResumen.setText("Los resultados aparecerán aquí al " +
            "finalizar la simulación.");
        lblEstado.setText("Sin simulación ejecutada");
        lblEstado.setForeground(Color.GRAY);
        lblTotalPacientes.setText("<html><center><b>—</b><br/>" +
            "Pacientes</center></html>");
        lblTotalAltas.setText("<html><center><b>—</b><br/>" +
            "Altas</center></html>");
        lblTotalAbandonos.setText("<html><center><b>—</b><br/>" +
            "Abandonos</center></html>");
        lblPorcentajeAbandono.setText("<html><center><b>—</b><br/>" +
            "% Abandono</center></html>");
        lblDuracion.setText("<html><center><b>—</b><br/>" +
            "Duración</center></html>");
        ultimoReporte = null;
    }

    // ── Helper de labels ──────────────────────────────────────────────────────

    /**
     * Crea un JLabel con formato de métrica para el panel global.
     */
    private JLabel crearLabelMetrica(String titulo, String valor) {
        JLabel lbl = new JLabel(
            "<html><center><b>" + valor + "</b><br/>" +
            titulo + "</center></html>",
            JLabel.CENTER
        );
        lbl.setFont(new Font("SansSerif", Font.PLAIN, 13));
        lbl.setBorder(BorderFactory.createCompoundBorder(
            BorderFactory.createLineBorder(Color.LIGHT_GRAY),
            BorderFactory.createEmptyBorder(6, 4, 6, 4)
        ));
        return lbl;
    }

    // ── Getter ────────────────────────────────────────────────────────────────

    public ReporteSimulacion getUltimoReporte() { return ultimoReporte; }
}