package proyectosimulacion.colas;

import proyectosimulacion.modelo.AreaAtencion;
import proyectosimulacion.modelo.Cama;
import proyectosimulacion.modelo.Paciente;
import proyectosimulacion.modelo.Recurso;
import proyectosimulacion.modelo.TipoArea;

/**
 * Gestiona el conjunto completo de recursos de un área hospitalaria.
 *
 * Centraliza el acceso a médicos, consultorios y camas del área,
 * exponiendo métodos atómicos para solicitar y liberar recursos.
 * Calcula la utilización global del área agregando las métricas
 * individuales de cada Recurso y Cama.

 */
public class PoolRecursos {

    // ── Atributos ─────────────────────────────────────────────────────────────

    /** Área a la que pertenece este pool */
    private final TipoArea area;

    /** Referencia al área de atención */
    private final AreaAtencion areaAtencion;

    /** Estadísticas de asignaciones exitosas */
    private long totalAsignaciones;

    /** Estadísticas de liberaciones */
    private long totalLiberaciones;

    /** Estadísticas de solicitudes fallidas (sin recurso disponible) */
    private long totalFallidos;

    // ── Constructor ───────────────────────────────────────────────────────────

    /**
     * @param area         Tipo de área hospitalaria
     * @param areaAtencion Referencia al área con sus recursos y camas
     */
    public PoolRecursos(TipoArea area, AreaAtencion areaAtencion) {
        if (areaAtencion == null) {
            throw new IllegalArgumentException(
                "El área de atención no puede ser nula."
            );
        }
        this.area           = area;
        this.areaAtencion   = areaAtencion;
        this.totalAsignaciones = 0;
        this.totalLiberaciones = 0;
        this.totalFallidos     = 0;
    }

    // ── Operaciones de recursos ───────────────────────────────────────────────

    /**
     * Solicita un recurso disponible y lo asigna al paciente.
     *
     * @param paciente     Paciente que solicita el recurso
     * @param tiempoActual Tiempo simulado actual
     * @return Recurso asignado, o null si no hay disponibles
     */
    public Recurso solicitarRecurso(Paciente paciente,
            double tiempoActual) {
        Recurso recurso = areaAtencion.getRecursoDisponible();
        if (recurso == null) {
            totalFallidos++;
            return null;
        }
        if (recurso.asignar(tiempoActual)) {
            paciente.setIdRecursoAsignado(recurso.getId());
            totalAsignaciones++;
            return recurso;
        }
        totalFallidos++;
        return null;
    }

    /**
     * Libera el recurso asignado a un paciente.
     *
     * @param paciente     Paciente que libera el recurso
     * @param tiempoActual Tiempo simulado actual
     * @return true si la liberación fue exitosa
     */
    public boolean liberarRecurso(Paciente paciente,
            double tiempoActual) {
        int idRecurso = paciente.getIdRecursoAsignado();
        if (idRecurso < 0) return false;

        Recurso[] recursos = areaAtencion.getRecursos();
        for (int i = 0; i < areaAtencion.getContadorRecursos(); i++) {
            if (recursos[i].getId() == idRecurso) {
                boolean ok = recursos[i].liberar(tiempoActual);
                if (ok) {
                    paciente.setIdRecursoAsignado(-1);
                    totalLiberaciones++;
                }
                return ok;
            }
        }
        return false;
    }

    // ── Operaciones de camas ──────────────────────────────────────────────────

    /**
     * Solicita una cama libre y la asigna al paciente.
     *
     * @param paciente     Paciente que necesita cama
     * @param tiempoActual Tiempo simulado actual
     * @return Cama asignada, o null si no hay disponibles
     */
    public Cama solicitarCama(Paciente paciente, double tiempoActual) {
        Cama cama = areaAtencion.getCamaLibre();
        if (cama == null) {
            totalFallidos++;
            return null;
        }
        if (cama.asignar(paciente, tiempoActual)) {
            paciente.setCamaAsignada(cama);
            totalAsignaciones++;
            return cama;
        }
        totalFallidos++;
        return null;
    }

