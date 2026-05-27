package proyectosimulacion.colas;

import proyectosimulacion.modelo.AreaAtencion;
import proyectosimulacion.modelo.Cama;
import proyectosimulacion.modelo.Paciente;
import proyectosimulacion.modelo.Recurso;
import proyectosimulacion.modelo.TipoArea;

/**
 * Coordinador central de colas y recursos del sistema hospitalario.
 *
 * Es el único punto de contacto entre MotorSimulacion y el paquete
 * colas. Decide en cada momento qué hacer cuando llega un paciente
 * o se libera un recurso:
 *
 *   Llegada de paciente:
 *     Si hay recurso → asignar inmediatamente
 *     Si no hay     → encolar en sala de espera
 *     Si cola llena → registrar abandono
 *
 *   Liberación de recurso:
 *     Si hay pacientes en cola → desencolar y asignar
 *     Si no hay               → recurso queda libre
 */
public class GestorColas {

    // ── Pools de recursos por área ────────────────────────────────────────────

    private final PoolRecursos poolUrgencias;
    private final PoolRecursos poolConsultaExterna;
    private final PoolRecursos poolHospitalizacion;

    // ── Colas de pacientes por área ───────────────────────────────────────────

    private final ColaPacientes colaUrgencias;
    private final ColaPacientes colaConsultaExterna;
    private final ColaPacientes colaHospitalizacion;

    // ── Referencias a áreas ───────────────────────────────────────────────────

    private final AreaAtencion urgencias;
    private final AreaAtencion consultaExterna;
    private final AreaAtencion hospitalizacion;

    // ── Constructor ───────────────────────────────────────────────────────────

    /**
     * Constructor principal.
     *
     * @param urgencias       Área de urgencias configurada
     * @param consultaExterna Área de consulta externa configurada
     * @param hospitalizacion Área de hospitalización configurada
     */
    public GestorColas(AreaAtencion urgencias,
            AreaAtencion consultaExterna,
            AreaAtencion hospitalizacion) {

        this.urgencias        = urgencias;
        this.consultaExterna  = consultaExterna;
        this.hospitalizacion  = hospitalizacion;

        // Crear pools
        this.poolUrgencias       = new PoolRecursos(
            TipoArea.URGENCIAS, urgencias);
        this.poolConsultaExterna = new PoolRecursos(
            TipoArea.CONSULTA_EXTERNA, consultaExterna);
        this.poolHospitalizacion = new PoolRecursos(
            TipoArea.HOSPITALIZACION, hospitalizacion);

        // Crear colas
        this.colaUrgencias       = new ColaPacientes(
            TipoArea.URGENCIAS,
            urgencias.getCapacidadSalaEspera());
        this.colaConsultaExterna = new ColaPacientes(
            TipoArea.CONSULTA_EXTERNA,
            consultaExterna.getCapacidadSalaEspera());
        this.colaHospitalizacion = new ColaPacientes(
            TipoArea.HOSPITALIZACION,
            hospitalizacion.getCapacidadSalaEspera());
    }

    // ── Gestión de llegadas ───────────────────────────────────────────────────

    /**
     * Resultado de intentar asignar un recurso a un paciente.
     */
    public enum ResultadoAsignacion {
        ASIGNADO_INMEDIATO,
        ENCOLADO,
        RECHAZADO_COLA_LLENA
    }

    /**
     * Intenta asignar un recurso al paciente en el área dada.
     * Si no hay recurso disponible, encola al paciente.
     * Si la cola está llena, registra el rechazo.
     *
     * @param paciente     Paciente que solicita atención
     * @param area         Área donde solicita atención
     * @param tiempoActual Tiempo simulado actual
     * @return Resultado de la asignación
     */
    public ResultadoAsignacion procesarLlegada(Paciente paciente,
            TipoArea area, double tiempoActual) {

        PoolRecursos pool = getPool(area);
        ColaPacientes cola = getCola(area);

        // Intentar asignación inmediata
        Recurso recurso = pool.hayRecursoDisponible()
            ? pool.solicitarRecurso(paciente, tiempoActual)
            : null;

        if (recurso != null) {
            return ResultadoAsignacion.ASIGNADO_INMEDIATO;
        }

        // Sin recurso: encolar
        boolean encolado = cola.encolar(paciente, tiempoActual);
        if (encolado) {
            return ResultadoAsignacion.ENCOLADO;
        }

        // Cola llena: rechazar
        getAreaObj(area).registrarAbandono();
        return ResultadoAsignacion.RECHAZADO_COLA_LLENA;
    }

    /**
     * Intenta asignar una cama al paciente en hospitalización.
     *
     * @param paciente     Paciente que necesita cama
     * @param tiempoActual Tiempo simulado actual
     * @return Cama asignada, o null si no hay disponibles
     */
    public Cama procesarSolicitudCama(Paciente paciente,
            double tiempoActual) {
        return poolHospitalizacion.solicitarCama(paciente, tiempoActual);
    }

    // ── Gestión de liberaciones ───────────────────────────────────────────────

