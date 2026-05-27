package proyectosimulacion.dashboard;

import proyectosimulacion.configuracion.CargadorEscenario;
import proyectosimulacion.configuracion.ConfiguracionSimulacion;
import proyectosimulacion.metricas.ReporteSimulacion;
import proyectosimulacion.nucleo.MotorSimulacion;
import proyectosimulacion.nucleo.Reloj;
import javax.swing.*;
import javax.swing.border.TitledBorder;
import java.awt.*;
import java.awt.event.*;

/**
 * Ventana principal de la aplicación de simulación hospitalaria.
 *
 * Organiza todos los paneles en un JTabbedPane con cuatro pestañas:
 *   1. Configuración  — parámetros del simulador
 *   2. Simulación     — ejecución y control
 *   3. Métricas       — tablas de resultados
 *   4. Gráficas       — evolución temporal
 *
 * También contiene el método main() que arranca la aplicación.
 *
 */
public class PanelPrincipal extends JFrame {

    // ── Componentes principales ───────────────────────────────────────────────

    private JTabbedPane pestanas;

    // ── Pestaña Configuración ─────────────────────────────────────────────────

    private JTextField txtDuracion;
    private JTextField txtPeriodoRecoleccion;
    private JTextField txtSemilla;
    private JTextField txtNumeroCorridas;
    private JTextField txtLambdaUrgencias;
    private JTextField txtMedicosUrgencias;
    private JTextField txtCapacidadEsperaUrgencias;
    private JTextField txtMediaTriageUrgencias;
    private JTextField txtMediaConsultaUrgencias;
    private JTextField txtCitasPorDia;
    private JTextField txtMedicosConsulta;
    private JTextField txtSigmaPerturbacion;
    private JTextField txtUmbralRetraso;
    private JTextField txtTotalCamas;
    private JTextField txtMedicosHospitalizacion;
    private JTextField txtMediaEstancia;
    private JTextField txtProbHospitalizacion;
    private JTextField txtProbObservacion;
    private JComboBox<String> comboEscenario;

    // ── Pestaña Simulación ────────────────────────────────────────────────────

    private JButton btnIniciar;
    private JButton btnDetener;
    private JButton btnReiniciar;
    private JProgressBar barraProgreso;
    private JTextArea    areaLog;
    private JLabel       lblEstadoSimulacion;
    private JLabel       lblCorridaActual;
    private JLabel       lblTiempoTranscurrido;

    // ── Paneles de visualización ──────────────────────────────────────────────

    private PanelMetricas       panelMetricas;
    private GraficaTemporalidad graficaTemporalidad;
    private ExportadorReportes  exportador;

    // ── Motor y configuración ─────────────────────────────────────────────────

    private MotorSimulacion     motor;
    private ConfiguracionSimulacion configuracion;
    private SwingWorker<Void, String> trabajoSimulacion;

    // ── Constructor ───────────────────────────────────────────────────────────

    public PanelPrincipal() {
        super("Simulador Hospitalario — Proyectosimulacion");
        exportador    = new ExportadorReportes(".");
        configuracion = new ConfiguracionSimulacion();
        inicializarVentana();
        construirUI();
        cargarValoresDefecto();
    }

    // ── Inicialización de la ventana ──────────────────────────────────────────

    private void inicializarVentana() {
        setDefaultCloseOperation(JFrame.EXIT_ON_CLOSE);
        setSize(1100, 750);
        setMinimumSize(new Dimension(900, 600));
        setLocationRelativeTo(null);
        try {
            UIManager.setLookAndFeel(
                UIManager.getSystemLookAndFeelClassName());
        } catch (Exception ignored) {}
    }

    // ── Construcción de la UI ─────────────────────────────────────────────────

    private void construirUI() {
        setJMenuBar(construirMenuBar());

        pestanas = new JTabbedPane(JTabbedPane.TOP);
        pestanas.setFont(new Font("SansSerif", Font.BOLD, 12));

        pestanas.addTab("⚙ Configuración", construirPestanaConfiguracion());
        pestanas.addTab("▶ Simulación",     construirPestanaSimulacion());
        pestanas.addTab("📊 Métricas",      construirPestanaMetricas());
        pestanas.addTab("📈 Gráficas",      construirPestanaGraficas());

        add(pestanas, BorderLayout.CENTER);
        add(construirBarraEstado(), BorderLayout.SOUTH);
    }