    /**
     * Inicia el proceso de limpieza de la cama del paciente.
     *
     * @param paciente     Paciente dado de alta
     * @param tiempoActual Tiempo simulado actual
     * @return true si se inició la limpieza correctamente
     */
    public boolean liberarCama(Paciente paciente, double tiempoActual) {
        Cama cama = paciente.getCamaAsignada();
        if (cama == null) return false;

        boolean ok = cama.iniciarLimpieza(tiempoActual);
        if (ok) {
            paciente.setCamaAsignada(null);
            totalLiberaciones++;
        }
        return ok;
    }

    /**
     * Completa la limpieza de todas las camas en ese estado.
     * Llamar al procesar el evento LIBERACION_CAMA.
     *
     * @param tiempoActual Tiempo simulado actual
     * @return Número de camas que completaron la limpieza
     */
    public int completarLimpiezaCamas(double tiempoActual) {
        int completadas = 0;
        Cama[] camas = areaAtencion.getCamas();
        for (int i = 0; i < areaAtencion.getContadorCamas(); i++) {
            if (camas[i].estaEnLimpieza()) {
                camas[i].completarLimpieza(tiempoActual);
                completadas++;
            }
        }
        return completadas;
    }

    // ── Consultas de disponibilidad ───────────────────────────────────────────

    /**
     * @return true si hay al menos un recurso disponible
     */
    public boolean hayRecursoDisponible() {
        return areaAtencion.hayRecursoDisponible();
    }

    /**
     * @return true si hay al menos una cama libre
     */
    public boolean hayCamaDisponible() {
        return areaAtencion.hayCamaDisponible();
    }

    /**
     * @return Número de recursos disponibles actualmente
     */
    public int getRecursosDisponibles() {
        int count = 0;
        Recurso[] recursos = areaAtencion.getRecursos();
        for (int i = 0; i < areaAtencion.getContadorRecursos(); i++) {
            count += recursos[i].getDisponibles();
        }
        return count;
    }

    /**
     * @return Número de camas libres actualmente
     */
    public int getCamasLibres() {
        return areaAtencion.getCamasLibres();
    }

    /**
     * @return Número total de recursos del área
     */
    public int getTotalRecursos() {
        int total = 0;
        Recurso[] recursos = areaAtencion.getRecursos();
        for (int i = 0; i < areaAtencion.getContadorRecursos(); i++) {
            total += recursos[i].getCapacidadMaxima();
        }
        return total;
    }

    /**
     * @return Número total de camas del área
     */
    public int getTotalCamas() {
        return areaAtencion.getContadorCamas();
    }

    // ── Métricas de utilización ───────────────────────────────────────────────

    /**
     * Utilización global de recursos del área.
     * Promedio ponderado de la utilización de cada recurso.
     *
     * @param tiempoTotal Duración total de la simulación
     * @return Tasa de utilización en [0.0, 1.0]
     */
    public double getUtilizacionRecursos(double tiempoTotal) {
        if (tiempoTotal <= 0) return 0.0;
        int total = 0;
        double sumaUtilizacion = 0.0;
        Recurso[] recursos = areaAtencion.getRecursos();
        for (int i = 0; i < areaAtencion.getContadorRecursos(); i++) {
            int cap = recursos[i].getCapacidadMaxima();
            sumaUtilizacion += recursos[i].getUtilizacion(tiempoTotal) * cap;
            total += cap;
        }
        return total > 0 ? sumaUtilizacion / total : 0.0;
    }

    /**
     * Porcentaje de ocupación de camas del área.
     *
     * @return Fracción de camas ocupadas en [0.0, 1.0]
     */
    public double getOcupacionCamas() {
        return areaAtencion.getPorcentajeOcupacionCamas();
    }

    /**
     * Reinicia estadísticas del pool.
     */
    public void reiniciar() {
        totalAsignaciones = 0;
        totalLiberaciones = 0;
        totalFallidos     = 0;
    }

    // ── Getters ───────────────────────────────────────────────────────────────

    public TipoArea getArea()             { return area; }
    public long getTotalAsignaciones()    { return totalAsignaciones; }
    public long getTotalLiberaciones()    { return totalLiberaciones; }
    public long getTotalFallidos()        { return totalFallidos; }

    @Override
    public String toString() {
        return String.format(
            "PoolRecursos[area=%s, disponibles=%d/%d, " +
            "asignaciones=%d, fallidos=%d]",
            area, getRecursosDisponibles(), getTotalRecursos(),
            totalAsignaciones, totalFallidos
        );
    }
}