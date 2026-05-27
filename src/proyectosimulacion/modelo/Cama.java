package proyectosimulacion.modelo;

/**
 * Representa una cama hospitalaria individual dentro del área
 * de Hospitalización.
 *
 * A diferencia de Recurso (que maneja unidades genéricas en conjunto),
 * Cama modela cada unidad de forma individual con su propio ciclo de vida:
 *
 *   LIBRE → OCUPADA → EN_LIMPIEZA → LIBRE
 *
 * Este ciclo es importante porque una cama no queda disponible
 * inmediatamente tras el alta del paciente — requiere un tiempo
 * de limpieza y preparación antes de poder asignarse de nuevo.
 * Este tiempo se modela con DistribucionExponencial.
 *
 * Relación con el sistema:
 *   - PoolRecursos (paquete colas) gestiona el conjunto de camas
 *   - MotorSimulacion genera evento LIBERACION_CAMA tras el alta
 *   - RecolectorMetricas consulta el estado para métricas de ocupación
 *   - El paciente asignado se referencia directamente desde la cama
 */
public class Cama {

    // ── Estados de la cama ────────────────────────────────────────────────────

    /**
     * Estados posibles de una cama individual.
     */
    public enum EstadoCama {
        LIBRE        ("Libre"),
        OCUPADA      ("Ocupada"),
        EN_LIMPIEZA  ("En limpieza");

        private final String etiqueta;
        EstadoCama(String etiqueta) { this.etiqueta = etiqueta; }
        public String getEtiqueta() { return etiqueta; }

        @Override
        public String toString() { return etiqueta; }
    }

    // ── Atributos ─────────────────────────────────────────────────────────────

    /** Identificador único de la cama */
    private final int id;

    /** Número de habitación o sala a la que pertenece */
    private final String sala;

    /** Estado actual de la cama */
    private EstadoCama estado;

    /** Paciente actualmente asignado (null si está libre o en limpieza) */
    private Paciente pacienteAsignado;

    /** Tiempo simulado en que el paciente fue asignado a esta cama */
    private double tiempoAsignacion;

    /** Tiempo simulado en que inició el proceso de limpieza */
    private double tiempoInicioLimpieza;

    /** Tiempo simulado en que quedó libre por última vez */
    private double tiempoUltimaLiberacion;

    // ── Estadísticas individuales ─────────────────────────────────────────────

    /** Total de pacientes que han ocupado esta cama */
    private int totalPacientesAtendidos;

    /** Tiempo acumulado en estado OCUPADA */
    private double tiempoAcumuladoOcupada;

    /** Tiempo acumulado en estado EN_LIMPIEZA */
    private double tiempoAcumuladoLimpieza;

    /** Marca de tiempo del último cambio de estado */
    private double tiempoUltimoCambio;

    // ── Constructor ───────────────────────────────────────────────────────────

    /**
     * Constructor principal.
     *
     * @param id   Identificador único de la cama
     * @param sala Nombre o número de sala/habitación
     */
    public Cama(int id, String sala) {
        this.id                    = id;
        this.sala                  = sala;
        this.estado                = EstadoCama.LIBRE;
        this.pacienteAsignado      = null;
        this.tiempoAsignacion      = 0.0;
        this.tiempoInicioLimpieza  = 0.0;
        this.tiempoUltimaLiberacion = 0.0;

        this.totalPacientesAtendidos = 0;
        this.tiempoAcumuladoOcupada  = 0.0;
        this.tiempoAcumuladoLimpieza = 0.0;
        this.tiempoUltimoCambio      = 0.0;
    }

    /**
     * Constructor simplificado sin sala.
     *
     * @param id Identificador único de la cama
     */
    public Cama(int id) {
        this(id, "Sala-" + id);
    }

    // ── Operaciones del ciclo de vida ─────────────────────────────────────────

    /**
     * Asigna un paciente a esta cama.
     * Transiciona de LIBRE a OCUPADA.
     *
     * @param paciente     Paciente a asignar
     * @param tiempoActual Tiempo actual de la simulación
     * @return true si la asignación fue exitosa
     */
    public boolean asignar(Paciente paciente, double tiempoActual) {
        if (estado != EstadoCama.LIBRE) return false;
        if (paciente == null) return false;

        actualizarTiempoAcumulado(tiempoActual);

        this.estado           = EstadoCama.OCUPADA;
        this.pacienteAsignado = paciente;
        this.tiempoAsignacion = tiempoActual;
        this.tiempoUltimoCambio = tiempoActual;

        totalPacientesAtendidos++;
        return true;
    }

    /**
     * Inicia el proceso de limpieza tras el alta del paciente.
     * Transiciona de OCUPADA a EN_LIMPIEZA.
     * El paciente se desvincula de la cama en este momento.
     *
     * @param tiempoActual Tiempo actual de la simulación
     * @return true si la transición fue exitosa
     */
    public boolean iniciarLimpieza(double tiempoActual) {
        if (estado != EstadoCama.OCUPADA) return false;

        actualizarTiempoAcumulado(tiempoActual);

        this.estado               = EstadoCama.EN_LIMPIEZA;
        this.pacienteAsignado     = null;
        this.tiempoInicioLimpieza = tiempoActual;
        this.tiempoUltimoCambio   = tiempoActual;
        return true;
    }

    /**
     * Completa la limpieza y deja la cama disponible.
     * Transiciona de EN_LIMPIEZA a LIBRE.
     * Este evento corresponde a LIBERACION_CAMA en TipoEvento.
     *
     * @param tiempoActual Tiempo actual de la simulación
     * @return true si la transición fue exitosa
     */
    public boolean completarLimpieza(double tiempoActual) {
        if (estado != EstadoCama.EN_LIMPIEZA) return false;

        actualizarTiempoAcumulado(tiempoActual);

        this.estado                 = EstadoCama.LIBRE;
        this.tiempoUltimaLiberacion = tiempoActual;
        this.tiempoUltimoCambio     = tiempoActual;
        return true;
    }

