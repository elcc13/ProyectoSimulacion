package proyectosimulacion.modelo;

/**
 * Define las tres áreas de atención del hospital simulado.
 *
 * Cada constante representa un área funcional con sus propias
 * reglas de flujo, distribuciones probabilísticas y recursos.
 * El motor de simulación usa este enum para dirigir los eventos
 * al área correcta y aplicar las reglas correspondientes.
 *
 */
public enum TipoArea {

    /**
     * Área de Urgencias.
     * Llegadas aleatorias mediante proceso de Poisson.
     * Flujo: LLEGADA → EN_TRIAGE → EN_ESPERA → EN_CONSULTA
     *        → EN_OBSERVACION → ALTA
     *        → HOSPITALIZADO
     */
    URGENCIAS("Urgencias", true),

    /**
     * Área de Consulta Externa.
     * Llegadas por cita programada con perturbación Normal(0, 10 min).
     * Si el retraso supera 10 minutos la cita se considera perdida.
     * Flujo: PROGRAMADO → EN_ESPERA → EN_CONSULTA → ALTA
     */
    CONSULTA_EXTERNA("Consulta Externa", false),

    /**
     * Área de Hospitalización.
     * Admisión condicionada a disponibilidad de camas.
     * Flujo: INGRESO → ASIGNADO → EN_ATENCION → EN_OBSERVACION → ALTA
     */
    HOSPITALIZACION("Hospitalización", true);

    // ── Atributos ─────────────────────────────────────────────────────────────

    /** Nombre legible para reportes y dashboard */
    private final String etiqueta;

    /**
     * Indica si el área puede recibir pacientes no programados.
     * true  → Urgencias y Hospitalización (llegadas espontáneas o derivadas)
     * false → Consulta Externa (solo por cita)
     */
    private final boolean admiteSinCita;

    // ── Constructor ───────────────────────────────────────────────────────────

    TipoArea(String etiqueta, boolean admiteSinCita) {
        this.etiqueta      = etiqueta;
        this.admiteSinCita = admiteSinCita;
    }

    // ── Métodos de consulta ───────────────────────────────────────────────────

    /**
     * @return Etiqueta legible para mostrar en reportes y dashboard
     */
    public String getEtiqueta() {
        return etiqueta;
    }

    /**
     * @return true si el área acepta llegadas sin cita previa
     */
    public boolean admiteSinCita() {
        return admiteSinCita;
    }

    /**
     * @return true si el área usa proceso de Poisson para llegadas
     */
    public boolean usaProcesoPoisson() {
        return this == URGENCIAS;
    }

    /**
     * @return true si el área requiere gestión de camas
     */
    public boolean requiereCamas() {
        return this == HOSPITALIZACION;
    }

    /**
     * @return true si el área usa citas programadas con perturbación Normal
     */
    public boolean usaCitasProgramadas() {
        return this == CONSULTA_EXTERNA;
    }

    /**
     * @return true si el área incluye etapa de triage
     */
    public boolean requiereTriage() {
        return this == URGENCIAS;
    }

    @Override
    public String toString() {
        return etiqueta;
    }
}