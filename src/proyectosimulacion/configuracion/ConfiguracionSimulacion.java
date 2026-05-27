package proyectosimulacion.configuracion;

import proyectosimulacion.modelo.TipoArea;
import proyectosimulacion.nucleo.Reloj;

/**
 * Contiene todos los parámetros del simulador hospitalario en un
 * solo objeto que se pasa al constructor de MotorSimulacion.
 *
 * Organiza los parámetros en tres ConfiguracionArea (una por área)
 * más parámetros globales del sistema: duración, semilla, períodos
 * de recolección, número de corridas y probabilidades de Markov.
 *
 * Tiene valores por defecto razonables para que el simulador funcione
 * sin configuración manual. Todos los parámetros son modificables
 * antes de iniciar la simulación.
 *
 * Uso típico:
 *   ConfiguracionSimulacion config = new ConfiguracionSimulacion();
 *   config.setDuracionSimulacion(Reloj.MINUTOS_POR_MES);
 *   config.getUrgencias().setLambdaLlegadas(6.0 / 60.0);
 *   MotorSimulacion motor = new MotorSimulacion(config);
 */
public class ConfiguracionSimulacion {

    // ── Configuraciones por área ──────────────────────────────────────────────

    private final ConfiguracionArea urgencias;
    private final ConfiguracionArea consultaExterna;
    private final ConfiguracionArea hospitalizacion;

    // ── Parámetros globales del sistema ───────────────────────────────────────

    /** Duración total de la simulación en minutos */
    private double duracionSimulacion;

    /** Período de recolección de métricas en minutos */
    private double periodoRecoleccion;

    /** Semilla maestra del generador pseudoaleatorio */
    private long semilla;

    /** Número de corridas independientes a ejecutar */
    private int numeroCorridas;

    // ── Probabilidades de transición (Cadena de Markov) ───────────────────────

    /**
     * P(EN_CONSULTA → HOSPITALIZADO) en Urgencias.
     * Probabilidad de que un paciente de urgencias sea hospitalizado.
     */
    private double probTransicionUrgenciasHospitalizacion;

    /**
     * P(EN_CONSULTA → EN_OBSERVACION) en Urgencias.
     * Probabilidad de que un paciente pase a observación tras consulta.
     */
    private double probTransicionUrgenciasObservacion;

    // ── Constructor ───────────────────────────────────────────────────────────

    /**
     * Constructor con valores por defecto.
     * El simulador puede ejecutarse directamente sin configuración adicional.
     */
    public ConfiguracionSimulacion() {
        // Crear configuraciones por área con sus valores por defecto
        this.urgencias        = new ConfiguracionArea(TipoArea.URGENCIAS);
        this.consultaExterna  = new ConfiguracionArea(TipoArea.CONSULTA_EXTERNA);
        this.hospitalizacion  = new ConfiguracionArea(TipoArea.HOSPITALIZACION);

        // Parámetros globales por defecto
        // Simular 1 semana con recolección diaria
        this.duracionSimulacion  = Reloj.MINUTOS_POR_SEMANA;
        this.periodoRecoleccion  = Reloj.MINUTOS_POR_DIA;
        this.semilla             = 12345L;
        this.numeroCorridas      = 10;

        // Probabilidades de Markov por defecto
        // 20% de pacientes de urgencias son hospitalizados
        // 40% pasan a observación antes de decidir
        this.probTransicionUrgenciasHospitalizacion = 0.20;
        this.probTransicionUrgenciasObservacion     = 0.40;
    }

    // ── Validación ────────────────────────────────────────────────────────────

    /**
     * Valida que todos los parámetros de la simulación sean coherentes.
     * Llama al validar() de cada ConfiguracionArea y verifica los
     * parámetros globales.
     *
     * @return true si toda la configuración es válida
     * @throws IllegalStateException si algún parámetro es inválido
     */
    public boolean validar() {
        // Validar parámetros globales
        if (duracionSimulacion <= 0) {
            throw new IllegalStateException(
                "La duración de la simulación debe ser > 0."
            );
        }
        if (periodoRecoleccion <= 0 ||
                periodoRecoleccion > duracionSimulacion) {
            throw new IllegalStateException(
                "El período de recolección debe ser > 0 " +
                "y <= duración de simulación."
            );
        }
        if (numeroCorridas <= 0) {
            throw new IllegalStateException(
                "El número de corridas debe ser > 0."
            );
        }

        // Validar probabilidades de Markov
        double sumaProbs = probTransicionUrgenciasHospitalizacion
            + probTransicionUrgenciasObservacion;
        if (sumaProbs > 1.0) {
            throw new IllegalStateException(
                String.format(
                    "La suma de probabilidades de transición supera 1.0: " +
                    "hosp(%.2f) + obs(%.2f) = %.2f",
                    probTransicionUrgenciasHospitalizacion,
                    probTransicionUrgenciasObservacion,
                    sumaProbs)
            );
        }

        // Validar cada área
        urgencias.validar();
        consultaExterna.validar();
        hospitalizacion.validar();

        return true;
    }

    // ── Accesos directos a parámetros de Urgencias ────────────────────────────

    public double getLambdaLlegadasUrgencias() {
        return urgencias.getLambdaLlegadas();
    }

