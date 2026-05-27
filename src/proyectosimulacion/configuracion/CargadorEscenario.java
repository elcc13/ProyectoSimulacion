package proyectosimulacion.configuracion;

import proyectosimulacion.nucleo.Reloj;

/**
 * Permite definir, guardar y recuperar escenarios de simulación
 * predefinidos o personalizados.
 *
 * Un escenario es una ConfiguracionSimulacion con nombre y descripción
 * que representa una situación hospitalaria específica a analizar.
 *
 * Escenarios predefinidos:
 *   - BASE:           Parámetros típicos de un hospital mediano
 *   - ALTA_DEMANDA:   Tasa de llegadas elevada, pocas camas
 *   - BAJA_CAPACIDAD: Pocos médicos, tiempos de atención largos
 *   - OPTIMO:         Configuración con recursos abundantes
 *   - SEMANAL:        Simulación de 1 semana con recolección diaria
 *   - MENSUAL:        Simulación de 1 mes con recolección semanal
 *   - ANUAL:          Simulación de 1 año con recolección mensual
 */
public class CargadorEscenario {

    // ── Registro de escenarios ────────────────────────────────────────────────

    private static final int MAX_ESCENARIOS = 20;

    private String[]                  nombresEscenarios;
    private String[]                  descripcionesEscenarios;
    private ConfiguracionSimulacion[] escenarios;
    private int                       numEscenarios;

    // ── Constructor ───────────────────────────────────────────────────────────

    public CargadorEscenario() {
        this.nombresEscenarios       = new String[MAX_ESCENARIOS];
        this.descripcionesEscenarios = new String[MAX_ESCENARIOS];
        this.escenarios              = new ConfiguracionSimulacion[MAX_ESCENARIOS];
        this.numEscenarios           = 0;
    }

    // ── Escenarios predefinidos ───────────────────────────────────────────────

    /**
     * Escenario base — parámetros típicos de un hospital mediano.
     * Punto de referencia para comparar otros escenarios.
     *
     * Urgencias:        4 pac/hora, 3 médicos, 20 espacios espera
     * Consulta Externa: 20 citas/día, 2 médicos
     * Hospitalización:  30 camas, 4 médicos, estancia 3 días
     * Duración:         1 semana
     *
     * @return ConfiguracionSimulacion base
     */
    public static ConfiguracionSimulacion escenarioBase() {
        ConfiguracionSimulacion config = new ConfiguracionSimulacion();
        config.setDuracionSimulacion(Reloj.MINUTOS_POR_SEMANA);
        config.setPeriodoRecoleccion(Reloj.MINUTOS_POR_DIA);
        config.setNumeroCorridas(10);
        config.setSemilla(12345L);
        return config;
    }

    /**
     * Escenario de alta demanda.
     * Modela un hospital en situación de sobrecarga.
     *
     * Urgencias:        8 pac/hora, 3 médicos
     * Hospitalización:  20 camas
     * Duración:         1 semana
     *
     * @return ConfiguracionSimulacion de alta demanda
     */
    public static ConfiguracionSimulacion escenarioAltaDemanda() {
        ConfiguracionSimulacion config = new ConfiguracionSimulacion();

        config.getUrgencias().setLambdaLlegadas(8.0 / 60.0);
        config.getUrgencias().setMediaConsulta(30.0);
        config.getHospitalizacion().setTotalCamas(20);

        config.setDuracionSimulacion(Reloj.MINUTOS_POR_SEMANA);
        config.setPeriodoRecoleccion(Reloj.MINUTOS_POR_DIA);
        config.setNumeroCorridas(10);
        config.setSemilla(22345L);
        config.setProbTransicionUrgenciasHospitalizacion(0.30);
        config.setProbTransicionUrgenciasObservacion(0.35);

        return config;
    }

    /**
     * Escenario de baja capacidad.
     * Modela un hospital con recursos médicos reducidos.
     *
     * Urgencias:        2 médicos
     * Consulta Externa: 1 médico, 15 citas/día
     * Hospitalización:  2 médicos, atención más larga
     * Duración:         1 semana
     *
     * @return ConfiguracionSimulacion de baja capacidad
     */
    public static ConfiguracionSimulacion escenarioBajaCapacidad() {
        ConfiguracionSimulacion config = new ConfiguracionSimulacion();

        config.getUrgencias().setNumMedicos(2);
        config.getUrgencias().setMediaConsulta(30.0);
        config.getUrgencias().setMediaTriage(15.0);

        config.getConsultaExterna().setNumMedicos(1);
        config.getConsultaExterna().setCitasPorDia(15);

        config.getHospitalizacion().setNumMedicos(2);
        config.getHospitalizacion().setMediaAtencion(45.0);

        config.setDuracionSimulacion(Reloj.MINUTOS_POR_SEMANA);
        config.setPeriodoRecoleccion(Reloj.MINUTOS_POR_DIA);
        config.setNumeroCorridas(10);
        config.setSemilla(32345L);

        return config;
    }

