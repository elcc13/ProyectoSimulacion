package proyectosimulacion.nucleo;

import proyectosimulacion.modelo.Paciente;
import proyectosimulacion.modelo.TipoArea;
import proyectosimulacion.modelo.TipoEvento;

/**
 * Unidad básica del simulador de eventos discretos (DES).
 *
 * Representa un suceso que ocurre en un instante específico del
 * tiempo simulado. Cada evento tiene un tiempo de ocurrencia,
 * un tipo que define qué procesamiento requiere, el paciente
 * involucrado y el área donde sucede.
 *
 * Ciclo de vida de un Evento:
 *   1. Es creado por MotorSimulacion al procesar otro evento
 *      (ej: al procesar LLEGADA_URGENCIAS se crea el siguiente
 *       LLEGADA_URGENCIAS con tiempo = actual + Exp(lambda))
 *   2. Se encola en ColaPrioridad ordenado por tiempo
 *   3. MotorSimulacion lo desencola cuando es el más próximo
 *   4. Se procesa y genera nuevos eventos futuros
 *   5. El objeto queda descartado tras su procesamiento
 *
 * Ordenamiento:
 *   Los eventos se comparan primero por tiempo simulado.
 *   En caso de empate se usa la prioridad del TipoEvento.
 *   Esto garantiza un orden determinista en la simulación.
 *
 */
public class Evento implements Comparable<Evento> {

    // ── Atributos ─────────────────────────────────────────────────────────────

    /** Tipo de evento — define qué procesamiento realiza MotorSimulacion */
    private final TipoEvento tipo;

    /** Tiempo simulado en que ocurre este evento */
    private final double tiempo;

    /** Paciente involucrado en el evento (null para eventos administrativos) */
    private final Paciente paciente;

    /** Área donde ocurre el evento */
    private final TipoArea area;

    /**
     * Identificador único del evento para trazabilidad en logs.
     * Se asigna secuencialmente desde el contador global.
     */
    private final int id;

    /** Contador global para asignar IDs únicos a cada evento */
    private static int contadorGlobal = 0;

    // ── Constructores ─────────────────────────────────────────────────────────

    /**
     * Constructor principal con todos los atributos.
     *
     * @param tipo     Tipo de evento
     * @param tiempo   Tiempo simulado de ocurrencia
     * @param paciente Paciente involucrado (puede ser null)
     * @param area     Área donde ocurre
     */
    public Evento(TipoEvento tipo, double tiempo,
            Paciente paciente, TipoArea area) {
        if (tipo == null) {
            throw new IllegalArgumentException(
                "El tipo de evento no puede ser nulo."
            );
        }
        if (tiempo < 0) {
            throw new IllegalArgumentException(
                "El tiempo del evento no puede ser negativo: " + tiempo
            );
        }
        this.tipo     = tipo;
        this.tiempo   = tiempo;
        this.paciente = paciente;
        this.area     = area;
        this.id       = ++contadorGlobal;
    }

    /**
     * Constructor para eventos sin paciente (administrativos).
     * Usado para FIN_SIMULACION y RECOLECCION_METRICAS.
     *
     * @param tipo   Tipo de evento administrativo
     * @param tiempo Tiempo simulado de ocurrencia
     */
    public Evento(TipoEvento tipo, double tiempo) {
        this(tipo, tiempo, null, null);
    }

    /**
     * Constructor para eventos con paciente pero área inferida del tipo.
     *
     * @param tipo     Tipo de evento
     * @param tiempo   Tiempo simulado de ocurrencia
     * @param paciente Paciente involucrado
     */
    public Evento(TipoEvento tipo, double tiempo, Paciente paciente) {
        this(tipo, tiempo, paciente,
             paciente != null ? paciente.getAreaActual() : null);
    }

    // ── Métodos de fábrica estáticos ──────────────────────────────────────────