    public double getMediaTriageUrgencias() {
        return urgencias.getMediaTriage();
    }

    public double getMediaConsultaUrgencias() {
        return urgencias.getMediaConsulta();
    }

    public double getMediaObservacionUrgencias() {
        return urgencias.getMediaObservacion();
    }

    public int getMedicosUrgencias() {
        return urgencias.getNumMedicos();
    }

    public int getCapacidadPorMedicoUrgencias() {
        return urgencias.getCapacidadPorMedico();
    }

    public int getCapacidadSalaEsperaUrgencias() {
        return urgencias.getCapacidadSalaEspera();
    }

    // ── Accesos directos a parámetros de Consulta Externa ────────────────────

    public double getSigmaPerturbacionCitas() {
        return consultaExterna.getSigmaPerturbacionCitas();
    }

    public double getUmbralRetrasoMinutos() {
        return consultaExterna.getUmbralRetrasoMinutos();
    }

    public double getMediaConsultaExterna() {
        return consultaExterna.getMediaConsulta();
    }

    public int getCitasPorDia() {
        return consultaExterna.getCitasPorDia();
    }

    public double getIntervaloCitasMinutos() {
        return consultaExterna.getIntervaloCitasMinutos();
    }

    public double getHoraInicioCitasMinutos() {
        return consultaExterna.getHoraInicioCitasMinutos();
    }

    public int getMedicosConsultaExterna() {
        return consultaExterna.getNumMedicos();
    }

    public int getCapacidadPorMedicoConsulta() {
        return consultaExterna.getCapacidadPorMedico();
    }

    public int getCapacidadSalaEsperaConsulta() {
        return consultaExterna.getCapacidadSalaEspera();
    }

    // ── Accesos directos a parámetros de Hospitalización ─────────────────────

    public double getMediaEstanciaHospitalizacion() {
        return hospitalizacion.getMediaEstancia();
    }

    public double getMediaLiberacionCama() {
        return hospitalizacion.getMediaLimpieza();
    }

    public double getMediaAtencionHospitalizacion() {
        return hospitalizacion.getMediaAtencion();
    }

    public int getTotalCamas() {
        return hospitalizacion.getTotalCamas();
    }

    public int getMedicosHospitalizacion() {
        return hospitalizacion.getNumMedicos();
    }

    public int getCapacidadPorMedicoHospitalizacion() {
        return hospitalizacion.getCapacidadPorMedico();
    }

    public int getCapacidadSalaEsperaHospitalizacion() {
        return hospitalizacion.getCapacidadSalaEspera();
    }

    // ── Getters y Setters globales ────────────────────────────────────────────

    public double getDuracionSimulacion()   { return duracionSimulacion; }
    public double getPeriodoRecoleccion()   { return periodoRecoleccion; }
    public long   getSemilla()              { return semilla; }
    public int    getNumeroCorridas()       { return numeroCorridas; }

    public double getProbTransicionUrgenciasHospitalizacion() {
        return probTransicionUrgenciasHospitalizacion;
    }

    public double getProbTransicionUrgenciasObservacion() {
        return probTransicionUrgenciasObservacion;
    }

    public ConfiguracionArea getUrgencias()       { return urgencias; }
    public ConfiguracionArea getConsultaExterna() { return consultaExterna; }
    public ConfiguracionArea getHospitalizacion() { return hospitalizacion; }

    public void setDuracionSimulacion(double v) {
        if (v <= 0) throw new IllegalArgumentException(
            "La duración debe ser > 0.");
        this.duracionSimulacion = v;
    }

    public void setPeriodoRecoleccion(double v) {
        if (v <= 0) throw new IllegalArgumentException(
            "El período debe ser > 0.");
        this.periodoRecoleccion = v;
    }

    public void setSemilla(long semilla) {
        this.semilla = semilla;
    }

    public void setNumeroCorridas(int v) {
        if (v <= 0) throw new IllegalArgumentException(
            "El número de corridas debe ser > 0.");
        this.numeroCorridas = v;
    }

    public void setProbTransicionUrgenciasHospitalizacion(double v) {
        if (v < 0 || v > 1) throw new IllegalArgumentException(
            "La probabilidad debe estar en [0, 1].");
        this.probTransicionUrgenciasHospitalizacion = v;
    }

    public void setProbTransicionUrgenciasObservacion(double v) {
        if (v < 0 || v > 1) throw new IllegalArgumentException(
            "La probabilidad debe estar en [0, 1].");
        this.probTransicionUrgenciasObservacion = v;
    }

    // ── toString ──────────────────────────────────────────────────────────────

    @Override
    public String toString() {
        return String.format(
            "ConfiguracionSimulacion[\n" +
            "  duracion=%s, periodo=%s,\n" +
            "  semilla=%d, corridas=%d,\n" +
            "  probHosp=%.2f, probObs=%.2f,\n" +
            "  %s,\n  %s,\n  %s\n]",
            Reloj.formatearTiempo(duracionSimulacion),
            Reloj.formatearTiempo(periodoRecoleccion),
            semilla, numeroCorridas,
            probTransicionUrgenciasHospitalizacion,
            probTransicionUrgenciasObservacion,
            urgencias, consultaExterna, hospitalizacion
        );
    }
}