    // ── Barra de menú ─────────────────────────────────────────────────────────

    private JMenuBar construirMenuBar() {
        JMenuBar menuBar = new JMenuBar();

        // Menú Archivo
        JMenu menuArchivo = new JMenu("Archivo");
        JMenuItem itemExportar = new JMenuItem("Exportar último reporte");
        itemExportar.addActionListener(e -> {
            if (panelMetricas.getUltimoReporte() != null) {
                exportador.exportarReporte(
                    panelMetricas.getUltimoReporte(),
                    "reporte_" + System.currentTimeMillis());
            } else {
                mostrarAviso("Sin reporte disponible.");
            }
        });
        JMenuItem itemSalir = new JMenuItem("Salir");
        itemSalir.addActionListener(e -> System.exit(0));
        menuArchivo.add(itemExportar);
        menuArchivo.addSeparator();
        menuArchivo.add(itemSalir);

        // Menú Escenarios
        JMenu menuEscenarios = new JMenu("Escenarios");
        String[] nombresEsc = {
            "Base", "Alta Demanda", "Baja Capacidad", "Óptimo"
          
        };
        ConfiguracionSimulacion[] configs = {
            CargadorEscenario.escenarioBase(),
            CargadorEscenario.escenarioAltaDemanda(),
            CargadorEscenario.escenarioBajaCapacidad(),
            CargadorEscenario.escenarioOptimo(),
            CargadorEscenario.escenarioSemanal(),
            CargadorEscenario.escenarioMensual(),
            CargadorEscenario.escenarioAnual()
        };
        for (int i = 0; i < nombresEsc.length; i++) {
            final ConfiguracionSimulacion cfg = configs[i];
            JMenuItem item = new JMenuItem(nombresEsc[i]);
            item.addActionListener(e -> {
                configuracion = cfg;
                cargarConfiguracionEnUI(cfg);
                mostrarInfo("Escenario cargado correctamente.");
            });
            menuEscenarios.add(item);
        }

        // Menú Ayuda
        JMenu menuAyuda = new JMenu("Ayuda");
        JMenuItem itemAcerca = new JMenuItem("Acerca de");
        itemAcerca.addActionListener(e ->
            JOptionPane.showMessageDialog(this,
                "Simulador Hospitalario DES\n" +
                "Proyectosimulacion — v1.0\n\n" +
                "Simulación de eventos discretos para\n" +
                "modelado de áreas hospitalarias.",
                "Acerca de", JOptionPane.INFORMATION_MESSAGE)
        );
        menuAyuda.add(itemAcerca);

        menuBar.add(menuArchivo);
        menuBar.add(menuEscenarios);
        menuBar.add(menuAyuda);
        return menuBar;
    }

    // ── Pestaña: Configuración ────────────────────────────────────────────────

    private JPanel construirPestanaConfiguracion() {
        JPanel panel = new JPanel(new BorderLayout(8, 8));
        panel.setBorder(BorderFactory.createEmptyBorder(10, 10, 10, 10));

        JPanel panelCentral = new JPanel(new GridLayout(1, 3, 10, 0));

        panelCentral.add(construirPanelConfigGlobal());
        panelCentral.add(construirPanelConfigUrgencias());
        panelCentral.add(construirPanelConfigHospital());

        panel.add(panelCentral, BorderLayout.CENTER);
        panel.add(construirPanelBotonesConfig(), BorderLayout.SOUTH);
        return panel;
    }

    private JPanel construirPanelConfigGlobal() {
        JPanel p = new JPanel(new GridLayout(0, 2, 5, 6));
        p.setBorder(new TitledBorder("Parámetros Globales"));

        comboEscenario = new JComboBox<>(new String[]{
            "Base", "Alta Demanda", "Baja Capacidad",
            "Óptimo"
        });

        p.add(new JLabel("Escenario:"));        p.add(comboEscenario);
        txtDuracion = addCampo(p,
            "Duración (min):", "10080");
        txtPeriodoRecoleccion = addCampo(p,
            "Periodo recolección (min):", "1440");
        txtSemilla = addCampo(p,
            "Semilla:", "12345");
        txtNumeroCorridas = addCampo(p,
            "Nro. corridas:", "10");
        txtProbHospitalizacion = addCampo(p,
            "P(Hospitalización):", "0.20");
        txtProbObservacion = addCampo(p,
            "P(Observación):", "0.40");
        return p;
    }

