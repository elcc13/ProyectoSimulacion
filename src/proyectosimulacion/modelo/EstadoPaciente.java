package proyectosimulacion.modelo;

/**
 * Define todos los estados posibles por los que puede transitar
 * un paciente dentro del simulador hospitalario.
 *
 * Cada constante representa un nodo en el grafo de transición
 * del sistema. La clase CadenaMarkov (paquete markov) usa estos
 * estados como índices de la matriz de transición.
 *
 * Flujos definidos en el enunciado:
 *
 *   Consulta Externa:
 *     PROGRAMADO → EN_ESPERA → EN_CONSULTA → ALTA
 *     PROGRAMADO → CITA_PERDIDA
 *
 *   Urgencias (flujo 1):
 *     LLEGADA → EN_TRIAGE → EN_ESPERA → EN_CONSULTA → EN_OBSERVACION → ALTA
 *
 *   Urgencias (flujo 2):
 *     LLEGADA → EN_TRIAGE → EN_ESPERA → EN_CONSULTA → HOSPITALIZADO
 *
 *   Hospitalización:
 *     INGRESO → ASIGNADO → EN_ATENCION → EN_OBSERVACION → ALTA
 *
 * Los estados ALTA y CITA_PERDIDA son estados terminales —
 * el paciente abandona el sistema al alcanzarlos.
 */
public enum EstadoPaciente {

    // ── Estados iniciales ─────────────────────────────────────────────────────

    /**
     * Paciente que acaba de llegar al sistema pero aún no
     * ha sido registrado ni asignado a ningún proceso.
     * Estado inicial para Urgencias.
     */
    LLEGADA("Llegada", false),

    /**
     * Paciente con cita programada en Consulta Externa,
     * aún no ha llegado físicamente al hospital.
     * Estado inicial para Consulta Externa.
     */
    PROGRAMADO("Programado", false),

    /**
     * Paciente que ingresa formalmente al área de Hospitalización.
     * Estado inicial para el flujo de hospitalización.
     */
    INGRESO("Ingreso", false),

    // ── Estados intermedios ───────────────────────────────────────────────────

    /**
     * Paciente esperando en cola para ser atendido.
     * Aplica a Urgencias y Consulta Externa.
     * Durante este estado se acumula el tiempo de espera.
     */
    EN_ESPERA("En espera", false),

    /**
     * Paciente siendo evaluado en triage.
     * Solo aplica al flujo de Urgencias.
     * Determina la prioridad de atención.
     */
    EN_TRIAGE("En triage", false),

    /**
     * Paciente siendo atendido por el médico en consulta.
     * Aplica a Urgencias y Consulta Externa.
     */
    EN_CONSULTA("En consulta", false),

    /**
     * Paciente bajo observación médica tras la consulta.
     * Aplica a Urgencias y Hospitalización.
     * Estado previo a la decisión de alta u hospitalización.
     */
    EN_OBSERVACION("En observación", false),

    /**
     * Paciente con cama asignada en hospitalización,
     * esperando inicio formal de atención.
     */
    ASIGNADO("Asignado", false),

    /**
     * Paciente recibiendo atención médica activa
     * dentro del área de hospitalización.
     */
    EN_ATENCION("En atención", false),

    /**
     * Paciente admitido formalmente en hospitalización.
     * Ocupa una cama y está bajo cuidado continuo.
     */
    HOSPITALIZADO("Hospitalizado", false),

    // ── Estados terminales ────────────────────────────────────────────────────

    /**
     * Paciente dado de alta — sale del sistema satisfactoriamente.
     * Estado terminal válido para los tres flujos.
     */
    ALTA("Alta", true),

    /**
     * Cita de Consulta Externa no presentada a tiempo.
     * El paciente llegó con más de 10 minutos de retraso.
     * Estado terminal — debe reprogramarse fuera del sistema.
     */
    CITA_PERDIDA("Cita perdida", true),

    /**
     * Paciente que abandonó la cola de espera antes de ser atendido.
     * Modela el fenómeno de deserción (reneging) en colas largas.
     * Estado terminal.
     */
    ABANDONO("Abandono", true);

    // ── Atributos del enum ────────────────────────────────────────────────────

    /** Nombre legible para reportes y dashboard */
    private final String etiqueta;

    /** Indica si el paciente abandona el sistema al llegar a este estado */
    private final boolean esTerminal;

    // ── Constructor ───────────────────────────────────────────────────────────

    EstadoPaciente(String etiqueta, boolean esTerminal) {
        this.etiqueta   = etiqueta;
        this.esTerminal = esTerminal;
    }

    // ── Métodos de consulta ───────────────────────────────────────────────────

    /**
     * @return Etiqueta legible para mostrar en reportes y dashboard
     */
    public String getEtiqueta() {
        return etiqueta;
    }

    /**
     * @return true si el paciente sale del sistema al alcanzar este estado
     */
    public boolean esTerminal() {
        return esTerminal;
    }

    /**
     * @return true si el paciente está activamente ocupando un recurso
     */
    public boolean ocupaRecurso() {
        return this == EN_TRIAGE
            || this == EN_CONSULTA
            || this == EN_ATENCION
            || this == HOSPITALIZADO
            || this == ASIGNADO;
    }

    /**
     * @return true si el paciente está en cola de espera
     */
    public boolean estaEnEspera() {
        return this == EN_ESPERA;
    }

    /**
     * @return true si el paciente está en algún estado de observación o atención
     */
    public boolean estaActivo() {
        return !esTerminal && this != EN_ESPERA && this != PROGRAMADO;
    }

    @Override
    public String toString() {
        return etiqueta;
    }
}