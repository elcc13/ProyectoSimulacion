package proyectosimulacion.modelo;

/**
 * Representa un recurso genérico del hospital disponible para atender pacientes.
 *
 * Un recurso puede ser un médico, enfermera o consultorio.
 * Tiene una capacidad máxima y lleva registro de cuántas unidades
 * están disponibles en cada momento de la simulación.
 *
 * La clase Cama extiende este concepto con comportamiento especializado
 * (estados de limpieza, asignación individual por paciente).
 * Recurso modela los recursos que simplemente están disponibles o no,
 * sin ciclo de limpieza ni asignación individual.
 *
 * Relación con el sistema:
 *   - GestorColas consulta disponibilidad antes de asignar pacientes
 *   - MotorSimulacion llama a liberar() al procesar FIN_CONSULTA o FIN_TRIAGE
 *   - RecolectorMetricas consulta getUtilizacion() periódicamente
 */
public class Recurso {

    // ── Tipos de recurso ──────────────────────────────────────────────────────

    /**
     * Tipos de recurso disponibles en el hospital.
     */
    public enum TipoRecurso {
        MEDICO       ("Médico"),
        ENFERMERA    ("Enfermera"),
        CONSULTORIO  ("Consultorio");

        private final String etiqueta;
        TipoRecurso(String etiqueta) { this.etiqueta = etiqueta; }
        public String getEtiqueta()  { return etiqueta; }

        @Override
        public String toString() { return etiqueta; }
    }

    // ── Atributos ─────────────────────────────────────────────────────────────

    /** Identificador único del recurso */
    private final int id;

    /** Tipo de recurso */
    private final TipoRecurso tipo;

    /** Área a la que pertenece este recurso */
    private final TipoArea area;

    /** Capacidad máxima (unidades totales del recurso) */
    private final int capacidadMaxima;

    /** Unidades actualmente disponibles */
    private int disponibles;

    /** Unidades actualmente ocupadas */
    private int ocupados;

    // ── Estadísticas de uso ───────────────────────────────────────────────────

    /** Tiempo acumulado en que al menos una unidad estuvo ocupada */
    private double tiempoOcupadoAcumulado;

    /** Marca de tiempo del último cambio de estado */
    private double tiempoUltimoCambio;

    /** Total de veces que fue asignado a un paciente */
    private int totalAsignaciones;

    /** Total de veces que fue liberado */
    private int totalLiberaciones;

    // ── Constructor ───────────────────────────────────────────────────────────

    /**
     * Constructor principal.
     *
     * @param id              Identificador único
     * @param tipo            Tipo de recurso
     * @param area            Área hospitalaria a la que pertenece
     * @param capacidadMaxima Número total de unidades disponibles
     */
    public Recurso(int id, TipoRecurso tipo, TipoArea area,
            int capacidadMaxima) {
        if (capacidadMaxima <= 0) {
            throw new IllegalArgumentException(
                "La capacidad máxima debe ser mayor que cero."
            );
        }
        this.id               = id;
        this.tipo             = tipo;
        this.area             = area;
        this.capacidadMaxima  = capacidadMaxima;
        this.disponibles      = capacidadMaxima;
        this.ocupados         = 0;

        this.tiempoOcupadoAcumulado = 0.0;
        this.tiempoUltimoCambio     = 0.0;
        this.totalAsignaciones      = 0;
        this.totalLiberaciones      = 0;
    }

    // ── Operaciones principales ───────────────────────────────────────────────

    /**
     * Asigna una unidad del recurso a un paciente.
     * Reduce en 1 las unidades disponibles.
     *
     * @param tiempoActual Tiempo actual de la simulación (para estadísticas)
     * @return true si la asignación fue exitosa, false si no hay disponibles
     */
    public boolean asignar(double tiempoActual) {
        if (disponibles <= 0) return false;

        actualizarTiempoOcupado(tiempoActual);
        disponibles--;
        ocupados++;
        totalAsignaciones++;
        tiempoUltimoCambio = tiempoActual;
        return true;
    }

    /**
     * Libera una unidad del recurso tras terminar la atención.
     * Incrementa en 1 las unidades disponibles.
     *
     * @param tiempoActual Tiempo actual de la simulación (para estadísticas)
     * @return true si la liberación fue exitosa, false si ya estaba libre
     */
    public boolean liberar(double tiempoActual) {
        if (ocupados <= 0) return false;

        actualizarTiempoOcupado(tiempoActual);
        disponibles++;
        ocupados--;
        totalLiberaciones++;
        tiempoUltimoCambio = tiempoActual;
        return true;
    }

    /**
     * Verifica si hay al menos una unidad disponible.
     *
     * @return true si hay unidades libres
     */
    public boolean hayDisponible() {
        return disponibles > 0;
    }

    /**
     * Verifica si el recurso está completamente ocupado.
     *
     * @return true si todas las unidades están ocupadas
     */
    public boolean estaLleno() {
        return disponibles == 0;
    }

    // ── Métricas de utilización ───────────────────────────────────────────────

    /**
     * Calcula el porcentaje de utilización del recurso.
     * Utilización = tiempo ocupado / tiempo total simulado
     *
     * @param tiempoTotalSimulacion Duración total de la simulación
     * @return Porcentaje de utilización en [0.0, 1.0]
     */
    public double getUtilizacion(double tiempoTotalSimulacion) {
        if (tiempoTotalSimulacion <= 0) return 0.0;
        return tiempoOcupadoAcumulado /
               (tiempoTotalSimulacion * capacidadMaxima);
    }

    /**
     * Actualiza el tiempo acumulado de ocupación.
     * Se llama cada vez que cambia el número de unidades ocupadas.
     *
     * @param tiempoActual Tiempo actual de la simulación
     */
    private void actualizarTiempoOcupado(double tiempoActual) {
        double delta = tiempoActual - tiempoUltimoCambio;
        if (delta > 0 && ocupados > 0) {
            tiempoOcupadoAcumulado += delta * ocupados;
        }
    }

    /**
     * Reinicia todas las estadísticas del recurso.
     * Se llama entre corridas independientes de la simulación.
     */
    public void reiniciarEstadisticas() {
        this.disponibles            = capacidadMaxima;
        this.ocupados               = 0;
        this.tiempoOcupadoAcumulado = 0.0;
        this.tiempoUltimoCambio     = 0.0;
        this.totalAsignaciones      = 0;
        this.totalLiberaciones      = 0;
    }

    // ── Getters ───────────────────────────────────────────────────────────────

    public int getId()                  { return id; }
    public TipoRecurso getTipo()        { return tipo; }
    public TipoArea getArea()           { return area; }
    public int getCapacidadMaxima()     { return capacidadMaxima; }
    public int getDisponibles()         { return disponibles; }
    public int getOcupados()            { return ocupados; }
    public int getTotalAsignaciones()   { return totalAsignaciones; }
    public int getTotalLiberaciones()   { return totalLiberaciones; }

    public double getTiempoOcupadoAcumulado() {
        return tiempoOcupadoAcumulado;
    }

    // ── toString ──────────────────────────────────────────────────────────────

    @Override
    public String toString() {
        return String.format(
            "Recurso[id=%d, tipo=%s, area=%s, disponibles=%d/%d, " +
            "asignaciones=%d]",
            id, tipo, area, disponibles, capacidadMaxima, totalAsignaciones
        );
    }
}