    private JPanel construirPanelConfigUrgencias() {
        JPanel p = new JPanel(new GridLayout(0, 2, 5, 6));
        p.setBorder(new TitledBorder("Urgencias / Consulta"));

        txtLambdaUrgencias = addCampo(p,
            "Lambda urgencias:", "0.067");
        txtMedicosUrgencias = addCampo(p,
            "Médicos urgencias:", "3");
        txtCapacidadEsperaUrgencias = addCampo(p,
            "Cap. sala espera:", "20");
        txtMediaTriageUrgencias = addCampo(p,
            "Media triage (min):", "10");
        txtMediaConsultaUrgencias = addCampo(p,
            "Media consulta urg. (min):", "20");
        txtCitasPorDia = addCampo(p,
            "Citas por día:", "20");
        txtMedicosConsulta = addCampo(p,
            "Médicos consulta:", "2");
        txtSigmaPerturbacion = addCampo(p,
            "Sigma perturbación (min):", "10");
        txtUmbralRetraso = addCampo(p,
            "Umbral retraso (min):", "10");
        return p;
    }

    private JPanel construirPanelConfigHospital() {
        JPanel p = new JPanel(new GridLayout(0, 2, 5, 6));
        p.setBorder(new TitledBorder("Hospitalización"));

        txtTotalCamas = addCampo(p,
            "Total camas:", "30");
        txtMedicosHospitalizacion = addCampo(p,
            "Médicos hospitalización:", "4");
        txtMediaEstancia = addCampo(p,
            "Media estancia (min):", "4320");
        return p;
    }

    private JPanel construirPanelBotonesConfig() {
        JPanel p = new JPanel(new FlowLayout(FlowLayout.RIGHT, 8, 4));

        JButton btnAplicar = new JButton("Aplicar configuración");
        btnAplicar.setFont(new Font("SansSerif", Font.BOLD, 12));
        btnAplicar.addActionListener(e -> aplicarConfiguracion());

        JButton btnRestaurar = new JButton("Restaurar defaults");
        btnRestaurar.setFont(new Font("SansSerif", Font.PLAIN, 12));
        btnRestaurar.addActionListener(e -> {
            configuracion = new ConfiguracionSimulacion();
            cargarValoresDefecto();
            mostrarInfo("Valores restaurados.");
        });

        p.add(btnRestaurar);
        p.add(btnAplicar);
        return p;
    }

    // ── Pestaña: Simulación ───────────────────────────────────────────────────

