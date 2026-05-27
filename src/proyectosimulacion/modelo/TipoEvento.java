package proyectosimulacion.modelo;

/**
 * Define todos los tipos de eventos que el motor de simulación
 * de eventos discretos (DES) puede procesar.
 *
 * Cada constante representa un evento que ocurre en un instante
 * específico del tiempo simulado. La ColaPrioridad del paquete
 * nucleo ordena estos eventos cronológicamente y el MotorSimulacion
 * los despacha uno a uno.
 *
 * Relación con los flujos del hospital:
 *
 *   Urgencias:
 *     LLEGADA_URGENCIAS → FIN_TRIAGE → FIN_ESPERA →
 *     FIN_CONSULTA → FIN_OBSERVACION → ALTA_PACIENTE
 *                                    → INGRESO_HOSPITALIZACION
 *
 *   Consulta Externa:
 *     LLEGADA_CONSULTA_EXTERNA → FIN_ESPERA →
 *     FIN_CONSULTA → ALTA_PACIENTE
 *     LLEGADA_CONSULTA_EXTERNA → CITA_PERDIDA
 *
 *   Hospitalización:
 *     INGRESO_HOSPITALIZACION → ASIGNACION_CAMA →
 *     FIN_ATENCION → FIN_OBSERVACION → ALTA_PACIENTE
 *
 *   Recursos:
 *     LIBERACION_CAMA → (dispara ASIGNACION_CAMA si hay cola)
 *     LIBERACION_RECURSO → (dispara siguiente paciente en cola)
 */
public enum TipoEvento {

    // ── Eventos de llegada ────────────────────────────────────────────────────

    /**
     * Llegada espontánea de un paciente a Urgencias.
     * El tiempo hasta este evento se genera con DistribucionExponencial.
     * Al procesarse, programa automáticamente el siguiente LLEGADA_URGENCIAS.
     */
    LLEGADA_URGENCIAS("Llegada a Urgencias", TipoArea.URGENCIAS, 1),

    /**
     * Llegada de un paciente a Consulta Externa.
     * El tiempo de llegada = hora programada + perturbación Normal(0,10).
     * Si el retraso > 10 min se convierte en CITA_PERDIDA.
     */
    LLEGADA_CONSULTA_EXTERNA("Llegada a Consulta Externa",
            TipoArea.CONSULTA_EXTERNA, 1),

    /**
     * Ingreso de un paciente derivado desde Urgencias a Hospitalización.
     * Solo ocurre si hay cama disponible; si no, el paciente espera en cola.
     */
    INGRESO_HOSPITALIZACION("Ingreso a Hospitalización",
            TipoArea.HOSPITALIZACION, 1),

    // ── Eventos de proceso en Urgencias ──────────────────────────────────────

    /**
     * Fin de la evaluación de triage de un paciente en Urgencias.
     * Determina la prioridad y lo mueve a EN_ESPERA o directamente
     * a EN_CONSULTA si hay médico disponible.
     */
    FIN_TRIAGE("Fin de triage", TipoArea.URGENCIAS, 2),

    // ── Eventos de proceso compartidos ───────────────────────────────────────

    /**
     * Fin de la consulta médica.
     * Aplica a Urgencias y Consulta Externa.
     * Desencadena transición a EN_OBSERVACION, ALTA o HOSPITALIZACION
     * según la cadena de Markov del paciente.
     */
    FIN_CONSULTA("Fin de consulta", null, 2),

    /**
     * Fin del período de observación médica.
     * Aplica a Urgencias y Hospitalización.
     * Desencadena ALTA_PACIENTE o INGRESO_HOSPITALIZACION.
     */
    FIN_OBSERVACION("Fin de observación", null, 2),

    /**
     * Fin de la atención médica activa en Hospitalización.
     * Transiciona al paciente a EN_OBSERVACION o directamente a ALTA.
     */
    FIN_ATENCION("Fin de atención", TipoArea.HOSPITALIZACION, 2),

    // ── Eventos de recursos ───────────────────────────────────────────────────

    /**
     * Asignación de cama a un paciente en Hospitalización.
     * Se genera cuando hay cama disponible e inicia EN_ATENCION.
     * Si no hay cama, el paciente queda en cola hasta LIBERACION_CAMA.
     */
    ASIGNACION_CAMA("Asignación de cama", TipoArea.HOSPITALIZACION, 2),