    /**
     * Escenario óptimo — recursos abundantes.
     * Establece el límite inferior de tiempos de espera.
     *
     * Urgencias:        5 médicos, sala de 30 espacios
     * Consulta Externa: 4 médicos, 30 citas/día
     * Hospitalización:  50 camas, 6 médicos
     * Duración:         1 semana
     *
     * @return ConfiguracionSimulacion óptima
     */
    public static ConfiguracionSimulacion escenarioOptimo() {
        ConfiguracionSimulacion config = new ConfiguracionSimulacion();

        config.getUrgencias().setNumMedicos(5);
        config.getUrgencias().setCapacidadSalaEspera(30);

        config.getConsultaExterna().setNumMedicos(4);
        config.getConsultaExterna().setCitasPorDia(30);
        config.getConsultaExterna().setIntervaloCitasMinutos(20.0);

        config.getHospitalizacion().setTotalCamas(50);
        config.getHospitalizacion().setNumMedicos(6);

        config.setDuracionSimulacion(Reloj.MINUTOS_POR_SEMANA);
        config.setPeriodoRecoleccion(Reloj.MINUTOS_POR_DIA);
        config.setNumeroCorridas(10);
        config.setSemilla(42345L);

        return config;
    }

    /**
     * Simulación de 1 semana con recolección diaria.
     *
     * @return ConfiguracionSimulacion semanal
     */
    public static ConfiguracionSimulacion escenarioSemanal() {
        ConfiguracionSimulacion config = new ConfiguracionSimulacion();
        config.setDuracionSimulacion(Reloj.MINUTOS_POR_SEMANA);
        config.setPeriodoRecoleccion(Reloj.MINUTOS_POR_DIA);
        config.setNumeroCorridas(5);
        return config;
    }

    /**
     * Simulación de 1 mes con recolección semanal.
     *
     * @return ConfiguracionSimulacion mensual
     */
    public static ConfiguracionSimulacion escenarioMensual() {
        ConfiguracionSimulacion config = new ConfiguracionSimulacion();
        config.setDuracionSimulacion(Reloj.MINUTOS_POR_MES);
        config.setPeriodoRecoleccion(Reloj.MINUTOS_POR_SEMANA);
        config.setNumeroCorridas(10);
        return config;
    }

    /**
     * Simulación de 1 año con recolección mensual.
     *
     * @return ConfiguracionSimulacion anual
     */
    public static ConfiguracionSimulacion escenarioAnual() {
        ConfiguracionSimulacion config = new ConfiguracionSimulacion();
        config.setDuracionSimulacion(Reloj.MINUTOS_POR_ANIO);
        config.setPeriodoRecoleccion(Reloj.MINUTOS_POR_MES);
        config.setNumeroCorridas(15);
        return config;
    }

    // ── Análisis de sensibilidad ──────────────────────────────────────────────

    /**
     * Genera configuraciones variando lambda de llegadas a urgencias
     * entre un mínimo y un máximo en numPasos pasos lineales.
     *
     * @param lambdaMin  Lambda mínimo (pac/minuto)
     * @param lambdaMax  Lambda máximo (pac/minuto)
     * @param numPasos   Número de configuraciones a generar
     * @return Arreglo de configuraciones con lambda variado
     */
    public static ConfiguracionSimulacion[] variarLambdaUrgencias(
            double lambdaMin, double lambdaMax, int numPasos) {

        if (numPasos < 2) numPasos = 2;
        ConfiguracionSimulacion[] configs =
            new ConfiguracionSimulacion[numPasos];

        double paso = (lambdaMax - lambdaMin) / (numPasos - 1);
        for (int i = 0; i < numPasos; i++) {
            configs[i] = new ConfiguracionSimulacion();
            configs[i].getUrgencias().setLambdaLlegadas(
                lambdaMin + i * paso);
            configs[i].setSemilla(10000L + i);
        }
        return configs;
    }