    private JPanel construirPestanaSimulacion() {
        JPanel panel = new JPanel(new BorderLayout(8, 8));
        panel.setBorder(BorderFactory.createEmptyBorder(10, 10, 10, 10));

        // Panel de control
        JPanel panelControl = new JPanel(new GridBagLayout());
        panelControl.setBorder(new TitledBorder("Control"));
        GridBagConstraints gbc = new GridBagConstraints();
        gbc.insets = new Insets(5, 8, 5, 8);
        gbc.fill   = GridBagConstraints.HORIZONTAL;

        btnIniciar   = new JButton("▶ Iniciar Simulación");
        btnDetener   = new JButton("■ Detener");
        btnReiniciar = new JButton("↺ Reiniciar");

        btnIniciar.setFont(new Font("SansSerif", Font.BOLD, 13));
        btnDetener.setFont(new Font("SansSerif", Font.PLAIN, 12));
        btnReiniciar.setFont(new Font("SansSerif", Font.PLAIN, 12));

        btnDetener.setEnabled(false);
        btnReiniciar.setEnabled(false);

        btnIniciar.addActionListener(e -> iniciarSimulacion());
        btnDetener.addActionListener(e -> detenerSimulacion());
        btnReiniciar.addActionListener(e -> reiniciarSimulacion());

        gbc.gridx = 0; gbc.gridy = 0; panelControl.add(btnIniciar, gbc);
        gbc.gridx = 1;               panelControl.add(btnDetener, gbc);
        gbc.gridx = 2;               panelControl.add(btnReiniciar, gbc);

        // Labels de estado
        lblEstadoSimulacion  = new JLabel("Estado: Listo");
        lblCorridaActual     = new JLabel("Corrida: 0 / 0");
        lblTiempoTranscurrido = new JLabel("Tiempo sim.: 0 min");

        lblEstadoSimulacion.setFont(new Font("SansSerif", Font.BOLD, 12));
        lblCorridaActual.setFont(new Font("SansSerif", Font.PLAIN, 12));
        lblTiempoTranscurrido.setFont(new Font("SansSerif", Font.PLAIN, 12));

        gbc.gridx = 0; gbc.gridy = 1; gbc.gridwidth = 3;
        panelControl.add(lblEstadoSimulacion, gbc);
        gbc.gridy = 2; panelControl.add(lblCorridaActual, gbc);
        gbc.gridy = 3; panelControl.add(lblTiempoTranscurrido, gbc);

        // Barra de progreso
        barraProgreso = new JProgressBar(0, 100);
        barraProgreso.setStringPainted(true);
        barraProgreso.setString("Sin simulación");
        barraProgreso.setFont(new Font("SansSerif", Font.PLAIN, 11));
        gbc.gridy = 4;
        panelControl.add(barraProgreso, gbc);

        panel.add(panelControl, BorderLayout.NORTH);

        // Área de log
        areaLog = new JTextArea();
        areaLog.setFont(new Font("Monospaced", Font.PLAIN, 11));
        areaLog.setEditable(false);
        areaLog.setBackground(new Color(20, 20, 20));
        areaLog.setForeground(new Color(180, 255, 180));
        areaLog.setCaretColor(Color.GREEN);

        JScrollPane scrollLog = new JScrollPane(areaLog);
        scrollLog.setBorder(new TitledBorder("Log de simulación"));
        panel.add(scrollLog, BorderLayout.CENTER);

        return panel;
    }

    // ── Pestaña: Métricas ─────────────────────────────────────────────────────

    private JPanel construirPestanaMetricas() {
        panelMetricas = new PanelMetricas(exportador);
        JPanel wrapper = new JPanel(new BorderLayout());
        wrapper.add(panelMetricas, BorderLayout.CENTER);
        return wrapper;
    }

    // ── Pestaña: Gráficas ─────────────────────────────────────────────────────

    private JPanel construirPestanaGraficas() {
        graficaTemporalidad = new GraficaTemporalidad();
        JPanel wrapper = new JPanel(new BorderLayout());
        wrapper.add(graficaTemporalidad, BorderLayout.CENTER);
        return wrapper;
    }

    // ── Barra de estado ───────────────────────────────────────────────────────

    private JPanel construirBarraEstado() {
        JPanel barra = new JPanel(new FlowLayout(FlowLayout.LEFT, 10, 2));
        barra.setBorder(BorderFactory.createMatteBorder(
            1, 0, 0, 0, Color.LIGHT_GRAY));
        barra.setBackground(new Color(245, 245, 245));

        lblEstadoSimulacion = new JLabel("Listo para simular");
        lblEstadoSimulacion.setFont(new Font("SansSerif", Font.PLAIN, 11));
        barra.add(lblEstadoSimulacion);

        return barra;
    }

    // ── Lógica de simulación ──────────────────────────────────────────────────