    /**
     * Libera un recurso y asigna al siguiente paciente en cola si existe.
     *
     * @param paciente     Paciente que libera el recurso
     * @param area         Área del recurso
     * @param tiempoActual Tiempo simulado actual
     * @return Siguiente paciente atendido, o null si la cola estaba vacía
     */
    public Paciente liberarYAsignar(Paciente paciente,
            TipoArea area, double tiempoActual) {

        PoolRecursos pool  = getPool(area);
        ColaPacientes cola = getCola(area);

        // Liberar recurso del paciente actual
        pool.liberarRecurso(paciente, tiempoActual);

        // Atender siguiente en cola
        if (!cola.estaVacia()) {
            Paciente siguiente = cola.desencolar(tiempoActual);
            if (siguiente != null) {
                pool.solicitarRecurso(siguiente, tiempoActual);
                return siguiente;
            }
        }
        return null;
    }

    /**
     * Libera la cama de un paciente e intenta asignarla al
     * siguiente en cola de hospitalización.
     *
     * @param paciente     Paciente dado de alta
     * @param tiempoActual Tiempo simulado actual
     * @return Siguiente paciente al que se asignará cama, o null
     */
    public Paciente liberarCamaYAsignar(Paciente paciente,
            double tiempoActual) {

        poolHospitalizacion.liberarCama(paciente, tiempoActual);

        if (!colaHospitalizacion.estaVacia()) {
            return colaHospitalizacion.desencolar(tiempoActual);
        }
        return null;
    }

    /**
     * Completa la limpieza de camas y asigna la primera libre
     * al siguiente paciente en cola si existe.
     *
     * @param tiempoActual Tiempo simulado actual
     * @return Siguiente paciente que recibirá cama, o null
     */
    public Paciente completarLimpiezaYAsignar(double tiempoActual) {
        poolHospitalizacion.completarLimpiezaCamas(tiempoActual);

        if (!colaHospitalizacion.estaVacia()
                && poolHospitalizacion.hayCamaDisponible()) {
            return colaHospitalizacion.desencolar(tiempoActual);
        }
        return null;
    }

    // ── Métricas globales ─────────────────────────────────────────────────────

    /**
     * Utilización global de recursos médicos del sistema.
     * Promedio ponderado por área.
     *
     * @param tiempoTotal Duración de la simulación
     * @return Tasa de utilización global en [0.0, 1.0]
     */
    public double getUtilizacionGlobal(double tiempoTotal) {
        double u1 = poolUrgencias.getUtilizacionRecursos(tiempoTotal);
        double u2 = poolConsultaExterna.getUtilizacionRecursos(tiempoTotal);
        double u3 = poolHospitalizacion.getUtilizacionRecursos(tiempoTotal);
        int t1 = poolUrgencias.getTotalRecursos();
        int t2 = poolConsultaExterna.getTotalRecursos();
        int t3 = poolHospitalizacion.getTotalRecursos();
        int total = t1 + t2 + t3;
        if (total == 0) return 0.0;
        return (u1 * t1 + u2 * t2 + u3 * t3) / total;
    }

    /**
     * Porcentaje de ocupación hospitalaria actual.
     *
     * @return Fracción de camas ocupadas en [0.0, 1.0]
     */
    public double getOcupacionHospitalaria() {
        return poolHospitalizacion.getOcupacionCamas();
    }

    /**
     * Tamaño promedio de cola por área.
     *
     * @param area        Área a consultar
     * @param tiempoTotal Duración de la simulación
     * @return Tamaño promedio de la cola
     */
    public double getTamanioPromedioCola(TipoArea area,
            double tiempoTotal) {
        return getCola(area).getTamanioPromedio(tiempoTotal);
    }

    /**
     * Reinicia todos los pools y colas para una nueva corrida.
     */
    public void reiniciar() {
        poolUrgencias.reiniciar();
        poolConsultaExterna.reiniciar();
        poolHospitalizacion.reiniciar();
        colaUrgencias.reiniciar();
        colaConsultaExterna.reiniciar();
        colaHospitalizacion.reiniciar();
    }

    // ── Helpers ───────────────────────────────────────────────────────────────

    private PoolRecursos getPool(TipoArea area) {
        switch (area) {
            case URGENCIAS:        return poolUrgencias;
            case CONSULTA_EXTERNA: return poolConsultaExterna;
            case HOSPITALIZACION:  return poolHospitalizacion;
            default:               return poolUrgencias;
        }
    }

    private ColaPacientes getCola(TipoArea area) {
        switch (area) {
            case URGENCIAS:        return colaUrgencias;
            case CONSULTA_EXTERNA: return colaConsultaExterna;
            case HOSPITALIZACION:  return colaHospitalizacion;
            default:               return colaUrgencias;
        }
    }

    private AreaAtencion getAreaObj(TipoArea area) {
        switch (area) {
            case URGENCIAS:        return urgencias;
            case CONSULTA_EXTERNA: return consultaExterna;
            case HOSPITALIZACION:  return hospitalizacion;
            default:               return urgencias;
        }
    }

    // ── Getters ───────────────────────────────────────────────────────────────

    public PoolRecursos getPoolUrgencias()        { return poolUrgencias; }
    public PoolRecursos getPoolConsultaExterna()  { return poolConsultaExterna; }
    public PoolRecursos getPoolHospitalizacion()  { return poolHospitalizacion; }
    public ColaPacientes getColaUrgencias()       { return colaUrgencias; }
    public ColaPacientes getColaConsultaExterna() { return colaConsultaExterna; }
    public ColaPacientes getColaHospitalizacion() { return colaHospitalizacion; }

    @Override
    public String toString() {
        return String.format(
            "GestorColas[urgencias=%s, consulta=%s, hosp=%s]",
            colaUrgencias, colaConsultaExterna, colaHospitalizacion
        );
    }
}