    /**
     * Libera la cama directamente sin proceso de limpieza.
     * Transiciona de OCUPADA a LIBRE inmediatamente.
     * Usar solo cuando el tiempo de limpieza es cero o despreciable.
     *
     * @param tiempoActual Tiempo actual de la simulación
     * @return true si la liberación fue exitosa
     */
    public boolean liberarDirecto(double tiempoActual) {
        if (estado != EstadoCama.OCUPADA) return false;

        actualizarTiempoAcumulado(tiempoActual);

        this.estado                 = EstadoCama.LIBRE;
        this.pacienteAsignado       = null;
        this.tiempoUltimaLiberacion = tiempoActual;
        this.tiempoUltimoCambio     = tiempoActual;
        return true;
    }

    // ── Consultas de estado ───────────────────────────────────────────────────

    /**
     * @return true si la cama está libre y puede asignarse
     */
    public boolean estaLibre() {
        return estado == EstadoCama.LIBRE;
    }

    /**
     * @return true si la cama tiene un paciente asignado
     */
    public boolean estaOcupada() {
        return estado == EstadoCama.OCUPADA;
    }

    /**
     * @return true si la cama está en proceso de limpieza
     */
    public boolean estaEnLimpieza() {
        return estado == EstadoCama.EN_LIMPIEZA;
    }

    /**
     * Calcula cuánto tiempo lleva el paciente actual en esta cama.
     *
     * @param tiempoActual Tiempo actual de la simulación
     * @return Tiempo de estancia del paciente actual, 0 si no hay paciente
     */
    public double getTiempoEstanciaActual(double tiempoActual) {
        if (estado != EstadoCama.OCUPADA) return 0.0;
        return tiempoActual - tiempoAsignacion;
    }

    /**
     * Calcula cuánto tiempo lleva la cama en limpieza.
     *
     * @param tiempoActual Tiempo actual de la simulación
     * @return Tiempo transcurrido desde inicio de limpieza, 0 si no aplica
     */
    public double getTiempoEnLimpieza(double tiempoActual) {
        if (estado != EstadoCama.EN_LIMPIEZA) return 0.0;
        return tiempoActual - tiempoInicioLimpieza;
    }

    // ── Métricas ──────────────────────────────────────────────────────────────

    /**
     * Porcentaje de ocupación de esta cama respecto al tiempo total.
     *
     * @param tiempoTotalSimulacion Duración total de la simulación
     * @return Tasa de ocupación en [0.0, 1.0]
     */
    public double getTasaOcupacion(double tiempoTotalSimulacion) {
        if (tiempoTotalSimulacion <= 0) return 0.0;
        return tiempoAcumuladoOcupada / tiempoTotalSimulacion;
    }

    /**
     * Porcentaje de tiempo en limpieza respecto al tiempo total.
     *
     * @param tiempoTotalSimulacion Duración total de la simulación
     * @return Tasa de tiempo en limpieza en [0.0, 1.0]
     */
    public double getTasaLimpieza(double tiempoTotalSimulacion) {
        if (tiempoTotalSimulacion <= 0) return 0.0;
        return tiempoAcumuladoLimpieza / tiempoTotalSimulacion;
    }

    /**
     * Actualiza los acumuladores de tiempo según el estado actual.
     * Se llama antes de cada transición de estado.
     *
     * @param tiempoActual Tiempo actual de la simulación
     */
    private void actualizarTiempoAcumulado(double tiempoActual) {
        double delta = tiempoActual - tiempoUltimoCambio;
        if (delta <= 0) return;

        switch (estado) {
            case OCUPADA:
                tiempoAcumuladoOcupada  += delta;
                break;
            case EN_LIMPIEZA:
                tiempoAcumuladoLimpieza += delta;
                break;
            default:
                break;
        }
    }

    /**
     * Reinicia todas las estadísticas para una nueva simulación.
     * Deja la cama en estado LIBRE.
     */
    public void reiniciarEstadisticas() {
        this.estado                  = EstadoCama.LIBRE;
        this.pacienteAsignado        = null;
        this.tiempoAsignacion        = 0.0;
        this.tiempoInicioLimpieza    = 0.0;
        this.tiempoUltimaLiberacion  = 0.0;
        this.totalPacientesAtendidos = 0;
        this.tiempoAcumuladoOcupada  = 0.0;
        this.tiempoAcumuladoLimpieza = 0.0;
        this.tiempoUltimoCambio      = 0.0;
    }

    // ── Getters ───────────────────────────────────────────────────────────────

    public int getId()                      { return id; }
    public String getSala()                 { return sala; }
    public EstadoCama getEstado()           { return estado; }
    public Paciente getPacienteAsignado()   { return pacienteAsignado; }
    public double getTiempoAsignacion()     { return tiempoAsignacion; }
    public int getTotalPacientesAtendidos() { return totalPacientesAtendidos; }
    public double getTiempoAcumuladoOcupada()  { return tiempoAcumuladoOcupada; }
    public double getTiempoAcumuladoLimpieza() { return tiempoAcumuladoLimpieza; }

    // ── toString ──────────────────────────────────────────────────────────────

    @Override
    public String toString() {
        return String.format(
            "Cama[id=%d, sala=%s, estado=%s, paciente=%s, atendidos=%d]",
            id, sala, estado,
            pacienteAsignado != null ? pacienteAsignado.getId() : "ninguno",
            totalPacientesAtendidos
        );
    }
}