    /**
     * Inicia la simulación en un hilo de fondo con SwingWorker
     * para no bloquear la interfaz gráfica.
     */
    private void iniciarSimulacion() {
        if (!aplicarConfiguracion()) return;

        btnIniciar.setEnabled(false);
        btnDetener.setEnabled(true);
        btnReiniciar.setEnabled(false);
        barraProgreso.setValue(0);
        barraProgreso.setString("Inicializando...");
        areaLog.setText("");

        int totalCorridas = configuracion.getNumeroCorridas();
        ReporteSimulacion[] reportes = new ReporteSimulacion[totalCorridas];

        trabajoSimulacion = new SwingWorker<Void, String>() {

            @Override
            protected Void doInBackground() throws Exception {
                for (int i = 0; i < totalCorridas; i++) {
                    if (isCancelled()) break;

                    publish("▶ Corrida " + (i + 1) + " de "
                        + totalCorridas + "...");

                    // Crear y ejecutar motor
                    ConfiguracionSimulacion cfgCorrida =
                        new ConfiguracionSimulacion();
                    copiarConfiguracion(configuracion, cfgCorrida);
                    cfgCorrida.setSemilla(
                        configuracion.getSemilla() + i * 1000L);

                    MotorSimulacion motorLocal =
                        new MotorSimulacion(cfgCorrida);
                    motorLocal.inicializar();
                    ReporteSimulacion reporte =
                        motorLocal.ejecutar().construirReporte();
                    reportes[i] = reporte;

                    // Actualizar progreso
                    int progreso = (int)((i + 1) * 100.0 / totalCorridas);
                    setProgress(progreso);

                    publish(String.format(
                        "   Corrida %d: %d pacientes, %.1f%% ocupación",
                        i + 1,
                        reporte.getTotalPacientes(),
                        reporte.getOcupacionHospitalaria() * 100
                    ));
                }
                return null;
            }

            @Override
            protected void process(java.util.List<String> chunks) {
                for (String msg : chunks) {
                    areaLog.append(msg + "\n");
                    areaLog.setCaretPosition(
                        areaLog.getDocument().getLength());
                }
                int prog = getProgress();
                barraProgreso.setValue(prog);
                barraProgreso.setString(prog + "%");
                lblCorridaActual.setText("Corridas: " +
                    (prog * totalCorridas / 100) + " / " + totalCorridas);
            }

            @Override
            protected void done() {
                if (!isCancelled()) {
                    barraProgreso.setValue(100);
                    barraProgreso.setString("Completado");
                    areaLog.append("\n✓ Simulación completada.\n");

                    // Mostrar último reporte
                    ReporteSimulacion ultimo =
                        reportes[totalCorridas - 1];
                    panelMetricas.actualizarConReporte(ultimo);
                    graficaTemporalidad.actualizarConReporte(ultimo);

                    // Cambiar a pestaña de métricas
                    pestanas.setSelectedIndex(2);
                }
                btnIniciar.setEnabled(true);
                btnDetener.setEnabled(false);
                btnReiniciar.setEnabled(true);
                lblEstadoSimulacion.setText("Simulación completada");
            }
        };

        trabajoSimulacion.addPropertyChangeListener(evt -> {
            if ("progress".equals(evt.getPropertyName())) {
                barraProgreso.setValue((Integer) evt.getNewValue());
            }
        });

        trabajoSimulacion.execute();
    }

    /**
     * Detiene la simulación en curso.
     */
    private void detenerSimulacion() {
        if (trabajoSimulacion != null && !trabajoSimulacion.isDone()) {
            trabajoSimulacion.cancel(true);
            areaLog.append("\n■ Simulación detenida por el usuario.\n");
            barraProgreso.setString("Detenido");
            lblEstadoSimulacion.setText("Detenido");
        }
        btnIniciar.setEnabled(true);
        btnDetener.setEnabled(false);
        btnReiniciar.setEnabled(true);
    }

    /**
     * Reinicia el estado del panel para una nueva simulación.
     */
    private void reiniciarSimulacion() {
        barraProgreso.setValue(0);
        barraProgreso.setString("Sin simulación");
        areaLog.setText("");
        panelMetricas.limpiar();
        lblEstadoSimulacion.setText("Listo para simular");
        lblCorridaActual.setText("Corrida: 0 / 0");
        btnReiniciar.setEnabled(false);
        btnIniciar.setEnabled(true);
    }

    // ── Gestión de configuración ──────────────────────────────────────────────