    /**
     * Una cama queda libre tras el alta de un paciente.
     * Dispara automáticamente ASIGNACION_CAMA si hay pacientes en cola
     * esperando hospitalización.
     */
    LIBERACION_CAMA("Liberación de cama", TipoArea.HOSPITALIZACION, 3),

    /**
     * Un recurso genérico (médico, consultorio) queda disponible.
     * Dispara la atención del siguiente paciente en cola si existe.
     */
    LIBERACION_RECURSO("Liberación de recurso", null, 3),

    // ── Eventos de salida ─────────────────────────────────────────────────────

    /**
     * Paciente dado de alta del sistema.
     * Estado terminal — el paciente sale del simulador.
     * Se registran todos sus tiempos para las métricas.
     */
    ALTA_PACIENTE("Alta de paciente", null, 4),

    /**
     * Cita de Consulta Externa considerada perdida.
     * Ocurre cuando el paciente llega con más de 10 minutos de retraso.
     * Estado terminal — se contabiliza como cita no atendida.
     */
    CITA_PERDIDA("Cita perdida", TipoArea.CONSULTA_EXTERNA, 4),

    /**
     * Paciente que abandona la cola de espera.
     * Modela el fenómeno de deserción en colas largas.
     * Estado terminal — se contabiliza como paciente no atendido.
     */
    ABANDONO_COLA("Abandono de cola", null, 4),

    // ── Eventos administrativos del sistema ───────────────────────────────────

    /**
     * Evento de fin de simulación.
     * Al procesarse detiene el bucle principal del MotorSimulacion.
     * Se programa al inicio con el tiempo total de simulación.
     */
    FIN_SIMULACION("Fin de simulación", null, 5),

    /**
     * Evento periódico de recolección de métricas.
     * Se programa cada cierto intervalo (hora, día, semana)
     * para registrar el estado del sistema en ese instante.
     */
    RECOLECCION_METRICAS("Recolección de métricas", null, 5);

    // ── Atributos ─────────────────────────────────────────────────────────────

    /** Nombre legible para logs y reportes */
    private final String etiqueta;

    /**
     * Área a la que pertenece este evento.
     * null indica que el evento aplica a múltiples áreas
     * o es de carácter general del sistema.
     */
    private final TipoArea area;

    /**
     * Prioridad de desempate cuando dos eventos ocurren
     * exactamente en el mismo instante de tiempo simulado.
     * Menor número = mayor prioridad.
     *   1 → Llegadas (primero registrar al paciente)
     *   2 → Procesos (atención, triage, consulta)
     *   3 → Liberaciones de recursos
     *   4 → Salidas del sistema
     *   5 → Administrativos
     */
    private final int prioridad;

    // ── Constructor ───────────────────────────────────────────────────────────

    TipoEvento(String etiqueta, TipoArea area, int prioridad) {
        this.etiqueta  = etiqueta;
        this.area      = area;
        this.prioridad = prioridad;
    }

    // ── Métodos de consulta ───────────────────────────────────────────────────

    /**
     * @return Etiqueta legible del evento
     */
    public String getEtiqueta() {
        return etiqueta;
    }

    /**
     * @return Área asociada al evento, o null si es general
     */
    public TipoArea getArea() {
        return area;
    }

    /**
     * @return Prioridad de desempate (1 = más prioritario)
     */
    public int getPrioridad() {
        return prioridad;
    }

    /**
     * @return true si es un evento que introduce un paciente al sistema
     */
    public boolean esLlegada() {
        return this == LLEGADA_URGENCIAS
            || this == LLEGADA_CONSULTA_EXTERNA
            || this == INGRESO_HOSPITALIZACION;
    }

    /**
     * @return true si es un evento que saca un paciente del sistema
     */
    public boolean esSalida() {
        return this == ALTA_PACIENTE
            || this == CITA_PERDIDA
            || this == ABANDONO_COLA;
    }

    /**
     * @return true si es un evento administrativo del simulador
     */
    public boolean esAdministrativo() {
        return this == FIN_SIMULACION
            || this == RECOLECCION_METRICAS;
    }

    /**
     * @return true si el evento libera un recurso ocupado
     */
    public boolean liberaRecurso() {
        return this == LIBERACION_CAMA
            || this == LIBERACION_RECURSO
            || this == ALTA_PACIENTE;
    }

    @Override
    public String toString() {
        return etiqueta;
    }
}