    /**
     * Crea un evento de llegada a Urgencias.
     *
     * @param tiempo   Tiempo de llegada
     * @param paciente Paciente que llega
     * @return Evento de llegada configurado
     */
    public static Evento llegadaUrgencias(double tiempo, Paciente paciente) {
        return new Evento(TipoEvento.LLEGADA_URGENCIAS, tiempo,
                paciente, TipoArea.URGENCIAS);
    }

    /**
     * Crea un evento de llegada a Consulta Externa.
     *
     * @param tiempo   Tiempo de llegada real (con perturbación)
     * @param paciente Paciente que llega
     * @return Evento de llegada configurado
     */
    public static Evento llegadaConsultaExterna(double tiempo,
            Paciente paciente) {
        return new Evento(TipoEvento.LLEGADA_CONSULTA_EXTERNA, tiempo,
                paciente, TipoArea.CONSULTA_EXTERNA);
    }

    /**
     * Crea un evento de fin de simulación.
     *
     * @param tiempoFin Tiempo total de la simulación
     * @return Evento de fin de simulación
     */
    public static Evento finSimulacion(double tiempoFin) {
        return new Evento(TipoEvento.FIN_SIMULACION, tiempoFin);
    }

    /**
     * Crea un evento periódico de recolección de métricas.
     *
     * @param tiempo Tiempo en que se recolectan las métricas
     * @return Evento de recolección
     */
    public static Evento recoleccionMetricas(double tiempo) {
        return new Evento(TipoEvento.RECOLECCION_METRICAS, tiempo);
    }

    // ── Comparación para ColaPrioridad ────────────────────────────────────────

    /**
     * Compara este evento con otro para ordenamiento en ColaPrioridad.
     *
     * Regla 1: Menor tiempo simulado → mayor prioridad (va primero)
     * Regla 2: Si mismo tiempo → menor prioridad de TipoEvento va primero
     *          (llegadas antes que procesos, procesos antes que salidas)
     * Regla 3: Si mismo tiempo y misma prioridad → menor ID va primero
     *          (orden de creación, garantiza determinismo total)
     *
     * @param otro Evento a comparar
     * @return Negativo si este va antes, positivo si va después
     */
    @Override
    public int compareTo(Evento otro) {
        // Regla 1: comparar por tiempo
        if (this.tiempo < otro.tiempo) return -1;
        if (this.tiempo > otro.tiempo) return  1;

        // Regla 2: desempate por prioridad del tipo de evento
        int cmpPrioridad = Integer.compare(
            this.tipo.getPrioridad(), otro.tipo.getPrioridad()
        );
        if (cmpPrioridad != 0) return cmpPrioridad;

        // Regla 3: desempate final por ID de creación
        return Integer.compare(this.id, otro.id);
    }

    // ── Consultas de estado ───────────────────────────────────────────────────

    /**
     * @return true si este evento involucra un paciente
     */
    public boolean tienePaciente() {
        return paciente != null;
    }

    /**
     * @return true si es un evento administrativo del simulador
     */
    public boolean esAdministrativo() {
        return tipo.esAdministrativo();
    }

    /**
     * @return true si es un evento de llegada de paciente
     */
    public boolean esLlegada() {
        return tipo.esLlegada();
    }

    /**
     * @return true si es un evento de salida del sistema
     */
    public boolean esSalida() {
        return tipo.esSalida();
    }

    // ── Getters ───────────────────────────────────────────────────────────────

    public TipoEvento getTipo()     { return tipo; }
    public double getTiempo()       { return tiempo; }
    public Paciente getPaciente()   { return paciente; }
    public TipoArea getArea()       { return area; }
    public int getId()              { return id; }

    /**
     * Reinicia el contador global de IDs.
     * Llamar entre simulaciones independientes para mantener
     * los IDs consistentes entre corridas.
     */
    public static void reiniciarContador() {
        contadorGlobal = 0;
    }

    // ── toString ──────────────────────────────────────────────────────────────

    @Override
    public String toString() {
        return String.format(
            "Evento[id=%d, tipo=%s, tiempo=%.4f, area=%s, paciente=%s]",
            id, tipo, tiempo, area,
            paciente != null ? String.valueOf(paciente.getId()) : "ninguno"
        );
    }
}