    /**
     * Lee los campos de la UI y aplica los valores a la configuración.
     *
     * @return true si todos los valores son válidos
     */
    private boolean aplicarConfiguracion() {
        try {
            configuracion.setDuracionSimulacion(
                Double.parseDouble(txtDuracion.getText().trim()));
            configuracion.setPeriodoRecoleccion(
                Double.parseDouble(
                    txtPeriodoRecoleccion.getText().trim()));
            configuracion.setSemilla(
                Long.parseLong(txtSemilla.getText().trim()));
            configuracion.setNumeroCorridas(
                Integer.parseInt(txtNumeroCorridas.getText().trim()));
            configuracion.setProbTransicionUrgenciasHospitalizacion(
                Double.parseDouble(
                    txtProbHospitalizacion.getText().trim()));
            configuracion.setProbTransicionUrgenciasObservacion(
                Double.parseDouble(
                    txtProbObservacion.getText().trim()));

            configuracion.getUrgencias().setLambdaLlegadas(
                Double.parseDouble(txtLambdaUrgencias.getText().trim()));
            configuracion.getUrgencias().setNumMedicos(
                Integer.parseInt(txtMedicosUrgencias.getText().trim()));
            configuracion.getUrgencias().setCapacidadSalaEspera(
                Integer.parseInt(
                    txtCapacidadEsperaUrgencias.getText().trim()));
            configuracion.getUrgencias().setMediaTriage(
                Double.parseDouble(
                    txtMediaTriageUrgencias.getText().trim()));
            configuracion.getUrgencias().setMediaConsulta(
                Double.parseDouble(
                    txtMediaConsultaUrgencias.getText().trim()));

            configuracion.getConsultaExterna().setCitasPorDia(
                Integer.parseInt(txtCitasPorDia.getText().trim()));
            configuracion.getConsultaExterna().setNumMedicos(
                Integer.parseInt(txtMedicosConsulta.getText().trim()));
            configuracion.getConsultaExterna().setSigmaPerturbacionCitas(
                Double.parseDouble(
                    txtSigmaPerturbacion.getText().trim()));
            configuracion.getConsultaExterna().setUmbralRetrasoMinutos(
                Double.parseDouble(
                    txtUmbralRetraso.getText().trim()));

            configuracion.getHospitalizacion().setTotalCamas(
                Integer.parseInt(txtTotalCamas.getText().trim()));
            configuracion.getHospitalizacion().setNumMedicos(
                Integer.parseInt(
                    txtMedicosHospitalizacion.getText().trim()));
            configuracion.getHospitalizacion().setMediaEstancia(
                Double.parseDouble(txtMediaEstancia.getText().trim()));

            configuracion.validar();
            return true;

        } catch (NumberFormatException e) {
            mostrarError("Valor numérico inválido: " + e.getMessage());
            return false;
        } catch (IllegalStateException | IllegalArgumentException e) {
            mostrarError("Error de configuración: " + e.getMessage());
            return false;
        }
    }

    /**
     * Carga los valores de la configuración en los campos de la UI.
     */
    private void cargarValoresDefecto() {
        cargarConfiguracionEnUI(configuracion);
    }

    private void cargarConfiguracionEnUI(ConfiguracionSimulacion cfg) {
        txtDuracion.setText(
            String.valueOf((int) cfg.getDuracionSimulacion()));
        txtPeriodoRecoleccion.setText(
            String.valueOf((int) cfg.getPeriodoRecoleccion()));
        txtSemilla.setText(
            String.valueOf(cfg.getSemilla()));
        txtNumeroCorridas.setText(
            String.valueOf(cfg.getNumeroCorridas()));
        txtProbHospitalizacion.setText(
            String.valueOf(cfg.getProbTransicionUrgenciasHospitalizacion()));
        txtProbObservacion.setText(
            String.valueOf(cfg.getProbTransicionUrgenciasObservacion()));
        txtLambdaUrgencias.setText(
            String.format("%.4f", cfg.getLambdaLlegadasUrgencias()));
        txtMedicosUrgencias.setText(
            String.valueOf(cfg.getMedicosUrgencias()));
        txtCapacidadEsperaUrgencias.setText(
            String.valueOf(cfg.getCapacidadSalaEsperaUrgencias()));
        txtMediaTriageUrgencias.setText(
            String.valueOf(cfg.getMediaTriageUrgencias()));
        txtMediaConsultaUrgencias.setText(
            String.valueOf(cfg.getMediaConsultaUrgencias()));
        txtCitasPorDia.setText(
            String.valueOf(cfg.getCitasPorDia()));
        txtMedicosConsulta.setText(
            String.valueOf(cfg.getMedicosConsultaExterna()));
        txtSigmaPerturbacion.setText(
            String.valueOf(cfg.getSigmaPerturbacionCitas()));
        txtUmbralRetraso.setText(
            String.valueOf(cfg.getUmbralRetrasoMinutos()));
        txtTotalCamas.setText(
            String.valueOf(cfg.getTotalCamas()));
        txtMedicosHospitalizacion.setText(
            String.valueOf(cfg.getMedicosHospitalizacion()));
        txtMediaEstancia.setText(
            String.valueOf(cfg.getMediaEstanciaHospitalizacion()));
    }