    /**
     * Genera configuraciones variando el número de camas.
     *
     * @param camasMin Mínimo de camas
     * @param camasMax Máximo de camas
     * @param numPasos Número de configuraciones
     * @return Arreglo de configuraciones con camas variadas
     */
    public static ConfiguracionSimulacion[] variarCamas(
            int camasMin, int camasMax, int numPasos) {

        if (numPasos < 2) numPasos = 2;
        ConfiguracionSimulacion[] configs =
            new ConfiguracionSimulacion[numPasos];

        int paso = Math.max(1, (camasMax - camasMin) / (numPasos - 1));
        for (int i = 0; i < numPasos; i++) {
            configs[i] = new ConfiguracionSimulacion();
            int camas = Math.min(camasMin + i * paso, camasMax);
            configs[i].getHospitalizacion().setTotalCamas(camas);
            configs[i].setSemilla(20000L + i);
        }
        return configs;
    }

    /**
     * Genera configuraciones variando el número de médicos en urgencias.
     *
     * @param medicosMin Mínimo de médicos
     * @param medicosMax Máximo de médicos
     * @return Arreglo de configuraciones con médicos variados
     */
    public static ConfiguracionSimulacion[] variarMedicosUrgencias(
            int medicosMin, int medicosMax) {

        int numPasos = medicosMax - medicosMin + 1;
        ConfiguracionSimulacion[] configs =
            new ConfiguracionSimulacion[numPasos];

        for (int i = 0; i < numPasos; i++) {
            configs[i] = new ConfiguracionSimulacion();
            configs[i].getUrgencias().setNumMedicos(medicosMin + i);
            configs[i].setSemilla(30000L + i);
        }
        return configs;
    }

    // ── Registro de escenarios personalizados ─────────────────────────────────

    /**
     * Registra un escenario personalizado bajo un nombre único.
     *
     * @param nombre      Nombre del escenario
     * @param descripcion Descripción del escenario
     * @param config      Configuración del escenario
     */
    public void registrarEscenario(String nombre, String descripcion,
            ConfiguracionSimulacion config) {
        if (numEscenarios >= MAX_ESCENARIOS) {
            throw new IllegalStateException(
                "Límite de escenarios alcanzado: " + MAX_ESCENARIOS
            );
        }
        nombresEscenarios[numEscenarios]       = nombre;
        descripcionesEscenarios[numEscenarios] = descripcion;
        escenarios[numEscenarios]              = config;
        numEscenarios++;
    }

    /**
     * Recupera un escenario registrado por nombre.
     *
     * @param nombre Nombre del escenario
     * @return ConfiguracionSimulacion, o null si no existe
     */
    public ConfiguracionSimulacion getEscenario(String nombre) {
        for (int i = 0; i < numEscenarios; i++) {
            if (nombresEscenarios[i].equals(nombre)) {
                return escenarios[i];
            }
        }
        return null;
    }

    /**
     * Carga todos los escenarios predefinidos en el registro.
     * Útil para tenerlos disponibles desde el dashboard.
     */
    public void cargarEscenariosPredefinidos() {
        registrarEscenario("base",
            "Parámetros típicos de hospital mediano",
            escenarioBase());
        registrarEscenario("alta_demanda",
            "Alta tasa de llegadas, recursos limitados",
            escenarioAltaDemanda());
        registrarEscenario("baja_capacidad",
            "Pocos médicos, tiempos de atención largos",
            escenarioBajaCapacidad());
        registrarEscenario("optimo",
            "Recursos abundantes, mínimo tiempo de espera",
            escenarioOptimo());
        registrarEscenario("semanal",
            "Simulación de 1 semana con recolección diaria",
            escenarioSemanal());
        registrarEscenario("mensual",
            "Simulación de 1 mes con recolección semanal",
            escenarioMensual());
        registrarEscenario("anual",
            "Simulación de 1 año con recolección mensual",
            escenarioAnual());
    }

    /**
     * Lista todos los escenarios registrados.
     *
     * @return String con nombres y descripciones
     */
    public String listarEscenarios() {
        StringBuilder sb = new StringBuilder();
        sb.append("=== Escenarios registrados ===\n");
        for (int i = 0; i < numEscenarios; i++) {
            sb.append(String.format("  [%d] %-20s : %s\n",
                i + 1,
                nombresEscenarios[i],
                descripcionesEscenarios[i]
            ));
        }
        if (numEscenarios == 0) sb.append("  (ninguno registrado)\n");
        return sb.toString();
    }

    // ── Getters ───────────────────────────────────────────────────────────────

    public int getNumEscenarios() { return numEscenarios; }

    @Override
    public String toString() {
        return String.format(
            "CargadorEscenario[escenarios=%d]", numEscenarios
        );
    }
}