    /**
     * Copia parámetros de una configuración a otra.
     */
    private void copiarConfiguracion(ConfiguracionSimulacion origen,
            ConfiguracionSimulacion destino) {
        destino.setDuracionSimulacion(origen.getDuracionSimulacion());
        destino.setPeriodoRecoleccion(origen.getPeriodoRecoleccion());
        destino.setNumeroCorridas(origen.getNumeroCorridas());
        destino.setProbTransicionUrgenciasHospitalizacion(
            origen.getProbTransicionUrgenciasHospitalizacion());
        destino.setProbTransicionUrgenciasObservacion(
            origen.getProbTransicionUrgenciasObservacion());

        destino.getUrgencias().setLambdaLlegadas(
            origen.getLambdaLlegadasUrgencias());
        destino.getUrgencias().setNumMedicos(
            origen.getMedicosUrgencias());
        destino.getUrgencias().setCapacidadSalaEspera(
            origen.getCapacidadSalaEsperaUrgencias());
        destino.getUrgencias().setMediaTriage(
            origen.getMediaTriageUrgencias());
        destino.getUrgencias().setMediaConsulta(
            origen.getMediaConsultaUrgencias());

        destino.getConsultaExterna().setCitasPorDia(
            origen.getCitasPorDia());
        destino.getConsultaExterna().setNumMedicos(
            origen.getMedicosConsultaExterna());
        destino.getConsultaExterna().setSigmaPerturbacionCitas(
            origen.getSigmaPerturbacionCitas());
        destino.getConsultaExterna().setUmbralRetrasoMinutos(
            origen.getUmbralRetrasoMinutos());

        destino.getHospitalizacion().setTotalCamas(
            origen.getTotalCamas());
        destino.getHospitalizacion().setNumMedicos(
            origen.getMedicosHospitalizacion());
        destino.getHospitalizacion().setMediaEstancia(
            origen.getMediaEstanciaHospitalizacion());
    }

    // ── Helpers ───────────────────────────────────────────────────────────────

    /**
     * Crea un JTextField y lo agrega al panel con su etiqueta.
     *
     * @return El JTextField creado
     */
    private JTextField addCampo(JPanel panel, String etiqueta,
            String valorDefault) {
        JLabel lbl = new JLabel(etiqueta);
        lbl.setFont(new Font("SansSerif", Font.PLAIN, 11));
        JTextField txt = new JTextField(valorDefault, 8);
        txt.setFont(new Font("Monospaced", Font.PLAIN, 12));
        panel.add(lbl);
        panel.add(txt);
        return txt;
    }

    private void mostrarError(String msg) {
        JOptionPane.showMessageDialog(this, msg, "Error",
            JOptionPane.ERROR_MESSAGE);
    }

    private void mostrarInfo(String msg) {
        JOptionPane.showMessageDialog(this, msg, "Información",
            JOptionPane.INFORMATION_MESSAGE);
    }

    private void mostrarAviso(String msg) {
        JOptionPane.showMessageDialog(this, msg, "Aviso",
            JOptionPane.WARNING_MESSAGE);
    }

    // ── Método main ───────────────────────────────────────────────────────────

    /**
     * Punto de entrada de la aplicación.
     * Arranca el simulador en el hilo de despacho de eventos de Swing.
     *
     * @param args Argumentos de línea de comandos (no usados)
     */
    public static void main(String[] args) {
        SwingUtilities.invokeLater(() -> {
            PanelPrincipal ventana = new PanelPrincipal();
            ventana.setVisible(true);
        });
    }
}